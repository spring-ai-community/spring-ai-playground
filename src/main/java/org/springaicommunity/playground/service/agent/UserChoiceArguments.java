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
package org.springaicommunity.playground.service.agent;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springaicommunity.playground.service.tool.HumanQuestion;
import org.springaicommunity.playground.service.tool.UserChoiceQuestion;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class UserChoiceArguments {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> TOP_LEVEL_KEYS = Set.of("question", "header", "options", "multiSelect",
            "allowOther");
    private static final Set<String> OPTION_KEYS = Set.of("label", "description");

    record Parsed(UserChoiceQuestion question, String error) {

        static Parsed invalid(String error) {
            return new Parsed(null, error);
        }

        boolean valid() {
            return this.question != null;
        }
    }

    private UserChoiceArguments() {
    }

    static Parsed parse(String arguments) {
        JsonNode root;
        try {
            root = MAPPER.readTree(arguments == null || arguments.isBlank() ? "{}" : arguments);
        } catch (RuntimeException e) {
            return Parsed.invalid("the arguments are not valid JSON");
        }
        if (root == null || !root.isObject()) return Parsed.invalid("the arguments must be a JSON object");
        for (Map.Entry<String, JsonNode> entry : root.properties()) {
            if (!TOP_LEVEL_KEYS.contains(entry.getKey()))
                return Parsed.invalid("unknown argument '" + entry.getKey() + "'; allowed: question, header, "
                        + "options, multiSelect, allowOther");
        }
        try {
            String question = requiredText(root.get("question"), "question", UserChoiceQuestion.MAX_QUESTION_CHARS);
            String header = optionalText(root.get("header"), "header", UserChoiceQuestion.MAX_HEADER_CHARS);
            List<HumanQuestion.Option> options = options(root.get("options"));
            boolean multiSelect = optionalFlag(root.get("multiSelect"), "multiSelect");
            boolean allowOther = optionalFlag(root.get("allowOther"), "allowOther");
            return new Parsed(new UserChoiceQuestion(header, question, options, multiSelect, allowOther), null);
        } catch (IllegalArgumentException e) {
            return Parsed.invalid(e.getMessage());
        }
    }

    private static List<HumanQuestion.Option> options(JsonNode node) {
        if (node == null || node.isNull()) throw new IllegalArgumentException("options is required");
        if (!node.isArray())
            throw new IllegalArgumentException("options must be a JSON array of labels or {label, description} "
                    + "objects, not " + node.getNodeType().name().toLowerCase(Locale.ROOT));
        if (node.size() < UserChoiceQuestion.MIN_OPTIONS || node.size() > UserChoiceQuestion.MAX_OPTIONS)
            throw new IllegalArgumentException("options must have " + UserChoiceQuestion.MIN_OPTIONS + " to "
                    + UserChoiceQuestion.MAX_OPTIONS + " entries, got " + node.size());
        List<HumanQuestion.Option> options = new ArrayList<>();
        Set<String> seenLabels = new HashSet<>();
        for (JsonNode item : node) {
            HumanQuestion.Option option = option(item, options.size() + 1);
            if (!seenLabels.add(option.label().toLowerCase(Locale.ROOT)))
                throw new IllegalArgumentException("option labels must be unique; '" + option.label()
                        + "' appears more than once");
            options.add(option);
        }
        return options;
    }

    private static HumanQuestion.Option option(JsonNode item, int position) {
        String field = "options[" + position + "]";
        if (item.isTextual()) return new HumanQuestion.Option(label(item, field), null);
        if (!item.isObject())
            throw new IllegalArgumentException(field + " must be a label string or a {label, description} object");
        for (Map.Entry<String, JsonNode> entry : item.properties()) {
            if (!OPTION_KEYS.contains(entry.getKey()))
                throw new IllegalArgumentException(field + " has unknown key '" + entry.getKey()
                        + "'; allowed: label, description");
        }
        return new HumanQuestion.Option(label(item.get("label"), field + ".label"),
                optionalText(item.get("description"), field + ".description",
                        UserChoiceQuestion.MAX_DESCRIPTION_CHARS));
    }

    private static String label(JsonNode node, String field) {
        return requiredText(node, field, UserChoiceQuestion.MAX_LABEL_CHARS);
    }

    private static String requiredText(JsonNode node, String field, int maxChars) {
        String text = optionalText(node, field, maxChars);
        if (text == null) throw new IllegalArgumentException(field + " is required");
        return text;
    }

    private static String optionalText(JsonNode node, String field, int maxChars) {
        if (node == null || node.isNull()) return null;
        if (!node.isTextual()) throw new IllegalArgumentException(field + " must be a string");
        String text = node.asText().strip();
        if (text.isEmpty()) return null;
        if (text.length() > maxChars)
            throw new IllegalArgumentException(field + " must be at most " + maxChars + " characters");
        return text;
    }

    private static boolean optionalFlag(JsonNode node, String field) {
        if (node == null || node.isNull()) return false;
        if (!node.isBoolean()) throw new IllegalArgumentException(field + " must be true or false");
        return node.asBoolean();
    }
}
