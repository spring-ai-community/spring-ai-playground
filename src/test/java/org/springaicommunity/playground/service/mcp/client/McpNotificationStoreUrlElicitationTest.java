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
package org.springaicommunity.playground.service.mcp.client;

import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class McpNotificationStoreUrlElicitationTest {

    private final McpNotificationStore store = new McpNotificationStore();

    @Test
    void completionNoticeAcceptsOnlyTheLinkWithThatId() {
        CompletableFuture<McpSchema.ElicitResult> link = this.store.awaitElicitationResponse("desk",
                new McpSchema.ElicitUrlRequest("Sign in", "https://auth.example", "flow-1", null), Duration.ofMinutes(1));
        CompletableFuture<McpSchema.ElicitResult> form = this.store.awaitElicitationResponse("desk",
                McpSchema.ElicitFormRequest.builder("Pick", Map.of()).build(), Duration.ofMinutes(1));

        this.store.completeUrlElicitation("desk", "unknown-id");
        this.store.completeUrlElicitation("other-desk", "flow-1");
        this.store.completeUrlElicitation("desk", null);
        assertThat(link).isNotDone();

        this.store.completeUrlElicitation("desk", "flow-1");

        assertThat(link).isCompletedWithValueMatching(result -> result.action() == McpSchema.ElicitResult.Action.ACCEPT);
        assertThat(form).isNotDone();
        assertThat(this.store.snapshotPendingElicitations("desk")).hasSize(1);
    }

    @Test
    void requiredLinksAreReadFromAWrappedUrlElicitationError() {
        McpError required = McpError.URL_ELICITATION_REQUIRED.apply(List.of(
                new McpSchema.ElicitUrlRequest("Pay", "https://pay.example/42", "pay-1", null)));

        assertThat(UrlElicitationRequired.requestsIn(new IllegalStateException("call failed", required)))
                .singleElement().satisfies(link -> {
                    assertThat(link.url()).isEqualTo("https://pay.example/42");
                    assertThat(link.elicitationId()).isEqualTo("pay-1");
                });
        assertThat(UrlElicitationRequired.requestsFrom(Map.of("elicitations", List.of(Map.of(
                "mode", "url", "message", "Pay", "url", "https://pay.example/42", "elicitationId", "pay-1")))))
                .singleElement().satisfies(link -> assertThat(link.message()).isEqualTo("Pay"));
        assertThat(UrlElicitationRequired.requestsIn(new IllegalStateException("plain failure"))).isEmpty();
        assertThat(UrlElicitationRequired.requestsFrom(Map.of("elicitations", List.of(Map.of("message", "no url")))))
                .isEmpty();
    }

    @Test
    void everyRequiredLinkIsAskedInOrderBeforeTheCallRunsAgain() {
        McpSchema.ElicitUrlRequest signIn = new McpSchema.ElicitUrlRequest("Sign in", "https://auth.example/1",
                "sign-in", null);
        McpSchema.ElicitUrlRequest pay = new McpSchema.ElicitUrlRequest("Pay", "https://pay.example/2", "pay", null);
        McpError required = McpError.URL_ELICITATION_REQUIRED.apply(List.of(signIn, pay));
        AtomicInteger attempts = new AtomicInteger();
        List<String> asked = new ArrayList<>();

        String answer = UrlElicitationRequired.callAfterRequiredLinks(() -> {
            if (attempts.incrementAndGet() == 1) throw new IllegalStateException("call failed", required);
            return "done";
        }, link -> {
            asked.add(link.url());
            return new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.ACCEPT, Map.of());
        });

        assertThat(answer).isEqualTo("done");
        assertThat(attempts).hasValue(2);
        assertThat(asked).containsExactly("https://auth.example/1", "https://pay.example/2");
    }

    @Test
    void aLinkThatIsNotFinishedStopsTheRemainingLinksAndTheSecondAttempt() {
        McpError required = McpError.URL_ELICITATION_REQUIRED.apply(List.of(
                new McpSchema.ElicitUrlRequest("Sign in", "https://auth.example/1", "sign-in", null),
                new McpSchema.ElicitUrlRequest("Pay", "https://pay.example/2", "pay", null)));
        AtomicInteger attempts = new AtomicInteger();
        List<String> asked = new ArrayList<>();

        assertThatThrownBy(() -> UrlElicitationRequired.callAfterRequiredLinks(() -> {
            attempts.incrementAndGet();
            throw required;
        }, link -> {
            asked.add(link.url());
            return new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.CANCEL, Map.of());
        })).isInstanceOf(IllegalStateException.class).hasCause(required)
                .hasMessage("The server needs the link https://auth.example/1 finished before it runs this tool, "
                        + "and it was not (CANCEL).");

        assertThat(attempts).hasValue(1);
        assertThat(asked).containsExactly("https://auth.example/1");
    }

    @Test
    void aFailureThatAsksForNoLinkIsThrownAsItIsAndNothingIsAsked() {
        IllegalStateException plain = new IllegalStateException("plain failure");
        McpError otherError = new McpError(new McpSchema.JSONRPCResponse.JSONRPCError(
                McpSchema.ErrorCodes.INVALID_PARAMS, "bad arguments", Map.of("elicitations", List.of())));

        assertThatThrownBy(() -> UrlElicitationRequired.callAfterRequiredLinks(() -> {
            throw plain;
        }, link -> null)).isSameAs(plain);
        assertThat(UrlElicitationRequired.requestsIn(otherError)).isEmpty();
        assertThat(UrlElicitationRequired.requestsFrom("not a map")).isEmpty();
        assertThat(UrlElicitationRequired.requestsFrom(Map.of("elicitations", "not a list"))).isEmpty();
    }

    @Test
    void aLinkRequestBuriedDeeperThanTheCauseLimitIsNotFollowed() {
        McpError required = McpError.URL_ELICITATION_REQUIRED.apply(List.of(
                new McpSchema.ElicitUrlRequest("Pay", "https://pay.example/2", "pay", null)));
        Throwable withinTheLimit = required;
        for (int i = 0; i < CauseChain.MAX_DEPTH - 1; i++) {
            withinTheLimit = new IllegalStateException("layer " + i, withinTheLimit);
        }
        Throwable beyondTheLimit = new IllegalStateException("one more layer", withinTheLimit);

        assertThat(UrlElicitationRequired.requestsIn(withinTheLimit)).hasSize(1);
        assertThat(UrlElicitationRequired.requestsIn(beyondTheLimit)).isEmpty();
    }
}
