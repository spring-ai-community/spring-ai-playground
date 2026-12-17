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
package org.springaicommunity.playground.service.mcp.bundle;

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.observability.source.SourceIdentity;
import org.springaicommunity.playground.service.mcp.bundle.BundleRegistryService.BundleEntry;
import org.springaicommunity.playground.service.mcp.bundle.ConsoleHandoffClient.Handoff;
import org.springaicommunity.playground.service.mcp.bundle.DockerCliService.ContainerState;
import org.springaicommunity.playground.service.mcp.bundle.DockerCliService.ContainerStatus;
import org.springaicommunity.playground.service.mcp.bundle.DockerCliService.DockerAvailability;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleAccess;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleInfo;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleLink;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ConsoleReason;
import org.springaicommunity.playground.service.mcp.bundle.ShipyardService.ServerState;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

class ShipyardConsoleLinkTest {

    private static final BundleManifest MANIFEST = new BundleManifest("1",
            new BundleManifest.Server("kit", "", "0.1.0"), null, null, null, null, null);
    private static final BundleEntry HTTP_ENTRY = new BundleEntry("kit", MANIFEST, Path.of("kit"), null);
    private static final BundleEntry STDIO_ENTRY = new BundleEntry("kit", MANIFEST, Path.of("kit"),
            new ShipRequest("kit", null, null, List.of(), ShipRequest.Transport.STDIO, null, null, null, null,
                    null));

    private final ConsoleHandoffClient handoffClient = mock(ConsoleHandoffClient.class);
    private final ShipyardService service = mock(ShipyardService.class, withSettings()
            .useConstructor(null, null, null, null, null, null, null, null, null, null, null, null, null,
                    this.handoffClient, null)
            .defaultAnswer(CALLS_REAL_METHODS));

    private static ContainerStatus running(String uiAccess) {
        return new ContainerStatus(ContainerState.RUNNING, 18282, List.of(), uiAccess);
    }

    private void serverIs(ContainerStatus status, Optional<String> token) {
        doReturn(new ServerState(HTTP_ENTRY, DeployTarget.local(), new DockerAvailability(true, true, "29"),
                status, 18282, token, false, List.of(),
                SourceIdentity.forShippedServer("kit", "local", "test"))).when(this.service).state("kit");
    }

    @Test
    void theConsoleIsOnlyAvailableForARunningServerThatServesItsScreens() {
        DeployTarget local = DeployTarget.local();
        DeployTarget remote = DeployTarget.docker("box", null, "ssh://ops@build.example.com", null,
                DeployTarget.Origin.ADDED);

        ConsoleInfo stdio = ShipyardService.consoleInfo(STDIO_ENTRY, local, running("open"), 18282);
        ConsoleInfo stopped = ShipyardService.consoleInfo(HTTP_ENTRY, local,
                new ContainerStatus(ContainerState.STOPPED, null), 18282);
        ConsoleInfo starting = ShipyardService.consoleInfo(HTTP_ENTRY, local,
                new ContainerStatus(ContainerState.STARTING, 18282), 18282);
        ConsoleInfo headless = ShipyardService.consoleInfo(HTTP_ENTRY, local, running("off"), 18282);
        ConsoleInfo open = ShipyardService.consoleInfo(HTTP_ENTRY, local, running("open"), 18282);
        ConsoleInfo locked = ShipyardService.consoleInfo(HTTP_ENTRY, remote,
                new ContainerStatus(ContainerState.RUNNING, 18400, List.of(), "token"), 18400);
        ConsoleInfo olderImage = ShipyardService.consoleInfo(HTTP_ENTRY, local, running("not-reported"), 18282);
        ConsoleInfo unread = ShipyardService.consoleInfo(HTTP_ENTRY, local, running(null), 18282);

        assertThat(stdio.access()).isEqualTo(ConsoleAccess.UNAVAILABLE);
        assertThat(stdio.reason()).isEqualTo(ConsoleReason.STDIO_ONLY);
        assertThat(stopped.reason()).isEqualTo(ConsoleReason.NOT_RUNNING);
        assertThat(starting.access()).isEqualTo(ConsoleAccess.UNAVAILABLE);
        assertThat(starting.reason()).isEqualTo(ConsoleReason.STARTING);
        assertThat(headless.access()).isEqualTo(ConsoleAccess.UNAVAILABLE);
        assertThat(headless.reason()).isEqualTo(ConsoleReason.HEADLESS);
        assertThat(open.access()).isEqualTo(ConsoleAccess.OPEN);
        assertThat(open.url()).isEqualTo("http://localhost:18282");
        assertThat(locked.access()).isEqualTo(ConsoleAccess.TOKEN);
        assertThat(locked.url()).isEqualTo("http://build.example.com:18400");
        assertThat(olderImage.access()).isEqualTo(ConsoleAccess.LEGACY);
        assertThat(olderImage.available()).isTrue();
        assertThat(olderImage.reason()).isEqualTo(ConsoleReason.OLDER_IMAGE);
        assertThat(open.reason()).isNull();
        assertThat(locked.reason()).isNull();
        assertThat(unread.access()).as("a status that could not be read is not an older image")
                .isEqualTo(ConsoleAccess.UNKNOWN);
        assertThat(unread.available()).isTrue();
        assertThat(unread.reason()).isEqualTo(ConsoleReason.STATUS_UNREAD);
    }

    @Test
    void aLockedServerIsOpenedThroughACodeAndTheLinkIsBuiltFromTheAddressThisAppKnows() {
        serverIs(running("token"), Optional.of("tok"));
        when(this.handoffClient.handoff("http://127.0.0.1:18282", "tok", "http://localhost:8282"))
                .thenReturn(Optional.of(new Handoff("one-time-code-0123456789", 60)));

        ConsoleLink link = this.service.consoleLink("kit", "http://localhost:8282");

        assertThat(link.url()).isEqualTo("http://localhost:18282/ui/enter?code=one-time-code-0123456789");
        assertThat(link.singleUse()).isTrue();
        assertThat(link.expiresInSeconds()).isEqualTo(60);
    }

