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

import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyArray;
import org.graalvm.polyglot.proxy.ProxyObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

final class HostHelperSupport {

    private static final String KIBIBYTES = "KiB";
    private static final Pattern WORD_BOUNDARY = Pattern.compile("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])");

    private HostHelperSupport() {}

    static JsHelperException invalid(String helper, String reason, String message) {
        return new JsHelperException(JsHelperException.Kind.INVALID_INPUT, helper, reason, helper + ": " + message);
    }

    static JsHelperException failure(String helper, String reason, String message, Throwable cause) {
        return new JsHelperException(JsHelperException.Kind.HELPER_RUNTIME, helper, reason,
                helper + ": " + message, cause);
    }

    static String reasonCode(String prefix, String name) {
        return prefix + "-" + kebabCase(name);
    }

    static String kebabCase(String name) {
        String unitsAsOneWord = name.replace(KIBIBYTES, "Kib").replace('.', '-');
        return WORD_BOUNDARY.matcher(unitsAsOneWord).replaceAll("-").toLowerCase(Locale.ROOT);
    }

    static boolean isAbsent(Value value) {
        return value == null || value.isNull();
    }

    static boolean present(Value[] args, int index) {
        return args.length > index && !isAbsent(args[index]);
    }

    static Value optionalArgument(Value[] args, int index) {
        return present(args, index) ? args[index] : null;
    }

    static Value requireArgument(Value[] args, int index, String helper, String name) {
        if (!present(args, index)) {
            throw invalid(helper, reasonCode("missing", name), name + " is required");
        }
        return args[index];
    }

    static String requireNonBlankString(Value[] args, int index, String helper, String name) {
        Value value = optionalArgument(args, index);
        if (value == null || !value.isString() || value.asString().isBlank()) {
            throw invalid(helper, reasonCode("missing", name), name + " is required");
        }
        return value.asString();
    }

    static String requireString(Value[] args, int index, String helper, String name, int maxLength) {
        Value value = requireArgument(args, index, helper, name);
        if (!value.isString()) {
            throw invalid(helper, reasonCode("invalid", name), name + " must be a string");
        }
        String text = value.asString();
        if (text.length() > maxLength) {
            throw invalid(helper, kebabCase(name) + "-too-large", name + " exceeds " + maxLength + " characters");
        }
        return text;
    }

    static String optionalString(Value[] args, int index) {
        Value value = optionalArgument(args, index);
        return value == null ? null : asText(value);
    }

    static Integer optionalInteger(Value[] args, int index, String helper, String name) {
        return asInteger(optionalArgument(args, index), helper, name);
    }

    static Value options(Value[] args, int index) {
        return present(args, index) && args[index].hasMembers() ? args[index] : null;
    }

    static Value option(Value options, String key) {
        if (options == null || !options.hasMembers() || !options.hasMember(key)) return null;
        Value value = options.getMember(key);
        return isAbsent(value) ? null : value;
    }

    static String optionString(Value options, String key, String fallback) {
        Value value = option(options, key);
        return value == null ? fallback : asText(value);
    }

    static boolean optionBoolean(Value options, String key, boolean fallback) {
        Value value = option(options, key);
        return value == null || !value.isBoolean() ? fallback : value.asBoolean();
    }

    static Integer optionInteger(Value options, String key, String helper) {
        return asInteger(option(options, key), helper, key);
    }

    private static Integer asInteger(Value value, String helper, String name) {
        if (isAbsent(value)) return null;
        if (value.isNumber() && value.fitsInDouble()) {
            double number = value.asDouble();
            if (Double.isFinite(number) && number == Math.rint(number) && Math.abs(number) <= Integer.MAX_VALUE) {
                return (int) number;
            }
        }
        throw invalid(helper, reasonCode("invalid", name), name + " must be an integer");
    }

    static int boundedCount(Integer requested, int fallback, int max, String helper, String name) {
        if (requested == null) return fallback;
        if (requested < 1) throw invalid(helper, reasonCode("invalid", name), name + " must be at least 1");
        return Math.min(requested, max);
    }

    static int boundedInteger(Integer value, int fallback, int min, int max, String helper, String name) {
        int resolved = value == null ? fallback : value;
        if (resolved < min || resolved > max) {
            throw invalid(helper, kebabCase(name) + "-out-of-range",
                    name + " must be between " + min + " and " + max);
        }
        return resolved;
    }

    static List<String> stringList(Value value, String helper, String name) {
        if (value == null || !value.hasArrayElements()) {
            throw invalid(helper, reasonCode("missing", name), name + " must be an array of strings");
        }
        List<String> strings = new ArrayList<>();
        for (long i = 0; i < value.getArraySize(); i++) {
            Value element = value.getArrayElement(i);
            if (isAbsent(element) || !element.isString()) {
                throw invalid(helper, reasonCode("invalid", name), name + " must contain only strings");
            }
            strings.add(element.asString());
        }
        return strings;
    }

    static double[] requireNumbers(Value[] args, int index, String helper, String name, int minSize,
                                   int maxSize) {
        return numbers(requireArgument(args, index, helper, name), helper, name, minSize, maxSize);
    }

