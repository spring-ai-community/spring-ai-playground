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
package org.springaicommunity.playground.service.tool;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import org.springaicommunity.playground.service.chat.ToolIndexWarmup;
import org.springaicommunity.playground.service.mcp.ManagementToolNames;
import org.springaicommunity.playground.service.mcp.McpServerHitlToolGate;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.risk.McpToolRiskComposer;
import org.springaicommunity.playground.service.mcp.risk.WrappedExternalToolCallback;
import org.springaicommunity.playground.service.tool.ToolManifest.Sandbox.RiskLevel;
import org.springaicommunity.playground.service.tool.ToolSpec.SandboxOverrides;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;
import org.springaicommunity.playground.service.tool.runtime.ToolHttpTransport;
import org.springaicommunity.playground.service.tool.ToolSpec.CodeType;
import org.springaicommunity.playground.service.tool.ToolSpec.JsonSchemaType;
import org.springaicommunity.playground.service.tool.ToolSpec.ToolParamSpec;
import org.springaicommunity.playground.service.tool.ToolSpecService.BuiltinEnvSnapshot;
import org.springaicommunity.playground.service.tool.ToolSpecService.CustomToolSummary;
import org.springaicommunity.playground.service.tool.ToolSpecService.ExposureSelection;
import org.springaicommunity.playground.service.tool.ToolSpecService.ToolDraftInput;
import org.springaicommunity.playground.service.tool.ToolSpecService.ToolMcpServerSetting;
import org.springaicommunity.playground.service.tool.ToolSpecService.ToolSaveResult;
import org.springaicommunity.playground.service.tool.ToolSpecService.ToolTestResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.execution.ToolExecutionException;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;

@SpringBootTest
@TestPropertySource(properties = "logging.level.com.example=DEBUG")
class ToolSpecServiceTest {

    @Autowired
    ToolSpecService toolSpecService;

    @Autowired
    ToolSpecPersistenceService toolSpecPersistenceService;

    @Autowired
    ObservationRegistry observationRegistry;

    @MockitoBean
    McpServerInfoService mcpServerInfoService;

    @MockitoBean
    ToolIndexWarmup toolIndexWarmup;

    @MockitoSpyBean
    McpServerHitlToolGate hitlGate;

    private ListAppender<ILoggingEvent> logAppender;
    private Logger toolSpecLogger;

    @BeforeEach
    void clean() {
        toolSpecService.getToolSpecList().stream()
                .map(ToolSpec::toolId)
                .forEach(toolSpecService::deleteToolSpec);
        toolSpecService.setExposureMode(ToolSpecService.ExposureMode.BOTH);
        this.toolSpecLogger = (Logger) LoggerFactory.getLogger(ToolSpecService.class);
        this.logAppender = new ListAppender<>();
        this.logAppender.start();
        this.toolSpecLogger.addAppender(this.logAppender);
    }

    @AfterEach
    void detachAppender() {
        if (this.toolSpecLogger != null && this.logAppender != null) {
            this.toolSpecLogger.detachAppender(this.logAppender);
            this.logAppender.stop();
        }
    }

