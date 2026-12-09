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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springaicommunity.playground.service.tool.runtime.DefaultToolSpecFixtures.FetchStub;
import org.springaicommunity.playground.service.tool.runtime.JsToolExecutor.JsExecutionResult;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GeoWeatherFinanceToolsTest {

    @ParameterizedTest
    @ValueSource(strings = {"reverseGeocode", "getRoute", "getNaturalEvents", "getIssPosition", "getAirQuality", "getHistoricalWeather", "getMarineForecast", "getWeatherAlerts", "getSpaceWeather", "getTides", "getFxHistory", "getWorldBankIndicator"})
    void specFollowsTheNetworkToolConventions(String name) {
        Map<String, Object> spec = DefaultToolSpecFixtures.spec(name);
        Map<?, ?> sandbox = (Map<?, ?>) spec.get("sandboxOverrides");

        assertThat(spec.get("category")).isEqualTo("WEB");
        assertThat(spec.get("draft")).isEqualTo(true);
        assertThat(sandbox.get("networkMode")).isEqualTo("allowlist");
        assertThat((List<?>) sandbox.get("hostsAllow")).isNotEmpty().noneMatch(host -> host.toString().contains("*"));
        assertThat((String) spec.get("description")).contains("Returns:").doesNotContain("—");
    }

    @Test
    void reverseGeocodeBuildsTheNominatimUrlAndFlattensTheAddress() {
        Map<String, Object> place = ok(DefaultToolSpecFixtures.runWithFetch("reverseGeocode",
                args("latitude", 37.5665, "longitude", 126.978, "zoom", 18L, "language", "ko"),
                FetchStub.create().json("^https://nominatim\\.openstreetmap\\.org/reverse\\?lat=37\\.5665&lon=126\\.978"
                        + "&format=jsonv2&addressdetails=1&zoom=18&accept-language=ko$", """
                        {"place_id":1,"licence":"Data © OpenStreetMap contributors, ODbL 1.0.","osm_type":"node",
                         "osm_id":13823586201,"lat":"37.5665253","lon":"126.9787754","category":"amenity","type":"cafe",
                         "name":"해피 카페","display_name":"해피 카페, 110, 세종대로, 중구, 서울특별시, 04520, 대한민국",
                         "address":{"house_number":"110","road":"세종대로","quarter":"태평로1가","borough":"중구",
                          "city":"서울특별시","postcode":"04520","country":"대한민국","country_code":"kr"}}""")));

        assertThat(place.get("name")).isEqualTo("해피 카페");
        assertThat(asDouble(place.get("latitude"))).isEqualTo(37.5665253);
        Map<?, ?> address = (Map<?, ?>) place.get("address");
        assertThat(address.get("road")).isEqualTo("세종대로");
        assertThat(address.get("suburb")).isEqualTo("태평로1가");
        assertThat(address.get("county")).isEqualTo("중구");
        assertThat(address.get("countryCode")).isEqualTo("KR");
    }

    @Test
    void reverseGeocodeReportsAnUnmappedPoint() {
        Map<String, Object> failure = ok(DefaultToolSpecFixtures.runWithFetch("reverseGeocode",
                args("latitude", 0.0, "longitude", -30.0),
                FetchStub.create().json("nominatim", "{\"error\":\"Unable to geocode\"}")));

        assertThat(failure.get("success")).isEqualTo(false);
        assertThat(failure.get("message")).isEqualTo("Unable to geocode");
    }

    @Test
    void reverseGeocodeReturnsHttpErrors() {
        assertHttpFailure("reverseGeocode", args("latitude", 37.5, "longitude", 127.0), "nominatim", 429);
    }

    @Test
    void reverseGeocodeRejectsAnOutOfRangeLatitude() {
        assertInputError("reverseGeocode", args("latitude", 91.0, "longitude", 127.0), "latitude must be a number");
    }

    @Test
    void getRouteUsesTheCarDemoServerAndSummarizesSteps() {
        Map<String, Object> route = ok(DefaultToolSpecFixtures.runWithFetch("getRoute",
                args("fromLatitude", 37.5665, "fromLongitude", 126.978, "toLatitude", 37.4979,
                        "toLongitude", 127.0276, "maxSteps", 4L),
                FetchStub.create().json("^https://router\\.project-osrm\\.org/route/v1/driving/"
                        + "126\\.978,37\\.5665;127\\.0276,37\\.4979\\?overview=false&steps=true$", """
                        {"code":"Ok","routes":[{"distance":9933.2,"duration":744.4,"legs":[{"summary":"세종대로, 강남대로",
                          "steps":[
                            {"distance":66.4,"duration":6.3,"name":"세종대로20길","maneuver":{"type":"depart","modifier":"left"}},
                            {"distance":208.8,"duration":15.6,"name":"세종대로","maneuver":{"type":"turn","modifier":"right"}},
                            {"distance":15.0,"duration":2.0,"name":"을지로","maneuver":{"type":"notification","modifier":"straight"}},
                            {"distance":80.0,"duration":9.0,"name":"","maneuver":{"type":"roundabout","modifier":"right","exit":2}},
                            {"distance":0.0,"duration":0.0,"name":"강남대로","maneuver":{"type":"arrive","modifier":"left"}}]}]}]}""")));

        assertThat(route.get("profile")).isEqualTo("car");
        assertThat(asDouble(route.get("distanceMeters"))).isEqualTo(9933);
        assertThat(asDouble(route.get("distanceKm"))).isEqualTo(9.9);
        assertThat(asDouble(route.get("durationMinutes"))).isEqualTo(12.4);
        assertThat(route.get("stepCount")).isEqualTo(5);
        List<Object> instructions = ((List<?>) route.get("steps")).stream()
                .map(step -> (Object) ((Map<?, ?>) step).get("instruction")).toList();
        assertThat(instructions).containsExactly("depart onto 세종대로20길", "turn right onto 세종대로", "continue straight onto 을지로",
                        "enter the roundabout right and take exit 2");
    }

    @Test
    void getRouteSendsFootRoutesToTheFossgisServer() {
        Map<String, Object> route = ok(DefaultToolSpecFixtures.runWithFetch("getRoute",
                args("fromLatitude", 37.5665, "fromLongitude", 126.978, "toLatitude", 37.4979,
                        "toLongitude", 127.0276, "profile", "foot", "maxSteps", 0L),
                FetchStub.create().json("^https://routing\\.openstreetmap\\.de/routed-foot/route/v1/driving/"
                        + "126\\.978,37\\.5665;127\\.0276,37\\.4979\\?overview=false&steps=false$",
                        "{\"code\":\"Ok\",\"routes\":[{\"distance\":10641.6,\"duration\":8515.5,\"legs\":[{\"summary\":\"\"}]}]}")));

        assertThat(route.get("profile")).isEqualTo("foot");
        assertThat(asDouble(route.get("durationSeconds"))).isEqualTo(8516);
        assertThat((List<?>) route.get("steps")).isEmpty();
    }

    @Test
    void getRouteReportsOsrmErrors() {
        Map<String, Object> failure = ok(DefaultToolSpecFixtures.runWithFetch("getRoute",
                args("fromLatitude", 37.5, "fromLongitude", 127.0, "toLatitude", 40.7, "toLongitude", -74.0),
                FetchStub.create().status("project-osrm", 400,
                        "{\"code\":\"NoRoute\",\"message\":\"Impossible route between points\"}")));

        assertThat(failure.get("success")).isEqualTo(false);
        assertThat(failure.get("status")).isEqualTo(400);
        assertThat(failure.get("message")).isEqualTo("Impossible route between points");
    }

    @Test
    void getRouteRejectsAnUnknownProfile() {
        assertInputError("getRoute", args("fromLatitude", 37.5, "fromLongitude", 127.0, "toLatitude", 37.4,
                "toLongitude", 127.1, "profile", "plane"), "profile must be one of");
    }

    @Test
    void getNaturalEventsFiltersByCategoryAndExposesMapPoints() {
        Map<String, Object> result = ok(DefaultToolSpecFixtures.runWithFetch("getNaturalEvents",
                args("category", "wildfires,volcanoes", "status", "open", "days", 14L, "limit", 5L),
                FetchStub.create().json("^https://eonet\\.gsfc\\.nasa\\.gov/api/v3/events\\?status=open&days=14&limit=5"
                        + "&category=wildfires,volcanoes$", """
                        {"events":[
                          {"id":"EONET_1","title":"Wildfire Red Hill","link":"https://eonet.gsfc.nasa.gov/api/v3/events/EONET_1",
                           "closed":null,"categories":[{"id":"wildfires","title":"Wildfires"}],
                           "sources":[{"id":"IRWIN","url":"https://irwin.doi.gov/observer/incidents/1"}],
                           "geometry":[
                             {"magnitudeValue":100.0,"magnitudeUnit":"acres","date":"2026-11-10T00:00:00Z","type":"Point","coordinates":[-89.5,31.0]},
                             {"magnitudeValue":519.0,"magnitudeUnit":"acres","date":"2026-11-12T00:22:00Z","type":"Point","coordinates":[-89.063853,31.130069]}]},
                          {"id":"EONET_2","title":"Ice area","link":"x","categories":[{"id":"seaLakeIce","title":"Sea and Lake Ice"}],
                           "sources":[],"geometry":[{"date":"2026-11-11T00:00:00Z","type":"Polygon",
                             "coordinates":[[[0,0],[2,0],[2,2],[0,2]]]}]}]}""")));

        assertThat(result.get("count")).isEqualTo(2);
        List<?> events = (List<?>) result.get("events");
        Map<?, ?> fire = (Map<?, ?>) events.get(0);
        assertThat(fire.get("label")).isEqualTo("Wildfire Red Hill");
        assertThat(asDouble(fire.get("lat"))).isEqualTo(31.130069);
        assertThat(asDouble(fire.get("lng"))).isEqualTo(-89.063853);
        assertThat(fire.get("date")).isEqualTo("2026-11-12T00:22:00Z");
        assertThat(asDouble(((Map<?, ?>) fire.get("magnitude")).get("value"))).isEqualTo(519.0);
        assertThat(fire.get("categories")).isEqualTo(List.of("Wildfires"));
        Map<?, ?> ice = (Map<?, ?>) events.get(1);
        assertThat(asDouble(ice.get("lat"))).isEqualTo(1.0);
        assertThat(ice.get("magnitude")).isNull();
    }

    @Test
    void getNaturalEventsReturnsHttpErrors() {
        assertHttpFailure("getNaturalEvents", args(), "eonet", 503);
    }

    @Test
    void getNaturalEventsRejectsAnUnknownCategory() {
        assertInputError("getNaturalEvents", args("category", "tornadoes"), "unknown category: tornadoes");
    }

    @Test
    void getIssPositionReturnsAMapPoint() {
        Map<String, Object> position = ok(DefaultToolSpecFixtures.runWithFetch("getIssPosition", args(),
                FetchStub.create().json("^https://api\\.wheretheiss\\.at/v1/satellites/25544\\?units=kilometers$", """
                        {"name":"iss","id":25544,"latitude":-32.229546562531,"longitude":-44.174942337475,
                         "altitude":433.21913300574,"velocity":27536.154827585,"visibility":"daylight",
                         "footprint":4574.1141657257,"timestamp":1794727625,"units":"kilometers"}""")));

        assertThat(position.get("label")).isEqualTo("ISS");
        assertThat(asDouble(position.get("lat"))).isEqualTo(-32.2295);
        assertThat(asDouble(position.get("lng"))).isEqualTo(-44.1749);
        assertThat(asDouble(position.get("altitude"))).isEqualTo(433.2);
        assertThat(position.get("timestamp")).isEqualTo("2026-11-15T07:27:05.000Z");
    }

    @Test
    void getIssPositionReturnsHttpErrors() {
        assertHttpFailure("getIssPosition", args("units", "miles"), "wheretheiss", 429);
    }

    @Test
    void getIssPositionRejectsUnknownUnits() {
        assertInputError("getIssPosition", args("units", "parsecs"), "units must be kilometers or miles");
    }

    @Test
    void getAirQualityMapsCurrentPollutants() {
        Map<String, Object> result = ok(DefaultToolSpecFixtures.runWithFetch("getAirQuality",
                args("latitude", 37.5665, "longitude", 126.978, "days", 2L, "timezone", "Asia/Seoul"),
                FetchStub.create().json("^https://air-quality-api\\.open-meteo\\.com/v1/air-quality\\?latitude=37\\.5665"
                        + "&longitude=126\\.978&current=us_aqi,european_aqi,pm10,pm2_5,carbon_monoxide,nitrogen_dioxide,"
                        + "sulphur_dioxide,ozone&hourly=us_aqi,pm10,pm2_5&forecast_days=2&timezone=Asia%2FSeoul$", """
                        {"latitude":37.6,"longitude":127.0,"timezone":"Asia/Seoul",
                         "current_units":{"pm10":"μg/m³","us_aqi":"USAQI"},
                         "current":{"time":"2026-11-15T16:00","us_aqi":68,"european_aqi":38,"pm10":13.4,"pm2_5":11.3,
                          "carbon_monoxide":338.0,"nitrogen_dioxide":23.2,"sulphur_dioxide":14.5,"ozone":69.0},
                         "hourly":{"time":["2026-11-15T00:00"],"us_aqi":[70],"pm10":[24.7],"pm2_5":[23.4]}}""")));

        Map<?, ?> current = (Map<?, ?>) result.get("current");
        assertThat(asDouble(current.get("usAqi"))).isEqualTo(68);
        assertThat(asDouble(current.get("pm2_5"))).isEqualTo(11.3);
        assertThat(asDouble(current.get("nitrogenDioxide"))).isEqualTo(23.2);
        assertThat(((Map<?, ?>) result.get("hourly")).get("time")).isEqualTo(List.of("2026-11-15T00:00"));
        assertThat((String) DefaultToolSpecFixtures.spec("getAirQuality").get("description"))
                .contains("Open-Meteo terms: non-commercial use only; CC BY 4.0 attribution");
    }

    @Test
    void getAirQualitySurfacesTheOpenMeteoReason() {
        Map<String, Object> failure = ok(DefaultToolSpecFixtures.runWithFetch("getAirQuality",
                args("latitude", 37.5, "longitude", 127.0),
                FetchStub.create().status("air-quality-api", 400,
                        "{\"error\":true,\"reason\":\"Forecast days is invalid\"}")));

        assertThat(failure.get("success")).isEqualTo(false);
        assertThat(failure.get("message")).isEqualTo("Forecast days is invalid");
    }

    @Test
    void getAirQualityRejectsTooManyDays() {
        assertInputError("getAirQuality", args("latitude", 37.5, "longitude", 127.0, "days", 8L),
                "days must be an integer between 1 and 7");
    }

    @Test
    void getHistoricalWeatherRequestsTheArchiveRange() {
        Map<String, Object> result = ok(DefaultToolSpecFixtures.runWithFetch("getHistoricalWeather",
                args("latitude", 37.5665, "longitude", 126.978, "startDate", "2025-01-01", "endDate", "2025-01-02"),
                FetchStub.create().json("^https://archive-api\\.open-meteo\\.com/v1/archive\\?latitude=37\\.5665"
                        + "&longitude=126\\.978&start_date=2025-01-01&end_date=2025-01-02&daily=temperature_2m_max,"
                        + "temperature_2m_min,temperature_2m_mean,precipitation_sum,wind_speed_10m_max&timezone=auto$", """
                        {"latitude":37.57,"longitude":126.96,"timezone":"Asia/Seoul","daily_units":{"temperature_2m_max":"°C"},
                         "daily":{"time":["2025-01-01","2025-01-02"],"temperature_2m_max":[6.8,4.2],"temperature_2m_min":[-3.4,-4.1],
                          "temperature_2m_mean":[0.7,-1.1],"precipitation_sum":[0.0,0.0],"wind_speed_10m_max":[13.9,10.7]}}""")));

        Map<?, ?> daily = (Map<?, ?>) result.get("daily");
        assertThat(daily.get("time")).isEqualTo(List.of("2025-01-01", "2025-01-02"));
        assertThat(asDouble(((List<?>) daily.get("temperatureMin")).get(1))).isEqualTo(-4.1);
        assertThat(asDouble(((List<?>) daily.get("windSpeedMax")).get(0))).isEqualTo(13.9);
    }

    @Test
    void getHistoricalWeatherReturnsHttpErrors() {
        assertHttpFailure("getHistoricalWeather", args("latitude", 37.5, "longitude", 127.0,
                "startDate", "2025-01-01", "endDate", "2025-01-02"), "archive-api", 429);
    }

    @Test
    void getHistoricalWeatherRejectsAReversedRange() {
        assertInputError("getHistoricalWeather", args("latitude", 37.5, "longitude", 127.0,
                "startDate", "2025-01-05", "endDate", "2025-01-02"), "endDate must not be before startDate");
    }

    @Test
    void getMarineForecastTrimsHourlyDataAndFlagsMarineCoverage() {
        String hourlyTimes = String.join(",", Collections.nCopies(30, "\"2026-11-15T00:00\""));
        String hourlyWaves = String.join(",", Collections.nCopies(30, "0.5"));
        Map<String, Object> result = ok(DefaultToolSpecFixtures.runWithFetch("getMarineForecast",
                args("latitude", 35.1, "longitude", 129.1),
                FetchStub.create().json("^https://marine-api\\.open-meteo\\.com/v1/marine\\?latitude=35\\.1&longitude=129\\.1"
                        + "&daily=wave_height_max,wave_direction_dominant,wave_period_max,swell_wave_height_max"
                        + "&hourly=wave_height,sea_surface_temperature&forecast_days=3&timezone=auto$",
                        "{\"latitude\":35.125,\"longitude\":129.125,\"timezone\":\"Asia/Seoul\","
                                + "\"daily_units\":{\"wave_height_max\":\"m\"},\"hourly_units\":{\"sea_surface_temperature\":\"°C\"},"
                                + "\"daily\":{\"time\":[\"2026-11-15\"],\"wave_height_max\":[0.62],\"wave_direction_dominant\":[109],"
                                + "\"wave_period_max\":[5.15],\"swell_wave_height_max\":[0.3]},"
                                + "\"hourly\":{\"time\":[" + hourlyTimes + "],\"wave_height\":[" + hourlyWaves + "],"
                                + "\"sea_surface_temperature\":[18.1]}}")));

        assertThat(result.get("hasMarineData")).isEqualTo(true);
        assertThat(((Map<?, ?>) result.get("units")).get("sea_surface_temperature")).isEqualTo("°C");
        assertThat(asDouble(((List<?>) ((Map<?, ?>) result.get("daily")).get("waveHeightMax")).get(0))).isEqualTo(0.62);
        assertThat((List<?>) ((Map<?, ?>) result.get("hourly")).get("waveHeight")).hasSize(24);
    }

    @Test
    void getMarineForecastFlagsInlandPoints() {
        Map<String, Object> result = ok(DefaultToolSpecFixtures.runWithFetch("getMarineForecast",
                args("latitude", 37.5665, "longitude", 126.978, "days", 1L),
                FetchStub.create().json("marine-api", "{\"daily\":{\"time\":[\"2026-11-15\"],\"wave_height_max\":[null]}}")));

        assertThat(result.get("hasMarineData")).isEqualTo(false);
    }

    @Test
    void getMarineForecastReturnsHttpErrors() {
        assertHttpFailure("getMarineForecast", args("latitude", 35.1, "longitude", 129.1), "marine-api", 500);
    }

    @Test
    void getMarineForecastRejectsTooManyDays() {
        assertInputError("getMarineForecast", args("latitude", 35.1, "longitude", 129.1, "days", 17L),
                "days must be an integer between 1 and 16");
    }

    @Test
    void getWeatherAlertsQueriesByStateAndSeverity() {
        Map<String, Object> result = ok(DefaultToolSpecFixtures.runWithFetch("getWeatherAlerts",
                args("area", "ca", "severity", "severe,extreme", "limit", 1L),
                FetchStub.create().json("^https://api\\.weather\\.gov/alerts/active\\?area=CA&severity=Severe,Extreme$", """
                        {"type":"FeatureCollection","title":"Current watches, warnings, and advisories for California",
                         "updated":"2026-11-15T07:30:00+00:00","features":[
                          {"properties":{"event":"High Surf Warning","headline":"High Surf Warning until 4:00AM PST",
                            "severity":"Severe","certainty":"Likely","urgency":"Expected","areaDesc":"Coastal Mendocino",
                            "effective":"2026-11-14T21:08:00-08:00","expires":"2026-11-15T04:00:00-08:00",
                            "senderName":"NWS Eureka CA","description":"* WHAT...Large breaking waves.","instruction":null}},
                          {"properties":{"event":"Wind Advisory","severity":"Severe"}}]}""")));

        assertThat(result.get("count")).isEqualTo(2);
        List<?> alerts = (List<?>) result.get("alerts");
        assertThat(alerts).hasSize(1);
        Map<?, ?> alert = (Map<?, ?>) alerts.get(0);
        assertThat(alert.get("event")).isEqualTo("High Surf Warning");
        assertThat(alert.get("senderName")).isEqualTo("NWS Eureka CA");
        assertThat(alert.get("instruction")).isNull();
    }

    @Test
    void getWeatherAlertsQueriesByPoint() {
        Map<String, Object> result = ok(DefaultToolSpecFixtures.runWithFetch("getWeatherAlerts",
                args("latitude", 37.77, "longitude", -122.42),
                FetchStub.create().json("^https://api\\.weather\\.gov/alerts/active\\?point=37\\.7700,-122\\.4200$",
                        "{\"features\":[]}")));

        assertThat(result.get("count")).isEqualTo(0);
    }

    @Test
    void getWeatherAlertsSurfacesParameterErrors() {
        Map<String, Object> failure = ok(DefaultToolSpecFixtures.runWithFetch("getWeatherAlerts", args("area", "ZZ"),
                FetchStub.create().status("weather\\.gov", 400, """
                        {"title":"Bad Request","status":400,"detail":"Bad Request",
                         "parameterErrors":[{"parameter":"query.area[0]","message":"Does not have a value in the enumeration"}]}""")));

        assertThat(failure.get("status")).isEqualTo(400);
        assertThat((String) failure.get("message")).startsWith("query.area[0]: Does not have a value");
    }

    @Test
    void getWeatherAlertsRequiresAnAreaOrAPoint() {
        assertInputError("getWeatherAlerts", args(), "give either area");
        assertInputError("getWeatherAlerts", args("area", "CA", "latitude", 37.7, "longitude", -122.4), "not both");
    }

    @Test
    void getSpaceWeatherCombinesScalesKpAndAlerts() {
        Map<String, Object> result = ok(DefaultToolSpecFixtures.runWithFetch("getSpaceWeather",
                args("kpReadings", 2L, "alertLimit", 1L),
                FetchStub.create()
                        .json("^https://services\\.swpc\\.noaa\\.gov/products/noaa-scales\\.json$", """
                                {"0":{"DateStamp":"2026-11-15","R":{"Scale":"0","MinorProb":null,"MajorProb":null},
                                      "S":{"Scale":"0","Prob":null},"G":{"Scale":"1","Text":"minor"}},
                                 "1":{"DateStamp":"2026-11-15","R":{"Scale":null,"MinorProb":"25","MajorProb":"5"},
                                      "S":{"Scale":null,"Prob":"5"},"G":{"Scale":"0"}},
                                 "-1":{"DateStamp":"2026-11-14","R":{"Scale":"1"},"S":{"Scale":"0"},"G":{"Scale":"2"}}}""")
                        .json("^https://services\\.swpc\\.noaa\\.gov/products/noaa-planetary-k-index\\.json$", """
                                [{"time_tag":"2026-11-14T21:00:00","Kp":2.67},{"time_tag":"2026-11-15T00:00:00","Kp":3.33},
                                 {"time_tag":"2026-11-15T03:00:00","Kp":1.0}]""")
                        .json("^https://services\\.swpc\\.noaa\\.gov/products/alerts\\.json$", """
                                [{"product_id":"EF3A","issue_datetime":"2026-11-15 05:16:57.317",
                                  "message":"Space Weather Message Code: ALTEF3\\r\\nSerial Number: 3776\\r\\n\\r\\nCONTINUED ALERT: Electron 2MeV Integral Flux exceeded 1,000pfu\\n"},
                                 {"product_id":"TIIA","issue_datetime":"2026-11-14 22:49:43.693","message":"ALERT: Type II"}]""")));

        Map<?, ?> scales = (Map<?, ?>) result.get("scales");
        assertThat(asDouble(((Map<?, ?>) scales.get("current")).get("geomagneticStorm"))).isEqualTo(1);
        assertThat(asDouble(((Map<?, ?>) scales.get("previousDay")).get("radioBlackout"))).isEqualTo(1);
        Map<?, ?> tomorrow = (Map<?, ?>) ((List<?>) scales.get("forecast")).get(0);
        assertThat(asDouble(tomorrow.get("radioBlackoutMinorProbability"))).isEqualTo(25);
        assertThat(tomorrow.get("radioBlackout")).isNull();
        Map<?, ?> kp = (Map<?, ?>) result.get("kp");
        assertThat(kp.get("labels")).isEqualTo(List.of("2026-11-15T00:00:00", "2026-11-15T03:00:00"));
        assertThat(asDouble(kp.get("latest"))).isEqualTo(1.0);
        List<?> alerts = (List<?>) result.get("alerts");
        assertThat(alerts).hasSize(1);
        assertThat(((Map<?, ?>) alerts.get(0)).get("headline"))
                .isEqualTo("CONTINUED ALERT: Electron 2MeV Integral Flux exceeded 1,000pfu");
    }

    @Test
    void getSpaceWeatherReturnsHttpErrors() {
        Map<String, Object> failure = ok(DefaultToolSpecFixtures.runWithFetch("getSpaceWeather", args(),
                FetchStub.create().status("swpc", 503, "unavailable")));

        assertThat(failure.get("success")).isEqualTo(false);
        assertThat(failure.get("status")).isEqualTo(503);
    }

    @Test
    void getSpaceWeatherRejectsTooManyReadings() {
        assertInputError("getSpaceWeather", args("kpReadings", 100L), "kpReadings must be an integer");
    }

    @Test
    void getTidesBuildsTheCoopsRequestAndLabelsHighAndLow() {
        Map<String, Object> result = ok(DefaultToolSpecFixtures.runWithFetch("getTides",
                args("station", "9414290", "beginDate", "2026-11-15", "days", 2L),
                FetchStub.create().json("^https://api\\.tidesandcurrents\\.noaa\\.gov/api/prod/datagetter\\?product=predictions"
                        + "&application=spring_ai_playground&station=9414290&begin_date=20261115&end_date=20261116"
                        + "&datum=MLLW&units=metric&time_zone=lst_ldt&interval=hilo&format=json$", """
                        { "predictions" : [{"t":"2026-11-15 04:47", "v":"1.34", "type":"H"},
                                           {"t":"2026-11-15 09:14", "v":"1.095", "type":"L"}]}""")));

        assertThat(result.get("unit")).isEqualTo("m");
        assertThat(result.get("count")).isEqualTo(2);
        Map<?, ?> low = (Map<?, ?>) ((List<?>) result.get("predictions")).get(1);
        assertThat(low.get("type")).isEqualTo("low");
        assertThat(asDouble(low.get("height"))).isEqualTo(1.095);
    }

    @Test
    void getTidesReportsCoopsErrorsSentWithStatus200() {
        Map<String, Object> failure = ok(DefaultToolSpecFixtures.runWithFetch("getTides",
                args("station", "1234567", "beginDate", "2026-11-15"),
                FetchStub.create().json("tidesandcurrents", "{\"error\":{\"message\":\"No Predictions data was found.\"}}")));

        assertThat(failure.get("success")).isEqualTo(false);
        assertThat(failure.get("message")).isEqualTo("No Predictions data was found.");
    }

    @Test
    void getTidesReturnsHttpErrors() {
        assertHttpFailure("getTides", args("station", "9414290", "beginDate", "2026-11-15"), "tidesandcurrents", 500);
    }

    @Test
    void getTidesRejectsAMalformedStation() {
        assertInputError("getTides", args("station", "SF"), "station must be a 7-digit");
    }

    @Test
    void getFxHistoryAlignsRowsIntoChartSeries() {
        Map<String, Object> result = ok(DefaultToolSpecFixtures.runWithFetch("getFxHistory",
                args("base", "usd", "quotes", "KRW, eur", "startDate", "2026-11-02", "endDate", "2026-11-03"),
                FetchStub.create().json("^https://api\\.frankfurter\\.dev/v2/rates\\?base=USD&quotes=KRW,EUR"
                        + "&from=2026-11-02&to=2026-11-03$", """
                        [{"date":"2026-11-02","base":"USD","quote":"EUR","rate":0.89372},
                         {"date":"2026-11-02","base":"USD","quote":"KRW","rate":1339.11},
                         {"date":"2026-11-03","base":"USD","quote":"KRW","rate":1341.71}]""")));

        assertThat(result.get("labels")).isEqualTo(List.of("2026-11-02", "2026-11-03"));
        List<?> series = (List<?>) result.get("series");
        Map<?, ?> krw = (Map<?, ?>) series.get(0);
        Map<?, ?> eur = (Map<?, ?>) series.get(1);
        assertThat(krw.get("name")).isEqualTo("USD/KRW");
        assertThat(((List<?>) krw.get("data")).stream().map(GeoWeatherFinanceToolsTest::asDouble).toList())
                .containsExactly(1339.11, 1341.71);
        assertThat(asDouble(((List<?>) eur.get("data")).get(0))).isEqualTo(0.89372);
        assertThat(((List<?>) eur.get("data")).get(1)).isNull();
    }

    @Test
    void getFxHistoryPassesGrouping() {
        Map<String, Object> result = ok(DefaultToolSpecFixtures.runWithFetch("getFxHistory",
                args("base", "USD", "quotes", "KRW", "startDate", "2026-09-01", "group", "month"),
                FetchStub.create().json("^https://api\\.frankfurter\\.dev/v2/rates\\?base=USD&quotes=KRW"
                                + "&from=2026-09-01&group=month$",
                        "[{\"date\":\"2026-09-01\",\"base\":\"USD\",\"quote\":\"KRW\",\"rate\":1358.88}]")));

        assertThat(result.get("endDate")).isEqualTo("2026-09-01");
    }

    @Test
    void getFxHistorySurfacesTheApiMessage() {
        Map<String, Object> failure = ok(DefaultToolSpecFixtures.runWithFetch("getFxHistory",
                args("base", "USD", "quotes", "XXX", "startDate", "2026-09-01"),
                FetchStub.create().status("frankfurter", 422, "{\"status\":422,\"message\":\"invalid currency: XXX\"}")));

        assertThat(failure.get("status")).isEqualTo(422);
        assertThat(failure.get("message")).isEqualTo("invalid currency: XXX");
    }

    @Test
    void getFxHistoryRejectsAMalformedCurrency() {
        assertInputError("getFxHistory", args("base", "DOLLAR", "quotes", "KRW", "startDate", "2026-09-01"),
                "base must be a three-letter ISO 4217 code");
    }

    @Test
    void getWorldBankIndicatorOrdersYearsOldestFirst() {
        Map<String, Object> result = ok(DefaultToolSpecFixtures.runWithFetch("getWorldBankIndicator",
                args("country", "kor", "indicator", "NY.GDP.MKTP.CD", "startYear", 2021L, "endYear", 2023L),
                FetchStub.create().json("^https://api\\.worldbank\\.org/v2/country/KOR/indicator/NY\\.GDP\\.MKTP\\.CD"
                        + "\\?format=json&per_page=200&date=2021:2023$", """
                        [{"page":1,"pages":1,"per_page":200,"total":3,"lastupdated":"2026-11-11"},
                         [{"indicator":{"id":"NY.GDP.MKTP.CD","value":"GDP (current US$)"},"country":{"id":"KR","value":"Korea, Rep."},
                           "countryiso3code":"KOR","date":"2023","value":null},
                          {"indicator":{"id":"NY.GDP.MKTP.CD","value":"GDP (current US$)"},"country":{"id":"KR","value":"Korea, Rep."},
                           "countryiso3code":"KOR","date":"2022","value":1799363116866.52},
                          {"indicator":{"id":"NY.GDP.MKTP.CD","value":"GDP (current US$)"},"country":{"id":"KR","value":"Korea, Rep."},
                           "countryiso3code":"KOR","date":"2021","value":1942313560965.9}]]""")));

        assertThat(result.get("labels")).isEqualTo(List.of("2021", "2022", "2023"));
        assertThat(asDouble(((List<?>) result.get("values")).get(0))).isEqualTo(1942313560965.9);
        assertThat(((List<?>) result.get("values")).get(2)).isNull();
        assertThat(asDouble(((Map<?, ?>) result.get("latest")).get("year"))).isEqualTo(2022);
        assertThat(((Map<?, ?>) result.get("country")).get("name")).isEqualTo("Korea, Rep.");
        assertThat(result.get("lastUpdated")).isEqualTo("2026-11-11");
    }

    @Test
    void getWorldBankIndicatorReportsInvalidParameters() {
        Map<String, Object> failure = ok(DefaultToolSpecFixtures.runWithFetch("getWorldBankIndicator",
                args("country", "KOR", "indicator", "NOT.REAL"),
                FetchStub.create().json("worldbank", """
                        [{"message":[{"id":"120","key":"Invalid value","value":"The provided parameter value is not valid"}]}]""")));

        assertThat(failure.get("success")).isEqualTo(false);
        assertThat(failure.get("message")).isEqualTo("Invalid value: The provided parameter value is not valid");
    }

    @Test
    void getWorldBankIndicatorReturnsHttpErrors() {
        assertHttpFailure("getWorldBankIndicator", args("country", "KOR", "indicator", "SP.POP.TOTL"), "worldbank", 502);
    }

    @Test
    void getWorldBankIndicatorRejectsAMalformedCountry() {
        assertInputError("getWorldBankIndicator", args("country", "Korea", "indicator", "SP.POP.TOTL"),
                "country must be an ISO 3166");
    }

    private static void assertHttpFailure(String name, Map<String, Object> arguments, String urlPattern, int status) {
        Map<String, Object> failure = ok(DefaultToolSpecFixtures.runWithFetch(name, arguments,
                FetchStub.create().status(urlPattern, status, "upstream error")));
        assertThat(failure.get("success")).isEqualTo(false);
        assertThat(failure.get("status")).isEqualTo(status);
    }

    private static void assertInputError(String name, Map<String, Object> arguments, String message) {
        JsExecutionResult result = DefaultToolSpecFixtures.runWithFetch(name, arguments, FetchStub.create());
        assertThat(result.isOk()).isFalse();
        assertThat(result.error()).contains(message);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> ok(JsExecutionResult result) {
        assertThat(result.isOk()).as("%s", result.error()).isTrue();
        assertThat(result.result()).isInstanceOf(Map.class);
        return (Map<String, Object>) result.result();
    }

    private static Map<String, Object> args(Object... keysAndValues) {
        Map<String, Object> arguments = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            arguments.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return arguments;
    }

    private static double asDouble(Object value) {
        return ((Number) value).doubleValue();
    }
}
