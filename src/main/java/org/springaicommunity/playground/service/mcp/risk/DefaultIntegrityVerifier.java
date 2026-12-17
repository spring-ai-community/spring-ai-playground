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
package org.springaicommunity.playground.service.mcp.risk;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.playground.service.PersistenceServiceInterface;
import org.springaicommunity.playground.service.tool.ToolSpec;
import org.springaicommunity.playground.service.tool.ToolSpecPersistenceService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

@Service
public class DefaultIntegrityVerifier {

    public static final String TOOL_INTEGRITY_SOURCE = "tool-studio:default";
    static final String SHIPPED_MANIFEST = "integrity/default-integrity.json";

    private static final Logger logger = LoggerFactory.getLogger(DefaultIntegrityVerifier.class);

    public enum Status { PASS_UNPINNED, PASS_PRISTINE, REVOKED_TAMPERED }

    public record ToolVerdict(Status status, String toolName, String actualHash) {

        public boolean isBlocked() {
            return status == Status.REVOKED_TAMPERED;
        }

        public boolean isReservedDefault() {
            return status != Status.PASS_UNPINNED;
        }
    }

    private final CanonicalHasher hasher;
    private final McpRiskSignalSink sink;
    private final ObjectProvider<ToolSpecPersistenceService> toolPersistenceProvider;
    private final Supplier<Map<String, String>> shippedHashes;
    private volatile Map<String, Set<String>> reservedToolHashes;

    @Autowired
    public DefaultIntegrityVerifier(CanonicalHasher hasher, McpRiskSignalSink sink,
            ObjectProvider<ToolSpecPersistenceService> toolPersistenceProvider) {
        this(hasher, sink, toolPersistenceProvider, () -> readShippedHashes(SHIPPED_MANIFEST));
    }

    DefaultIntegrityVerifier(CanonicalHasher hasher, McpRiskSignalSink sink,
            ObjectProvider<ToolSpecPersistenceService> toolPersistenceProvider,
            Supplier<Map<String, String>> shippedHashes) {
        this.hasher = hasher;
        this.sink = sink;
        this.toolPersistenceProvider = toolPersistenceProvider;
        this.shippedHashes = shippedHashes;
    }

    public boolean isReservedToolName(String name) {
        return name != null && reservedToolHashes().containsKey(name);
    }

    public ToolVerdict verifyTool(ToolSpec spec) {
        String name = spec == null ? null : spec.name();
        Set<String> expected = name == null ? null : reservedToolHashes().get(name);
        if (expected == null) {
            return new ToolVerdict(Status.PASS_UNPINNED, name, null);
        }
        String actual = this.hasher.hashTool(spec);
        if (expected.contains(actual)) {
            return new ToolVerdict(Status.PASS_PRISTINE, name, actual);
        }
        this.sink.onHashLedgerMismatch(new McpRiskEvents.HashLedgerMismatch(
                Instant.now(), TOOL_INTEGRITY_SOURCE, name, expected.iterator().next(), actual, List.of()));
        logger.warn("Default tool integrity REVOKED: '{}' uses a reserved default name but its content hash {} "
                + "does not match the shipped baseline, refusing exposure", name, actual);
        return new ToolVerdict(Status.REVOKED_TAMPERED, name, actual);
    }

    private Map<String, Set<String>> reservedToolHashes() {
        Map<String, Set<String>> local = this.reservedToolHashes;
        if (local != null) return local;
        synchronized (this) {
            if (this.reservedToolHashes != null) return this.reservedToolHashes;
            this.reservedToolHashes = buildToolBaseline();
            return this.reservedToolHashes;
        }
    }

    private Map<String, Set<String>> buildToolBaseline() {
        ToolSpecPersistenceService persistence = this.toolPersistenceProvider.getIfAvailable();
        Map<String, Set<String>> baseline = new HashMap<>();
        if (persistence == null) {
            logger.warn("Default tool baseline unavailable — tool integrity gate will pass everything");
            return baseline;
        }
        Map<String, String> shipped = this.shippedHashes.get();
        for (ToolSpec spec : persistence.getDefaultToolSpecs()) {
            if (spec == null || spec.name() == null || spec.name().isBlank()) continue;
            String loadedHash = this.hasher.hashTool(spec);
            String shippedHash = shipped.get(spec.name());
            if (shippedHash != null && !shippedHash.equals(loadedHash)) {
                logger.warn("Default tool '{}' does not match the shipped integrity manifest; it is treated as "
                        + "changed and is not exposed", spec.name());
            }
            baseline.computeIfAbsent(spec.name(), name -> new HashSet<>())
                    .add(shippedHash != null ? shippedHash : loadedHash);
        }
        logger.info("Default tool integrity baseline pinned: {} reserved tool names, {} from the shipped manifest",
                baseline.size(), shipped.size());
        return baseline;
    }

    static Map<String, String> readShippedHashes(String manifestPath) {
        ClassPathResource manifest = new ClassPathResource(manifestPath);
        if (!manifest.exists()) {
            logger.warn("Shipped integrity manifest {} is missing; default tools are checked against themselves",
                    manifestPath);
            return Map.of();
        }
        Map<String, String> hashes = new HashMap<>();
        try (InputStream manifestStream = manifest.getInputStream()) {
            PersistenceServiceInterface.OBJECT_MAPPER.readTree(manifestStream).path("tools").properties()
                    .forEach(entry -> hashes.put(entry.getKey(), entry.getValue().asString()));
        } catch (IOException | JacksonException e) {
            logger.warn("Shipped integrity manifest {} could not be read; default tools are checked against "
                    + "themselves", manifestPath, e);
            return Map.of();
        }
        return Map.copyOf(hashes);
    }
}
