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

public record UserChoiceQuestion(String header, String question, List<HumanQuestion.Option> options,
                                 boolean multiSelect, boolean allowOther) {

    public static final int MIN_OPTIONS = 2;
    public static final int MAX_OPTIONS = 6;
    public static final int MAX_QUESTION_CHARS = 500;
    public static final int MAX_HEADER_CHARS = 60;
    public static final int MAX_LABEL_CHARS = 80;
    public static final int MAX_DESCRIPTION_CHARS = 200;
    public static final int MAX_OTHER_CHARS = 500;

    public UserChoiceQuestion {
        options = List.copyOf(options);
    }

    public boolean hasOption(String label) {
        return this.options.stream().anyMatch(option -> option.label().equals(label));
    }
}
