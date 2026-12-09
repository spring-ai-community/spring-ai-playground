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

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = { "vaadin.productionMode=true", "management.tracing.propagation.type=" })
class McpTracePropagationSwitchTest {

    @Autowired
    private McpTracePropagation tracePropagation;

    @Autowired
    private Tracer tracer;

    @Test
    void anEmptyPropagationTypeSendsNoTraceContextToMcpServers() {
        Span span = this.tracer.nextSpan().name("caller").start();
        try (Tracer.SpanInScope scope = this.tracer.withSpan(span)) {
            assertThat(this.tracePropagation.snapshot()).isEmpty();
            assertThat(this.tracePropagation.requestMeta(true, null)).isEmpty();
        } finally {
            span.end();
        }
    }
}
