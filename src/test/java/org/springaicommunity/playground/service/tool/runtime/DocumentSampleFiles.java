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

import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry;
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class DocumentSampleFiles {

    public static final String EML = """
            From: Alice Kim <alice@example.com>\r
            To: Bob Lee <bob@example.com>\r
            Cc: Carol Park <carol@example.com>\r
            Subject: Quarterly report\r
            Date: Mon, 3 Nov 2025 10:00:00 +0900\r
            MIME-Version: 1.0\r
            Content-Type: multipart/mixed; boundary="XX"\r
            \r
            --XX\r
            Content-Type: text/plain; charset=utf-8\r
            \r
            Hello Bob, the numbers are attached.\r
            --XX\r
            Content-Type: text/csv; name="q3.csv"\r
            Content-Disposition: attachment; filename="q3.csv"\r
            \r
            id,value\r
            1,2\r
            --XX--\r
            """;

    private DocumentSampleFiles() {}

    public static void seedWorkspace(Path workspace) throws IOException {
        pdf(workspace.resolve("sample.pdf"), 3);
        docx(workspace.resolve("sample.docx"));
        xlsx(workspace.resolve("sample.xlsx"));
        zip(workspace.resolve("sample.zip"));
        png(workspace.resolve("sample.png"), 64, 32);
        Files.writeString(workspace.resolve("sample.eml"), EML);
    }

    public static Path pdf(Path target, int pages) throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (int page = 1; page <= pages; page++) {
                PDPage pdfPage = new PDPage();
                document.addPage(pdfPage);
                try (PDPageContentStream content = new PDPageContentStream(document, pdfPage)) {
                    content.beginText();
                    content.setFont(font, 12);
                    content.newLineAtOffset(72, 700);
                    content.showText("Page " + page + " of the playground sample");
                    content.endText();
                }
            }
            PDDocumentInformation information = document.getDocumentInformation();
            information.setTitle("Sample PDF");
            information.setAuthor("Playground");
            document.save(target.toFile());
        }
        return target;
    }

    public static Path docx(Path target) throws IOException {
        try (XWPFDocument document = new XWPFDocument(); OutputStream out = Files.newOutputStream(target)) {
            document.createParagraph().createRun().setText("Quarterly Report");
            document.createParagraph().createRun().setText("Revenue grew 12 percent in Seoul.");
            XWPFTable table = document.createTable(2, 2);
            table.getRow(0).getCell(0).setText("region");
            table.getRow(0).getCell(1).setText("amount");
            table.getRow(1).getCell(0).setText("Seoul");
            table.getRow(1).getCell(1).setText("1200");
            document.getProperties().getCoreProperties().setTitle("Sample DOCX");
            document.getProperties().getCoreProperties().setCreator("Playground");
            document.write(out);
        }
        return target;
    }

    public static Path xlsx(Path target) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); OutputStream out = Files.newOutputStream(target)) {
            Sheet sales = workbook.createSheet("Sales");
            Object[][] rows = {{"region", "amount", "active"}, {"Seoul", 1200, true}, {"Busan", 800.5, false}};
            for (int rowIndex = 0; rowIndex < rows.length; rowIndex++) {
                Row row = sales.createRow(rowIndex);
                for (int column = 0; column < rows[rowIndex].length; column++) {
                    Object value = rows[rowIndex][column];
                    switch (value) {
                        case String text -> row.createCell(column).setCellValue(text);
                        case Boolean flag -> row.createCell(column).setCellValue(flag);
                        case Number number -> row.createCell(column).setCellValue(number.doubleValue());
                        default -> throw new IllegalStateException("unexpected cell " + value);
                    }
                }
            }
            sales.createRow(3).createCell(1).setCellFormula("SUM(B2:B3)");
            workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
            workbook.createSheet("Notes").createRow(0).createCell(0).setCellValue("memo");
            workbook.write(out);
        }
        return target;
    }

    public static Path zip(Path target) throws IOException {
        try (ZipArchiveOutputStream out = new ZipArchiveOutputStream(target)) {
            putZipEntry(out, "docs/", null);
            putZipEntry(out, "docs/readme.txt", "hello archive\n");
            putZipEntry(out, "data.csv", "id,name\n1,alice\n");
        }
        return target;
    }

    public static Path zipWithEntry(Path target, String name, String content) throws IOException {
        try (ZipArchiveOutputStream out = new ZipArchiveOutputStream(target)) {
            putZipEntry(out, name, content);
        }
        return target;
    }

    public static Path zipBomb(Path target, int megabytes) throws IOException {
        try (ZipArchiveOutputStream out = new ZipArchiveOutputStream(target)) {
            out.putArchiveEntry(new ZipArchiveEntry("zeros.bin"));
            byte[] block = new byte[1024 * 1024];
            for (int i = 0; i < megabytes; i++) out.write(block);
            out.closeArchiveEntry();
        }
        return target;
    }

    private static void putZipEntry(ZipArchiveOutputStream out, String name, String content) throws IOException {
        out.putArchiveEntry(new ZipArchiveEntry(name));
        if (content != null) out.write(content.getBytes(StandardCharsets.UTF_8));
        out.closeArchiveEntry();
    }

    public static Path tarGz(Path target) throws IOException {
        try (OutputStream file = Files.newOutputStream(target);
             GzipCompressorOutputStream gzip = new GzipCompressorOutputStream(file);
             TarArchiveOutputStream tar = new TarArchiveOutputStream(gzip)) {
            byte[] content = "tar content\n".getBytes(StandardCharsets.UTF_8);
            TarArchiveEntry entry = new TarArchiveEntry("inner/notes.txt");
            entry.setSize(content.length);
            tar.putArchiveEntry(entry);
            tar.write(content);
            tar.closeArchiveEntry();
            TarArchiveEntry link = new TarArchiveEntry("inner/escape", TarArchiveEntry.LF_SYMLINK);
            link.setLinkName("/etc/passwd");
            tar.putArchiveEntry(link);
            tar.closeArchiveEntry();
        }
        return target;
    }

    public static Path sevenZ(Path target) throws IOException {
        try (SevenZOutputFile out = new SevenZOutputFile(target.toFile())) {
            SevenZArchiveEntry entry = new SevenZArchiveEntry();
            entry.setName("seven.txt");
            out.putArchiveEntry(entry);
            out.write("seven content".getBytes(StandardCharsets.UTF_8));
            out.closeArchiveEntry();
        }
        return target;
    }

    public static Path png(Path target, int width, int height) throws IOException {
        ImageIO.write(solidImage(width, height), "png", target.toFile());
        return target;
    }

    public static Path jpegWithGps(Path target) throws IOException {
        return jpegWithExif(target, exifSegment(gpsOnlyTiff()));
    }

    public static Path jpegWithCameraDetailsBelowSeaLevel(Path target) throws IOException {
        return jpegWithExif(target, exifSegment(cameraDetailsTiff()));
    }

    private static Path jpegWithExif(Path target, byte[] exif) throws IOException {
        ByteArrayOutputStream plain = new ByteArrayOutputStream();
        ImageIO.write(solidImage(40, 20), "jpeg", plain);
        byte[] jpeg = plain.toByteArray();
        ByteBuffer combined = ByteBuffer.allocate(jpeg.length + exif.length);
        combined.put(jpeg, 0, 2).put(exif).put(jpeg, 2, jpeg.length - 2);
        Files.write(target, combined.array());
        return target;
    }

    private static BufferedImage solidImage(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.RED);
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();
        return image;
    }

    private static ByteBuffer cameraDetailsTiff() {
        ByteBuffer tiff = ByteBuffer.allocate(254);
        tiff.put((byte) 'M').put((byte) 'M').putShort((short) 0x2A).putInt(8);
        tiff.putShort((short) 4);
        ifdEntry(tiff, 0x010F, 2, 8, 62);
        ifdEntry(tiff, 0x0112, 3, 1, 6 << 16);
        ifdEntry(tiff, 0x8769, 4, 1, 70);
        ifdEntry(tiff, 0x8825, 4, 1, 120);
        tiff.putInt(0);
        tiff.put("TestCam\0".getBytes(StandardCharsets.US_ASCII));
        tiff.putShort((short) 2);
        ifdEntry(tiff, 0x8827, 3, 1, 200 << 16);
        ifdEntry(tiff, 0x9003, 2, 20, 100);
        tiff.putInt(0);
        tiff.put("2026:03:04 09:30:00\0".getBytes(StandardCharsets.US_ASCII));
        tiff.putShort((short) 6);
        ifdEntry(tiff, 0x0001, 2, 2, 0x4E000000);
        ifdEntry(tiff, 0x0002, 5, 3, 198);
        ifdEntry(tiff, 0x0003, 2, 2, 0x45000000);
        ifdEntry(tiff, 0x0004, 5, 3, 222);
        ifdEntry(tiff, 0x0005, 1, 1, 1 << 24);
        ifdEntry(tiff, 0x0006, 5, 1, 246);
        tiff.putInt(0);
        rationals(tiff, 37, 33, 0);
        rationals(tiff, 126, 58, 0);
        tiff.putInt(1235).putInt(10);
        return tiff;
    }

    private static ByteBuffer gpsOnlyTiff() {
        ByteBuffer tiff = ByteBuffer.allocate(148);
        tiff.put((byte) 'M').put((byte) 'M').putShort((short) 0x2A).putInt(8);
        tiff.putShort((short) 2);
        ifdEntry(tiff, 0x010F, 2, 8, 38);
        ifdEntry(tiff, 0x8825, 4, 1, 46);
        tiff.putInt(0);
        tiff.put("TestCam\0".getBytes(StandardCharsets.US_ASCII));
        tiff.putShort((short) 4);
        ifdEntry(tiff, 0x0001, 2, 2, 0x4E000000);
        ifdEntry(tiff, 0x0002, 5, 3, 100);
        ifdEntry(tiff, 0x0003, 2, 2, 0x45000000);
        ifdEntry(tiff, 0x0004, 5, 3, 124);
        tiff.putInt(0);
        rationals(tiff, 37, 33, 0);
        rationals(tiff, 126, 58, 0);
        return tiff;
    }

    private static byte[] exifSegment(ByteBuffer tiff) {
        byte[] header = "Exif\0\0".getBytes(StandardCharsets.US_ASCII);
        ByteBuffer segment = ByteBuffer.allocate(4 + header.length + tiff.capacity());
        segment.put((byte) 0xFF).put((byte) 0xE1).putShort((short) (2 + header.length + tiff.capacity()));
        segment.put(header).put(tiff.array());
        return segment.array();
    }

    private static void ifdEntry(ByteBuffer buffer, int tag, int type, int count, int value) {
        buffer.putShort((short) tag).putShort((short) type).putInt(count).putInt(value);
    }

    private static void rationals(ByteBuffer buffer, int degrees, int minutes, int seconds) {
        buffer.putInt(degrees).putInt(1).putInt(minutes).putInt(1).putInt(seconds).putInt(1);
    }
}
