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
package org.springaicommunity.playground.service.tool;

import java.util.List;

public record UserChoiceAnswer(Outcome outcome, List<String> selected, String otherText) {

    public enum Outcome {
        ANSWERED, DISMISSED, TIMED_OUT, CANCELLED, UNAVAILABLE
    }

    public UserChoiceAnswer {
        selected = selected == null ? List.of() : List.copyOf(selected);
    }

    public static UserChoiceAnswer answered(List<String> selected, String otherText) {
        return new UserChoiceAnswer(Outcome.ANSWERED, selected, otherText);
    }

    public static UserChoiceAnswer of(Outcome outcome) {
        return new UserChoiceAnswer(outcome, List.of(), null);
    }

    public boolean answered() {
        return this.outcome == Outcome.ANSWERED;
    }
}
