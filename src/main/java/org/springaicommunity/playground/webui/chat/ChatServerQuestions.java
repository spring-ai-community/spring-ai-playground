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

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dialog.Dialog;
import org.springaicommunity.playground.service.mcp.McpServerInfo;
import org.springaicommunity.playground.service.mcp.client.McpClientService;
import org.springaicommunity.playground.service.mcp.client.McpNotificationStore.PendingElicitation;
import org.springaicommunity.playground.webui.mcp.inspector.primitives.client.ElicitationRequestPrimitive;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public final class ChatServerQuestions implements AutoCloseable {

    private final UI ui;
    private final McpClientService clientService;
    private final List<McpServerInfo> servers;
    private final List<Runnable> unsubscribes = new ArrayList<>();
    private final Map<String, Dialog> openDialogs = new LinkedHashMap<>();
    private final Set<String> openedLinks = ConcurrentHashMap.newKeySet();
    private boolean closed;

    private ChatServerQuestions(UI ui, McpClientService clientService, List<McpServerInfo> servers) {
        this.ui = ui;
        this.clientService = clientService;
        this.servers = List.copyOf(servers);
    }

    public static ChatServerQuestions watch(UI ui, McpClientService clientService, List<McpServerInfo> servers) {
        ChatServerQuestions questions = new ChatServerQuestions(ui, clientService, servers);
        for (McpServerInfo server : questions.servers) {
            questions.unsubscribes.add(clientService.subscribePendingChange(server, () -> questions.ui.access(
                    questions::sync)));
        }
        questions.sync();
        return questions;
    }

    void sync() {
        if (this.closed) return;
        Set<String> pendingIds = new HashSet<>();
        for (McpServerInfo server : this.servers) {
            for (PendingElicitation pending : this.clientService.snapshotPendingElicitations(server)) {
                pendingIds.add(pending.id());
                if (!this.openDialogs.containsKey(pending.id())) {
                    this.openDialogs.put(pending.id(), open(server, pending));
                }
            }
        }
        this.openDialogs.entrySet().removeIf(entry -> {
            if (pendingIds.contains(entry.getKey())) return false;
            entry.getValue().close();
            return true;
        });
        this.openedLinks.retainAll(pendingIds);
    }

    Set<String> openQuestionIds() {
        return this.openDialogs.keySet().stream().collect(Collectors.toUnmodifiableSet());
    }

    private Dialog open(McpServerInfo server, PendingElicitation pending) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(server.serverName() + " asks");
        dialog.setCloseOnEsc(false);
        dialog.setCloseOnOutsideClick(false);
        dialog.setWidth("min(36em, 92vw)");
        dialog.add(new ElicitationRequestPrimitive(pending, server, this.clientService, this.openedLinks));
        dialog.open();
        return dialog;
    }

    @Override
    public void close() {
        this.closed = true;
        this.unsubscribes.forEach(Runnable::run);
        this.unsubscribes.clear();
        this.openDialogs.values().forEach(Dialog::close);
        this.openDialogs.clear();
    }
}
