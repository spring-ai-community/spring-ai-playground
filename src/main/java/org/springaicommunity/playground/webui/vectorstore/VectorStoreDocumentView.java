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
package org.springaicommunity.playground.webui.vectorstore;

import com.vaadin.flow.component.ModalityMode;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.dialog.DialogVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.listbox.MultiSelectListBox;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.theme.lumo.LumoUtility;
import org.springaicommunity.playground.service.vectorstore.RagPipeline;
import org.springaicommunity.playground.service.vectorstore.RagPipelineService;
import org.springaicommunity.playground.service.vectorstore.VectorStoreDocumentInfo;
import org.springaicommunity.playground.service.vectorstore.ConfiguredKnowledgeLoader;
import org.springaicommunity.playground.service.vectorstore.OfflineEtlPipelineService;
import org.springaicommunity.playground.webui.VaadinUtils;
import org.springaicommunity.playground.webui.common.WorkspaceSidebar;
import org.springframework.ai.document.Document;

import java.beans.PropertyChangeSupport;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.springaicommunity.playground.webui.vectorstore.VectorStoreView.DOCUMENTS_DELETE_EVENT;
import static org.springaicommunity.playground.webui.vectorstore.VectorStoreView.DOCUMENT_ADDING_EVENT;
import static org.springaicommunity.playground.webui.vectorstore.VectorStoreView.DOCUMENT_SELECTING_EVENT;

public class VectorStoreDocumentView extends WorkspaceSidebar implements BeforeEnterObserver {

    private final OfflineEtlPipelineService offlineEtlPipelineService;
    private final RagPipelineService ragPipelineService;
    private final ConfiguredKnowledgeLoader knowledgeLoader;
    private final Div declaredProblems = new Div();
    private final MultiSelectListBox<VectorStoreDocumentInfo> documentListBox;
    private final PropertyChangeSupport documentInfoChangeSupport;
    private Runnable onSelectionStart;

