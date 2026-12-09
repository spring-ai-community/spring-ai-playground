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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.service.PersistenceServiceInterface;
import org.springaicommunity.playground.service.console.ConsoleAccessService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class ConsoleHandoffClient {

    private static final Logger logger = LoggerFactory.getLogger(ConsoleHandoffClient.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final Pattern CODE_PATTERN = Pattern.compile("[A-Za-z0-9_-]{16,128}");

    public record Handoff(String code, int expiresInSeconds) {}

    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    public Optional<Handoff> handoff(String consoleUrl, String authToken, String backUrl) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (backUrl != null && !backUrl.isBlank()) body.put(ConsoleAccessService.HANDOFF_BACK_URL, backUrl);
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(consoleUrl + ConsoleAccessService.HANDOFF_PATH))
                    .timeout(TIMEOUT)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + authToken)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .POST(HttpRequest.BodyPublishers.ofString(
                            PersistenceServiceInterface.OBJECT_MAPPER.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                logger.warn("Console handoff to {} was refused: HTTP {}", consoleUrl, response.statusCode());
                return Optional.empty();
            }
            Map<String, Object> fields = PersistenceServiceInterface.OBJECT_MAPPER.readValue(response.body(),
                    PersistenceServiceInterface.MAP_TYPE_REFERENCE);
            Object code = fields.get(ConsoleAccessService.HANDOFF_CODE);
            Object expires = fields.get(ConsoleAccessService.HANDOFF_EXPIRES);
            if (code == null || !CODE_PATTERN.matcher(code.toString()).matches()) return Optional.empty();
            return Optional.of(new Handoff(code.toString(), expires instanceof Number number
                    ? number.intValue() : (int) ConsoleAccessService.CODE_TTL.toSeconds()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.warn("Console handoff to {} was interrupted", consoleUrl);
            return Optional.empty();
        } catch (IOException | RuntimeException e) {
            logger.warn("Console handoff to {} failed: {}", consoleUrl, e.getClass().getSimpleName());
            return Optional.empty();
        }
    }
}
