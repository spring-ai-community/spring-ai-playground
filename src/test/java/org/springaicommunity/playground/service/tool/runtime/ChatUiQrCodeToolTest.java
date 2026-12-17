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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springaicommunity.playground.SpringAiPlaygroundOptions.JsSandbox;
import org.springaicommunity.playground.service.agent.ImageCardDataUrl;
import org.springaicommunity.playground.service.tool.policy.EffectivePolicyResolver.EffectivePolicy;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionParams;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class ChatUiQrCodeToolTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final long PRODUCTION_STATEMENT_LIMIT = 500_000L;
    private static final String LEVELS = "MLHQ";
    private static final int[][] REFERENCE_FORMAT_WORDS = {
            {0b101010000010010, 0b101000100100101, 0b101111001111100, 0b101101101001011,
                    0b100010111111001, 0b100000011001110, 0b100111110010111, 0b100101010100000},
            {0b111011111000100, 0b111001011110011, 0b111110110101010, 0b111100010011101,
                    0b110011000101111, 0b110001100011000, 0b110110001000001, 0b110100101110110},
            {0b001011010001001, 0b001001110111110, 0b001110011100111, 0b001100111010000,
                    0b000011101100010, 0b000001001010101, 0b000110100001100, 0b000100000111011},
            {0b011010101011111, 0b011000001101000, 0b011111100110001, 0b011101000000110,
                    0b010010010110100, 0b010000110000011, 0b010111011011010, 0b010101111101101}};
    private static final Map<Integer, Integer> REFERENCE_VERSION_WORDS = Map.of(7, 0x07C94, 8, 0x085BC,
            9, 0x09A99, 10, 0x0A4D3);
    private static final int[][] ECC_PER_BLOCK = {
            {0, 7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24, 26, 30, 22, 24, 28, 30, 28, 28},
            {0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26},
            {0, 13, 22, 18, 26, 18, 24, 18, 22, 20, 24, 28, 26, 24, 20, 30, 24, 28, 28, 26, 30},
            {0, 17, 28, 22, 16, 22, 28, 26, 26, 24, 28, 24, 28, 22, 24, 24, 30, 28, 28, 26, 28}};
    private static final int[][] BLOCK_COUNT = {
            {0, 1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4, 4, 4, 6, 6, 6, 6, 7, 8},
            {0, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16},
            {0, 1, 1, 2, 2, 4, 4, 6, 6, 8, 8, 8, 10, 12, 16, 12, 17, 16, 18, 21, 20},
            {0, 1, 1, 2, 4, 4, 4, 5, 6, 8, 8, 11, 11, 16, 16, 18, 16, 19, 21, 25, 25}};
    private static final int[] TABLE_ROW_BY_FORMAT_LEVEL = {1, 0, 3, 2};
    private static final Pattern RUN = Pattern.compile("M(\\d+) (\\d+)h(\\d+)v1h-\\3z");
    private static final Pattern ACTION = Pattern.compile("```saip-action\\n(.*)\\n```", Pattern.DOTALL);

    @Test
    void encodesHelloWorldAsVersionOneWithMediumCorrection() {
        Decoded decoded = generate("HELLO WORLD", "M");

        assertThat(decoded.text()).isEqualTo("HELLO WORLD");
        assertThat(decoded.version()).isEqualTo(1);
        assertThat(decoded.levelName()).isEqualTo('M');
        assertThat(decoded.summary()).startsWith("QR code (version 1, error correction M, mask " + decoded.mask()
                + ", 21x21 modules, 11 bytes) shown below.");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "https://github.com/spring-ai-community/spring-ai-playground|L|4",
            "https://example.com/search?q=안녕하세요&lang=ko|Q|5",
            "WIFI:T:WPA;S:Office;P:correct horse battery staple;;|H|6"})
    void roundTripsUrlsAndUtf8Text(String text, String level, int expectedVersion) {
        Decoded decoded = generate(text, level);

        assertThat(decoded.text()).isEqualTo(text);
        assertThat(decoded.levelName()).isEqualTo(level.charAt(0));
        assertThat(decoded.version()).isEqualTo(expectedVersion);
    }

    @Test
    void fillsVersionTenExactlyAtItsLowCorrectionCapacity() {
        String text = "a".repeat(271);
        Decoded decoded = generate(text, "L");

        assertThat(decoded.version()).isEqualTo(10);
        assertThat(decoded.text()).isEqualTo(text);
        assertThat(generate("a".repeat(272), "L").version()).isEqualTo(11);
    }

    @Test
    void versionsSevenToTenCarryTheReferenceVersionWords() {
        assertThat(generate("v".repeat(150), "M").version()).isEqualTo(8);
        assertThat(generate("v".repeat(90), "H").version()).isEqualTo(9);
        assertThat(generate("v".repeat(80), "Q").version()).isEqualTo(7);
    }

    @Test
    void largestInputRunsWithinTheProductionStatementBudget() {
        Map<String, Object> spec = DefaultToolSpecFixtures.spec("generateQrCode");
        String largest = "b".repeat(maxBytes());
        Map<String, Object> arguments = new LinkedHashMap<>();
        arguments.put("text", largest);
        arguments.put("errorCorrection", "L");
        JsToolExecutor executor = new JsToolExecutor(30L, new JsSandbox(true, true, false, false,
                PRODUCTION_STATEMENT_LIMIT, Set.of(), Set.of(), Map.of()), Path.of(System.getProperty("java.io.tmpdir")));
        EffectivePolicy policy = new EffectivePolicy(Set.of(), Set.of(), false, false, false, false, false,
                PRODUCTION_STATEMENT_LIMIT, 30L, true, null, null, null);
        JsExecutionResult result = executor.execute(new JsExecutionParams(arguments, (String) spec.get("code"),
                Set.of("text", "errorCorrection", "size", "caption")), policy, null);

        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        Decoded decoded = decode((String) result.result());
        assertThat(decoded.text()).isEqualTo(largest);
        assertThat(ImageCardDataUrl.validate(decoded.dataUrl()).accepted()).isTrue();
    }

    @Test
    void rejectsInvalidInput() {
        assertRejected(Map.of("text", ""), "text is required");
        assertRejected(Map.of("text", "x", "errorCorrection", "X"), "errorCorrection must be one of L, M, Q, H");
        assertRejected(Map.of("text", "x", "size", 2000L), "size must be an integer between 64 and 1024");
        assertRejected(Map.of("text", "c".repeat(maxBytes() + 1), "errorCorrection", "L"),
                "at most " + maxBytes() + " bytes fit with error correction L");
    }

    @Test
    void testValuesProduceAValidImageCard() {
        JsExecutionResult result = DefaultToolSpecFixtures.runWithTestValues("generateQrCode", null);

        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        Decoded decoded = decode((String) result.result());
        assertThat(decoded.text()).isEqualTo(DefaultToolSpecFixtures.testValueArguments("generateQrCode").get("text"));
        assertThat(decoded.caption()).isEqualTo("Spring AI Playground");
        assertThat(decoded.svg()).contains("width=\"256\"").doesNotContain("<script");
    }

    private static int maxBytes() {
        Matcher matcher = Pattern.compile("const MAX_VERSION = (\\d+);")
                .matcher((String) DefaultToolSpecFixtures.spec("generateQrCode").get("code"));
        assertThat(matcher.find()).isTrue();
        int version = Integer.parseInt(matcher.group(1));
        return (dataCodewords(version, 0) * 8 - 4 - 16) / 8;
    }

    private static void assertRejected(Map<String, Object> arguments, String expectedError) {
        JsExecutionResult result = DefaultToolSpecFixtures.run("generateQrCode", arguments, null);
        assertThat(result.isOk()).as("expected rejection for %s", arguments.keySet()).isFalse();
        assertThat(result.error()).contains(expectedError);
    }

    private static Decoded generate(String text, String level) {
        JsExecutionResult result = DefaultToolSpecFixtures.run("generateQrCode",
                Map.of("text", text, "errorCorrection", level), null);
        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        return decode((String) result.result());
    }

    record Decoded(String summary, String dataUrl, String caption, String svg, int version, char levelName,
                   int mask, String text) {}

    private static Decoded decode(String output) {
        Matcher action = ACTION.matcher(output);
        assertThat(action.find()).as(output).isTrue();
        JsonNode card = MAPPER.readTree(action.group(1));
        assertThat(card.get("type").asText()).isEqualTo("image");
        String dataUrl = card.get("url").asText();
        assertThat(dataUrl).startsWith("data:image/svg+xml;base64,");
        String svg = new String(Base64.getDecoder().decode(dataUrl.substring(dataUrl.indexOf(',') + 1)),
                StandardCharsets.UTF_8);
        boolean[][] modules = modulesOf(svg);
        int size = modules.length;
        int version = (size - 17) / 4;
        assertThat(size).isEqualTo(version * 4 + 17);
        assertFinderPatterns(modules);
        assertTimingPatterns(modules);
        assertThat(modules[size - 8][8]).as("dark module").isTrue();
        int formatWord = readFormatWord(modules);
        int formatData = formatWord ^ 0x5412;
        assertThat(formatWord ^ 0x5412).isEqualTo(formatData >> 10 << 10 | bchRemainder(formatData >> 10, 0x537, 10));
        int levelBits = formatData >> 13;
        int mask = formatData >> 10 & 7;
        assertThat(formatWord).isEqualTo(REFERENCE_FORMAT_WORDS[levelBits][mask]);
        if (version >= 7) assertVersionWords(modules, version);
        boolean[][] reserved = functionModules(version, size);
        int[] codewords = readCodewords(modules, reserved, mask, rawDataModules(version) / 8);
        int tableRow = TABLE_ROW_BY_FORMAT_LEVEL[levelBits];
        byte[] dataCodewords = deinterleaveAndCheck(codewords, version, tableRow);
        String text = decodeByteSegment(dataCodewords, version);
        return new Decoded(output.substring(0, output.indexOf('\n')), dataUrl, card.get("caption").asText(), svg,
                version, LEVELS.charAt(levelBits), mask, text);
    }

    private static boolean[][] modulesOf(String svg) {
        Matcher viewBox = Pattern.compile("viewBox=\"0 0 (\\d+) \\1\"").matcher(svg);
        assertThat(viewBox.find()).isTrue();
        int size = Integer.parseInt(viewBox.group(1)) - 8;
        boolean[][] modules = new boolean[size][size];
        Matcher run = RUN.matcher(svg.substring(svg.indexOf(" d=\"")));
        while (run.find()) {
            int column = Integer.parseInt(run.group(1)) - 4;
            int row = Integer.parseInt(run.group(2)) - 4;
            for (int i = 0; i < Integer.parseInt(run.group(3)); i++) modules[row][column + i] = true;
        }
        return modules;
    }

    private static void assertFinderPatterns(boolean[][] modules) {
        int size = modules.length;
        for (int[] corner : new int[][] {{0, 0}, {size - 7, 0}, {0, size - 7}}) {
            for (int rowOffset = -1; rowOffset <= 7; rowOffset++) {
                for (int columnOffset = -1; columnOffset <= 7; columnOffset++) {
                    int column = corner[0] + columnOffset;
                    int row = corner[1] + rowOffset;
                    if (column < 0 || row < 0 || column >= size || row >= size) continue;
                    int ring = Math.max(Math.abs(columnOffset - 3), Math.abs(rowOffset - 3));
                    assertThat(modules[row][column]).as("finder at %d,%d", column, row)
                            .isEqualTo(ring != 2 && ring != 4);
                }
            }
        }
    }

    private static void assertTimingPatterns(boolean[][] modules) {
        for (int i = 8; i < modules.length - 8; i++) {
            assertThat(modules[6][i]).isEqualTo(i % 2 == 0);
            assertThat(modules[i][6]).isEqualTo(i % 2 == 0);
        }
    }

    private static int readFormatWord(boolean[][] modules) {
        int size = modules.length;
        int first = 0;
        int second = 0;
        int[][] firstCopy = new int[15][];
        for (int i = 0; i <= 5; i++) firstCopy[i] = new int[] {8, i};
        firstCopy[6] = new int[] {8, 7};
        firstCopy[7] = new int[] {8, 8};
        firstCopy[8] = new int[] {7, 8};
        for (int i = 9; i < 15; i++) firstCopy[i] = new int[] {14 - i, 8};
        for (int i = 0; i < 15; i++) {
            if (modules[firstCopy[i][1]][firstCopy[i][0]]) first |= 1 << i;
            boolean secondBit = i < 8 ? modules[8][size - 1 - i] : modules[size - 15 + i][8];
            if (secondBit) second |= 1 << i;
        }
        assertThat(second).as("both format copies agree").isEqualTo(first);
        return first;
    }

    private static void assertVersionWords(boolean[][] modules, int version) {
        int size = modules.length;
        int bottomLeft = 0;
        int topRight = 0;
        for (int i = 0; i < 18; i++) {
            int near = i / 3;
            int far = size - 11 + i % 3;
            if (modules[near][far]) bottomLeft |= 1 << i;
            if (modules[far][near]) topRight |= 1 << i;
        }
        assertThat(topRight).isEqualTo(bottomLeft);
        assertThat(bottomLeft).isEqualTo(version << 12 | bchRemainder(version, 0x1F25, 12));
        if (REFERENCE_VERSION_WORDS.containsKey(version))
            assertThat(bottomLeft).isEqualTo(REFERENCE_VERSION_WORDS.get(version));
    }

    private static int bchRemainder(int data, int generator, int degree) {
        int remainder = data << degree;
        int generatorDegree = Integer.SIZE - 1 - Integer.numberOfLeadingZeros(generator);
        for (int bit = Integer.SIZE - 1 - Integer.numberOfLeadingZeros(Math.max(remainder, 1));
             bit >= generatorDegree; bit--) {
            if ((remainder >> bit & 1) == 1) remainder ^= generator << (bit - generatorDegree);
        }
        return remainder;
    }

    private static boolean[][] functionModules(int version, int size) {
        boolean[][] reserved = new boolean[size][size];
        fill(reserved, 0, 0, 9, 9);
        fill(reserved, size - 8, 0, 8, 9);
        fill(reserved, 0, size - 8, 9, 8);
        fill(reserved, 6, 0, 1, size);
        fill(reserved, 0, 6, size, 1);
        List<Integer> aligns = alignmentCenters(version, size);
        for (int centerY : aligns) {
            for (int centerX : aligns) {
                boolean overlapsFinder = (centerX < 9 && centerY < 9) || (centerX > size - 9 && centerY < 9)
                        || (centerX < 9 && centerY > size - 9);
                if (!overlapsFinder) fill(reserved, centerX - 2, centerY - 2, 5, 5);
            }
        }
        if (version >= 7) {
            fill(reserved, size - 11, 0, 3, 6);
            fill(reserved, 0, size - 11, 6, 3);
        }
        return reserved;
    }

    private static List<Integer> alignmentCenters(int version, int size) {
        List<Integer> centers = new ArrayList<>();
        if (version == 1) return centers;
        int count = version / 7 + 2;
        int last = size - 7;
        int step = version == 32 ? 26 : (int) Math.ceil((double) (last - 6) / (count - 1) / 2) * 2;
        centers.add(6);
        for (int i = count - 2; i >= 0; i--) centers.add(1, last - i * step);
        centers.subList(1, centers.size()).sort(Integer::compare);
        return centers;
    }

    private static void fill(boolean[][] grid, int left, int top, int width, int height) {
        for (int row = top; row < top + height; row++) {
            for (int column = left; column < left + width; column++) grid[row][column] = true;
        }
    }

    private static int[] readCodewords(boolean[][] modules, boolean[][] reserved, int mask, int count) {
        int size = modules.length;
        int[] codewords = new int[count];
        int bitIndex = 0;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            boolean upward = ((right + 1) & 2) == 0;
            for (int vertical = 0; vertical < size; vertical++) {
                int row = upward ? size - 1 - vertical : vertical;
                for (int column = right; column > right - 2; column--) {
                    if (reserved[row][column] || bitIndex >= count * 8) continue;
                    boolean dark = modules[row][column] ^ masked(mask, column, row);
                    if (dark) codewords[bitIndex >> 3] |= 1 << (7 - (bitIndex & 7));
                    bitIndex++;
                }
            }
        }
        assertThat(bitIndex).isEqualTo(count * 8);
        return codewords;
    }

    private static boolean masked(int mask, int column, int row) {
        return switch (mask) {
            case 0 -> (column + row) % 2 == 0;
            case 1 -> row % 2 == 0;
            case 2 -> column % 3 == 0;
            case 3 -> (column + row) % 3 == 0;
            case 4 -> (column / 3 + row / 2) % 2 == 0;
            case 5 -> column * row % 2 + column * row % 3 == 0;
            case 6 -> (column * row % 2 + column * row % 3) % 2 == 0;
            default -> ((column + row) % 2 + column * row % 3) % 2 == 0;
        };
    }

    private static byte[] deinterleaveAndCheck(int[] codewords, int version, int tableRow) {
        int blocks = BLOCK_COUNT[tableRow][version];
        int eccCodewords = ECC_PER_BLOCK[tableRow][version];
        int total = codewords.length;
        int shortBlocks = blocks - total % blocks;
        int shortDataLength = total / blocks - eccCodewords;
        List<int[]> blockList = new ArrayList<>();
        for (int i = 0; i < blocks; i++) {
            blockList.add(new int[shortDataLength + (i < shortBlocks ? 0 : 1) + eccCodewords]);
        }
        int index = 0;
        for (int i = 0; i <= shortDataLength; i++) {
            for (int blockIndex = 0; blockIndex < blocks; blockIndex++) {
                int dataLength = blockList.get(blockIndex).length - eccCodewords;
                if (i < dataLength) blockList.get(blockIndex)[i] = codewords[index++];
            }
        }
        for (int i = 0; i < eccCodewords; i++) {
            for (int[] block : blockList) block[block.length - eccCodewords + i] = codewords[index++];
        }
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        for (int[] block : blockList) {
            for (int power = 0; power < eccCodewords; power++) {
                assertThat(syndrome(block, power)).as("Reed-Solomon syndrome %d", power).isZero();
            }
            for (int i = 0; i < block.length - eccCodewords; i++) data.write(block[i]);
        }
        return data.toByteArray();
    }

    private static int syndrome(int[] block, int power) {
        int root = 1;
        for (int i = 0; i < power; i++) root = galoisMultiply(root, 2);
        int value = 0;
        for (int codeword : block) value = galoisMultiply(value, root) ^ codeword;
        return value;
    }

    private static int galoisMultiply(int left, int right) {
        int product = 0;
        for (int bit = 7; bit >= 0; bit--) {
            product = (product << 1) ^ ((product >> 7) * 0x11D);
            if ((right >> bit & 1) == 1) product ^= left;
        }
        return product;
    }

    private static String decodeByteSegment(byte[] data, int version) {
        BitReader reader = new BitReader(data);
        assertThat(reader.read(4)).as("byte mode indicator").isEqualTo(0b0100);
        int length = reader.read(version < 10 ? 8 : 16);
        byte[] text = new byte[length];
        for (int i = 0; i < length; i++) text[i] = (byte) reader.read(8);
        int terminator = Math.min(4, data.length * 8 - reader.position);
        assertThat(reader.read(terminator)).isZero();
        reader.position = (reader.position + 7) / 8 * 8;
        for (int pad = 0xEC; reader.position < data.length * 8; pad ^= 0xEC ^ 0x11) {
            assertThat(reader.read(8)).as("pad codeword").isEqualTo(pad);
        }
        return new String(text, StandardCharsets.UTF_8);
    }

    private static int rawDataModules(int version) {
        int modules = (16 * version + 128) * version + 64;
        if (version >= 2) {
            int alignCount = version / 7 + 2;
            modules -= (25 * alignCount - 10) * alignCount - 55;
            if (version >= 7) modules -= 36;
        }
        return modules;
    }

    private static int dataCodewords(int version, int tableRow) {
        return rawDataModules(version) / 8 - ECC_PER_BLOCK[tableRow][version] * BLOCK_COUNT[tableRow][version];
    }

    private static final class BitReader {

        private final byte[] data;
        private int position;

        BitReader(byte[] data) {
            this.data = data;
        }

        int read(int bits) {
            int value = 0;
            for (int i = 0; i < bits; i++, this.position++) {
                value = value << 1 | (this.data[this.position >> 3] >> (7 - (this.position & 7)) & 1);
            }
            return value;
        }
    }
}
