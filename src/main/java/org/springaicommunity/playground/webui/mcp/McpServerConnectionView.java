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

import tools.jackson.core.type.TypeReference;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.listbox.ListBox;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.shared.Tooltip;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.TextFieldVariant;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.theme.lumo.LumoUtility;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.catalog.CategoryDef;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogEntry;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogService;
import org.springaicommunity.playground.service.mcp.catalog.McpCategoryService;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpClientService.StatusEntry;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryPickService;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryPickService.PickResult;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryService;
import org.springaicommunity.playground.webui.PersistentUiDataStorage;
import org.springaicommunity.playground.webui.VaadinUtils;
import org.springaicommunity.playground.webui.common.Pills;
import org.springaicommunity.playground.webui.common.WorkspaceSidebar;
import org.springaicommunity.playground.webui.common.sidebar.CategoryGroupDetails;
import org.springaicommunity.playground.webui.common.sidebar.SidebarFilterBar;
import org.springaicommunity.playground.webui.common.sidebar.SidebarItemLayout;

import java.beans.PropertyChangeSupport;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import static org.springaicommunity.playground.webui.mcp.McpServerView.MCP_CONNECTION_SELECT_EVENT;

public class McpServerConnectionView extends WorkspaceSidebar implements BeforeEnterObserver {

    public static final String REGISTRY_SEARCH_LABEL = "Find in the MCP Registry";
    public static final String REGISTRY_GROUP_LABEL = "From MCP Registry";

    private static final String BUILTIN_KEY = "__builtin__";
    private static final String ACTIVE_KEY_PREFIX = "active::";
    private static final String CATALOG_KEY_PREFIX = "catalog::";
    private static final String REGISTRY_KEY = "registry::";

    private final PersistentUiDataStorage persistentUiDataStorage;
    private final PropertyChangeSupport mcpServerInfoChangeSupport;
    private final McpServerInfoService mcpServerInfoService;
    private final McpClientService mcpClientService;
    private final McpCategoryService mcpCategoryService;
    private final McpCatalogService mcpCatalogService;
    private final McpRegistryService mcpRegistryService;
    private final McpRegistryPickService mcpRegistryPickService;

    private final Map<String, ListBox<McpServerInfo>> mcpServerInfoListBoxMap = new LinkedHashMap<>();
    private final Set<String> ghostNames = new HashSet<>();
    private final Set<String> registryPickNames = new HashSet<>();
    private McpServerInfo selectedMcpServerInfo;

    private final SidebarFilterBar filterBar;
    private final VerticalLayout groupContainer = new VerticalLayout();

