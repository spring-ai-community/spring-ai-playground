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
import org.springaicommunity.playground.service.console.ConsoleAccessService;
import org.springaicommunity.playground.service.console.ConsoleAccessService.LoginOutcome;
import org.springaicommunity.playground.service.console.ConsoleAccessService.Mode;
import org.springaicommunity.playground.service.console.ConsoleAccessService.ReturnLink;
import org.springaicommunity.playground.service.console.ConsoleIdentity;
import org.springaicommunity.playground.service.mcp.McpServerAuthTokenService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.HtmlUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Controller
public class ConsoleAccessController {

    private static final String ACCESS_PROPERTY = "spring.ai.playground.ui.access";
    static final String NO_TOKEN_EXPLANATION = "These screens are set to lock with a bearer token ("
            + ACCESS_PROPERTY + "=token), but no token is configured, so nothing can unlock them. "
            + "Start the server with a bearer token (" + McpServerAuthTokenService.PROPERTY_NAME
            + ", or SAIP_MCP_AUTH_TOKEN for a Shipyard bundle), or set " + ACCESS_PROPERTY
            + "=open.";

    private final ConsoleAccessService accessService;
    private final ConsoleIdentity identity;

    public ConsoleAccessController(ConsoleAccessService accessService, ConsoleIdentity identity) {
        this.accessService = accessService;
        this.identity = identity;
    }

    @GetMapping(value = ConsoleAccessService.LOGIN_PATH, produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> loginPage(@RequestParam(name = "next", required = false) String next) {
        if (this.accessService.mode() == Mode.OPEN) {
            return ConsolePages.redirect(ConsolePages.localPath(next));
        }
        return loginPage(HttpStatus.OK, ConsolePages.localPath(next), null);
    }

    @PostMapping(value = ConsoleAccessService.LOGIN_PATH, produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> login(@RequestParam(name = "token", required = false) String token,
            @RequestParam(name = "next", required = false) String next, HttpServletRequest request) {
        String destination = ConsolePages.localPath(next);
        if (this.accessService.mode() == Mode.OPEN) {
            return ConsolePages.redirect(destination);
        }
        LoginOutcome outcome = this.accessService.login(token, request.getRemoteAddr());
        if (outcome == LoginOutcome.THROTTLED) {
            return loginPage(HttpStatus.TOO_MANY_REQUESTS, destination, "Too many attempts. Wait a minute, then "
                    + "try again.");
        }
        if (outcome == LoginOutcome.REJECTED) {
            return loginPage(HttpStatus.UNAUTHORIZED, destination, "That token does not match.");
        }
        String session = this.accessService.openSession(ReturnLink.NONE);
        return ConsolePages.redirect(destination,
                ConsolePages.sessionCookie(this.accessService.cookieName(), session, request));
    }

    @PostMapping(ConsoleAccessService.LOGOUT_PATH)
    public ResponseEntity<String> logout(HttpServletRequest request) {
        ConsoleAccessService.cookie(request, this.accessService.cookieName())
                .ifPresent(this.accessService::closeSession);
        ConsoleAccessFilter.endScreenSession(request);
        return ConsolePages.redirect(this.accessService.mode() == Mode.OPEN ? "/" : ConsoleAccessService.LOGIN_PATH,
                ConsolePages.expiredCookie(this.accessService.cookieName(), request),
                ConsolePages.expiredCookie(this.accessService.backCookieName(), request));
    }

    @PostMapping(value = ConsoleAccessService.HANDOFF_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> handoff(@RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        if (!this.accessService.handoffAllowed()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .body(Map.of("error", "The screens are locked but no bearer token is configured, so no "
                            + "handoff can be issued; set " + McpServerAuthTokenService.PROPERTY_NAME + " first"));
        }
        Object backUrl = body == null ? null : body.get(ConsoleAccessService.HANDOFF_BACK_URL);
        ReturnLink back = new ReturnLink(backUrl == null ? null : backUrl.toString());
        Map<String, Object> answer = new LinkedHashMap<>();
        String enter = ConsolePages.origin(request) + ConsoleAccessService.ENTER_PATH;
        if (this.accessService.mode() == Mode.OPEN) {
            answer.put(ConsoleAccessService.HANDOFF_URL, back.loopback()
                    ? enter + "?" + ConsoleAccessService.BACK_PARAMETER + "="
                            + URLEncoder.encode(back.url(), StandardCharsets.UTF_8)
                    : enter);
        } else {
            String code = this.accessService.issueCode(back);
            answer.put(ConsoleAccessService.HANDOFF_CODE, code);
            answer.put(ConsoleAccessService.HANDOFF_URL, enter + "?code=" + code);
            answer.put(ConsoleAccessService.HANDOFF_EXPIRES, ConsoleAccessService.CODE_TTL.toSeconds());
        }
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(answer);
    }

    @GetMapping(ConsoleAccessService.ENTER_PATH)
    public ResponseEntity<String> enter(@RequestParam(name = "code", required = false) String code,
            @RequestParam(name = ConsoleAccessService.BACK_PARAMETER, required = false) String back,
            HttpServletRequest request) {
        if (this.accessService.mode() == Mode.OPEN) {
            ReturnLink link = new ReturnLink(back);
            return ConsolePages.redirect("/", link.loopback()
                    ? ConsolePages.sessionCookie(this.accessService.backCookieName(),
                            URLEncoder.encode(link.url(), StandardCharsets.UTF_8), request)
                    : ConsolePages.expiredCookie(this.accessService.backCookieName(), request));
        }
        Optional<ReturnLink> redeemed = this.accessService.redeem(code);
        if (redeemed.isEmpty()) {
            return loginPage(HttpStatus.UNAUTHORIZED, "/", "That link has expired or was already used.");
        }
        String session = this.accessService.openSession(redeemed.get());
        return ConsolePages.redirect("/",
                ConsolePages.sessionCookie(this.accessService.cookieName(), session, request));
    }

    private ResponseEntity<String> loginPage(HttpStatus status, String next, String error) {
        if (!this.accessService.handoffAllowed()) {
            return ConsolePages.page(HttpStatus.SERVICE_UNAVAILABLE, this.identity.pageTitle(), this.identity.title(),
                    "<p>" + HtmlUtils.htmlEscape(NO_TOKEN_EXPLANATION) + "</p>");
        }
        String lockExplanation = this.identity.shipped()
                ? "This is a Shipyard server shipped from " + ConsoleIdentity.APP_NAME
                        + ". Its screens are locked with the bearer token the server was started with."
                : "These screens are locked with the built-in MCP server's bearer token.";
        String errorHtml = error == null ? "" : "<p class=\"error\">" + HtmlUtils.htmlEscape(error) + "</p>";
        String body = """
                <p>%s</p>
                <form method="post" action="%s">
                <input type="hidden" name="next" value="%s">
                <label for="token">Bearer token</label>
                <input id="token" name="token" type="password" autocomplete="off" autofocus required>
                <button type="submit">Unlock screens</button>
                %s
                </form>
                """.formatted(HtmlUtils.htmlEscape(lockExplanation), ConsoleAccessService.LOGIN_PATH,
                HtmlUtils.htmlEscape(next), errorHtml);
        return ConsolePages.page(status, this.identity.pageTitle(), this.identity.title(), body);
    }

}
