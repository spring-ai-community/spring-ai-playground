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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = { "server.address=127.0.0.1", "vaadin.productionMode=true",
                "management.endpoint.shutdown.access=unrestricted",
                "management.endpoints.web.exposure.include=health,shutdown",
                "spring.ai.playground.desktop.shutdown-token=launcher-shutdown-token" })
class SecurityFilterChainTest {

    private static final String PAGE_ORIGIN = "https://attacker.example";

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return this.client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder to(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + this.port + path));
    }

    private HttpRequest.Builder shutdown() {
        return to("/actuator/shutdown").POST(HttpRequest.BodyPublishers.noBody());
    }

    @Test
    void shutdownIsRefusedWithoutTheLauncherTokenWithAWrongOneAndFromAWebPage() throws Exception {
        HttpResponse<String> withoutToken = send(shutdown());
        HttpResponse<String> wrongToken = send(shutdown().header(ShutdownRequestFilter.TOKEN_HEADER, "guess"));
        HttpResponse<String> fromAPage = send(shutdown()
                .header(ShutdownRequestFilter.TOKEN_HEADER, "launcher-shutdown-token")
                .header(HttpHeaders.ORIGIN, PAGE_ORIGIN));

        assertThat(withoutToken.statusCode()).isEqualTo(403);
        assertThat(wrongToken.statusCode()).isEqualTo(403);
        assertThat(fromAPage.statusCode()).isEqualTo(403);
        assertThat(send(to("/actuator/health").GET()).statusCode()).as("the server is still up").isEqualTo(200);
    }

    @Test
    void anOpenServerRefusesAWebPageOfAnotherOriginOnItsMcpEndpoint() throws Exception {
        HttpResponse<String> preflight = send(to("/mcp").method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header(HttpHeaders.ORIGIN, PAGE_ORIGIN)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"));
        HttpResponse<String> call = send(to("/mcp").POST(HttpRequest.BodyPublishers.ofString("{}"))
                .header(HttpHeaders.ORIGIN, PAGE_ORIGIN)
                .header(HttpHeaders.CONTENT_TYPE, "application/json"));

        assertThat(preflight.statusCode()).isEqualTo(403);
        assertThat(preflight.headers().firstValue(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEmpty();
        assertThat(call.statusCode()).isEqualTo(403);
        assertThat(call.headers().firstValue(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEmpty();
    }

    @Test
    void anOpenServerStillAnswersCallersThatAreNotWebPagesOfAnotherOrigin() throws Exception {
        HttpResponse<String> withoutOrigin = send(to("/mcp").POST(HttpRequest.BodyPublishers.ofString("{}"))
                .header(HttpHeaders.CONTENT_TYPE, "application/json"));
        HttpResponse<String> sameOrigin = send(to("/mcp").POST(HttpRequest.BodyPublishers.ofString("{}"))
                .header(HttpHeaders.ORIGIN, "http://127.0.0.1:" + this.port)
                .header(HttpHeaders.CONTENT_TYPE, "application/json"));

        assertThat(withoutOrigin.statusCode()).isNotIn(401, 403);
        assertThat(sameOrigin.statusCode()).isNotIn(401, 403);
    }
}