    @Override
    public void beforeEnter(BeforeEnterEvent beforeEnterEvent) {
        this.persistentUiDataStorage.loadData(McpContentView.LAST_SELECTED_MCP_CONNECTION,
                new TypeReference<SavedSelection>() {},
                savedInfo -> resolveInitialSelection(savedInfo).ifPresent(this::selectMcpConnectionContent));
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SavedSelection(McpTransportType mcpTransportType, String serverName) {

        static SavedSelection of(McpServerInfo info) {
            return new SavedSelection(info.mcpTransportType(), info.serverName());
        }
    }

    private Optional<McpServerInfo> resolveInitialSelection(SavedSelection savedInfo) {
        Optional<McpServerInfo> fromSaved = Optional.ofNullable(savedInfo)
                .filter(saved -> saved.mcpTransportType() != null && saved.serverName() != null)
                .map(saved -> this.mcpServerInfoService.getMcpServerInfos().get(saved.mcpTransportType()))
                .flatMap(list -> list.stream()
                        .filter(info -> info.serverName().equals(savedInfo.serverName()))
                        .findFirst());
        return fromSaved
                .or(() -> Optional.ofNullable(this.mcpServerInfoService.getDefaultMcpServerInfo()))
                .or(() -> this.mcpServerInfoService.getMcpServerInfos().values().stream()
                        .flatMap(List::stream).findFirst());
    }

    public McpServerConnectionView(PersistentUiDataStorage persistentUiDataStorage,
            McpServerInfoService mcpServerInfoService, McpClientService mcpClientService,
            McpCategoryService mcpCategoryService, McpCatalogService mcpCatalogService,
            McpRegistryService mcpRegistryService, McpRegistryPickService mcpRegistryPickService,
            PropertyChangeSupport mcpServerInfoChangeSupport) {
        super("MCP Server Connections");
        this.persistentUiDataStorage = persistentUiDataStorage;
        this.mcpServerInfoService = mcpServerInfoService;
        this.mcpClientService = mcpClientService;
        this.mcpCategoryService = mcpCategoryService;
        this.mcpCatalogService = mcpCatalogService;
        this.mcpRegistryService = mcpRegistryService;
        this.mcpRegistryPickService = mcpRegistryPickService;
        this.mcpServerInfoChangeSupport = mcpServerInfoChangeSupport;

        addHeaderIcon(VaadinIcon.CLOSE, "Delete Selected MCP Server", e -> deleteSelected());

        this.filterBar = new SidebarFilterBar(new SidebarFilterBar.Config(
                "Search by name, vendor…", "Categories", "Tags", 200));
        this.filterBar.setOnChange(this::renderCategoryGroups);

        setSidebarContent(buildSidebarBody());
        updateMcpConnections();

        addAttachListener(e -> {
            McpServerInfo target = this.selectedMcpServerInfo != null
                    ? this.selectedMcpServerInfo
                    : this.mcpServerInfoService.getDefaultMcpServerInfo();
            if (target == null) return;
            e.getUI().beforeClientResponse(this, ctx -> {
                ListBox<McpServerInfo> box = this.mcpServerInfoListBoxMap.get(listBoxKeyFor(target));
                if (box == null) return;
                box.clear();
                box.setValue(target);
            });
        });
    }

    private VerticalLayout buildSidebarBody() {
        this.groupContainer.setPadding(false);
        this.groupContainer.setSpacing(false);
        this.groupContainer.setWidthFull();
        this.groupContainer.addClassNames(LumoUtility.Flex.AUTO, LumoUtility.MinHeight.NONE);
        this.groupContainer.getStyle().set("gap", "0");

        VerticalLayout body = new VerticalLayout(this.filterBar);
        if (this.mcpRegistryService.enabled()) body.add(buildRegistrySearch());
        body.add(verticalScroller(this.groupContainer));
        body.setPadding(false);
        body.setSpacing(false);
        body.setSizeFull();
        body.addClassNames(LumoUtility.MinHeight.NONE);
        body.getStyle().set("gap", "0")
                .set("overflow-x", "hidden");
        return body;
    }

    private VerticalLayout buildRegistrySearch() {
        Span label = new Span(REGISTRY_SEARCH_LABEL);
        label.addClassNames(LumoUtility.FontSize.XSMALL, LumoUtility.FontWeight.SEMIBOLD,
                LumoUtility.TextColor.SECONDARY);
        label.getStyle().set("text-transform", "uppercase").set("letter-spacing", "0.06em");

        TextField queryField = new TextField();
        queryField.setPlaceholder("Server name, e.g. weather");
        queryField.setClearButtonVisible(true);
        queryField.addThemeVariants(TextFieldVariant.LUMO_SMALL);
        queryField.setWidthFull();
        queryField.getElement().setAttribute("aria-label", REGISTRY_SEARCH_LABEL);
        Button searchButton = new Button(VaadinIcon.SEARCH.create(),
                event -> openRegistrySearch(queryField.getValue()));
        searchButton.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_PRIMARY);
        searchButton.setTooltipText(REGISTRY_SEARCH_LABEL);
        searchButton.getElement().setAttribute("aria-label", REGISTRY_SEARCH_LABEL);
        queryField.addKeyPressListener(Key.ENTER, event -> openRegistrySearch(queryField.getValue()));

        HorizontalLayout row = new HorizontalLayout(queryField, searchButton);
        row.setWidthFull();
        row.setSpacing(false);
        row.addClassNames(LumoUtility.Gap.XSMALL);
        row.setAlignItems(FlexComponent.Alignment.CENTER);
        row.setFlexGrow(1, queryField);

        Span hint = new Span("A server you add goes to Inactive MCP first.");
        hint.addClassNames(LumoUtility.FontSize.XXSMALL, LumoUtility.TextColor.SECONDARY);

        VerticalLayout box = new VerticalLayout(label, row, hint);
        box.setPadding(false);
        box.setSpacing(false);
        box.setWidthFull();
        box.addClassNames(LumoUtility.Gap.XSMALL, LumoUtility.BoxSizing.BORDER);
        box.getStyle().set("padding", "var(--lumo-space-xs) var(--lumo-space-m) var(--lumo-space-s)")
                .set("border-bottom", "1px solid var(--lumo-contrast-10pct)");
        return box;
    }

