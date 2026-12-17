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
package org.springaicommunity.playground.service.audit;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springaicommunity.playground.SpringAiPlaygroundOptions;
import org.springaicommunity.playground.SpringAiPlaygroundOptions.ApprovalMode;
import org.springaicommunity.playground.management.ManagementTestSupport;
import org.springaicommunity.playground.observability.AuditJournal;
import org.springaicommunity.playground.observability.McpRiskEventRingBuffer;
import org.springaicommunity.playground.observability.McpRiskEventRingBuffer.RiskEvent;
import org.springaicommunity.playground.observability.ObservabilityProperties;
import org.springaicommunity.playground.service.PersistenceExecutor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.nio.file.Path;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class ManagementAuditLogTest {

    private final SpringAiPlaygroundOptions options = ManagementTestSupport.options(ApprovalMode.DESTRUCTIVE);
    private final PersistenceExecutor executor = new PersistenceExecutor();

    @TempDir
    Path home;

    @AfterEach
    void shutDown() {
        this.executor.flushAndShutdown();
    }

    private AuditJournal journal(boolean persist) {
        ObservabilityProperties properties = new ObservabilityProperties();
        properties.setPersist(persist);
        return new AuditJournal(this.home, this.executor, properties);
    }

    private ManagementAuditLog startApp(AuditJournal journal) {
        return new ManagementAuditLog(this.options, new McpRiskEventRingBuffer(journal), new SimpleMeterRegistry(),
                journal);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void theLogLineNamesTheCallButCarriesNoArguments(CapturedOutput output) {
        ManagementAuditLog auditLog = startApp(journal(false));

        auditLog.record(new ManagementAuditLog.Entry(1L, "Claude Code 2.1", "saip_knowledge_ingest_document",
                ApprovalLevel.WRITE, ManagementOutcome.OK, "args={source={text=private note}}", 40L));

        assertThat(output).contains("mgmt.call client=Claude Code 2.1 tool=saip_knowledge_ingest_document")
                .doesNotContain("private note");
        assertThat(auditLog.snapshot().getFirst().summary()).contains("private note");
    }

    @Test
    void theTrailAndItsRiskEventsComeBackAfterARestart() throws Exception {
        ManagementAuditLog first = startApp(journal(true));
        first.record(new ManagementAuditLog.Entry(1L, "Claude Code 2.1", "saip_mcp_call_tool",
                ApprovalLevel.DESTRUCTIVE, ManagementOutcome.OK, "Call tool 'order' on 'desk'", 40L));
        first.recordPersonChange("app:mcp.delete", ApprovalLevel.DESTRUCTIVE, "Deleted MCP server 'desk'.");
        this.executor.awaitCompletion(Duration.ofSeconds(5));

        AuditJournal restarted = journal(true);
        McpRiskEventRingBuffer riskEvents = new McpRiskEventRingBuffer(restarted);
        ManagementAuditLog second = new ManagementAuditLog(this.options, riskEvents, new SimpleMeterRegistry(),
                restarted);

        assertThat(second.snapshot()).extracting(ManagementAuditLog.Entry::tool)
                .containsExactly("saip_mcp_call_tool", "app:mcp.delete");
        assertThat(second.snapshot().getLast().client()).isEqualTo(ManagementAuditLog.PERSON);
        assertThat(second.snapshot().getLast().summary()).isEqualTo("Deleted MCP server 'desk'.");
        assertThat(riskEvents.snapshot()).extracting(RiskEvent::summary)
                .containsExactly("Claude Code 2.1 saip_mcp_call_tool OK", "person (app UI) app:mcp.delete OK");
    }

    @Test
    void withPersistenceOffNothingSurvivesARestart() throws Exception {
        startApp(journal(false)).recordPersonChange("app:expose", ApprovalLevel.WRITE, "Exposure ALL.");
        this.executor.awaitCompletion(Duration.ofSeconds(5));

        assertThat(startApp(journal(false)).snapshot()).isEmpty();
        assertThat(this.home.resolve(AuditJournal.DIRECTORY)).doesNotExist();
    }
}
