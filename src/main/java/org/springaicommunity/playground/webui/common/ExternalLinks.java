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
package org.springaicommunity.playground.webui.common;

public final class ExternalLinks {

    public static final String DOCS = "https://spring-ai-community.github.io/spring-ai-playground/";
    public static final String DOCS_GETTING_STARTED = DOCS + "getting-started/";
    public static final String DOCS_TELEMETRY = DOCS_GETTING_STARTED + "configuration/#telemetry";
    public static final String DOCS_SAFETY = DOCS + "safety-architecture/";
    public static final String DOCS_TUTORIALS = DOCS + "tutorials/";
    public static final String DOCS_DEFAULT_TOOLS = DOCS + "features/default-tools/";

    public static final String REPOSITORY = "https://github.com/spring-ai-community/spring-ai-playground";
    public static final String DISCUSSIONS = REPOSITORY + "/discussions";
    public static final String BUG_REPORT = REPOSITORY + "/issues/new?template=bug_report.yml";
    public static final String COMMUNITY_PAGE =
            "https://springaicommunity.mintlify.app/projects/incubating/spring-ai-playground";

    public static final String SPRING_AI_DOCS = "https://docs.spring.io/spring-ai/reference/";
    public static final String SPRING_AI_DOCS_INDEX = SPRING_AI_DOCS + "index.html";
    public static final String SPRING_AI_FILTER_DOCS = SPRING_AI_DOCS + "api/vectordbs.html#_filter_string";
    public static final String SPRING_AI_RAG_DOCS = SPRING_AI_DOCS + "api/retrieval-augmented-generation.html";
    public static final String SPRING_AI_REPOSITORY = "https://github.com/spring-projects/spring-ai";
    public static final String AWESOME_SPRING_AI = "https://github.com/spring-ai-community/awesome-spring-ai";
    public static final String AWESOME_MCP_SERVERS = "https://github.com/punkpeye/awesome-mcp-servers";

    public static final String MCP_REGISTRY = "https://registry.modelcontextprotocol.io";

    public static final String VIDEO_PLAYLIST_ID = "PLfizCrbCZK9k";
    public static final String VIDEO_PLAYLIST = "https://www.youtube.com/playlist?list=" + VIDEO_PLAYLIST_ID;

    private ExternalLinks() {
    }

    public static String shortVideo(String videoId) {
        return "https://youtu.be/" + videoId;
    }

    public static String playlistVideo(String videoId) {
        return "https://www.youtube.com/watch?v=" + videoId + "&list=" + VIDEO_PLAYLIST_ID;
    }
}