    private void openRegistrySearch(String query) {
        new McpRegistrySearchDialog(this.mcpRegistryService, query, this::addRegistryPick).open();
    }

    private void addRegistryPick(McpServerInfo draft) {
        PickResult result;
        try {
            result = this.mcpRegistryPickService.add(draft);
        } catch (IllegalStateException e) {
            VaadinUtils.showErrorNotification("Could not add '" + draft.serverName() + "'. Try again.");
            return;
        }
        this.filterBar.clear();
        updateMcpConnections();
        McpServerInfo target = result.server();
        switch (result.placement()) {
            case ACTIVE -> VaadinUtils.showInfoNotification(
                    "'" + target.serverName() + "' is already in Active MCP.");
            case INACTIVE_CATALOG -> VaadinUtils.showInfoNotification("'" + target.serverName()
                    + "' is a Playground catalog entry in Inactive MCP. Review it, then Save & Connect.");
            case PICKED -> VaadinUtils.showInfoNotification("Added '" + target.serverName()
                    + "' to Inactive MCP. Review it, then Save & Connect.");
        }
        selectMcpConnectionContent(target);
    }

    public boolean isRegistryPick(McpServerInfo info) {
        return info != null && this.registryPickNames.contains(info.serverName());
    }

    public void updateMcpConnections() {
        List<String> categoryOptions = this.mcpCategoryService.getAllCategories(collectAllCategoryIds()).stream()
                .map(CategoryDef::id).toList();
        Set<String> previousCats = this.filterBar.getCategorySelection();
        this.filterBar.setCategoryItems(categoryOptions,
                id -> this.mcpCategoryService.resolveDef(id).displayName());
        Set<String> retainedCats = new LinkedHashSet<>(previousCats);
        retainedCats.retainAll(categoryOptions);
        this.filterBar.setCategorySelection(retainedCats);

        List<String> tagOptions = new ArrayList<>(new TreeSet<>(collectAllTags()));
        Set<String> previousTags = this.filterBar.getTagSelection();
        this.filterBar.setTagItems(tagOptions);
        Set<String> retainedTags = new LinkedHashSet<>(previousTags);
        retainedTags.retainAll(tagOptions);
        this.filterBar.setTagSelection(retainedTags);

        renderCategoryGroups();
    }

    private Set<String> collectAllCategoryIds() {
        Set<String> ids = new LinkedHashSet<>();
        for (McpCatalogEntry e : this.mcpCatalogService.getCatalog()) ids.add(e.category());
        this.mcpServerInfoService.getMcpServerInfos().values().stream().flatMap(List::stream)
                .forEach(i -> ids.add(i.category()));
        return ids;
    }

    private Set<String> collectAllTags() {
        Set<String> tags = new LinkedHashSet<>();
        for (McpCatalogEntry e : this.mcpCatalogService.getCatalog()) tags.addAll(e.tags());
        this.mcpServerInfoService.getMcpServerInfos().values().stream().flatMap(List::stream)
                .forEach(i -> tags.addAll(i.tags()));
        return tags;
    }

