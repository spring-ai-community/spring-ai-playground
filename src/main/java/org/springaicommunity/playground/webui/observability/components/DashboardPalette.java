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
package org.springaicommunity.playground.webui.observability.components;

public final class DashboardPalette {

    private DashboardPalette() {}

    public static final String PRIMARY = "#7e57c2";
    public static final String INFO = "#42a5f5";
    public static final String SUCCESS = "#26a69a";
    public static final String WARN = "#ffa726";
    public static final String ERROR = "#ef5350";
    public static final String MUTED = "#90a4ae";
    public static final String ACCENT = "#ab47bc";
    public static final String NEUTRAL = "#78909c";
    public static final String SUCCESS_ALT = "#66bb6a";

    public static final String P50 = INFO;
    public static final String P95 = WARN;
    public static final String P99 = ERROR;
    public static final String TOKEN_INPUT = INFO;
    public static final String TOKEN_OUTPUT = SUCCESS;
    public static final String STATUS_OK = SUCCESS;
    public static final String STATUS_ERROR = ERROR;

    public static final String[] SERIES = {PRIMARY, INFO, SUCCESS, WARN, SUCCESS_ALT, ERROR, ACCENT, NEUTRAL};

    public static final String CHART_LABEL = "#64748b";
    public static final String CHART_TEXT = "#475569";
    public static final String CHART_SUBTLE = "#9aa5ad";
    public static final String CHART_SHADOW = "rgba(0,0,0,0.4)";
    public static final String TRACK = "#cfd8dc";
    public static final String HEAT_LOW = "#ede7f6";
    public static final String HEAT_HIGH = "#3f1d8c";

    public static final String LOG_BACKGROUND = "#1e1f24";
    public static final String LOG_TEXT = "#e3e6eb";
    public static final String LOG_TIME = "#8a8f99";
    public static final String LOG_ERROR = "#ff6b6b";
    public static final String LOG_WARN = "#ffb74d";
    public static final String LOG_INFO = "#64b5f6";
    public static final String LOG_ERROR_ROW = "rgba(239,83,80,0.10)";
    public static final String LOG_WARN_ROW = "rgba(255,167,38,0.07)";
    public static final String LOG_HOVER_ROW = "rgba(255,255,255,0.05)";
}
