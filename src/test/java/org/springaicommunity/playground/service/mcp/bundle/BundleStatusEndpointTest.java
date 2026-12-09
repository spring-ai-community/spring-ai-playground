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
import org.springaicommunity.playground.config.UiProperties;
import org.springaicommunity.playground.service.PersistenceServiceInterface;
import org.springaicommunity.playground.service.console.ConsoleAccessService;
import org.springaicommunity.playground.service.console.ConsoleAccessService.Mode;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BundleStatusEndpointTest {

    private final BundleDependencyMonitor monitor = mock(BundleDependencyMonitor.class);
    private final ConsoleAccessService accessService = mock(ConsoleAccessService.class);

    private String uiAccess(Boolean uiEnabled, Mode mode) {
        when(this.monitor.status()).thenReturn(new BundleDependencyMonitor.Status(true, "cafe-desk", List.of()));
        when(this.accessService.mode()).thenReturn(mode);
        return new BundleStatusEndpoint(this.monitor, new UiProperties(uiEnabled, null), this.accessService)
                .status().uiAccess();
    }

    @Test
    void theStatusTellsTheAppThatShippedTheServerHowItsScreensAreReached() {
        assertThat(uiAccess(null, Mode.OPEN)).isEqualTo("open");
        assertThat(uiAccess(true, Mode.TOKEN)).isEqualTo("token");
        assertThat(uiAccess(false, Mode.TOKEN)).isEqualTo("off");
    }

    @Test
    void aStatusFromAnOlderImageHasNoUiAccess() throws Exception {
        BundleDependencyMonitor.Status older = PersistenceServiceInterface.OBJECT_MAPPER.readValue(
                "{\"serving\":true,\"server\":\"cafe-desk\",\"dependencies\":[]}",
                        BundleDependencyMonitor.Status.class);

        assertThat(older.uiAccess()).isNull();
        assertThat(older.serving()).isTrue();
    }

}
