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
package org.springaicommunity.playground.service.tool.runtime;

import org.mozilla.universalchardet.UniversalDetector;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.IllegalCharsetNameException;
import java.nio.charset.StandardCharsets;
import java.nio.charset.UnsupportedCharsetException;
import java.util.Locale;
import java.util.Set;

final class TextEncodings {

    record Detected(String name, Charset charset, int bomLength) {}

    private static final int DETECTION_SAMPLE_BYTES = 1024 * 1024;
    private static final String WINDOWS_949 = "x-windows-949";
    private static final Set<String> KOREAN_ALIASES = Set.of("cp949", "ms949", "windows-949", "x-windows-949",
            "uhc", "euc-kr", "euckr", "ks_c_5601-1987");

    private TextEncodings() {}

    static boolean isAuto(String encoding) {
        return "auto".equalsIgnoreCase(encoding.trim());
    }

    static Charset resolve(String encoding, String helper) {
        try {
            return Charset.forName(canonicalName(encoding.trim()));
        } catch (IllegalCharsetNameException | UnsupportedCharsetException e) {
            throw HostHelperSupport.invalid(helper, "unsupported-encoding", "unsupported encoding: " + encoding);
        }
    }

    static Detected detect(byte[] bytes) {
        Detected bom = byteOrderMark(bytes);
        if (bom != null) return bom;
        if (isStrictUtf8(bytes)) return new Detected("UTF-8", StandardCharsets.UTF_8, 0);
        UniversalDetector detector = new UniversalDetector();
        detector.handleData(bytes, 0, Math.min(bytes.length, DETECTION_SAMPLE_BYTES));
        detector.dataEnd();
        String detected = detector.getDetectedCharset();
        if (detected == null) return new Detected("ISO-8859-1", StandardCharsets.ISO_8859_1, 0);
        try {
            return new Detected(detected, Charset.forName(canonicalName(detected)), 0);
        } catch (IllegalCharsetNameException | UnsupportedCharsetException e) {
            return new Detected("ISO-8859-1", StandardCharsets.ISO_8859_1, 0);
        }
    }

    static String decode(byte[] bytes, Charset charset, int offset, String helper) {
        try {
            return charset.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPLACE)
                    .onUnmappableCharacter(CodingErrorAction.REPLACE)
                    .decode(ByteBuffer.wrap(bytes, offset, bytes.length - offset))
                    .toString();
        } catch (CharacterCodingException e) {
            throw HostHelperSupport.invalid(helper, "decode-failed", "cannot decode as " + charset.name());
        }
    }

    private static String canonicalName(String encoding) {
        return KOREAN_ALIASES.contains(encoding.toLowerCase(Locale.ROOT)) ? WINDOWS_949 : encoding;
    }

    private static Detected byteOrderMark(byte[] bytes) {
        if (startsWith(bytes, 0xEF, 0xBB, 0xBF)) return new Detected("UTF-8", StandardCharsets.UTF_8, 3);
        if (startsWith(bytes, 0xFF, 0xFE)) return new Detected("UTF-16LE", StandardCharsets.UTF_16LE, 2);
        if (startsWith(bytes, 0xFE, 0xFF)) return new Detected("UTF-16BE", StandardCharsets.UTF_16BE, 2);
        return null;
    }

    private static boolean startsWith(byte[] bytes, int... prefix) {
        if (bytes.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if ((bytes[i] & 0xFF) != prefix[i]) return false;
        }
        return true;
    }

    private static boolean isStrictUtf8(byte[] bytes) {
        try {
            StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes));
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }
}