    private void renderCategoryGroups() {
        this.mcpServerInfoListBoxMap.clear();
        this.ghostNames.clear();
        this.registryPickNames.clear();
        this.groupContainer.removeAll();

        McpServerInfo builtinInfo = this.mcpServerInfoService.getDefaultMcpServerInfo();
        String builtinName = builtinInfo == null ? null : builtinInfo.serverName();

        Map<String, List<McpServerInfo>> userByCategory = new LinkedHashMap<>();
        Set<String> userIds = new HashSet<>();
        this.mcpServerInfoService.getMcpServerInfos().values().stream().flatMap(List::stream).forEach(info -> {
            userIds.add(info.serverName());
            if (builtinName != null && builtinName.equals(info.serverName())) return;
            userByCategory.computeIfAbsent(info.category(), category -> new ArrayList<>()).add(info);
        });

        int totalCount = userIds.size();
        boolean builtinMatchesFilters = builtinInfo != null
                && matchesSearch(builtinInfo) && matchesTagFilter(builtinInfo)
                && (this.filterBar.getCategorySelection().isEmpty()
                        || this.filterBar.getCategorySelection().contains(builtinInfo.category()));

        Map<String, List<McpServerInfo>> catalogByCategory = new LinkedHashMap<>();
        for (McpServerInfo ghost : this.mcpServerInfoService.uninstalledCatalogServers()) {
            catalogByCategory.computeIfAbsent(ghost.category(), category -> new ArrayList<>()).add(ghost);
            this.ghostNames.add(ghost.serverName());
            totalCount++;
        }

        List<McpServerInfo> registryPicks = this.mcpRegistryPickService.pending();
        for (McpServerInfo pick : registryPicks) {
            this.ghostNames.add(pick.serverName());
            this.registryPickNames.add(pick.serverName());
            totalCount++;
        }
        List<McpServerInfo> registryFiltered = filterByCategory(groupByCategory(registryPicks)).values().stream()
                .flatMap(List::stream).toList();

        Map<String, List<McpServerInfo>> userFiltered = filterByCategory(userByCategory);
        Map<String, List<McpServerInfo>> catalogFiltered = filterByCategory(catalogByCategory);

        int activeFilteredCount = userFiltered.values().stream().mapToInt(List::size).sum();
        int catalogFilteredCount = catalogFiltered.values().stream().mapToInt(List::size).sum()
                + registryFiltered.size();
        int filteredCount = (builtinMatchesFilters ? 1 : 0) + activeFilteredCount + catalogFilteredCount;

        boolean showBuiltin = builtinInfo != null && builtinMatchesFilters;
        boolean anyCatalog = catalogFilteredCount > 0;

        if (showBuiltin) {
            this.groupContainer.add(buildBuiltinFlatGroup(builtinInfo));
        }

        Details activeSection = buildActiveSection(userFiltered, activeFilteredCount);
        this.groupContainer.add(wrapSection(activeSection, anyCatalog));

        if (anyCatalog) {
            Details catalogSection = buildCatalogSection(registryFiltered, catalogFiltered, catalogFilteredCount);
            this.groupContainer.add(wrapSection(catalogSection, true));
        }

        if (!showBuiltin && activeFilteredCount == 0 && !anyCatalog && this.filterBar.isActive()) {
            this.groupContainer.add(buildEmptyState());
        }

        updateHeaderCount(filteredCount, totalCount);
    }

    private Div buildBuiltinFlatGroup(McpServerInfo builtinInfo) {
        ListBox<McpServerInfo> builtinBox = buildMcpServerInfoListBox();
        builtinBox.setItems(List.of(builtinInfo));
        this.mcpServerInfoListBoxMap.put(BUILTIN_KEY, builtinBox);

        Span header = new Span("Built-in MCP");
        header.addClassNames(LumoUtility.Display.BLOCK);
        header.getStyle().set("font-weight", "var(--lumo-font-weight-semibold)")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("text-transform", "uppercase")
                .set("letter-spacing", "0.06em")
                .set("padding", "var(--lumo-space-xs) var(--lumo-space-m)");

        Div group = new Div(header, builtinBox);
        group.setWidthFull();
        group.getStyle()
                .set("padding-inline-start", "var(--lumo-space-s)")
                .set("padding-bottom", "var(--lumo-space-xs)")
                .set("border-bottom", "1px solid var(--lumo-contrast-10pct)");
        return group;
    }

    private static Map<String, List<McpServerInfo>> groupByCategory(List<McpServerInfo> servers) {
        Map<String, List<McpServerInfo>> grouped = new LinkedHashMap<>();
        servers.forEach(server -> grouped.computeIfAbsent(server.category(), category -> new ArrayList<>())
                .add(server));
        return grouped;
    }

