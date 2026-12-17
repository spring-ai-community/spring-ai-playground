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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springaicommunity.playground.service.agent.ImageCardDataUrl.Rejection;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class ImageCardDataUrlTest {

    static final String SAFE_SVG = "<svg xmlns=\"http://www.w3.org/2000/svg\" "
            + "xmlns:xlink=\"http://www.w3.org/1999/xlink\" viewBox=\"0 0 10 10\">"
            + "<defs><path id=\"p\" d=\"M0 0h5v5h-5z\"/></defs><use xlink:href=\"#p\" fill=\"url(#g)\"/></svg>";
    private static final String CHAT_MARKDOWN_SCRIPT = readChatMarkdownScript();

    @Test
    void acceptsPngJpegWebpAndSafeSvg() throws IOException {
        assertAccepted(dataUrl("png", rasterImage("png")), "image/png");
        assertAccepted(dataUrl("jpeg", rasterImage("jpeg")), "image/jpeg");
        assertAccepted(dataUrl("webp", webpHeader()), "image/webp");
        assertAccepted(dataUrl("svg+xml", SAFE_SVG.getBytes(StandardCharsets.UTF_8)), "image/svg+xml");
    }

    @Test
    void reportsTheDecodedSize() throws IOException {
        byte[] png = rasterImage("png");
        assertThat(ImageCardDataUrl.validate(dataUrl("png", png)).decodedBytes()).isEqualTo(png.length);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "data:image/gif;base64,R0lGODlhAQABAAAAACw=",
            "data:text/html;base64,PHNjcmlwdD5hbGVydCgxKTwvc2NyaXB0Pg==",
            "data:image/png,rawbytes",
            "data:image/svg+xml;utf8,<svg/>",
            "DATA:image/png;base64,iVBORw0KGgo=",
            "https://example.com/a.png"})
    void rejectsOtherTypesAndEncodings(String url) {
        assertThat(ImageCardDataUrl.validate(url).rejection()).isEqualTo(Rejection.UNSUPPORTED_TYPE);
    }

    @Test
    void rejectsMalformedBase64() {
        assertRejected("data:image/png;base64,", Rejection.MALFORMED);
        assertRejected("data:image/png;base64,iVBORw0KGgo", Rejection.MALFORMED);
        assertRejected("data:image/png;base64,iVBO Rw0K", Rejection.MALFORMED);
        assertRejected("data:image/png;base64,iVBORw0KGgo=\"><script>", Rejection.MALFORMED);
    }

    @Test
    void rejectsImagesOverTheSizeCap() {
        byte[] oversized = new byte[ImageCardDataUrl.MAX_DECODED_BYTES + 1];
        System.arraycopy(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'}, 0, oversized, 0, 8);
        assertRejected(dataUrl("png", oversized), Rejection.TOO_LARGE);

        byte[] atTheCap = Arrays.copyOf(oversized, ImageCardDataUrl.MAX_DECODED_BYTES);
        assertAccepted(dataUrl("png", atTheCap), "image/png");
    }

    @Test
    void rejectsDataThatDoesNotMatchItsDeclaredType() throws IOException {
        assertRejected(dataUrl("png", rasterImage("jpeg")), Rejection.CONTENT_MISMATCH);
        assertRejected(dataUrl("jpeg", rasterImage("png")), Rejection.CONTENT_MISMATCH);
        assertRejected(dataUrl("webp", rasterImage("png")), Rejection.CONTENT_MISMATCH);
        assertRejected(dataUrl("svg+xml", "<html><body>hi</body></html>".getBytes(StandardCharsets.UTF_8)),
                Rejection.CONTENT_MISMATCH);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<svg><script>alert(1)</script></svg>",
            "<svg><SCRIPT href=\"#x\"></SCRIPT></svg>",
            "<svg onload=\"alert(1)\"></svg>",
            "<svg><rect width=\"5\" height=\"5\" onclick = \"steal()\"/></svg>",
            "<svg><a href=\"javascript:alert(1)\"><rect/></a></svg>",
            "<svg><image href=\"https://tracker.example/pixel.png\"/></svg>",
            "<svg><use xlink:href=\"http://evil.example/sprite.svg#a\"/></svg>",
            "<svg><rect style=\"fill:url(https://evil.example/x)\"/></svg>",
            "<svg><style>@import 'https://evil.example/a.css';</style></svg>",
            "<svg><foreignObject><div>html</div></foreignObject></svg>",
            "<!DOCTYPE svg [<!ENTITY lol \"lol\">]><svg>&lol;</svg>",
            "<svg><iframe src=\"https://example.com\"/></svg>"})
    void rejectsSvgWithActiveOrExternalContent(String svg) {
        assertRejected(dataUrl("svg+xml", svg.getBytes(StandardCharsets.UTF_8)), Rejection.UNSAFE_SVG);
    }

    @Test
    void recognisesDataUrlsCaseInsensitively() {
        assertThat(ImageCardDataUrl.isDataUrl("  Data:image/png;base64,AAAA")).isTrue();
        assertThat(ImageCardDataUrl.isDataUrl("https://example.com/data:x")).isFalse();
        assertThat(ImageCardDataUrl.isDataUrl(null)).isFalse();
    }

    @Test
    void chatMarkdownScriptUsesTheSameSizeCapAsTheServer() {
        String expression = jsConstant("IMAGE_DATA_MAX_BYTES");
        long product = 1;
        for (String factor : expression.split("\\*")) product *= Long.parseLong(factor.strip());

        assertThat(product).isEqualTo(ImageCardDataUrl.MAX_DECODED_BYTES);
    }

    @ParameterizedTest
    @ValueSource(strings = {"png", "jpeg", "webp", "svg+xml", "gif", "jpg", "bmp", "avif", "x-icon", "tiff",
            "svg", "PNG", "Png", "heic"})
    void chatMarkdownScriptAcceptsExactlyTheImageTypesTheServerAccepts(String subtype) {
        Pattern scriptPattern = Pattern.compile(jsRegexLiteral(jsConstant("IMAGE_DATA_URL")));
        String url = "data:image/" + subtype + ";base64,AAAA";

        boolean scriptAccepts = scriptPattern.matcher(url).matches();
        boolean serverAccepts = ImageCardDataUrl.validate(url).rejection() != Rejection.UNSUPPORTED_TYPE;

        assertThat(scriptAccepts).as("data:image/%s", subtype).isEqualTo(serverAccepts);
    }

    @Test
    void chatMarkdownScriptHasAFileExtensionForEveryAcceptedType() {
        Matcher subtypes = Pattern.compile("^\\^data:image\\\\/\\(([^)]+)\\)")
                .matcher(jsRegexLiteral(jsConstant("IMAGE_DATA_URL")));
        assertThat(subtypes.find()).isTrue();
        String extensions = jsConstant("IMAGE_DATA_EXTENSIONS");

        for (String subtype : subtypes.group(1).replace("\\", "").split("\\|")) {
            assertThat(extensions).as(subtype).containsAnyOf(subtype + ":", "'" + subtype + "':");
        }
    }

    private static String jsConstant(String name) {
        Matcher declaration = Pattern.compile("(?m)^const " + name + " = (.+);$").matcher(CHAT_MARKDOWN_SCRIPT);
        assertThat(declaration.find()).as("const %s in chat-markdown-enhance.js", name).isTrue();
        return declaration.group(1).strip();
    }

    private static String jsRegexLiteral(String literal) {
        assertThat(literal).startsWith("/").endsWith("/");
        return literal.substring(1, literal.length() - 1);
    }

    private static String readChatMarkdownScript() {
        try {
            return Files.readString(Path.of("src/main/frontend/playground/chat-markdown-enhance.js"));
        } catch (IOException e) {
            throw new IllegalStateException("chat-markdown-enhance.js not readable", e);
        }
    }

    static String dataUrl(String subtype, byte[] bytes) {
        return "data:image/" + subtype + ";base64," + Base64.getEncoder().encodeToString(bytes);
    }

    static byte[] rasterImage(String format) throws IOException {
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        image.setRGB(1, 1, 0xFF0000);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    private static byte[] webpHeader() {
        return "RIFF$\u0000\u0000\u0000WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);
    }

    private static void assertAccepted(String url, String mediaType) {
        ImageCardDataUrl.Verdict verdict = ImageCardDataUrl.validate(url);
        assertThat(verdict.accepted()).as("%s", verdict.rejection()).isTrue();
        assertThat(verdict.mediaType()).isEqualTo(mediaType);
    }

    private static void assertRejected(String url, Rejection rejection) {
        assertThat(ImageCardDataUrl.validate(url).rejection()).isEqualTo(rejection);
    }
}
