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
package org.springaicommunity.playground.service.mcp;

import org.springframework.lang.Nullable;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

public final class ElicitationWarnings {

    static final String NOT_OPENABLE = "Only http and https links can be opened.";
    static final String NOT_ENCRYPTED = "This link is not https, so what you enter there is not encrypted.";
    static final String LOOKALIKE_HOST =
            "The address uses international characters (punycode), which can imitate another site.";
    static final String HIDDEN_USER = "The link puts a user name before the host, a trick that hides the real site.";
    private static final Pattern SECRET_FIELD = Pattern.compile(
            "password|passwd|passcode|secret|token|api[ _-]?key|credential|private[ _-]?key|card[ _-]?number"
                    + "|cvv|cvc|ssn|social[ _-]?security|passphrase|(access|security|verification)[ _-]?code"
                    + "|\\b(pin|otp)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final String PUNYCODE_PREFIX = "xn--";

    private ElicitationWarnings() {
    }

    public static Optional<URI> openableLink(String url) {
        URI link = parsed(url);
        if (link == null || hostPart(link) == null || link.getScheme() == null) return Optional.empty();
        String scheme = link.getScheme().toLowerCase(Locale.ROOT);
        return "https".equals(scheme) || "http".equals(scheme) ? Optional.of(link) : Optional.empty();
    }

    @Nullable
    public static String hostOf(String url) {
        URI link = parsed(url);
        return link == null ? null : hostPart(link);
    }

    public static List<String> linkWarnings(String url) {
        Optional<URI> openable = openableLink(url);
        if (openable.isEmpty()) return List.of(NOT_OPENABLE);
        URI link = openable.get();
        List<String> warnings = new ArrayList<>();
        if (link.getRawUserInfo() != null || link.getRawAuthority().contains("@")) warnings.add(HIDDEN_USER);
        if (lookalikeHost(hostPart(link))) warnings.add(LOOKALIKE_HOST);
        if ("http".equalsIgnoreCase(link.getScheme())) warnings.add(NOT_ENCRYPTED);
        return List.copyOf(warnings);
    }

    public static List<String> secretLookingFields(@Nullable Map<String, Object> requestedSchema) {
        if (requestedSchema == null || !(requestedSchema.get("properties") instanceof Map<?, ?> properties)) {
            return List.of();
        }
        List<String> fieldNames = new ArrayList<>();
        for (Map.Entry<?, ?> property : properties.entrySet()) {
            String fieldName = String.valueOf(property.getKey());
            StringBuilder searched = new StringBuilder(fieldName);
            if (property.getValue() instanceof Map<?, ?> fieldSchema) {
                for (String attribute : List.of("title", "description", "format")) {
                    if (fieldSchema.get(attribute) instanceof String text) searched.append(' ').append(text);
                }
            }
            if (SECRET_FIELD.matcher(searched).find()) fieldNames.add(fieldName);
        }
        return List.copyOf(fieldNames);
    }

    private static boolean lookalikeHost(String host) {
        String lowered = host.toLowerCase(Locale.ROOT);
        if (lowered.startsWith(PUNYCODE_PREFIX) || lowered.contains("." + PUNYCODE_PREFIX)) return true;
        return lowered.chars().anyMatch(character -> character > 0x7F);
    }

    @Nullable
    private static String hostPart(URI link) {
        if (link.getHost() != null) return link.getHost();
        String authority = link.getRawAuthority();
        if (authority == null) return null;
        String withoutUser = authority.substring(authority.lastIndexOf('@') + 1);
        int portSeparator = withoutUser.lastIndexOf(':');
        String host = portSeparator < 0 ? withoutUser : withoutUser.substring(0, portSeparator);
        return host.isEmpty() ? null : host;
    }

    @Nullable
    private static URI parsed(@Nullable String url) {
        if (url == null || url.isBlank()) return null;
        try {
            return new URI(url.strip());
        } catch (URISyntaxException e) {
            return null;
        }
    }
}
