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

import java.time.Duration;

public final class HostHelperLimits {

    public static final Duration CALL_TIMEOUT = Duration.ofSeconds(20);
    public static final Duration REGEX_MATCH_TIMEOUT = Duration.ofSeconds(5);

    public static final long MAX_INPUT_BYTES = 32L * 1024 * 1024;
    public static final long MAX_HASH_BYTES = 2L * 1024 * 1024 * 1024;

    public static final int MAX_VALUE_DEPTH = 64;
    public static final int MAX_VALUE_NODES = 200_000;
    public static final int MAX_DOCUMENT_NODES = 2_000_000;

    public static final int DEFAULT_TEXT_CHARS = 20_000;
    public static final int MAX_TEXT_CHARS = 200_000;
    public static final int MAX_TEXT_OFFSET = 5_000_000;

    public static final int MAX_PDF_PAGES_PER_CALL = 50;

    public static final int DEFAULT_SPREADSHEET_ROWS = 100;
    public static final int MAX_SPREADSHEET_ROWS = 5_000;
    public static final int MAX_SPREADSHEET_COLUMNS = 512;
    public static final int MAX_WRITE_CELLS = 200_000;
    public static final int MAX_WRITE_SHEETS = 50;
    public static final int MAX_DOCX_BLOCKS = 5_000;

    public static final long MAX_IMAGE_PIXELS = 40_000_000L;
    public static final int MAX_RESIZE_SIDE = 8_192;

    public static final int MAX_ARCHIVE_ENTRIES = 10_000;
    public static final long MAX_ARCHIVE_BYTES = 512L * 1024 * 1024;
    public static final long MAX_EXTRACTED_BYTES = 512L * 1024 * 1024;
    public static final long MAX_COMPRESSION_RATIO = 100;

    private HostHelperLimits() {}
}
