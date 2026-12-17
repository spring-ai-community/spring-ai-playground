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
package org.springaicommunity.playground.webui;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.proxy.ProxyExecutable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class FrontendScriptSafetyTest {

    private static final String CHAT_MARKDOWN_SCRIPT = readScript("chat-markdown-enhance.js");
    private static final String ADD_TO_AI_SCRIPT = readScript("add-to-ai.js");
    private static final String BROWSER_URL_SHIM = """
            function URL(text) {
              const host = hostOf(String(text));
              if (host === null) throw new TypeError('Invalid URL');
              this.hostname = host;
            }""";

    private Context context;

    @BeforeEach
    void openScriptContext() {
        this.context = Context.newBuilder("js").build();
        this.context.getBindings("js").putMember("hostOf", (ProxyExecutable) arguments -> hostOf(
                arguments[0].asString()));
        this.context.eval("js", BROWSER_URL_SHIM);
        this.context.eval("js", jsConstant(CHAT_MARKDOWN_SCRIPT, "TOOLTIP_MARKUP_KEYS"));
        this.context.eval("js", jsConstant(CHAT_MARKDOWN_SCRIPT, "CHART_LINK_KEYS"));
        this.context.eval("js", jsFunction(CHAT_MARKDOWN_SCRIPT, "hasMarkup"));
        this.context.eval("js", jsFunction(CHAT_MARKDOWN_SCRIPT, "isWebLink"));
        this.context.eval("js", jsFunction(CHAT_MARKDOWN_SCRIPT, "withoutChartMarkup"));
        this.context.eval("js", jsFunction(CHAT_MARKDOWN_SCRIPT, "plainTooltip"));
        this.context.eval("js", jsFunction(CHAT_MARKDOWN_SCRIPT, "plainDataView"));
        this.context.eval("js", jsFunction(ADD_TO_AI_SCRIPT, "isLocalAddress"));
        this.context.eval("js", jsFunction(ADD_TO_AI_SCRIPT, "serverOf"));
    }

    @AfterEach
    void closeScriptContext() {
        this.context.close();
    }

    @Test
    void chartTooltipsLoseTheirMarkupAndStylingWhereverTheyAreNested() {
        String cleaned = json("withoutChartMarkup({"
                + "tooltip: {trigger: 'item', formatter: '<img src=x onerror=alert(1)>', extraCssText: 'position:fixed',"
                + " className: 'evil'},"
                + "series: [{type: 'pie', tooltip: {formatter: '{b} & {c}', className: 'evil'}, data: [1, 2]}]})");

        assertThat(cleaned).isEqualTo("{\"tooltip\":{\"trigger\":\"item\"},"
                + "\"series\":[{\"type\":\"pie\",\"tooltip\":{},\"data\":[1,2]}]}");
    }

    @Test
    void aPlainTextTooltipTemplateAndEverythingOutsideTooltipsAreKept() {
        String kept = json("withoutChartMarkup({"
                + "tooltip: {trigger: 'axis', formatter: '{b}: {c}'},"
                + "title: {text: '<b>Sales</b>', className: 'title'}, xAxis: {data: ['a', 'b']}})");

        assertThat(kept).isEqualTo("{\"tooltip\":{\"trigger\":\"axis\",\"formatter\":\"{b}: {c}\"},"
                + "\"title\":{\"text\":\"<b>Sales</b>\",\"className\":\"title\"},\"xAxis\":{\"data\":[\"a\",\"b\"]}}");
    }

    @Test
    void theCallersOptionIsNotChangedAndOddTooltipValuesPassThrough() {
        assertThat(json("(() => { const option = {tooltip: {extraCssText: 'x'}}; withoutChartMarkup(option);"
                + " return option; })()")).isEqualTo("{\"tooltip\":{\"extraCssText\":\"x\"}}");
        assertThat(json("withoutChartMarkup({tooltip: false, series: null})"))
                .isEqualTo("{\"tooltip\":false,\"series\":null}");
        assertThat(json("withoutChartMarkup('text')")).isEqualTo("\"text\"");
    }

    @Test
    void aTooltipGivenAsAListOrAsBareTextLosesItsMarkupToo() {
        String cleaned = json("withoutChartMarkup({"
                + "baseOption: {tooltip: [{trigger: 'item', formatter: '<img src=x onerror=alert(1)>'}, '<b>x</b>']},"
                + "series: [{type: 'pie', data: [{name: 'a', value: 1, tooltip: '<img src=x onerror=alert(1)>'},"
                + " {name: 'b', value: 2, tooltip: 'plain note'}]}]})");

        assertThat(cleaned).isEqualTo("{\"baseOption\":{\"tooltip\":[{\"trigger\":\"item\"}]},"
                + "\"series\":[{\"type\":\"pie\",\"data\":[{\"name\":\"a\",\"value\":1},"
                + "{\"name\":\"b\",\"value\":2,\"tooltip\":\"plain note\"}]}]}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", " javascript:alert(1)", "JaVaScRiPt:alert(1)",
            "data:text/html,<script>alert(1)</script>", "vbscript:x", "file:///etc/passwd", "//evil.example/x",
            "/relative", "java\\tscript:alert(1)"})
    void aChartLinkThatIsNotAWebAddressIsDropped(String link) {
        String cleaned = json("withoutChartMarkup({title: {text: 'T', link: '" + link + "', sublink: '" + link
                + "'}, series: [{type: 'treemap', data: [{name: 'a', value: 1, link: '" + link + "'}]}]})");

        assertThat(cleaned).isEqualTo("{\"title\":{\"text\":\"T\"},"
                + "\"series\":[{\"type\":\"treemap\",\"data\":[{\"name\":\"a\",\"value\":1}]}]}");
    }

    @Test
    void aWebLinkOnAChartIsKept() {
        assertThat(json("withoutChartMarkup({title: {link: 'https://example.com/a?b=1', sublink: 'HTTP://example.com'},"
                + " series: [{links: [{source: 'a', target: 'b'}]}]})"))
                .isEqualTo("{\"title\":{\"link\":\"https://example.com/a?b=1\",\"sublink\":\"HTTP://example.com\"},"
                        + "\"series\":[{\"links\":[{\"source\":\"a\",\"target\":\"b\"}]}]}");
    }

    @Test
    void theDataViewPanelKeepsOnlyPlainLabels() {
        assertThat(json("withoutChartMarkup({toolbox: {feature: {dataView: {show: true, title: '<img src=x onerror=1>',"
                + " lang: ['<img src=x onerror=1>', 'Close', 'Refresh']}}}})"))
                .isEqualTo("{\"toolbox\":{\"feature\":{\"dataView\":{\"show\":true}}}}");
        assertThat(json("withoutChartMarkup({toolbox: {feature: {dataView: {title: 'Data', lang: ['Data', 'Close',"
                + " 'Refresh']}}}})"))
                .isEqualTo("{\"toolbox\":{\"feature\":{\"dataView\":{\"title\":\"Data\","
                        + "\"lang\":[\"Data\",\"Close\",\"Refresh\"]}}}}");
        assertThat(json("withoutChartMarkup({toolbox: {feature: {dataView: {lang: 'not a list'}}}})"))
                .isEqualTo("{\"toolbox\":{\"feature\":{\"dataView\":{}}}}");
    }

    @Test
    void aPrototypeKeyCannotCarryMarkupPastTheCleaner() {
        assertThat(json("(() => { const cleaned = withoutChartMarkup(JSON.parse("
                + "'{\"tooltip\": {\"__proto__\": {\"formatter\": \"<img src=x onerror=1>\"}}}'));"
                + " return String(cleaned.tooltip.formatter); })()")).isEqualTo("\"undefined\"");
    }

    @Test
    void everyChartIsCleanedBeforeItReachesTheChartLibrary() {
        assertThat(CHAT_MARKDOWN_SCRIPT).contains("chart.setOption(polishChartOption(withoutChartMarkup(option)));");
        assertThat(occurrencesOf(CHAT_MARKDOWN_SCRIPT, "chart.setOption(")).isEqualTo(1);
    }

    @Test
    void mapTooltipsAreBuiltAsTextNeverAsMarkup() {
        assertThat(occurrencesOf(CHAT_MARKDOWN_SCRIPT, ".bindTooltip("))
                .isEqualTo(occurrencesOf(CHAT_MARKDOWN_SCRIPT, ".bindTooltip(textElement("))
                .isPositive();
        assertThat(jsFunction(CHAT_MARKDOWN_SCRIPT, "textElement")).contains("element.textContent = text;")
                .doesNotContain("innerHTML");
        assertThat(CHAT_MARKDOWN_SCRIPT)
                .contains("formatter: (params) => echarts.format.encodeHTML(String(params.name)) + ': '")
                .contains("'n/a' : echarts.format.encodeHTML(String(params.value))");
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:8282/mcp", "http://desk.localhost/mcp", "http://printer.local/mcp",
            "http://127.0.0.1:8282/mcp", "http://10.1.2.3/mcp", "http://192.168.0.20:18400/mcp",
            "http://169.254.10.10/mcp", "http://172.16.0.1/mcp", "http://172.31.255.254/mcp", "http://0.0.0.0/mcp",
            "http://[::1]:8282/mcp", "HTTP://LOCALHOST:8282/mcp"})
    void addressesOnThisComputerOrItsNetworkAreLocal(String url) {
        assertThat(isLocalAddress(url)).as(url).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://mcp.example.com/mcp", "http://172.15.0.1/mcp", "http://172.32.0.1/mcp",
            "http://11.0.0.1/mcp", "http://192.169.0.1/mcp", "https://localhost.example.com/mcp",
            "https://notlocal/mcp", "not a url"})
    void publicAddressesAndTextThatIsNoAddressAreNotLocal(String url) {
        assertThat(isLocalAddress(url)).as(url).isFalse();
    }

    @Test
    void aKnownTokenIsSentAsABearerHeaderAndAnUnknownOneIsOnlyNamed() {
        assertThat(json("serverOf('desk', 'http://localhost:8282/mcp', 'tok', true)")).isEqualTo(
                "{\"name\":\"desk\",\"url\":\"http://localhost:8282/mcp\",\"headers\":{\"Authorization\":\"Bearer tok\"}}");
        assertThat(json("serverOf('desk', 'http://localhost:8282/mcp', null, true)")).isEqualTo(
                "{\"name\":\"desk\",\"url\":\"http://localhost:8282/mcp\",\"header\":\"Authorization\"}");
        assertThat(json("serverOf('desk', 'http://localhost:8282/mcp', null, false)")).isEqualTo(
                "{\"name\":\"desk\",\"url\":\"http://localhost:8282/mcp\"}");
    }

    private boolean isLocalAddress(String url) {
        this.context.getBindings("js").putMember("candidate", url);
        return this.context.eval("js", "isLocalAddress(candidate)").asBoolean();
    }

    private String json(String expression) {
        return this.context.eval("js", "JSON.stringify(" + expression + ")").asString();
    }

    private static String hostOf(String url) {
        try {
            return new URI(url).getHost();
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private static int occurrencesOf(String script, String fragment) {
        return script.split(Pattern.quote(fragment), -1).length - 1;
    }

    private static String jsConstant(String script, String name) {
        Matcher declaration = Pattern.compile("(?m)^const " + name + " = .+;$").matcher(script);
        assertThat(declaration.find()).as("const %s", name).isTrue();
        return declaration.group();
    }

    private static String jsFunction(String script, String name) {
        Matcher declaration = Pattern.compile("(?ms)^function " + name + "\\(.*?^}$").matcher(script);
        assertThat(declaration.find()).as("function %s", name).isTrue();
        return declaration.group();
    }

    private static String readScript(String fileName) {
        try {
            return Files.readString(Path.of("src/main/frontend/playground", fileName));
        } catch (IOException e) {
            throw new IllegalStateException(fileName + " not readable", e);
        }
    }
}
