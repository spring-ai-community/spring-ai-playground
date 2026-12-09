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

import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class Spreadsheets {

    record SheetData(String name, List<List<Object>> rows, boolean header) {}

    private static final double MAX_EXACT_INTEGER = 9_007_199_254_740_991d;

    private Spreadsheets() {}

    static Map<String, Object> read(Path file, Object sheetSelector, int maxRows, String helper) throws IOException {
        HostHelperSupport.checkFileSize(helper, file, HostHelperLimits.MAX_INPUT_BYTES);
        try (Workbook workbook = open(file, helper)) {
            List<String> sheetNames = new ArrayList<>();
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) sheetNames.add(workbook.getSheetName(i));
            Sheet sheet = selectSheet(workbook, sheetSelector, sheetNames, helper);
            int firstRow = Math.max(sheet.getFirstRowNum(), 0);
            int lastRow = sheet.getLastRowNum();
            int totalRows = sheet.getPhysicalNumberOfRows() == 0 ? 0 : lastRow - firstRow + 1;
            int returned = Math.min(totalRows, maxRows);
            List<List<Object>> rows = new ArrayList<>();
            int width = 0;
            for (int rowIndex = firstRow; rowIndex < firstRow + returned; rowIndex++) {
                List<Object> values = rowValues(sheet.getRow(rowIndex));
                width = Math.max(width, values.size());
                rows.add(values);
            }
            for (List<Object> values : rows) {
                while (values.size() < width) values.add(null);
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("sheetNames", sheetNames);
            result.put("sheet", sheet.getSheetName());
            result.put("startRow", firstRow + 1);
            result.put("totalRows", totalRows);
            result.put("columns", width);
            result.put("rows", rows);
            result.put("truncated", returned < totalRows);
            return result;
        }
    }

    private static Workbook open(Path file, String helper) throws IOException {
        try {
            return WorkbookFactory.create(file.toFile(), null, true);
        } catch (IOException | RuntimeException e) {
            throw HostHelperSupport.invalid(helper, "not-a-spreadsheet",
                    "cannot read spreadsheet (xlsx or xls expected): " + e.getMessage());
        }
    }

    private static Sheet selectSheet(Workbook workbook, Object selector, List<String> names, String helper) {
        if (names.isEmpty()) throw HostHelperSupport.invalid(helper, "no-sheets", "the workbook has no sheets");
        if (selector == null) return workbook.getSheetAt(0);
        if (selector instanceof Integer index) {
            if (index < 0 || index >= names.size()) {
                throw HostHelperSupport.invalid(helper, "unknown-sheet",
                        "sheet index " + index + " out of range (0.." + (names.size() - 1) + ")");
            }
            return workbook.getSheetAt(index);
        }
        Sheet named = workbook.getSheet(selector.toString());
        if (named == null) {
            throw HostHelperSupport.invalid(helper, "unknown-sheet",
                    "no sheet named '" + selector + "' (sheets: " + String.join(", ", names) + ")");
        }
        return named;
    }

    private static List<Object> rowValues(Row row) {
        List<Object> values = new ArrayList<>();
        if (row == null || row.getLastCellNum() < 0) return values;
        int width = Math.min(row.getLastCellNum(), HostHelperLimits.MAX_SPREADSHEET_COLUMNS);
        for (int column = 0; column < width; column++) {
            values.add(cellValue(row.getCell(column)));
        }
        while (!values.isEmpty() && values.get(values.size() - 1) == null) values.remove(values.size() - 1);
        return values;
    }

    private static Object cellValue(Cell cell) {
        if (cell == null) return null;
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        return switch (type) {
            case NUMERIC -> DateUtil.isCellDateFormatted(cell) ? dateText(cell.getLocalDateTimeCellValue())
                    : number(cell.getNumericCellValue());
            case STRING -> cell.getStringCellValue();
            case BOOLEAN -> cell.getBooleanCellValue();
            case ERROR -> FormulaError.forInt(cell.getErrorCellValue()).getString();
            default -> null;
        };
    }

    private static String dateText(LocalDateTime value) {
        if (value == null) return null;
        return value.toLocalTime().toSecondOfDay() == 0 ? value.toLocalDate().toString() : value.toString();
    }

    private static Object number(double value) {
        if (value == Math.rint(value) && Math.abs(value) <= MAX_EXACT_INTEGER) return (long) value;
        return value;
    }

    static Map<String, Object> write(Path target, List<SheetData> sheets, String helper) throws IOException {
        if (!target.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw HostHelperSupport.invalid(helper, "unsupported-extension", "destination must end with .xlsx");
        }
        validate(sheets, helper);
        int rowCount = 0;
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            CellStyle headerStyle = boldStyle(workbook);
            for (SheetData sheetData : sheets) {
                Sheet sheet = workbook.createSheet(sheetData.name());
                for (int rowIndex = 0; rowIndex < sheetData.rows().size(); rowIndex++) {
                    Row row = sheet.createRow(rowIndex);
                    List<Object> values = sheetData.rows().get(rowIndex);
                    for (int column = 0; column < values.size(); column++) {
                        writeCell(row, column, values.get(column), helper);
                        if (sheetData.header() && rowIndex == 0) row.getCell(column).setCellStyle(headerStyle);
                    }
                }
                if (sheetData.header() && !sheetData.rows().isEmpty()) sheet.createFreezePane(0, 1);
                rowCount += sheetData.rows().size();
            }
            workbook.write(buffer);
            if (target.getParent() != null) Files.createDirectories(target.getParent());
            Files.write(target, buffer.toByteArray());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("path", target.toString());
        result.put("sheets", sheets.stream().map(SheetData::name).toList());
        result.put("rows", rowCount);
        return result;
    }

    private static void validate(List<SheetData> sheets, String helper) {
        if (sheets.isEmpty()) throw HostHelperSupport.invalid(helper, "no-sheets", "at least one sheet is required");
        if (sheets.size() > HostHelperLimits.MAX_WRITE_SHEETS) {
            throw HostHelperSupport.invalid(helper, "too-many-sheets",
                    "at most " + HostHelperLimits.MAX_WRITE_SHEETS + " sheets");
        }
        Set<String> seen = new HashSet<>();
        long cells = 0;
        for (SheetData sheet : sheets) {
            String name = sheet.name();
            if (name.isBlank() || name.length() > 31 || name.matches(".*[\\\\/?*\\[\\]:].*")) {
                throw HostHelperSupport.invalid(helper, "invalid-sheet-name",
                        "sheet name '" + name + "' must be 1-31 characters without \\ / ? * [ ] :");
            }
            if (!seen.add(name.toLowerCase(Locale.ROOT))) {
                throw HostHelperSupport.invalid(helper, "duplicate-sheet-name", "duplicate sheet name '" + name + "'");
            }
            if (sheet.rows().size() > SpreadsheetVersion.EXCEL2007.getMaxRows()) {
                throw HostHelperSupport.invalid(helper, "too-many-rows", "too many rows in sheet '" + name + "'");
            }
            for (List<Object> row : sheet.rows()) {
                if (row.size() > SpreadsheetVersion.EXCEL2007.getMaxColumns()) {
                    throw HostHelperSupport.invalid(helper, "too-many-columns",
                            "too many columns in sheet '" + name + "'");
                }
                cells += row.size();
            }
        }
        if (cells > HostHelperLimits.MAX_WRITE_CELLS) {
            throw HostHelperSupport.invalid(helper, "too-many-cells",
                    "at most " + HostHelperLimits.MAX_WRITE_CELLS + " cells per workbook");
        }
    }

    private static void writeCell(Row row, int column, Object value, String helper) {
        Cell cell = row.createCell(column);
        switch (value) {
            case null -> cell.setBlank();
            case Number number -> cell.setCellValue(number.doubleValue());
            case Boolean bool -> cell.setCellValue(bool);
            default -> {
                String text = value.toString();
                if (text.length() > SpreadsheetVersion.EXCEL2007.getMaxTextLength()) {
                    throw HostHelperSupport.invalid(helper, "cell-too-long",
                            "a cell is longer than " + SpreadsheetVersion.EXCEL2007.getMaxTextLength() + " characters");
                }
                cell.setCellValue(text);
            }
        }
    }

    private static CellStyle boldStyle(Workbook workbook) {
        Font font = workbook.createFont();
        font.setBold(true);
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        return style;
    }
}
