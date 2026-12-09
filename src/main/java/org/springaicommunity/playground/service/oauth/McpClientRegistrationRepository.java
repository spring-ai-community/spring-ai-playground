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
package org.springaicommunity.playground.service.oauth;

import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;
import java.util.stream.Stream;

@Component
public class McpClientRegistrationRepository implements ClientRegistrationRepository, Iterable<ClientRegistration> {

    private final ConcurrentMap<String, Supplier<ClientRegistration>> sources = new ConcurrentHashMap<>();

    private record Registered(ClientRegistration registration) implements Supplier<ClientRegistration> {

        @Override
        public ClientRegistration get() {
            return this.registration;
        }
    }

    @Override
    public ClientRegistration findByRegistrationId(String registrationId) {
        Supplier<ClientRegistration> source = this.sources.get(registrationId);
        if (source == null) return null;
        ClientRegistration registration = source.get();
        if (!(source instanceof Registered)) {
            this.sources.replace(registrationId, source, new Registered(registration));
        }
        return registration;
    }

    public void register(ClientRegistration registration) {
        this.sources.put(registration.getRegistrationId(), new Registered(registration));
    }

    public void registerOnDemand(String registrationId, Supplier<ClientRegistration> onDemand) {
        this.sources.put(registrationId, onDemand);
    }

    public void unregister(String registrationId) {
        this.sources.remove(registrationId);
    }

    public boolean contains(String registrationId) {
        return this.sources.containsKey(registrationId);
    }

    public int size() {
        return (int) registered().count();
    }

    @Override
    public Iterator<ClientRegistration> iterator() {
        return registered().iterator();
    }

    private Stream<ClientRegistration> registered() {
        return this.sources.values().stream().filter(Registered.class::isInstance).map(Supplier::get);
    }
}
