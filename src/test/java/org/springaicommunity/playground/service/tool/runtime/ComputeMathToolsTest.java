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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class ComputeMathToolsTest extends ToolMapResultTestSupport {

    private static final Pattern UUID_V7 = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$");
    private static final Pattern UUID_V4 = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$");

    @Nested
    class DescribeCron {

        @Test
        void describesWeekdayBusinessHours() {
            assertThat(ok("describeCron", args("expression", "*/15 9-17 * * MON-FRI")).get("description"))
                    .isEqualTo("Every 15 minutes, between 09:00 and 17:59, Monday through Friday");
        }

        @Test
        void describesListsAndMacros() {
            assertThat(ok("describeCron", args("expression", "30 2 1,15 * *")).get("description"))
                    .isEqualTo("At 02:30, on day 1 and 15 of the month");
            Map<String, Object> daily = ok("describeCron", args("expression", "@daily"));
            assertThat(daily.get("normalized")).isEqualTo("0 0 * * *");
            assertThat(daily.get("description")).isEqualTo("At 00:00");
            assertThat(ok("describeCron", args("expression", "0 8,12,18 * 1-3 *")).get("description"))
                    .isEqualTo("At 08:00, 12:00 and 18:00, January through March");
            assertThat(ok("describeCron", args("expression", "0 0 * * 7")).get("description"))
                    .isEqualTo("At 00:00, only on Sunday");
        }

        @Test
        void aRangeEndingOnSundayAsSevenKeepsSunday() {
            assertThat(ok("describeCron", args("expression", "0 9 * * 5-7")).get("description"))
                    .isEqualTo("At 09:00, Friday through Sunday");
            assertThat(ok("describeCron", args("expression", "0 9 * * 1-7")).get("description"))
                    .isEqualTo("At 09:00, Monday through Sunday");
            assertThat(ok("describeCron", args("expression", "0 9 * * FRI-SUN")).get("description"))
                    .isEqualTo("At 09:00, Friday through Sunday");
            assertThat(ok("describeCron", args("expression", "0 9 * * 0-7")).get("description"))
                    .isEqualTo("At 09:00, Sunday through Saturday");
            assertThat(fail("describeCron", args("expression", "0 9 * * 5-0"))).contains("runs backwards");
        }

        @Test
        void rejectsBadExpressions() {
            assertThat(fail("describeCron", args("expression", "0 9 * *"))).contains("expected 5 cron fields");
            assertThat(fail("describeCron", args("expression", "61 * * * *"))).contains("outside 0-59");
            assertThat(fail("describeCron", args("expression", "0 0 * * 5L"))).contains("invalid dayOfWeek value");
        }
    }

    @Nested
    class BusinessDays {

        @Test
        void countsAndAddsAroundHolidays() {
            Map<String, Object> result = ok("businessDays", args("startDate", "2026-12-21", "endDate", "2026-12-31",
                    "addDays", 5, "holidays", List.of("2026-12-25")));
            assertThat(number(result.get("businessDays"))).isEqualTo(8);
            assertThat(number(result.get("calendarDays"))).isEqualTo(11);
            assertThat(number(result.get("weekendDaysSkipped"))).isEqualTo(2);
            assertThat(number(result.get("holidaysSkipped"))).isEqualTo(1);
            assertThat(result.get("resultDate")).isEqualTo("2026-12-29");
            assertThat(list(result, "holidaysPassed")).containsExactly("2026-12-25");
        }

        @Test
        void supportsCustomWeekendsHolidayObjectsAndNegativeSteps() {
            Map<String, Object> result = ok("businessDays", args("startDate", "2026-12-21", "addDays", -3,
                    "weekendDays", List.of(5, 6), "holidays", List.of(Map.of("date", "2026-12-17"))));
            assertThat(result.get("resultDate")).isEqualTo("2026-12-15");
        }

        @Test
        void rejectsImpossibleDates() {
            assertThat(fail("businessDays", args("startDate", "2026-02-30", "addDays", 1))).contains("not a real date");
            assertThat(fail("businessDays", args("startDate", "2026-02-01"))).contains("provide endDate, addDays");
        }
    }

    @Nested
    class FindMeetingTime {

        @Test
        void findsLondonNewYorkOverlap() {
            Map<String, Object> result = ok("findMeetingTime", args("date", "2026-11-16",
                    "zones", List.of("Europe/London", "America/New_York")));
            List<Object> slots = list(result, "slots");
            assertThat(slots).hasSize(1);
            Map<String, Object> slot = element(slots, 0);
            assertThat(slot.get("startUtc")).isEqualTo("2026-11-16T14:00:00.000Z");
            assertThat(slot.get("endUtc")).isEqualTo("2026-11-16T17:00:00.000Z");
            assertThat(number(slot.get("minutes"))).isEqualTo(180);
            assertThat(child(slot, "local")).containsEntry("America/New_York", "2026-11-16 09:00 - 12:00");
        }

        @Test
        void honoursPerZoneHoursAcrossTheDateLine() {
            Map<String, Object> result = ok("findMeetingTime", args("date", "2026-11-16", "durationMinutes", 60,
                    "zones", List.of("Asia/Seoul",
                            Map.of("timeZone", "America/Los_Angeles", "start", "07:00", "end", "19:00"))));
            Map<String, Object> slot = element(list(result, "slots"), 0);
            assertThat(child(slot, "local")).containsEntry("Asia/Seoul", "2026-11-16 09:00 - 12:00")
                    .containsEntry("America/Los_Angeles", "2026-11-15 16:00 - 19:00");
        }

        @Test
        void reportsNoOverlapAndRejectsUnknownZones() {
            Map<String, Object> result = ok("findMeetingTime", args("date", "2026-11-16",
                    "zones", List.of("Asia/Seoul", "America/New_York")));
            assertThat(result.get("found")).isEqualTo(false);
            assertThat(fail("findMeetingTime", args("date", "2026-11-16", "zones", List.of("Mars/Base"))))
                    .contains("unknown IANA time zone");
        }
    }

    @Nested
    class ParseDuration {

        @Test
        void parsesIsoDurations() {
            Map<String, Object> result = ok("parseDuration", args("value", "P1DT2H30M"));
            assertThat(number(result.get("totalSeconds"))).isEqualTo(95400);
            assertThat(number(result.get("totalHours"))).isEqualTo(26.5);
            assertThat(result.get("human")).isEqualTo("1 day 2 hours 30 minutes");
            assertThat(result.get("approximate")).isEqualTo(false);
        }

        @Test
        void formatsSecondsAndHandlesCalendarUnits() {
            assertThat(ok("parseDuration", args("value", "90061.25")).get("duration")).isEqualTo("P1DT1H1M1.25S");
            Map<String, Object> approximate = ok("parseDuration", args("value", "P1Y2M"));
            assertThat(approximate.get("approximate")).isEqualTo(true);
            assertThat(number(approximate.get("totalSeconds"))).isEqualTo(36_720_000);
            Map<String, Object> exact = ok("parseDuration", args("value", "P1M", "referenceDate", "2026-02-01"));
            assertThat(number(exact.get("totalSeconds"))).isEqualTo(28 * 86_400);
            assertThat(number(ok("parseDuration", args("value", "-PT90M")).get("totalSeconds"))).isEqualTo(-5400);
        }

        @Test
        void addsCalendarMonthsWithoutRunningPastTheMonthEnd() {
            assertThat(number(ok("parseDuration", args("value", "P1M", "referenceDate", "2026-01-31"))
                    .get("totalSeconds"))).isEqualTo(28 * 86_400);
            assertThat(number(ok("parseDuration", args("value", "P3M", "referenceDate", "2025-11-30"))
                    .get("totalSeconds"))).isEqualTo(90 * 86_400);
            assertThat(number(ok("parseDuration", args("value", "-P1M", "referenceDate", "2026-03-31"))
                    .get("totalSeconds"))).isEqualTo(-31 * 86_400);
        }

        @Test
        void rejectsMalformedDurations() {
            assertThat(fail("parseDuration", args("value", "P1H"))).contains("not an ISO 8601 duration");
            assertThat(fail("parseDuration", args("value", "PT"))).contains("not an ISO 8601 duration");
        }
    }

    @Nested
    class RelativeTime {

        @Test
        void describesPastAndFuture() {
            Map<String, Object> past = ok("relativeTime",
                    args("time", "2026-01-15T09:00:00Z", "now", "2026-01-15T12:00:00Z"));
            assertThat(past.get("text")).isEqualTo("3 hours ago");
            assertThat(past.get("direction")).isEqualTo("past");
            assertThat(number(past.get("diffSeconds"))).isEqualTo(-10800);
            assertThat(ok("relativeTime", args("time", "2026-01-17T12:00:00Z", "now", "2026-01-15T12:00:00Z"))
                    .get("text")).isEqualTo("in 2 days");
            assertThat(ok("relativeTime", args("time", "2026-01-14T12:00:00Z", "now", "2026-01-15T12:00:00Z",
                    "numeric", "auto")).get("text")).isEqualTo("yesterday");
        }

        @Test
        void rejectsInvalidTimes() {
            assertThat(fail("relativeTime", args("time", "nope"))).contains("not a valid ISO 8601");
            assertThat(fail("relativeTime", args("time", "2026-01-15T09:00:00Z", "numeric", "sometimes")))
                    .contains("numeric must be");
        }
    }

    @Nested
    class ConvertUnits {

        private double convert(Object value, String from, String to) {
            return number(ok("convertUnits", args("value", value, "from", from, "to", to)).get("result"));
        }

        @Test
        void convertsAcrossCategories() {
            assertThat(convert(100, "km/h", "mph")).isEqualTo(62.1371192237);
            assertThat(convert(98.6, "F", "C")).isEqualTo(37.0);
            assertThat(convert(1, "GiB", "MB")).isEqualTo(1073.741824);
            assertThat(convert(1, "atm", "psi")).isEqualTo(14.6959487755);
            assertThat(convert(1, "kWh", "kcal")).isEqualTo(860.420650096);
            assertThat(convert(33, "pyeong", "m2")).isEqualTo(109.090909091);
            assertThat(convert(1, "gallon", "l")).isEqualTo(3.785411784);
            assertThat(convert(2.5, "hours", "min")).isEqualTo(150.0);
        }

        @Test
        void rejectsMismatchesAmbiguityAndAbsoluteZero() {
            assertThat(fail("convertUnits", args("value", 5, "from", "kg", "to", "m"))).contains("cannot convert mass");
            assertThat(fail("convertUnits", args("value", 1, "from", "mb", "to", "MB"))).contains("ambiguous");
            assertThat(fail("convertUnits", args("value", -300, "from", "C", "to", "K"))).contains("absolute zero");
            assertThat(fail("convertUnits", args("value", 1, "from", "furlong", "to", "m"))).contains("unknown from unit");
        }
    }

    @Nested
    class CalculateLoan {

        @Test
        void matchesTheStandardAnnuityFormula() {
            Map<String, Object> result = ok("calculateLoan", args("principal", 100_000, "annualRatePercent", 6,
                    "months", 360, "includeSchedule", false));
            assertThat(number(result.get("monthlyPayment"))).isEqualTo(599.55);
            assertThat(number(result.get("totalInterest"))).isEqualTo(115_838.19);
            assertThat(result).doesNotContainKey("schedule");
        }

        @Test
        void buildsEqualPrincipalSchedule() {
            Map<String, Object> result = ok("calculateLoan", args("principal", 1_200_000, "annualRatePercent", 6,
                    "months", 12, "method", "equal-principal", "decimals", 0));
            assertThat(number(result.get("firstPayment"))).isEqualTo(106_000);
            assertThat(number(result.get("lastPayment"))).isEqualTo(100_500);
            assertThat(number(result.get("totalInterest"))).isEqualTo(39_000);
            List<Object> schedule = list(result, "schedule");
            assertThat(schedule).hasSize(12);
            assertThat(number(element(schedule, 0).get("interest"))).isEqualTo(6000);
            assertThat(number(element(schedule, 11).get("balance"))).isEqualTo(0);
        }

        @Test
        void theLastPaymentAbsorbsRoundingInBothMethods() {
            for (String method : List.of("equal-principal", "equal-installment")) {
                Map<String, Object> result = ok("calculateLoan", args("principal", 1_000_000, "annualRatePercent", 5,
                        "months", 12, "method", method, "decimals", 0));
                List<Object> schedule = list(result, "schedule");
                double repaid = 0;
                for (int row = 0; row < schedule.size(); row++) {
                    repaid += number(element(schedule, row).get("principal"));
                }
                assertThat(repaid).as(method).isEqualTo(1_000_000);
                assertThat(number(result.get("lastPayment"))).as(method)
                        .isEqualTo(number(element(schedule, 11).get("payment")));
            }
        }

        @Test
        void rejectsInvalidTerms() {
            assertThat(fail("calculateLoan", args("principal", -1, "annualRatePercent", 5, "months", 12)))
                    .contains("principal");
            assertThat(fail("calculateLoan", args("principal", 1000, "annualRatePercent", 5, "months", 0)))
                    .contains("months");
            assertThat(fail("calculateLoan", args("principal", 1000, "annualRatePercent", 5, "months", 12,
                    "method", "balloon"))).contains("method must be one of");
        }
    }

    @Nested
    class CompoundInterest {

        @Test
        void matchesTextbookValues() {
            assertThat(number(ok("compoundInterest", args("principal", 1000, "annualRatePercent", 5, "years", 10,
                    "compoundsPerYear", 1)).get("futureValue"))).isEqualTo(1628.89);
            assertThat(number(ok("compoundInterest", args("principal", 10_000, "annualRatePercent", 5, "years", 10))
                    .get("futureValue"))).isEqualTo(16_470.09);
            assertThat(number(ok("compoundInterest", args("principal", 1000, "annualRatePercent", 5, "years", 1,
                    "compoundsPerYear", 0)).get("futureValue"))).isEqualTo(1051.27);
        }

        @Test
        void addsOrdinaryAndDueContributions() {
            Map<String, Object> ordinary = ok("compoundInterest",
                    args("annualRatePercent", 6, "years", 1, "contribution", 100));
            assertThat(number(ordinary.get("futureValue"))).isEqualTo(1233.56);
            assertThat(number(ordinary.get("totalContributed"))).isEqualTo(1200);
            Map<String, Object> due = ok("compoundInterest", args("annualRatePercent", 6, "years", 1,
                    "contribution", 100, "contributionTiming", "begin"));
            assertThat(number(due.get("futureValue"))).isEqualTo(1239.72);
        }

        @Test
        void countsEveryContributionMadeAtTheStartOfAPeriod() {
            Map<String, Object> partial = ok("compoundInterest", args("annualRatePercent", 5, "years", 2.5,
                    "compoundsPerYear", 1, "contribution", 1000, "contributionTiming", "begin"));
            assertThat(number(partial.get("totalContributed"))).isEqualTo(3000);
            assertThat(number(partial.get("futureValue"))).isEqualTo(3230.35);
            Map<String, Object> firstHalf = ok("compoundInterest", args("annualRatePercent", 5, "years", 0.5,
                    "compoundsPerYear", 1, "contribution", 1000, "contributionTiming", "begin"));
            assertThat(number(firstHalf.get("totalContributed"))).isEqualTo(1000);
            assertThat(number(firstHalf.get("futureValue"))).isEqualTo(1024.7);
        }

        @Test
        void rejectsEmptyInvestment() {
            assertThat(fail("compoundInterest", args("annualRatePercent", 5, "years", 10))).contains("provide a principal");
            assertThat(fail("compoundInterest", args("principal", 100, "annualRatePercent", 5, "years", 0)))
                    .contains("years");
        }
    }

    @Nested
    class HistogramBins {

        @Test
        void binsByCount() {
            Map<String, Object> result = ok("histogramBins",
                    args("numbers", List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), "bins", 5));
            assertThat(list(result, "edges")).extracting(ComputeMathToolsTest::number)
                    .containsExactly(1.0, 2.8, 4.6, 6.4, 8.2, 10.0);
            assertThat(list(result, "counts")).extracting(ComputeMathToolsTest::number)
                    .containsExactly(2.0, 2.0, 2.0, 2.0, 2.0);
        }

        @Test
        void binsByWidthWithExplicitRange() {
            Map<String, Object> result = ok("histogramBins", args("numbers", List.of(0.1, 0.2, 0.3, 0.7, 1.0, 5),
                    "binWidth", 0.1, "min", 0, "max", 1));
            assertThat(list(result, "counts")).extracting(ComputeMathToolsTest::number)
                    .containsExactly(0.0, 1.0, 1.0, 1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 1.0);
            assertThat(number(result.get("outsideRange"))).isEqualTo(1);
        }

        @Test
        void countsValuesPastAnExplicitMaxAsOutside() {
            Map<String, Object> result = ok("histogramBins", args("numbers", List.of(1, 5, 11), "binWidth", 3,
                    "min", 0, "max", 10));
            assertThat(number(result.get("outsideRange"))).isEqualTo(1);
            assertThat(number(result.get("max"))).isEqualTo(10);
            assertThat(list(result, "edges")).extracting(ComputeMathToolsTest::number)
                    .containsExactly(0.0, 3.0, 6.0, 9.0, 10.0);
            assertThat(list(result, "counts")).extracting(ComputeMathToolsTest::number)
                    .containsExactly(1.0, 1.0, 0.0, 0.0);
        }

        @Test
        void rejectsNonNumbers() {
            assertThat(fail("histogramBins", args("numbers", List.of(1, "x")))).contains("non-numeric value");
            assertThat(fail("histogramBins", args("numbers", List.of()))).contains("must not be empty");
        }
    }

    @Nested
    class MovingAverage {

        @Test
        void computesSimpleAndWeighted() {
            Map<String, Object> simple = ok("movingAverage", args("numbers", List.of(1, 2, 3, 4, 5, 6), "windowSize", 3));
            assertThat(list(simple, "values")).containsExactly(null, null, 2, 3, 4, 5);
            Map<String, Object> weighted = ok("movingAverage", args("numbers", List.of(1, 2, 3, 4), "windowSize", 3,
                    "type", "weighted"));
            assertThat(number(weighted.get("last"))).isEqualTo(3.33333333333);
        }

        @Test
        void exponentialMatchesTheSeededReference() {
            Map<String, Object> result = ok("movingAverage", args("numbers", List.of(22.27, 22.19, 22.08, 22.17, 22.18,
                    22.13, 22.23, 22.43, 22.24, 22.29, 22.15, 22.39), "windowSize", 10, "type", "exponential"));
            List<Object> values = list(result, "values");
            assertThat(number(values.get(9))).isEqualTo(22.221);
            assertThat(number(values.get(10))).isEqualTo(22.2080909091);
            assertThat(number(values.get(11))).isEqualTo(22.2411652893);
        }

        @Test
        void rejectsOversizedWindow() {
            assertThat(fail("movingAverage", args("numbers", List.of(1, 2), "windowSize", 3))).contains("larger than");
            assertThat(fail("movingAverage", args("numbers", List.of(1, 2), "windowSize", 1, "type", "median")))
                    .contains("type must be one of");
        }
    }

    @Nested
    class ConvertNumberBase {

        @Test
        void convertsLargeValuesExactly() {
            Map<String, Object> result = ok("convertNumberBase", args("value", "0xFFFF_FFFF_FFFF_FFFF", "toBase", 36));
            assertThat(number(result.get("fromBase"))).isEqualTo(16);
            assertThat(result.get("result")).isEqualTo("3w5e11264sgsf");
            assertThat(result.get("decimal")).isEqualTo("18446744073709551615");
            assertThat(result.get("isSafeInteger")).isEqualTo(false);
            assertThat(ok("convertNumberBase", args("value", "255", "fromBase", 10, "toBase", 16)).get("result"))
                    .isEqualTo("ff");
            assertThat(ok("convertNumberBase", args("value", "zz", "fromBase", 36, "toBase", 10)).get("result"))
                    .isEqualTo("1295");
            assertThat(ok("convertNumberBase", args("value", "-10", "toBase", 2)).get("result")).isEqualTo("-1010");
        }

        @Test
        void rejectsDigitsOutsideTheBase() {
            assertThat(fail("convertNumberBase", args("value", "129", "fromBase", 8)))
                    .contains("digit '9' is not valid in base 8");
            assertThat(fail("convertNumberBase", args("value", "1", "toBase", 37))).contains("toBase must be");
        }
    }

    @Nested
    class ColorConvert {

        @Test
        void computesWcagContrast() {
            Map<String, Object> contrast = child(ok("colorConvert", args("color", "#777777", "background", "#ffffff")),
                    "contrast");
            assertThat(number(contrast.get("ratio"))).isEqualTo(4.47);
            assertThat(child(contrast, "AA")).containsEntry("normalText", false).containsEntry("largeText", true);
            assertThat(child(contrast, "AAA")).containsEntry("normalText", false);
            Map<String, Object> blackOnWhite = child(ok("colorConvert", args("color", "black", "background", "white")),
                    "contrast");
            assertThat(number(blackOnWhite.get("ratio"))).isEqualTo(21);
        }

        @Test
        void convertsBetweenNotations() {
            Map<String, Object> result = ok("colorConvert", args("color", "hsl(210, 50%, 40%)"));
            assertThat(result.get("hex")).isEqualTo("#336699");
            assertThat(result.get("rgbString")).isEqualTo("rgb(51, 102, 153)");
            assertThat(result).doesNotContainKey("contrast");
            assertThat(ok("colorConvert", args("color", "rgb(51 102 153)")).get("hslString"))
                    .isEqualTo("hsl(210, 50%, 40%)");
        }

        @Test
        void rejectsUnknownColors() {
            assertThat(fail("colorConvert", args("color", "#12"))).contains("unsupported color");
            assertThat(fail("colorConvert", args("color", "rgb(300, 0, 0)"))).contains("out of range");
        }
    }

    @Nested
    class CidrCalc {

        @Test
        void calculatesIpv4Networks() {
            Map<String, Object> result = ok("cidrCalc", args("cidr", "192.168.1.0/24", "contains", "192.168.1.42"));
            assertThat(result).containsEntry("network", "192.168.1.0").containsEntry("broadcast", "192.168.1.255")
                    .containsEntry("netmask", "255.255.255.0").containsEntry("firstHost", "192.168.1.1")
                    .containsEntry("lastHost", "192.168.1.254").containsEntry("usableHosts", "254");
            assertThat(child(result, "contains")).containsEntry("inRange", true);
            Map<String, Object> pointToPoint = ok("cidrCalc", args("cidr", "10.0.0.5/31"));
            assertThat(pointToPoint).containsEntry("network", "10.0.0.4").containsEntry("usableHosts", "2")
                    .containsEntry("inputIsNetworkAddress", false);
            assertThat(pointToPoint.get("broadcast")).isNull();
        }

        @Test
        void calculatesIpv6Networks() {
            Map<String, Object> result = ok("cidrCalc", args("cidr", "2001:0db8:0000:0000:0001:0000:0000:0001/64",
                    "contains", "2001:db8::ffff"));
            assertThat(result).containsEntry("network", "2001:db8::")
                    .containsEntry("lastAddress", "2001:db8::ffff:ffff:ffff:ffff")
                    .containsEntry("totalAddresses", "18446744073709551616");
            assertThat(child(result, "contains")).containsEntry("inRange", true);
            assertThat(child(ok("cidrCalc", args("cidr", "2001:db8::/32", "contains", "10.0.0.1")), "contains"))
                    .containsEntry("inRange", false);
        }

        @Test
        void rejectsInvalidInput() {
            assertThat(fail("cidrCalc", args("cidr", "256.1.1.1/24"))).contains("not a valid IPv4 or IPv6");
            assertThat(fail("cidrCalc", args("cidr", "1.2.3.4/33"))).contains("prefix length must be 0..32");
            assertThat(fail("cidrCalc", args("cidr", "1::2::3/64"))).contains("not a valid IPv4 or IPv6");
        }
    }

    @Nested
    class ValidateChecksum {

        @Test
        void acceptsPublishedValidExamples() {
            assertThat(ok("validateChecksum", args("value", "79927398713")))
                    .containsEntry("type", "luhn").containsEntry("valid", true);
            Map<String, Object> iban = ok("validateChecksum", args("value", "GB82 WEST 1234 5698 7654 32"));
            assertThat(iban).containsEntry("type", "iban").containsEntry("valid", true);
            assertThat(child(iban, "details")).containsEntry("country", "GB");
            assertThat(ok("validateChecksum", args("value", "DE89370400440532013000"))).containsEntry("valid", true);
            assertThat(ok("validateChecksum", args("value", "0-306-40615-2")))
                    .containsEntry("type", "isbn10").containsEntry("valid", true);
            assertThat(ok("validateChecksum", args("value", "978-0-306-40615-7")))
                    .containsEntry("type", "isbn13").containsEntry("valid", true);
            assertThat(ok("validateChecksum", args("value", "4006381333931")))
                    .containsEntry("type", "ean13").containsEntry("valid", true);
        }

        @Test
        void reportsWhyAValueFails() {
            assertThat(ok("validateChecksum", args("value", "79927398710", "type", "luhn")))
                    .containsEntry("valid", false).containsEntry("reason", "Luhn checksum does not match");
            assertThat(ok("validateChecksum", args("value", "GB82 WEST 1234 5698 7654 33")))
                    .containsEntry("reason", "IBAN mod-97 check failed");
            assertThat(ok("validateChecksum", args("value", "4006381333932", "type", "ean13")))
                    .containsEntry("reason", "EAN-13 check digit should be 1");
            assertThat(ok("validateChecksum", args("value", "GB82WEST1234569876543")))
                    .containsEntry("reason", "GB IBANs have 22 characters, got 21");
            assertThat(fail("validateChecksum", args("value", "abc"))).contains("could not detect");
        }
    }

    @Nested
    class GeoDistance {

        @Test
        void measuresSeoulToBusan() {
            Map<String, Object> result = ok("geoDistance",
                    args("lat1", 37.5665, "lon1", 126.978, "lat2", 35.1796, "lon2", 129.0756));
            assertThat(number(result.get("distanceKm"))).isEqualTo(325.112);
            assertThat(number(result.get("initialBearing"))).isEqualTo(144.09);
            assertThat(result.get("compassDirection")).isEqualTo("SE");
            assertThat(number(child(result, "midpoint").get("lat"))).isEqualTo(36.377633);
        }

        @Test
        void convertsUnitsAndCrossesTheAntimeridian() {
            Map<String, Object> london = ok("geoDistance", args("lat1", 51.5074, "lon1", -0.1278, "lat2", 40.7128,
                    "lon2", -74.006, "unit", "mi"));
            assertThat(number(london.get("distance"))).isEqualTo(3461.18);
            Map<String, Object> dateLine = ok("geoDistance", args("lat1", 0, "lon1", 179, "lat2", 0, "lon2", -179));
            assertThat(number(dateLine.get("distanceKm"))).isEqualTo(222.39);
            assertThat(number(dateLine.get("initialBearing"))).isEqualTo(90);
        }

        @Test
        void measuresPointsOnOppositeSidesOfTheEarth() {
            Map<String, Object> opposite = ok("geoDistance",
                    args("lat1", 37.5665, "lon1", 126.978, "lat2", -37.5665, "lon2", -53.022));
            assertThat(number(opposite.get("distanceKm"))).isEqualTo(20015.114);
            Map<String, Object> poles = ok("geoDistance", args("lat1", 90, "lon1", 0, "lat2", -90, "lon2", 0));
            assertThat(number(poles.get("distanceKm"))).isEqualTo(20015.114);
        }

        @Test
        void rejectsOutOfRangeCoordinates() {
            assertThat(fail("geoDistance", args("lat1", 91, "lon1", 0, "lat2", 0, "lon2", 0))).contains("lat1 must be");
            assertThat(fail("geoDistance", args("lat1", 0, "lon1", 0, "lat2", 0, "lon2", 0, "unit", "league")))
                    .contains("unit must be");
        }
    }

    @Nested
    class GenerateId {

        @Test
        void uuidV5MatchesKnownNamespaceVectors() {
            assertThat(list(ok("generateId", args("type", "uuidv5", "namespace", "dns", "name", "www.example.com")),
                    "ids")).containsExactly("2ed6657d-e927-568b-95e1-2665a8aea6a2");
            assertThat(list(ok("generateId", args("type", "uuidv5", "namespace", "url", "name", "https://example.com/")),
                    "ids")).containsExactly("dd2c1780-811a-5296-81c5-178a0ef488bc");
        }

        @Test
        void uuidV7CarriesTheTimestampAndVersionBits() {
            List<Object> ids = list(ok("generateId",
                    args("type", "uuidv7", "count", 5, "timestamp", "2026-01-15T12:00:00Z")), "ids");
            assertThat(ids).hasSize(5).allSatisfy(id -> assertThat((String) id).matches(UUID_V7)
                    .startsWith("019bc186-de00-7"));
            assertThat(new HashSet<>(ids)).hasSize(5);
        }

        @Test
        void ulidEncodesTimeInCrockfordBase32() {
            List<Object> ids = list(ok("generateId",
                    args("type", "ulid", "count", 2, "timestamp", "2016-07-30T23:54:10.259Z")), "ids");
            assertThat(ids).allSatisfy(id -> assertThat((String) id).hasSize(26).startsWith("01ARZ3NDEK")
                    .matches("^[0-9A-HJKMNP-TV-Z]{26}$"));
        }

        @Test
        void nanoidAndUuidV4FollowTheirAlphabets() {
            List<Object> nanoids = list(ok("generateId",
                    args("type", "nanoid", "size", 12, "alphabet", "abc", "count", 20)), "ids");
            assertThat(nanoids).allSatisfy(id -> assertThat((String) id).matches("^[abc]{12}$"));
            assertThat((String) list(ok("generateId", args("type", "uuidv4")), "ids").get(0)).matches(UUID_V4);
        }

        @Test
        void rejectsMissingV5InputsAndBadAlphabets() {
            assertThat(fail("generateId", args("type", "uuidv5", "name", "x"))).contains("requires namespace");
            assertThat(fail("generateId", args("type", "uuidv5", "namespace", "not-a-uuid", "name", "x")))
                    .contains("namespace must be");
            assertThat(fail("generateId", args("type", "nanoid", "alphabet", "aab"))).contains("unique characters");
        }
    }

    @Nested
    class RandomPick {

        @Test
        void picksDistinctItemsWithoutReplacement() {
            List<String> pool = List.of("red", "green", "blue", "yellow");
            for (int i = 0; i < 20; i++) {
                assertThat(list(ok("randomPick", args("items", pool, "count", 4)), "picked"))
                        .containsExactlyInAnyOrderElementsOf(pool);
            }
        }

        @Test
        void shufflesAndRollsDiceWithinBounds() {
            List<Object> shuffled = list(ok("randomPick", args("items", List.of(1, 2, 3, 4, 5), "mode", "shuffle")),
                    "shuffled");
            assertThat(shuffled).extracting(ComputeMathToolsTest::number)
                    .containsExactlyInAnyOrder(1.0, 2.0, 3.0, 4.0, 5.0);
            Set<Double> seen = new HashSet<>();
            for (int i = 0; i < 200; i++) {
                Map<String, Object> roll = ok("randomPick", args("dice", "2d6+1"));
                double total = number(roll.get("total"));
                assertThat(total).isBetween(3.0, 13.0);
                assertThat(list(roll, "rolls")).hasSize(2);
                seen.add(total);
            }
            assertThat(seen.size()).isGreaterThan(5);
        }

        @Test
        void rejectsImpossibleRequests() {
            assertThat(fail("randomPick", args("items", List.of("a"), "count", 2))).contains("set replacement to true");
            assertThat(fail("randomPick", args("dice", "2x6"))).contains("invalid dice notation");
            assertThat(fail("randomPick", args("dice", "1d1"))).contains("sides must be 2..1000");
        }
    }

    @Nested
    class RedactPii {

        private static final String SAMPLE = "Contact jane.doe@example.com or 010-1234-5678, card 4111 1111 1111 1111, "
                + "server 192.168.0.12. RRN 900101-1234567, US (415) 555-0132. Order 1234-5678 in 2026.";

        @Test
        void replacesEveryTypeWithLabels() {
            Map<String, Object> result = ok("redactPii", args("text", SAMPLE));
            assertThat(result.get("redacted")).isEqualTo("Contact [EMAIL] or [PHONE], card [CREDIT_CARD], "
                    + "server [IPV4]. RRN [KR_RRN], US [PHONE]. Order 1234-5678 in 2026.");
            assertThat(child(result, "counts")).containsEntry("email", 1).containsEntry("phone", 2)
                    .containsEntry("creditCard", 1).containsEntry("ipv4", 1).containsEntry("krRrn", 1);
            assertThat(number(result.get("total"))).isEqualTo(6);
        }

        @Test
        void partialMaskKeepsHints() {
            assertThat(ok("redactPii", args("text", SAMPLE, "mask", "partial")).get("redacted"))
                    .isEqualTo("Contact j***@example.com or ***-****-5678, card **** **** **** 1111, "
                            + "server 192.168.*.*. RRN 900101-1******, US (***) ***-0132. Order 1234-5678 in 2026.");
        }

        @Test
        void limitsToRequestedTypesAndRejectsUnknownOnes() {
            assertThat(ok("redactPii", args("text", "a@b.co 10.0.0.1", "types", List.of("ipv4"))).get("redacted"))
                    .isEqualTo("a@b.co [IPV4]");
            assertThat(ok("redactPii", args("text", "card 4111 1111 1111 1112")).get("redacted"))
                    .isEqualTo("card 4111 1111 1111 1112");
            assertThat(fail("redactPii", args("text", "x", "types", List.of("ssn")))).contains("unknown types: ssn");
        }

        @Test
        void aCardNumberIsStillHiddenWhenMoreDigitsFollowOrPrecedeIt() {
            assertThat(ok("redactPii", args("text", "Card 4111 1111 1111 1111 123")).get("redacted"))
                    .isEqualTo("Card [CREDIT_CARD] 123");
            assertThat(ok("redactPii", args("text", "Card 4111 1111 1111 1111 12/26")).get("redacted"))
                    .isEqualTo("Card [CREDIT_CARD] 12/26");
            assertThat(ok("redactPii", args("text", "ref 123 4111-1111-1111-1111", "mask", "partial"))
                    .get("redacted")).isEqualTo("ref 123 ****-****-****-1111");
            assertThat(ok("redactPii", args("text", "4111 1111 1111 1111 123 5500 0000 0000 0004"))
                    .get("redacted")).isEqualTo("[CREDIT_CARD] 123 [CREDIT_CARD]");
        }
    }

    @Nested
    class PasswordStrength {

        @Test
        void flagsCommonAndPatternedPasswords() {
            Map<String, Object> common = ok("passwordStrength", args("password", "P@ssw0rd"));
            assertThat(common.get("verdict")).isEqualTo("very weak");
            assertThat(list(common, "penalties")).extracting(penalty -> (Object) ((Map<?, ?>) penalty).get("type"))
                    .contains("common-password");
            Map<String, Object> patterned = ok("passwordStrength", args("password", "qwerty2024!"));
            assertThat(patterned.get("verdict")).isEqualTo("very weak");
            assertThat(list(patterned, "penalties")).extracting(penalty -> (Object) ((Map<?, ?>) penalty).get("type"))
                    .contains("keyboard-pattern", "year");
        }

        @Test
        void ratesLongRandomPasswordsStrong() {
            Map<String, Object> random = ok("passwordStrength", args("password", "Xk9#mQ2$vL7@pR4w"));
            assertThat(random.get("verdict")).isEqualTo("very strong");
            assertThat(number(random.get("poolSize"))).isEqualTo(95);
            assertThat(number(random.get("entropyBits"))).isEqualTo(105.1);
            assertThat(random.values()).doesNotContain("Xk9#mQ2$vL7@pR4w");
            assertThat(ok("passwordStrength", args("password", "Tr0ub4dor&3")).get("verdict")).isEqualTo("strong");
        }

        @Test
        void rejectsMissingPassword() {
            assertThat(fail("passwordStrength", args())).contains("password is required");
        }
    }
}
