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

final class BoundedRegexInput implements CharSequence {

    private static final int READS_BETWEEN_CHECKS = 4096;

    private final CharSequence text;
    private final String helper;
    private final long deadlineNanos;
    private final long budgetMillis;
    private int readsUntilCheck = READS_BETWEEN_CHECKS;

    private BoundedRegexInput(CharSequence text, String helper, long deadlineNanos, long budgetMillis) {
        this.text = text;
        this.helper = helper;
        this.deadlineNanos = deadlineNanos;
        this.budgetMillis = budgetMillis;
    }

    static BoundedRegexInput of(CharSequence text, String helper) {
        return of(text, helper, HostHelperLimits.REGEX_MATCH_TIMEOUT);
    }

    static BoundedRegexInput of(CharSequence text, String helper, Duration budget) {
        return new BoundedRegexInput(text, helper, System.nanoTime() + budget.toNanos(), budget.toMillis());
    }

    @Override
    public char charAt(int index) {
        if (--this.readsUntilCheck <= 0) {
            this.readsUntilCheck = READS_BETWEEN_CHECKS;
            if (Thread.currentThread().isInterrupted()) {
                throw new JsHelperException(JsHelperException.Kind.HELPER_RUNTIME, this.helper, "interrupted",
                        this.helper + ": interrupted while matching a regular expression");
            }
            if (System.nanoTime() - this.deadlineNanos > 0) {
                throw new JsHelperException(JsHelperException.Kind.HELPER_RUNTIME, this.helper, "regex-timeout",
                        this.helper + ": regular expression took longer than " + this.budgetMillis
                                + " ms on one input; simplify the pattern");
            }
        }
        return this.text.charAt(index);
    }

    @Override
    public int length() {
        return this.text.length();
    }

    @Override
    public CharSequence subSequence(int start, int end) {
        return new BoundedRegexInput(this.text.subSequence(start, end), this.helper, this.deadlineNanos,
                this.budgetMillis);
    }

    @Override
    public String toString() {
        return this.text.toString();
    }
}
