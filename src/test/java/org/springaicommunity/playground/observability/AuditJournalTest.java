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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springaicommunity.playground.observability.McpRiskEventRingBuffer.RiskEvent;
import org.springaicommunity.playground.service.PersistenceExecutor;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AuditJournalTest {

    private record UnwritableEntry(String summary) {

        public String getDetail() {
            throw new IllegalStateException("cannot be read");
        }
    }

    private static final Instant DAY_ONE = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant DAY_TWO = Instant.parse("2026-12-02T10:00:00Z");

    private final PersistenceExecutor executor = new PersistenceExecutor();

    @TempDir
    Path home;

    @AfterEach
    void shutDown() {
        this.executor.flushAndShutdown();
    }

    private AuditJournal journalAt(Instant now, int retainDays) {
        return new AuditJournal(this.home.resolve(AuditJournal.DIRECTORY), this.executor, retainDays,
                Clock.fixed(now, ZoneOffset.UTC));
    }

    private void flush() throws Exception {
        this.executor.awaitCompletion(Duration.ofSeconds(5));
    }

    @Test
    void entriesAreReadBackNewestLastAcrossDaysUpToTheLimit() throws Exception {
        AuditJournal dayOne = journalAt(DAY_ONE, 30);
        dayOne.append(AuditJournal.RISK, new RiskEvent(1L, "MANAGEMENT", "warn", "first"));
        dayOne.append(AuditJournal.RISK, new RiskEvent(2L, "MANAGEMENT", "info", "second"));
        AuditJournal dayTwo = journalAt(DAY_TWO, 30);
        dayTwo.append(AuditJournal.RISK, new RiskEvent(3L, "POISONING", "warn", "third"));
        flush();

        assertThat(dayTwo.latest(AuditJournal.RISK, RiskEvent.class, 10)).extracting(RiskEvent::summary)
                .containsExactly("first", "second", "third");
        assertThat(dayTwo.latest(AuditJournal.RISK, RiskEvent.class, 2)).extracting(RiskEvent::summary)
                .containsExactly("second", "third");
        assertThat(dayTwo.latest(AuditJournal.MANAGEMENT, RiskEvent.class, 10)).isEmpty();
        assertThat(this.home.resolve("audit/2026-12-02/risk.jsonl")).isRegularFile();
    }

    @Test
    void aBrokenLineIsSkippedAndExpiredDaysAreRemoved() throws Exception {
        AuditJournal dayOne = journalAt(DAY_ONE, 30);
        dayOne.append(AuditJournal.RISK, new RiskEvent(1L, "MANAGEMENT", "warn", "kept"));
        flush();
        Files.writeString(this.home.resolve("audit/2026-12-01/risk.jsonl"), "{not json\n",
                StandardCharsets.UTF_8, StandardOpenOption.APPEND);

        assertThat(dayOne.latest(AuditJournal.RISK, RiskEvent.class, 10)).extracting(RiskEvent::summary)
                .containsExactly("kept");

        AuditJournal muchLater = journalAt(Instant.parse("2027-02-01T10:00:00Z"), 30);
        assertThat(muchLater.latest(AuditJournal.RISK, RiskEvent.class, 10)).isEmpty();
        muchLater.removeExpired();
        assertThat(this.home.resolve("audit/2026-12-01")).doesNotExist();
    }

    @Test
    void anOffJournalWritesAndReadsNothing() {
        AuditJournal off = AuditJournal.off();

        off.append(AuditJournal.RISK, new RiskEvent(1L, "MANAGEMENT", "warn", "lost"));

        assertThat(off.latest(AuditJournal.RISK, RiskEvent.class, 10)).isEmpty();
    }

    @Test
    void anEntryThatCannotBeWrittenAsJsonIsSkippedAndLaterEntriesStillLand() throws Exception {
        AuditJournal journal = journalAt(DAY_ONE, 30);

        journal.append(AuditJournal.RISK, new UnwritableEntry("lost"));
        journal.append(AuditJournal.RISK, new RiskEvent(1L, "MANAGEMENT", "warn", "kept"));
        flush();

        assertThat(journal.latest(AuditJournal.RISK, RiskEvent.class, 10)).extracting(RiskEvent::summary)
                .containsExactly("kept");
    }

    @Test
    void aJournalFolderThatCannotBeCreatedLosesTheEntryWithoutFailingTheCaller() throws Exception {
        Files.writeString(this.home.resolve(AuditJournal.DIRECTORY), "a file where the folder should be");
        AuditJournal journal = journalAt(DAY_ONE, 30);

        journal.append(AuditJournal.RISK, new RiskEvent(1L, "MANAGEMENT", "warn", "lost"));
        flush();
        journal.removeExpired();

        assertThat(journal.latest(AuditJournal.RISK, RiskEvent.class, 10)).isEmpty();
        assertThat(this.home.resolve(AuditJournal.DIRECTORY)).isRegularFile();
    }

    @Test
    void aDayFileThatIsNotTextIsSkippedAndTheOtherDaysAreStillRead() throws Exception {
        journalAt(DAY_ONE, 30).append(AuditJournal.RISK, new RiskEvent(1L, "MANAGEMENT", "warn", "day one"));
        flush();
        Path dayTwoFile = this.home.resolve("audit/2026-12-02/risk.jsonl");
        Files.createDirectories(dayTwoFile.getParent());
        Files.write(dayTwoFile, new byte[] {(byte) 0xC3, (byte) 0x28, '\n'});

        List<RiskEvent> read = journalAt(DAY_TWO, 30).latest(AuditJournal.RISK, RiskEvent.class, 10);

        assertThat(read).extracting(RiskEvent::summary).containsExactly("day one");
    }

    @Test
    void foldersThatAreNotDaysAreNeitherReadNorRemoved() throws Exception {
        Path stray = this.home.resolve("audit/notes");
        Files.createDirectories(stray);
        Files.writeString(stray.resolve("risk.jsonl"), "{\"epochMs\":1,\"type\":\"X\",\"severity\":\"warn\","
                + "\"summary\":\"stray\"}\n");
        AuditJournal muchLater = journalAt(Instant.parse("2027-02-01T10:00:00Z"), 30);

        muchLater.removeExpired();

        assertThat(muchLater.latest(AuditJournal.RISK, RiskEvent.class, 10)).isEmpty();
        assertThat(stray.resolve("risk.jsonl")).isRegularFile();
    }

    @Test
    void aNonPositiveLimitReadsNothingAndANonPositiveRetentionKeepsToday() throws Exception {
        AuditJournal journal = journalAt(DAY_ONE, 0);
        journal.append(AuditJournal.RISK, new RiskEvent(1L, "MANAGEMENT", "warn", "today"));
        flush();
        journal.removeExpired();

        assertThat(journal.latest(AuditJournal.RISK, RiskEvent.class, 0)).isEmpty();
        assertThat(journal.latest(AuditJournal.RISK, RiskEvent.class, 1)).extracting(RiskEvent::summary)
                .containsExactly("today");
    }
}
