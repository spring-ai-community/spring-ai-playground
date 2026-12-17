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
package org.springaicommunity.playground.observability;

import io.micrometer.common.KeyValues;
import org.springframework.ai.vectorstore.observation.DefaultVectorStoreObservationConvention;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationContext;

public class QueryContentFreeVectorObservationConvention extends DefaultVectorStoreObservationConvention {

    public static final String INCLUDE_QUERY_CONTENT_PROPERTY = "spring.ai.vectorstore.observations.log-query-response";

    private final boolean includeQueryContent;

    public QueryContentFreeVectorObservationConvention(boolean includeQueryContent) {
        this.includeQueryContent = includeQueryContent;
    }

    @Override
    protected KeyValues queryContent(KeyValues keyValues, VectorStoreObservationContext context) {
        return this.includeQueryContent ? super.queryContent(keyValues, context) : keyValues;
    }
}
