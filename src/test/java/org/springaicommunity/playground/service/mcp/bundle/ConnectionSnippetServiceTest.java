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
package org.springaicommunity.playground.service.mcp.bundle;

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.mcp.bundle.BundleRegistryService.BundleEntry;
import org.springaicommunity.playground.service.mcp.bundle.DeployTarget.Origin;
import org.springaicommunity.playground.service.mcp.connect.AddToAiProperties;
import org.springaicommunity.playground.service.mcp.connect.AddToAiTarget;
import org.springaicommunity.playground.service.mcp.risk.CanonicalHasher;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ConnectionSnippetServiceTest {

    private final ConnectionSnippetService service = new ConnectionSnippetService(
            new AddToAiProperties(null));

    @Test
    void publishStepsOnTheLocalTargetUsePlainDocker() {
        String steps = this.service.publishSteps(entry(), DeployTarget.local(), false);

        assertThat(steps.lines()).containsExactly(
                "cd '/bundles/qa-remote'",
                "docker build --label io.modelcontextprotocol.server.name=io.github.OWNER/qa-remote"
                        + " -t ghcr.io/OWNER/qa-remote:0.1.0 .",
                "docker push ghcr.io/OWNER/qa-remote:0.1.0",
                "mcp-publisher login github",
                "mcp-publisher publish");
    }

    @Test
    void publishStepsOnARemoteTargetAddressTheEngineThatHoldsTheImage() {
        DeployTarget remote = DeployTarget.docker("build-box", null, "tcp://10.0.0.5:2376", null, Origin.ADDED);

        String steps = this.service.publishSteps(entry(), remote, false);

        assertThat(steps.lines()).startsWith(
                "cd '/bundles/qa-remote'",
                "docker --host tcp://10.0.0.5:2376 build --label"
                        + " io.modelcontextprotocol.server.name=io.github.OWNER/qa-remote"
                        + " -t ghcr.io/OWNER/qa-remote:0.1.0 .",
                "docker --host tcp://10.0.0.5:2376 push ghcr.io/OWNER/qa-remote:0.1.0");
    }

    @Test
    void aBundleFolderWithSpacesOrQuotesIsQuotedForBashAndPowerShell() {
        assertThat(ConnectionSnippetService.shellQuote("/Users/Jo Ann/it's here", false))
                .isEqualTo("'/Users/Jo Ann/it'\\''s here'");
        assertThat(ConnectionSnippetService.shellQuote("C:\\Users\\Jo Ann\\it's here", true))
                .isEqualTo("'C:\\Users\\Jo Ann\\it''s here'");
    }

    @Test
    void addToAiTargetNamesTheServerItsEndpointAndTheTokenItRequires() {
        DeployTarget remote = DeployTarget.docker("build-box", null, "tcp://10.0.0.5:2376", null, Origin.ADDED);

        AddToAiTarget locked = this.service.addToAiTarget(entry().manifest(), remote, 18400, Optional.of("secret"));
        AddToAiTarget open = this.service.addToAiTarget(entry().manifest(), DeployTarget.local(), 18400,
                Optional.of(" "));

        assertThat(locked.name()).isEqualTo("qa-remote");
        assertThat(locked.url()).isEqualTo("http://10.0.0.5:18400/mcp");
        assertThat(locked.bearerToken()).contains("secret");
        assertThat(locked.tokenRequired()).isTrue();
        assertThat(open.url()).isEqualTo("http://localhost:18400/mcp");
        assertThat(open.bearerToken()).isEmpty();
        assertThat(open.tokenRequired()).isFalse();
        assertThat(new ConnectionSnippetService(new AddToAiProperties(false))
                .addToAiTarget(entry().manifest(), DeployTarget.local(), 18400, Optional.empty()).appIcons())
                .isFalse();
    }

    private static BundleEntry entry() {
        BundleManifest manifest = new BundleManifest(BundleManifest.CURRENT_BUNDLE_VERSION,
                new BundleManifest.Server("qa-remote", "d", "0.1.0"),
                new BundleManifest.Requires("0.2.0", List.of(), new BundleManifest.Models(null, null), List.of()),
                new BundleManifest.Contents(List.of(), null, null, null),
                new BundleManifest.Risk("L0", List.of()),
                new BundleManifest.Integrity(CanonicalHasher.MCP_TOOL_SCHEME, Map.of(), Map.of()),
                new BundleManifest.Provenance("test", "now"));
        return new BundleEntry("qa-remote", manifest, Path.of("/bundles/qa-remote"), null);
    }

}
