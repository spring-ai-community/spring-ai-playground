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
package org.springaicommunity.playground.config;

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.console.ConsoleIdentity;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleAccess;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleLink;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ConsoleLaunchControllerTest {

    private final ShipyardService shipyardService = mock(ShipyardService.class);

    @SuppressWarnings("unchecked")
    private ConsoleLaunchController controller(ConsoleIdentity identity) {
        ObjectProvider<ShipyardService> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(this.shipyardService);
        return new ConsoleLaunchController(provider, identity);
    }

    private static MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/ui/console/cafe-desk");
        request.addHeader(HttpHeaders.HOST, "localhost:8282");
        return request;
    }

    @Test
    void theLaunchRedirectsToTheOneTimeLinkAndPassesThisAppAsTheWayBack() {
        when(this.shipyardService.consoleLink("cafe-desk", "http://localhost:8282")).thenReturn(
                new ConsoleLink("http://localhost:18282/ui/enter?code=one-time", true, 60, ConsoleAccess.TOKEN));

        ResponseEntity<String> response = controller(ConsoleIdentity.root()).launch("cafe-desk", request());

        assertThat(response.getStatusCode().value()).isEqualTo(302);
        assertThat(response.getHeaders().getFirst(HttpHeaders.LOCATION))
                .isEqualTo("http://localhost:18282/ui/enter?code=one-time");
        assertThat(response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(response.getHeaders().getFirst("Referrer-Policy")).isEqualTo("no-referrer");
    }

    @Test
    void aServerThatCannotBeOpenedShowsThePersonWhy() {
        when(this.shipyardService.consoleLink("cafe-desk", "http://localhost:8282")).thenThrow(
                new IllegalStateException("The console of 'cafe-desk' cannot be opened: Run the server first"));
        when(this.shipyardService.consoleLink("<b>nope</b>", "http://localhost:8282")).thenThrow(
                new IllegalArgumentException("No server named '<b>nope</b>'"));

        ResponseEntity<String> stopped = controller(ConsoleIdentity.root()).launch("cafe-desk", request());
        ResponseEntity<String> unknown = controller(ConsoleIdentity.root()).launch("<b>nope</b>", request());

        assertThat(stopped.getStatusCode().value()).isEqualTo(409);
        assertThat(stopped.getBody()).contains("Run the server first").contains("href=\"/shipyard\"");
        assertThat(unknown.getStatusCode().value()).isEqualTo(404);
        assertThat(unknown.getBody()).doesNotContain("<b>nope</b>").contains("&lt;b&gt;nope&lt;/b&gt;");
    }

    @Test
    void aShippedServerDoesNotLaunchOtherConsoles() {
        ResponseEntity<String> response = controller(ConsoleIdentity.shipped("cafe-desk", "0.2.0", null))
                .launch("bike-desk", request());

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        verifyNoInteractions(this.shipyardService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void anAppWithoutShipyardAnswersNotFoundInsteadOfFailing() {
        ObjectProvider<ShipyardService> noShipyard = mock(ObjectProvider.class);
        when(noShipyard.getIfAvailable()).thenReturn(null);

        ResponseEntity<String> response = new ConsoleLaunchController(noShipyard, ConsoleIdentity.root())
                .launch("cafe-desk", request());

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody()).contains("href=\"/shipyard\"");
    }

}
