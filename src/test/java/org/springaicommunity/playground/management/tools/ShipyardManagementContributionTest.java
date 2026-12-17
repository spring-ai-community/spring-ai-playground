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
package org.springaicommunity.playground.management.tools;

import io.modelcontextprotocol.spec.McpSchema.ReadResourceRequest;
import io.modelcontextprotocol.spec.McpSchema.TextResourceContents;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springaicommunity.playground.SpringAiPlaygroundOptions.ShipyardServer;
import org.springaicommunity.playground.management.ManagementApproval;
import org.springaicommunity.playground.management.ManagementCaller;
import org.springaicommunity.playground.management.ManagementResult;
import org.springaicommunity.playground.management.ManagementTool;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.ConsoleLinkData;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.KnowledgeSource;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.LogsData;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.ProxiedChoice;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.RunData;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.ServersData;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.ShipData;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.ShippableData;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.ShippableTool;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.StatusData;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.TargetData;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.TargetsData;
import org.springaicommunity.playground.management.tools.ShipyardManagementContribution.ValidationData;
import org.springaicommunity.playground.observability.source.SourceIdentity;
import org.springaicommunity.playground.service.audit.ApprovalLevel;
import org.springaicommunity.playground.service.chat.ChatService.RagSource;
import org.springaicommunity.playground.service.mcp.bundle.BundleExportService;
import org.springaicommunity.playground.service.mcp.bundle.BundleExportService.ExportResult;
import org.springaicommunity.playground.service.mcp.bundle.BundleExportService.ValidationReport;
import org.springaicommunity.playground.service.mcp.bundle.BundleManifest;
import org.springaicommunity.playground.service.mcp.bundle.BundleRegistryService.BundleEntry;
import org.springaicommunity.playground.service.mcp.bundle.ConfiguredBundleExporter;
import org.springaicommunity.playground.service.mcp.bundle.ConnectionSnippetService;
import org.springaicommunity.playground.service.mcp.bundle.ConnectionSnippetService.ContentKind;
import org.springaicommunity.playground.service.mcp.bundle.ConnectionSnippetService.Snippet;
import org.springaicommunity.playground.service.mcp.bundle.DeployTarget;
import org.springaicommunity.playground.service.mcp.bundle.DeployTargetService;
import org.springaicommunity.playground.service.mcp.bundle.DockerCliService.ContainerDetails;
import org.springaicommunity.playground.service.mcp.bundle.DockerCliService.ContainerState;
import org.springaicommunity.playground.service.mcp.bundle.DockerCliService.ContainerStatus;
import org.springaicommunity.playground.service.mcp.bundle.DockerCliService.DockerAvailability;
import org.springaicommunity.playground.service.mcp.bundle.RunPlanner;
import org.springaicommunity.playground.service.mcp.bundle.RunPlanner.RunPlan;
import org.springaicommunity.playground.service.mcp.bundle.RunPlanner.RunRequest;
import org.springaicommunity.playground.service.mcp.bundle.ShipRequest;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleAccess;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleInfo;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleReason;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.FlowDraft;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ServerState;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ServerSummary;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ToolChoices;
import org.springaicommunity.playground.service.mcp.risk.McpComposition;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springaicommunity.playground.service.tool.ToolSpec;
import org.springaicommunity.playground.service.tool.ToolSpec.CodeType;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShipyardManagementContributionTest {

    private final ShipyardService shipyardService = mock(ShipyardService.class);
    private final BundleExportService bundleExportService = mock(BundleExportService.class);
    private final ConfiguredBundleExporter configuredBundleExporter = mock(ConfiguredBundleExporter.class);
    private final RunPlanner runPlanner = mock(RunPlanner.class);
    private final DeployTargetService deployTargetService = mock(DeployTargetService.class);
    private final ConnectionSnippetService snippetService = mock(ConnectionSnippetService.class);
    private final ShipyardManagementContribution contribution = new ShipyardManagementContribution(shipyardService,
            bundleExportService, configuredBundleExporter, runPlanner, deployTargetService, snippetService);

    private final ShipRequest request = new ShipRequest("field-kit", "field tools", "0.1.0", List.of("t-1", "t-2"),
            ShipRequest.Transport.BOTH, 18290, null, List.of(), null,
            List.of(new ShipRequest.Knowledge("pipe-1", "search_handbook", "Search the handbook", 4)));

    @BeforeEach
    void setUp() {
        when(configuredBundleExporter.toRequest(any(ShipyardServer.class))).thenReturn(request);
        when(bundleExportService.normalize(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(bundleExportService.image()).thenReturn("ghcr.io/x/playground:v0.2.0-M14");
    }

    private ManagementTool tool(String name) {
        return contribution.tools().stream().filter(candidate -> candidate.name().equals(name)).findFirst()
                .orElseThrow();
    }

    private static ValidationReport report(List<String> blockers, List<String> warnings) {
        return new ValidationReport(blockers, warnings,
                List.of(new BundleManifest.EnvVar("SPRING_AI_OPENAI_APIKEY", "OpenAI key", true)), List.of());
    }

    @Test
    void theShipInputIsTranslatedThroughTheConfigurationRecord() {
        Map<String, Object> arguments = Map.of("name", "field-kit", "tools", List.of("dateMath", "uuid"),
                "hostPort", 18290, "composedTools", List.of(Map.of("server", "deepwiki", "tool", "read_wiki_structure",
                        "hitl", true)),
                "knowledge", List.of(Map.of("source", "Advanced RAG", "name", "search_handbook", "topK", 4)),
                "chatModel", Map.of("provider", "ollama", "model", "qwen3.5:4b"));
        when(bundleExportService.validate(any())).thenReturn(report(List.of(), List.of()));

        tool("saip_shipyard_validate").handle(arguments, ManagementCaller.ANONYMOUS);

        ArgumentCaptor<ShipyardServer> server = ArgumentCaptor.forClass(ShipyardServer.class);
        verify(configuredBundleExporter).toRequest(server.capture());
        assertThat(server.getValue().name()).isEqualTo("field-kit");
        assertThat(server.getValue().tools()).containsExactly("dateMath", "uuid");
        assertThat(server.getValue().hostPort()).isEqualTo(18290);
        assertThat(server.getValue().composedTools()).singleElement()
                .satisfies(composed -> {
                    assertThat(composed.server()).isEqualTo("deepwiki");
                    assertThat(composed.hitl()).isTrue();
                });
        assertThat(server.getValue().knowledge()).singleElement()
                .satisfies(knowledge -> assertThat(knowledge.source()).isEqualTo("Advanced RAG"));
        assertThat(server.getValue().chatModel().model()).isEqualTo("qwen3.5:4b");
        assertThat(server.getValue().autoRuns()).isFalse();
    }

    @Test
    void validateReportsBlockersWithoutWritingAnything() {
        when(bundleExportService.validate(any())).thenReturn(report(List.of("Select at least one tool"), List.of()));

        ManagementResult result = tool("saip_shipyard_validate").handle(Map.of("name", "field-kit"),
                ManagementCaller.ANONYMOUS);

        assertThat(result.ok()).isFalse();
        assertThat(result.message()).contains("Select at least one tool");
        ValidationData data = (ValidationData) result.data();
        assertThat(data.exportable()).isFalse();
        assertThat(data.environment()).singleElement()
                .satisfies(env -> assertThat(env.name()).isEqualTo("SPRING_AI_OPENAI_APIKEY"));
        verify(bundleExportService, never()).exportBundle(any());
    }

    @Test
    void aBlockedShipNeverReachesTheApprovalPrompt() {
        when(bundleExportService.validate(any())).thenReturn(report(List.of("unknown tool name(s) [nope]"),
                List.of()));

        assertThatThrownBy(() -> tool("saip_shipyard_ship").approvalFor(Map.of("name", "field-kit")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("unknown tool name(s)");
        verify(bundleExportService, never()).exportBundle(any());
    }

    @Test
    void shipSummarizesTheContentsForApprovalAndExportsTheBundle() {
        when(bundleExportService.validate(any())).thenReturn(report(List.of(), List.of("replaces its bundle")));
        BundleManifest manifest = mock(BundleManifest.class, RETURNS_DEEP_STUBS);
        when(manifest.server().name()).thenReturn("field-kit");
        when(manifest.server().version()).thenReturn("0.1.0");
        when(manifest.contents().tools()).thenReturn(List.of("t-1", "t-2"));
        when(manifest.contents().composedMembers()).thenReturn(List.of());
        when(manifest.contents().ragPipelines()).thenReturn(List.of());
        when(bundleExportService.exportBundle(any())).thenReturn(new ExportResult(Path.of("/home/mcp/bundles/field-kit"),
                manifest, List.of()));

        ManagementApproval approval = tool("saip_shipyard_ship").approvalFor(Map.of("name", "field-kit"));
        ManagementResult result = tool("saip_shipyard_ship").handle(Map.of("name", "field-kit"),
                ManagementCaller.ANONYMOUS);

        assertThat(approval.level()).isEqualTo(ApprovalLevel.WRITE);
        assertThat(approval.summary()).contains("Ship 'field-kit' v0.1.0", "2 tool(s)", "1 knowledge tool(s)",
                "replaces its bundle");
        assertThat(result.ok()).isTrue();
        assertThat(result.persisted()).isTrue();
        assertThat(result.warnings()).containsExactly("replaces its bundle");
        ShipData data = (ShipData) result.data();
        assertThat(data.bundleDir()).endsWith("field-kit");
        assertThat(data.nextStep()).contains("saip_shipyard_run");
    }

    @Test
    void runShowsTheComposeCommandAndRefusesAnUnreachableEngine() {
        BundleEntry entry = new BundleEntry("field-kit", mock(BundleManifest.class), Path.of("/b/field-kit"), request);
        DeployTarget local = DeployTarget.local();
        when(shipyardService.entry("field-kit")).thenReturn(entry);
        when(runPlanner.currentTarget("field-kit")).thenReturn(local);
        when(runPlanner.defaultOllamaEndpoint()).thenReturn("http://host.docker.internal:11434");
        when(runPlanner.plan(eq(entry), eq(local), anyString(), anyString())).thenReturn(plan(local, true));

        ManagementApproval approval = tool("saip_shipyard_run").approvalFor(Map.of("server", "field-kit"));

        assertThat(approval.level()).isEqualTo(ApprovalLevel.DESTRUCTIVE);
        assertThat(approval.summary()).contains("Run 'field-kit' on", "localhost:18290",
                "Runs the command: docker compose -f /b/field-kit/compose.yaml up -d --build");

        when(runPlanner.plan(eq(entry), eq(local), anyString(), anyString())).thenReturn(plan(local, false));
        assertThatThrownBy(() -> tool("saip_shipyard_run").approvalFor(Map.of("server", "field-kit")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("not reachable");
        verify(runPlanner, never()).run(any());
    }

    @Test
    void runStartsTheContainerWithoutPassingATokenThroughTheTool() {
        BundleEntry entry = new BundleEntry("field-kit", mock(BundleManifest.class), Path.of("/b/field-kit"), request);
        DeployTarget local = DeployTarget.local();
        when(shipyardService.entry("field-kit")).thenReturn(entry);
        when(runPlanner.defaultOllamaEndpoint()).thenReturn("http://host.docker.internal:11434");
        when(runPlanner.run(any())).thenReturn(new RunPlanner.RunResult(local, Optional.of("secret-token")));
        when(shipyardService.state("field-kit")).thenReturn(state(entry, local, ContainerState.STARTING,
                Optional.of("secret-token")));

        ManagementResult result = tool("saip_shipyard_run").handle(Map.of("server", "field-kit",
                "ollamaEndpoint", "http://ollama.lan:11434"), ManagementCaller.ANONYMOUS);

        ArgumentCaptor<RunRequest> runRequest = ArgumentCaptor.forClass(RunRequest.class);
        verify(runPlanner).run(runRequest.capture());
        assertThat(runRequest.getValue().authToken()).isNull();
        assertThat(runRequest.getValue().ollamaEndpoint()).isEqualTo("http://ollama.lan:11434");
        assertThat(result.message()).contains("STARTING");
        assertThat(String.valueOf(result.data())).doesNotContain("secret-token");
        assertThat(((RunData) result.data()).source()).isEqualTo(new SourceIdentity.Summary("shipyard",
                "spring-ai-playground", "field-kit", "field-kit@local", "field-kit", "local", "test"));
    }

    @Test
    void statusReturnsSnippetsWithoutTheTokenAndMarksOutOfDateServers() {
        BundleManifest manifest = mock(BundleManifest.class);
        BundleEntry entry = new BundleEntry("field-kit", manifest, Path.of("/b/field-kit"), request);
        DeployTarget local = DeployTarget.local();
        when(shipyardService.state("field-kit")).thenReturn(state(entry, local, ContainerState.RUNNING,
                Optional.of("secret-token")));
        when(snippetService.snippetsFor(eq(manifest), eq(local), anyInt(), eq(Optional.empty())))
                .thenReturn(List.of(new Snippet("Claude Code",
                        "claude mcp add --transport http field-kit http://localhost:18290/mcp", ContentKind.COMMAND)));

        ManagementResult result = tool("saip_shipyard_status").handle(Map.of("server", "field-kit"),
                ManagementCaller.ANONYMOUS);

        StatusData data = (StatusData) result.data();
        assertThat(data.state()).isEqualTo("RUNNING");
        assertThat(data.tokenConfigured()).isTrue();
        assertThat(data.connect()).singleElement()
                .satisfies(snippet -> assertThat(snippet.content()).doesNotContain("secret-token"));
        assertThat(data.changedSinceShipped()).isEmpty();
        assertThat(result.message()).contains("RUNNING");
    }

    @Test
    void statusTellsWhereTheConsoleIsAndWhetherItIsLocked() {
        BundleManifest manifest = mock(BundleManifest.class);
        BundleEntry entry = new BundleEntry("field-kit", manifest, Path.of("/b/field-kit"), request);
        when(shipyardService.state("field-kit")).thenReturn(state(entry, DeployTarget.local(),
                ContainerState.RUNNING, Optional.of("secret-token")));
        when(snippetService.snippetsFor(any(), any(), anyInt(), any())).thenReturn(List.of());

        StatusData running = (StatusData) tool("saip_shipyard_status").handle(Map.of("server", "field-kit"),
                ManagementCaller.ANONYMOUS).data();
        when(shipyardService.state("field-kit")).thenReturn(state(entry, DeployTarget.local(),
                ContainerState.STOPPED, Optional.empty()));
        StatusData stopped = (StatusData) tool("saip_shipyard_status").handle(Map.of("server", "field-kit"),
                ManagementCaller.ANONYMOUS).data();

        assertThat(running.console().url()).isEqualTo("http://localhost:18290");
        assertThat(running.console().access()).isEqualTo("TOKEN");
        assertThat(stopped.console().access()).isEqualTo("UNAVAILABLE");
        assertThat(stopped.console().reason()).isEqualTo("Run the server first");
    }

    @Test
    void consoleReasonsReadTheSameToMcpClientsAsBefore() {
        assertThat(new ConsoleInfo(null, ConsoleAccess.UNAVAILABLE, ConsoleReason.STDIO_ONLY).reasonText())
                .isEqualTo("This server speaks stdio only and publishes no HTTP port, so it has no screens to open");
        assertThat(new ConsoleInfo(null, ConsoleAccess.UNAVAILABLE, ConsoleReason.STARTING).reasonText())
                .isEqualTo("The container is still starting");
        assertThat(new ConsoleInfo(null, ConsoleAccess.UNAVAILABLE, ConsoleReason.HEADLESS).reasonText())
                .isEqualTo("This server runs headless; its screens are turned off "
                        + "(spring.ai.playground.ui.enabled=false)");
        assertThat(new ConsoleInfo(null, ConsoleAccess.UNKNOWN, ConsoleReason.STATUS_UNREAD).reasonText())
                .isEqualTo("This server's status could not be read just now, so the link opens its plain address; "
                        + "a locked server then asks for its bearer token");
        assertThat(new ConsoleInfo(null, ConsoleAccess.LEGACY, ConsoleReason.OLDER_IMAGE).reasonText())
                .isEqualTo("This server's image predates the screen lock, so its screens open without a token and "
                        + "carry no server banner");
        assertThat(new ConsoleInfo(null, ConsoleAccess.UNAVAILABLE, ConsoleReason.LOOKUP_FAILED,
                "No server named 'gone'").reasonText()).isEqualTo("No server named 'gone'");
        assertThat(new ConsoleInfo(null, ConsoleAccess.UNAVAILABLE, ConsoleReason.LOOKUP_FAILED).reasonText())
                .isEqualTo("Its state could not be read");
        assertThat(new ConsoleInfo(null, ConsoleAccess.OPEN, null).reasonText()).isNull();
    }

    @Test
    void theConsoleToolHandsOutTheOneTimeLinkAndNeverTheToken() {
        BundleManifest manifest = mock(BundleManifest.class);
        BundleEntry entry = new BundleEntry("field-kit", manifest, Path.of("/b/field-kit"), request);
        when(shipyardService.entry("field-kit")).thenReturn(entry);
        when(shipyardService.consoleLink("field-kit", null)).thenReturn(
                new ShipyardService.ConsoleLink("http://localhost:18290/ui/enter?code=one-time", true, 60,
                        ShipyardService.ConsoleAccess.TOKEN));
        ManagementTool console = tool("saip_shipyard_console");

        assertThat(console.level()).isEqualTo(ApprovalLevel.WRITE);
        assertThat(console.approvalFor(Map.of("server", "field-kit")).summary())
                .isEqualTo("Open the console of 'field-kit'");
        ManagementResult result = console.handle(Map.of("server", "field-kit"), ManagementCaller.ANONYMOUS);
        ConsoleLinkData data = (ConsoleLinkData) result.data();
        assertThat(result.ok()).isTrue();
        assertThat(data.url()).isEqualTo("http://localhost:18290/ui/enter?code=one-time");
        assertThat(data.singleUse()).isTrue();
        assertThat(data.expiresInSeconds()).isEqualTo(60);
        assertThat(data.nextStep()).contains("opens once");
    }

    @Test
    void theConsoleToolSaysWhetherTheLinkLandsOnTheTokenPageOrOnOpenScreens() {
        BundleManifest manifest = mock(BundleManifest.class);
        BundleEntry entry = new BundleEntry("field-kit", manifest, Path.of("/b/field-kit"), request);
        when(shipyardService.entry("field-kit")).thenReturn(entry);
        ManagementTool console = tool("saip_shipyard_console");

        when(shipyardService.consoleLink("field-kit", null)).thenReturn(
                new ShipyardService.ConsoleLink("http://localhost:18290", false, 0,
                        ShipyardService.ConsoleAccess.TOKEN));
        ConsoleLinkData locked = (ConsoleLinkData) console.handle(Map.of("server", "field-kit"),
                ManagementCaller.ANONYMOUS).data();
        when(shipyardService.consoleLink("field-kit", null)).thenReturn(
                new ShipyardService.ConsoleLink("http://localhost:18290", false, 0,
                        ShipyardService.ConsoleAccess.OPEN));
        ConsoleLinkData open = (ConsoleLinkData) console.handle(Map.of("server", "field-kit"),
                ManagementCaller.ANONYMOUS).data();

        assertThat(locked.nextStep()).contains("token page").doesNotContain("open to anyone");
        assertThat(open.nextStep()).contains("open to anyone");
    }

    @Test
    void theConsoleToolRefusesAStoppedServerAndUnknownArguments() {
        when(shipyardService.consoleLink("field-kit", null)).thenThrow(
                new IllegalStateException("The console of 'field-kit' cannot be opened: Run the server first"));
        ManagementTool console = tool("saip_shipyard_console");

        assertThatThrownBy(() -> console.handle(Map.of("server", "field-kit"), ManagementCaller.ANONYMOUS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Run the server first");
        assertThatThrownBy(() -> console.handle(Map.of("server", "field-kit", "open", true),
                ManagementCaller.ANONYMOUS)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void statusCarriesTheContainerDetailsDockerReports() {
        BundleManifest manifest = mock(BundleManifest.class);
        BundleEntry entry = new BundleEntry("field-kit", manifest, Path.of("/b/field-kit"), request);
        when(shipyardService.state("field-kit")).thenReturn(state(entry, DeployTarget.local(),
                ContainerState.STOPPED, Optional.empty()));
        when(shipyardService.containerDetails("field-kit")).thenReturn(Optional.of(new ContainerDetails("exited",
                "2026-10-22T10:00:00Z", "2026-10-22T10:05:00Z", 137, 2, "none")));

        StatusData data = (StatusData) tool("saip_shipyard_status").handle(Map.of("server", "field-kit"),
                ManagementCaller.ANONYMOUS).data();

        assertThat(data.container().status()).isEqualTo("exited");
        assertThat(data.container().exitCode()).isEqualTo(137);
        assertThat(data.container().restartCount()).isEqualTo(2);
        assertThat(data.container().finishedAt()).isEqualTo("2026-10-22T10:05:00Z");
    }

    @Test
    void statusLeavesTheContainerOutWhenThereIsNone() {
        BundleManifest manifest = mock(BundleManifest.class);
        BundleEntry entry = new BundleEntry("field-kit", manifest, Path.of("/b/field-kit"), request);
        when(shipyardService.state("field-kit")).thenReturn(state(entry, DeployTarget.local(),
                ContainerState.ABSENT, Optional.empty()));

        StatusData data = (StatusData) tool("saip_shipyard_status").handle(Map.of("server", "field-kit"),
                ManagementCaller.ANONYMOUS).data();

        assertThat(data.container()).isNull();
        verify(shipyardService, never()).containerDetails(anyString());
    }

    @Test
    void logsFilterTheTailByLevelAndText() {
        when(shipyardService.logsTail("field-kit", 100)).thenReturn(String.join("\n",
                "2026-10-22 10:00:00.001 [main] INFO  o.s.boot.Starter - Started in 3 s",
                "2026-10-22 10:00:01.002 [main] WARN  o.s.p.Bundle - Ollama unreachable",
                "Caused by: java.net.ConnectException: Connection refused"));

        ManagementResult byLevel = tool("saip_shipyard_logs").handle(Map.of("server", "field-kit", "level", "warn"),
                ManagementCaller.ANONYMOUS);
        ManagementResult byText = tool("saip_shipyard_logs").handle(Map.of("server", "field-kit", "text", "REFUSED"),
                ManagementCaller.ANONYMOUS);
        ManagementResult plain = tool("saip_shipyard_logs").handle(Map.of("server", "field-kit"),
                ManagementCaller.ANONYMOUS);

        assertThat(byLevel.message()).isEqualTo("1 of 3 line(s) match.");
        assertThat(((LogsData) byLevel.data()).text()).contains("Ollama unreachable").doesNotContain("Started");
        assertThat(((LogsData) byText.data()).matched()).isEqualTo(1);
        assertThat(((LogsData) byText.data()).text()).contains("Connection refused");
        assertThat(plain.message()).isEqualTo("Last 100 line(s).");
        assertThat(((LogsData) plain.data()).matched()).isEqualTo(3);
    }

    @Test
    void theStatusResourceListsTheShippedServersAsJson() {
        when(shipyardService.servers()).thenReturn(List.of(new ServerSummary("field-kit", Optional.empty(), false,
                "bundle folder is missing")));

        String json = ((TextResourceContents) contribution.resources().get(1).readHandler()
                .apply(null, new ReadResourceRequest(ShipyardManagementContribution.SHIPYARD_STATUS_URI))
                .contents().getFirst()).text();

        assertThat(contribution.resources().get(1).resource().uri())
                .isEqualTo(ShipyardManagementContribution.SHIPYARD_STATUS_URI);
        assertThat(contribution.resources().get(1).resource().mimeType()).isEqualTo("application/json");
        assertThat(json).contains("\"name\":\"field-kit\"", "\"state\":\"NOT_EXPORTED\"",
                "bundle folder is missing");
    }

    @Test
    void logsClampTheLineCountAndDeleteGoesThroughTheMutabilityRule() {
        when(shipyardService.logsTail("field-kit", 1000)).thenReturn("line");

        ManagementResult logs = tool("saip_shipyard_logs").handle(Map.of("server", "field-kit", "lines", 5000),
                ManagementCaller.ANONYMOUS);

        assertThat(logs.message()).isEqualTo("Last 1000 line(s).");
        doThrow(new IllegalStateException("Stop the container before deleting the bundle"))
                .when(shipyardService).requireMutable("field-kit", "deleting");
        assertThatThrownBy(() -> tool("saip_shipyard_delete").approvalFor(Map.of("server", "field-kit")))
                .hasMessageContaining("Stop the container");
        verify(shipyardService, never()).delete(anyString());
    }

    @Test
    void stopAsksPerServerAndTearsDownOnlyTheContainer() {
        when(shipyardService.entry("field-kit"))
                .thenReturn(new BundleEntry("field-kit", null, Path.of("/tmp/field-kit"), request));
        when(shipyardService.entry("ghost")).thenThrow(new IllegalArgumentException("unknown server 'ghost'"));

        ManagementApproval approval = tool("saip_shipyard_stop").approvalFor(Map.of("server", "field-kit"));
        ManagementResult result = tool("saip_shipyard_stop").handle(Map.of("server", "field-kit"),
                ManagementCaller.ANONYMOUS);

        assertThat(approval.level()).isEqualTo(ApprovalLevel.WRITE);
        assertThat(approval.summary()).isEqualTo("Stop the container of 'field-kit'");
        assertThat(result.message()).isEqualTo("Stopped 'field-kit'.");
        verify(shipyardService).stop("field-kit");
        verify(shipyardService, never()).delete(anyString());
        assertThatThrownBy(() -> tool("saip_shipyard_stop").approvalFor(Map.of("server", "ghost")))
                .hasMessageContaining("unknown server 'ghost'");
    }

    @Test
    void targetsListEveryEngineWithItsDockerReachability() {
        DeployTarget local = DeployTarget.local();
        DeployTarget lab = DeployTarget.docker("lab", "lab-ctx", null, "lab.example.com",
                DeployTarget.Origin.CONFIGURATION);
        when(deployTargetService.targets()).thenReturn(List.of(local, lab));
        when(deployTargetService.check(local)).thenReturn(new DockerAvailability(true, true, "28.1.0"));
        when(deployTargetService.check(lab)).thenReturn(new DockerAvailability(true, false, null));

        ManagementResult result = tool("saip_shipyard_targets").handle(Map.of(), ManagementCaller.ANONYMOUS);

        assertThat(result.message()).isEqualTo("2 target(s).");
        TargetsData data = (TargetsData) result.data();
        assertThat(data.targets()).extracting(TargetData::name).containsExactly("local", "lab");
        TargetData first = data.targets().getFirst();
        assertThat(first.local()).isTrue();
        assertThat(first.dockerUp()).isTrue();
        assertThat(first.dockerVersion()).isEqualTo("28.1.0");
        TargetData second = data.targets().getLast();
        assertThat(second.local()).isFalse();
        assertThat(second.where()).contains("lab-ctx");
        assertThat(second.dockerCliFound()).isTrue();
        assertThat(second.dockerUp()).isFalse();
    }

    @Test
    void theGuideAndPromptPointAtTheProcedure() {
        String guide = ((TextResourceContents) contribution.resources().getFirst().readHandler()
                .apply(null, new ReadResourceRequest(ShipyardManagementContribution.GUIDE_URI)).contents().getFirst())
                .text();

        assertThat(guide).contains("saip_shipyard_validate", "saip_shipyard_ship", "saip_shipyard_run",
                "saip_shipyard_status", "host.docker.internal");
        assertThat(contribution.prompts().getFirst().prompt().name())
                .isEqualTo(ShipyardManagementContribution.PROMPT_NAME);
        assertThat(contribution.tools()).extracting(ManagementTool::name).allMatch(name -> name.startsWith("saip_shipyard_"))
                .hasSize(11);
    }

    private static RunPlan plan(DeployTarget target, boolean dockerUp) {
        return new RunPlan(target, false, new DockerAvailability(true, dockerUp, "29.3.1"), List.of(), List.of(),
                Map.of(), Optional.empty(), false, Optional.empty(), "saip-mcp/field-kit:0.1.0", "localhost:18290",
                "docker compose -f /b/field-kit/compose.yaml up -d --build");
    }

    @Test
    void listServersReportsExportedAndMissingBundlesWithTheirEndpoint() {
        BundleManifest manifest = mock(BundleManifest.class, RETURNS_DEEP_STUBS);
        when(manifest.server().version()).thenReturn("0.1.0");
        when(manifest.server().description()).thenReturn("field tools");
        when(manifest.contents().tools()).thenReturn(List.of("t-1", "t-2"));
        when(manifest.requires().models().modelFree()).thenReturn(true);
        BundleEntry entry = new BundleEntry("field-kit", manifest, Path.of("/b/field-kit"), request);
        when(shipyardService.servers()).thenReturn(List.of(new ServerSummary("field-kit", Optional.of(entry), true,
                null), new ServerSummary("gone-kit", Optional.empty(), false, "bundle folder is missing")));
        when(shipyardService.state("field-kit")).thenReturn(state(entry, DeployTarget.local(),
                ContainerState.RUNNING, Optional.empty()));

        ManagementResult result = tool("saip_shipyard_list_servers").handle(Map.of(), ManagementCaller.ANONYMOUS);

        ServersData data = (ServersData) result.data();
        assertThat(result.message()).isEqualTo("2 shipped server(s).");
        assertThat(data.servers()).hasSize(2);
        assertThat(data.servers().get(0)).satisfies(server -> {
            assertThat(server.name()).isEqualTo("field-kit");
            assertThat(server.version()).isEqualTo("0.1.0");
            assertThat(server.toolCount()).isEqualTo(2);
            assertThat(server.modelFree()).isTrue();
            assertThat(server.state()).isEqualTo("RUNNING");
            assertThat(server.endpoint()).isEqualTo("http://localhost:18290/mcp");
            assertThat(server.target()).isEqualTo("local");
            assertThat(server.outOfDate()).isTrue();
        });
        assertThat(data.servers().get(1)).satisfies(server -> {
            assertThat(server.name()).isEqualTo("gone-kit");
            assertThat(server.state()).isEqualTo("NOT_EXPORTED");
            assertThat(server.problem()).isEqualTo("bundle folder is missing");
        });
        verify(shipyardService, never()).state("gone-kit");
    }

    @Test
    void listShippableJoinsCustomAndBuiltInToolsWithProxiedAndKnowledgeChoices() {
        ToolSpec custom = new ToolSpec("c-1", "fieldNotes", "notes", List.of(), List.of(), "return 1;",
                CodeType.Javascript, null);
        ToolSpec builtIn = new ToolSpec("b-1", "dateMath", "dates", List.of(), List.of(), "return 1;",
                CodeType.Javascript, null);
        when(shipyardService.toolChoices(false)).thenReturn(new ToolChoices(List.of(custom), 2, 1,
                Map.of("c-1", "L1")));
        when(shipyardService.toolChoices(true)).thenReturn(new ToolChoices(List.of(builtIn), 0, 3,
                Map.of("b-1", "L0")));
        when(shipyardService.draft(null)).thenReturn(new FlowDraft(
                List.of(new McpComposition.Member("deepwiki", "read_wiki_structure", "wiki_structure", null, true, "")),
                Set.of(), RiskLevel.L5, List.of(new RagSource("pipe-1", "Advanced RAG", "handbook", true)),
                List.of(), List.of("c-1"), List.of("b-1"), List.of("ollama/qwen3.5:4b"), "ollama/nomic-embed-text"));

        ManagementResult result = tool("saip_shipyard_list_shippable").handle(Map.of(), ManagementCaller.ANONYMOUS);

        ShippableData data = (ShippableData) result.data();
        assertThat(result.message()).isEqualTo("2 tool(s), 1 proxied tool(s), 1 knowledge source(s) can be shipped.");
        assertThat(data.tools()).containsExactly(new ShippableTool("fieldNotes", "custom", "L1"),
                new ShippableTool("dateMath", "built-in", "L0"));
        assertThat(data.draftTools()).isEqualTo(2);
        assertThat(data.toolsMissingRequirements()).isEqualTo(4);
        assertThat(data.proxiedTools()).containsExactly(new ProxiedChoice("deepwiki", "read_wiki_structure",
                "wiki_structure", true));
        assertThat(data.knowledgeSources()).containsExactly(new KnowledgeSource("Advanced RAG", "pipe-1", "pipeline",
                "handbook"));
        assertThat(data.chatModels()).containsExactly("ollama/qwen3.5:4b");
        assertThat(data.embeddingModel()).isEqualTo("ollama/nomic-embed-text");
        assertThat(data.baseImage()).isEqualTo("ghcr.io/x/playground:v0.2.0-M14");
    }

    private static ServerState state(BundleEntry entry, DeployTarget target, ContainerState state,
            Optional<String> token) {
        return new ServerState(entry, target, new DockerAvailability(true, true, "29.3.1"),
                new ContainerStatus(state, 18290, List.of(), token.isPresent() ? "token" : "open"), 18290, token,
                false, List.of(), SourceIdentity.forShippedServer(entry.name(), target.name(), "test"));
    }

}
