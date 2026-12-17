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
package org.springaicommunity.playground.webui.mcp;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.theme.lumo.LumoUtility;
import org.springaicommunity.playground.service.mcp.client.HttpConnectionParametersWithExtras;
import org.springaicommunity.playground.service.oauth.McpOAuthAutomaticClient;
import org.springaicommunity.playground.webui.VaadinUtils;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class OAuth21SubForm extends VerticalLayout {

    private static final String CLIENT_AUTH_PKCE = "none";
    private static final String CLIENT_AUTH_SECRET_BASIC = "client_secret_basic";
    private static final DateTimeFormatter REGISTERED_AT_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final TextField issuerUriField = new TextField("Issuer URI");
    private final TextField authorizationUriField = new TextField("Authorization endpoint");
    private final TextField tokenUriField = new TextField("Token endpoint");
    private final TextField clientIdField = new TextField("Client ID");
    private final PasswordField clientSecretField = new PasswordField("Client secret");
    private final TextField scopesField = new TextField("Scopes");
    private final RadioButtonGroup<String> authMethodRadio = new RadioButtonGroup<>();
    private final Span redirectInfo = new Span();
    private final Span automaticClientStatus = new Span();
    private final Button registerAgainButton = new Button("Register again", VaadinIcon.REFRESH.create());
    private final HorizontalLayout automaticClientRow =
            new HorizontalLayout(automaticClientStatus, registerAgainButton);
    private final Button authorizeButton = new Button("Authorize", VaadinIcon.UNLOCK.create());
    private final Details advanced = new Details();
    private final Runnable onChange;
    private final Supplier<String> registrationIdSupplier;
    private final Supplier<Optional<McpOAuthAutomaticClient>> automaticClientSupplier;
    private final Function<String, List<String>> redirectUris;
    private final CompletableFuture<ZoneId> clientZone = new CompletableFuture<>();
    private boolean clientZoneRequested;

    public OAuth21SubForm(Runnable onChange, Supplier<String> registrationIdSupplier,
            Supplier<Optional<McpOAuthAutomaticClient>> automaticClientSupplier, Runnable onRegisterAgain,
            Function<String, List<String>> redirectUris) {
        this.onChange = onChange;
        this.registrationIdSupplier = registrationIdSupplier;
        this.automaticClientSupplier = automaticClientSupplier;
        this.redirectUris = redirectUris;
        buildLayout();
        wireChangeListeners();
        registerAgainButton.addClickListener(e -> onRegisterAgain.run());
        addAttachListener(e -> requestClientZone());
    }

    private void buildLayout() {
        setPadding(false);
        setSpacing(false);
        setWidthFull();
        getStyle().set("padding-top", "var(--lumo-space-s)");

        Span helpText = new Span("Leave Client ID blank and Save & Connect registers this app with the server "
                + "automatically, for servers that support it. Then click Authorize to grant access in your browser. "
                + "Use ${ENV_VAR} in any value.");
        helpText.addClassNames(LumoUtility.TextColor.SECONDARY, LumoUtility.Display.BLOCK);
        helpText.getStyle().set("font-size", "0.85em")
                .set("margin-bottom", "var(--lumo-space-s)");

        clientIdField.setPlaceholder("blank = register automatically");
        clientIdField.setHelperText("Only for an OAuth app you registered with the vendor yourself.");
        clientIdField.setWidthFull();
        issuerUriField.setPlaceholder("blank = the server's own OAuth server");
        issuerUriField.setHelperText(
                "OIDC discovery (.well-known) - auto-resolves the authorization/token endpoints.");
        issuerUriField.setWidthFull();
        scopesField.setPlaceholder("read, write");
        scopesField.setHelperText("Comma-separated. Leave blank to inherit the issuer's defaults.");
        scopesField.setWidthFull();

        authorizationUriField.setPlaceholder("https://example.com/oauth/authorize");
        authorizationUriField.setHelperText(
                "Required only if the issuer above doesn't expose .well-known discovery.");
        authorizationUriField.setWidthFull();
        tokenUriField.setPlaceholder("https://example.com/oauth/token");
        tokenUriField.setHelperText("Same - paired with the authorization endpoint above.");
        tokenUriField.setWidthFull();
        clientSecretField.setPlaceholder("blank for PKCE, or ${ENV_VAR}");
        clientSecretField.setHelperText(
                "Optional - leave blank for PKCE. Plain values land on disk in cleartext, prefer ${ENV_VAR}.");
        clientSecretField.setRevealButtonVisible(true);
        clientSecretField.setWidthFull();

        authMethodRadio.setLabel("Client authentication");
        authMethodRadio.setItems(CLIENT_AUTH_PKCE, CLIENT_AUTH_SECRET_BASIC);
        authMethodRadio.setItemLabelGenerator(value -> CLIENT_AUTH_PKCE.equals(value)
                ? "PKCE (no secret)" : "client_secret_basic");
        authMethodRadio.setValue(CLIENT_AUTH_PKCE);

        redirectInfo.addClassNames(LumoUtility.TextColor.SECONDARY, LumoUtility.Display.BLOCK);
        redirectInfo.getStyle().set("font-size", "0.85em");
        updateRedirectInfo();

        automaticClientStatus.addClassNames(LumoUtility.TextColor.SECONDARY);
        automaticClientStatus.getStyle().set("font-size", "0.85em")
                .set("overflow-wrap", "anywhere");
        registerAgainButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        registerAgainButton.setTooltipText("Drop the automatically registered client and register a new one, "
                + "then authorize again");
        automaticClientRow.setAlignItems(Alignment.CENTER);
        automaticClientRow.setSpacing(true);
        automaticClientRow.setWidthFull();
        automaticClientRow.addClassNames(LumoUtility.Margin.Top.XSMALL);

        authorizeButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
        authorizeButton.setEnabled(false);
        authorizeButton.addClickListener(e -> {
            String regId = registrationIdSupplier.get();
            if (regId == null || regId.isBlank()) return;
            UI.getCurrent().getPage().open("/oauth2/authorization/" + regId, "_blank");
        });

        FormLayout primaryForm = new FormLayout(clientIdField, issuerUriField, scopesField);
        primaryForm.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("600px", 2));

        FormLayout advancedForm = new FormLayout(authorizationUriField, tokenUriField, clientSecretField,
                authMethodRadio);
        advancedForm.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("600px", 2));
        advancedForm.setColspan(authMethodRadio, 2);
        advanced.setSummaryText("Advanced (manual URIs · client secret · auth method)");
        advanced.add(advancedForm);
        advanced.setOpened(false);
        advanced.setWidthFull();
        advanced.addClassNames(LumoUtility.Margin.Top.SMALL);

        HorizontalLayout actions = new HorizontalLayout(authorizeButton);
        actions.setSpacing(true);
        actions.addClassNames(LumoUtility.Margin.Top.SMALL);

        add(helpText, primaryForm, advanced, automaticClientRow, redirectInfo, actions);
    }

    private void wireChangeListeners() {
        Arrays.asList(issuerUriField, authorizationUriField, tokenUriField, clientIdField, clientSecretField,
                        scopesField)
                .forEach(field -> field.addValueChangeListener(e -> {
                    field.setInvalid(false);
                    field.setErrorMessage(null);
                    onChange.run();
                    refreshRedirectInfo();
                }));
        authMethodRadio.addValueChangeListener(e -> {
            onChange.run();
            updateAuthorizeButtonState();
        });
    }

    private void clearAllInvalid() {
        Arrays.asList(issuerUriField, authorizationUriField, tokenUriField, clientIdField, clientSecretField,
                        scopesField)
                .forEach(field -> {
                    field.setInvalid(false);
                    field.setErrorMessage(null);
                });
    }

    private void updateAuthorizeButtonState() {
        String regId = registrationIdSupplier.get();
        boolean hasRegId = regId != null && !regId.isBlank();
        boolean registersAutomatically = !hasText(clientIdField.getValue());
        boolean hasIssuer = hasText(issuerUriField.getValue());
        boolean hasManualPair = hasText(authorizationUriField.getValue()) && hasText(tokenUriField.getValue());
        boolean enabled = hasRegId && (registersAutomatically
                ? automaticClientSupplier.get().isPresent() : hasIssuer || hasManualPair);
        authorizeButton.setEnabled(enabled);
        if (!enabled && registersAutomatically) {
            authorizeButton.setTooltipText("Save & Connect registers this app with the server first.");
        } else if (!enabled) {
            authorizeButton.setTooltipText("Fill the server name, and with a Client ID an Issuer URI (or "
                    + "Authorization + Token endpoints) first, then Save & Connect.");
        } else {
            authorizeButton.setTooltipText(
                    "Opens the issuer's consent page in your system browser. Make sure you've clicked Save & Connect first.");
        }
    }

    private void updateAutomaticClientStatus() {
        boolean registersAutomatically = !hasText(clientIdField.getValue());
        automaticClientRow.setVisible(registersAutomatically);
        redirectInfo.setVisible(!registersAutomatically);
        if (!registersAutomatically) return;
        Optional<McpOAuthAutomaticClient> registered = automaticClientSupplier.get();
        registerAgainButton.setVisible(registered.isPresent());
        automaticClientStatus.setText(registered
                .map(client -> "Registered automatically with " + client.issuer() + " as client "
                        + client.clientId() + " on " + REGISTERED_AT_FORMAT.format(Instant.ofEpochMilli(
                                client.registeredAtEpochMs()).atZone(clientZone.getNow(ZoneId.systemDefault()))) + ".")
                .orElse("Not registered yet. Save & Connect registers this app with the server automatically."));
    }

    private void requestClientZone() {
        if (clientZoneRequested) return;
        clientZoneRequested = true;
        VaadinUtils.buildClientZoneIdFuture(clientZone).thenRun(this::updateAutomaticClientStatus);
    }

    private void updateRedirectInfo() {
        String regId = registrationIdSupplier.get();
        boolean saved = regId != null && !regId.isBlank();
        String redirect = String.join(" or ", redirectUris.apply(saved ? regId : "<registration-id>"));
        redirectInfo.setText("Redirect URI: " + (saved ? redirect : "(after save) " + redirect));
    }

    public void refreshRedirectInfo() {
        updateRedirectInfo();
        updateAuthorizeButtonState();
        updateAutomaticClientStatus();
    }

    public List<String> scopes() {
        return parseScopes(scopesField.getValue());
    }

    public HttpConnectionParametersWithExtras.OAuth toRecord() {
        String issuer = trimToNull(issuerUriField.getValue());
        String authUri = trimToNull(authorizationUriField.getValue());
        String tokenUri = trimToNull(tokenUriField.getValue());
        String clientId = trimToNull(clientIdField.getValue());
        String clientSecret = trimToNull(clientSecretField.getValue());
        List<String> scopes = scopes();
        return new HttpConnectionParametersWithExtras.OAuth(issuer, authUri, tokenUri, clientId, clientSecret, scopes,
                authMethodRadio.getValue());
    }

    public void populate(HttpConnectionParametersWithExtras.OAuth oauth) {
        clearAllInvalid();
        if (oauth == null) {
            clearFields();
            return;
        }
        issuerUriField.setValue(nullToBlank(oauth.issuerUri()));
        authorizationUriField.setValue(nullToBlank(oauth.authorizationUri()));
        tokenUriField.setValue(nullToBlank(oauth.tokenUri()));
        clientIdField.setValue(nullToBlank(oauth.clientId()));
        clientSecretField.setValue(nullToBlank(oauth.clientSecret()));
        scopesField.setValue(String.join(", ", oauth.scopes()));
        String authMethod = oauth.clientAuthenticationMethod();
        authMethodRadio.setValue(authMethod == null ? CLIENT_AUTH_PKCE : authMethod);
        boolean hasAdvancedData = hasText(oauth.authorizationUri()) || hasText(oauth.tokenUri())
                || hasText(oauth.clientSecret())
                || (authMethod != null && !CLIENT_AUTH_PKCE.equals(authMethod));
        if (hasAdvancedData) advanced.setOpened(true);
        refreshRedirectInfo();
    }

    public void clearFields() {
        clearAllInvalid();
        issuerUriField.clear();
        authorizationUriField.clear();
        tokenUriField.clear();
        clientIdField.clear();
        clientSecretField.clear();
        scopesField.clear();
        authMethodRadio.setValue(CLIENT_AUTH_PKCE);
        advanced.setOpened(false);
        refreshRedirectInfo();
    }

    public boolean validateForSave() {
        clearAllInvalid();
        Map<String, String> errors = toRecord().validationErrors();
        errors.forEach((field, message) -> {
            TextField target = switch (field) {
                case HttpConnectionParametersWithExtras.OAuth.CLIENT_ID_FIELD -> clientIdField;
                case HttpConnectionParametersWithExtras.OAuth.ISSUER_URI_FIELD -> issuerUriField;
                default -> authorizationUriField;
            };
            target.setInvalid(true);
            target.setErrorMessage(message);
        });
        return errors.isEmpty();
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String nullToBlank(String s) {
        return s == null ? "" : s;
    }

    private static boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static List<String> parseScopes(String csv) {
        if (csv == null || csv.isBlank()) return Collections.emptyList();
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}
