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

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CoderResult;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JsFsBinaryHelpersTest {

    private static final String KOREAN_CSV = "지역,인구\n서울특별시,9411000\n부산광역시,3290000\n똠방각하,1\n";

    @TempDir
    Path workspace;

    @Test
    void readBytesReturnsAnIndexableByteArrayThatWriteBytesAccepts() throws IOException {
        Files.write(workspace.resolve("in.bin"), new byte[] {0, 1, (byte) 0xFF, 42});
        Object result = HostHelperScripts.value("""
                const bytes = safety.fs.readBytes('in.bin');
                const copied = safety.fs.writeBytes('out/copy.bin', bytes);
                safety.fs.writeBytes('typed.bin', new Uint8Array([7, 8, 9]));
                safety.fs.writeBytes('plain.bin', [1, 2]);
                return { length: bytes.length, first: bytes[0], third: bytes[2], all: Array.from(bytes), copied };
                """, HostHelperScripts.READ_WRITE, workspace);
        assertThat(result).asString().contains("length=4", "third=255", "all=[0, 1, 255, 42]");
        assertThat(Files.readAllBytes(workspace.resolve("out/copy.bin"))).containsExactly(0, 1, 0xFF, 42);
        assertThat(Files.readAllBytes(workspace.resolve("typed.bin"))).containsExactly(7, 8, 9);
        assertThat(Files.readAllBytes(workspace.resolve("plain.bin"))).containsExactly(1, 2);
    }

    @Test
    void readBytesValuesAreReadOnlyAndBoundsChecked() throws IOException {
        Files.write(workspace.resolve("in.bin"), new byte[] {5, 6});
        Object result = HostHelperScripts.value("""
                const bytes = safety.fs.readBytes('in.bin');
                bytes[0] = 9;
                return [bytes[0], bytes.length, typeof bytes[2]];
                """, HostHelperScripts.READ_WRITE, workspace);
        assertThat(result).isEqualTo(List.of(5, 2, "undefined"));
    }

    @Test
    void decodeReportsACharsetThatFailsToFinish() {
        assertThatThrownBy(() -> TextEncodings.decode(new byte[] {65}, new FailingFlushCharset(), 0, "safety.fs.readText"))
                .isInstanceOf(JsHelperException.class)
                .hasMessageContaining("cannot decode as x-failing-flush");
    }

    @Test
    void readBytesRejectsPathEscapes() {
        String error = HostHelperScripts.error("return safety.fs.readBytes('../outside.bin');",
                HostHelperScripts.READ_ONLY, workspace);
        assertThat(error).contains("path escapes base");
    }

    @Test
    void readBytesRejectsFilesAboveTheInputLimit() throws IOException {
        Path big = workspace.resolve("big.bin");
        try (var channel = FileChannel.open(big, StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE)) {
            channel.position(HostHelperLimits.MAX_INPUT_BYTES);
            channel.write(ByteBuffer.wrap(new byte[] {1}));
        }
        String error = HostHelperScripts.error("return safety.fs.readBytes('big.bin');",
                HostHelperScripts.READ_ONLY, workspace);
        assertThat(error).contains("limit is " + HostHelperLimits.MAX_INPUT_BYTES);
        String utf8Error = HostHelperScripts.error("return safety.fs.readText('big.bin');",
                HostHelperScripts.READ_ONLY, workspace);
        assertThat(utf8Error).contains("limit is " + HostHelperLimits.MAX_INPUT_BYTES);
    }

    @Test
    void writeHelpersAreAbsentWithoutWritePermissionAndConfinedToTheWorkspace() {
        Object types = HostHelperScripts.value(
                "return [typeof safety.fs.writeBytes, typeof safety.fs.mkdirs, typeof safety.fs.readBytes];",
                HostHelperScripts.READ_ONLY, workspace);
        assertThat(types).isEqualTo(List.of("undefined", "undefined", "function"));
        String error = HostHelperScripts.error("return safety.fs.mkdirs('../escape');",
                HostHelperScripts.READ_WRITE, workspace);
        assertThat(error).contains("writes are confined to the workspace");
    }

    @Test
    void mkdirsCreatesNestedDirectoriesAndRefusesFiles() throws IOException {
        Object created = HostHelperScripts.value("return safety.fs.mkdirs('a/b/c');",
                HostHelperScripts.READ_WRITE, workspace);
        assertThat(Path.of(created.toString())).isDirectory().endsWith(Path.of("a/b/c"));
        Files.writeString(workspace.resolve("file.txt"), "x");
        assertThat(HostHelperScripts.error("return safety.fs.mkdirs('file.txt');", HostHelperScripts.READ_WRITE,
                workspace)).contains("a file already exists");
    }

    @Test
    void hashSupportsTheDocumentedAlgorithms() throws IOException {
        Files.writeString(workspace.resolve("abc.txt"), "abc");
        Object hashes = HostHelperScripts.value("""
                return ['SHA-256', 'sha384', 'SHA-512', 'SHA-1', 'md5'].map(name => safety.fs.hash('abc.txt', name))
                    .concat([safety.fs.hash('abc.txt')]);
                """, HostHelperScripts.READ_ONLY, workspace);
        assertThat(hashes).asInstanceOf(InstanceOfAssertFactories.LIST).containsExactly(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                "cb00753f45a35e8bb5a03d699ac65007272c32ab0eded1631a8b605a43ff5bed8086072ba1e7cc2358baeca134c825a7",
                "ddaf35a193617abacc417349ae20413112e6fa4e89a97ea20a9eeee64b55d39a"
                        + "2192992a274fc1a836ba3c23a3feebbd454d4423643ce80e2a9ac94fa54ca49f",
                "a9993e364706816aba3e25717850c26c9cd0d89d",
                "900150983cd24fb0d6963f7d28e17f72",
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThat(HostHelperScripts.error("return safety.fs.hash('abc.txt', 'crc32');", HostHelperScripts.READ_ONLY,
                workspace)).contains("unsupported algorithm crc32");
    }

    @Test
    void readTextDecodesKoreanLegacyEncodings() throws IOException {
        Files.write(workspace.resolve("cp949.csv"), KOREAN_CSV.getBytes(Charset.forName("x-windows-949")));
        Files.write(workspace.resolve("euckr.csv"), "서울,부산\n".getBytes(Charset.forName("EUC-KR")));
        Object decoded = HostHelperScripts.value("""
                return [safety.fs.readText('cp949.csv', 'CP949'), safety.fs.readText('cp949.csv', 'MS949'),
                        safety.fs.readText('euckr.csv', 'EUC-KR'), safety.fs.readText('cp949.csv', 'auto')];
                """, HostHelperScripts.READ_ONLY, workspace);
        assertThat(decoded).asInstanceOf(InstanceOfAssertFactories.LIST).containsExactly(KOREAN_CSV, KOREAN_CSV, "서울,부산\n", KOREAN_CSV);
    }

    @Test
    void readTextKeepsStrictUtf8ByDefaultAndStripsBomsInAutoMode() throws IOException {
        Files.writeString(workspace.resolve("plain.txt"), "안녕 hello");
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] body = "with bom".getBytes(StandardCharsets.UTF_8);
        byte[] withBom = new byte[bom.length + body.length];
        System.arraycopy(bom, 0, withBom, 0, bom.length);
        System.arraycopy(body, 0, withBom, bom.length, body.length);
        Files.write(workspace.resolve("bom.txt"), withBom);
        Object decoded = HostHelperScripts.value("""
                return [safety.fs.readText('plain.txt'), safety.fs.readText('plain.txt', 'utf-8'),
                        safety.fs.readText('plain.txt', 'auto'), safety.fs.readText('bom.txt', 'auto')];
                """, HostHelperScripts.READ_ONLY, workspace);
        assertThat(decoded).asInstanceOf(InstanceOfAssertFactories.LIST).containsExactly("안녕 hello", "안녕 hello", "안녕 hello", "with bom");
        assertThat(HostHelperScripts.error("return safety.fs.readText('plain.txt', 'klingon');",
                HostHelperScripts.READ_ONLY, workspace)).contains("unsupported encoding: klingon");
    }

    @Test
    void detectEncodingNamesTheCharset() throws IOException {
        Files.write(workspace.resolve("cp949.csv"), KOREAN_CSV.repeat(20).getBytes(Charset.forName("x-windows-949")));
        Files.writeString(workspace.resolve("utf8.txt"), "한글 텍스트");
        Object names = HostHelperScripts.value(
                "return [safety.fs.detectEncoding('cp949.csv'), safety.fs.detectEncoding('utf8.txt')];",
                HostHelperScripts.READ_ONLY, workspace);
        assertThat(names).asInstanceOf(InstanceOfAssertFactories.LIST).containsExactly("EUC-KR", "UTF-8");
    }

    @Test
    void readTextEncodingRejectsPathEscapes() {
        assertThat(HostHelperScripts.error("return safety.fs.readText('../x.csv', 'auto');",
                HostHelperScripts.READ_ONLY, workspace)).contains("path escapes base");
    }

    private static final class FailingFlushCharset extends Charset {

        FailingFlushCharset() {
            super("x-failing-flush", null);
        }

        @Override
        public boolean contains(Charset other) {
            return false;
        }

        @Override
        public boolean canEncode() {
            return false;
        }

        @Override
        public CharsetDecoder newDecoder() {
            return new FailingFlushDecoder(this);
        }

        @Override
        public CharsetEncoder newEncoder() {
            throw new UnsupportedOperationException("decode only");
        }
    }

    private static final class FailingFlushDecoder extends CharsetDecoder {

        FailingFlushDecoder(Charset charset) {
            super(charset, 1, 1);
        }

        @Override
        protected CoderResult decodeLoop(ByteBuffer in, CharBuffer out) {
            while (in.hasRemaining()) {
                if (!out.hasRemaining()) return CoderResult.OVERFLOW;
                out.put((char) in.get());
            }
            return CoderResult.UNDERFLOW;
        }

        @Override
        protected CoderResult implFlush(CharBuffer out) {
            return CoderResult.malformedForLength(1);
        }
    }

    @Test
    void writeBytesRejectsPathEscapesAndSymbolicLinkTargets() throws IOException {
        assertThat(HostHelperScripts.error("return safety.fs.writeBytes('../escaped.bin', new Uint8Array([1, 2]));",
                HostHelperScripts.READ_WRITE, workspace)).contains("writes are confined to the workspace");
        assertThat(workspace.resolveSibling("escaped.bin")).doesNotExist();
        Path outside = Files.createTempFile(workspace.getParent(), "outside", ".bin");
        try {
            Files.createSymbolicLink(workspace.resolve("link.bin"), outside);
            assertThat(HostHelperScripts.error("return safety.fs.writeBytes('link.bin', new Uint8Array([1, 2]));",
                    HostHelperScripts.READ_WRITE, workspace)).contains("writes may not target a symbolic link");
            assertThat(outside).isEmptyFile();
        } finally {
            Files.deleteIfExists(outside);
        }
    }

    @Test
    void writeBytesNeedsBytesWithinTheInputLimit() {
        assertThat(HostHelperScripts.error("return safety.fs.writeBytes('missing.bin');",
                HostHelperScripts.READ_WRITE, workspace)).contains("bytes is required");
        assertThat(HostHelperScripts.error("return safety.fs.writeBytes('text.bin', 'plain text');",
                HostHelperScripts.READ_WRITE, workspace)).contains("bytes must be");
        assertThat(HostHelperScripts.error("return safety.fs.writeBytes('huge.bin', new Uint8Array("
                        + (HostHelperLimits.MAX_INPUT_BYTES + 1) + "));", HostHelperScripts.READ_WRITE, workspace))
                .contains("limit is " + HostHelperLimits.MAX_INPUT_BYTES);
        assertThat(workspace.resolve("missing.bin")).doesNotExist();
        assertThat(workspace.resolve("text.bin")).doesNotExist();
        assertThat(workspace.resolve("huge.bin")).doesNotExist();
    }

    @Test
    void readTextAutoDetectsUtf16ByteOrderMarksAndSingleByteLatinText() throws IOException {
        Files.write(workspace.resolve("little.txt"), withPrefix(new byte[] {(byte) 0xFF, (byte) 0xFE},
                "café".getBytes(StandardCharsets.UTF_16LE)));
        Files.write(workspace.resolve("big.txt"), withPrefix(new byte[] {(byte) 0xFE, (byte) 0xFF},
                "café".getBytes(StandardCharsets.UTF_16BE)));
        Object decoded = HostHelperScripts.value("""
                return [safety.fs.readText('little.txt', 'auto'), safety.fs.readText('big.txt', 'auto'),
                        safety.fs.detectEncoding('little.txt'), safety.fs.detectEncoding('big.txt')];
                """, HostHelperScripts.READ_ONLY, workspace);
        assertThat(decoded).isEqualTo(List.of("café", "café", "UTF-16LE", "UTF-16BE"));
        Files.write(workspace.resolve("latin.txt"), "caf\u00e9".getBytes(StandardCharsets.ISO_8859_1));
        assertThat(HostHelperScripts.value("return safety.fs.readText('latin.txt', 'auto');",
                HostHelperScripts.READ_ONLY, workspace)).isEqualTo("caf\u00e9");
    }

    @Test
    void readTextRejectsUnknownEncodingNames() throws IOException {
        Files.writeString(workspace.resolve("plain.txt"), "plain");
        assertThat(HostHelperScripts.error("return safety.fs.readText('plain.txt', 'klingon-8');",
                HostHelperScripts.READ_ONLY, workspace)).contains("unsupported encoding: klingon-8");
        assertThat(HostHelperScripts.error("return safety.fs.hash('plain.txt', 'crc32');",
                HostHelperScripts.READ_ONLY, workspace)).contains("unsupported algorithm crc32");
    }

    private static byte[] withPrefix(byte[] prefix, byte[] content) {
        return ByteBuffer.allocate(prefix.length + content.length).put(prefix).put(content).array();
    }
}
