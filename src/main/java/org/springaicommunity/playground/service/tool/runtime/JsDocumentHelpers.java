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

import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyArray;
import org.graalvm.polyglot.proxy.ProxyExecutable;
import org.graalvm.polyglot.proxy.ProxyObject;
import org.springaicommunity.playground.service.tool.policy.EffectivePolicyResolver.EffectivePolicy;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class JsDocumentHelpers {

    private record Paging(int startChar, int maxChars) {}

    private static final String DOC_EXTRACT_TEXT = "safety.doc.extractText";
    private static final String DOC_METADATA = "safety.doc.metadata";
    private static final String DOC_EMAIL = "safety.doc.email";
    private static final String DOC_PDF_INFO = "safety.doc.pdfInfo";
    private static final String DOC_PDF_TEXT = "safety.doc.pdfText";
    private static final String DOC_SPREADSHEET = "safety.doc.spreadsheet";
    private static final String DOC_WRITE_SPREADSHEET = "safety.doc.writeSpreadsheet";
    private static final String DOC_WRITE_DOCX = "safety.doc.writeDocx";
    private static final String DOC_EXTRACT_TEXT_FROM_BYTES = "safety.doc.extractTextFromBytes";
    private static final String IMAGE_METADATA = "safety.image.metadata";
    private static final String IMAGE_RESIZE = "safety.image.resize";
    private static final String ARCHIVE_LIST = "safety.archive.list";
    private static final String ARCHIVE_EXTRACT = "safety.archive.extract";
    private static final String ARCHIVE_ZIP = "safety.archive.zip";

    private static final Pattern UNKNOWN_HELPER = Pattern.compile(
            "invokeMember \\((\\w+)\\) on (safety\\.(?:doc|image|archive)) failed due to: Unknown identifier");
    private static final Set<String> FILE_READ_HELPERS = Set.of(DOC_EXTRACT_TEXT, DOC_METADATA, DOC_EMAIL,
            DOC_PDF_INFO, DOC_PDF_TEXT, DOC_SPREADSHEET, IMAGE_METADATA, ARCHIVE_LIST);
    private static final Set<String> FILE_WRITE_HELPERS = Set.of(DOC_WRITE_SPREADSHEET, DOC_WRITE_DOCX,
            IMAGE_RESIZE, ARCHIVE_EXTRACT, ARCHIVE_ZIP);

    private JsDocumentHelpers() {}

    record FileAccessHint(String reason, String message) {}

    static Optional<FileAccessHint> fileAccessHint(String errorMessage) {
        if (errorMessage == null) return Optional.empty();
        Matcher matcher = UNKNOWN_HELPER.matcher(errorMessage);
        if (!matcher.find()) return Optional.empty();
        String helper = matcher.group(2) + "." + matcher.group(1);
        if (FILE_READ_HELPERS.contains(helper)) {
            return Optional.of(new FileAccessHint("file-access-off", helper
                    + " needs file access: set Filesystem mode to read or read+write in this tool's sandbox."));
        }
        if (FILE_WRITE_HELPERS.contains(helper)) {
            return Optional.of(new FileAccessHint("file-write-off", helper
                    + " needs file access: set Filesystem mode to read+write in this tool's sandbox."));
        }
        return Optional.empty();
    }

    private record HelperGroup(String name, Map<String, Object> members) implements ProxyObject {

        @Override
        public Object getMember(String key) {
            return members.get(key);
        }

        @Override
        public Object getMemberKeys() {
            return ProxyArray.fromList(new ArrayList<>(members.keySet()));
        }

        @Override
        public boolean hasMember(String key) {
            return members.containsKey(key);
        }

        @Override
        public void putMember(String key, Value value) {
            members.put(key, value.isHostObject() ? value.asHostObject() : value);
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public static void install(Map<String, Object> safety, EffectivePolicy policy, SafeFs.FsScope scope) {
        boolean read = policy != null && policy.fileRead() && scope != null;
        boolean write = policy != null && policy.fileWrite() && scope != null;
        safety.put("doc", new HelperGroup("safety.doc", documentHelpers(read, write, scope)));
        if (read || write) {
            safety.put("image", new HelperGroup("safety.image", imageHelpers(read, write, scope)));
            safety.put("archive", new HelperGroup("safety.archive", archiveHelpers(read, write, scope)));
        }
    }

    private static Map<String, Object> documentHelpers(boolean read, boolean write, SafeFs.FsScope scope) {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("extractTextFromBytes", (ProxyExecutable) JsDocumentHelpers::extractTextFromBytes);
        if (read) {
            doc.put("extractText", (ProxyExecutable) args -> {
                Path file = readPath(scope, args, DOC_EXTRACT_TEXT);
                Paging paging = paging(HostHelperSupport.optionalArgument(args, 1), DOC_EXTRACT_TEXT);
                return call(DOC_EXTRACT_TEXT, () -> {
                    HostHelperSupport.checkFileSize(DOC_EXTRACT_TEXT, file, HostHelperLimits.MAX_INPUT_BYTES);
                    return DocumentTextExtractor.extractText(file, paging.startChar(), paging.maxChars());
                });
            });
            doc.put("metadata", (ProxyExecutable) args -> {
                Path file = readPath(scope, args, DOC_METADATA);
                return call(DOC_METADATA, () -> {
                    HostHelperSupport.checkFileSize(DOC_METADATA, file, HostHelperLimits.MAX_INPUT_BYTES);
                    return DocumentTextExtractor.metadata(file);
                });
            });
            doc.put("email", (ProxyExecutable) args -> {
                Path file = readPath(scope, args, DOC_EMAIL);
                Paging paging = paging(HostHelperSupport.optionalArgument(args, 1), DOC_EMAIL);
                return call(DOC_EMAIL, () -> {
                    HostHelperSupport.checkFileSize(DOC_EMAIL, file, HostHelperLimits.MAX_INPUT_BYTES);
                    return DocumentTextExtractor.email(file, paging.startChar(), paging.maxChars());
                });
            });
            doc.put("pdfInfo", (ProxyExecutable) args -> {
                Path file = readPath(scope, args, DOC_PDF_INFO);
                return call(DOC_PDF_INFO, () -> PdfDocuments.info(file, DOC_PDF_INFO));
            });
            doc.put("pdfText", (ProxyExecutable) args -> {
                Path file = readPath(scope, args, DOC_PDF_TEXT);
                Integer startPage = HostHelperSupport.optionalInteger(args, 1, DOC_PDF_TEXT, "startPage");
                Integer endPage = HostHelperSupport.optionalInteger(args, 2, DOC_PDF_TEXT, "endPage");
                return call(DOC_PDF_TEXT, () -> PdfDocuments.text(file, startPage, endPage, DOC_PDF_TEXT));
            });
            doc.put("spreadsheet", (ProxyExecutable) args -> {
                Path file = readPath(scope, args, DOC_SPREADSHEET);
                Object sheet = sheetSelector(HostHelperSupport.optionalArgument(args, 1), DOC_SPREADSHEET);
                Integer requestedRows = HostHelperSupport.optionalInteger(args, 2, DOC_SPREADSHEET, "maxRows");
                int maxRows = HostHelperSupport.boundedCount(requestedRows, HostHelperLimits.DEFAULT_SPREADSHEET_ROWS,
                        HostHelperLimits.MAX_SPREADSHEET_ROWS, DOC_SPREADSHEET, "maxRows");
                return call(DOC_SPREADSHEET, () -> Spreadsheets.read(file, sheet, maxRows, DOC_SPREADSHEET));
            });
        }
        if (write) {
            doc.put("writeSpreadsheet", (ProxyExecutable) args -> {
                Path target = writePath(scope, args, DOC_WRITE_SPREADSHEET);
                List<Spreadsheets.SheetData> sheets = sheets(HostHelperSupport.optionalArgument(args, 1),
                        DOC_WRITE_SPREADSHEET);
                return call(DOC_WRITE_SPREADSHEET, () -> Spreadsheets.write(target, sheets, DOC_WRITE_SPREADSHEET));
            });
            doc.put("writeDocx", (ProxyExecutable) args -> {
                Path target = writePath(scope, args, DOC_WRITE_DOCX);
                List<DocxWriter.Block> blocks = blocks(HostHelperSupport.optionalArgument(args, 1), DOC_WRITE_DOCX);
                return call(DOC_WRITE_DOCX, () -> DocxWriter.write(target, blocks, DOC_WRITE_DOCX));
            });
        }
        return doc;
    }

    private static Object extractTextFromBytes(Value[] args) {
        byte[] bytes = HostHelperSupport.bytes(HostHelperSupport.optionalArgument(args, 0),
                DOC_EXTRACT_TEXT_FROM_BYTES, HostHelperLimits.MAX_INPUT_BYTES);
        String hint = HostHelperSupport.optionalString(args, 1);
        Paging paging = paging(HostHelperSupport.optionalArgument(args, 2), DOC_EXTRACT_TEXT_FROM_BYTES);
        return call(DOC_EXTRACT_TEXT_FROM_BYTES,
                () -> DocumentTextExtractor.extractText(bytes, hint, paging.startChar(), paging.maxChars()));
    }

    private static Map<String, Object> imageHelpers(boolean read, boolean write, SafeFs.FsScope scope) {
        Map<String, Object> image = new LinkedHashMap<>();
        if (read) {
            image.put("metadata", (ProxyExecutable) args -> {
                Path file = readPath(scope, args, IMAGE_METADATA);
                return call(IMAGE_METADATA, () -> ImageFiles.metadata(file, IMAGE_METADATA));
            });
        }
        if (read && write) {
            image.put("resize", (ProxyExecutable) args -> {
                Path source = readPath(scope, args, IMAGE_RESIZE);
                Path target = SafeFs.resolveWrite(scope,
                        HostHelperSupport.requireNonBlankString(args, 1, IMAGE_RESIZE, "dest"));
                Integer requestedSide = HostHelperSupport.optionalInteger(args, 2, IMAGE_RESIZE, "maxSide");
                if (requestedSide == null || requestedSide < 1 || requestedSide > HostHelperLimits.MAX_RESIZE_SIDE) {
                    throw HostHelperSupport.invalid(IMAGE_RESIZE, "invalid-max-side",
                            "maxSide must be between 1 and " + HostHelperLimits.MAX_RESIZE_SIDE);
                }
                String format = HostHelperSupport.optionalString(args, 3);
                return call(IMAGE_RESIZE,
                        () -> ImageFiles.resize(source, target, requestedSide, format, IMAGE_RESIZE));
            });
        }
        return image;
    }

    private static Map<String, Object> archiveHelpers(boolean read, boolean write, SafeFs.FsScope scope) {
        Map<String, Object> archive = new LinkedHashMap<>();
        if (read) {
            archive.put("list", (ProxyExecutable) args -> {
                Path file = readPath(scope, args, ARCHIVE_LIST);
                return call(ARCHIVE_LIST, () -> ArchiveFiles.list(file, ARCHIVE_LIST));
            });
        }
        if (read && write) {
            archive.put("extract", (ProxyExecutable) args -> {
                Path file = readPath(scope, args, ARCHIVE_EXTRACT);
                Path destination = SafeFs.resolveWrite(scope,
                        HostHelperSupport.requireNonBlankString(args, 1, ARCHIVE_EXTRACT, "destDir"));
                boolean overwrite = HostHelperSupport.optionBoolean(HostHelperSupport.optionalArgument(args, 2),
                        "overwrite", false);
                return call(ARCHIVE_EXTRACT,
                        () -> ArchiveFiles.extract(file, destination, overwrite, scope, ARCHIVE_EXTRACT));
            });
            archive.put("zip", (ProxyExecutable) args -> {
                List<String> paths = HostHelperSupport.stringList(HostHelperSupport.optionalArgument(args, 0),
                        ARCHIVE_ZIP, "paths");
                List<Path> sources = new ArrayList<>();
                for (String path : paths) {
                    sources.add(SafeFs.resolveRead(scope, path));
                }
                Path target = SafeFs.resolveWrite(scope,
                        HostHelperSupport.requireNonBlankString(args, 1, ARCHIVE_ZIP, "dest"));
                return call(ARCHIVE_ZIP, () -> ArchiveFiles.zip(sources, target, ARCHIVE_ZIP));
            });
        }
        return archive;
    }

    private static Object call(String helper, Callable<Object> work) {
        return HostHelperSupport.toGuest(BoundedHostCall.run(helper, work));
    }

    private static Path readPath(SafeFs.FsScope scope, Value[] args, String helper) {
        return SafeFs.resolveRead(scope, HostHelperSupport.requireNonBlankString(args, 0, helper, "path"));
    }

    private static Path writePath(SafeFs.FsScope scope, Value[] args, String helper) {
        return SafeFs.resolveWrite(scope, HostHelperSupport.requireNonBlankString(args, 0, helper, "dest"));
    }

    private static Paging paging(Value options, String helper) {
        Integer startChar = HostHelperSupport.optionInteger(options, "startChar", helper);
        Integer maxChars = HostHelperSupport.optionInteger(options, "maxChars", helper);
        int start = startChar == null ? 0 : startChar;
        if (start < 0 || start > HostHelperLimits.MAX_TEXT_OFFSET) {
            throw HostHelperSupport.invalid(helper, "invalid-start-char",
                    "startChar must be between 0 and " + HostHelperLimits.MAX_TEXT_OFFSET);
        }
        int size = HostHelperSupport.boundedCount(maxChars, HostHelperLimits.DEFAULT_TEXT_CHARS,
                HostHelperLimits.MAX_TEXT_CHARS, helper, "maxChars");
        return new Paging(start, size);
    }

    private static Object sheetSelector(Value value, String helper) {
        if (value == null) return null;
        if (value.isString()) return value.asString();
        if (value.isNumber() && value.fitsInInt()) return value.asInt();
        throw HostHelperSupport.invalid(helper, "invalid-sheet", "sheet must be a sheet name or a 0-based index");
    }

    private static List<Spreadsheets.SheetData> sheets(Value value, String helper) {
        if (!(HostHelperSupport.toJava(value, helper, HostHelperLimits.MAX_DOCUMENT_NODES) instanceof List<?> items)) {
            throw HostHelperSupport.invalid(helper, "invalid-sheets",
                    "sheets must be an array of { name, rows, header? }");
        }
        List<Spreadsheets.SheetData> sheets = new ArrayList<>();
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> sheet) || !(sheet.get("name") instanceof String name)
                    || !(sheet.get("rows") instanceof List<?> rows)) {
                throw HostHelperSupport.invalid(helper, "invalid-sheets",
                        "each sheet must be { name: string, rows: array of arrays, header?: boolean }");
            }
            List<List<Object>> grid = new ArrayList<>();
            for (Object row : rows) {
                if (!(row instanceof List<?> cells)) {
                    throw HostHelperSupport.invalid(helper, "invalid-rows", "each row must be an array of cell values");
                }
                requireScalarCells(cells, helper, "sheet '" + name + "' row " + (grid.size() + 1));
                grid.add(new ArrayList<>(cells));
            }
            sheets.add(new Spreadsheets.SheetData(name, grid, Boolean.TRUE.equals(sheet.get("header"))));
        }
        return sheets;
    }

    private static List<DocxWriter.Block> blocks(Value value, String helper) {
        if (!(HostHelperSupport.toJava(value, helper, HostHelperLimits.MAX_DOCUMENT_NODES) instanceof List<?> items)) {
            throw HostHelperSupport.invalid(helper, "invalid-blocks", "blocks must be an array");
        }
        List<DocxWriter.Block> blocks = new ArrayList<>();
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> block) || !(block.get("type") instanceof String type)) {
                throw HostHelperSupport.invalid(helper, "invalid-block", "each block needs a string type");
            }
            blocks.add(switch (type) {
                case "heading" -> new DocxWriter.Heading(text(block, helper), level(block.get("level"), helper));
                case "paragraph" -> new DocxWriter.Paragraph(text(block, helper));
                case "bullet", "numbered" -> new DocxWriter.ListBlock(items(block, helper), type.equals("numbered"));
                case "table" -> new DocxWriter.Table(tableRows(block, helper),
                        !Boolean.FALSE.equals(block.get("header")));
                default -> throw HostHelperSupport.invalid(helper, "unknown-block-type",
                        "unknown block type '" + type + "' (heading, paragraph, bullet, numbered, table)");
            });
        }
        return blocks;
    }

    private static String text(Map<?, ?> block, String helper) {
        if (!(block.get("text") instanceof String text)) {
            throw HostHelperSupport.invalid(helper, "missing-text", block.get("type") + " block needs a string text");
        }
        return text;
    }

    private static int level(Object value, String helper) {
        if (value == null) return 1;
        if (value instanceof Number number && number.doubleValue() == Math.rint(number.doubleValue())
                && number.doubleValue() >= 1 && number.doubleValue() <= 6) {
            return number.intValue();
        }
        throw HostHelperSupport.invalid(helper, "invalid-level", "heading level must be 1-6");
    }

    private static List<String> items(Map<?, ?> block, String helper) {
        if (block.get("items") instanceof List<?> values) {
            return values.stream().map(JsDocumentHelpers::cellText).toList();
        }
        return List.of(text(block, helper));
    }

    private static List<List<String>> tableRows(Map<?, ?> block, String helper) {
        if (!(block.get("rows") instanceof List<?> rows)) {
            throw HostHelperSupport.invalid(helper, "missing-rows", "table block needs rows (array of arrays)");
        }
        List<List<String>> textRows = new ArrayList<>();
        for (Object row : rows) {
            if (!(row instanceof List<?> cells)) {
                throw HostHelperSupport.invalid(helper, "invalid-rows", "each table row must be an array");
            }
            requireScalarCells(cells, helper, "table row " + (textRows.size() + 1));
            textRows.add(cells.stream().map(JsDocumentHelpers::cellText).toList());
        }
        return textRows;
    }

    private static void requireScalarCells(List<?> cells, String helper, String rowName) {
        for (int column = 0; column < cells.size(); column++) {
            Object cell = cells.get(column);
            if (cell instanceof List<?> || cell instanceof Map<?, ?>) {
                throw HostHelperSupport.invalid(helper, "invalid-cell", rowName + " column " + (column + 1)
                        + " is an array or object; a cell must be a string, number, boolean or null, and each row a"
                        + " flat array such as [\"a\", 1] (do not wrap the rows in another array)");
            }
        }
    }

    private static String cellText(Object value) {
        return value == null ? "" : value.toString();
    }
}
