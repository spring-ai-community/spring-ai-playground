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
package org.springaicommunity.playground.observability.semconv;

import java.util.List;

public record MetricConvention(String name, Instrument instrument, Unit unit, List<String> attributes) {

    public enum Instrument { HISTOGRAM, COUNTER, GAUGE }

    public enum Unit {
        SECONDS("_seconds"), BYTES("_bytes"), NONE("");

        private final String prometheusSuffix;

        Unit(String prometheusSuffix) {
            this.prometheusSuffix = prometheusSuffix;
        }
    }

    public MetricConvention {
        attributes = List.copyOf(attributes);
    }

    public String prometheusName() {
        String base = this.name.replace('.', '_') + this.unit.prometheusSuffix;
        return this.instrument == Instrument.COUNTER ? base + "_total" : base;
    }
}
