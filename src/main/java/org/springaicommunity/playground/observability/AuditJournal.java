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
package org.springaicommunity.playground.observability;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.service.PersistenceExecutor;
import org.springaicommunity.playground.service.PersistenceServiceInterface;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.lang.Nullable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.stream.Stream;

@Component
public class AuditJournal {

    public static final String DIRECTORY = "audit";
    public static final String MANAGEMENT = "management";
    public static final String RISK = "risk";

    private static final Logger logger = LoggerFactory.getLogger(AuditJournal.class);
    private static final ObjectMapper MAPPER = PersistenceServiceInterface.OBJECT_MAPPER;
    private static final String SUFFIX = ".jsonl";

    @Nullable
    private final Path baseDir;
    @Nullable
    private final PersistenceExecutor executor;
    private final int retainDays;
    private final Clock clock;

    @Autowired
    public AuditJournal(Path springAiPlaygroundHomeDir, PersistenceExecutor executor, ObservabilityProperties props) {
        this(props.isPersist() ? springAiPlaygroundHomeDir.resolve(DIRECTORY) : null, executor,
                props.getRetainDays(), Clock.systemDefaultZone());
    }

    AuditJournal(@Nullable Path baseDir, @Nullable PersistenceExecutor executor, int retainDays, Clock clock) {
        this.baseDir = baseDir;
        this.executor = executor;
        this.retainDays = Math.max(1, retainDays);
        this.clock = clock;
    }

    public static AuditJournal off() {
        return new AuditJournal(null, null, 1, Clock.systemDefaultZone());
    }

    public void append(String stream, Object entry) {
        if (this.baseDir == null || this.executor == null) return;
        String line;
        try {
            line = MAPPER.writeValueAsString(entry);
        } catch (JacksonException e) {
            logger.warn("audit.journal.skip stream={} error={}", stream, e.getMessage());
            return;
        }
        Path file = this.baseDir.resolve(LocalDate.now(this.clock).toString()).resolve(stream + SUFFIX);
        this.executor.submit(() -> write(file, line));
    }

    public <T> List<T> latest(String stream, Class<T> type, int limit) {
        if (this.baseDir == null || limit <= 0 || !Files.isDirectory(this.baseDir)) return List.of();
        Deque<T> newestLast = new ArrayDeque<>();
        for (Path dayDir : retainedDaysNewestFirst()) {
            Path file = dayDir.resolve(stream + SUFFIX);
            if (!Files.isRegularFile(file)) continue;
            List<T> dayEntries = read(file, type);
            for (int index = dayEntries.size() - 1; index >= 0 && newestLast.size() < limit; index--) {
                newestLast.addFirst(dayEntries.get(index));
            }
            if (newestLast.size() >= limit) break;
        }
        return List.copyOf(newestLast);
    }

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 10 4 * * *")
    public void removeExpired() {
        if (this.baseDir == null || !Files.isDirectory(this.baseDir)) return;
        LocalDate cutoff = cutoff();
        try (Stream<Path> dirs = Files.list(this.baseDir)) {
            dirs.filter(Files::isDirectory).filter(dir -> {
                LocalDate day = dayOf(dir);
                return day != null && day.isBefore(cutoff);
            }).forEach(AuditJournal::deleteDay);
        } catch (IOException e) {
            logger.warn("audit.journal.cleanup failed dir={} error={}", this.baseDir, e.getMessage());
        }
    }

    private LocalDate cutoff() {
        return LocalDate.now(this.clock).minusDays(this.retainDays);
    }

    private List<Path> retainedDaysNewestFirst() {
        LocalDate cutoff = cutoff();
        try (Stream<Path> dirs = Files.list(this.baseDir)) {
            return dirs.filter(Files::isDirectory).filter(dir -> {
                LocalDate day = dayOf(dir);
                return day != null && !day.isBefore(cutoff);
            }).sorted(Comparator.comparing(AuditJournal::dayOf).reversed()).toList();
        } catch (IOException e) {
            logger.warn("audit.journal.list failed dir={} error={}", this.baseDir, e.getMessage());
            return List.of();
        }
    }

    private static <T> List<T> read(Path file, Class<T> type) {
        List<T> entries = new ArrayList<>();
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            logger.warn("audit.journal.read failed file={} error={}", file, e.getMessage());
            return entries;
        }
        for (String line : lines) {
            if (line.isBlank()) continue;
            try {
                entries.add(MAPPER.readValue(line, type));
            } catch (JacksonException e) {
                logger.warn("audit.journal.read skipped file={} error={}", file, e.getMessage());
            }
        }
        return entries;
    }

    private static void write(Path file, String line) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, line + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException e) {
            logger.warn("audit.journal.write failed file={} error={}", file, e.getMessage());
        }
    }

    @Nullable
    private static LocalDate dayOf(Path dir) {
        try {
            return LocalDate.parse(dir.getFileName().toString());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static void deleteDay(Path dir) {
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    logger.warn("audit.journal.cleanup failed path={}", path);
                }
            });
        } catch (IOException e) {
            logger.warn("audit.journal.cleanup failed dir={}", dir);
        }
    }
}