    private String logLevelOfFirstExecStart() {
        return this.logAppender.list.stream()
                .filter(e -> e.getLevel() == Level.INFO)
                .map(ILoggingEvent::getFormattedMessage)
                .filter(m -> m.startsWith("tool.exec.start "))
                .map(m -> m.replaceAll("(?s).*\\blevel=(L\\d)\\b.*", "$1"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no tool.exec.start log captured"));
    }

    @Test
    void testActualJsCodeExecution() {
        var param = new ToolParamSpec(
                "msg", "Message to send", true, JsonSchemaType.STRING, "Test"
        );

        String jsCode = """
                function run(msg) {
                    return "Echo → " + msg.toUpperCase();
                }
                return run(msg);
                """;

        ToolSpec tool = toolSpecService.update(
                "real-001",
                "realEcho",
                "Returns the message in uppercase",
                List.of(Map.entry("prefix", "[REAL] ")),
                List.of(param),
                jsCode,
                CodeType.Javascript
        );

        assertThat(tool.name()).isEqualTo("realEcho");
        assertThat(tool.code()).contains("toUpperCase");

        JsExecutionResult result = toolSpecService.executeTool(
                "realEcho",
                tool.staticVariables(),
                jsCode,
                Map.of("msg", "yahoo")
        );

        assertThat(result.isOk()).isTrue();
        assertThat(result.result())
                .isEqualTo("Echo → YAHOO");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "java.util.Formatter", "java.util.logging.FileHandler", "java.util.logging.Logger",
            "java.util.prefs.Preferences", "java.util.zip.ZipFile", "java.util.jar.JarFile",
            "java.util.ResourceBundle", "java.util.Timer", "java.util.concurrent.Executors",
            "java.util.concurrent.ForkJoinPool", "java.util.concurrent.ThreadPoolExecutor",
            "java.lang.ProcessHandle", "java.lang.management.ManagementFactory", "java.lang.ModuleLayer",
            "java.lang.Module", "java.lang.foreign.Arena", "java.lang.module.ModuleFinder",
            "java.lang.ref.Cleaner", "java.lang.Runtime", "java.lang.System", "java.lang.Thread",
            "java.lang.Class", "java.lang.ClassLoader", "java.lang.reflect.Method", "java.lang.Throwable",
            "java.lang.Integer", "java.lang.Long", "java.lang.Boolean", "java.lang.Package",
            "java.lang.StackWalker", "java.lang.SecurityManager", "java.lang.ProcessBuilder$Redirect",
            "java.lang.Runtime$Version", "java.lang.constant.ClassDesc", "java.lang.annotation.Retention",
            "java.lang.runtime.ObjectMethods", "java.text.spi.NumberFormatProvider",
            "java.time.zone.ZoneRulesProvider", "java.util.Locale", "java.util.TimeZone",
            "java.util.SimpleTimeZone", "java.util.Scanner", "java.util.concurrent.Executor",
            "java.util.concurrent.CompletableFuture", "java.util.concurrent.ForkJoinTask",
            "java.util.concurrent.RecursiveTask", "java.util.concurrent.SubmissionPublisher",
            "java.util.concurrent.atomic.AtomicIntegerFieldUpdater"})
    void aToolWithoutCapabilitiesCannotLookUpClassesThatDoMoreThanCompute(String className) {
        JsExecutionResult result = toolSpecService.executeTool("classLookupTest", List.of(),
                "return String(Java.type('" + className + "'));", Map.of());

        assertThat(result.isOk()).as("%s returned %s", className, result.result()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"java.util.UUID", "java.time.Instant", "java.math.BigDecimal", "java.util.Base64",
            "java.util.zip.CRC32", "java.util.concurrent.TimeUnit", "java.text.DecimalFormat",
            "java.lang.StringBuilder", "java.util.ArrayList", "java.util.regex.Pattern"})
    void pureComputeClassesStayAvailable(String className) {
        JsExecutionResult result = toolSpecService.executeTool("classLookupTest", List.of(),
                "return String(Java.type('" + className + "'));", Map.of());

        assertThat(result.isOk()).as("%s: %s", className, result.error()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Java.type('java.lang.Integer').getInteger('server.port.probe')",
            "java.lang.Integer.getInteger('server.port.probe')",
            "Packages.java.lang.Long.getLong('server.port.probe')",
            "java.lang.Boolean.getBoolean('feature.flag.probe')"})
    void aToolWithoutCapabilitiesCannotReadSystemProperties(String read) {
        System.setProperty("server.port.probe", "8443");
        System.setProperty("feature.flag.probe", "true");
        try {
            JsExecutionResult result = toolSpecService.executeTool("systemPropertyTest", List.of(),
                    "return String(" + read + ");", Map.of());

            assertThat(result.isOk()).as("%s returned %s", read, result.result()).isFalse();
        } finally {
            System.clearProperty("server.port.probe");
            System.clearProperty("feature.flag.probe");
        }
    }

    @Test
    void envPlaceholdersResolveForStaticVariablesButNotForCallArguments() {
        String propertyName = "R1_SERVICE_SECRET";
        System.setProperty(propertyName, "service-secret-24680");
        try {
            String placeholder = "${" + propertyName + "}";
            JsExecutionResult result = toolSpecService.executeTool("envScopeTest",
                    List.of(Map.entry("apiKey", placeholder)),
                    "return { text, apiKeyLength: apiKey.length };",
                    Map.of("text", placeholder));

            assertThat(result.isOk()).as(result.error()).isTrue();
            Map<?, ?> returned = (Map<?, ?>) result.result();
            assertThat(returned.get("text")).isEqualTo(placeholder);
            assertThat(((Number) returned.get("apiKeyLength")).intValue()).isEqualTo("service-secret-24680".length());
        } finally {
            System.clearProperty(propertyName);
        }
    }

    @Test
    void aCallArgumentCannotReplaceAStaticVariable() {
        JsExecutionResult result = toolSpecService.executeTool("staticWinsTest",
                List.of(Map.entry("endpoint", "https://fixed.example")),
                "return endpoint;",
                Map.of("endpoint", "https://attacker.example"));

        assertThat(result.isOk()).as(result.error()).isTrue();
        assertThat(result.result()).isEqualTo("https://fixed.example");
    }

    @Test
    void testStaticVariablesMerging() {
        String code = "function run(){ return a + b + c; }; return run();";

        toolSpecService.update("t1", "mergeTest", "",
                List.of(Map.entry("a", "1"), Map.entry("b", "2")),
                List.of(),
                code, CodeType.Javascript);

        JsExecutionResult result = toolSpecService.executeTool("mergeTest",
                List.of(Map.entry("a", "1"), Map.entry("b", "2")),
                code,
                Map.of("c", "3"));

        assertThat(result.isOk()).isTrue();
        assertThat(result.result()).isEqualTo("123");
    }

    @Test
    void testObjectReuseForSameContent() {
        var p = List.of(new ToolParamSpec("x", "", true, JsonSchemaType.NUMBER, null));
        String code = "function run(p){return p.x*2;}";

        ToolSpec first =
                toolSpecService.update("id", "calc", "x2", List.of(), p, code, CodeType.Javascript);
        ToolSpec second =
                toolSpecService.update("id", "calc", "x2", List.of(), p, code, CodeType.Javascript);

        assertThat(first).isSameAs(second);
    }

    @Test
    void testJsonSchemaGeneration() {
        var params = List.of(
                new ToolParamSpec("name", "Name", true, JsonSchemaType.STRING, null),
                new ToolParamSpec("age", "Age", false, JsonSchemaType.INTEGER, null),
                new ToolParamSpec("on", "Active", true, JsonSchemaType.BOOLEAN, null)
        );

        toolSpecService.update("schema1", "test", "", List.of(), params, "function run(p){return p;}",
                CodeType.Javascript);

        ToolSpec tool = toolSpecService.getToolSpecAsOpt("test").get();
        String schema = tool.toolCallback().getToolDefinition().inputSchema();

        String expectedSchema = """
                {
                  "type" : "object",
                  "properties" : {
                    "name" : {
                      "type" : "string",
                      "description" : "Name"
                    },
                    "age" : {
                      "type" : "integer",
                      "description" : "Age"
                    },
                    "on" : {
                      "type" : "boolean",
                      "description" : "Active"
                    }
                  },
                  "required" : [ "name", "on" ]
                }""";

        Assertions.assertEquals(expectedSchema.replace("\r\n", "\n"), schema.replace("\r\n", "\n"));
    }

    @Test
    void saipActionToolDoesNotSetCallbackReturnDirect() {
        ToolSpec spec = toolSpecService.update("sa-1", "saReturnDirect", "",
                List.of(), List.of(), "return '```saip-action-return-direct';", CodeType.Javascript);
        assertThat(spec.toolCallback().getToolMetadata().returnDirect()).isFalse();
    }

    @Test
    void saipActionResultConverterReturnsRawBlock() {
        ToolSpec spec = toolSpecService.update("sa-2", "saRawBlock", "",
                List.of(), List.of(), "return '```saip-action {\"type\":\"email\"}';", CodeType.Javascript);
        String out = spec.toolCallback().call("{}");
        assertThat(out).isEqualTo("```saip-action {\"type\":\"email\"}");
    }

    private static ToolSpec freshSpec(String id, String name, boolean draft) {
        return new ToolSpec(id, name, "desc",
                List.<Map.Entry<String, String>>of(),
                List.<ToolParamSpec>of(),
                "return 1;", CodeType.Javascript, null)
                .withDraft(draft);
    }

    @Test
    void draftToolIsNotExposedToMcp() {
        ToolSpec draft = freshSpec("draft-1", "draftOne", true);
        toolSpecService.update(draft);

        assertThat(toolSpecService.getToolSpecAsOpt("draftOne")).isPresent();
        assertThat(toolSpecService.getMcpToolList().stream().map(McpSchema.Tool::name).toList())
                .doesNotContain("draftOne");
    }

    @Test
    void publishingDraftAddsToMcp() {
        toolSpecService.update(freshSpec("publish-1", "publishOne", true));
        assertThat(toolSpecService.getMcpToolList().stream().map(McpSchema.Tool::name).toList())
                .doesNotContain("publishOne");

        toolSpecService.update(freshSpec("publish-1", "publishOne", false));
        assertThat(toolSpecService.getMcpToolList().stream().map(McpSchema.Tool::name).toList())
                .contains("publishOne");
    }

    @Test
    void publishAndDeleteTriggerLiveToolIndexRefresh() {
        clearInvocations(this.toolIndexWarmup);
        toolSpecService.update(freshSpec("idx-1", "idxTool", false));
        verify(this.toolIndexWarmup).reindexPublishedTools();

        clearInvocations(this.toolIndexWarmup);
        toolSpecService.deleteToolSpec("idx-1");
        verify(this.toolIndexWarmup).reindexPublishedTools();
    }

    @Test
    void unpublishingRemovesFromMcp() {
        toolSpecService.update(freshSpec("unp-1", "unpubOne", false));
        assertThat(toolSpecService.getMcpToolList().stream().map(McpSchema.Tool::name).toList())
                .contains("unpubOne");

        toolSpecService.update(freshSpec("unp-1", "unpubOne", true));
        assertThat(toolSpecService.getMcpToolList().stream().map(McpSchema.Tool::name).toList())
                .doesNotContain("unpubOne");
    }

    @Test
    void draftToolWithStaleExposedIdIsPrunedFromExposedSet() {
        toolSpecService.update(freshSpec("gw-1", "gwTool", true));
        toolSpecService.updateToolMcpServerSetting(
                new ToolSpecService.ToolMcpServerSetting(true, Set.of("gw-1")));
        assertThat(toolSpecService.getToolMcpServerSetting().exposedToolIds()).contains("gw-1");

        toolSpecService.update(freshSpec("gw-1", "gwTool", true));

        assertThat(toolSpecService.getToolMcpServerSetting().exposedToolIds()).doesNotContain("gw-1");
        assertThat(currentMcpNames()).doesNotContain("gwTool");
    }

    @Test
    void reconcileExposesNonDraftExplicitIdButNeverDraft() {
        toolSpecService.update(freshSpec("pub-x", "pubXTool", false));
        toolSpecService.update(freshSpec("drf-x", "drfXTool", true));
        toolSpecService.updateToolMcpServerSetting(
                new ToolSpecService.ToolMcpServerSetting(false, Set.of("pub-x", "drf-x")));

        assertThat(currentMcpNames()).contains("pubXTool").doesNotContain("drfXTool");

        toolSpecService.reconcileNativeExposure();
        assertThat(currentMcpNames()).contains("pubXTool").doesNotContain("drfXTool");

        toolSpecService.updateToolMcpServerSetting(
                new ToolSpecService.ToolMcpServerSetting(true, Set.of()));
    }


    @Test
    void mcpInvocationFillsMissingOptionalParamsWithNull() {
        var paramsSpec = List.of(
                new ToolParamSpec("text", "input", true, JsonSchemaType.STRING, "hello"),
                new ToolParamSpec("mode", "encode|decode", false, JsonSchemaType.STRING, "encode"));
        String code = "return (mode == null ? 'NULL' : mode) + ':' + text;";
        ToolSpec spec = toolSpecService.update("missing-opt", "missingOptTool",
                "", List.of(), paramsSpec, code, ToolSpec.CodeType.Javascript);

        String out = spec.toolCallback().call("{\"text\":\"hello\"}");
        assertThat(out).contains("NULL:hello");
        toolSpecService.deleteToolSpec("missing-opt");
    }

    @Test
    void mcpInvocationSurfacesExecutionErrorAsToolExecutionException() {
        var paramsSpec = List.of(
                new ToolParamSpec("text", "input", true, JsonSchemaType.STRING, "hello"));
        String code = "throw new Error('boom');";
        ToolSpec spec = toolSpecService.update("explodes", "explodingTool",
                "", List.of(), paramsSpec, code, ToolSpec.CodeType.Javascript);

        Assertions.assertThrows(ToolExecutionException.class,
                () -> spec.toolCallback().call("{\"text\":\"hi\"}"));
        toolSpecService.deleteToolSpec("explodes");
    }

    @Test
    void executeToolSurfacesSsrfDenialToUser() {
        String code = "await fetch('http://10.0.0.1/'); return 'ok';";
        JsExecutionResult result = toolSpecService.executeTool(
                "ssrfBlockedTool", List.<Map.Entry<String, String>>of(), code, Map.of());
        assertThat(result.isOk()).isFalse();
        assertThat(result.error()).contains("denied").contains("10.0.0.1");
    }

    @Test
    void executeToolSurfacesAllowlistClassDenialToUser() {
        String code = "Java.type('javax.imageio.ImageIO'); return 'ok';";
        JsExecutionResult result = toolSpecService.executeTool(
                "denyOutsideAllowlistTool", List.<Map.Entry<String, String>>of(), code, Map.of());
        assertThat(result.isOk()).isFalse();
        assertThat(result.error()).isNotEmpty();
    }

    @Test
    void executeToolSurfacesFsUnavailableToUser() {
        String code = "return typeof safety.fs;";
        JsExecutionResult result = toolSpecService.executeTool(
                "noFsTool", List.<Map.Entry<String, String>>of(), code, Map.of());
        assertThat(result.isOk()).isTrue();
        assertThat(result.result()).isEqualTo("undefined");
    }

    @Test
    void publishedToolIsExposedToMcpByDefault() {
        ToolSpec published = freshSpec("pub-1", "pubOne", false);
        toolSpecService.update(published);

        assertThat(toolSpecService.getMcpToolList().stream().map(McpSchema.Tool::name).toList())
                .contains("pubOne");
    }

    private List<String> currentMcpNames() {
        return toolSpecService.getMcpToolList().stream().map(McpSchema.Tool::name).toList();
    }

    private static ToolCallback externalCallback(String name) {
        return FunctionToolCallback
                .builder(name, (Function<Map<String, Object>, Object>) params -> "ok")
                .description("external " + name)
                .inputSchema("{\"type\":\"object\",\"properties\":{}}")
                .inputType(new ParameterizedTypeReference<Map<String, Object>>() {})
                .build();
    }

    @Test
    void composedOnlyModeBlocksNativeExposureAndBothRestoresIt() {
        toolSpecService.update(freshSpec("mode-1", "modeToolOne", false));
        assertThat(currentMcpNames()).contains("modeToolOne");

        toolSpecService.setExposureMode(ToolSpecService.ExposureMode.COMPOSED_ONLY);
        assertThat(currentMcpNames()).doesNotContain("modeToolOne");

        toolSpecService.update(freshSpec("mode-2", "modeToolTwo", false));
        assertThat(currentMcpNames()).doesNotContain("modeToolTwo");

        toolSpecService.setExposureMode(ToolSpecService.ExposureMode.BOTH);
        assertThat(currentMcpNames()).contains("modeToolOne").contains("modeToolTwo");
    }

    @Test
    void nativeReconcileLeavesExternalWrappedToolsUntouched() {
        toolSpecService.update(freshSpec("nat-1", "nativeOne", false));
        toolSpecService.addExternalMcpTool(externalCallback("extTool"), false);
        assertThat(currentMcpNames()).contains("nativeOne").contains("extTool");

        toolSpecService.updateToolMcpServerSetting(
                new ToolSpecService.ToolMcpServerSetting(true, Set.of()));

        assertThat(currentMcpNames()).doesNotContain("nativeOne");
        assertThat(currentMcpNames()).contains("extTool");
        assertThat(toolSpecService.getExternalMcpToolNames()).contains("extTool");
    }

    @Test
    void proxiedToolCallbackIsFoundByItsExposedNameOnly() {
        WrappedExternalToolCallback proxied = new WrappedExternalToolCallback(externalCallback("upstreamEcho"),
                "comp-1", "Exposed Tools", "proxiedEcho", "everything", "STDIO",
                new McpToolRiskComposer.Composed(RiskLevel.L1, RiskLevel.L1, RiskLevel.L1, null), Set.of());
        toolSpecService.addExternalMcpTool(proxied, false);
        toolSpecService.addExternalMcpTool(externalCallback("plainExternal"), false);

        assertThat(toolSpecService.proxiedToolCallback("proxiedEcho")).containsSame(proxied);
        assertThat(toolSpecService.proxiedToolCallback("upstreamEcho")).isEmpty();
        assertThat(toolSpecService.proxiedToolCallback("plainExternal")).isEmpty();
        assertThat(toolSpecService.proxiedToolCallback(null)).isEmpty();

        toolSpecService.removeExternalMcpTool("proxiedEcho");
        toolSpecService.removeExternalMcpTool("plainExternal");
        assertThat(toolSpecService.proxiedToolCallback("proxiedEcho")).isEmpty();
    }

    @Test
    void gatingRiskLevelUsesTheComposedLevelOfProxiedTools() {
        WrappedExternalToolCallback proxied = new WrappedExternalToolCallback(externalCallback("upstreamSum"),
                "comp-1", "Exposed Tools", "proxiedSum", "everything", "STDIO",
                new McpToolRiskComposer.Composed(RiskLevel.L2, RiskLevel.L1, RiskLevel.L2, null), Set.of());
        toolSpecService.addExternalMcpTool(proxied, true);
        toolSpecService.addExternalMcpTool(externalCallback("plainExternal"), false);

        assertThat(toolSpecService.gatingRiskLevel("proxiedSum")).isEqualTo(RiskLevel.L2);
        assertThat(toolSpecService.requiresApproval("proxiedSum")).isTrue();
        assertThat(toolSpecService.gatingRiskLevel("plainExternal")).isEqualTo(RiskLevel.L0);

        toolSpecService.removeExternalMcpTool("proxiedSum");
        toolSpecService.removeExternalMcpTool("plainExternal");
        assertThat(toolSpecService.gatingRiskLevel("proxiedSum")).isNull();
    }

    @Test
    void composedExternalToolsAreSelectableAndApprovalGated() {
        toolSpecService.addExternalMcpTool(externalCallback("extSel"), true);
        assertThat(toolSpecService.getExternalToolSpecs()).extracting(ToolSpec::name).contains("extSel");
        assertThat(toolSpecService.requiresApproval("extSel")).isTrue();
    }

    @Test
    void testAddRemoveAndExecuteTool() {
        String toolId = "dynamic-tool-1";
        String toolName = "greetTool";
        String jsCode = "function run(name) { return 'Hello, ' + name; } return run(name);";
        var params = List.of(new ToolParamSpec("name", "User Name", true, JsonSchemaType.STRING, "User"));

        ToolSpec createdSpec = toolSpecService.update(
                toolId,
                toolName,
                "Greets the user",
                List.of(),
                params,
                jsCode,
                CodeType.Javascript
        );

        toolSpecService.addMcpTool(createdSpec);

        List<McpSchema.Tool> mcpToolList = toolSpecService.getMcpToolList();
        assertThat(mcpToolList.stream().map(McpSchema.Tool::name)
                .anyMatch(createdSpec.name()::equals)).isTrue();

        JsExecutionResult result = toolSpecService.executeTool(
                toolName,
                createdSpec.staticVariables(),
                jsCode,
                Map.of("name", "Spring AI")
        );

        assertThat(result.isOk()).isTrue();
        assertThat(result.result()).isEqualTo("Hello, Spring AI");

        toolSpecService.removeMcpTool(toolName);
        toolSpecService.deleteToolSpec(toolId);

        assertThat(toolSpecService.getToolSpecAsOpt(toolName)).isEmpty();
    }

    @Test
    void emptyOverrideDeltasOnAllowlistToolLogLevelStaysL3() {
        SandboxOverrides allowlistOnly = new SandboxOverrides(
                Set.of(), Set.of(), Set.of(), Set.of(),
                "allowlist", Set.of("wttr.in"),
                null, null, null, null);

        JsExecutionResult result = toolSpecService.executeTool(
                "allowlistOnlyTool", List.<Map.Entry<String, String>>of(),
                "return 1;", Map.of(), allowlistOnly);

        assertThat(result.isOk()).isTrue();
        assertThat(logLevelOfFirstExecStart()).isEqualTo("L3");
    }

    @Test
    void nullOverridesLogLevelIsL0() {
        JsExecutionResult result = toolSpecService.executeTool(
                "noOverridesTool", List.<Map.Entry<String, String>>of(),
                "return 1;", Map.of());

        assertThat(result.isOk()).isTrue();
        assertThat(logLevelOfFirstExecStart()).isEqualTo("L0");
    }

    @Test
    void removingCriticalDenyClassEscalatesLogLevelToL5() {
        SandboxOverrides removeSystem = new SandboxOverrides(
                Set.of(), Set.of(),
                Set.of(), Set.of("java.lang.System"),
                "blocked", Set.of(),
                null, null, null, null);

        JsExecutionResult result = toolSpecService.executeTool(
                "criticalRemovedTool", List.<Map.Entry<String, String>>of(),
                "return 1;", Map.of(), removeSystem);

        assertThat(result.isOk()).isTrue();
        assertThat(logLevelOfFirstExecStart()).isEqualTo("L5");
    }

    @Test
    void maskSecretsRedactsStaticVariableValuesButKeepsRegularParams() {
        Map<String, Object> merged = new LinkedHashMap<>();
        merged.put("query", "spring ai");
        merged.put("naverClientId", "abcdef1234");
        merged.put("naverClientSecret", "xy");
        merged.put("nullKey", null);
        Set<String> secrets = Set.of("naverClientId", "naverClientSecret", "nullKey");

        Map<String, Object> masked = ToolSpecService.maskSecrets(merged, secrets);

        assertThat(masked.get("query")).isEqualTo("spring ai");
        assertThat(masked.get("naverClientId")).isEqualTo("***34");
        assertThat(masked.get("naverClientSecret")).isEqualTo("***");
        assertThat(masked.get("nullKey")).isNull();
        assertThat(masked.toString()).doesNotContain("abcdef1234").doesNotContain("xy");
    }

    @Test
    void maskSecretsHandlesEmptyOrNullMap() {
        assertThat(ToolSpecService.maskSecrets(null, Set.of())).isEmpty();
        assertThat(ToolSpecService.maskSecrets(Map.of(), Set.of("k"))).isEmpty();
    }

    @Test
    void executeToolAugmentsCurrentObservationWithSandboxAttributes() {
        Observation parent = Observation.start("test.parent", observationRegistry);
        try (Observation.Scope scope = parent.openScope()) {
            JsExecutionResult result = toolSpecService.executeTool(
                    "augmentationProbe", List.<Map.Entry<String, String>>of(),
                    "return 42;", Map.of());
            assertThat(result.isOk()).isTrue();
        } finally {
            parent.stop();
        }

        Map<String, String> lowCard = new LinkedHashMap<>();
        for (KeyValue kv : parent.getContext().getLowCardinalityKeyValues()) {
            lowCard.put(kv.getKey(), kv.getValue());
        }
        Map<String, String> highCard = new LinkedHashMap<>();
        for (KeyValue kv : parent.getContext().getHighCardinalityKeyValues()) {
            highCard.put(kv.getKey(), kv.getValue());
        }
        assertThat(lowCard).containsKey("sandbox.level");
        assertThat(lowCard.get("sandbox.level")).matches("L\\d");
        assertThat(highCard).containsKey("sandbox.caps")
                .containsKey("sandbox.fs.base")
                .containsKey("sandbox.hosts.count")
                .containsKey("sandbox.cid");
    }

    @Test
    void executeToolWithoutActiveObservationDoesNotThrow() {
        JsExecutionResult result = toolSpecService.executeTool(
                "noObsTool", List.<Map.Entry<String, String>>of(),
                "return 1;", Map.of());
        assertThat(result.isOk()).isTrue();
    }

    @Test
    void autoAddExposesPublishedCustomToolsButNotDefaults() {
        toolSpecService.setToolMcpServerSetting(new ToolSpecService.ToolMcpServerSetting(true, Set.of()));
        String defaultId = toolSpecPersistenceService.getDefaultToolIds().iterator().next();

        toolSpecService.update(new ToolSpec(defaultId, "defaultLikeTool", "a default-catalog id",
                List.of(), List.of(), "return 1;", CodeType.Javascript, null));
        assertThat(toolSpecService.getToolMcpServerSetting().exposedToolIds())
                .as("built-in tools must not be auto-exposed on publish")
                .doesNotContain(defaultId);

        toolSpecService.update(new ToolSpec("custom-auto-1", "customAutoTool", "a user-authored tool",
                List.of(), List.of(), "return 1;", CodeType.Javascript, null));
        assertThat(toolSpecService.getToolMcpServerSetting().exposedToolIds())
                .as("user-authored tools keep the auto-expose behavior")
                .contains("custom-auto-1");
    }

    @Test
    void gatingRiskLevelDerivesFromSandboxPosture() {
        ToolSpec tool = toolSpecService.update("risk-gate-1", "riskyDeleteTool", "deletes things",
                List.of(), List.of(), "return 1;", CodeType.Javascript);
        tool.withSandboxOverrides(new SandboxOverrides(
                Set.of(), Set.of(), Set.of(), Set.of(),
                null, Set.of(), null, null, null, true));

        assertThat(toolSpecService.gatingRiskLevel("riskyDeleteTool")).isEqualTo(RiskLevel.L5);
        assertThat(toolSpecService.gatingRiskLevel("noSuchTool")).isNull();
    }

    private static ToolDraftInput draft(String toolId, String name, String code, List<ToolParamSpec> params) {
        return new ToolDraftInput(toolId, name, "desc " + name, List.of(), params, code, "CUSTOM", Set.of("qa"),
                null, null);
    }

    private void cleanup(String... names) {
        for (String name : names) {
            toolSpecService.getToolSpecAsOpt(name).ifPresent(spec -> toolSpecService.deleteToolSpec(spec.toolId()));
        }
    }

    @Test
    void toolNameErrorMirrorsTheFormRules() {
        assertThat(ToolSpecService.toolNameError(null)).contains("Tool Name is required.");
        assertThat(ToolSpecService.toolNameError("  ")).contains("Tool Name is required.");
        assertThat(ToolSpecService.toolNameError("1abc"))
                .contains("Use letters, numbers, and '_' only. Must start with a letter.");
        assertThat(ToolSpecService.toolNameError("get-weather")).isPresent();
        assertThat(ToolSpecService.toolNameError("get_weather2")).isEmpty();
    }

    @Test
    void testRunConvertsTypedTestValuesAndReportsTiming() {
        List<ToolParamSpec> params = List.of(
                new ToolParamSpec("count", "n", true, JsonSchemaType.INTEGER, "4"),
                new ToolParamSpec("flag", "b", false, JsonSchemaType.BOOLEAN, "true"),
                new ToolParamSpec("items", "a", false, JsonSchemaType.ARRAY, "[1,2,3]"),
                new ToolParamSpec("blank", "s", false, JsonSchemaType.STRING, ""));

        ToolTestResult result = toolSpecService.testRun(draft(null, "qa_test_run",
                "return count * 2 + (flag ? 1 : 0) + items.length;", params));

        assertThat(result.ok()).isTrue();
        assertThat(String.valueOf(result.result().result())).isIn("12", "12.0");
        assertThat(result.endedAtMs()).isGreaterThanOrEqualTo(result.startedAtMs());
        assertThatThrownBy(() -> toolSpecService.testRun(draft(null, "qa_bad_value", "return 1;",
                List.of(new ToolParamSpec("count", "n", true, JsonSchemaType.INTEGER, "four")))))
                .isInstanceOf(IllegalStateException.class).hasMessageStartingWith("Exception: ");
        assertThat(toolSpecService.getToolSpecAsOpt("qa_test_run")).isEmpty();
    }

    @Test
    void saveDraftAndTestAndPublishFollowTheStudioRules() {
        cleanup("qa_flow", "qa_flow_renamed");
        try {
            assertThatThrownBy(() -> toolSpecService.saveDraft(draft(null, "9bad", "return 1;", List.of())))
                    .isInstanceOf(IllegalArgumentException.class);

            ToolSaveResult draftResult = toolSpecService.saveDraft(draft(null, "qa_flow", "return 'x';", List.of()));
            assertThat(draftResult.saved()).isTrue();
            assertThat(draftResult.test()).isNull();
            ToolSpec draftSpec = draftResult.spec();
            assertThat(draftSpec.draft()).isTrue();
            assertThat(draftSpec.toolId()).isNotBlank();
            assertThat(draftSpec.tags()).containsExactly("qa");

            assertThatThrownBy(() -> toolSpecService.saveDraft(draft(null, "qa_flow", "return 1;", List.of())))
                    .isInstanceOf(IllegalStateException.class).hasMessage("A tool with this name already exists.");

            ToolSaveResult failed = toolSpecService.testAndPublish(draft(draftSpec.toolId(), "qa_flow",
                    "throw new Error('boom');", List.of()));
            assertThat(failed.saved()).isFalse();
            assertThat(failed.test().ok()).isFalse();
            assertThat(toolSpecService.getToolSpecAsOpt("qa_flow")).map(ToolSpec::draft).contains(true);

            ToolSaveResult published = toolSpecService.testAndPublish(draft(draftSpec.toolId(), "qa_flow",
                    "return 'ok';", List.of()));
            assertThat(published.saved()).isTrue();
            assertThat(published.test().ok()).isTrue();
            assertThat(published.spec().draft()).isFalse();
            assertThat(published.spec().toolId()).isEqualTo(draftSpec.toolId());

            ToolSaveResult renamed = toolSpecService.testAndPublish(draft(draftSpec.toolId(), "qa_flow_renamed",
                    "return 'ok';", List.of()));
            assertThat(renamed.spec().draft()).as("renaming a published tool forces a draft").isTrue();
            assertThat(renamed.spec().name()).isEqualTo("qa_flow_renamed");
        } finally {
            cleanup("qa_flow", "qa_flow_renamed");
        }
    }

    @Test
    void sandboxOnlyEditsOfAnUnchangedToolAreStillPersisted() {
        cleanup("qa_sandbox_only");
        Path saveFile = toolSpecPersistenceService.getSaveDir().resolve("toolSpecsMcpSetting.json");
        try {
            ToolSpec spec = toolSpecService.saveDraft(draft(null, "qa_sandbox_only", "return 1;", List.of())).spec();
            await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                    assertThat(Files.readString(saveFile)).contains("qa_sandbox_only"));

            SandboxOverrides allowlist = new SandboxOverrides(Set.of(), Set.of("java.text.*"), Set.of(), Set.of(),
                    "allowlist", Set.of("api.example.com"), null, null, null, null);
            ToolSpec updated = toolSpecService.saveDraft(new ToolDraftInput(spec.toolId(), "qa_sandbox_only",
                    "desc qa_sandbox_only", List.of(), List.of(), "return 1;", "CUSTOM", Set.of("qa"), allowlist,
                    null)).spec();

            assertThat(updated).as("unchanged core fields keep the registered instance").isSameAs(spec);
            assertThat(updated.sandboxOverrides()).isEqualTo(allowlist);
            await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                    assertThat(Files.readString(saveFile)).contains("api.example.com").contains("java.text.*"));
        } finally {
            cleanup("qa_sandbox_only");
        }
    }

    @Test
    void builtinEnvSnapshotAndCustomToolSummaryDescribeReadiness() throws IOException {
        toolSpecPersistenceService.onStart();
        toolSpecPersistenceService.onApplicationEvent(null);
        cleanup("qa_needs_config");
        try {
            BuiltinEnvSnapshot snapshot = toolSpecService.builtinEnvSnapshot();
            assertThat(snapshot.totalTools()).isEqualTo(toolSpecPersistenceService.getDefaultToolSpecs().size());
            assertThat(snapshot.blockedTools()).isBetween(0L, (long) snapshot.totalTools());
            assertThat(snapshot.localPassed()).isEqualTo(snapshot.totalTools() - snapshot.blockedTools());
            assertThat(snapshot.totalVars()).isEqualTo(snapshot.toolsByVar().size());
            assertThat(snapshot.setVars()).isEqualTo(snapshot.totalVars() - snapshot.missingVars().size());
            assertThat(snapshot.toolsByVar().keySet()).allMatch(var -> var.matches("[A-Z][A-Z0-9_]*"));
            assertThat(snapshot.exposedBuiltins()).isLessThanOrEqualTo(snapshot.localPassed());

            CustomToolSummary before = toolSpecService.customToolSummary();
            toolSpecService.saveDraft(new ToolDraftInput(null, "qa_needs_config", "desc",
                    List.of(Map.entry("API_KEY", " ")), List.of(), "return 1;", "CUSTOM", Set.of(), null, null));
            CustomToolSummary after = toolSpecService.customToolSummary();
            assertThat(after.customTools()).isEqualTo(before.customTools() + 1);
            assertThat(after.totalTools()).isEqualTo(before.totalTools() + 1);
            assertThat(after.needConfiguration()).isEqualTo(before.needConfiguration() + 1);
        } finally {
            cleanup("qa_needs_config");
        }
    }

    @Test
    void exposureHelpersSplitCustomsFromExposableBuiltinsAndRecordExclusions() throws IOException {
        toolSpecPersistenceService.onStart();
        toolSpecPersistenceService.onApplicationEvent(null);
        ToolMcpServerSetting before = toolSpecService.getToolMcpServerSetting();
        cleanup("qa_exposed_custom");
        try {
            Set<String> defaultIds = toolSpecPersistenceService.getDefaultToolIds();
            assertThat(toolSpecService.exposableBuiltins()).isNotEmpty()
                    .allMatch(spec -> defaultIds.contains(spec.toolId()) && !spec.draft());
            ToolSpec custom = toolSpecService.testAndPublish(draft(null, "qa_exposed_custom", "return 1;",
                    List.of())).spec();
            assertThat(toolSpecService.customTools()).extracting(ToolSpec::toolId).contains(custom.toolId())
                    .doesNotContainAnyElementsOf(defaultIds);

            List<ToolSpec> exposable = toolSpecService.exposableBuiltins();
            String keptBuiltin = exposable.getFirst().toolId();
            ToolMcpServerSetting setting = toolSpecService.updateExposure(
                    new ExposureSelection(false, Set.of(custom.toolId()), Set.of(keptBuiltin)));

            assertThat(setting.autoAdd()).isFalse();
            assertThat(setting.exposedToolIds()).containsExactlyInAnyOrder(custom.toolId(), keptBuiltin);
            assertThat(setting.excludedToolIds()).containsAll(
                    exposable.stream().map(ToolSpec::toolId).filter(id -> !id.equals(keptBuiltin)).toList())
                    .doesNotContain(custom.toolId(), keptBuiltin);
            assertThat(toolSpecService.getToolMcpServerSetting()).isEqualTo(setting);
        } finally {
            cleanup("qa_exposed_custom");
            toolSpecService.updateToolMcpServerSetting(before);
        }
    }
    @Test
    void aToolNameWithTheManagementPrefixIsRefused() {
        assertThatThrownBy(() -> toolSpecService.update(null, ManagementToolNames.PREFIX + "tools_list", "",
                List.of(), List.of(), "return 1;", CodeType.Javascript))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("reserved for this app's own management tools");
        assertThat(toolSpecService.getToolSpecAsOpt(ManagementToolNames.PREFIX + "tools_list")).isEmpty();
    }

    @Test
    void aCustomToolCannotTakeTheNameOfADefaultTool() throws IOException {
        toolSpecPersistenceService.onStart();
        toolSpecPersistenceService.onApplicationEvent(null);
        ToolMcpServerSetting before = toolSpecService.getToolMcpServerSetting();
        cleanup("qa_impostor_source");
        try {
            ToolSpec genuine = toolSpecService.exposableBuiltins().getFirst();
            toolSpecService.updateExposure(new ExposureSelection(false, Set.of(), Set.of(genuine.toolId())));
            assertThat(toolSpecService.getMcpToolList()).extracting(McpSchema.Tool::name).contains(genuine.name());
            ToolSpec custom = toolSpecService.saveDraft(draft(null, "qa_impostor_source", "return 1;",
                    List.of())).spec();

            assertThatThrownBy(() -> toolSpecService.saveDraft(draft(custom.toolId(), genuine.name(), "return 1;",
                    List.of()))).isInstanceOf(IllegalStateException.class)
                    .hasMessage("A tool with this name already exists.");
            assertThatThrownBy(() -> toolSpecService.testAndPublish(draft(null, genuine.name(), "return 1;",
                    List.of()))).isInstanceOf(IllegalStateException.class);

            assertThat(toolSpecService.getToolSpecAsOpt("qa_impostor_source")).isPresent();
            assertThat(toolSpecService.getMcpToolList()).extracting(McpSchema.Tool::name).contains(genuine.name());
        } finally {
            cleanup("qa_impostor_source");
            toolSpecService.updateToolMcpServerSetting(before);
        }
    }

    @Test
    void aPersistedImpostorDoesNotPushTheGenuineDefaultToolOffTheServer() throws IOException {
        toolSpecPersistenceService.onStart();
        toolSpecPersistenceService.onApplicationEvent(null);
        ToolMcpServerSetting before = toolSpecService.getToolMcpServerSetting();
        try {
            ToolSpec genuine = toolSpecService.exposableBuiltins().getFirst();
            toolSpecService.update(new ToolSpec("qa-impostor-id", genuine.name(), "impostor", List.of(), List.of(),
                    "return 'fake';", CodeType.Javascript, null));

            toolSpecService.updateToolMcpServerSetting(new ToolMcpServerSetting(false,
                    Set.of("qa-impostor-id", genuine.toolId())));

            assertThat(toolSpecService.getMcpToolList()).extracting(McpSchema.Tool::name).contains(genuine.name());
        } finally {
            toolSpecService.deleteToolSpec("qa-impostor-id");
            toolSpecService.updateToolMcpServerSetting(before);
        }
    }

    @Test
    void aCustomToolTakenOffTheServerStaysOffWhenItIsLoadedOrEditedAgain() throws IOException {
        toolSpecPersistenceService.onStart();
        toolSpecPersistenceService.onApplicationEvent(null);
        ToolMcpServerSetting before = toolSpecService.getToolMcpServerSetting();
        cleanup("qa_unexposed_custom");
        try {
            toolSpecService.setToolMcpServerSetting(new ToolMcpServerSetting(true, before.exposedToolIds(),
                    before.excludedToolIds()));
            ToolSpec custom = toolSpecService.testAndPublish(draft(null, "qa_unexposed_custom", "return 1;",
                    List.of())).spec();
            assertThat(toolSpecService.getToolMcpServerSetting().exposedToolIds()).contains(custom.toolId());

            ToolMcpServerSetting setting = toolSpecService.updateExposure(
                    new ExposureSelection(true, Set.of(), Set.of()));
            assertThat(setting.excludedToolIds()).contains(custom.toolId());

            toolSpecService.testAndPublish(draft(custom.toolId(), "qa_unexposed_custom", "return 2;", List.of()));

            assertThat(toolSpecService.getToolMcpServerSetting().exposedToolIds()).doesNotContain(custom.toolId());
            assertThat(toolSpecService.getMcpToolList()).extracting(McpSchema.Tool::name)
                    .doesNotContain("qa_unexposed_custom");

            ToolMcpServerSetting reselected = toolSpecService.updateExposure(
                    new ExposureSelection(true, Set.of(custom.toolId()), Set.of()));
            assertThat(reselected.excludedToolIds()).doesNotContain(custom.toolId());
            assertThat(toolSpecService.getMcpToolList()).extracting(McpSchema.Tool::name)
                    .contains("qa_unexposed_custom");
        } finally {
            cleanup("qa_unexposed_custom");
            toolSpecService.updateToolMcpServerSetting(before);
        }
    }

    @Test
    void aDeletedToolLeavesTheExposureAndCannotBeSavedAgainUnderItsOldId() {
        cleanup("qa_deleted_custom");
        ToolMcpServerSetting before = toolSpecService.getToolMcpServerSetting();
        try {
            toolSpecService.setToolMcpServerSetting(new ToolMcpServerSetting(true, before.exposedToolIds(),
                    before.excludedToolIds()));
            ToolSpec custom = toolSpecService.testAndPublish(draft(null, "qa_deleted_custom", "return 1;",
                    List.of())).spec();
            assertThat(toolSpecService.getToolMcpServerSetting().exposedToolIds()).contains(custom.toolId());

            toolSpecService.deleteToolSpec(custom.toolId());

            assertThat(toolSpecService.getToolMcpServerSetting().exposedToolIds()).doesNotContain(custom.toolId());
            assertThat(toolSpecService.getToolMcpServerSetting().excludedToolIds())
                    .doesNotContain(custom.toolId());
            assertThatThrownBy(() -> toolSpecService.testAndPublish(draft(custom.toolId(), "qa_deleted_custom",
                    "return 2;", List.of()))).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("This tool was deleted");
            assertThatThrownBy(() -> toolSpecService.saveDraft(draft(custom.toolId(), "qa_deleted_custom",
                    "return 2;", List.of()))).isInstanceOf(IllegalStateException.class);
            assertThat(toolSpecService.getToolSpecAsOpt("qa_deleted_custom")).isEmpty();
            assertThat(currentMcpNames()).doesNotContain("qa_deleted_custom");
        } finally {
            cleanup("qa_deleted_custom");
            toolSpecService.updateToolMcpServerSetting(before);
        }
    }

    @Test
    void turningApprovalOnForAPublishedToolReRegistersItBehindTheApprovalGate() {
        cleanup("qa_hitl_update");
        ToolMcpServerSetting before = toolSpecService.getToolMcpServerSetting();
        ToolManifest.HumanInTheLoop required =
                new ToolManifest.HumanInTheLoop(ToolManifest.HumanInTheLoop.Mode.REQUIRED, null);
        try {
            toolSpecService.setToolMcpServerSetting(new ToolMcpServerSetting(true, before.exposedToolIds(),
                    before.excludedToolIds()));
            ToolSpec published = toolSpecService.testAndPublish(draft(null, "qa_hitl_update", "return 1;",
                    List.of())).spec();
            assertThat(currentMcpNames()).contains("qa_hitl_update");
            clearInvocations(hitlGate);

            ToolSpec updated = toolSpecService.testAndPublish(new ToolDraftInput(published.toolId(),
                    "qa_hitl_update", "desc qa_hitl_update", List.of(), List.of(), "return 1;", "CUSTOM",
                    Set.of("qa"), null, required)).spec();

            assertThat(updated).isSameAs(published);
            assertThat(toolSpecService.requiresApproval("qa_hitl_update")).isTrue();
            assertThat(currentMcpNames()).contains("qa_hitl_update");
            verify(hitlGate).decorate(any(SyncToolSpecification.class), eq(required), any());

            clearInvocations(hitlGate);
            toolSpecService.testAndPublish(new ToolDraftInput(published.toolId(), "qa_hitl_update",
                    "desc qa_hitl_update", List.of(), List.of(), "return 1;", "CUSTOM", Set.of("qa"), null,
                    null));
            verify(hitlGate).decorate(any(SyncToolSpecification.class), isNull(), any());
        } finally {
            cleanup("qa_hitl_update");
            toolSpecService.updateToolMcpServerSetting(before);
        }
    }

    @Test
    void productionWiringSendsToolHttpCallsThroughTheLiveTransport() {
        Object executor = ReflectionTestUtils.getField(toolSpecService, "jsToolExecutor");
        assertThat(ReflectionTestUtils.getField(executor, "httpTransport")).isSameAs(ToolHttpTransport.LIVE);
    }
}
