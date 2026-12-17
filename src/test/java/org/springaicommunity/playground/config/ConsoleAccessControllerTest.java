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
import org.springaicommunity.playground.service.PersistenceServiceInterface;
import org.springaicommunity.playground.service.console.ConsoleAccessService;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = { "server.address=127.0.0.1", "vaadin.productionMode=true",
                "spring.ai.playground.mcp-server.auth-token=console-token-123",
                "spring.ai.playground.ui.access=token" })
class ConsoleAccessControllerTest {

    private static final String TOKEN = "console-token-123";

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    @Test
    void screensRedirectToTheLoginPageUntilATokenOrAHandoffOpensASession() throws Exception {
        HttpResponse<String> deepLink = get("/agentic-chat?conv=Chat-12", null);
        assertThat(deepLink.statusCode()).isEqualTo(302);
        assertThat(deepLink.headers().firstValue(HttpHeaders.LOCATION)).hasValueSatisfying(location ->
                assertThat(location).endsWith("/ui/login?next=%2Fagentic-chat%3Fconv%3DChat-12"));
        assertThat(get("/ui/console/any-server", null).statusCode()).as("launch is locked on a locked app")
                .isEqualTo(302);
        assertThat(get("/ui/login?next=/%09/evil.example/x", null).body())
                .contains("name=\"next\" value=\"/\"");

        HttpResponse<String> locked = get("/", null);
        assertThat(locked.statusCode()).isEqualTo(302);
        assertThat(locked.headers().firstValue(HttpHeaders.LOCATION)).hasValueSatisfying(location ->
                assertThat(location).endsWith("/ui/login?next=%2F"));

        HttpResponse<String> loginPage = get("/ui/login?next=/observability", null);
        assertThat(loginPage.statusCode()).isEqualTo(200);
        assertThat(loginPage.body()).contains("Bearer token").contains("name=\"next\" value=\"/observability\"");

        HttpResponse<String> wrong = post("/ui/login", "token=nope&next=%2F", "application/x-www-form-urlencoded",
                null);
        assertThat(wrong.statusCode()).isEqualTo(401);
        assertThat(wrong.body()).contains("does not match");
        assertThat(wrong.headers().firstValue(HttpHeaders.SET_COOKIE)).isEmpty();

        HttpResponse<String> right = post("/ui/login", "token=" + TOKEN + "&next=%2Fobservability",
                "application/x-www-form-urlencoded", null);
        assertThat(right.statusCode()).isEqualTo(302);
        assertThat(right.headers().firstValue(HttpHeaders.LOCATION)).hasValueSatisfying(location ->
                assertThat(location).endsWith("/observability"));
        String cookie = sessionCookie(right);
        assertThat(cookie).contains("HttpOnly").contains("SameSite=Lax").doesNotContain("Max-Age");

        HttpResponse<String> opened = get("/", cookie.split(";")[0]);
        assertThat(opened.statusCode()).as("the gate lets the screen request through").isNotIn(302, 401);
    }

    @Test
    void theHandoffNeedsTheBearerTokenAndItsCodeOpensExactlyOnce() throws Exception {
        assertThat(post("/ui/handoff", "{}", "application/json", null).statusCode()).isEqualTo(401);
        HttpResponse<String> wrongToken = post("/ui/handoff", "{}", "application/json", "Bearer not-the-token");
        assertThat(wrongToken.statusCode()).isEqualTo(401);
        assertThat(wrongToken.body()).doesNotContain(ConsoleAccessService.HANDOFF_CODE + "\"");

        HttpResponse<String> handoff = post("/ui/handoff", "{\"backUrl\":\"http://localhost:8282\"}",
                "application/json", "Bearer " + TOKEN);
        assertThat(handoff.statusCode()).isEqualTo(200);
        Map<String, Object> fields = PersistenceServiceInterface.OBJECT_MAPPER.readValue(handoff.body(),
                PersistenceServiceInterface.MAP_TYPE_REFERENCE);
        String url = fields.get(ConsoleAccessService.HANDOFF_URL).toString();
        assertThat(url).startsWith("http://127.0.0.1:" + this.port + "/ui/enter?code=").doesNotContain(TOKEN);
        assertThat(fields.get(ConsoleAccessService.HANDOFF_EXPIRES)).isEqualTo(60);

        HttpResponse<String> entered = this.client.send(HttpRequest.newBuilder(URI.create(url)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(entered.statusCode()).isEqualTo(302);
        assertThat(entered.headers().firstValue(HttpHeaders.LOCATION)).hasValueSatisfying(location ->
                assertThat(location).endsWith("/"));
        assertThat(entered.headers().firstValue("Referrer-Policy")).hasValue("no-referrer");
        String cookie = sessionCookie(entered).split(";")[0];
        assertThat(get("/", cookie).statusCode()).isNotIn(302, 401);

        HttpResponse<String> reused = this.client.send(HttpRequest.newBuilder(URI.create(url)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(reused.statusCode()).isEqualTo(401);
        assertThat(reused.body()).contains("expired or was already used");
    }

    @Test
    void anMcpOAuthSignInNeitherStartsNorFinishesWithoutTheConsoleSession() throws Exception {
        for (String path : new String[] {"/oauth2/authorization/mcp-streamable_http-Notion",
                "/login/oauth2/code/mcp-streamable_http-Notion?code=stolen&state=any"}) {
            HttpResponse<String> stranger = get(path, null);
            assertThat(stranger.statusCode()).as(path).isEqualTo(302);
            assertThat(stranger.headers().firstValue(HttpHeaders.LOCATION)).as(path)
                    .hasValueSatisfying(location -> assertThat(location).contains("/ui/login?next="));
        }
    }

    private HttpResponse<String> get(String path, String cookie) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + this.port + path))
                .header(HttpHeaders.ACCEPT, "text/html");
        if (cookie != null) builder.header(HttpHeaders.COOKIE, cookie);
        return this.client.send(builder.GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body, String contentType, String authorization)
            throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + this.port + path))
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (authorization != null) builder.header(HttpHeaders.AUTHORIZATION, authorization);
        return this.client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String sessionCookie(HttpResponse<String> response) {
        return response.headers().allValues(HttpHeaders.SET_COOKIE).stream()
                .filter(value -> value.startsWith(ConsoleAccessService.COOKIE_PREFIX + "="))
                .findFirst().orElseThrow();
    }

}
