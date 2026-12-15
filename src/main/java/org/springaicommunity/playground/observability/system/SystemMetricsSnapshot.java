/*
 * Copyright © 2025 Jemin Huh (hjm1980@gmail.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springaicommunity.playground.observability.system;

import com.sun.management.OperatingSystemMXBean;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.FunctionCounter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.LongTaskTimer;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.search.Search;
import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.observability.semconv.PlaygroundConventions;
import org.springaicommunity.playground.observability.semconv.SemanticConventions;
import org.springaicommunity.playground.observability.semconv.SpringObservationNames;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class SystemMetricsSnapshot {

    private static final String MEMORY_POOL = SemanticConventions.JVM_MEMORY_POOL_NAME;
    private static final Tags HEAP = Tags.of(SemanticConventions.JVM_MEMORY_TYPE, "heap");
    private static final Tags NON_HEAP = Tags.of(SemanticConventions.JVM_MEMORY_TYPE, "non_heap");

    private final MeterRegistry registry;
    private final InFlightObservations inFlight;
    private final String selfLoopbackServerName;

    public SystemMetricsSnapshot(MeterRegistry registry) {
        this(registry, new InFlightObservations(), null);
    }

    @Autowired
    public SystemMetricsSnapshot(MeterRegistry registry, InFlightObservations inFlight,
            SpringAiPlaygroundOptions playgroundOptions) {
        this.registry = registry;
        this.inFlight = inFlight;
        this.selfLoopbackServerName = playgroundOptions == null ? null
                : playgroundOptions.builtInMcpServer().name();
    }

    public Snapshot capture() {
        Snapshot snapshot = new Snapshot();

        snapshot.jvmHeapUsedBytes = sumGauge(SemanticConventions.JVM_MEMORY_USED, HEAP);
        snapshot.jvmHeapMaxBytes = sumGauge(SemanticConventions.JVM_MEMORY_LIMIT, HEAP);
        snapshot.jvmHeapCommittedBytes = sumGauge(SemanticConventions.JVM_MEMORY_COMMITTED, HEAP);
        snapshot.jvmNonHeapUsedBytes = sumGauge(SemanticConventions.JVM_MEMORY_USED, NON_HEAP);
        snapshot.jvmNonHeapCommittedBytes = sumGauge(SemanticConventions.JVM_MEMORY_COMMITTED, NON_HEAP);

        registry.find(SemanticConventions.JVM_MEMORY_USED).tags(HEAP).gauges().forEach(gauge -> {
            String pool = gauge.getId().getTag(MEMORY_POOL);
            if (pool != null) snapshot.jvmHeapPoolUsed.put(pool, (long) gauge.value());
        });

        registry.find(SpringObservationNames.JVM_BUFFER_COUNT).gauges().forEach(gauge -> {
            String id = gauge.getId().getTag("id");
            if (id != null) snapshot.jvmBufferCount.put(id, (long) gauge.value());
        });
        registry.find(SpringObservationNames.JVM_BUFFER_MEMORY_USED).gauges().forEach(gauge -> {
            String id = gauge.getId().getTag("id");
            if (id != null) snapshot.jvmBufferUsedBytes.put(id, (long) gauge.value());
        });

        snapshot.jvmThreadsLive = (long) sumGauge(SemanticConventions.JVM_THREAD_COUNT, Tags.empty());
        snapshot.jvmThreadsDaemon = (long) firstGauge(SpringObservationNames.JVM_THREADS_DAEMON);
        snapshot.jvmThreadsPeak = (long) firstGauge(SpringObservationNames.JVM_THREADS_PEAK);
        snapshot.jvmThreadsStarted = (long) firstFunctionCounterValue(SpringObservationNames.JVM_THREADS_STARTED);
        registry.find(SemanticConventions.JVM_THREAD_COUNT).gauges().forEach(gauge -> {
            String state = gauge.getId().getTag(SemanticConventions.JVM_THREAD_STATE);
            if (state != null) snapshot.jvmThreadsByState.merge(state, (long) gauge.value(), Long::sum);
        });

        registry.find(SemanticConventions.JVM_GC_DURATION).timers().forEach(timer -> {
            String name = timer.getId().getTag(SemanticConventions.JVM_GC_NAME);
            String action = timer.getId().getTag(SemanticConventions.JVM_GC_ACTION);
            String key = (name == null ? "gc" : name) + " / " + (action == null ? "?" : action);
            snapshot.gcPauseSecondsSum.put(key, timer.totalTime(TimeUnit.SECONDS));
            snapshot.gcPauseCount.put(key, (long) timer.count());
            snapshot.gcPauseMaxMs.put(key, timer.max(TimeUnit.MILLISECONDS));
        });
        snapshot.gcLiveDataBytes = (long) firstGauge(SpringObservationNames.JVM_GC_LIVE_DATA_SIZE);
        snapshot.gcMaxDataBytes = (long) firstGauge(SpringObservationNames.JVM_GC_MAX_DATA_SIZE);
        snapshot.gcMemoryAllocatedBytes = (long)
                firstFunctionCounterValue(SpringObservationNames.JVM_GC_MEMORY_ALLOCATED);
        snapshot.gcMemoryPromotedBytes = (long)
                firstFunctionCounterValue(SpringObservationNames.JVM_GC_MEMORY_PROMOTED);
        snapshot.gcOverheadFraction = firstGauge(SpringObservationNames.JVM_GC_OVERHEAD);

        snapshot.jvmClassesLoaded = (long) firstGauge(SemanticConventions.JVM_CLASS_COUNT);
        snapshot.jvmClassesUnloaded = (long) firstFunctionCounterValue(SpringObservationNames.JVM_CLASS_UNLOADED);

        snapshot.processCpuUsage = firstGauge(SemanticConventions.JVM_CPU_RECENT_UTILIZATION);
        snapshot.systemCpuUsage = firstGauge(SemanticConventions.JVM_SYSTEM_CPU_UTILIZATION);
        snapshot.systemCpuCount = (long) firstGauge(SpringObservationNames.JVM_CPU_COUNT);
        snapshot.systemLoadAverage1m = firstGauge(SemanticConventions.JVM_SYSTEM_CPU_LOAD_1M);
        snapshot.processUptimeSeconds = firstGauge(SpringObservationNames.PROCESS_UPTIME);
        snapshot.processStartTimeSeconds = firstGauge(SpringObservationNames.PROCESS_START_TIME);
        snapshot.applicationReadySeconds = firstGauge(SpringObservationNames.APPLICATION_READY_TIME);
        snapshot.applicationStartedSeconds = firstGauge(SpringObservationNames.APPLICATION_STARTED_TIME);
        snapshot.processFilesOpen = (long) firstGauge(SpringObservationNames.PROCESS_FILES_OPEN);
        snapshot.processFilesMax = (long) firstGauge(SpringObservationNames.PROCESS_FILES_MAX);

        snapshot.diskFreeBytes = (long) firstGauge(SemanticConventions.SYSTEM_FILESYSTEM_USAGE);
        snapshot.diskTotalBytes = (long) firstGauge(SemanticConventions.SYSTEM_FILESYSTEM_LIMIT);

        if (ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean os) {
            snapshot.systemPhysicalMemoryTotalBytes = os.getTotalMemorySize();
            snapshot.systemPhysicalMemoryFreeBytes = os.getFreeMemorySize();
        }

        registry.find(SemanticConventions.HTTP_SERVER_REQUEST_DURATION).timers().forEach(timer -> {
            String status = timer.getId().getTag(SemanticConventions.HTTP_RESPONSE_STATUS_CODE);
            if (status != null) {
                String key = status + " (" + statusClass(status) + ")";
                snapshot.httpRequestsByStatus.merge(key, (long) timer.count(), Long::sum);
            }
            snapshot.httpRequestsTotal += timer.count();
            snapshot.httpRequestsTotalTimeSeconds += timer.totalTime(TimeUnit.SECONDS);
        });

        snapshot.tomcatSessionsActive = (long) firstGauge(SpringObservationNames.TOMCAT_SESSIONS_ACTIVE_CURRENT);
        snapshot.tomcatSessionsActiveMax = (long) firstGauge(SpringObservationNames.TOMCAT_SESSIONS_ACTIVE_MAX);
        snapshot.tomcatSessionsCreated = (long)
                firstFunctionCounterValue(SpringObservationNames.TOMCAT_SESSIONS_CREATED);
        snapshot.tomcatSessionsExpired = (long)
                firstFunctionCounterValue(SpringObservationNames.TOMCAT_SESSIONS_EXPIRED);
        snapshot.tomcatSessionsRejected = (long)
                firstFunctionCounterValue(SpringObservationNames.TOMCAT_SESSIONS_REJECTED);

        for (Meter meter : registry.find(SpringObservationNames.LOGBACK_EVENTS).meters()) {
            String level = meter.getId().getTag("level");
            if (level == null) continue;
            double count = meter instanceof Counter counter ? counter.count()
                    : meter instanceof FunctionCounter functionCounter ? functionCounter.count() : 0;
            if (count > 0) snapshot.logbackEventsByLevel.merge(level, (long) count, Long::sum);
        }

        snapshot.activeChatClient = this.inFlight.running(SpringObservationNames.CHAT_CLIENT);
        snapshot.activeChatModel = this.inFlight.running(SpringObservationNames.MODEL_OPERATION);
        snapshot.activeAdvisor = this.inFlight.running(SpringObservationNames.ADVISOR);
        snapshot.activeVector = this.inFlight.running(SpringObservationNames.VECTOR_STORE_OPERATION);
        snapshot.activeChatClientStream = this.inFlight.streamingChatClients();

        Gauge info = registry.find(SpringObservationNames.JVM_INFO).gauge();
        if (info != null) {
            for (Tag tag : info.getId().getTags()) {
                snapshot.jvmInfo.put(tag.getKey(), tag.getValue());
            }
        }

        snapshot.jvmCompilationTimeMs = firstFunctionCounterValue(SpringObservationNames.JVM_COMPILATION_TIME);

        Map<String, Double> heapPoolLimit = new HashMap<>();
        registry.find(SemanticConventions.JVM_MEMORY_LIMIT).tags(HEAP).gauges().forEach(gauge -> {
            String pool = gauge.getId().getTag(MEMORY_POOL);
            if (pool != null && gauge.value() > 0) heapPoolLimit.put(pool, gauge.value());
        });
        registry.find(SemanticConventions.JVM_MEMORY_USED_AFTER_LAST_GC).tags(HEAP).gauges().forEach(gauge -> {
            String pool = gauge.getId().getTag(MEMORY_POOL);
            Double limit = pool == null ? null : heapPoolLimit.get(pool);
            if (limit != null) snapshot.jvmMemoryUsageAfterGc.put(pool, gauge.value() / limit);
        });

        registry.find(SpringObservationNames.JVM_GC_CONCURRENT_PHASE_TIME).timers().forEach(timer -> {
            String key = (timer.getId().getTag("gc") == null ? "gc" : timer.getId().getTag("gc")) + " / "
                    + (timer.getId().getTag("action") == null ? "?" : timer.getId().getTag("action"));
            snapshot.gcConcurrentPhaseSecondsSum.put(key, timer.totalTime(TimeUnit.SECONDS));
        });

        registry.find(SpringObservationNames.JVM_BUFFER_TOTAL_CAPACITY).gauges().forEach(gauge -> {
            String id = gauge.getId().getTag("id");
            if (id != null) snapshot.jvmBufferTotalCapacity.put(id, (long) gauge.value());
        });

        snapshot.httpServerActive = (long) sumLongTaskTimerActive(
                SemanticConventions.HTTP_SERVER_REQUEST_DURATION + ".active", Tags.empty());
        snapshot.httpClientActive = (long) sumLongTaskTimerActive(
                SemanticConventions.HTTP_CLIENT_REQUEST_DURATION + ".active", Tags.empty());

        registry.find(SemanticConventions.HTTP_CLIENT_REQUEST_DURATION).timers().forEach(timer -> {
            String host = timer.getId().getTag(SemanticConventions.SERVER_ADDRESS);
            if (host == null) host = "(unknown)";
            HostStats hostStats = snapshot.httpClientByHost.computeIfAbsent(host, missing -> new HostStats());
            hostStats.count += timer.count();
            hostStats.totalTimeSeconds += timer.totalTime(TimeUnit.SECONDS);
            double maxMs = timer.max(TimeUnit.MILLISECONDS);
            if (maxMs > hostStats.maxMs) hostStats.maxMs = maxMs;
        });

        snapshot.tomcatSessionsAliveMax = (long) firstGauge(SpringObservationNames.TOMCAT_SESSIONS_ALIVE_MAX);

        snapshot.processCpuTimeNs = cpuTimeNanos();

        captureTimerSummary(registry, SemanticConventions.GEN_AI_TIME_TO_FIRST_CHUNK, snapshot.genAiTtft);
        captureTimerSummary(registry, SemanticConventions.GEN_AI_TIME_PER_OUTPUT_CHUNK, snapshot.genAiPerChunk);
        captureTimerSummary(registry, SemanticConventions.GEN_AI_EMBEDDINGS_DURATION,
                snapshot.genAiEmbeddingDuration);
        captureTimerSummary(registry, SemanticConventions.GEN_AI_OPERATION_DURATION, snapshot.genAiImageDuration);

        registry.find(PlaygroundConventions.SANDBOX_BLOCKED).counters().forEach(counter -> {
            String category = counter.getId().getTag(PlaygroundConventions.SANDBOX_CATEGORY);
            String reason = counter.getId().getTag(PlaygroundConventions.SANDBOX_REASON);
            if (category == null || reason == null) return;
            String key = category + " / " + reason;
            snapshot.sandboxGuardBlocked.merge(key, (long) counter.count(), Long::sum);
            snapshot.sandboxGuardBlockedByCategory.merge(category, (long) counter.count(), Long::sum);
        });

        registry.find(PlaygroundConventions.MCP_CONNECTION).counters().forEach(counter -> {
            String outcome = counter.getId().getTag(PlaygroundConventions.MCP_CONNECTION_OUTCOME);
            String server = counter.getId().getTag(PlaygroundConventions.MCP_SERVER);
            String transport = counter.getId().getTag(SemanticConventions.NETWORK_TRANSPORT);
            if (outcome == null) return;
            snapshot.mcpLifecycleByOutcome.merge(outcome, (long) counter.count(), Long::sum);
            if (server != null) {
                String key = (transport == null ? "?" : transport) + ":" + server + " / " + outcome;
                snapshot.mcpLifecycleByServer.merge(key, (long) counter.count(), Long::sum);
            }
        });

        registry.find(SemanticConventions.MCP_CLIENT_OPERATION_DURATION).timers().forEach(timer -> {
            String kind = timer.getId().getTag(SemanticConventions.MCP_METHOD_NAME);
            String outcome = outcomeOf(timer.getId().getTag(SemanticConventions.ERROR_TYPE));
            String server = timer.getId().getTag(PlaygroundConventions.MCP_SERVER);
            if (kind == null || isChatToolCall(timer.getId(), kind)) return;
            if (this.selfLoopbackServerName != null && this.selfLoopbackServerName.equalsIgnoreCase(server)) return;
            long count = (long) timer.count();
            double totalMs = timer.totalTime(TimeUnit.MILLISECONDS);
            double maxMs = timer.max(TimeUnit.MILLISECONDS);
            snapshot.mcpPrimitiveCountByKind.merge(kind, count, Long::sum);
            TimerSummary kindSummary =
                    snapshot.mcpPrimitiveTimerByKind.computeIfAbsent(kind, missing -> new TimerSummary());
            kindSummary.count += count;
            kindSummary.totalMs += totalMs;
            if (maxMs > kindSummary.maxMs) kindSummary.maxMs = maxMs;
            kindSummary.meanMs = kindSummary.count == 0 ? 0 : kindSummary.totalMs / kindSummary.count;
            if (outcome != null) {
                snapshot.mcpPrimitiveOutcomeCounts.merge(outcome, count, Long::sum);
            }
            if (server != null) {
                snapshot.mcpPrimitiveCountByServer.merge(server, count, Long::sum);
            }
        });

        registry.find(SemanticConventions.MCP_SERVER_OPERATION_DURATION).timers().forEach(timer -> {
            String kind = timer.getId().getTag(SemanticConventions.MCP_METHOD_NAME);
            if (kind == null || SemanticConventions.METHOD_TOOLS_CALL.equals(kind)) return;
            String outcome = outcomeOf(timer.getId().getTag(SemanticConventions.ERROR_TYPE));
            snapshot.mcpServerHandlerCounts.merge(kind + " / " + outcome, timer.count(), Long::sum);
        });

        registry.find(PlaygroundConventions.MCP_OAUTH_AUTHORIZATION).counters().forEach(counter ->
                snapshot.mcpOAuthAuthorizedTotal += (long) counter.count());

        registry.find(PlaygroundConventions.RISK_SIGNAL).counters().forEach(counter -> {
            String type = counter.getId().getTag(PlaygroundConventions.RISK_SIGNAL_TYPE);
            if (type == null) return;
            snapshot.mcpRiskSignalByType.merge(type, (long) counter.count(), Long::sum);
        });

        registry.find(PlaygroundConventions.HITL_DECISION).counters().forEach(counter -> {
            String outcome = counter.getId().getTag(PlaygroundConventions.HITL_OUTCOME);
            if (outcome == null) return;
            snapshot.mcpHitlByOutcome.merge(outcome, (long) counter.count(), Long::sum);
            String side = counter.getId().getTag(PlaygroundConventions.HITL_SIDE);
            if (side != null) {
                snapshot.mcpHitlBySideOutcome.merge(side + " / " + outcome, (long) counter.count(), Long::sum);
            }
        });

        registry.find(SemanticConventions.GEN_AI_EXECUTE_TOOL_DURATION).timers().forEach(timer -> {
            String level = timer.getId().getTag(PlaygroundConventions.TOOL_RISK_LEVEL);
            String hitlOutcome = timer.getId().getTag(PlaygroundConventions.HITL_OUTCOME);
            if (level == null || level.isEmpty() || (hitlOutcome != null && !hitlOutcome.isEmpty())) return;
            snapshot.mcpToolRiskByLevel.merge(level, timer.count(), Long::sum);
        });

        return snapshot;
    }

    private double sumLongTaskTimerActive(String name, Tags tags) {
        double sum = 0;
        for (LongTaskTimer timer : registry.find(name).tags(tags).longTaskTimers()) {
            sum += timer.activeTasks();
        }
        return sum;
    }

    private double firstFunctionCounterValue(String name) {
        for (Meter meter : registry.find(name).meters()) {
            if (meter instanceof FunctionCounter functionCounter) {
                return functionCounter.count();
            }
            if (meter instanceof Gauge gauge) {
                return gauge.value();
            }
        }
        return 0;
    }

    private void captureTimerSummary(MeterRegistry registry, String name, TimerSummary out) {
        for (Timer timer : registry.find(name).timers()) {
            out.count += timer.count();
            out.totalMs += timer.totalTime(TimeUnit.MILLISECONDS);
            out.maxMs = Math.max(out.maxMs, timer.max(TimeUnit.MILLISECONDS));
        }
        out.meanMs = out.count == 0 ? 0 : out.totalMs / out.count;
    }

    private long cpuTimeNanos() {
        for (Meter meter : registry.find(SpringObservationNames.JVM_CPU_TIME).meters()) {
            if (meter instanceof FunctionCounter functionCounter) {
                String unit = meter.getId().getBaseUnit();
                boolean nanos = "ns".equals(unit) || "nanoseconds".equals(unit);
                return (long) (nanos ? functionCounter.count() : functionCounter.count() * 1e9);
            }
        }
        return 0;
    }

    private static boolean isChatToolCall(Meter.Id id, String kind) {
        return SemanticConventions.METHOD_TOOLS_CALL.equals(kind) && SemanticConventions.OPERATION_EXECUTE_TOOL
                .equals(id.getTag(SemanticConventions.GEN_AI_OPERATION_NAME));
    }

    private static String outcomeOf(String errorType) {
        return errorType == null || errorType.isEmpty() ? "success" : "error";
    }

    private static String statusClass(String status) {
        return switch (status.isEmpty() ? '?' : status.charAt(0)) {
            case '1' -> "INFORMATIONAL";
            case '2' -> "SUCCESS";
            case '3' -> "REDIRECTION";
            case '4' -> "CLIENT_ERROR";
            case '5' -> "SERVER_ERROR";
            default -> "UNKNOWN";
        };
    }

    private double firstGauge(String name) {
        Search search = registry.find(name);
        Gauge gauge = search.gauge();
        return gauge == null ? 0 : gauge.value();
    }

    private double sumGauge(String name, Tags tags) {
        double sum = 0;
        for (Gauge gauge : registry.find(name).tags(tags).gauges()) {
            sum += gauge.value();
        }
        return sum;
    }

    public static class Snapshot {
        public double jvmHeapUsedBytes;
        public double jvmHeapMaxBytes;
        public double jvmHeapCommittedBytes;
        public double jvmNonHeapUsedBytes;
        public double jvmNonHeapCommittedBytes;
        public final Map<String, Long> jvmHeapPoolUsed = new LinkedHashMap<>();
        public final Map<String, Long> jvmBufferCount = new LinkedHashMap<>();
        public final Map<String, Long> jvmBufferUsedBytes = new LinkedHashMap<>();

        public long jvmThreadsLive;
        public long jvmThreadsDaemon;
        public long jvmThreadsPeak;
        public long jvmThreadsStarted;
        public final Map<String, Long> jvmThreadsByState = new LinkedHashMap<>();

        public final Map<String, Double> gcPauseSecondsSum = new LinkedHashMap<>();
        public final Map<String, Long> gcPauseCount = new LinkedHashMap<>();
        public final Map<String, Double> gcPauseMaxMs = new LinkedHashMap<>();
        public long gcLiveDataBytes;
        public long gcMaxDataBytes;
        public long gcMemoryAllocatedBytes;
        public long gcMemoryPromotedBytes;
        public double gcOverheadFraction;

        public long jvmClassesLoaded;
        public long jvmClassesUnloaded;

        public double processCpuUsage;
        public double systemCpuUsage;
        public long systemCpuCount;
        public double systemLoadAverage1m;
        public double processUptimeSeconds;
        public double processStartTimeSeconds;
        public double applicationReadySeconds;
        public double applicationStartedSeconds;
        public long processFilesOpen;
        public long processFilesMax;

        public long diskFreeBytes;
        public long diskTotalBytes;
        public long systemPhysicalMemoryTotalBytes;
        public long systemPhysicalMemoryFreeBytes;

        public final Map<String, Long> httpRequestsByStatus = new LinkedHashMap<>();
        public long httpRequestsTotal;
        public double httpRequestsTotalTimeSeconds;

        public long tomcatSessionsActive;
        public long tomcatSessionsActiveMax;
        public long tomcatSessionsCreated;
        public long tomcatSessionsExpired;
        public long tomcatSessionsRejected;

        public final Map<String, Long> logbackEventsByLevel = new LinkedHashMap<>();

        public long activeChatClient;
        public long activeChatModel;
        public long activeAdvisor;
        public long activeVector;
        public long activeChatClientStream;

        public final Map<String, String> jvmInfo = new LinkedHashMap<>();

        public double jvmCompilationTimeMs;

        public final Map<String, Double> jvmMemoryUsageAfterGc = new LinkedHashMap<>();

        public final Map<String, Double> gcConcurrentPhaseSecondsSum = new LinkedHashMap<>();

        public final Map<String, Long> jvmBufferTotalCapacity = new LinkedHashMap<>();

        public long httpServerActive;
        public long httpClientActive;

        public final Map<String, HostStats> httpClientByHost = new LinkedHashMap<>();

        public long tomcatSessionsAliveMax;

        public long processCpuTimeNs;

        public final TimerSummary genAiTtft = new TimerSummary();
        public final TimerSummary genAiPerChunk = new TimerSummary();
        public final TimerSummary genAiEmbeddingDuration = new TimerSummary();
        public final TimerSummary genAiImageDuration = new TimerSummary();

        public final Map<String, Long> sandboxGuardBlocked = new LinkedHashMap<>();
        public final Map<String, Long> sandboxGuardBlockedByCategory = new LinkedHashMap<>();

        public final Map<String, Long> mcpLifecycleByOutcome = new LinkedHashMap<>();
        public final Map<String, Long> mcpLifecycleByServer = new LinkedHashMap<>();

        public final Map<String, Long> mcpPrimitiveCountByKind = new LinkedHashMap<>();
        public final Map<String, TimerSummary> mcpPrimitiveTimerByKind = new LinkedHashMap<>();
        public final Map<String, Long> mcpPrimitiveOutcomeCounts = new LinkedHashMap<>();
        public final Map<String, Long> mcpPrimitiveCountByServer = new LinkedHashMap<>();

        public final Map<String, Long> mcpServerHandlerCounts = new LinkedHashMap<>();

        public long mcpOAuthAuthorizedTotal;

        public final Map<String, Long> mcpRiskSignalByType = new LinkedHashMap<>();
        public final Map<String, Long> mcpHitlByOutcome = new LinkedHashMap<>();
        public final Map<String, Long> mcpHitlBySideOutcome = new LinkedHashMap<>();

        public final Map<String, Long> mcpToolRiskByLevel = new LinkedHashMap<>();
    }

    public static class HostStats {
        public long count;
        public double totalTimeSeconds;
        public double maxMs;
        public double avgMs() {
            return count == 0 ? 0 : (totalTimeSeconds * 1000.0) / count;
        }
    }

    public static class TimerSummary {
        public long count;
        public double totalMs;
        public double maxMs;
        public double meanMs;
    }
}