    public VectorStoreDocumentView(OfflineEtlPipelineService offlineEtlPipelineService,
            RagPipelineService ragPipelineService, ConfiguredKnowledgeLoader knowledgeLoader,
            PropertyChangeSupport documentInfoChangeSupport) {
        super("Documents");
        this.documentInfoChangeSupport = documentInfoChangeSupport;
        this.offlineEtlPipelineService = offlineEtlPipelineService;
        this.ragPipelineService = ragPipelineService;
        this.knowledgeLoader = knowledgeLoader;

        addHeaderIcon(VaadinIcon.CLOSE, "Delete", e -> deleteDocument());
        addHeaderIcon(VaadinIcon.PENCIL, "Edit", e -> editDocument());

        this.documentListBox = new MultiSelectListBox<>();
        this.documentListBox.addClassName("custom-list-box");
        this.documentListBox.setWidthFull();
        this.documentListBox.addClassNames(LumoUtility.Whitespace.NOWRAP);
        this.documentListBox.getStyle().set("overflow-x", "hidden");
        this.documentListBox.setRenderer(new ComponentRenderer<>(documentInfo -> {
            HorizontalLayout row = new HorizontalLayout();
            row.setAlignItems(Alignment.CENTER);

            Span title = listItemText(documentInfo.title());
            title.getElement().setAttribute("title",
                    LocalDateTime.ofInstant(Instant.ofEpochMilli(documentInfo.createTimestamp()),
                            ZoneId.systemDefault()).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            row.add(title);
            if (!this.knowledgeLoader.managesDocument(documentInfo.title())) return title;
            row.add(VectorStoreView.managedBadge(ConfiguredKnowledgeLoader.DOCUMENTS_PROPERTY));
            row.setWidthFull();
            return row;
        }));
        this.documentListBox.addValueChangeListener(event -> {
            Set<VectorStoreDocumentInfo> newValue = event.getValue();
            if (Objects.isNull(newValue) || newValue.isEmpty()) return;
            if (Objects.nonNull(this.onSelectionStart)) this.onSelectionStart.run();
            this.documentInfoChangeSupport.firePropertyChange(DOCUMENT_SELECTING_EVENT,
                    event.getOldValue(), newValue);
        });

        this.declaredProblems.setWidthFull();
        Div content = new Div(this.declaredProblems, this.documentListBox);
        content.setWidthFull();
        setSidebarContent(content);
    }

    private void renderDeclaredProblems() {
        this.declaredProblems.removeAll();
        this.knowledgeLoader.problems().forEach((name, problem) -> {
            Span line = new Span("Declared in configuration, " + problem + ": " + name);
            line.addClassNames(LumoUtility.Display.BLOCK, LumoUtility.FontSize.XSMALL, LumoUtility.TextColor.ERROR);
            line.getStyle().set("padding", "var(--lumo-space-xs) var(--lumo-space-m)");
            this.declaredProblems.add(line);
        });
    }

    private boolean managedByConfiguration(Set<VectorStoreDocumentInfo> selectedItems) {
        if (selectedItems.stream().noneMatch(info -> this.knowledgeLoader.managesDocument(info.title()))) return false;
        VaadinUtils.showInfoNotification("Managed by configuration: edit "
                + ConfiguredKnowledgeLoader.DOCUMENTS_PROPERTY + " and restart to change it");
        return true;
    }

    public Set<VectorStoreDocumentInfo> getSelectedDocumentInfos() {
        return this.documentListBox.getSelectedItems();
    }

    public void setOnSelectionStart(Runnable onSelectionStart) {
        this.onSelectionStart = onSelectionStart;
    }

    public void clearSelection() {
        VaadinUtils.getUi(this).access(this.documentListBox::clear);
    }

    private void editDocument() {
        Set<VectorStoreDocumentInfo> selectedItems = this.documentListBox.getSelectedItems();
        if (selectedItems.isEmpty() || managedByConfiguration(selectedItems))
            return;
        VectorStoreDocumentInfo documentInfo =
                selectedItems.stream().sorted(Comparator.comparingLong(VectorStoreDocumentInfo::updateTimestamp))
                        .toList().getFirst();
        Dialog dialog = VaadinUtils.headerDialog("Edit: " + documentInfo.title());
        dialog.setModality(ModalityMode.STRICT);
        dialog.setResizable(true);
        dialog.addThemeVariants(DialogVariant.LUMO_NO_PADDING);
        VerticalLayout dialogLayout = new VerticalLayout();
        dialogLayout.setWidthFull();
        dialogLayout.setAlignItems(FlexComponent.Alignment.STRETCH);
        dialog.add(dialogLayout);

        TextField titleTextField = new TextField("Title");
        titleTextField.setWidthFull();
        titleTextField.setValue(documentInfo.title());
        titleTextField.addFocusListener(event -> titleTextField.getElement().executeJs("this.inputElement.select();"));
        dialogLayout.add(titleTextField);

        TextField descriptionTextField = new TextField("Description");
        descriptionTextField.setWidthFull();
        descriptionTextField.setMaxLength(VectorStoreDocumentInfo.MAX_DESCRIPTION_LENGTH);
        descriptionTextField.setHelperText("Short note shown in pipeline document selection.");
        descriptionTextField.setValue(documentInfo.description() == null ? "" : documentInfo.description());
        dialogLayout.add(descriptionTextField);

        Button saveButton = new Button("Save", e -> {
            String descValue = descriptionTextField.getValue();
            String description = descValue == null || descValue.isBlank() ? null : descValue.trim();
            if (this.offlineEtlPipelineService.updateIndexedDocumentInfo(documentInfo.docInfoId(),
                    titleTextField.getValue(), description).isEmpty())
                VaadinUtils.showInfoNotification("This document was deleted elsewhere; nothing was saved");
            this.updateDocumentContent();
            dialog.close();
        });
        saveButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        saveButton.getStyle().set("margin-right", "auto");
        dialog.getFooter().add(saveButton);

        dialog.open();
        titleTextField.focus();
    }

    private void deleteDocument() {
        Set<VectorStoreDocumentInfo> selectedItems = this.documentListBox.getSelectedItems();
        if (selectedItems.isEmpty() || managedByConfiguration(selectedItems))
            return;

        String headerTitle = String.format("Delete: %s%s (%d chunks)",
                selectedItems.stream().map(VectorStoreDocumentInfo::title).findFirst().orElse(""),
                selectedItems.size() > 1 ? String.format(" %d more", selectedItems.size() - 1) : "",
                selectedItems.stream().map(VectorStoreDocumentInfo::documentListSupplier).map(Supplier::get)
                        .mapToInt(List::size).sum());
        Dialog dialog = VaadinUtils.headerDialog(headerTitle);
        dialog.setModality(ModalityMode.STRICT);
        dialog.add("Are you sure you want to delete this permanently?");
        List<RagPipeline> scopedBy = this.ragPipelineService.referencing(selectedItems.stream()
                .map(VectorStoreDocumentInfo::docInfoId).collect(Collectors.toSet()));
        if (!scopedBy.isEmpty()) {
            Span scopeWarning = new Span("Scoped by pipeline: "
                    + scopedBy.stream().map(RagPipeline::name).collect(Collectors.joining(", "))
                    + ". Deleted documents stay in that scope but stop matching; edit or delete the pipeline "
                    + "separately.");
            scopeWarning.addClassNames(LumoUtility.Display.BLOCK,
                    LumoUtility.TextColor.ERROR,
                    LumoUtility.FontSize.SMALL);
            scopeWarning.getStyle().set("margin-top", "0.5rem");
            dialog.add(scopeWarning);
        }

        Button deleteButton = new Button("Delete", e -> {
            for (VectorStoreDocumentInfo documentInfo : selectedItems)
                this.offlineEtlPipelineService.deleteDocumentIfIndexed(documentInfo.docInfoId());
            this.updateDocumentContent();
            this.documentInfoChangeSupport.firePropertyChange(DOCUMENTS_DELETE_EVENT, null, selectedItems);
            dialog.close();
        });
        deleteButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_ERROR);
        deleteButton.getStyle().set("margin-right", "auto");
        deleteButton.focus();
        dialog.getFooter().add(deleteButton);

        dialog.open();
    }

    public void addDocumentContent(List<String> fileNames, Map<String, List<Document>> uploadedDocumentItems) {
        addDocumentContent(fileNames, uploadedDocumentItems, null, null);
    }

    public void addDocumentContent(List<String> fileNames, Map<String, List<Document>> uploadedDocumentItems,
            String title, String description) {
        documentsAdded(this.offlineEtlPipelineService.ingest(
                new OfflineEtlPipelineService.IngestRequest(fileNames, uploadedDocumentItems, title, description)));
    }

    public void documentsAdded(List<VectorStoreDocumentInfo> newDocumentInfos) {
        updateDocumentContent();
        this.documentInfoChangeSupport.firePropertyChange(DOCUMENT_ADDING_EVENT, null, newDocumentInfos);
    }

    private void updateDocumentContent() {
        VaadinUtils.getUi(this).access(() -> {
            renderDeclaredProblems();
            this.documentListBox.removeAll();
            this.documentListBox.setItems(this.offlineEtlPipelineService.getVisibleDocumentList());
        });
    }

    @Override
    public void beforeEnter(BeforeEnterEvent beforeEnterEvent) {
        updateDocumentContent();
    }
}