    static double[] numbers(Value value, String helper, String name, int minSize, int maxSize) {
        if (!value.hasArrayElements()) {
            throw invalid(helper, reasonCode("invalid", name), name + " must be an array of numbers");
        }
        long size = value.getArraySize();
        if (size < minSize || size > maxSize) {
            throw invalid(helper, kebabCase(name) + "-size", name + " must contain between " + minSize + " and "
                    + maxSize + " numbers");
        }
        double[] numbers = new double[(int) size];
        for (int i = 0; i < size; i++) {
            Value element = value.getArrayElement(i);
            if (element == null || !element.isNumber() || !Double.isFinite(element.asDouble())) {
                throw invalid(helper, reasonCode("invalid", name), name + "[" + i + "] is not a finite number");
            }
            numbers[i] = element.asDouble();
        }
        return numbers;
    }

    static String asText(Value value) {
        return value.isString() ? value.asString() : value.toString();
    }

    static byte[] bytes(Value value, String helper, long maxBytes) {
        if (isAbsent(value)) {
            throw invalid(helper, "missing-bytes", "bytes is required");
        }
        byte[] bytes = copyBytes(value, helper, maxBytes);
        if (bytes.length > maxBytes) {
            throw tooLarge(helper, bytes.length, maxBytes);
        }
        return bytes;
    }

    private static byte[] copyBytes(Value value, String helper, long maxBytes) {
        if (value.isProxyObject() && value.asProxyObject() instanceof JsBytes jsBytes) {
            return jsBytes.bytes();
        }
        if (value.isHostObject() && value.asHostObject() instanceof byte[] hostBytes) {
            return hostBytes;
        }
        if (value.hasBufferElements()) {
            long size = value.getBufferSize();
            checkSize(helper, size, maxBytes);
            byte[] copied = new byte[(int) size];
            value.readBuffer(0, copied, 0, copied.length);
            return copied;
        }
        if (value.hasArrayElements()) {
            long size = value.getArraySize();
            checkSize(helper, size, maxBytes);
            byte[] copied = new byte[(int) size];
            for (int i = 0; i < copied.length; i++) {
                copied[i] = (byte) value.getArrayElement(i).asInt();
            }
            return copied;
        }
        throw invalid(helper, "unsupported-bytes", "bytes must be a value from safety.fs.readBytes, "
                + "response.arrayBuffer(), a typed array or a number array");
    }

    private static void checkSize(String helper, long size, long maxBytes) {
        if (size > maxBytes) throw tooLarge(helper, size, maxBytes);
    }

    static void checkFileSize(String helper, Path file, long maxBytes) throws IOException {
        if (!Files.isRegularFile(file)) {
            throw invalid(helper, "not-a-file", "not a regular file: " + file.getFileName());
        }
        checkSize(helper, Files.size(file), maxBytes);
    }

    static JsHelperException tooLarge(String helper, long size, long maxBytes) {
        return invalid(helper, "too-large", "input is " + size + " bytes, limit is " + maxBytes + " bytes");
    }

    static Object toJava(Value value, String helper) {
        return toJava(value, helper, HostHelperLimits.MAX_VALUE_NODES);
    }

    static Object toJava(Value value, String helper, int maxNodes) {
        int[] remainingNodes = {maxNodes};
        return toJava(value, helper, 0, maxNodes, remainingNodes);
    }

    private static Object toJava(Value value, String helper, int depth, int maxNodes, int[] remainingNodes) {
        if (depth > HostHelperLimits.MAX_VALUE_DEPTH) {
            throw invalid(helper, "too-deep",
                    "value nests deeper than " + HostHelperLimits.MAX_VALUE_DEPTH + " levels");
        }
        remainingNodes[0]--;
        if (remainingNodes[0] < 0) {
            throw invalid(helper, "too-large", "value has more than " + maxNodes + " nodes");
        }
        if (isAbsent(value)) return null;
        if (value.isString()) return value.asString();
        if (value.isBoolean()) return value.asBoolean();
        if (value.isNumber()) return number(value);
        if (value.hasArrayElements()) {
            List<Object> list = new ArrayList<>();
            for (long i = 0; i < value.getArraySize(); i++) {
                list.add(toJava(value.getArrayElement(i), helper, depth + 1, maxNodes, remainingNodes));
            }
            return list;
        }
        if (value.canExecute()) return null;
        if (value.hasMembers()) {
            Map<String, Object> map = new LinkedHashMap<>();
            for (String key : value.getMemberKeys()) {
                Value member = value.getMember(key);
                if (member != null && member.canExecute()) continue;
                map.put(key, toJava(member, helper, depth + 1, maxNodes, remainingNodes));
            }
            return map;
        }
        return value.toString();
    }

    private static Object number(Value value) {
        if (value.fitsInLong()) return value.asLong();
        if (value.fitsInDouble()) return value.asDouble();
        return value.asBigInteger();
    }

    static Object toGuest(Object node) {
        if (node instanceof Map<?, ?> map) {
            Map<String, Object> members = new LinkedHashMap<>();
            map.forEach((key, child) -> members.put(String.valueOf(key), toGuest(child)));
            return ProxyObject.fromMap(members);
        }
        if (node instanceof List<?> list) {
            Object[] elements = new Object[list.size()];
            for (int i = 0; i < elements.length; i++) elements[i] = toGuest(list.get(i));
            return ProxyArray.fromArray(elements);
        }
        if (node instanceof byte[] bytes) {
            return new JsBytes(bytes);
        }
        return node;
    }
}