    @Test
    void aLockedServerThatDoesNotAnswerOrWhoseTokenIsUnknownIsReportedOrLeftToTheLoginPage() {
        serverIs(running("token"), Optional.of("tok"));
        when(this.handoffClient.handoff("http://127.0.0.1:18282", "tok", null)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> this.service.consoleLink("kit", null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("did not answer");

        serverIs(running("token"), Optional.empty());
        ConsoleLink manual = this.service.consoleLink("kit", null);
        assertThat(manual.url()).isEqualTo("http://localhost:18282");
        assertThat(manual.singleUse()).isFalse();
        assertThat(manual.asksForTheToken()).isTrue();
    }

    @Test
    void aServerWhoseStatusCouldNotBeReadIsOpenedAtItsPlainAddressWithoutAHandoff() {
        serverIs(running(null), Optional.of("tok"));

        ConsoleLink link = this.service.consoleLink("kit", "http://localhost:8282");

        assertThat(link.url()).isEqualTo("http://localhost:18282");
        assertThat(link.singleUse()).isFalse();
        assertThat(link.asksForTheToken()).isTrue();
        verifyNoInteractions(this.handoffClient);
    }

    @Test
    void anOpenServerGetsTheWayBackAndAnOlderImageGetsThePlainAddress() {
        serverIs(running("open"), Optional.empty());
        assertThat(this.service.consoleLink("kit", "http://localhost:8282").url())
                .isEqualTo("http://localhost:18282/ui/enter?back=http%3A%2F%2Flocalhost%3A8282");
        assertThat(this.service.consoleLink("kit", null).url()).isEqualTo("http://localhost:18282");

        serverIs(running("not-reported"), Optional.of("tok"));
        assertThat(this.service.consoleLink("kit", null).url()).isEqualTo("http://localhost:18282");
        assertThat(this.service.consoleLink("kit", null).asksForTheToken()).isFalse();
        assertThat(this.service.consoleLink("kit", "http://localhost:8282").url())
                .as("an older image shares the session cookie name, so it is opened under the other loopback name")
                .isEqualTo("http://127.0.0.1:18282");
        assertThat(ShipyardService.awayFromTheHostOf("http://127.0.0.1:8282", "http://127.0.0.1:18282"))
                .isEqualTo("http://localhost:18282");
        assertThat(ShipyardService.awayFromTheHostOf("http://localhost:8282", "http://build.example.com:18282"))
                .isEqualTo("http://build.example.com:18282");
        assertThat(ShipyardService.awayFromTheHostOf("https://root.example.com", "http://root.example.com:18282"))
                .as("no second name to switch to").isEqualTo("http://root.example.com:18282");
        verifyNoInteractions(this.handoffClient);
    }

    @Test
    void aServerThatIsNotRunningCannotBeOpened() {
        serverIs(new ContainerStatus(ContainerState.STOPPED, null), Optional.empty());

        assertThatThrownBy(() -> this.service.consoleLink("kit", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The console of 'kit' cannot be opened: Run the server first");

        serverIs(new ContainerStatus(ContainerState.STARTING, 18282), Optional.empty());
        assertThatThrownBy(() -> this.service.consoleLink("kit", null))
                .hasMessage("The console of 'kit' cannot be opened: The container is still starting");

        serverIs(running("off"), Optional.empty());
        assertThatThrownBy(() -> this.service.consoleLink("kit", null))
                .hasMessage("The console of 'kit' cannot be opened: This server runs headless; its screens are "
                        + "turned off (spring.ai.playground.ui.enabled=false)");
    }

    @Test
    void consoleStatesAreLoadedOffTheCallingThreadAndAFailureIsReportedPerServer() throws Exception {
        serverIs(running("open"), Optional.empty());
        doThrow(new IllegalArgumentException("No server named 'gone'")).when(this.service).state("gone");
        Map<String, ConsoleInfo> loaded = new ConcurrentHashMap<>();
        Map<String, String> threads = new ConcurrentHashMap<>();
        CountDownLatch done = new CountDownLatch(2);

        this.service.loadConsoleInfo(List.of("kit", "gone"), (serverName, console) -> {
            loaded.put(serverName, console);
            threads.put(serverName, Thread.currentThread().getName());
            done.countDown();
        });

        assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(loaded.get("kit").access()).isEqualTo(ConsoleAccess.OPEN);
        assertThat(loaded.get("gone").access()).isEqualTo(ConsoleAccess.UNAVAILABLE);
        assertThat(loaded.get("gone").reason()).isEqualTo(ConsoleReason.LOOKUP_FAILED);
        assertThat(loaded.get("gone").failure()).isEqualTo("No server named 'gone'");
        assertThat(threads.values()).containsOnly("shipyard-console-info");
    }

    @Test
    void aLookupFailureWithoutAMessageIsReportedByItsKind() throws Exception {
        doThrow(new IllegalStateException()).when(this.service).state("silent");
        Map<String, ConsoleInfo> loaded = new ConcurrentHashMap<>();
        CountDownLatch done = new CountDownLatch(1);

        this.service.loadConsoleInfo(List.of("silent"), (serverName, console) -> {
            loaded.put(serverName, console);
            done.countDown();
        });

        assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(loaded.get("silent").reason()).isEqualTo(ConsoleReason.LOOKUP_FAILED);
        assertThat(loaded.get("silent").failure()).isEqualTo("IllegalStateException");
    }
}
