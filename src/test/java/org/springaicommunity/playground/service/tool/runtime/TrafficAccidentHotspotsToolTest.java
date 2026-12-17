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

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.tool.runtime.DefaultToolSpecFixtures.FetchStub;

import java.time.Year;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TrafficAccidentHotspotsToolTest extends ToolMapResultTestSupport {

    private static final String TOOL = "getTrafficAccidentHotspots";
    private static final String ENDPOINT =
            "^https://apis\\.data\\.go\\.kr/B552061/frequentzoneLg/getRestFrequentzoneLg\\?serviceKey=[^&]+";
    private static final String EMPTY_YEAR = "{\"resultCode\":\"00\",\"resultMsg\":\"NORMAL_CODE\",\"items\":\"\","
            + "\"totalCount\":0,\"numOfRows\":10,\"pageNo\":1}";

    private static Map<String, Object> arguments(String lawdCode, String year) {
        Map<String, Object> arguments = DefaultToolSpecFixtures.testValueArguments(TOOL);
        arguments.put("lawdCode", lawdCode);
        arguments.put("year", year);
        arguments.put("dataGoKrTrafficKey", "test-traffic-key");
        return arguments;
    }

    private static String yearRoute(int year) {
        return ENDPOINT + "&searchYearCd=" + year + "&siDo=11&guGun=680&";
    }

    @Test
    void splitsTheLawdCodeAndParsesTheHotspots() {
        Map<String, Object> result = fetched(TOOL, arguments("11680", "2024"), FetchStub.fromFixture(TOOL));

        assertThat(result).containsEntry("lawdCode", "11680").containsEntry("year", "2024");
        assertThat(number(result.get("totalCount"))).isEqualTo(3);
        List<Object> spots = list(result, "spots");
        assertThat(spots).hasSize(3);
        Map<String, Object> first = element(spots, 0);
        assertThat(first).containsEntry("spotName", "서울특별시 강남구 역삼동(역삼역 부근)");
        assertThat(number(first.get("accidents"))).isEqualTo(12);
        assertThat(number(first.get("casualties"))).isEqualTo(17);
        assertThat(number(first.get("deaths"))).isZero();
        assertThat(number(first.get("seriousInjuries"))).isEqualTo(4);
        assertThat(number(first.get("minorInjuries"))).isEqualTo(11);
        assertThat(number(first.get("reportedInjuries"))).isEqualTo(2);
        assertThat(number(first.get("lat"))).isEqualTo(37.500617);
        assertThat(number(first.get("lng"))).isEqualTo(127.036421);
        assertThat(number(element(spots, 1).get("deaths"))).isEqualTo(1);
    }

    @Test
    void walksBackToTheNewestPublishedYearWhenYearIsOmitted() {
        int lastYear = Year.now().getValue() - 1;
        String hotspot = "{\"resultCode\":\"00\",\"resultMsg\":\"NORMAL_CODE\",\"items\":{\"item\":"
                + "{\"spot_nm\":\"서울특별시 강남구 역삼동(역삼역 부근)\",\"occrrnc_cnt\":\"1,024\",\"caslt_cnt\":17,"
                + "\"dth_dnv_cnt\":0,\"se_dnv_cnt\":4,\"sl_dnv_cnt\":11,\"wnd_dnv_cnt\":2,"
                + "\"la_crd\":\"37.500617\",\"lo_crd\":\"127.036421\"}},\"totalCount\":1}";
        FetchStub stub = FetchStub.create()
                .json(yearRoute(lastYear), EMPTY_YEAR)
                .json(yearRoute(lastYear - 1), hotspot);

        Map<String, Object> result = fetched(TOOL, arguments("11680", ""), stub);

        assertThat(result).containsEntry("year", String.valueOf(lastYear - 1));
        List<Object> spots = list(result, "spots");
        assertThat(spots).hasSize(1);
        assertThat(number(element(spots, 0).get("accidents"))).isEqualTo(1024);
    }

    @Test
    void returnsAnEmptyResultWhenNoRecentYearHasRows() {
        int lastYear = Year.now().getValue() - 1;
        FetchStub stub = FetchStub.create()
                .json(yearRoute(lastYear), EMPTY_YEAR)
                .json(yearRoute(lastYear - 1), EMPTY_YEAR)
                .json(yearRoute(lastYear - 2), EMPTY_YEAR);

        Map<String, Object> result = fetched(TOOL, arguments("11680", null), stub);

        assertThat(result).containsEntry("lawdCode", "11680").containsEntry("year", null);
        assertThat(number(result.get("totalCount"))).isZero();
        assertThat(list(result, "spots")).isEmpty();
    }

    @Test
    void surfacesTheServiceKeyErrorEnvelope() {
        FetchStub stub = FetchStub.create().json(yearRoute(2024), "{\"OpenAPI_ServiceResponse\":{\"cmmMsgHeader\":{"
                + "\"errMsg\":\"SERVICE ERROR\",\"returnAuthMsg\":\"SERVICE_KEY_IS_NOT_REGISTERED_ERROR\","
                + "\"returnReasonCode\":\"30\"}}}");

        Map<String, Object> result = fetched(TOOL, arguments("11680", "2024"), stub);

        assertThat(result).containsEntry("success", false).containsEntry("status", "30")
                .containsEntry("message", "SERVICE_KEY_IS_NOT_REGISTERED_ERROR");
    }

    @Test
    void surfacesHttpFailures() {
        FetchStub stub = FetchStub.create().status(yearRoute(2024), 502, "Bad Gateway");

        Map<String, Object> result = fetched(TOOL, arguments("11680", "2024"), stub);

        assertThat(result).containsEntry("success", false).containsEntry("message", "Bad Gateway");
        assertThat(number(result.get("status"))).isEqualTo(502);
    }

    @Test
    void rejectsALawdCodeThatIsNotFiveDigits() {
        assertThat(fail(TOOL, arguments("1168", "2024"))).contains("lawdCode must be 5 digits");
        assertThat(fail(TOOL, arguments("", "2024"))).contains("lawdCode required");
    }
}
