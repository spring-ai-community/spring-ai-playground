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
package org.springaicommunity.playground.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.util.HtmlUtils;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;

public final class ConsolePages {

    static final String NO_REFERRER = "no-referrer";
    static final String REFERRER_POLICY = "Referrer-Policy";
    private static final String FORWARDED_PROTO = "X-Forwarded-Proto";
    private static final List<String> PROXY_HEADERS = List.of(FORWARDED_PROTO, "Forwarded", "X-Forwarded-For",
            "X-Forwarded-Host", "X-Real-IP", "Via");
    private static final Pattern LOOPBACK_LITERAL = Pattern.compile(
            "127(?:\\.\\d{1,3}){3}|\\[?(?:::1|0:0:0:0:0:0:0:1)]?");

    private ConsolePages() {
    }

    static ResponseEntity<String> redirect(String location, ResponseCookie... cookies) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, location)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(REFERRER_POLICY, NO_REFERRER);
        for (ResponseCookie cookie : cookies) {
            response.header(HttpHeaders.SET_COOKIE, cookie.toString());
        }
        return response.build();
    }

    static ResponseEntity<String> page(HttpStatus status, String title, String heading, String bodyHtml) {
        String html = """
                <!doctype html>
                <html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width">
                <title>%s</title>
                <link rel="icon" href="/icons/icon-32x32.png" type="image/png">
                <style>
                body{margin:0;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;
                background:#f3f5f7;color:#1f2933;display:flex;min-height:100vh;align-items:center;
                justify-content:center}
                main{background:#fff;border:1px solid #d9dee3;border-radius:12px;padding:28px 32px;max-width:440px;
                width:100%%;box-sizing:border-box}
                h1{font-size:20px;margin:0 0 4px}p{font-size:13px;color:#52606d;margin:0 0 16px}
                label{display:block;font-size:13px;margin-bottom:6px}
                input{width:100%%;box-sizing:border-box;padding:9px 10px;border:1px solid #cbd2d9;border-radius:6px;
                font-size:14px}
                button{margin-top:14px;width:100%%;padding:10px;border:0;border-radius:6px;background:#1676f3;
                color:#fff;font-size:14px;font-weight:600;cursor:pointer}
                a{color:#1676f3}.error{color:#c0392b;margin:12px 0 0}
                </style></head><body><main>
                <h1>%s</h1>
                %s
                </main></body></html>
                """.formatted(HtmlUtils.htmlEscape(title), HtmlUtils.htmlEscape(heading), bodyHtml);
        return ResponseEntity.status(status)
                .contentType(MediaType.TEXT_HTML)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(REFERRER_POLICY, NO_REFERRER)
                .body(html);
    }

    static ResponseCookie sessionCookie(String name, String value, HttpServletRequest request) {
        return ResponseCookie.from(name, value)
                .httpOnly(true).secure(secure(request)).sameSite("Lax").path("/").build();
    }

    static ResponseCookie expiredCookie(String name, HttpServletRequest request) {
        return ResponseCookie.from(name, "")
                .httpOnly(true).secure(secure(request)).sameSite("Lax").path("/").maxAge(Duration.ZERO).build();
    }

    static boolean secure(HttpServletRequest request) {
        return request.isSecure() || "https".equalsIgnoreCase(request.getHeader(FORWARDED_PROTO));
    }

    public static String origin(HttpServletRequest request) {
        String host = request.getHeader(HttpHeaders.HOST);
        if (host == null || host.isBlank()) {
            host = request.getServerName() + ":" + request.getServerPort();
        }
        return (secure(request) ? "https" : request.getScheme()) + "://" + host;
    }

    public static boolean directLocal(HttpServletRequest request) {
        return PROXY_HEADERS.stream().allMatch(header -> request.getHeader(header) == null)
                && loopback(request.getRemoteAddr())
                && loopbackHost(hostOf(origin(request)));
    }

    private static String hostOf(String origin) {
        try {
            return URI.create(origin).getHost();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static boolean loopbackHost(String host) {
        return host != null && ("localhost".equalsIgnoreCase(host)
                || LOOPBACK_LITERAL.matcher(host).matches());
    }

    private static boolean loopback(String address) {
        return address != null && LOOPBACK_LITERAL.matcher(address).matches();
    }

    static String localPath(String next) {
        if (next == null || next.isBlank() || !next.startsWith("/") || next.startsWith("//")) return "/";
        if (next.chars().anyMatch(character -> Character.isISOControl(character) || character == '\\')) return "/";
        try {
            URI uri = new URI(next);
            if (uri.isAbsolute() || uri.getRawAuthority() != null) return "/";
            String path = uri.normalize().getRawPath();
            if (path == null || !path.startsWith("/") || path.contains("//") || path.contains("..")) return "/";
            return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
        } catch (URISyntaxException e) {
            return "/";
        }
    }

}
