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

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream;
import org.apache.commons.compress.compressors.gzip.GzipParameters;
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.zip.Deflater;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ArchiveFilesTest {

    private static final String HELPER = "test";

    @TempDir
    Path workspace;

    @Test
    void tarGzListsEntriesAndExtractionSkipsSymbolicLinks() throws IOException {
        Path archive = DocumentSampleFiles.tarGz(workspace.resolve("bundle.tar.gz"));
        Map<String, Object> listing = ArchiveFiles.list(archive, HELPER);
        assertThat(listing.get("format")).isEqualTo("tar.gz");
        assertThat(listing.get("totalEntries")).isEqualTo(2);
        Map<String, Object> extracted = ArchiveFiles.extract(archive, workspace.resolve("out"), false, scope(), HELPER);
        assertThat(extracted.get("files")).isEqualTo(1L);
        assertThat(extracted.get("skippedLinks")).isEqualTo(List.of("inner/escape"));
        assertThat(workspace.resolve("out/inner/notes.txt")).hasContent("tar content");
        assertThat(workspace.resolve("out/inner/escape")).doesNotExist();
    }

    @Test
    void sevenZipIsListedAndExtracted() throws IOException {
        Path archive = DocumentSampleFiles.sevenZ(workspace.resolve("bundle.7z"));
        assertThat(ArchiveFiles.list(archive, HELPER).get("format")).isEqualTo("7z");
        ArchiveFiles.extract(archive, workspace.resolve("seven"), false, scope(), HELPER);
        assertThat(workspace.resolve("seven/seven.txt")).hasContent("seven content");
    }

    @Test
    void unknownFormatsAreRejected() throws IOException {
        Path text = Files.writeString(workspace.resolve("plain.txt"), "not an archive");
        assertThatThrownBy(() -> ArchiveFiles.list(text, HELPER))
                .isInstanceOf(JsHelperException.class).hasMessageContaining("not a supported archive");
        Path gzipOfText = workspace.resolve("plain.gz");
        try (var out = new GzipCompressorOutputStream(
                Files.newOutputStream(gzipOfText))) {
            out.write("hello".getBytes());
        }
        assertThatThrownBy(() -> ArchiveFiles.list(gzipOfText, HELPER))
                .isInstanceOf(JsHelperException.class).hasMessageContaining("tar archive");
    }

    @Test
    void extractionStopsAtTheEntryLimitAndRemovesWhatItCreated() throws IOException {
        Path archive = workspace.resolve("many.zip");
        try (ZipArchiveOutputStream out = new ZipArchiveOutputStream(archive)) {
            for (int i = 0; i <= HostHelperLimits.MAX_ARCHIVE_ENTRIES; i++) {
                out.putArchiveEntry(new ZipArchiveEntry("f" + i + ".txt"));
                out.write('x');
                out.closeArchiveEntry();
            }
        }
        assertThatThrownBy(() -> ArchiveFiles.extract(archive, workspace.resolve("many"), false, scope(), HELPER))
                .isInstanceOf(JsHelperException.class).hasMessageContaining("more than 10000 entries");
        assertThat(workspace.resolve("many")).doesNotExist();
    }

    @Test
    void extractionRefusesToWriteThroughSymbolicLinksInTheDestination() throws IOException {
        Path outside = Files.createDirectories(workspace.resolve("outside"));
        Path inside = Files.createDirectories(workspace.resolve("ws"));
        Files.createSymbolicLink(inside.resolve("link"), outside);
        Path archive = DocumentSampleFiles.zipWithEntry(workspace.resolve("link.zip"), "link/owned.txt", "x");
        assertThatThrownBy(() -> ArchiveFiles.extract(archive, inside, false, SafeFs.FsScope.confined(inside), HELPER))
                .isInstanceOf(JsHelperException.class);
        assertThat(outside.resolve("owned.txt")).doesNotExist();
    }

    @Test
    void zipSkipsSymbolicLinksAndRejectsDuplicateNames() throws IOException {
        Path source = Files.createDirectories(workspace.resolve("src"));
        Files.writeString(source.resolve("a.txt"), "a");
        Files.createSymbolicLink(source.resolve("secret"), Path.of("/etc/hosts"));
        Map<String, Object> zipped = ArchiveFiles.zip(List.of(source), workspace.resolve("src.zip"), HELPER);
        assertThat(zipped.get("entries")).isEqualTo(2);
        Path other = Files.createDirectories(workspace.resolve("other/src"));
        assertThatThrownBy(() -> ArchiveFiles.zip(List.of(source, other), workspace.resolve("dup.zip"), HELPER))
                .isInstanceOf(JsHelperException.class).hasMessageContaining("same entry");
        assertThat(workspace.resolve("dup.zip")).doesNotExist();
    }

    @Test
    void extractionStopsWhenTheTotalExtractedSizeExceedsTheLimit() throws IOException {
        Path archive = workspace.resolve("large.tar.gz");
        byte[] noise = new byte[6 * 1024 * 1024];
        new Random(7).nextBytes(noise);
        long zeros = HostHelperLimits.MAX_EXTRACTED_BYTES + 1024 * 1024 - noise.length;
        GzipParameters fast = new GzipParameters();
        fast.setCompressionLevel(Deflater.BEST_SPEED);
        try (OutputStream file = Files.newOutputStream(archive);
             GzipCompressorOutputStream gzip = new GzipCompressorOutputStream(file, fast);
             TarArchiveOutputStream tar = new TarArchiveOutputStream(gzip)) {
            TarArchiveEntry entry = new TarArchiveEntry("large.bin");
            entry.setSize(noise.length + zeros);
            tar.putArchiveEntry(entry);
            tar.write(noise);
            byte[] block = new byte[1024 * 1024];
            for (long written = 0; written < zeros; written += block.length) {
                tar.write(block, 0, (int) Math.min(block.length, zeros - written));
            }
            tar.closeArchiveEntry();
        }
        assertThat(Files.size(archive) * HostHelperLimits.MAX_COMPRESSION_RATIO)
                .isGreaterThan(HostHelperLimits.MAX_EXTRACTED_BYTES);
        assertThatThrownBy(() -> ArchiveFiles.extract(archive, workspace.resolve("large"), false, scope(), HELPER))
                .isInstanceOf(JsHelperException.class)
                .hasMessageContaining("extracted size exceeds " + HostHelperLimits.MAX_EXTRACTED_BYTES + " bytes");
        assertThat(workspace.resolve("large")).doesNotExist();
    }

    @Test
    void zipRefusesMoreInputsThanTheEntryLimit() throws IOException {
        Path source = Files.createDirectories(workspace.resolve("many"));
        for (int i = 0; i < HostHelperLimits.MAX_ARCHIVE_ENTRIES; i++) {
            Files.createFile(source.resolve("f" + i + ".txt"));
        }
        assertThatThrownBy(() -> ArchiveFiles.zip(List.of(source), workspace.resolve("many.zip"), HELPER))
                .isInstanceOf(JsHelperException.class)
                .hasMessageContaining("more than " + HostHelperLimits.MAX_ARCHIVE_ENTRIES + " entries");
        assertThat(workspace.resolve("many.zip")).doesNotExist();
    }

    @Test
    void zipRefusesInputsAboveTheByteLimit() throws IOException {
        Path big = workspace.resolve("big.bin");
        try (FileChannel channel = FileChannel.open(big, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            channel.position(HostHelperLimits.MAX_ARCHIVE_BYTES);
            channel.write(ByteBuffer.wrap(new byte[] {1}));
        }
        assertThatThrownBy(() -> ArchiveFiles.zip(List.of(big), workspace.resolve("big.zip"), HELPER))
                .isInstanceOf(JsHelperException.class)
                .hasMessageContaining("inputs exceed " + HostHelperLimits.MAX_ARCHIVE_BYTES + " bytes");
        assertThat(workspace.resolve("big.zip")).doesNotExist();
    }

    @Test
    void rarVersionsTheReaderCannotHandleAreReportedAsUnsupported() throws IOException {
        byte[] signature = {'R', 'a', 'r', '!', 0x1A, 0x07, 0x02};
        Path archive = Files.write(workspace.resolve("future.rar"), Arrays.copyOf(signature, 64));
        assertThatThrownBy(() -> ArchiveFiles.list(archive, HELPER))
                .isInstanceOf(JsHelperException.class).hasMessageContaining("this RAR version is not supported");
    }

    @Test
    void listReportsEveryEntryButReturnsAtMostTheEntryLimit() throws IOException {
        int entryCount = HostHelperLimits.MAX_ARCHIVE_ENTRIES + 5;
        Path archive = workspace.resolve("crowded.zip");
        try (ZipArchiveOutputStream zipOutput = new ZipArchiveOutputStream(archive)) {
            for (int i = 0; i < entryCount; i++) {
                zipOutput.putArchiveEntry(new ZipArchiveEntry("entry-" + i + ".txt"));
                zipOutput.write('x');
                zipOutput.closeArchiveEntry();
            }
        }
        Map<String, Object> listing = ArchiveFiles.list(archive, HELPER);
        assertThat((List<?>) listing.get("entries")).hasSize(HostHelperLimits.MAX_ARCHIVE_ENTRIES);
        assertThat(listing.get("totalEntries")).isEqualTo(entryCount);
        assertThat(listing.get("totalSize")).isEqualTo((long) entryCount);
        assertThat(listing.get("truncated")).isEqualTo(true);
    }

    @Test
    void listAndExtractRefuseArchivesAboveTheByteLimit() throws IOException {
        Path oversized = workspace.resolve("oversized.zip");
        try (FileChannel channel = FileChannel.open(oversized, StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE)) {
            channel.position(HostHelperLimits.MAX_ARCHIVE_BYTES);
            channel.write(ByteBuffer.wrap(new byte[] {1}));
        }
        assertThatThrownBy(() -> ArchiveFiles.list(oversized, HELPER))
                .isInstanceOfSatisfying(JsHelperException.class,
                        error -> assertThat(error.reason()).isEqualTo("too-large"))
                .hasMessageContaining("limit is " + HostHelperLimits.MAX_ARCHIVE_BYTES);
        assertThatThrownBy(() -> ArchiveFiles.extract(oversized, workspace.resolve("out"), false, scope(), HELPER))
                .isInstanceOf(JsHelperException.class)
                .hasMessageContaining("limit is " + HostHelperLimits.MAX_ARCHIVE_BYTES);
        assertThat(workspace.resolve("out")).doesNotExist();
    }

    @Test
    void zipNeedsExistingSourcesAndAZipDestination() throws IOException {
        Path note = Files.writeString(workspace.resolve("note.txt"), "note");
        assertThatThrownBy(() -> ArchiveFiles.zip(List.of(), workspace.resolve("empty.zip"), HELPER))
                .isInstanceOfSatisfying(JsHelperException.class,
                        error -> assertThat(error.reason()).isEqualTo("no-sources"))
                .hasMessageContaining("at least one path is required");
        assertThatThrownBy(() -> ArchiveFiles.zip(List.of(workspace.resolve("absent.txt")),
                workspace.resolve("absent.zip"), HELPER))
                .isInstanceOfSatisfying(JsHelperException.class,
                        error -> assertThat(error.reason()).isEqualTo("not-found"))
                .hasMessageContaining("path does not exist");
        assertThatThrownBy(() -> ArchiveFiles.zip(List.of(note), workspace.resolve("note.tar"), HELPER))
                .isInstanceOf(JsHelperException.class).hasMessageContaining("destination must end with .zip");
        assertThat(workspace.resolve("empty.zip")).doesNotExist();
        assertThat(workspace.resolve("absent.zip")).doesNotExist();
    }

    @Test
    void zipLeavesItsOwnOutputOutOfTheArchiveWhenTheDestinationIsInsideASource() throws IOException {
        Path folder = Files.createDirectories(workspace.resolve("bundle"));
        Files.writeString(folder.resolve("kept.txt"), "kept");
        Path target = folder.resolve("bundle.zip");
        Files.writeString(target, "stale output from an earlier run");
        Map<String, Object> zipped = ArchiveFiles.zip(List.of(folder), target, HELPER);
        assertThat(zipped.get("entries")).isEqualTo(2);
        assertThat(entryNames(ArchiveFiles.list(target, HELPER))).containsExactly("bundle/", "bundle/kept.txt");
    }

    @Test
    void plainAndCompressedTarVariantsAreDetectedByContent() throws IOException {
        Path plain = tar(workspace.resolve("plain.bin"), output -> output);
        Path bzip2 = tar(workspace.resolve("bzip2.bin"), BZip2CompressorOutputStream::new);
        Path xz = tar(workspace.resolve("xz.bin"), XZCompressorOutputStream::new);
        assertThat(ArchiveFiles.list(plain, HELPER).get("format")).isEqualTo("tar");
        assertThat(ArchiveFiles.list(bzip2, HELPER).get("format")).isEqualTo("tar.bz2");
        assertThat(ArchiveFiles.list(xz, HELPER).get("format")).isEqualTo("tar.xz");
        assertThat(entryNames(ArchiveFiles.list(xz, HELPER))).containsExactly("inner/notes.txt");
        Map<String, Object> extracted = ArchiveFiles.extract(bzip2, workspace.resolve("unpacked"), false, scope(),
                HELPER);
        assertThat(extracted.get("files")).isEqualTo(1L);
        assertThat(workspace.resolve("unpacked/inner/notes.txt")).hasContent("tar content\n");
    }

    @Test
    void extractionRefusesToReplaceExistingFilesUnlessOverwriteIsSet() throws IOException {
        Path archive = DocumentSampleFiles.zipWithEntry(workspace.resolve("single.zip"), "note.txt", "fresh");
        Path destination = Files.createDirectories(workspace.resolve("existing"));
        Files.writeString(destination.resolve("note.txt"), "original");
        assertThatThrownBy(() -> ArchiveFiles.extract(archive, destination, false, scope(), HELPER))
                .isInstanceOfSatisfying(JsHelperException.class,
                        error -> assertThat(error.reason()).isEqualTo("exists"))
                .hasMessageContaining("file already exists: note.txt");
        assertThat(destination.resolve("note.txt")).hasContent("original");
        ArchiveFiles.extract(archive, destination, true, scope(), HELPER);
        assertThat(destination.resolve("note.txt")).hasContent("fresh");
    }

    @Test
    void overwriteKeepsTheOriginalFileWhenTheEntryFailsMidway() throws IOException {
        Path archive = workspace.resolve("bomb.zip");
        try (ZipArchiveOutputStream out = new ZipArchiveOutputStream(archive)) {
            out.putArchiveEntry(new ZipArchiveEntry("note.txt"));
            out.write(new byte[4 * 1024 * 1024]);
            out.closeArchiveEntry();
        }
        Path destination = Files.createDirectories(workspace.resolve("kept"));
        Files.writeString(destination.resolve("note.txt"), "original");
        assertThatThrownBy(() -> ArchiveFiles.extract(archive, destination, true, scope(), HELPER))
                .isInstanceOfSatisfying(JsHelperException.class,
                        error -> assertThat(error.reason()).isEqualTo("compression-ratio"));
        assertThat(destination.resolve("note.txt")).hasContent("original");
        try (var listing = Files.list(destination)) {
            assertThat(listing.map(path -> path.getFileName().toString())).containsExactly("note.txt");
        }
    }

    @Test
    void decompressedBudgetCountsSkippedBytesAndStopsAtTheLimit() throws IOException {
        var budget = new ArchiveFiles.DecompressedBudget(new ByteArrayInputStream(new byte[64]), 32, HELPER);
        assertThat(budget.skip(30)).isEqualTo(30);
        assertThatThrownBy(() -> budget.read(new byte[8], 0, 8))
                .isInstanceOfSatisfying(JsHelperException.class,
                        error -> assertThat(error.reason()).isEqualTo("too-large"))
                .hasMessageContaining("decompressed archive exceeds 32 bytes");
    }

    @Test
    void decompressedBudgetStopsWhenTheThreadIsInterrupted() {
        var budget = new ArchiveFiles.DecompressedBudget(new ByteArrayInputStream(new byte[64]), 1024, HELPER);
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(budget::read).isInstanceOf(InterruptedIOException.class);
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void aCompressedFileWithoutATarInsideIsRejected() throws IOException {
        Path notTar = workspace.resolve("plain.gz");
        try (OutputStream file = Files.newOutputStream(notTar);
             GzipCompressorOutputStream gzip = new GzipCompressorOutputStream(file)) {
            gzip.write("just some text, not a tar archive".getBytes(StandardCharsets.UTF_8));
        }
        assertThatThrownBy(() -> ArchiveFiles.list(notTar, HELPER))
                .isInstanceOfSatisfying(JsHelperException.class,
                        error -> assertThat(error.reason()).isEqualTo("unsupported-archive"))
                .hasMessageContaining("compressed file does not contain a");
    }

    private static List<String> entryNames(Map<String, Object> listing) {
        return ((List<?>) listing.get("entries")).stream()
                .map(entry -> (String) ((Map<?, ?>) entry).get("name")).toList();
    }

    private static Path tar(Path target, CompressorFactory compressor) throws IOException {
        try (OutputStream file = Files.newOutputStream(target);
             OutputStream compressed = compressor.wrap(file);
             TarArchiveOutputStream tarOutput = new TarArchiveOutputStream(compressed)) {
            byte[] content = "tar content\n".getBytes(StandardCharsets.UTF_8);
            TarArchiveEntry entry = new TarArchiveEntry("inner/notes.txt");
            entry.setSize(content.length);
            tarOutput.putArchiveEntry(entry);
            tarOutput.write(content);
            tarOutput.closeArchiveEntry();
        }
        return target;
    }

    @FunctionalInterface
    private interface CompressorFactory {
        OutputStream wrap(OutputStream output) throws IOException;
    }

    private SafeFs.FsScope scope() {
        return SafeFs.FsScope.confined(workspace);
    }
}
