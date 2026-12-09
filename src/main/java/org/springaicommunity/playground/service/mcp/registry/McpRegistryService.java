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
package org.springaicommunity.playground.service.mcp.registry;

import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.McpServerInfoService;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogEntry;
import org.springaicommunity.playground.service.mcp.catalog.McpCatalogService;
import org.springaicommunity.playground.service.mcp.client.McpConnectionSpec;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryConnectionPlanner.ConnectionOption;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryConnectionPlanner.Source;
import org.springaicommunity.playground.service.mcp.risk.McpHostClassifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class McpRegistryService {

    public static final String REGISTRY_TAG = "registry";
    public static final String DESCRIPTION_PREFIX = "From the MCP Registry: ";

    static final int MAX_DESCRIPTION_LENGTH = 400;

    private static final Pattern NOT_NAME_CHARACTER = Pattern.compile("[^A-Za-z0-9._-]+");
    private static final Set<String> CODE_HOSTS = Set.of("io.github", "io.gitlab");
    private static final Set<String> TOP_LEVEL_LABELS = Set.of("ai", "io", "com", "org", "net", "co", "dev", "app");
    private static final Set<String> SECOND_LEVEL_LABELS = Set.of("co", "com", "org", "net", "ac", "gov", "edu");
    private static final String FALLBACK_NAME = "mcp-server";

    public record RegistryCard(McpRegistryServer server, List<ConnectionOption> options, Optional<String> catalogId,
            boolean servedByPublisher) {

        public RegistryCard {
            options = List.copyOf(options);
        }

        public List<ConnectionOption> supportedOptions() {
            return this.options.stream().filter(ConnectionOption::supported).toList();
        }
    }

    private final McpRegistryClient client;
    private final McpRegistryProperties properties;
    private final McpCatalogService catalogService;
    private final McpServerInfoService serverInfoService;
    private final McpRegistryPickService pickService;

    public McpRegistryService(McpRegistryClient client, McpRegistryProperties properties,
            McpCatalogService catalogService, McpServerInfoService serverInfoService,
            McpRegistryPickService pickService) {
        this.client = client;
        this.properties = properties;
        this.catalogService = catalogService;
        this.serverInfoService = serverInfoService;
        this.pickService = pickService;
    }

    public boolean enabled() {
        return this.properties.searchEnabled();
    }

    public boolean official() {
        return this.properties.official();
    }

    public List<RegistryCard> search(String query) {
        Set<String> seenConnections = new LinkedHashSet<>();
        List<RegistryCard> cards = new ArrayList<>();
        for (McpRegistryServer server : this.client.search(query)) {
            RegistryCard card = cardOf(server);
            if (card.options().isEmpty()) continue;
            String firstConnection = card.supportedOptions().stream().map(ConnectionOption::connectionJson)
                    .findFirst().orElse(server.name());
            if (seenConnections.add(firstConnection)) cards.add(card);
        }
        cards.sort(Comparator.comparing((RegistryCard card) -> card.catalogId().isEmpty()));
        return cards;
    }

    public Optional<RegistryCard> find(String registryName) {
        return this.client.find(registryName).map(this::cardOf);
    }

    RegistryCard cardOf(McpRegistryServer server) {
        List<ConnectionOption> options = McpRegistryConnectionPlanner.optionsOf(server);
        Optional<String> catalogId = options.stream().filter(ConnectionOption::supported)
                .map(this::catalogEntryOf).flatMap(Optional::stream)
                .map(McpCatalogEntry::id).findFirst();
        boolean servedByPublisher = options.stream()
                .filter(option -> option.supported() && option.source() == Source.REMOTE)
                .anyMatch(option -> hostBelongsTo(server.namespace(), option));
        return new RegistryCard(server, options, catalogId, servedByPublisher);
    }

    public McpServerInfo draft(McpRegistryServer server, ConnectionOption option) {
        if (!option.supported()) {
            throw new IllegalArgumentException("Cannot connect to " + option.listing().type() + " "
                    + option.listing().identifier() + ": " + option.unsupportedExplanation());
        }
        Optional<McpCatalogEntry> catalogEntry = catalogEntryOf(option);
        if (catalogEntry.isPresent()) return this.catalogService.instantiate(catalogEntry.get(), null, Map.of());
        long now = System.currentTimeMillis();
        return new McpServerInfo(option.transport(), freeNameFor(server), descriptionOf(server), now, now,
                option.connectionJson(), McpServerInfo.DEFAULT_CATEGORY, Set.of(REGISTRY_TAG));
    }

    private Optional<McpCatalogEntry> catalogEntryOf(ConnectionOption option) {
        if (option.source() != Source.REMOTE) return Optional.empty();
        return this.catalogService.findByAddress(
                McpConnectionSpec.from(option.transport(), option.connectionJson()));
    }

    static boolean hostBelongsTo(String namespace, ConnectionOption option) {
        String host = McpHostClassifier.extractHost(
                McpConnectionSpec.from(option.transport(), option.connectionJson()).url());
        if (host == null || namespace == null || namespace.isBlank()) return false;
        List<String> labels = new ArrayList<>(Arrays.asList(namespace.toLowerCase(Locale.ROOT).split("\\.")));
        if (labels.size() < 2 || namespace.toLowerCase(Locale.ROOT).startsWith("io.github.")) return false;
        Collections.reverse(labels);
        String domain = String.join(".", labels);
        String lowerHost = host.toLowerCase(Locale.ROOT);
        return lowerHost.equals(domain) || lowerHost.endsWith("." + domain);
    }

    String freeNameFor(McpRegistryServer server) {
        String base = nameFrom(server.shortName());
        if (this.catalogService.findByServerName(base).isPresent() || takesCatalogName(base)
                || this.pickService.isPending(base)) {
            base = nameFrom(publisherOf(server.namespace()) + "-" + base);
        }
        String candidate = base;
        for (int suffix = 2; this.serverInfoService.findByServerName(candidate).isPresent()
                || this.pickService.isPending(candidate); suffix++) {
            candidate = base + "-" + suffix;
        }
        return candidate;
    }

    static String publisherOf(String namespace) {
        List<String> labels = Arrays.asList(namespace.split("\\."));
        String lastLabel = labels.getLast();
        if (labels.size() < 2) return lastLabel;
        String lowerNamespace = namespace.toLowerCase(Locale.ROOT);
        if (CODE_HOSTS.stream().anyMatch(host -> lowerNamespace.startsWith(host + "."))) return lastLabel;
        int first = 0;
        String topLevel = labels.getFirst().toLowerCase(Locale.ROOT);
        if (TOP_LEVEL_LABELS.contains(topLevel) || topLevel.length() == 2) first++;
        if (first < labels.size() - 1 && SECOND_LEVEL_LABELS.contains(labels.get(first).toLowerCase(Locale.ROOT))) {
            first++;
        }
        return first < labels.size() ? labels.get(first) : lastLabel;
    }

    private boolean takesCatalogName(String name) {
        return this.catalogService.getCatalog().stream()
                .anyMatch(entry -> McpCatalogService.stripOsSuffix(entry.id()).equalsIgnoreCase(name));
    }

    private static String nameFrom(String text) {
        String name = NOT_NAME_CHARACTER.matcher(text == null ? "" : text).replaceAll("-")
                .replaceAll("^-+|-+$", "");
        return name.isEmpty() ? FALLBACK_NAME : name;
    }

    static String descriptionOf(McpRegistryServer server) {
        String origin = DESCRIPTION_PREFIX + server.name() + (server.version() == null ? "" : " " + server.version());
        String description = server.description().strip();
        if (description.length() > MAX_DESCRIPTION_LENGTH) {
            description = description.substring(0, MAX_DESCRIPTION_LENGTH) + "...";
        }
        return description.isEmpty() ? origin : origin + "\n" + description;
    }
}
