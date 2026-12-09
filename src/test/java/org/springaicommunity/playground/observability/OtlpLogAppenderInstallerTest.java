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

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;

class OtlpLogAppenderInstallerTest {

    @Test
    void attachesTheOtlpAppenderToTheRootLoggerAndDetachesItAgain() {
        OtlpLogAppenderInstaller installer = new OtlpLogAppenderInstaller(OpenTelemetry.noop());
        Logger rootLogger = ((LoggerContext) LoggerFactory.getILoggerFactory()).getLogger(Logger.ROOT_LOGGER_NAME);

        installer.install();
        assertThat(rootLogger.getAppender(OtlpLogAppenderInstaller.APPENDER_NAME))
                .isInstanceOf(OpenTelemetryAppender.class);

        installer.uninstall();
        assertThat(rootLogger.getAppender(OtlpLogAppenderInstaller.APPENDER_NAME)).isNull();
    }
}