    private Map<String, List<McpServerInfo>> filterByCategory(Map<String, List<McpServerInfo>> source) {
        Set<String> categorySelection = this.filterBar.getCategorySelection();
        Map<String, List<McpServerInfo>> out = new LinkedHashMap<>();
        for (Map.Entry<String, List<McpServerInfo>> e : source.entrySet()) {
            if (!categorySelection.isEmpty() && !categorySelection.contains(e.getKey())) continue;
            List<McpServerInfo> filtered = applyAllFilters(e.getValue());
            if (!filtered.isEmpty()) out.put(e.getKey(), filtered);
        }
        return out;
    }

    private Details buildActiveSection(Map<String, List<McpServerInfo>> filteredByCategory, int sectionCount) {
        VerticalLayout body = parentSectionBody();

        if (sectionCount == 0) {
            Span empty = new Span("No active MCP yet - activate one from the Inactive MCP list below.");
            empty.addClassNames(LumoUtility.FontSize.XSMALL, LumoUtility.TextColor.SECONDARY);
            empty.getStyle().set("display", "block")
                    .set("padding", "var(--lumo-space-xs) var(--lumo-space-m)")
                    .set("font-style", "italic");
            body.add(empty);
        }

        List<CategoryDef> ordered = this.mcpCategoryService.getAllCategories(filteredByCategory.keySet());
        for (CategoryDef def : ordered) {
            List<McpServerInfo> items = filteredByCategory.get(def.id());
            if (items == null || items.isEmpty()) continue;

            ListBox<McpServerInfo> listBox = buildMcpServerInfoListBox();
            listBox.setItems(items);
            this.mcpServerInfoListBoxMap.put(ACTIVE_KEY_PREFIX + def.id(), listBox);
            Details catDetails = def.builtIn()
                    ? CategoryGroupDetails.build(def.displayName(), items.size(), listBox)
                    : CategoryGroupDetails.buildUserDefined(def.displayName(), items.size(), listBox);
            body.add(catDetails);
        }

        return wrapParentDetails("Active MCP", sectionCount, body, false);
    }

    private Details buildCatalogSection(List<McpServerInfo> registryPicks,
            Map<String, List<McpServerInfo>> filteredByCategory, int sectionCount) {
        VerticalLayout body = parentSectionBody();

        Span hint = new Span("Catalog and registry entries - click an item to activate.");
        hint.addClassNames(LumoUtility.Display.BLOCK);
        hint.getStyle().set("padding", "var(--lumo-space-xs) var(--lumo-space-m)")
                .set("font-size", "var(--lumo-font-size-xs)")
                .set("color", "var(--lumo-secondary-text-color)")
                .set("font-style", "italic");
        body.add(hint);

        if (!registryPicks.isEmpty()) {
            ListBox<McpServerInfo> registryBox = buildMcpServerInfoListBox();
            registryBox.setItems(registryPicks);
            this.mcpServerInfoListBoxMap.put(REGISTRY_KEY, registryBox);
            body.add(CategoryGroupDetails.buildUserDefined(REGISTRY_GROUP_LABEL, registryPicks.size(), registryBox));
        }

        List<CategoryDef> ordered = this.mcpCategoryService.getAllCategories(filteredByCategory.keySet());
        for (CategoryDef def : ordered) {
            List<McpServerInfo> items = filteredByCategory.get(def.id());
            if (items == null || items.isEmpty()) continue;

            ListBox<McpServerInfo> listBox = buildMcpServerInfoListBox();
            listBox.setItems(items);
            this.mcpServerInfoListBoxMap.put(CATALOG_KEY_PREFIX + def.id(), listBox);

            Details catDetails = def.builtIn()
                    ? CategoryGroupDetails.build(def.displayName(), items.size(), listBox)
                    : CategoryGroupDetails.buildUserDefined(def.displayName(), items.size(), listBox);
            body.add(catDetails);
        }

        return wrapParentDetails("Inactive MCP", sectionCount, body, true);
    }

    private static VerticalLayout parentSectionBody() {
        VerticalLayout body = new VerticalLayout();
        body.setPadding(false);
        body.setSpacing(false);
        body.setWidthFull();
        body.getStyle()
                .set("gap", "0")
                .set("padding-inline-start", "var(--lumo-space-s)");
        return body;
    }

