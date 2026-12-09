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

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ImageCardDataUrl {

    public static final int MAX_DECODED_BYTES = 2 * 1024 * 1024;

    private static final Pattern DATA_URL_PREFIX = Pattern.compile("^data:image/(png|jpeg|webp|svg\\+xml);base64,");
    private static final Pattern BASE64_PAYLOAD = Pattern.compile("[A-Za-z0-9+/]+={0,2}");
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final List<String> ACTIVE_SVG_MARKERS = List.of("<script", "<foreignobject", "<iframe",
            "<embed", "<object", "<!entity", "<!doctype", "javascript:", "@import");
    private static final Pattern SVG_EVENT_HANDLER = Pattern.compile("[\\s\"'/]on[a-z]+\\s*=");
    private static final Pattern SVG_EXTERNAL_REFERENCE = Pattern.compile(
            "(?<![\\w:-])(?:xlink:)?(?:href|src)\\s*+=\\s*+[\"']?+\\s*+(?!#)|url\\(\\s*+[\"']?+\\s*+(?!#)");

    public enum Rejection {
        UNSUPPORTED_TYPE("only data:image/png, image/jpeg, image/webp or image/svg+xml base64 URLs are displayed"),
        MALFORMED("the data URL is not valid base64"),
        TOO_LARGE("the decoded image is larger than " + MAX_DECODED_BYTES / (1024 * 1024) + " MB"),
        CONTENT_MISMATCH("the data does not match its declared image type"),
        UNSAFE_SVG("the SVG contains scripts, event handlers, external references or other active content");

        private final String reason;

        Rejection(String reason) {
            this.reason = reason;
        }

        public String reason() {
            return this.reason;
        }
    }

    public record Verdict(String mediaType, int decodedBytes, Rejection rejection) {

        static Verdict rejected(Rejection rejection) {
            return new Verdict(null, 0, rejection);
        }

        public boolean accepted() {
            return this.rejection == null;
        }
    }

    private ImageCardDataUrl() {
    }

    public static boolean isDataUrl(String url) {
        return url != null && url.strip().regionMatches(true, 0, "data:", 0, 5);
    }

    public static Verdict validate(String url) {
        Matcher prefix = DATA_URL_PREFIX.matcher(url == null ? "" : url);
        if (!prefix.find()) return Verdict.rejected(Rejection.UNSUPPORTED_TYPE);
        String subtype = prefix.group(1);
        String payload = url.substring(prefix.end());
        if (payload.isEmpty() || payload.length() % 4 != 0 || !BASE64_PAYLOAD.matcher(payload).matches())
            return Verdict.rejected(Rejection.MALFORMED);
        long decodedLength = payload.length() / 4L * 3L - paddingOf(payload);
        if (decodedLength > MAX_DECODED_BYTES) return Verdict.rejected(Rejection.TOO_LARGE);
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(payload);
        } catch (IllegalArgumentException e) {
            return Verdict.rejected(Rejection.MALFORMED);
        }
        Rejection contentRejection = inspectContent(subtype, bytes);
        if (contentRejection != null) return Verdict.rejected(contentRejection);
        return new Verdict("image/" + subtype, bytes.length, null);
    }

    private static int paddingOf(String payload) {
        if (payload.endsWith("==")) return 2;
        return payload.endsWith("=") ? 1 : 0;
    }

    private static Rejection inspectContent(String subtype, byte[] bytes) {
        return switch (subtype) {
            case "png" -> startsWith(bytes, PNG_SIGNATURE, 0) ? null : Rejection.CONTENT_MISMATCH;
            case "jpeg" -> isJpeg(bytes) ? null : Rejection.CONTENT_MISMATCH;
            case "webp" -> isWebp(bytes) ? null : Rejection.CONTENT_MISMATCH;
            default -> inspectSvg(new String(bytes, StandardCharsets.UTF_8));
        };
    }

    private static boolean isJpeg(byte[] bytes) {
        return bytes.length >= 3 && bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8 && bytes[2] == (byte) 0xFF;
    }

    private static boolean isWebp(byte[] bytes) {
        return startsWith(bytes, "RIFF".getBytes(StandardCharsets.US_ASCII), 0)
                && startsWith(bytes, "WEBP".getBytes(StandardCharsets.US_ASCII), 8);
    }

    private static boolean startsWith(byte[] bytes, byte[] expected, int offset) {
        if (bytes.length < offset + expected.length) return false;
        for (int i = 0; i < expected.length; i++) {
            if (bytes[offset + i] != expected[i]) return false;
        }
        return true;
    }

    private static Rejection inspectSvg(String svg) {
        String markup = svg.toLowerCase(Locale.ROOT);
        if (!markup.contains("<svg")) return Rejection.CONTENT_MISMATCH;
        boolean active = ACTIVE_SVG_MARKERS.stream().anyMatch(markup::contains)
                || SVG_EVENT_HANDLER.matcher(markup).find()
                || SVG_EXTERNAL_REFERENCE.matcher(markup).find();
        return active ? Rejection.UNSAFE_SVG : null;
    }
}
