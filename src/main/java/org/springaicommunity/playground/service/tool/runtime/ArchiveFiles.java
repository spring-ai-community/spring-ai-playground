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

import com.github.junrar.Archive;
import com.github.junrar.exception.RarException;
import com.github.junrar.exception.UnsupportedRarVersionException;
import com.github.junrar.rarfile.FileHeader;
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry;
import org.apache.commons.compress.archivers.sevenz.SevenZFile;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream;
import org.apache.commons.io.input.CloseShieldInputStream;

import java.io.BufferedInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Date;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

final class ArchiveFiles {

    enum Format {
        ZIP("zip"), TAR("tar"), TAR_GZ("tar.gz"), TAR_BZ2("tar.bz2"), TAR_XZ("tar.xz"), SEVEN_Z("7z"), RAR("rar");

        private final String label;

        Format(String label) {
            this.label = label;
        }

        String label() {
            return this.label;
        }
    }

    record Entry(String name, long size, long compressedSize, boolean directory, boolean link, Date modified) {}

    @FunctionalInterface
    interface ContentSource {
        InputStream open() throws IOException;
    }

    @FunctionalInterface
    interface EntryVisitor {
        boolean visit(Entry entry, ContentSource content) throws IOException;
    }

    private static final class ExtractionTotals {
        private int entries;
        private long files;
        private long bytes;
    }

    private static final long RATIO_GRACE_BYTES = 1024 * 1024;
    static final int MAX_SCANNED_ENTRIES = 100_000;
    static final long MAX_DECOMPRESSED_STREAM_BYTES = HostHelperLimits.MAX_EXTRACTED_BYTES + 64L * 1024 * 1024;
    private static final int SNIFF_BYTES = 512;

    private ArchiveFiles() {}

    static Map<String, Object> list(Path file, String helper) throws IOException {
        HostHelperSupport.checkFileSize(helper, file, HostHelperLimits.MAX_ARCHIVE_BYTES);
        Format format = detect(file, helper);
        List<Map<String, Object>> entries = new ArrayList<>();
        long[] totalSize = {0};
        int[] totalEntries = {0};
        boolean[] scanStopped = {false};
        forEachEntry(file, format, helper, (entry, content) -> {
            if (totalEntries[0] >= MAX_SCANNED_ENTRIES) {
                scanStopped[0] = true;
                return false;
            }
            totalEntries[0]++;
            totalSize[0] += Math.max(entry.size(), 0);
            if (entries.size() < HostHelperLimits.MAX_ARCHIVE_ENTRIES) entries.add(describe(entry));
            return true;
        });
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("format", format.label());
        result.put("entries", entries);
        result.put("totalEntries", totalEntries[0]);
        result.put("totalSize", totalSize[0]);
        result.put("truncated", scanStopped[0] || entries.size() < totalEntries[0]);
        result.put("totalsComplete", !scanStopped[0]);
        return result;
    }

