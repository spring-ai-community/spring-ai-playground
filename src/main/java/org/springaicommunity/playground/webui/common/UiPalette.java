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
package org.springaicommunity.playground.webui.common;

import java.util.List;

public final class UiPalette {

    public static final String RISK_SCALE_L0 = "#1D9E75";
    public static final String RISK_SCALE_L1 = "#639922";
    public static final String RISK_SCALE_L2 = "#BA7517";
    public static final String RISK_SCALE_L3 = "#D85A30";
    public static final String RISK_SCALE_L4 = "#E24B4A";
    public static final String RISK_SCALE_L5 = "#A32D2D";

    public static final String RISK_CHIP_L0 = "#1b5e20";
    public static final String RISK_CHIP_L1 = "#2e7d32";
    public static final String RISK_CHIP_L2 = "#9ccc65";
    public static final String RISK_CHIP_L3 = "#fdd835";
    public static final String RISK_CHIP_L4 = "#fb8c00";
    public static final String RISK_CHIP_L5 = "#e53935";
    public static final String RISK_CHIP_TEXT_LIGHT = "#ffffff";
    public static final String RISK_CHIP_TEXT_DARK = "#1b1b1b";

    public static final String RISK_BADGE_SAFE_BACKGROUND = "rgba(31, 122, 90, 0.15)";
    public static final String RISK_BADGE_CAUTION_BACKGROUND = "rgba(210, 161, 71, 0.18)";
    public static final String RISK_BADGE_CAUTION_TEXT = "#8a6519";
    public static final String RISK_BADGE_DANGER_BACKGROUND = "rgba(219, 80, 80, 0.16)";

    public static final String AMBER = "#f0a500";
    public static final String TOOL_CHIP_BACKGROUND = "rgba(31, 122, 90, 0.10)";

    public static final String ERROR_BOX_BACKGROUND = "#fdecea";
    public static final String ERROR_BOX_TEXT = "#b71c1c";
    public static final String ERROR_BOX_BORDER = "#e53935";

    public static final List<String> AVATAR_COLORS =
            List.of("#1676f3", "#8b5cf6", "#0ea5e9", "#e05252", "#2c7a44", "#b45309");
    public static final String AVATAR_TEXT = "#fff";
    public static final String PROXIED_BACKGROUND = "rgba(124, 77, 223, 0.12)";
    public static final String PROXIED_TEXT = "#6a3fc8";
    public static final String KNOWLEDGE_BACKGROUND = "rgba(0, 137, 123, 0.12)";
    public static final String KNOWLEDGE_TEXT = "#00695c";

    public static final String SHADOW_BADGE = "0 1px 3px rgba(0, 0, 0, 0.35)";
    public static final String SHADOW_THUMBNAIL = "0 1px 4px rgba(0, 0, 0, 0.18)";

    private UiPalette() {
    }
}
