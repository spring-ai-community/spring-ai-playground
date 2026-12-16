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

import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.theme.lumo.LumoUtility;
import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.tool.HumanQuestion;
import org.springaicommunity.playground.service.tool.UserChoiceAnswer;
import org.springaicommunity.playground.service.tool.UserChoiceQuestion;
import org.springaicommunity.playground.webui.CountdownLabel;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ChatUserChoiceDialogTest extends SpringBrowserlessTest {

    private static final UserChoiceQuestion CHART_QUESTION = new UserChoiceQuestion("Chart type", "Which chart?",
            List.of(new HumanQuestion.Option("Bar chart", "Compare quarters"),
                    new HumanQuestion.Option("Line chart", null)), false, false);

    @Test
    void pickingAnOptionReturnsItsLabel() throws Exception {
        ChatHumanQuestionHandler handler = new ChatHumanQuestionHandler(UI.getCurrent(), 60);
        CompletableFuture<UserChoiceAnswer> answer =
                CompletableFuture.supplyAsync(() -> handler.askChoice(CHART_QUESTION));
        Dialog dialog = awaitDialog("Chart type");
        Button submit = button(dialog, ChatUserChoiceDialog.SUBMIT_LABEL);
        assertThat(submit.isEnabled()).isFalse();

        RadioButtonGroup<ChatUserChoiceDialog.Choice> group = $(RadioButtonGroup.class, dialog).single();
        group.setValue(choice(group.getListDataView().getItems().toList(), "Line chart"));
        assertThat(submit.isEnabled()).isTrue();
        test(submit).click();

        UserChoiceAnswer result = answer.get(10, TimeUnit.SECONDS);
        assertThat(result.outcome()).isEqualTo(UserChoiceAnswer.Outcome.ANSWERED);
        assertThat(result.selected()).containsExactly("Line chart");
        assertThat(result.otherText()).isNull();
    }

    @Test
    void multiSelectWithOtherRequiresTheFreeText() throws Exception {
        ChatHumanQuestionHandler handler = new ChatHumanQuestionHandler(UI.getCurrent(), 60);
        UserChoiceQuestion question = new UserChoiceQuestion(null, "Which formats?",
                List.of(new HumanQuestion.Option("CSV", null), new HumanQuestion.Option("JSON", null),
                        new HumanQuestion.Option("XML", null)), true, true);
        CompletableFuture<UserChoiceAnswer> answer = CompletableFuture.supplyAsync(() -> handler.askChoice(question));
        Dialog dialog = awaitDialog(ChatUserChoiceDialog.DEFAULT_HEADER);
        Button submit = button(dialog, ChatUserChoiceDialog.SUBMIT_LABEL);
        TextField otherField = descendants(dialog).filter(TextField.class::isInstance).map(TextField.class::cast)
                .findFirst().orElseThrow();
        assertThat(otherField.isVisible()).isFalse();

        CheckboxGroup<ChatUserChoiceDialog.Choice> group = $(CheckboxGroup.class, dialog).single();
        List<ChatUserChoiceDialog.Choice> items = group.getListDataView().getItems().toList();
        assertThat(items).extracting(ChatUserChoiceDialog.Choice::label)
                .containsExactly("CSV", "JSON", "XML", ChatUserChoiceDialog.OTHER_LABEL);
        group.setValue(Set.of(choice(items, "XML"), choice(items, "CSV"), choice(items, "Other")));
        assertThat(otherField.isVisible()).isTrue();
        assertThat(submit.isEnabled()).isFalse();
        otherField.setValue("Parquet");
        assertThat(submit.isEnabled()).isTrue();
        test(submit).click();

        UserChoiceAnswer result = answer.get(10, TimeUnit.SECONDS);
        assertThat(result.selected()).containsExactly("CSV", "XML");
        assertThat(result.otherText()).isEqualTo("Parquet");
    }

    @Test
    void anOptionTheModelCallsOtherIsShownOnceWhenFreeTextIsAllowed() throws Exception {
        ChatHumanQuestionHandler handler = new ChatHumanQuestionHandler(UI.getCurrent(), 60);
        UserChoiceQuestion question = new UserChoiceQuestion("Food", "Which food?",
                List.of(new HumanQuestion.Option("Seafood", null), new HumanQuestion.Option("Tofu", null),
                        new HumanQuestion.Option(" other ", "Something else")), false, true);
        CompletableFuture<UserChoiceAnswer> answer = CompletableFuture.supplyAsync(() -> handler.askChoice(question));
        Dialog dialog = awaitDialog("Food");

        RadioButtonGroup<ChatUserChoiceDialog.Choice> group = $(RadioButtonGroup.class, dialog).single();
        List<ChatUserChoiceDialog.Choice> items = group.getListDataView().getItems().toList();
        assertThat(items).extracting(ChatUserChoiceDialog.Choice::label)
                .containsExactly("Seafood", "Tofu", ChatUserChoiceDialog.OTHER_LABEL);
        assertThat(items.get(2).other()).isTrue();
        test(button(dialog, ChatUserChoiceDialog.SKIP_LABEL)).click();
        assertThat(answer.get(10, TimeUnit.SECONDS).outcome()).isEqualTo(UserChoiceAnswer.Outcome.DISMISSED);
    }

    @Test
    void anOptionTheModelCallsOtherStaysWhenFreeTextIsOff() throws Exception {
        ChatHumanQuestionHandler handler = new ChatHumanQuestionHandler(UI.getCurrent(), 60);
        UserChoiceQuestion question = new UserChoiceQuestion("Food", "Which food?",
                List.of(new HumanQuestion.Option("Seafood", null), new HumanQuestion.Option("Other", null)),
                false, false);
        CompletableFuture<UserChoiceAnswer> answer = CompletableFuture.supplyAsync(() -> handler.askChoice(question));
        Dialog dialog = awaitDialog("Food");

        RadioButtonGroup<ChatUserChoiceDialog.Choice> group = $(RadioButtonGroup.class, dialog).single();
        List<ChatUserChoiceDialog.Choice> items = group.getListDataView().getItems().toList();
        assertThat(items).extracting(ChatUserChoiceDialog.Choice::label).containsExactly("Seafood", "Other");
        group.setValue(items.get(1));
        test(button(dialog, ChatUserChoiceDialog.SUBMIT_LABEL)).click();
        assertThat(answer.get(10, TimeUnit.SECONDS).selected()).containsExactly("Other");
    }

    @Test
    void skipDismissesTheQuestionAndShowsTheCountdown() throws Exception {
        ChatHumanQuestionHandler handler = new ChatHumanQuestionHandler(UI.getCurrent(), 125);
        CompletableFuture<UserChoiceAnswer> answer =
                CompletableFuture.supplyAsync(() -> handler.askChoice(CHART_QUESTION));
        Dialog dialog = awaitDialog("Chart type");
        Button skip = button(dialog, ChatUserChoiceDialog.SKIP_LABEL);
        CountdownLabel countdown = $(CountdownLabel.class, dialog).single();
        assertThat(countdown.getText()).isEqualTo("2:05 left");
        assertThat(countdown.getParent()).isPresent().get().isSameAs(skip);

        test(skip).click();

        assertThat(answer.get(10, TimeUnit.SECONDS).outcome()).isEqualTo(UserChoiceAnswer.Outcome.DISMISSED);
    }

    @Test
    void noAnswerWithinTheWaitTimesOutAndALateAnswerIsIgnored() throws Exception {
        ChatHumanQuestionHandler handler = new ChatHumanQuestionHandler(UI.getCurrent(), 1);
        CompletableFuture<UserChoiceAnswer> answer =
                CompletableFuture.supplyAsync(() -> handler.askChoice(CHART_QUESTION));
        Dialog dialog = awaitDialog("Chart type");
        RadioButtonGroup<ChatUserChoiceDialog.Choice> group = $(RadioButtonGroup.class, dialog).single();
        group.setValue(choice(group.getListDataView().getItems().toList(), "Bar chart"));
        Button submit = button(dialog, ChatUserChoiceDialog.SUBMIT_LABEL);

        UserChoiceAnswer result = answer.get(10, TimeUnit.SECONDS);
        assertThat(result.outcome()).isEqualTo(UserChoiceAnswer.Outcome.TIMED_OUT);
        test(submit).click();

        assertThat(answer.get()).isSameAs(result);
        assertThat(result.selected()).isEmpty();
        awaitClosed(() -> $(Dialog.class).all().stream().noneMatch(Dialog::isOpened));
    }

    @Test
    void stoppingTheResponseCancelsThePendingQuestion() throws Exception {
        ChatHumanQuestionHandler handler = new ChatHumanQuestionHandler(UI.getCurrent(), 60);
        CompletableFuture<UserChoiceAnswer> answer =
                CompletableFuture.supplyAsync(() -> handler.askChoice(CHART_QUESTION));
        awaitDialog("Chart type");

        handler.cancelPending();

        assertThat(answer.get(10, TimeUnit.SECONDS).outcome()).isEqualTo(UserChoiceAnswer.Outcome.CANCELLED);
    }

    @Test
    void closingTheDialogAnyOtherWayCountsAsDismissed() throws Exception {
        ChatHumanQuestionHandler handler = new ChatHumanQuestionHandler(UI.getCurrent(), 60);
        CompletableFuture<UserChoiceAnswer> answer =
                CompletableFuture.supplyAsync(() -> handler.askChoice(CHART_QUESTION));
        Dialog dialog = awaitDialog("Chart type");

        dialog.close();

        assertThat(answer.get(10, TimeUnit.SECONDS).outcome()).isEqualTo(UserChoiceAnswer.Outcome.DISMISSED);
    }

    @Test
    void singleSelectWithOtherReturnsOnlyTheFreeText() throws Exception {
        ChatHumanQuestionHandler handler = new ChatHumanQuestionHandler(UI.getCurrent(), 60);
        UserChoiceQuestion question = new UserChoiceQuestion("Chart type", "Which chart?",
                List.of(new HumanQuestion.Option("Bar chart", null), new HumanQuestion.Option("Line chart", null)),
                false, true);
        CompletableFuture<UserChoiceAnswer> answer = CompletableFuture.supplyAsync(() -> handler.askChoice(question));
        Dialog dialog = awaitDialog("Chart type");
        Button submit = button(dialog, ChatUserChoiceDialog.SUBMIT_LABEL);
        TextField otherField = descendants(dialog).filter(TextField.class::isInstance).map(TextField.class::cast)
                .findFirst().orElseThrow();

        RadioButtonGroup<ChatUserChoiceDialog.Choice> group = $(RadioButtonGroup.class, dialog).single();
        List<ChatUserChoiceDialog.Choice> items = group.getListDataView().getItems().toList();
        assertThat(items).extracting(ChatUserChoiceDialog.Choice::label)
                .containsExactly("Bar chart", "Line chart", ChatUserChoiceDialog.OTHER_LABEL);
        group.setValue(choice(items, ChatUserChoiceDialog.OTHER_LABEL));
        assertThat(otherField.isVisible()).isTrue();
        assertThat(submit.isEnabled()).isFalse();
        otherField.setValue("   ");
        assertThat(submit.isEnabled()).isFalse();
        otherField.setValue(" Scatter plot ");
        assertThat(submit.isEnabled()).isTrue();
        test(submit).click();

        UserChoiceAnswer result = answer.get(10, TimeUnit.SECONDS);
        assertThat(result.outcome()).isEqualTo(UserChoiceAnswer.Outcome.ANSWERED);
        assertThat(result.selected()).isEmpty();
        assertThat(result.otherText()).isEqualTo("Scatter plot");
    }

    @Test
    void untickingOtherHidesTheFieldAndReenablesSubmit() throws Exception {
        ChatHumanQuestionHandler handler = new ChatHumanQuestionHandler(UI.getCurrent(), 60);
        UserChoiceQuestion question = new UserChoiceQuestion("Formats", "Which formats?",
                List.of(new HumanQuestion.Option("CSV", null), new HumanQuestion.Option("JSON", null)), true, true);
        CompletableFuture<UserChoiceAnswer> answer = CompletableFuture.supplyAsync(() -> handler.askChoice(question));
        Dialog dialog = awaitDialog("Formats");
        Button submit = button(dialog, ChatUserChoiceDialog.SUBMIT_LABEL);
        TextField otherField = descendants(dialog).filter(TextField.class::isInstance).map(TextField.class::cast)
                .findFirst().orElseThrow();
        CheckboxGroup<ChatUserChoiceDialog.Choice> group = $(CheckboxGroup.class, dialog).single();
        List<ChatUserChoiceDialog.Choice> items = group.getListDataView().getItems().toList();

        group.setValue(Set.of(choice(items, "CSV"), choice(items, ChatUserChoiceDialog.OTHER_LABEL)));
        assertThat(otherField.isVisible()).isTrue();
        assertThat(submit.isEnabled()).isFalse();
        group.setValue(Set.of(choice(items, "CSV")));
        assertThat(otherField.isVisible()).isFalse();
        assertThat(submit.isEnabled()).isTrue();
        test(submit).click();

        UserChoiceAnswer result = answer.get(10, TimeUnit.SECONDS);
        assertThat(result.selected()).containsExactly("CSV");
        assertThat(result.otherText()).isNull();
    }

    @Test
    void optionDescriptionsRenderUnderTheirLabels() throws Exception {
        ChatHumanQuestionHandler handler = new ChatHumanQuestionHandler(UI.getCurrent(), 60);
        UserChoiceQuestion question = new UserChoiceQuestion("Chart type", "Which chart?",
                List.of(new HumanQuestion.Option("Bar chart", "Compare quarters"),
                        new HumanQuestion.Option("Line chart", "  ")), false, true);
        CompletableFuture<UserChoiceAnswer> answer = CompletableFuture.supplyAsync(() -> handler.askChoice(question));
        Dialog dialog = awaitDialog("Chart type");

        List<Div> labels = $(Div.class, dialog).all();
        assertThat(labels).extracting(ChatUserChoiceDialogTest::spanTexts).containsExactly(
                List.of("Bar chart", "Compare quarters"),
                List.of("Line chart"),
                List.of(ChatUserChoiceDialog.OTHER_LABEL, "Type your own answer"));
        Span description = $(Span.class, labels.getFirst()).all().getLast();
        assertThat(description.getClassNames()).contains(LumoUtility.Display.BLOCK);
        test(button(dialog, ChatUserChoiceDialog.SKIP_LABEL)).click();

        assertThat(answer.get(10, TimeUnit.SECONDS).outcome()).isEqualTo(UserChoiceAnswer.Outcome.DISMISSED);
    }

    @Test
    void choiceIsUnavailableWhenTheDialogCannotBeOpened() {
        ChatHumanQuestionHandler handler = new ChatHumanQuestionHandler(new UI(), 60);

        assertThat(handler.askChoice(CHART_QUESTION).outcome()).isEqualTo(UserChoiceAnswer.Outcome.UNAVAILABLE);
    }

    private static List<String> spanTexts(Div label) {
        return label.getChildren().filter(Span.class::isInstance).map(Span.class::cast).map(Span::getText).toList();
    }

    private static ChatUserChoiceDialog.Choice choice(List<ChatUserChoiceDialog.Choice> items, String label) {
        return items.stream().filter(item -> item.label().equals(label)).findFirst().orElseThrow();
    }

    private static Stream<Component> descendants(Component root) {
        return root.getChildren().flatMap(child -> Stream.concat(Stream.of(child), descendants(child)));
    }

    private Button button(Dialog dialog, String label) {
        return $(Button.class, dialog).withCondition(button -> label.equals(button.getText())).single();
    }

    private Dialog awaitDialog(String header) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000L;
        while (System.currentTimeMillis() < deadline) {
            roundTrip();
            Dialog found = $(Dialog.class).withCondition(dialog -> header.equals(dialog.getHeaderTitle())
                    && dialog.isOpened()).all().stream().findFirst().orElse(null);
            if (found != null) return found;
            Thread.sleep(50L);
        }
        throw new IllegalStateException("dialog did not appear");
    }

    private void awaitClosed(Supplier<Boolean> closed) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000L;
        while (System.currentTimeMillis() < deadline) {
            VaadinSession session = VaadinSession.getCurrent();
            session.getService().runPendingAccessTasks(session);
            roundTrip();
            if (closed.get()) return;
            Thread.sleep(50L);
        }
        throw new IllegalStateException("dialog did not close");
    }
}
