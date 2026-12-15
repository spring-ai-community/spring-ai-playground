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
package org.springaicommunity.playground.observability.semconv;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationFilter;
import org.springframework.ai.chat.client.observation.ChatClientObservationContext;
import org.springframework.ai.model.observation.ModelObservationContext;
import org.springframework.ai.observation.AiOperationMetadata;
import org.springframework.ai.tool.observation.ToolCallingObservationContext;

public class SemanticConventionObservationFilter implements ObservationFilter {

    @Override
    public Observation.Context map(Observation.Context context) {
        switch (context) {
            case ChatClientObservationContext agent -> put(agent, SemanticConventions.GEN_AI_OPERATION_NAME,
                    SemanticConventions.OPERATION_INVOKE_AGENT);
            case ToolCallingObservationContext toolCall -> {
                if (toolCall.getToolDefinition() != null) {
                    put(toolCall, SemanticConventions.GEN_AI_TOOL_NAME, toolCall.getToolDefinition().name());
                }
                put(toolCall, SemanticConventions.GEN_AI_TOOL_TYPE, SemanticConventions.TOOL_TYPE_FUNCTION);
            }
            case ModelObservationContext<?, ?> model -> {
                AiOperationMetadata metadata = model.getOperationMetadata();
                put(model, SemanticConventions.GEN_AI_OPERATION_NAME,
                        SemanticConventions.operationName(metadata.operationType()));
                put(model, SemanticConventions.GEN_AI_PROVIDER_NAME,
                        SemanticConventions.providerName(metadata.provider()));
            }
            default -> {
            }
        }
        return context;
    }

    private static void put(Observation.Context context, String key, String value) {
        if (value != null && !value.isBlank()) context.addLowCardinalityKeyValue(KeyValue.of(key, value));
    }
}
