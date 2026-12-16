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
package org.springaicommunity.playground.webui.tool;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.theme.lumo.LumoUtility;
import org.springaicommunity.playground.service.secret.SecretValues;

import java.util.Map;
import java.util.function.Consumer;

public class StaticVariableForm extends HorizontalLayout {

    static final String SHOW_TOOLTIP = "Show value";
    static final String HIDE_TOOLTIP = "Hide value";
    static final String MASK_SCRIPT = "if (this.inputElement) this.inputElement.style.webkitTextSecurity = $0";

    private final TextField keyField = new TextField();
    private final TextField valueField = new TextField();
    private final Button revealButton = new Button(VaadinIcon.EYE.create());
    private final Button addButton = new Button(VaadinIcon.PLUS.create());
    private final Button deleteButton = new Button(VaadinIcon.TRASH.create());
    private final Span indexLabel = new Span();
    private boolean revealed;

    public StaticVariableForm(int index, Consumer<StaticVariableForm> onRemove, Runnable onAdd) {

        setWidthFull();
        setAlignItems(Alignment.CENTER);
        setSpacing(true);

        this.indexLabel.setWidth("30px");
        this.indexLabel.addClassNames(LumoUtility.FontWeight.MEDIUM);
        this.indexLabel.getStyle().set("text-align", "right");
        updateIndex(index);

        this.keyField.setPlaceholder("variableName");
        this.keyField.setWidth("200px");
        this.keyField.addValueChangeListener(e -> refreshSecrecy());

        this.valueField.setPlaceholder("Enter value or ${ENV_VAR} to use environment variable");
        this.valueField.setWidthFull();
        this.valueField.addValueChangeListener(e -> refreshSecrecy());
        this.revealButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ICON);
        this.revealButton.setTooltipText(SHOW_TOOLTIP);
        this.revealButton.addClickListener(e -> toggleReveal());
        this.valueField.setSuffixComponent(this.revealButton);
        this.valueField.addAttachListener(e -> refreshSecrecy());

        this.addButton.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_PRIMARY);
        this.addButton.setTooltipText("Add new static variable");
        this.addButton.addClickListener(e -> onAdd.run());

        this.deleteButton.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ERROR);
        this.deleteButton.setTooltipText("Remove this variable");
        this.deleteButton.addClickListener(e -> onRemove.accept(this));

        add(this.indexLabel, this.keyField, this.valueField, this.deleteButton, this.addButton);

        updateButtons(true, false);
        refreshSecrecy();
    }

    public void updateIndex(int index) {
        this.indexLabel.setText(index + ".");
    }

    public void setAddButtonVisible(boolean visible) {
        this.addButton.setVisible(visible);
    }

    public void setDeleteButtonVisible(boolean visible) {
        this.deleteButton.setVisible(visible);
    }

    private void updateButtons(boolean addVisible, boolean deleteVisible) {
        this.addButton.setVisible(addVisible);
        this.deleteButton.setVisible(deleteVisible);
    }

    public String getKey() {
        return this.keyField.getValue().trim();
    }

    public String getValue() {
        return this.valueField.getValue();
    }

    public boolean isEmpty() {
        return this.keyField.isEmpty() && this.valueField.isEmpty();
    }

    public void update(Map.Entry<String, String> entry) {
        this.keyField.setValue(entry.getKey());
        this.valueField.setValue(entry.getValue());
    }

    public void setKeyPlaceholder(String placeholder) {
        this.keyField.setPlaceholder(placeholder);
    }

    public void setValuePlaceholder(String placeholder) {
        this.valueField.setPlaceholder(placeholder);
    }

    public boolean secret() {
        String key = getKey();
        String value = getValue();
        return SecretValues.literalSecretHeader(key, value) || SecretValues.literalSecretVariable(key, value);
    }

    public boolean masked() {
        return secret() && !this.revealed;
    }

    private void toggleReveal() {
        this.revealed = !this.revealed;
        refreshSecrecy();
    }

    private void refreshSecrecy() {
        boolean secret = secret();
        this.revealButton.setVisible(secret);
        this.revealButton.setIcon((this.revealed ? VaadinIcon.EYE_SLASH : VaadinIcon.EYE).create());
        this.revealButton.setTooltipText(this.revealed ? HIDE_TOOLTIP : SHOW_TOOLTIP);
        this.valueField.getElement().executeJs(MASK_SCRIPT, masked() ? "disc" : "none");
    }

}
