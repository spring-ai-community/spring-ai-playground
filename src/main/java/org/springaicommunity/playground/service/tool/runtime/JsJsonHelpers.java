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

import com.networknt.schema.AbsoluteIri;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaException;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import com.networknt.schema.regex.RegularExpression;
import com.networknt.schema.regex.RegularExpressions;
import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyExecutable;
import org.graalvm.polyglot.proxy.ProxyObject;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

final class JsJsonHelpers {

    static final int MAX_ERRORS = 100;
    static final int MAX_SCHEMA_CHARS = 1_000_000;

    private static final String VALIDATE = "safety.json.validate";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Map<String, SpecificationVersion> DRAFTS = Map.of(
            "2020-12", SpecificationVersion.DRAFT_2020_12,
            "2019-09", SpecificationVersion.DRAFT_2019_09,
            "7", SpecificationVersion.DRAFT_7,
            "6", SpecificationVersion.DRAFT_6,
            "4", SpecificationVersion.DRAFT_4);
    private static final Map<SpecificationVersion, SchemaRegistry> REGISTRIES = new LinkedHashMap<>();

    private JsJsonHelpers() {}

    static ProxyObject proxy() {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("validate", (ProxyExecutable) JsJsonHelpers::validate);
        return ProxyObject.fromMap(json);
    }

    static Object validate(Value[] args) {
        JsonNode schemaNode = schemaNode(HostHelperSupport.requireArgument(args, 0, VALIDATE, "schema"));
        if (!schemaNode.isObject() && !schemaNode.isBoolean()) {
            throw HostHelperSupport.invalid(VALIDATE, "invalid-schema", "schema must be an object or a boolean");
        }
        JsonNode dataNode = MAPPER.valueToTree(HostHelperSupport.present(args, 1)
                ? HostHelperSupport.toJava(args[1], VALIDATE) : null);
        String draftName = HostHelperSupport.optionString(HostHelperSupport.options(args, 2), "draft", "2020-12");
        SpecificationVersion draft = DRAFTS.get(draftName);
        if (draft == null) {
            throw HostHelperSupport.invalid(VALIDATE, "unsupported-draft",
                    "draft must be one of 2020-12, 2019-09, 7, 6, 4");
        }
        List<Error> errors;
        try {
            Schema schema = registry(draft).getSchema(schemaNode);
            errors = schema.validate(dataNode);
        } catch (SchemaException | IllegalArgumentException | IllegalStateException e) {
            throw HostHelperSupport.failure(VALIDATE, "invalid-schema",
                    "schema could not be used: " + e.getMessage(), e);
        }
        return HostHelperSupport.toGuest(result(errors));
    }

    private static Map<String, Object> result(List<Error> errors) {
        List<Object> rows = new ArrayList<>();
        for (Error error : errors.subList(0, Math.min(errors.size(), MAX_ERRORS))) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("path", String.valueOf(error.getInstanceLocation()));
            row.put("keyword", error.getKeyword());
            row.put("message", error.getMessage());
            rows.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("valid", errors.isEmpty());
        result.put("errorCount", errors.size());
        result.put("errors", rows);
        return result;
    }

    private static JsonNode schemaNode(Value schema) {
        if (!schema.isString()) {
            return MAPPER.valueToTree(HostHelperSupport.toJava(schema, VALIDATE));
        }
        String text = schema.asString();
        if (text.length() > MAX_SCHEMA_CHARS) {
            throw HostHelperSupport.invalid(VALIDATE, "schema-too-large",
                    "schema exceeds " + MAX_SCHEMA_CHARS + " characters");
        }
        try {
            return MAPPER.readTree(text);
        } catch (JacksonException e) {
            throw HostHelperSupport.invalid(VALIDATE, "invalid-schema-json", "schema is not valid JSON");
        }
    }

    private static synchronized SchemaRegistry registry(SpecificationVersion draft) {
        return REGISTRIES.computeIfAbsent(draft, version -> SchemaRegistry.withDefaultDialect(version,
                builder -> builder.schemaCacheEnabled(false)
                        .schemaRegistryConfig(SchemaRegistryConfig.builder()
                                .regularExpressionFactory(JsJsonHelpers::boundedRegularExpression).build())
                        .schemaLoader(loader -> loader.block(JsJsonHelpers::isExternalReference))));
    }

    private static RegularExpression boundedRegularExpression(String regex) {
        Pattern pattern = Pattern.compile(RegularExpressions.replaceLongformCharacterProperties(
                RegularExpressions.replaceDollarAnchors(regex)));
        return value -> pattern.matcher(BoundedRegexInput.of(value, VALIDATE)).find();
    }

    private static boolean isExternalReference(AbsoluteIri iri) {
        String value = iri.toString();
        return !value.startsWith("https://json-schema.org/") && !value.startsWith("http://json-schema.org/");
    }
}