    private static Details wrapParentDetails(String label, int count, Component body, boolean dimmed) {
        Span header = new Span(label + " (" + count + ")");
        header.getStyle()
                .set("font-weight", "var(--lumo-font-weight-semibold)")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("text-transform", "uppercase")
                .set("letter-spacing", "0.06em");
        if (dimmed) header.getStyle().set("color", "var(--lumo-secondary-text-color)");

        Details details = new Details(header, body);
        details.addClassName("workspace-sidebar-parent");
        details.setOpened(true);
        details.setWidthFull();
        details.getStyle()
                .set("--vaadin-details-summary-padding", "var(--lumo-space-xs) var(--lumo-space-m)");
        if (dimmed) {
            details.addClassName("catalog-section");
            details.addClassNames(LumoUtility.Margin.Top.SMALL, LumoUtility.BorderRadius.SMALL);
            details.getStyle().set("padding-top", "var(--lumo-space-xs)")
                    .set("border-top", "2px dashed var(--lumo-contrast-20pct)")
                    .set("background", "var(--lumo-shade-5pct)");
        }
        return details;
    }

    private static Div wrapSection(Details section, boolean shareHeight) {
        Div wrap = new Div(section);
        wrap.getStyle()
                .set("padding-inline-start", "var(--lumo-space-s)")
                .set("flex", "1 1 auto")
                .set("min-height", "0")
                .set("max-height", shareHeight ? "50%" : "100%")
                .set("overflow-y", "auto")
                .set("width", "100%");
        return wrap;
    }

    private void updateHeaderCount(int filteredCount, int totalCount) {
        String suffix = filteredCount == totalCount ? " (" + totalCount + ")"
                : " (" + filteredCount + " of " + totalCount + ")";
        setSidebarTitle("MCP Server Connections" + suffix);
    }

    private Div buildEmptyState() {
        Span title = new Span("No servers match your filters");
        title.addClassNames(LumoUtility.FontWeight.MEDIUM);
        Paragraph hint = new Paragraph(
                "Try a broader keyword, fewer categories or tags. Tool-name search needs the server to be activated first.");
        hint.getStyle()
                .set("color", "var(--lumo-secondary-text-color)")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("margin", "var(--lumo-space-xs) 0 var(--lumo-space-s)");
        Button clear = new Button("Clear filters", VaadinIcon.CLOSE_SMALL.create(), e -> this.filterBar.clear());
        clear.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        Div empty = new Div(title, hint, clear);
        empty.addClassNames(LumoUtility.FlexDirection.COLUMN);
        empty.getStyle().set("padding", "var(--lumo-space-m)")
                .set("display", "flex")
                .set("align-items", "flex-start");
        return empty;
    }

    private List<McpServerInfo> applyAllFilters(List<McpServerInfo> items) {
        if (items.isEmpty()) return items;
        List<McpServerInfo> out = new ArrayList<>(items.size());
        for (McpServerInfo i : items) {
            if (!matchesSearch(i)) continue;
            if (!matchesTagFilter(i)) continue;
            out.add(i);
        }
        return out;
    }

    private boolean matchesSearch(McpServerInfo info) {
        String query = this.filterBar.getSearchQuery();
        if (query.isEmpty()) return true;
        if (lower(info.serverName()).contains(query)) return true;
        if (lower(info.description()).contains(query)) return true;
        String vendor = this.mcpCatalogService.findByServerName(info.serverName()).map(McpCatalogEntry::vendor).orElse("");
        if (lower(vendor).contains(query)) return true;
        return this.mcpClientService.cachedToolList(info)
                .map(tools -> tools.stream().anyMatch(t ->
                        lower(t.name()).contains(query)
                                || lower(t.description()).contains(query)))
                .orElse(false);
    }

    private boolean matchesTagFilter(McpServerInfo info) {
        Set<String> selection = this.filterBar.getTagSelection();
        if (selection.isEmpty()) return true;
        for (String wanted : selection) {
            if (info.tags().contains(wanted)) return true;
        }
        return false;
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }

    private ListBox<McpServerInfo> buildMcpServerInfoListBox() {
        ListBox<McpServerInfo> box = new ListBox<>();
        box.addClassName("custom-list-box");
        box.setWidthFull();
        box.setRenderer(new ComponentRenderer<>(this::renderItem));
        box.addValueChangeListener(event -> notifyMcpServerInfoSelection(event.getOldValue(), event.getValue()));
        box.getStyle().set("--lumo-size-m", "var(--lumo-size-s)");
        return box;
    }