    private static Map<String, Object> describe(Entry entry) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", entry.name());
        result.put("size", entry.size() < 0 ? null : entry.size());
        result.put("compressedSize", entry.compressedSize() < 0 ? null : entry.compressedSize());
        result.put("directory", entry.directory());
        result.put("link", entry.link());
        result.put("modified", entry.modified() == null ? null : entry.modified().toInstant().toString());
        return result;
    }

    static Map<String, Object> extract(Path file, Path destination, boolean overwrite, SafeFs.FsScope scope,
                                       String helper) throws IOException {
        HostHelperSupport.checkFileSize(helper, file, HostHelperLimits.MAX_ARCHIVE_BYTES);
        Format format = detect(file, helper);
        long archiveSize = Files.size(file);
        Path root = destination.toAbsolutePath().normalize();
        List<Path> created = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        ExtractionTotals totals = new ExtractionTotals();
        try {
            createDirectories(root, created);
            forEachEntry(file, format, helper, (entry, content) -> {
                if (++totals.entries > HostHelperLimits.MAX_ARCHIVE_ENTRIES) {
                    throw HostHelperSupport.invalid(helper, "too-many-entries",
                            "archive has more than " + HostHelperLimits.MAX_ARCHIVE_ENTRIES + " entries");
                }
                Path target = entryTarget(root, entry.name(), scope, helper);
                if (entry.link()) {
                    skipped.add(entry.name());
                    return true;
                }
                if (entry.directory()) {
                    createDirectories(target, created);
                    return true;
                }
                if (Files.exists(target, LinkOption.NOFOLLOW_LINKS) && !overwrite) {
                    throw HostHelperSupport.invalid(helper, "exists",
                            "file already exists: " + root.relativize(target) + " (set overwrite to replace)");
                }
                createDirectories(target.getParent(), created);
                boolean existed = Files.exists(target, LinkOption.NOFOLLOW_LINKS);
                Path staging = target.resolveSibling(".extract-" + UUID.randomUUID() + ".part");
                try {
                    try (InputStream entryInput = content.open();
                         OutputStream fileOutput = Files.newOutputStream(staging, StandardOpenOption.CREATE_NEW,
                                 StandardOpenOption.WRITE)) {
                        totals.bytes = copyBounded(entryInput, fileOutput, entry, totals.bytes, archiveSize, helper);
                    }
                    if (!existed) created.add(target);
                    Files.move(staging, target, StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    deleteQuietly(staging);
                }
                totals.files++;
                return true;
            });
        } catch (IOException | RuntimeException e) {
            removeCreated(created);
            throw e;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("destination", root.toString());
        result.put("format", format.label());
        result.put("files", totals.files);
        result.put("bytes", totals.bytes);
        result.put("skippedLinks", skipped);
        return result;
    }

    private static Path entryTarget(Path root, String rawName, SafeFs.FsScope scope, String helper) {
        String name = rawName.replace('\\', '/');
        if (name.startsWith("/") || name.matches("^[A-Za-z]:.*") || name.contains("\0")) {
            throw zipSlip(helper, "entry has an absolute path: " + rawName);
        }
        Path target = root.resolve(name).normalize();
        if (!target.startsWith(root)) {
            throw zipSlip(helper, "entry escapes the destination: " + rawName);
        }
        return SafeFs.resolveWrite(scope, target.toString());
    }

    private static JsHelperException zipSlip(String helper, String message) {
        SandboxGuardMetrics.recordBlock("fs", "zip-slip");
        return new JsHelperException(JsHelperException.Kind.SECURITY, helper, "zip-slip", helper + ": " + message);
    }

    private static long copyBounded(InputStream input, OutputStream output, Entry entry, long totalSoFar,
                                    long archiveSize, String helper) throws IOException {
        byte[] buffer = new byte[64 * 1024];
        long entryBytes = 0;
        long total = totalSoFar;
        int read;
        while ((read = input.read(buffer)) != -1) {
            if (Thread.currentThread().isInterrupted()) throw new IOException("interrupted");
            entryBytes += read;
            total += read;
            if (total > HostHelperLimits.MAX_EXTRACTED_BYTES) {
                throw HostHelperSupport.invalid(helper, "too-large",
                        "extracted size exceeds " + HostHelperLimits.MAX_EXTRACTED_BYTES + " bytes");
            }
            if (exceedsRatio(entryBytes, entry.compressedSize()) || exceedsRatio(total, archiveSize)) {
                throw HostHelperSupport.invalid(helper, "compression-ratio",
                        "compression ratio exceeds " + HostHelperLimits.MAX_COMPRESSION_RATIO
                                + ":1 (possible zip bomb): " + entry.name());
            }
            output.write(buffer, 0, read);
        }
        return total;
    }

    private static boolean exceedsRatio(long expanded, long compressed) {
        return compressed > 0 && expanded > RATIO_GRACE_BYTES
                && expanded > compressed * HostHelperLimits.MAX_COMPRESSION_RATIO;
    }

    private static void createDirectories(Path directory, List<Path> created) throws IOException {
        if (directory == null || Files.isDirectory(directory)) return;
        createDirectories(directory.getParent(), created);
        Files.createDirectory(directory);
        created.add(directory);
    }

    private static void removeCreated(List<Path> created) {
        for (int i = created.size() - 1; i >= 0; i--) {
            deleteQuietly(created.get(i));
        }
    }

    private static boolean deleteQuietly(Path path) {
        try {
            return Files.deleteIfExists(path);
        } catch (IOException e) {
            return false;
        }
    }

    static Map<String, Object> zip(List<Path> sources, Path target, String helper) throws IOException {
        if (!target.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip")) {
            throw HostHelperSupport.invalid(helper, "unsupported-extension", "destination must end with .zip");
        }
        if (sources.isEmpty()) throw HostHelperSupport.invalid(helper, "no-sources", "at least one path is required");
        Map<String, Path> entries = collectZipEntries(sources, target.toAbsolutePath().normalize(), helper);
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        long bytes = 0;
        boolean completed = false;
        try (ZipArchiveOutputStream zipOutput = new ZipArchiveOutputStream(target)) {
            for (Map.Entry<String, Path> item : entries.entrySet()) {
                if (Thread.currentThread().isInterrupted()) throw new IOException("interrupted");
                ZipArchiveEntry entry = new ZipArchiveEntry(item.getValue(), item.getKey());
                zipOutput.putArchiveEntry(entry);
                if (!entry.isDirectory()) bytes += Files.copy(item.getValue(), zipOutput);
                zipOutput.closeArchiveEntry();
            }
            zipOutput.finish();
            completed = true;
        } finally {
            if (!completed) Files.deleteIfExists(target);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("path", target.toString());
        result.put("entries", entries.size());
        result.put("bytes", bytes);
        result.put("size", Files.size(target));
        return result;
    }

    private static Map<String, Path> collectZipEntries(List<Path> sources, Path target, String helper)
            throws IOException {
        Map<String, Path> entries = new LinkedHashMap<>();
        long[] totalBytes = {0};
        for (Path source : sources) {
            Path base = source.toAbsolutePath().normalize();
            if (!Files.exists(base, LinkOption.NOFOLLOW_LINKS)) {
                throw HostHelperSupport.invalid(helper, "not-found", "path does not exist: " + source);
            }
            String baseName = base.getFileName() == null ? "root" : base.getFileName().toString();
            if (!Files.isDirectory(base, LinkOption.NOFOLLOW_LINKS)) {
                addZipEntry(entries, baseName, base, target, totalBytes, helper);
                continue;
            }
            try (Stream<Path> walk = Files.walk(base)) {
                for (Path path : (Iterable<Path>) walk::iterator) {
                    String relative = base.relativize(path).toString().replace('\\', '/');
                    String name = relative.isEmpty() ? baseName + "/" : baseName + "/" + relative
                            + (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) ? "/" : "");
                    addZipEntry(entries, name, path, target, totalBytes, helper);
                }
            }
        }
        return entries;
    }

    private static void addZipEntry(Map<String, Path> entries, String name, Path path, Path target,
                                    long[] totalBytes, String helper) throws IOException {
        if (Files.isSymbolicLink(path) || path.equals(target)) return;
        if (entries.containsKey(name)) {
            throw HostHelperSupport.invalid(helper, "duplicate-entry", "two inputs map to the same entry: " + name);
        }
        if (entries.size() >= HostHelperLimits.MAX_ARCHIVE_ENTRIES) {
            throw HostHelperSupport.invalid(helper, "too-many-entries",
                    "more than " + HostHelperLimits.MAX_ARCHIVE_ENTRIES + " entries");
        }
        if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            totalBytes[0] += Files.size(path);
            if (totalBytes[0] > HostHelperLimits.MAX_ARCHIVE_BYTES) {
                throw HostHelperSupport.invalid(helper, "too-large",
                        "inputs exceed " + HostHelperLimits.MAX_ARCHIVE_BYTES + " bytes");
            }
        }
        entries.put(name, path);
    }

    static Format detect(Path file, String helper) throws IOException {
        byte[] head = new byte[SNIFF_BYTES];
        int length;
        try (InputStream input = Files.newInputStream(file)) {
            length = input.readNBytes(head, 0, head.length);
        }
        if (startsWith(head, length, 'P', 'K', 3, 4) || startsWith(head, length, 'P', 'K', 5, 6)) return Format.ZIP;
        if (SevenZFile.matches(head, length)) return Format.SEVEN_Z;
        if (startsWith(head, length, 'R', 'a', 'r', '!', 0x1A, 0x07)) return Format.RAR;
        if (startsWith(head, length, 0x1F, 0x8B)) return Format.TAR_GZ;
        if (startsWith(head, length, 'B', 'Z', 'h')) return Format.TAR_BZ2;
        if (startsWith(head, length, 0xFD, '7', 'z', 'X', 'Z', 0)) return Format.TAR_XZ;
        if (length >= 262 && new String(head, 257, 5, StandardCharsets.US_ASCII).equals("ustar")) {
            return Format.TAR;
        }
        throw HostHelperSupport.invalid(helper, "unsupported-archive",
                "not a supported archive (zip, tar, tar.gz, tar.bz2, tar.xz, 7z, rar)");
    }

    private static boolean startsWith(byte[] head, int length, int... prefix) {
        if (length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if ((head[i] & 0xFF) != prefix[i]) return false;
        }
        return true;
    }

    private static void forEachEntry(Path file, Format format, String helper, EntryVisitor visitor)
            throws IOException {
        switch (format) {
            case ZIP -> visitZip(file, visitor);
            case SEVEN_Z -> visitSevenZ(file, visitor);
            case RAR -> visitRar(file, helper, visitor);
            default -> visitTar(file, format, helper, visitor);
        }
    }

    private static void visitZip(Path file, EntryVisitor visitor) throws IOException {
        try (ZipFile zip = ZipFile.builder().setPath(file).get()) {
            Enumeration<ZipArchiveEntry> entries = zip.getEntriesInPhysicalOrder();
            while (entries.hasMoreElements()) {
                checkInterrupted();
                ZipArchiveEntry entry = entries.nextElement();
                Entry info = new Entry(entry.getName(), entry.getSize(), entry.getCompressedSize(),
                        entry.isDirectory(), entry.isUnixSymlink(), entry.getLastModifiedDate());
                if (!visitor.visit(info, () -> zip.getInputStream(entry))) return;
            }
        }
    }

    private static void visitSevenZ(Path file, EntryVisitor visitor) throws IOException {
        try (SevenZFile sevenZ = SevenZFile.builder().setPath(file).get()) {
            SevenZArchiveEntry entry;
            while ((entry = sevenZ.getNextEntry()) != null) {
                checkInterrupted();
                SevenZArchiveEntry current = entry;
                Entry info = new Entry(current.getName(), current.getSize(), -1, current.isDirectory(), false,
                        current.getHasLastModifiedDate() ? current.getLastModifiedDate() : null);
                if (!visitor.visit(info, () -> sevenZ.getInputStream(current))) return;
            }
        }
    }

    private static void visitRar(Path file, String helper, EntryVisitor visitor) throws IOException {
        try (Archive archive = new Archive(file.toFile())) {
            if (archive.isEncrypted() || archive.isPasswordProtected()) {
                throw HostHelperSupport.invalid(helper, "encrypted",
                        "password-protected RAR archives are not supported");
            }
            for (FileHeader header : archive.getFileHeaders()) {
                checkInterrupted();
                Entry info = new Entry(header.getFileName(), header.getFullUnpackSize(), header.getFullPackSize(),
                        header.isDirectory(), false, header.getMTime());
                if (!visitor.visit(info, () -> archive.getInputStream(header))) return;
            }
        } catch (UnsupportedRarVersionException e) {
            throw HostHelperSupport.invalid(helper, "unsupported-archive", "this RAR version is not supported");
        } catch (RarException e) {
            throw HostHelperSupport.invalid(helper, "unreadable-archive", "cannot read RAR archive: " + e.getMessage());
        }
    }

    private static void visitTar(Path file, Format format, String helper, EntryVisitor visitor) throws IOException {
        try (InputStream raw = new BufferedInputStream(Files.newInputStream(file));
             InputStream decompressed = decompress(raw, format);
             InputStream bounded = new DecompressedBudget(decompressed, MAX_DECOMPRESSED_STREAM_BYTES, helper);
             TarArchiveInputStream tar = new TarArchiveInputStream(bounded)) {
            TarArchiveEntry entry;
            boolean sawEntry = false;
            while ((entry = nextTarEntry(tar, helper)) != null) {
                checkInterrupted();
                sawEntry = true;
                Entry info = new Entry(entry.getName(), entry.getSize(), -1, entry.isDirectory(),
                        entry.isSymbolicLink() || entry.isLink(), entry.getLastModifiedDate());
                if (!visitor.visit(info, () -> CloseShieldInputStream.wrap(tar))) return;
            }
            if (!sawEntry && format != Format.TAR) {
                throw HostHelperSupport.invalid(helper, "unsupported-archive",
                        "compressed file does not contain a tar archive");
            }
        }
    }

    private static TarArchiveEntry nextTarEntry(TarArchiveInputStream tar, String helper) throws IOException {
        try {
            return tar.getNextEntry();
        } catch (InterruptedIOException e) {
            throw e;
        } catch (IOException e) {
            throw HostHelperSupport.invalid(helper, "unsupported-archive",
                    "compressed file does not contain a readable tar archive: " + e.getMessage());
        }
    }

    private static void checkInterrupted() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("interrupted");
    }

    static final class DecompressedBudget extends FilterInputStream {

        private final long limit;
        private final String helper;
        private long consumed;

        DecompressedBudget(InputStream input, long limit, String helper) {
            super(input);
            this.limit = limit;
            this.helper = helper;
        }

        @Override
        public int read() throws IOException {
            checkInterrupted();
            int value = super.read();
            if (value != -1) account(1);
            return value;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            checkInterrupted();
            int read = super.read(buffer, offset, length);
            if (read > 0) account(read);
            return read;
        }

        @Override
        public long skip(long count) throws IOException {
            if (count <= 0) return 0;
            byte[] buffer = new byte[(int) Math.min(64 * 1024, count)];
            long skipped = 0;
            while (skipped < count) {
                int read = read(buffer, 0, (int) Math.min(buffer.length, count - skipped));
                if (read < 0) break;
                skipped += read;
            }
            return skipped;
        }

        @Override
        public boolean markSupported() {
            return false;
        }

        private void account(long bytes) {
            this.consumed += bytes;
            if (this.consumed > this.limit) {
                throw HostHelperSupport.invalid(this.helper, "too-large",
                        "decompressed archive exceeds " + this.limit + " bytes");
            }
        }
    }

    private static InputStream decompress(InputStream raw, Format format) throws IOException {
        return switch (format) {
            case TAR_GZ -> new GzipCompressorInputStream(raw);
            case TAR_BZ2 -> new BZip2CompressorInputStream(raw);
            case TAR_XZ -> new XZCompressorInputStream(raw);
            default -> raw;
        };
    }
}
