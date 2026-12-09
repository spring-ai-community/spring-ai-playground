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
import org.springaicommunity.playground.observability.McpToolObservationFilter;
import org.springaicommunity.playground.service.mcp.risk.McpRiskSignalLogger;
import org.springaicommunity.playground.service.tool.runtime.SandboxGuardMetrics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class SystemMetricsSnapshot {

    private final MeterRegistry registry;
    private final String selfLoopbackServerName;

    public SystemMetricsSnapshot(MeterRegistry registry) {
        this(registry, null);
    }

    @Autowired
    public SystemMetricsSnapshot(MeterRegistry registry, SpringAiPlaygroundOptions playgroundOptions) {
        this.registry = registry;
        this.selfLoopbackServerName = playgroundOptions == null ? null
                : playgroundOptions.builtInMcpServer().name();
    }

    public Snapshot capture() {
        Snapshot snapshot = new Snapshot();

        snapshot.jvmHeapUsedBytes = sumGauge("jvm.memory.used", Tags.of("area", "heap"));
        snapshot.jvmHeapMaxBytes = sumGauge("jvm.memory.max", Tags.of("area", "heap"));
        snapshot.jvmHeapCommittedBytes = sumGauge("jvm.memory.committed", Tags.of("area", "heap"));
        snapshot.jvmNonHeapUsedBytes = sumGauge("jvm.memory.used", Tags.of("area", "nonheap"));
        snapshot.jvmNonHeapCommittedBytes = sumGauge("jvm.memory.committed", Tags.of("area", "nonheap"));

        registry.find("jvm.memory.used").tag("area", "heap").gauges().forEach(gauge -> {
            String id = gauge.getId().getTag("id");
            if (id != null) snapshot.jvmHeapPoolUsed.put(id, (long) gauge.value());
        });

        registry.find("jvm.buffer.count").gauges().forEach(gauge -> {
            String id = gauge.getId().getTag("id");
            if (id != null) snapshot.jvmBufferCount.put(id, (long) gauge.value());
        });
        registry.find("jvm.buffer.memory.used").gauges().forEach(gauge -> {
            String id = gauge.getId().getTag("id");
            if (id != null) snapshot.jvmBufferUsedBytes.put(id, (long) gauge.value());
        });

        snapshot.jvmThreadsLive = (long) firstGauge("jvm.threads.live");
        snapshot.jvmThreadsDaemon = (long) firstGauge("jvm.threads.daemon");
        snapshot.jvmThreadsPeak = (long) firstGauge("jvm.threads.peak");
        snapshot.jvmThreadsStarted = (long) firstFunctionCounterValue("jvm.threads.started");
        registry.find("jvm.threads.states").gauges().forEach(gauge -> {
            String state = gauge.getId().getTag("state");
            if (state != null) snapshot.jvmThreadsByState.put(state, (long) gauge.value());
        });

        registry.find("jvm.gc.pause").timers().forEach(timer -> {
            String name = timer.getId().getTag("gc");
            String action = timer.getId().getTag("action");
            String key = (name == null ? "gc" : name) + " / " + (action == null ? "?" : action);
            snapshot.gcPauseSecondsSum.put(key, timer.totalTime(TimeUnit.SECONDS));
            snapshot.gcPauseCount.put(key, (long) timer.count());
            snapshot.gcPauseMaxMs.put(key, timer.max(TimeUnit.MILLISECONDS));
        });
        snapshot.gcLiveDataBytes = (long) firstGauge("jvm.gc.live.data.size");
        snapshot.gcMaxDataBytes = (long) firstGauge("jvm.gc.max.data.size");
        snapshot.gcMemoryAllocatedBytes = (long) firstFunctionCounterValue("jvm.gc.memory.allocated");
        snapshot.gcMemoryPromotedBytes = (long) firstFunctionCounterValue("jvm.gc.memory.promoted");
        snapshot.gcOverheadFraction = firstGauge("jvm.gc.overhead");

        snapshot.jvmClassesLoaded = (long) firstGauge("jvm.classes.loaded");
        snapshot.jvmClassesUnloaded = (long) firstFunctionCounterValue("jvm.classes.unloaded");

        snapshot.processCpuUsage = firstGauge("process.cpu.usage");
        snapshot.systemCpuUsage = firstGauge("system.cpu.usage");
        snapshot.systemCpuCount = (long) firstGauge("system.cpu.count");
        snapshot.systemLoadAverage1m = firstGauge("system.load.average.1m");
        snapshot.processUptimeSeconds = firstGauge("process.uptime");
        snapshot.processStartTimeSeconds = firstGauge("process.start.time");
        snapshot.applicationReadySeconds = firstGauge("application.ready.time");
        snapshot.applicationStartedSeconds = firstGauge("application.started.time");
        snapshot.processFilesOpen = (long) firstGauge("process.files.open");
        snapshot.processFilesMax = (long) firstGauge("process.files.max");

        snapshot.diskFreeBytes = (long) firstGauge("disk.free");
        snapshot.diskTotalBytes = (long) firstGauge("disk.total");

        if (ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean os) {
            snapshot.systemPhysicalMemoryTotalBytes = os.getTotalMemorySize();
            snapshot.systemPhysicalMemoryFreeBytes = os.getFreeMemorySize();
        }

        registry.find("http.server.requests").timers().forEach(timer -> {
            String status = timer.getId().getTag("status");
            String outcome = timer.getId().getTag("outcome");
            if (status != null) {
                String key = status + " (" + (outcome == null ? "?" : outcome) + ")";
                snapshot.httpRequestsByStatus.merge(key, (long) timer.count(), Long::sum);
            }
            snapshot.httpRequestsTotal += timer.count();
            snapshot.httpRequestsTotalTimeSeconds += timer.totalTime(TimeUnit.SECONDS);
        });

        snapshot.tomcatSessionsActive = (long) firstGauge("tomcat.sessions.active.current");
        snapshot.tomcatSessionsActiveMax = (long) firstGauge("tomcat.sessions.active.max");
        snapshot.tomcatSessionsCreated = (long) firstFunctionCounterValue("tomcat.sessions.created");
        snapshot.tomcatSessionsExpired = (long) firstFunctionCounterValue("tomcat.sessions.expired");
        snapshot.tomcatSessionsRejected = (long) firstFunctionCounterValue("tomcat.sessions.rejected");

        for (Meter meter : registry.find("logback.events").meters()) {
            String level = meter.getId().getTag("level");
            if (level == null) continue;
            double count = meter instanceof Counter counter ? counter.count()
                    : meter instanceof FunctionCounter functionCounter ? functionCounter.count() : 0;
            if (count > 0) snapshot.logbackEventsByLevel.merge(level, (long) count, Long::sum);
        }

        snapshot.activeChatClient = (long) sumGauge("spring.ai.chat.client.active", Tags.empty());
        snapshot.activeChatModel = (long) sumGauge("gen_ai.client.operation.active", Tags.empty());
        snapshot.activeAdvisor = (long) sumGauge("spring.ai.advisor.active", Tags.empty());
        snapshot.activeVector = (long) sumGauge("db.vector.client.operation.active", Tags.empty());
        snapshot.activeChatClientStream = (long) sumGauge("spring.ai.chat.client.active",
                Tags.of("spring.ai.chat.client.stream", "true"));

        Gauge info = registry.find("jvm.info").gauge();
        if (info != null) {
            for (Tag tag : info.getId().getTags()) {
                snapshot.jvmInfo.put(tag.getKey(), tag.getValue());
            }
        }

        snapshot.jvmCompilationTimeMs = firstFunctionCounterValue("jvm.compilation.time");

        registry.find("jvm.memory.usage.after.gc").gauges().forEach(gauge -> {
            String id = gauge.getId().getTag("id");
            if (id != null) snapshot.jvmMemoryUsageAfterGc.put(id, gauge.value());
        });

        registry.find("jvm.gc.concurrent.phase.time").timers().forEach(timer -> {
            String key = (timer.getId().getTag("gc") == null ? "gc" : timer.getId().getTag("gc")) + " / "
                    + (timer.getId().getTag("action") == null ? "?" : timer.getId().getTag("action"));
            snapshot.gcConcurrentPhaseSecondsSum.put(key, timer.totalTime(TimeUnit.SECONDS));
        });

        registry.find("jvm.buffer.total.capacity").gauges().forEach(gauge -> {
            String id = gauge.getId().getTag("id");
            if (id != null) snapshot.jvmBufferTotalCapacity.put(id, (long) gauge.value());
        });

        snapshot.httpServerActive = (long) sumLongTaskTimerActive("http.server.requests.active");
        snapshot.httpClientActive = (long) sumLongTaskTimerActive("http.client.requests.active");

        registry.find("http.client.requests").timers().forEach(timer -> {
            String host = timer.getId().getTag("client.name");
            if (host == null) host = timer.getId().getTag("uri");
            if (host == null) host = "(unknown)";
            HostStats hostStats = snapshot.httpClientByHost.computeIfAbsent(host, missing -> new HostStats());
            hostStats.count += timer.count();
            hostStats.totalTimeSeconds += timer.totalTime(TimeUnit.SECONDS);
            double maxMs = timer.max(TimeUnit.MILLISECONDS);
            if (maxMs > hostStats.maxMs) hostStats.maxMs = maxMs;
        });

        snapshot.tomcatSessionsAliveMax = (long) firstGauge("tomcat.sessions.alive.max");

        snapshot.processCpuTimeNs = (long) firstFunctionCounterValue("process.cpu.time");

        captureTimerSummary(registry, "gen_ai.client.operation.time_to_first_chunk", snapshot.genAiTtft);
        captureTimerSummary(registry, "gen_ai.client.operation.time_per_output_chunk",
                snapshot.genAiPerChunk);
        captureTimerSummary(registry, "gen_ai.embedding.client.operation",
                snapshot.genAiEmbeddingDuration);
        captureTimerSummary(registry, "gen_ai.image.client.operation",
                snapshot.genAiImageDuration);

        registry.find(SandboxGuardMetrics.COUNTER_NAME).counters().forEach(counter -> {
            String category = counter.getId().getTag("category");
            String reason = counter.getId().getTag("reason");
            if (category == null || reason == null) return;
            String key = category + " / " + reason;
            snapshot.sandboxGuardBlocked.merge(key, (long) counter.count(), Long::sum);
            snapshot.sandboxGuardBlockedByCategory.merge(category, (long) counter.count(), Long::sum);
        });

        registry.find("saip.mcp.server.lifecycle").counters().forEach(counter -> {
            String outcome = counter.getId().getTag("outcome");
            String server = counter.getId().getTag("server");
            String transport = counter.getId().getTag("transport");
            if (outcome == null) return;
            snapshot.mcpLifecycleByOutcome.merge(outcome, (long) counter.count(), Long::sum);
            if (server != null) {
                String key = (transport == null ? "?" : transport) + ":" + server + " / " + outcome;
                snapshot.mcpLifecycleByServer.merge(key, (long) counter.count(), Long::sum);
            }
        });

        registry.find("saip.mcp.primitive").timers().forEach(timer -> {
            String kind = timer.getId().getTag("kind");
            String outcome = timer.getId().getTag("outcome");
            String server = timer.getId().getTag("server");
            if (kind == null) return;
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

        registry.find("saip.mcp.server.handler").counters().forEach(counter -> {
            String kind = counter.getId().getTag("kind");
            String outcome = counter.getId().getTag("outcome");
            if (kind == null || outcome == null) return;
            snapshot.mcpServerHandlerCounts.merge(kind + " / " + outcome, (long) counter.count(), Long::sum);
        });

        registry.find("saip.mcp.oauth.authorized").counters().forEach(counter ->
                snapshot.mcpOAuthAuthorizedTotal += (long) counter.count());

        registry.find(McpRiskSignalLogger.COUNTER).counters().forEach(counter -> {
            String type = counter.getId().getTag("type");
            if (type == null) return;
            snapshot.mcpRiskSignalByType.merge(type, (long) counter.count(), Long::sum);
        });

        registry.find("saip.mcp.hitl.decision").counters().forEach(counter -> {
            String outcome = counter.getId().getTag("outcome");
            if (outcome == null) return;
            snapshot.mcpHitlByOutcome.merge(outcome, (long) counter.count(), Long::sum);
            String side = counter.getId().getTag("side");
            if (side != null) {
                snapshot.mcpHitlBySideOutcome.merge(side + " / " + outcome, (long) counter.count(), Long::sum);
            }
        });

        registry.find(McpToolObservationFilter.TOOL_RISK_COUNTER).counters().forEach(counter -> {
            String level = counter.getId().getTag("level");
            if (level == null) return;
            snapshot.mcpToolRiskByLevel.merge(level, (long) counter.count(), Long::sum);
        });

        return snapshot;
    }

    private double sumLongTaskTimerActive(String name) {
        double sum = 0;
        for (LongTaskTimer timer : registry.find(name).longTaskTimers()) {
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
        Timer timer = registry.find(name).timer();
        if (timer == null) return;
        out.count = timer.count();
        out.totalMs = timer.totalTime(TimeUnit.MILLISECONDS);
        out.maxMs = timer.max(TimeUnit.MILLISECONDS);
        out.meanMs = timer.count() == 0 ? 0 : out.totalMs / timer.count();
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