    private Div renderItem(McpServerInfo info) {
        boolean ghost = this.ghostNames.contains(info.serverName());
        StatusEntry status = ghost ? recomputeGhostStatus(info) : mcpClientService.getStatus(info);
        Optional<McpCatalogEntry> entryOpt = this.mcpCatalogService.findByServerName(info.serverName());

        Span dot = Pills.dot(statusColor(status));
        dot.getElement().setAttribute("title", status.status().name());

        Span title = listItemText(info.serverName());
        title.getElement().setAttribute("title", Objects.toString(info.description(), ""));
        if (ghost) title.getStyle().set("font-style", "italic");

        List<Span> pills = new ArrayList<>();
        CategoryDef catDef = this.mcpCategoryService.resolveDef(info.category());
        pills.add(Pills.pill(catDef.displayName(), "badge contrast pill small"));
        for (String tag : info.tags()) {
            if (tag == null || tag.isBlank() || "global".equalsIgnoreCase(tag)) continue;
            pills.add(Pills.pill(tag.toUpperCase(Locale.ROOT), "badge success pill small"));
        }
        entryOpt.map(McpCatalogEntry::stability)
                .filter(s -> s != null && !"GA".equalsIgnoreCase(s))
                .ifPresent(stab -> pills.add(Pills.pill(stab.toLowerCase(Locale.ROOT), "badge warning pill small")));

        Div row = SidebarItemLayout.twoRow(dot, title, pills, ghost);
        boolean isSelected = info.equals(this.selectedMcpServerInfo);
        if (!isSelected) {
            Tooltip.forComponent(row)
                    .withText(buildTooltip(info, status, entryOpt, ghost))
                    .withPosition(Tooltip.TooltipPosition.END)
                    .withHoverDelay(1);
        }
        if (!ghost) schedulePing(info);
        return row;
    }

    private static String statusColor(StatusEntry status) {
        return switch (status.status()) {
            case OK -> "var(--lumo-success-color)";
            case ERROR -> "var(--lumo-error-color)";
            case AWAITING_AUTHORIZATION -> "var(--lumo-warning-color)";
            case OFFLINE -> "var(--lumo-contrast-30pct)";
            case MISSING_CONFIG -> "var(--lumo-contrast-50pct)";
        };
    }

    private String buildTooltip(McpServerInfo info, StatusEntry status, Optional<McpCatalogEntry> entryOpt,
            boolean ghost) {
        StringBuilder sb = new StringBuilder();
        if (info.description() != null && !info.description().isBlank()) sb.append(info.description());
        String vendor = entryOpt.map(McpCatalogEntry::vendor).filter(v -> v != null && !v.isBlank()).orElse(null);
        if (vendor != null) appendLine(sb, "Vendor: " + vendor);
        appendLine(sb, "Transport: " + info.mcpTransportType().name());
        switch (status.status()) {
            case ERROR -> appendLine(sb, "Error: " + (status.error() == null ? "" : status.error()));
            case AWAITING_AUTHORIZATION ->
                    appendLine(sb, "Awaiting OAuth authorization - open the config panel and click Authorize.");
            case MISSING_CONFIG ->
                    appendLine(sb, status.error() == null ? "Missing required configuration" : status.error());
            default -> {
                if (isRegistryPick(info)) appendLine(sb, "Added from the MCP Registry - click to review it.");
                else if (ghost) appendLine(sb, "Catalog entry - click to activate.");
            }
        }
        return sb.toString();
    }

    private static void appendLine(StringBuilder sb, String text) {
        if (sb.length() > 0) sb.append('\n');
        sb.append(text);
    }

    private StatusEntry recomputeGhostStatus(McpServerInfo ghost) {
        return this.mcpClientService.catalogStatus(ghost);
    }

