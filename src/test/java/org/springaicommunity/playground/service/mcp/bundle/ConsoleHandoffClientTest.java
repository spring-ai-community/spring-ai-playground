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

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.service.mcp.bundle.ConsoleHandoffClient.Handoff;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class ConsoleHandoffClientTest {

    private HttpServer server;
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();
    private final AtomicReference<String> answer = new AtomicReference<>();
    private final AtomicInteger status = new AtomicInteger(200);

    @BeforeEach
    void start() throws Exception {
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        this.server.createContext("/ui/handoff", exchange -> {
            this.authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            this.body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = this.answer.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(this.status.get(), bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        this.server.start();
    }

    @AfterEach
    void stop() {
        this.server.stop(0);
    }

    private String base() {
        return "http://127.0.0.1:" + this.server.getAddress().getPort();
    }

    @Test
    void theHandoffCarriesTheBearerTokenAndTheBackUrlAndReturnsOnlyTheCode() {
        this.answer.set("{\"code\":\"abcDEF012345-_xyz789\",\"url\":\"http://evil.example/ui/enter?code=x\","
                + "\"expiresInSeconds\":60}");

        Optional<Handoff> handoff = new ConsoleHandoffClient().handoff(base(), "tok-1", "http://localhost:8282");

        assertThat(handoff).hasValueSatisfying(value -> {
            assertThat(value.code()).isEqualTo("abcDEF012345-_xyz789");
            assertThat(value.expiresInSeconds()).isEqualTo(60);
        });
        assertThat(this.authorization.get()).isEqualTo("Bearer tok-1");
        assertThat(this.body.get()).contains("\"backUrl\":\"http://localhost:8282\"");
    }

    @Test
    void anAnswerWithoutAWellFormedCodeYieldsNothing() {
        this.answer.set("{\"url\":\"http://127.0.0.1:1/ui/enter?code=abc\"}");
        assertThat(new ConsoleHandoffClient().handoff(base(), "tok", null)).as("no code field").isEmpty();

        this.answer.set("{\"code\":\"abc&next=//evil.example\"}");
        assertThat(new ConsoleHandoffClient().handoff(base(), "tok", null)).as("code with url syntax").isEmpty();
    }

    @Test
    void aRefusedHandoffYieldsNothingEvenWithACodeInTheBody() {
        this.answer.set("{\"code\":\"abcDEF012345-_xyz789\",\"expiresInSeconds\":60}");

        for (int refusal : new int[] {401, 403}) {
            this.status.set(refusal);
            assertThat(new ConsoleHandoffClient().handoff(base(), "wrong-token", null)).as("HTTP " + refusal)
                    .isEmpty();
        }
        this.status.set(200);
        assertThat(new ConsoleHandoffClient().handoff(base(), "tok", null)).isPresent();
    }

    @Test
    void anUnreachableServerYieldsNothing() {
        assertThat(new ConsoleHandoffClient().handoff("http://127.0.0.1:1", "tok", null)).isEmpty();
    }

    @Test
    void aFailedHandoffIsLoggedWithoutTheToken() {
        Logger clientLogger = (Logger) LoggerFactory.getLogger(ConsoleHandoffClient.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        clientLogger.addAppender(appender);
        try {
            this.answer.set("{}");
            this.status.set(401);
            new ConsoleHandoffClient().handoff(base(), "tok-never-logged", null);
            new ConsoleHandoffClient().handoff("http://127.0.0.1:1", "tok-never-logged", null);
            new ConsoleHandoffClient().handoff("not a url", "tok-never-logged", null);

            assertThat(appender.list).hasSize(3).allSatisfy(event -> {
                assertThat(event.getLevel()).isEqualTo(Level.WARN);
                assertThat(event.getFormattedMessage()).doesNotContain("tok-never-logged");
                assertThat(event.getThrowableProxy()).isNull();
            });
            assertThat(appender.list.getFirst().getFormattedMessage())
                    .isEqualTo("Console handoff to " + base() + " was refused: HTTP 401");
        } finally {
            clientLogger.detachAppender(appender);
            appender.stop();
        }
    }
}
