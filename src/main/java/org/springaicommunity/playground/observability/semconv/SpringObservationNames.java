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
package org.springaicommunity.playground.observability.semconv;

import java.util.Set;

public final class SpringObservationNames {

    public static final String ACTIVE_SUFFIX = ".active";

    public static final String CHAT_CLIENT = "spring.ai.chat.client";
    public static final String ADVISOR = "spring.ai.advisor";
    public static final String TOOL = "spring.ai.tool";
    public static final String MODEL_OPERATION = "gen_ai.client.operation";
    public static final String VECTOR_STORE_OPERATION = "db.vector.client.operation";
    public static final String TOKEN_USAGE = "gen_ai.client.token.usage";

    public static final String CHAT_CLIENT_ACTIVE = CHAT_CLIENT + ACTIVE_SUFFIX;
    public static final String ADVISOR_ACTIVE = ADVISOR + ACTIVE_SUFFIX;
    public static final String TOOL_ACTIVE = TOOL + ACTIVE_SUFFIX;
    public static final String MODEL_OPERATION_ACTIVE = MODEL_OPERATION + ACTIVE_SUFFIX;
    public static final String VECTOR_STORE_OPERATION_ACTIVE = VECTOR_STORE_OPERATION + ACTIVE_SUFFIX;

    public static final Set<String> OBSERVATIONS = Set.of(CHAT_CLIENT, ADVISOR, TOOL, MODEL_OPERATION,
            VECTOR_STORE_OPERATION);

    public static final String CHAT_CLIENT_CONVERSATION_ID = "spring.ai.chat.client.conversation.id";
    public static final String CHAT_CLIENT_STREAM = "spring.ai.chat.client.stream";
    public static final String TOOL_DEFINITION_NAME = "spring.ai.tool.definition.name";
    public static final String TOOL_CALL_ID = "spring.ai.tool.call.id";
    public static final String TOOL_CALL_ARGUMENTS = "spring.ai.tool.call.arguments";
    public static final String GEN_AI_SYSTEM = "gen_ai.system";
    public static final String GEN_AI_USAGE_TOTAL_TOKENS = "gen_ai.usage.total_tokens";
    public static final String DB_SYSTEM = "db.system";
    public static final String DB_VECTOR_QUERY_TOP_K = "db.vector.query.top_k";
    public static final String DB_VECTOR_QUERY_SIMILARITY_THRESHOLD = "db.vector.query.similarity_threshold";

    public static final String JVM_GC_PAUSE = "jvm.gc.pause";
    public static final String DISK_FREE = "disk.free";
    public static final String DISK_TOTAL = "disk.total";
    public static final String SYSTEM_CPU_USAGE = "system.cpu.usage";
    public static final String SYSTEM_LOAD_AVERAGE_1M = "system.load.average.1m";
    public static final String HTTP_CLIENT_REQUESTS = "http.client.requests";
    public static final String HTTP_CLIENT_REQUESTS_ACTIVE = HTTP_CLIENT_REQUESTS + ACTIVE_SUFFIX;
    public static final String HTTP_SERVER_REQUEST_DURATION_ACTIVE = SemanticConventions.HTTP_SERVER_REQUEST_DURATION
            + ACTIVE_SUFFIX;
    public static final String HTTP_CLIENT_REQUEST_DURATION_ACTIVE = SemanticConventions.HTTP_CLIENT_REQUEST_DURATION
            + ACTIVE_SUFFIX;

    public static final String JVM_BUFFER_COUNT = "jvm.buffer.count";
    public static final String JVM_BUFFER_MEMORY_USED = "jvm.buffer.memory.used";
    public static final String JVM_BUFFER_TOTAL_CAPACITY = "jvm.buffer.total.capacity";
    public static final String JVM_CLASS_UNLOADED = "jvm.class.unloaded";
    public static final String JVM_COMPILATION_TIME = "jvm.compilation.time";
    public static final String JVM_CPU_COUNT = "jvm.cpu.count";
    public static final String JVM_CPU_TIME = "jvm.cpu.time";
    public static final String JVM_GC_CONCURRENT_PHASE_TIME = "jvm.gc.concurrent.phase.time";
    public static final String JVM_GC_LIVE_DATA_SIZE = "jvm.gc.live.data.size";
    public static final String JVM_GC_MAX_DATA_SIZE = "jvm.gc.max.data.size";
    public static final String JVM_GC_MEMORY_ALLOCATED = "jvm.gc.memory.allocated";
    public static final String JVM_GC_MEMORY_PROMOTED = "jvm.gc.memory.promoted";
    public static final String JVM_GC_OVERHEAD = "jvm.gc.overhead";
    public static final String JVM_INFO = "jvm.info";
    public static final String JVM_THREADS_DAEMON = "jvm.threads.daemon";
    public static final String JVM_THREADS_PEAK = "jvm.threads.peak";
    public static final String JVM_THREADS_STARTED = "jvm.threads.started";
    public static final String LOGBACK_EVENTS = "logback.events";
    public static final String PROCESS_FILES_MAX = "process.files.max";
    public static final String PROCESS_FILES_OPEN = "process.files.open";
    public static final String PROCESS_START_TIME = "process.start.time";
    public static final String PROCESS_UPTIME = "process.uptime";
    public static final String APPLICATION_READY_TIME = "application.ready.time";
    public static final String APPLICATION_STARTED_TIME = "application.started.time";
    public static final String TOMCAT_SESSIONS_ACTIVE_CURRENT = "tomcat.sessions.active.current";
    public static final String TOMCAT_SESSIONS_ACTIVE_MAX = "tomcat.sessions.active.max";
    public static final String TOMCAT_SESSIONS_ALIVE_MAX = "tomcat.sessions.alive.max";
    public static final String TOMCAT_SESSIONS_CREATED = "tomcat.sessions.created";
    public static final String TOMCAT_SESSIONS_EXPIRED = "tomcat.sessions.expired";
    public static final String TOMCAT_SESSIONS_REJECTED = "tomcat.sessions.rejected";

    private SpringObservationNames() {}
}
