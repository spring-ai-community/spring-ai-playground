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

import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogEntry;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogService;
import org.springaicommunity.playground.service.mcp.catalog.McpRiskFactors;
import org.springaicommunity.playground.service.mcp.catalog.McpTrustSignal;
import org.springaicommunity.playground.service.mcp.client.McpConnectionSpec;
import org.springaicommunity.playground.service.mcp.client.McpEndpointPath;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
public class McpRegistrationRiskPreview {

    private final McpCatalogService catalogService;
    private final McpServerRiskCalculator serverCalc;
    private final ObjectProvider<McpServerInfoService> serverInfoServiceProvider;

    public McpRegistrationRiskPreview(McpCatalogService catalogService, McpServerRiskCalculator serverCalc,
            ObjectProvider<McpServerInfoService> serverInfoServiceProvider) {
        this.catalogService = catalogService;
        this.serverCalc = serverCalc;
        this.serverInfoServiceProvider = serverInfoServiceProvider;
    }

    public record RegistrationInput(
            String serverName,
            McpTransportType transport,
            String url,
            String endpoint,
            Map<String, String> headers,
            boolean oauthEnabled,
            List<String> oauthScopes,
            McpConnectionSpec stdioConnection) {

        public RegistrationInput {
            oauthScopes = oauthScopes == null ? List.of() : List.copyOf(oauthScopes);
            headers = headers == null ? Map.of() : new LinkedHashMap<>(headers);
        }

        public RegistrationInput(String serverName, McpTransportType transport, String url, String endpoint,
                Map<String, String> headers, boolean oauthEnabled) {
            this(serverName, transport, url, endpoint, headers, oauthEnabled, List.of(), null);
        }
    }

    public record RegistrationPreview(RiskLevel level, String floorTrigger, Map<String, String> rationale,
            boolean builtIn) {

        public RegistrationPreview {
            if (level == null) level = RiskLevel.L1;
            rationale = rationale == null ? Map.of() : new LinkedHashMap<>(rationale);
        }

        public boolean requiresConfirmation() {
            return this.level.ordinal() >= RiskLevel.L4.ordinal();
        }
    }

    public RegistrationPreview preview(RegistrationInput input) {
        if (isBuiltIn(input)) return new RegistrationPreview(RiskLevel.L0, null, Map.of(), true);
        String url = input.transport() == McpTransportType.STDIO ? null
                : McpEndpointPath.address(input.url(), input.endpoint());
        WizardInput wizard = new WizardInput(input.serverName(), input.transport(), url,
                McpAuthClassifier.fromHeaders(input.headers(), input.oauthEnabled()),
                null, null, null, true, true, null, input.oauthScopes(), input.stdioConnection());
        PreviewResult result = preview(wizard);
        return new RegistrationPreview(result.serverResult().level(), result.serverResult().floorTrigger(),
                result.rationale(), false);
    }

    public boolean isBuiltIn(RegistrationInput input) {
        McpServerInfoService infoService = this.serverInfoServiceProvider.getIfAvailable();
        McpServerInfo builtIn = infoService == null ? null : infoService.getDefaultMcpServerInfo();
        if (builtIn == null || !builtIn.serverName().equals(input.serverName())
                || builtIn.mcpTransportType() != input.transport()) {
            return false;
        }
        McpConnectionSpec spec = McpConnectionSpec.from(builtIn.mcpTransportType(), builtIn.connectionAsJson());
        String builtInAddress = normalizedAddress(McpEndpointPath.address(spec.url(), spec.endpoint()));
        return builtInAddress != null
                && builtInAddress.equals(normalizedAddress(McpEndpointPath.address(input.url(), input.endpoint())));
    }

