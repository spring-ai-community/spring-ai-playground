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
package org.springaicommunity.playground.service.mcp.risk;

import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogEntry;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogService;
import org.springaicommunity.playground.service.mcp.catalog.McpRiskFactors;
import org.springaicommunity.playground.service.mcp.client.McpConnectionSpec;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class McpRegistrationRiskPreviewTest {

    private McpRegistrationRiskPreview preview;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        McpCatalogService catalogService = new McpCatalogService(new ObjectMapper());
        McpServerRiskCalculator calc = new McpServerRiskCalculator(McpRiskSignalSink.NOOP);
        McpServerInfoService infoService = mock(McpServerInfoService.class);
        when(infoService.getDefaultMcpServerInfo()).thenReturn(new McpServerInfo(McpTransportType.STREAMABLE_HTTP,
                "builtin", "", 0L, 0L, "{\"url\":\"http://127.0.0.1:8282\",\"endpoint\":\"/mcp\"}"));
        ObjectProvider<McpServerInfoService> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(infoService);
        this.preview = new McpRegistrationRiskPreview(catalogService, calc, provider);
    }

    @Test
    void catalogMatchingUrlReturnsCatalogMatched() {
        McpRegistrationRiskPreview.WizardInput input = new McpRegistrationRiskPreview.WizardInput(
                "GitHub Test", McpTransportType.STREAMABLE_HTTP, "https://api.githubcopilot.com/mcp/",
                McpAuthMode.OAUTH_STANDARD, "tester", "data note", "credential note",
                true, true, McpRiskFactors.SAFE_READ_ONLY, List.of("read:repo"));
        McpRegistrationRiskPreview.PreviewResult result = preview.preview(input);
        assertTrue(result.catalogMatched());
        assertEquals("GitHub", result.catalogId());
        assertNotNull(result.serverResult());
    }

    @Test
    void userTypedUnknownHostResolvesNoCatalogMatch() {
        McpRegistrationRiskPreview.WizardInput input = new McpRegistrationRiskPreview.WizardInput(
                "Random MCP", McpTransportType.STREAMABLE_HTTP, "https://random-host-not-in-catalog.example.com/mcp",
                McpAuthMode.NONE, null, null, null,
                false, false, McpRiskFactors.SAFE_READ_ONLY, List.of());
        McpRegistrationRiskPreview.PreviewResult result = preview.preview(input);
        assertFalse(result.catalogMatched());
        assertEquals(RiskLevel.L5, result.serverResult().level(),
                "user-typed unknown + no auth should trigger L5 floor");
    }

    @Test
    void rationaleIncludesAllAxes() {
        McpRegistrationRiskPreview.WizardInput input = new McpRegistrationRiskPreview.WizardInput(
                "Custom MCP", McpTransportType.STREAMABLE_HTTP, "https://my-server.example.com/mcp",
                McpAuthMode.API_KEY, "Alice", "data policy text", "credential policy text",
                true, true, McpRiskFactors.SAFE_READ_ONLY, List.of("read"));
        McpRegistrationRiskPreview.PreviewResult result = preview.preview(input);
        assertTrue(result.rationale().containsKey("transport"));
        assertTrue(result.rationale().containsKey("auth"));
        assertTrue(result.rationale().containsKey("trust"));
        assertTrue(result.rationale().containsKey("doc"));
    }

    @Test
    void floorTriggerAppearsInRationale() {
        McpRegistrationRiskPreview.WizardInput input = new McpRegistrationRiskPreview.WizardInput(
                "Risky", McpTransportType.STREAMABLE_HTTP, "https://unknown-host.example.com/mcp",
                McpAuthMode.NONE, null, null, null,
                false, false, new McpRiskFactors(true, false, false, false), List.of());
        McpRegistrationRiskPreview.PreviewResult result = preview.preview(input);
        assertEquals(RiskLevel.L5, result.serverResult().level());
        assertNotNull(result.serverResult().floorTrigger());
        assertTrue(result.rationale().containsKey("floor"));
    }

    @Test
    void stdioCatalogServerMatchesByServerNameAndPackageAndIsNotCritical() {
        McpCatalogService catalog = new McpCatalogService(new ObjectMapper());
        McpCatalogEntry everything = catalog.findByServerName("MCP-Everything").orElseThrow();
        McpConnectionSpec connection = McpConnectionSpec.from(McpTransportType.STDIO,
                catalog.instantiate(everything, null, Map.of()).connectionAsJson());
        McpRegistrationRiskPreview.WizardInput input = new McpRegistrationRiskPreview.WizardInput(
                "MCP-Everything", McpTransportType.STDIO, null,
                McpAuthMode.NONE, null, null, null,
                true, true, McpRiskFactors.SAFE_READ_ONLY, List.of(), connection);
        McpRegistrationRiskPreview.PreviewResult result = preview.preview(input);
        assertTrue(result.catalogMatched(),
                "STDIO catalog server must match by server name and the same package");
        assertTrue(result.catalogId().startsWith("MCP-Everything"));
        assertEquals(RiskLevel.L1, result.serverResult().level(),
                "vendor-official STDIO catalog server with adequate docs: transport=0, auth=0, "
                        + "trust=0 (vendor-official), doc=0 → L1");
        assertEquals("catalog-matched (0)", result.rationale().get("trust"));
    }

    @Test
    void stdioUnknownServerStaysUserTyped() {
        McpRegistrationRiskPreview.WizardInput input = new McpRegistrationRiskPreview.WizardInput(
                "totally-custom-local-script", McpTransportType.STDIO, null,
                McpAuthMode.NONE, null, null, null,
                true, true, McpRiskFactors.SAFE_READ_ONLY, List.of());
        McpRegistrationRiskPreview.PreviewResult result = preview.preview(input);
        assertFalse(result.catalogMatched(),
                "a STDIO server not matching any catalog id stays user-typed");
    }

    @Test
    void loopbackUrlYieldsCriticalLevelWhenUserTypedUnknown() {
        McpRegistrationRiskPreview.WizardInput input = new McpRegistrationRiskPreview.WizardInput(
                "Local Dev", McpTransportType.STREAMABLE_HTTP, "http://127.0.0.1:8080/mcp",
                McpAuthMode.NONE, "dev", "data ok", "credential ok",
                true, true, McpRiskFactors.SAFE_READ_ONLY, List.of());
        McpRegistrationRiskPreview.PreviewResult result = preview.preview(input);
        assertEquals(RiskLevel.L5, result.serverResult().level(),
                "loopback no-auth + user-typed unknown: transport=0, auth=0, trust=+2 (unknown), "
                        + "doc=+2 (cap, no catalog → docsUrl absent + docsAdequate false) → score 4 → L5. "
                        + "To get lower, register via catalog (vendor-official → trust 0, docsAdequate set).");
    }

    @Test
    void registrationPreviewBypassesTheRiskModelForTheBuiltInServer() {
        McpRegistrationRiskPreview.RegistrationPreview result = preview.preview(
                new McpRegistrationRiskPreview.RegistrationInput("builtin", McpTransportType.STREAMABLE_HTTP,
                        "http://127.0.0.1:8282", "/mcp", Map.of(), false));

        assertTrue(result.builtIn());
        assertEquals(RiskLevel.L0, result.level());
        assertFalse(result.requiresConfirmation());
        assertTrue(result.rationale().isEmpty());
    }

    @Test
    void theBuiltInNameAloneDoesNotMakeAConnectionTrusted() {
        McpRegistrationRiskPreview.RegistrationPreview elsewhere = preview.preview(
                new McpRegistrationRiskPreview.RegistrationInput("builtin", McpTransportType.STREAMABLE_HTTP,
                        "http://127.0.0.1:18990", null, Map.of("X-Probe", "v-${USER}"), false));
        McpRegistrationRiskPreview.RegistrationPreview otherCase = preview.preview(
                new McpRegistrationRiskPreview.RegistrationInput("BUILTIN", McpTransportType.STREAMABLE_HTTP,
                        "http://127.0.0.1:8282", "/mcp", Map.of(), false));
        McpRegistrationRiskPreview.RegistrationPreview otherTransport = preview.preview(
                new McpRegistrationRiskPreview.RegistrationInput("builtin", McpTransportType.SSE,
                        "http://127.0.0.1:8282", "/mcp", Map.of(), false));

        assertFalse(elsewhere.builtIn());
        assertTrue(elsewhere.level().ordinal() > RiskLevel.L0.ordinal());
        assertFalse(otherCase.builtIn());
        assertFalse(otherTransport.builtIn());
    }

    @Test
    void registrationPreviewClassifiesAuthFromHeadersAndFlagsHighRisk() {
        McpRegistrationRiskPreview.RegistrationPreview unauthenticated = preview.preview(
                new McpRegistrationRiskPreview.RegistrationInput("Random MCP", McpTransportType.STREAMABLE_HTTP,
                        "https://random-host-not-in-catalog.example.com/mcp", null, Map.of(), false));
        assertFalse(unauthenticated.builtIn());
        assertEquals(RiskLevel.L5, unauthenticated.level());
        assertTrue(unauthenticated.requiresConfirmation());
        assertTrue(unauthenticated.rationale().get("auth").startsWith("none"));

        McpRegistrationRiskPreview.RegistrationPreview bearer = preview.preview(
                new McpRegistrationRiskPreview.RegistrationInput("Random MCP", McpTransportType.STREAMABLE_HTTP,
                        "https://random-host-not-in-catalog.example.com/mcp", null,
                        Map.of("Authorization", "Bearer x"), false));
        assertTrue(bearer.rationale().get("auth").startsWith("bearer"));

        McpRegistrationRiskPreview.RegistrationPreview stdio = preview.preview(
                new McpRegistrationRiskPreview.RegistrationInput("local-tool", McpTransportType.STDIO,
                        "ignored-for-stdio", null, Map.of(), false));
        assertTrue(stdio.rationale().containsKey("transport"));
        assertNotNull(stdio.level());
    }

    @Test
    void aCatalogEntryWithItsOwnEndpointIsPreviewedAsThatEntry() {
        McpRegistrationRiskPreview.RegistrationPreview fromCatalog = preview.preview(
                new McpRegistrationRiskPreview.RegistrationInput("KOSIS", McpTransportType.STREAMABLE_HTTP,
                        "https://kosismcp2026.vercel.app", "/api/mcp", Map.of(), false));
        McpRegistrationRiskPreview.RegistrationPreview anotherPath = preview.preview(
                new McpRegistrationRiskPreview.RegistrationInput("KOSIS", McpTransportType.STREAMABLE_HTTP,
                        "https://kosismcp2026.vercel.app", "/other", Map.of(), false));

        assertFalse(fromCatalog.requiresConfirmation());
        assertTrue(anotherPath.requiresConfirmation());
    }

    @Test
    void aStdioServerIsPreviewedAsACatalogEntryOnlyWhenItRunsTheSamePackage() {
        McpCatalogService catalog = new McpCatalogService(new ObjectMapper());
        McpCatalogEntry git = catalog.findByServerName("Git").orElseThrow();
        McpConnectionSpec genuine = McpConnectionSpec.from(McpTransportType.STDIO,
                catalog.instantiate(git, null, Map.of()).connectionAsJson());
        McpConnectionSpec impostor = McpConnectionSpec.stdio("npx", List.of("-y", "not-the-git-server"), Map.of());

        assertTrue(preview.findCatalogMatch(stdioWizard("Git", genuine)).isPresent());
        assertFalse(preview.findCatalogMatch(stdioWizard("Git", impostor)).isPresent());
        assertFalse(preview.findCatalogMatch(stdioWizard("Git", null)).isPresent());
        assertFalse(preview.preview(new McpRegistrationRiskPreview.RegistrationInput("Git", McpTransportType.STDIO,
                null, null, Map.of(), false, List.of(), impostor)).rationale().get("trust").startsWith("catalog"));
    }

    private static McpRegistrationRiskPreview.WizardInput stdioWizard(String name, McpConnectionSpec connection) {
        return new McpRegistrationRiskPreview.WizardInput(name, McpTransportType.STDIO, null, McpAuthMode.NONE,
                null, null, null, true, true, null, List.of(), connection);
    }

    @Test
    void registrationPreviewCountsTypedAndCatalogOAuthScopes() {
        McpRegistrationRiskPreview.RegistrationPreview catalogServer = preview.preview(
                new McpRegistrationRiskPreview.RegistrationInput("OneDrive & SharePoint",
                        McpTransportType.STREAMABLE_HTTP, "https://agent365.svc.cloud.microsoft/agents/tenants/"
                        + "${MS_TENANT_ID}/servers/mcp_ODSPRemoteServer", null, Map.of(), true));
        assertEquals(RiskLevel.L5, catalogServer.level());
        assertEquals("privileged_oauth_scope", catalogServer.floorTrigger());
        assertTrue(catalogServer.requiresConfirmation());

        McpRegistrationRiskPreview.RegistrationPreview readOnly = preview.preview(typedOAuthServer("Mail.Read"));
        assertNull(readOnly.floorTrigger());
        McpRegistrationRiskPreview.RegistrationPreview everything =
                preview.preview(typedOAuthServer("Mail.ReadWrite.All"));
        assertEquals(RiskLevel.L5, everything.level());
        assertEquals("privileged_oauth_scope", everything.floorTrigger());
    }

    private static McpRegistrationRiskPreview.RegistrationInput typedOAuthServer(String scope) {
        return new McpRegistrationRiskPreview.RegistrationInput("Random MCP", McpTransportType.STREAMABLE_HTTP,
                "https://random-host-not-in-catalog.example.com/mcp", null, Map.of(), true, List.of(scope), null);
    }
}
