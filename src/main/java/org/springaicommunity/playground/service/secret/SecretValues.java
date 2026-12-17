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
package org.springaicommunity.playground.service.secret;

import org.springaicommunity.playground.service.util.EnvVarResolver;

import java.util.regex.Pattern;

public final class SecretValues {

    private static final Pattern SECRET_NAME_PATTERN =
            Pattern.compile(".*(KEY|TOKEN|SECRET|PASSWORD|CREDENTIAL).*", Pattern.CASE_INSENSITIVE);
    private static final Pattern LITERAL_SECRET_PATTERN = Pattern.compile("[A-Za-z0-9+/=_-]{20,}");
    private static final Pattern SECRET_HEADER_PATTERN = Pattern.compile(
            "authorization|.*(key|token|secret|password|credential|cookie).*", Pattern.CASE_INSENSITIVE);

    private SecretValues() {}

    public static boolean secretName(String name) {
        return name != null && SECRET_NAME_PATTERN.matcher(name).matches();
    }

    public static boolean secretHeaderName(String name) {
        return name != null && SECRET_HEADER_PATTERN.matcher(name).matches();
    }

    public static boolean literalSecretVariable(String name, String value) {
        if (!literal(value)) return false;
        return secretName(name) || LITERAL_SECRET_PATTERN.matcher(value).matches();
    }

    public static boolean literalSecretHeader(String name, String value) {
        if (!literal(value)) return false;
        return secretHeaderName(name) || LITERAL_SECRET_PATTERN.matcher(value).matches();
    }

    private static boolean literal(String value) {
        return value != null && !value.isBlank() && EnvVarResolver.findRefs(value).isEmpty();
    }
}