    private static String normalizedAddress(String address) {
        if (address == null || address.isBlank()) return null;
        String trimmed = address.trim().toLowerCase(Locale.ROOT);
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    public record WizardInput(
            String displayName,
            McpTransportType transport,
            String url,
            McpAuthMode authMode,
            String maintainerName,
            String dataHandlingPolicyText,
            String credentialStoragePolicyText,
            boolean toolsHaveDescription,
            boolean toolsHaveInputSchema,
            McpRiskFactors aggregateRiskFactors,
            List<String> oauthScopes,
            McpConnectionSpec stdioConnection) {

        public WizardInput(String displayName, McpTransportType transport, String url, McpAuthMode authMode,
                String maintainerName, String dataHandlingPolicyText, String credentialStoragePolicyText,
                boolean toolsHaveDescription, boolean toolsHaveInputSchema, McpRiskFactors aggregateRiskFactors,
                List<String> oauthScopes) {
            this(displayName, transport, url, authMode, maintainerName, dataHandlingPolicyText,
                    credentialStoragePolicyText, toolsHaveDescription, toolsHaveInputSchema, aggregateRiskFactors,
                    oauthScopes, null);
        }
    }

    public record PreviewResult(
            McpServerRiskCalculator.Result serverResult,
            Set<McpTrustSignal> resolvedTrustSignals,
            boolean catalogMatched,
            String catalogId,
            Map<String, String> rationale) {}

    public PreviewResult preview(WizardInput input) {
        Optional<McpCatalogEntry> catalogMatch = findCatalogMatch(input);
        Set<McpTrustSignal> trust = resolveTrustSignals(input, catalogMatch);
        boolean userTyped = catalogMatch.isEmpty();
        boolean userTypedKnownPattern = userTyped && hostMatchesKnownCatalog(input.url());

        boolean docsUrlPresent = catalogMatch.map(e -> notBlank(e.docsUrl())).orElse(false);
        boolean docsAdequate = catalogMatch.map(McpCatalogEntry::docsAdequate).orElse(false);
        boolean recentlyUsed = true;
        McpServerRiskCalculator.DocCompleteness doc = new McpServerRiskCalculator.DocCompleteness(
                docsUrlPresent, docsAdequate, recentlyUsed);

        McpServerRiskCalculator.Inputs calcInputs = new McpServerRiskCalculator.Inputs(
                catalogMatch.map(McpCatalogEntry::id).orElse(input.displayName()),
                input.displayName(),
                input.transport(),
                input.url(),
                input.authMode(),
                trust,
                userTyped,
                userTypedKnownPattern,
                doc,
                input.aggregateRiskFactors() == null ? McpRiskFactors.SAFE_READ_ONLY : input.aggregateRiskFactors(),
                McpRiskInputsResolver.resolveOauthScopes(
                        input.oauthScopes() == null ? List.of() : input.oauthScopes(), catalogMatch.orElse(null)));

        McpServerRiskCalculator.Result result = serverCalc.compute(calcInputs);

        Map<String, String> rationale = buildRationale(input, catalogMatch.isPresent(), result);
        return new PreviewResult(result, trust, catalogMatch.isPresent(),
                catalogMatch.map(McpCatalogEntry::id).orElse(null), rationale);
    }

    Optional<McpCatalogEntry> findCatalogMatch(WizardInput input) {
        if (input.transport() == McpTransportType.STDIO) {
            if (!notBlank(input.displayName()) || input.stdioConnection() == null) return Optional.empty();
            return catalogService.findByConnection(new McpServerInfo(McpTransportType.STDIO,
                    input.displayName().trim(), "", 0L, 0L, input.stdioConnection().toJson()));
        }
        if (input.url() == null || input.transport() == null) return Optional.empty();
        String connectionJson = McpConnectionSpec.http(input.transport(), input.url(), "", Map.of(), null).toJson();
        return catalogService.findByConnection(new McpServerInfo(input.transport(),
                notBlank(input.displayName()) ? input.displayName().trim() : "", "", 0L, 0L, connectionJson));
    }

    Set<McpTrustSignal> resolveTrustSignals(WizardInput input, Optional<McpCatalogEntry> catalogMatch) {
        if (catalogMatch.isPresent()) {
            return McpTrustSignal.parseAll(catalogMatch.get().trustSignals());
        }
        return Set.of();
    }

    boolean hostMatchesKnownCatalog(String url) {
        if (url == null) return false;
        String host = McpHostClassifier.extractHost(url);
        if (host == null) return false;
        for (McpCatalogEntry entry : catalogService.getCatalog()) {
            for (McpCatalogEntry.TransportSpec transport : entry.transports()) {
                String catalogHost = McpHostClassifier.extractHost(transport.urlTemplate());
                if (catalogHost != null && catalogHost.equalsIgnoreCase(host)) return true;
            }
        }
        return false;
    }

    Map<String, String> buildRationale(WizardInput input, boolean catalogMatched,
            McpServerRiskCalculator.Result result) {
        Map<String, String> rationale = new LinkedHashMap<>();
        McpHostClassifier.HostClass hostClass = McpHostClassifier.classify(input.transport(), input.url());
        rationale.put("transport", hostClass.name().toLowerCase() + " ("
                + result.axisScores().getOrDefault(McpServerRiskCalculator.AXIS_TRANSPORT, 0) + ")");
        rationale.put("auth", input.authMode().name().toLowerCase() + " ("
                + result.axisScores().getOrDefault(McpServerRiskCalculator.AXIS_AUTH, 0) + ")");
        rationale.put("trust", (catalogMatched ? "catalog-matched" : "user-typed") + " ("
                + result.axisScores().getOrDefault(McpServerRiskCalculator.AXIS_TRUST, 0) + ")");
        rationale.put("doc", "completeness penalty ("
                + result.axisScores().getOrDefault(McpServerRiskCalculator.AXIS_DOC, 0) + ")");
        if (result.floorTrigger() != null) {
            rationale.put("floor", result.floorTrigger() + " → " + RiskLevel.L5);
        }
        return rationale;
    }

    static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
