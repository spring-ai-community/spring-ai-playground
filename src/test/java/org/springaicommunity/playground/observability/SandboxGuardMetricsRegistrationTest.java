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
package org.springaicommunity.playground.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.observability.semconv.PlaygroundConventions;
import org.springaicommunity.playground.service.tool.runtime.SandboxGuardMetrics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "management.opentelemetry.map-environment-variables=false")
@DirtiesContext(classMode = ClassMode.BEFORE_CLASS)
class SandboxGuardMetricsRegistrationTest {

    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    void aSandboxBlockIsCountedInTheApplicationMeterRegistry() {
        SandboxGuardMetrics.recordBlock("network", "registration-probe");

        Counter blocked = this.meterRegistry.find(PlaygroundConventions.SANDBOX_BLOCKED)
                .tags(PlaygroundConventions.SANDBOX_CATEGORY, "network", PlaygroundConventions.SANDBOX_REASON,
                "registration-probe")
                .counter();
        assertThat(blocked).isNotNull();
        assertThat(blocked.count()).isEqualTo(1.0);
    }
}