    private String listBoxKeyFor(McpServerInfo info) {
        if (info == null) return null;
        McpServerInfo def = this.mcpServerInfoService.getDefaultMcpServerInfo();
        if (def != null && def.serverName().equals(info.serverName())) return BUILTIN_KEY;
        if (this.registryPickNames.contains(info.serverName())) return REGISTRY_KEY;
        if (this.ghostNames.contains(info.serverName())) {
            return CATALOG_KEY_PREFIX + info.category();
        }
        return ACTIVE_KEY_PREFIX + info.category();
    }

    private void schedulePing(McpServerInfo info) {
        UI ui = VaadinUtils.getUi(this);
        if (ui == null) return;
        Thread.ofVirtual().name("mcp-status-ping").start(() -> {
            StatusEntry before = mcpClientService.getStatus(info);
            StatusEntry after = mcpClientService.pingAndUpdateStatus(info);
            if (!Objects.equals(before, after)) {
                ListBox<McpServerInfo> box = mcpServerInfoListBoxMap.get(listBoxKeyFor(info));
                if (box != null) ui.access(() -> box.getDataProvider().refreshItem(info));
            }
        });
    }

    private void notifyMcpServerInfoSelection(McpServerInfo oldMcpServerInfo, McpServerInfo newMcpServerInfo) {
        if (Objects.isNull(newMcpServerInfo)) return;
        this.selectedMcpServerInfo = newMcpServerInfo;
        this.mcpServerInfoListBoxMap.values().stream()
                .filter(box -> !newMcpServerInfo.equals(box.getValue()))
                .forEach(ListBox::clear);
        this.mcpServerInfoChangeSupport.firePropertyChange(MCP_CONNECTION_SELECT_EVENT, oldMcpServerInfo,
                newMcpServerInfo);
        this.persistentUiDataStorage.saveData(McpContentView.LAST_SELECTED_MCP_CONNECTION,
                SavedSelection.of(newMcpServerInfo));
    }

    public boolean isGhost(McpServerInfo info) {
        return info != null && this.ghostNames.contains(info.serverName());
    }

    public void selectMcpConnectionContent(McpServerInfo targetMcpServerInfo) {
        VaadinUtils.getUi(this).access(() -> {
            ListBox<McpServerInfo> box = this.mcpServerInfoListBoxMap.get(listBoxKeyFor(targetMcpServerInfo));
            if (box == null) return;
            box.getListDataView().getItems()
                    .filter(item -> Objects.equals(item.serverName(), targetMcpServerInfo.serverName()))
                    .findFirst()
                    .ifPresent(box::setValue);
        });
    }

    public void clearSelectConnection() {
        this.mcpServerInfoListBoxMap.values().forEach(ListBox::clear);
    }

    private void deleteSelected() {
        McpServerInfo target = this.selectedMcpServerInfo;
        if (target == null) {
            VaadinUtils.showErrorNotification("No MCP server selected.");
            return;
        }
        if (isRegistryPick(target)) {
            confirmRegistryPickRemoval(target);
            return;
        }
        Optional<String> blocker = this.mcpServerInfoService.deleteBlocker(target.serverName());
        if (blocker.isPresent()) {
            VaadinUtils.showErrorNotification(blocker.get());
            return;
        }
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader("Delete: " + target.serverName());
        dialog.setText("Are you sure you want to delete this MCP server connection permanently?");
        dialog.setCancelable(true);
        dialog.setConfirmText("Delete");
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(e -> {
            try {
                this.mcpServerInfoService.delete(target.serverName());
            } catch (IllegalStateException ex) {
                VaadinUtils.showErrorNotification(ex.getMessage());
                return;
            }
            this.mcpServerInfoChangeSupport.firePropertyChange(McpServerView.MCP_CONNECTION_DELETE_EVENT, null, target);
        });
        dialog.open();
    }

    private void confirmRegistryPickRemoval(McpServerInfo target) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader("Remove: " + target.serverName());
        dialog.setText("Remove this MCP Registry entry from Inactive MCP? You can add it again from the registry.");
        dialog.setCancelable(true);
        dialog.setConfirmText("Remove");
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(e -> {
            this.mcpRegistryPickService.remove(target.serverName());
            this.selectedMcpServerInfo = null;
            this.mcpServerInfoChangeSupport.firePropertyChange(McpServerView.MCP_CONNECTION_REGISTRY_REMOVE_EVENT,
                    null, target);
        });
        dialog.open();
    }

}
