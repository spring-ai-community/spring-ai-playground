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
package org.springaicommunity.playground.webui.chat;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ModalityMode;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.theme.lumo.LumoUtility;
import org.springaicommunity.playground.service.tool.HumanQuestion;
import org.springaicommunity.playground.service.tool.UserChoiceAnswer;
import org.springaicommunity.playground.service.tool.UserChoiceQuestion;
import org.springaicommunity.playground.webui.CountdownLabel;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

final class ChatUserChoiceDialog {

    static final String DEFAULT_HEADER = "Question from the assistant";
    static final String SUBMIT_LABEL = "Submit";
    static final String SKIP_LABEL = "Skip";
    static final String OTHER_LABEL = "Other";
    static final String OTHER_DESCRIPTION = "Type your own answer";
    static final String OTHER_PLACEHOLDER = "Your answer";

    record Choice(HumanQuestion.Option option, boolean other) {

        String label() {
            return this.other ? OTHER_LABEL : this.option.label();
        }

        String description() {
            return this.other ? OTHER_DESCRIPTION : this.option.description();
        }
    }

    private ChatUserChoiceDialog() {
    }

    static Dialog open(UserChoiceQuestion question, CompletableFuture<UserChoiceAnswer> answer,
            Duration remaining) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(question.header() == null ? DEFAULT_HEADER : question.header());
        dialog.setModality(ModalityMode.STRICT);
        dialog.setCloseOnEsc(false);
        dialog.setCloseOnOutsideClick(false);
        dialog.setWidth("min(32rem, 92vw)");

        List<Choice> choices = choicesOf(question);
        TextField otherField = otherField();
        Button submit = new Button(SUBMIT_LABEL);
        submit.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        submit.setEnabled(false);

        Span text = new Span(question.question());
        text.addClassNames(LumoUtility.FontSize.SMALL, LumoUtility.Whitespace.PRE_WRAP);
        VerticalLayout body = new VerticalLayout(text);
        body.setPadding(false);
        body.setSpacing(true);

        Supplier<Collection<Choice>> picked;
        if (question.multiSelect()) {
            CheckboxGroup<Choice> group = new CheckboxGroup<>();
            group.setItems(choices);
            group.setRenderer(new ComponentRenderer<>(ChatUserChoiceDialog::choiceLabel));
            group.addThemeName("vertical");
            body.add(group);
            picked = group::getValue;
            group.addValueChangeListener(e -> refresh(picked.get(), otherField, submit));
        } else {
            RadioButtonGroup<Choice> group = new RadioButtonGroup<>();
            group.setItems(choices);
            group.setRenderer(new ComponentRenderer<>(ChatUserChoiceDialog::choiceLabel));
            group.addThemeName("vertical");
            body.add(group);
            picked = () -> group.getValue() == null ? Set.of() : Set.of(group.getValue());
            group.addValueChangeListener(e -> refresh(picked.get(), otherField, submit));
        }
        if (question.allowOther()) {
            body.add(otherField);
            otherField.addValueChangeListener(e -> refresh(picked.get(), otherField, submit));
        }
        dialog.add(body);

        submit.addClickListener(e -> {
            answer.complete(answerOf(choices, picked.get(), otherField));
            dialog.close();
        });
        Button skip = skipWithCountdown(remaining, () -> {
            answer.complete(UserChoiceAnswer.of(UserChoiceAnswer.Outcome.DISMISSED));
            dialog.close();
        });
        dialog.getFooter().add(skip, submit);
        dialog.addOpenedChangeListener(e -> {
            if (!e.isOpened() && !answer.isDone())
                answer.complete(UserChoiceAnswer.of(UserChoiceAnswer.Outcome.DISMISSED));
        });
        dialog.open();
        return dialog;
    }

    private static List<Choice> choicesOf(UserChoiceQuestion question) {
        List<Choice> choices = new ArrayList<>();
        question.options().stream()
                .filter(option -> !question.allowOther() || !OTHER_LABEL.equalsIgnoreCase(option.label().strip()))
                .forEach(option -> choices.add(new Choice(option, false)));
        if (question.allowOther()) choices.add(new Choice(null, true));
        return choices;
    }

    private static TextField otherField() {
        TextField field = new TextField();
        field.setPlaceholder(OTHER_PLACEHOLDER);
        field.setMaxLength(UserChoiceQuestion.MAX_OTHER_CHARS);
        field.setWidthFull();
        field.setVisible(false);
        field.setValueChangeMode(ValueChangeMode.EAGER);
        return field;
    }

    private static void refresh(Collection<Choice> picked, TextField otherField, Button submit) {
        boolean otherPicked = picked.stream().anyMatch(Choice::other);
        otherField.setVisible(otherPicked);
        if (otherPicked) otherField.focus();
        boolean otherReady = !otherPicked || !otherField.getValue().isBlank();
        submit.setEnabled(!picked.isEmpty() && otherReady);
    }

    private static UserChoiceAnswer answerOf(List<Choice> choices, Collection<Choice> picked,
            TextField otherField) {
        List<String> selected = choices.stream()
                .filter(choice -> !choice.other() && picked.contains(choice))
                .map(Choice::label).toList();
        boolean otherPicked = picked.stream().anyMatch(Choice::other);
        return UserChoiceAnswer.answered(selected, otherPicked ? otherField.getValue().strip() : null);
    }

    private static Component choiceLabel(Choice choice) {
        Div label = new Div();
        Span title = new Span(choice.label());
        title.addClassNames(LumoUtility.FontWeight.MEDIUM);
        label.add(title);
        String description = choice.description();
        if (description != null && !description.isBlank()) {
            Span detail = new Span(description);
            detail.addClassNames(LumoUtility.Display.BLOCK,
                    LumoUtility.FontSize.XSMALL,
                    LumoUtility.TextColor.SECONDARY);
            label.add(detail);
        }
        return label;
    }

    private static Button skipWithCountdown(Duration remaining, Runnable onSkip) {
        CountdownLabel countdown = new CountdownLabel(remaining, " left");
        countdown.getStyle().set("margin-left", "0.6em");
        Button skip = new Button(SKIP_LABEL, countdown, e -> onSkip.run());
        skip.setIconAfterText(true);
        skip.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        return skip;
    }
}
