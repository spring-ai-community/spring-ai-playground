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

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.lang.GeoLocation;
import com.drew.lang.Rational;
import com.drew.metadata.Directory;
import com.drew.metadata.Metadata;
import com.drew.metadata.Tag;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.ExifSubIFDDirectory;
import com.drew.metadata.exif.GpsDirectory;
import com.drew.metadata.file.FileTypeDirectory;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class ImageFiles {

    private static final Set<String> WRITABLE_FORMATS = Set.of("png", "jpeg", "gif", "bmp");

    private ImageFiles() {}

    static Map<String, Object> metadata(Path file, String helper) throws IOException {
        HostHelperSupport.checkFileSize(helper, file, HostHelperLimits.MAX_INPUT_BYTES);
        Metadata metadata = readMetadata(file, helper);
        Map<String, Object> result = new LinkedHashMap<>();
        FileTypeDirectory fileType = metadata.getFirstDirectoryOfType(FileTypeDirectory.class);
        result.put("format",
                fileType == null ? null : fileType.getString(FileTypeDirectory.TAG_DETECTED_FILE_TYPE_NAME));
        result.put("mimeType",
                fileType == null ? null : fileType.getString(FileTypeDirectory.TAG_DETECTED_FILE_MIME_TYPE));
        int[] size = dimensions(file, metadata);
        result.put("width", size == null ? null : size[0]);
        result.put("height", size == null ? null : size[1]);
        result.put("exif", exif(metadata));
        result.put("gps", gps(metadata));
        return result;
    }

    private static Metadata readMetadata(Path file, String helper) throws IOException {
        try {
            return ImageMetadataReader.readMetadata(file.toFile());
        } catch (ImageProcessingException e) {
            throw HostHelperSupport.invalid(helper, "not-an-image",
                    "unsupported or unreadable image: " + e.getMessage());
        }
    }

    private static int[] dimensions(Path file, Metadata metadata) throws IOException {
        int[] fromReader = readerDimensions(file);
        if (fromReader != null) return fromReader;
        Integer width = null;
        Integer height = null;
        for (Directory directory : metadata.getDirectories()) {
            for (Tag tag : directory.getTags()) {
                String name = tag.getTagName();
                if (width == null && name.equals("Image Width")) width = directory.getInteger(tag.getTagType());
                if (height == null && name.equals("Image Height")) height = directory.getInteger(tag.getTagType());
            }
        }
        return width == null || height == null ? null : new int[] {width, height};
    }

    private static int[] readerDimensions(Path file) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(file.toFile())) {
            if (input == null) return null;
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                return new int[] {reader.getWidth(0), reader.getHeight(0)};
            } finally {
                reader.dispose();
            }
        }
    }

    private static Map<String, Object> exif(Metadata metadata) {
        ExifIFD0Directory main = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
        ExifSubIFDDirectory detail = metadata.getFirstDirectoryOfType(ExifSubIFDDirectory.class);
        if (main == null && detail == null) return null;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("make", main == null ? null : main.getString(ExifIFD0Directory.TAG_MAKE));
        result.put("model", main == null ? null : main.getString(ExifIFD0Directory.TAG_MODEL));
        result.put("software", main == null ? null : main.getString(ExifIFD0Directory.TAG_SOFTWARE));
        result.put("orientation", main == null ? null : main.getInteger(ExifIFD0Directory.TAG_ORIENTATION));
        result.put("dateTimeOriginal",
                detail == null ? null : detail.getString(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL));
        result.put("exposureTime",
                detail == null ? null : detail.getDescription(ExifSubIFDDirectory.TAG_EXPOSURE_TIME));
        result.put("fNumber", detail == null ? null : detail.getDescription(ExifSubIFDDirectory.TAG_FNUMBER));
        result.put("iso", detail == null ? null : detail.getInteger(ExifSubIFDDirectory.TAG_ISO_EQUIVALENT));
        result.put("focalLength", detail == null ? null : detail.getDescription(ExifSubIFDDirectory.TAG_FOCAL_LENGTH));
        result.put("lensModel", detail == null ? null : detail.getString(ExifSubIFDDirectory.TAG_LENS_MODEL));
        return result;
    }

    private static Map<String, Object> gps(Metadata metadata) {
        GpsDirectory directory = metadata.getFirstDirectoryOfType(GpsDirectory.class);
        if (directory == null) return null;
        GeoLocation location = directory.getGeoLocation();
        if (location == null || location.isZero()) return null;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("latitude", location.getLatitude());
        result.put("longitude", location.getLongitude());
        result.put("altitude", altitude(directory));
        Date timestamp = directory.getGpsDate();
        result.put("timestamp", timestamp == null ? null : timestamp.toInstant().toString());
        return result;
    }

    private static Double altitude(GpsDirectory directory) {
        Rational altitude = directory.getRational(GpsDirectory.TAG_ALTITUDE);
        if (altitude == null) return null;
        Integer reference = directory.getInteger(GpsDirectory.TAG_ALTITUDE_REF);
        double meters = altitude.doubleValue();
        return reference != null && reference == 1 ? -meters : meters;
    }

    static Map<String, Object> resize(Path source, Path target, int maxSide, String requestedFormat, String helper)
            throws IOException {
        HostHelperSupport.checkFileSize(helper, source, HostHelperLimits.MAX_INPUT_BYTES);
        String format = outputFormat(requestedFormat, target, helper);
        BufferedImage original = decode(source, helper);
        int width = original.getWidth();
        int height = original.getHeight();
        double scale = Math.min(1.0, (double) maxSide / Math.max(width, height));
        int newWidth = Math.max(1, (int) Math.round(width * scale));
        int newHeight = Math.max(1, (int) Math.round(height * scale));
        boolean opaque = format.equals("jpeg") || format.equals("bmp");
        BufferedImage resized = new BufferedImage(newWidth, newHeight,
                opaque ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = resized.createGraphics();
        try {
            if (opaque) {
                graphics.setColor(Color.WHITE);
                graphics.fillRect(0, 0, newWidth, newHeight);
            }
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.drawImage(original, 0, 0, newWidth, newHeight, null);
        } finally {
            graphics.dispose();
        }
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        if (!ImageIO.write(resized, format, buffer)) {
            throw HostHelperSupport.invalid(helper, "unsupported-format", "cannot write " + format);
        }
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        Files.write(target, buffer.toByteArray());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("path", target.toString());
        result.put("format", format);
        result.put("width", newWidth);
        result.put("height", newHeight);
        result.put("originalWidth", width);
        result.put("originalHeight", height);
        result.put("bytes", buffer.size());
        return result;
    }

    private static String outputFormat(String requested, Path target, String helper) {
        String candidate = requested;
        if (candidate == null || candidate.isBlank()) {
            String name = target.getFileName().toString();
            int dot = name.lastIndexOf('.');
            candidate = dot < 0 ? "" : name.substring(dot + 1);
        }
        String format = candidate.trim().toLowerCase(Locale.ROOT);
        if (format.equals("jpg")) format = "jpeg";
        if (!WRITABLE_FORMATS.contains(format)) {
            throw HostHelperSupport.invalid(helper, "unsupported-format",
                    "output format must be png, jpeg, gif or bmp (got '" + candidate + "')");
        }
        return format;
    }

    private static BufferedImage decode(Path source, String helper) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(source.toFile())) {
            Iterator<ImageReader> readers = input == null ? null : ImageIO.getImageReaders(input);
            if (readers == null || !readers.hasNext()) {
                throw HostHelperSupport.invalid(helper, "not-an-image", "unsupported or unreadable image");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels > HostHelperLimits.MAX_IMAGE_PIXELS) {
                    throw HostHelperSupport.invalid(helper, "too-many-pixels",
                            "image has " + pixels + " pixels, limit is " + HostHelperLimits.MAX_IMAGE_PIXELS);
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }
}
