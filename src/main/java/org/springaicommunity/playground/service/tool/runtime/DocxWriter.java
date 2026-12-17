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

import org.apache.poi.xwpf.usermodel.XWPFAbstractNum;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFNumbering;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.apache.poi.xwpf.usermodel.XWPFStyles;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTAbstractNum;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTInd;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTLvl;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STNumberFormat;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class DocxWriter {

    sealed interface Block permits Heading, Paragraph, ListBlock, Table {}

    record Heading(String text, int level) implements Block {}

    record Paragraph(String text) implements Block {}

    record ListBlock(List<String> items, boolean numbered) implements Block {}

    record Table(List<List<String>> rows, boolean header) implements Block {}

    private static final int[] HEADING_POINTS = {20, 16, 14, 13, 12, 11};

    private DocxWriter() {}

    static Map<String, Object> write(Path target, List<Block> blocks, String helper) throws IOException {
        if (!target.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".docx")) {
            throw HostHelperSupport.invalid(helper, "unsupported-extension", "destination must end with .docx");
        }
        if (blocks.isEmpty()) throw HostHelperSupport.invalid(helper, "no-blocks", "at least one block is required");
        if (blocks.size() > HostHelperLimits.MAX_DOCX_BLOCKS) {
            throw HostHelperSupport.invalid(helper, "too-many-blocks",
                    "at most " + HostHelperLimits.MAX_DOCX_BLOCKS + " blocks");
        }
        checkTables(blocks, helper);
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            addHeadingStyles(document);
            BigInteger bulletList = null;
            for (Block block : blocks) {
                switch (block) {
                    case Heading heading -> addHeading(document, heading);
                    case Paragraph paragraph -> addText(document.createParagraph().createRun(), paragraph.text());
                    case ListBlock list -> {
                        BigInteger numbering = list.numbered() ? newNumbering(document, true) : bulletList;
                        if (numbering == null) {
                            bulletList = newNumbering(document, false);
                            numbering = bulletList;
                        }
                        addList(document, list, numbering);
                    }
                    case Table table -> addTable(document, table);
                }
            }
            document.write(buffer);
            if (target.getParent() != null) Files.createDirectories(target.getParent());
            Files.write(target, buffer.toByteArray());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("path", target.toString());
        result.put("blocks", blocks.size());
        return result;
    }

    private static void addHeadingStyles(XWPFDocument document) {
        XWPFStyles styles = document.createStyles();
        for (int level = 1; level <= HEADING_POINTS.length; level++) {
            CTStyle style = CTStyle.Factory.newInstance();
            style.setStyleId(headingStyleId(level));
            style.setType(STStyleType.PARAGRAPH);
            style.addNewName().setVal("heading " + level);
            style.addNewQFormat();
            style.addNewPPr().addNewOutlineLvl().setVal(BigInteger.valueOf(level - 1L));
            styles.addStyle(new XWPFStyle(style, styles));
        }
    }

    private static String headingStyleId(int level) {
        return "Heading" + level;
    }

    private static void addHeading(XWPFDocument document, Heading heading) {
        int level = Math.max(1, Math.min(heading.level(), HEADING_POINTS.length));
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setStyle(headingStyleId(level));
        XWPFRun run = paragraph.createRun();
        run.setBold(true);
        run.setFontSize(HEADING_POINTS[level - 1]);
        addText(run, heading.text());
    }

    private static void addList(XWPFDocument document, ListBlock list, BigInteger numbering) {
        for (String item : list.items()) {
            XWPFParagraph paragraph = document.createParagraph();
            paragraph.setNumID(numbering);
            addText(paragraph.createRun(), item);
        }
    }

    private static BigInteger newNumbering(XWPFDocument document, boolean numbered) {
        XWPFNumbering numbering = document.createNumbering();
        CTAbstractNum abstractNum = CTAbstractNum.Factory.newInstance();
        abstractNum.setAbstractNumId(BigInteger.valueOf(numbering.getAbstractNums().size()));
        CTLvl level = abstractNum.addNewLvl();
        level.setIlvl(BigInteger.ZERO);
        level.addNewStart().setVal(BigInteger.ONE);
        level.addNewNumFmt().setVal(numbered ? STNumberFormat.DECIMAL : STNumberFormat.BULLET);
        level.addNewLvlText().setVal(numbered ? "%1." : "\u2022");
        CTInd indent = level.addNewPPr().addNewInd();
        indent.setLeft(BigInteger.valueOf(720));
        indent.setHanging(BigInteger.valueOf(360));
        BigInteger abstractId = numbering.addAbstractNum(new XWPFAbstractNum(abstractNum, numbering));
        return numbering.addNum(abstractId);
    }

    private static void checkTables(List<Block> blocks, String helper) {
        long totalCells = 0;
        for (Block block : blocks) {
            if (!(block instanceof Table table)) continue;
            if (table.rows().size() > HostHelperLimits.MAX_SPREADSHEET_ROWS) {
                throw HostHelperSupport.invalid(helper, "too-many-rows",
                        "a table can have at most " + HostHelperLimits.MAX_SPREADSHEET_ROWS + " rows");
            }
            int columns = table.rows().stream().mapToInt(List::size).max().orElse(0);
            if (columns > HostHelperLimits.MAX_SPREADSHEET_COLUMNS) {
                throw HostHelperSupport.invalid(helper, "too-many-columns",
                        "a table row can have at most " + HostHelperLimits.MAX_SPREADSHEET_COLUMNS + " cells");
            }
            totalCells += (long) table.rows().size() * columns;
            if (totalCells > HostHelperLimits.MAX_WRITE_CELLS) {
                throw HostHelperSupport.invalid(helper, "too-many-cells",
                        "tables can have at most " + HostHelperLimits.MAX_WRITE_CELLS
                                + " cells in total (rows times the widest row)");
            }
        }
    }

    private static void addTable(XWPFDocument document, Table table) {
        if (table.rows().isEmpty()) return;
        int columns = table.rows().stream().mapToInt(List::size).max().orElse(0);
        if (columns == 0) return;
        XWPFTable grid = document.createTable(table.rows().size(), columns);
        for (int rowIndex = 0; rowIndex < table.rows().size(); rowIndex++) {
            List<String> values = table.rows().get(rowIndex);
            for (int column = 0; column < columns; column++) {
                XWPFTableCell cell = grid.getRow(rowIndex).getCell(column);
                XWPFRun run = cell.getParagraphArray(0).createRun();
                run.setBold(table.header() && rowIndex == 0);
                addText(run, column < values.size() ? values.get(column) : "");
            }
        }
        document.createParagraph();
    }

    private static void addText(XWPFRun run, String text) {
        String[] lines = (text == null ? "" : text).split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) run.addBreak();
            run.setText(lines[i], i);
        }
    }
}
