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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

final class ImageCardPayloads {

    private static final String ACTION_FENCE = "```saip-action";
    private static final String FENCE_END = "\n```";
    private static final String ALREADY_ON_SCREEN = "The image is already on screen: do not call another tool to "
            + "display it and do not write out its data.";
    private static final String OVER_CAP = "[Image card not shown: this response already shows "
            + AgentTurn.MAX_IMAGE_CARDS + " images, the most one response can show.]";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    record Detached(String modelText, List<String> cardBlocks) {

        static Detached unchanged(String text) {
            return new Detached(text, List.of());
        }
    }

    private ImageCardPayloads() {
    }

    static Detached detach(String responseData) {
        return detach(responseData, () -> true);
    }

    static Detached detach(String responseData, BooleanSupplier allowCard) {
        if (responseData == null || !responseData.contains(ACTION_FENCE) || !responseData.contains("data:"))
            return Detached.unchanged(responseData);
        String text = AgentLoopManager.unwrapActionContent(responseData);
        StringBuilder modelText = new StringBuilder();
        List<String> cardBlocks = new ArrayList<>();
        boolean changed = false;
        int from = 0;
        while (true) {
            int start = text.indexOf(ACTION_FENCE, from);
            int end = start < 0 ? -1 : text.indexOf(FENCE_END, start + ACTION_FENCE.length());
            if (end < 0) break;
            String block = text.substring(start, end + FENCE_END.length());
            String imageUrl = dataImageUrlOf(block);
            modelText.append(text, from, start);
            if (imageUrl == null) {
                modelText.append(block);
            } else {
                changed = true;
                ImageCardDataUrl.Verdict verdict = ImageCardDataUrl.validate(imageUrl);
                if (!verdict.accepted()) {
                    modelText.append(noteFor(block, verdict));
                } else if (allowCard.getAsBoolean()) {
                    cardBlocks.add(block);
                    modelText.append(noteFor(block, verdict));
                } else {
                    modelText.append(OVER_CAP);
                }
            }
            from = end + FENCE_END.length();
        }
        if (!changed) return Detached.unchanged(responseData);
        modelText.append(text.substring(from));
        return new Detached(modelText.toString(), List.copyOf(cardBlocks));
    }

    private static String dataImageUrlOf(String block) {
        JsonNode card = cardOf(block);
        if (card == null || !card.isObject() || !"image".equals(textOf(card, "type"))) return null;
        String url = textOf(card, "url");
        return ImageCardDataUrl.isDataUrl(url) ? url.strip() : null;
    }

    private static JsonNode cardOf(String block) {
        int bodyStart = block.indexOf('\n');
        if (bodyStart < 0) return null;
        try {
            return MAPPER.readTree(block.substring(bodyStart + 1, block.length() - FENCE_END.length()));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String textOf(JsonNode card, String field) {
        JsonNode value = card.get(field);
        return value != null && value.isTextual() ? value.asText() : null;
    }

    private static String noteFor(String block, ImageCardDataUrl.Verdict verdict) {
        if (!verdict.accepted()) return "[Image card not shown: " + verdict.rejection().reason() + ".]";
        JsonNode card = cardOf(block);
        String caption = firstText(textOf(card, "caption"), textOf(card, "alt"), "image");
        return "[Image card shown to the user: " + caption + " (" + verdict.mediaType() + ", "
                + kilobytes(verdict.decodedBytes()) + " KB). " + ALREADY_ON_SCREEN + "]";
    }

    private static String firstText(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) return candidate.strip();
        }
        return "";
    }

    private static String kilobytes(int bytes) {
        return String.format(Locale.ROOT, "%.1f", bytes / 1024.0);
    }
}
