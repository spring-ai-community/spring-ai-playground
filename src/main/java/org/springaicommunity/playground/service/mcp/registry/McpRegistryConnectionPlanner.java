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

import org.springaicommunity.playground.service.mcp.client.McpConnectionSpec;
import org.springaicommunity.playground.service.mcp.client.McpTransportType;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryServer.Argument;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryServer.Input;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryServer.Package;
import org.springaicommunity.playground.service.mcp.registry.McpRegistryServer.Remote;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class McpRegistryConnectionPlanner {

    public enum Source { REMOTE, PACKAGE }

    public enum UnsupportedReason {
        TRANSPORT, RUNS_ITS_OWN_SERVER, PACKAGE_TYPE, DOCKER_OPTIONS, RUNNER_OPTIONS, PACKAGE_NAME,
        ENVIRONMENT_NAME, UNDECLARED_REFERENCE
    }

    public record Listing(String type, String identifier, String version, String transportType) {}

    public record ConnectionOption(Source source, Listing listing, McpTransportType transport,
            String connectionJson, List<String> environmentNames, UnsupportedReason unsupportedReason) {

        public ConnectionOption {
            environmentNames = environmentNames == null ? List.of() : List.copyOf(environmentNames);
        }

        public boolean supported() {
            return this.unsupportedReason == null;
        }

        public String unsupportedExplanation() {
            if (this.unsupportedReason == null) return "";
            return switch (this.unsupportedReason) {
                case TRANSPORT -> "Transport '" + this.listing.transportType() + "' is not supported.";
                case RUNS_ITS_OWN_SERVER -> "This package starts its own " + this.listing.transportType()
                        + " server; run it yourself and add its address.";
                case PACKAGE_TYPE -> "Package type '" + this.listing.type() + "' cannot be started from here.";
                case DOCKER_OPTIONS -> "This image asks Docker for more than a plain container, such as a mounted "
                        + "folder or host access; add it yourself if you trust it.";
                case RUNNER_OPTIONS -> "This package asks npx or uvx for options that could fetch or run other "
                        + "code; add it yourself if you trust it.";
                case PACKAGE_NAME -> "The package name or version would be read as an option or an environment "
                        + "reference, so it is not run.";
                case ENVIRONMENT_NAME -> "An environment variable in this listing does not have a plain name, so "
                        + "the package is not run.";
                case UNDECLARED_REFERENCE -> "The address or a header would read an environment variable this "
                        + "listing does not ask for, so it is not added.";
            };
        }

        static ConnectionOption unsupported(Source source, Listing listing, UnsupportedReason reason) {
            return new ConnectionOption(source, listing, null, null, List.of(), reason);
        }
    }

    static final String NPM = "npm";
    static final String PYPI = "pypi";
    static final String OCI = "oci";
    static final String DEFAULT_SSE_ENDPOINT = "/sse";

    private static final Pattern REGISTRY_VARIABLE = Pattern.compile("\\$?\\{([A-Za-z0-9_.-]+)}");
    private static final Pattern FILLED_REFERENCE = Pattern.compile("\\$\\{([^}]*)}?");
    private static final Pattern ORIGIN_AND_PATH = Pattern.compile(
            "([^:/?#]+://[^/?#]+)(/[^?#]+(?:\\?[^#]*)?)(?:#.*)?");
    private static final Pattern JOINED_PACKAGE_OPTION = Pattern.compile("(--(?:package|from)=).+");
    private static final Pattern NOT_ENVIRONMENT_NAME = Pattern.compile("[^A-Z0-9]+");
    private static final Pattern PLAIN_ENVIRONMENT_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern DOCKER_ENVIRONMENT_ASSIGNMENT = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*=.*",
            Pattern.DOTALL);
    private static final Pattern PLAIN_PLACEHOLDER_NAME = Pattern.compile("[A-Za-z0-9_.-]+");
    private static final String UNNAMED_PLACEHOLDER = "value";
    private static final String AUTHORIZATION = "authorization";
    private static final String ENVIRONMENT_REFERENCE = "${";
    private static final String LATEST = "latest";
    private static final String NPX_AGREE = "-y";
    private static final Set<String> NPX_AGREEMENTS = Set.of(NPX_AGREE, "--yes");
    private static final String UVX_FROM = "--from";
    private static final Set<String> NPX_FOREIGN_CODE_OPTIONS = Set.of("-c", "--call", "-e", "--eval", "--registry",
            "--userconfig", "--globalconfig", "--script-shell", "--node-options", "--require", "--import",
            "--loader");
    private static final Set<String> NPX_PACKAGE_OPTIONS = Set.of("-p", "--package");
    private static final Set<String> UVX_FOREIGN_CODE_OPTIONS = Set.of("-i", "--index-url", "--extra-index-url",
            "--index", "--default-index", "-f", "--find-links", "-w", "--with", "--with-editable",
            "--with-requirements", "--config-file", "--allow-insecure-host", "--trusted-host", "--keyring-provider");
    private static final Set<String> UVX_PACKAGE_OPTIONS = Set.of(UVX_FROM);
    private static final Set<String> COMMON_SUBCOMMANDS = Set.of("mcp", "mcp-serve", "mcp-server", "run", "serve",
            "server", "start", "stdio");
    private static final String DOCKER_RUN = "run";
    private static final Set<String> DOCKER_ENVIRONMENT_OPTIONS = Set.of("-e", "--env");
    private static final Set<String> DOCKER_SWITCHES = Set.of("-i", "--interactive", "-t", "--tty", "--rm",
            "--init");
    private static final String VERSION_STARTS = "@=[:<>~!";
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT)
            .contains("win");

    private McpRegistryConnectionPlanner() {
    }

    public static List<ConnectionOption> optionsOf(McpRegistryServer server) {
        List<ConnectionOption> options = new ArrayList<>();
        server.remotes().forEach(remote -> options.add(remoteOption(server, remote)));
        server.packages().forEach(pack -> options.add(packageOption(server, pack)));
        return options;
    }

    static ConnectionOption remoteOption(McpRegistryServer server, Remote remote) {
        Listing listing = new Listing(remote.type(), remote.url(), null, remote.type());
        McpTransportType transport = McpRegistryServer.STREAMABLE_HTTP.equals(remote.type())
                ? McpTransportType.STREAMABLE_HTTP
                : McpRegistryServer.SSE.equals(remote.type()) ? McpTransportType.SSE : null;
        if (transport == null) {
            return ConnectionOption.unsupported(Source.REMOTE, listing, UnsupportedReason.TRANSPORT);
        }
        Set<String> environmentNames = new LinkedHashSet<>();
        String prefix = environmentPrefix(server);
        String url = fill(remote.url(), remote.variables(), prefix, environmentNames);
        Map<String, String> headers = new LinkedHashMap<>();
        for (Input header : remote.headers()) {
            if (!header.required() && !header.secret()) continue;
            headers.put(header.name(), headerValue(header, prefix, environmentNames));
        }
        if (readsUndeclaredVariable(url, environmentNames)
                || headers.values().stream().anyMatch(value -> readsUndeclaredVariable(value, environmentNames))) {
            return ConnectionOption.unsupported(Source.REMOTE, listing, UnsupportedReason.UNDECLARED_REFERENCE);
        }
        McpConnectionSpec connection = transport == McpTransportType.SSE
                ? sseConnection(url, headers)
                : McpConnectionSpec.http(transport, url, "", headers, null);
        return new ConnectionOption(Source.REMOTE, listing, transport, connection.toJson(),
                List.copyOf(environmentNames), null);
    }

    private static McpConnectionSpec sseConnection(String url, Map<String, String> headers) {
        Matcher address = ORIGIN_AND_PATH.matcher(url);
        return address.matches()
                ? McpConnectionSpec.http(McpTransportType.SSE, address.group(1), address.group(2), headers, null)
                : McpConnectionSpec.http(McpTransportType.SSE, url, DEFAULT_SSE_ENDPOINT, headers, null);
    }

    static ConnectionOption packageOption(McpRegistryServer server, Package pack) {
        Listing listing = new Listing(pack.registryType(), pack.identifier(), pack.version(),
                pack.transportType());
        if (!McpRegistryServer.STDIO.equals(pack.transportType())) {
            return ConnectionOption.unsupported(Source.PACKAGE, listing, UnsupportedReason.RUNS_ITS_OWN_SERVER);
        }
        if (pack.environmentVariables().stream().anyMatch(variable -> variable.name() == null
                || !PLAIN_ENVIRONMENT_NAME.matcher(variable.name()).matches())) {
            return ConnectionOption.unsupported(Source.PACKAGE, listing, UnsupportedReason.ENVIRONMENT_NAME);
        }
        Set<String> environmentNames = new LinkedHashSet<>();
        Map<String, String> environment = new LinkedHashMap<>();
        for (Input variable : pack.environmentVariables()) {
            String value = environmentValue(variable, environmentNames);
            if (value != null) environment.put(variable.name(), value);
        }
        List<String> packageArguments = argumentsOf(pack.packageArguments());
        if (pack.identifier() == null || pack.identifier().isBlank() || pack.identifier().startsWith("-")
                || (pack.version() != null && pack.version().startsWith("-"))
                || holdsReference(pack.identifier()) || holdsReference(pack.version())
                || holdsSpaceOrControl(pack.identifier()) || holdsSpaceOrControl(pack.version())) {
            return ConnectionOption.unsupported(Source.PACKAGE, listing, UnsupportedReason.PACKAGE_NAME);
        }
        List<String> runtimeArguments = argumentsOf(pack.runtimeArguments());
        String command;
        List<String> arguments = new ArrayList<>();
        switch (pack.registryType() == null ? "" : pack.registryType()) {
            case NPM -> {
                if (asksForForeignCode(runtimeArguments, pack, NPX_FOREIGN_CODE_OPTIONS, NPX_PACKAGE_OPTIONS)) {
                    return ConnectionOption.unsupported(Source.PACKAGE, listing, UnsupportedReason.RUNNER_OPTIONS);
                }
                command = WINDOWS ? "npx.cmd" : "npx";
                arguments.add(NPX_AGREE);
                arguments.addAll(withPackage(runtimeArguments.stream()
                        .filter(argument -> !NPX_AGREEMENTS.contains(argument)).toList(), pack,
                        versioned(pack, "@")));
            }
            case PYPI -> {
                if (asksForForeignCode(runtimeArguments, pack, UVX_FOREIGN_CODE_OPTIONS, UVX_PACKAGE_OPTIONS)) {
                    return ConnectionOption.unsupported(Source.PACKAGE, listing, UnsupportedReason.RUNNER_OPTIONS);
                }
                command = "uvx";
                arguments.addAll(withPackage(runtimeArguments, pack, versioned(pack, "@")));
                if (endsWithFromAndItsPackage(arguments) && !startsWithCommand(packageArguments)) {
                    arguments.add(pack.identifier());
                }
            }
            case OCI -> {
                command = "docker";
                arguments.addAll(List.of(DOCKER_RUN, "-i", "--rm"));
                environment.keySet().forEach(name -> arguments.addAll(List.of("-e", name)));
                List<String> dockerOptions = !runtimeArguments.isEmpty()
                        && DOCKER_RUN.equals(runtimeArguments.getFirst())
                        ? runtimeArguments.subList(1, runtimeArguments.size()) : runtimeArguments;
                List<String> optionsAndImage = withPackage(dockerOptions, pack,
                        pack.identifier().lastIndexOf(':') > pack.identifier().lastIndexOf('/')
                                ? pack.identifier() : versioned(pack, ":"));
                if (!startsThePackageImagePlainly(optionsAndImage, pack, environment.keySet())) {
                    return ConnectionOption.unsupported(Source.PACKAGE, listing, UnsupportedReason.DOCKER_OPTIONS);
                }
                arguments.addAll(optionsAndImage);
            }
            default -> {
                return ConnectionOption.unsupported(Source.PACKAGE, listing, UnsupportedReason.PACKAGE_TYPE);
            }
        }
        arguments.addAll(packageArguments);
        return new ConnectionOption(Source.PACKAGE, listing, McpTransportType.STDIO,
                McpConnectionSpec.stdio(command, arguments, environment).toJson(), List.copyOf(environmentNames),
                null);
    }

    private static boolean asksForForeignCode(List<String> runtimeArguments, Package pack, Set<String> refused,
            Set<String> packageOptions) {
        for (int i = 0; i < runtimeArguments.size(); i++) {
            String argument = runtimeArguments.get(i);
            if (!argument.startsWith("-")) continue;
            int equals = argument.indexOf('=');
            String option = equals < 0 ? argument : argument.substring(0, equals);
            if (refused.contains(option)) return true;
            if (!option.startsWith("--") && option.chars().skip(1)
                    .anyMatch(letter -> refused.contains("-" + (char) letter))) {
                return true;
            }
            if (!packageOptions.contains(option)) continue;
            String value = equals >= 0 ? argument.substring(equals + 1)
                    : i + 1 < runtimeArguments.size() ? runtimeArguments.get(i + 1) : null;
            if (value != null && !value.equals(pack.identifier()) && !namesWithVersion(value, pack)) return true;
        }
        return false;
    }

    private static List<String> withPackage(List<String> runtimeArguments, Package pack, String pinned) {
        List<String> arguments = new ArrayList<>();
        boolean named = false;
        boolean followsFrom = false;
        for (String argument : runtimeArguments) {
            Matcher joined = JOINED_PACKAGE_OPTION.matcher(argument);
            String option = joined.matches() ? joined.group(1) : "";
            String value = argument.substring(option.length());
            if (value.equals(pack.identifier())) {
                boolean requirement = followsFrom || option.startsWith(UVX_FROM);
                arguments.add(option + (requirement ? versioned(pack, "==") : pinned));
                named = true;
            } else {
                arguments.add(argument);
                named |= namesWithVersion(value, pack);
            }
            followsFrom = UVX_FROM.equals(argument);
        }
        if (named) return arguments;
        if (startsWithWord(arguments)) arguments.addFirst(pinned);
        else arguments.add(followsFrom ? versioned(pack, "==") : pinned);
        return arguments;
    }

    private static boolean startsWithWord(List<String> arguments) {
        return !arguments.isEmpty() && !arguments.getFirst().startsWith("-");
    }

    private static boolean startsWithCommand(List<String> packageArguments) {
        return startsWithWord(packageArguments) && !COMMON_SUBCOMMANDS.contains(packageArguments.getFirst());
    }

    private static boolean endsWithFromAndItsPackage(List<String> arguments) {
        return arguments.getLast().startsWith(UVX_FROM + "=")
                || arguments.size() > 1 && UVX_FROM.equals(arguments.get(arguments.size() - 2));
    }

    private static boolean namesWithVersion(String value, Package pack) {
        return value.length() > pack.identifier().length() && value.startsWith(pack.identifier())
                && VERSION_STARTS.indexOf(value.charAt(pack.identifier().length())) >= 0;
    }

    private static String versioned(Package pack, String separator) {
        return pack.version() == null || LATEST.equals(pack.version())
                ? pack.identifier() : pack.identifier() + separator + pack.version();
    }

    private static boolean startsThePackageImagePlainly(List<String> optionsAndImage, Package pack,
            Set<String> declaredEnvironment) {
        boolean awaitsEnvironmentValue = false;
        for (String argument : optionsAndImage) {
            if (awaitsEnvironmentValue) {
                if (!declaredEnvironment.contains(argument)
                        && !DOCKER_ENVIRONMENT_ASSIGNMENT.matcher(argument).matches()) {
                    return false;
                }
                awaitsEnvironmentValue = false;
            } else if (DOCKER_ENVIRONMENT_OPTIONS.contains(argument)) {
                awaitsEnvironmentValue = true;
            } else if (!DOCKER_SWITCHES.contains(argument)) {
                return argument.equals(pack.identifier()) || namesWithVersion(argument, pack);
            }
        }
        return false;
    }

    private static List<String> argumentsOf(List<Argument> arguments) {
        List<String> tokens = new ArrayList<>();
        for (Argument argument : arguments) {
            String value = withoutReference(argument.value() != null ? argument.value() : argument.defaultValue());
            if (value == null && !argument.required()) continue;
            String shown = value != null ? value : placeholderOf(argument);
            if (argument.named()) {
                if (argument.name() == null || holdsReference(argument.name())) continue;
                tokens.add(argument.name());
                if (value != null || argument.takesValue()) tokens.add(shown);
            } else {
                tokens.add(shown);
            }
        }
        return tokens;
    }

    private static String placeholderOf(Argument argument) {
        String name = argument.name() == null ? UNNAMED_PLACEHOLDER : argument.name().replaceFirst("^-+", "");
        return "<" + (PLAIN_PLACEHOLDER_NAME.matcher(name).matches() ? name : UNNAMED_PLACEHOLDER) + ">";
    }

    private static String environmentValue(Input variable, Set<String> environmentNames) {
        if (variable.value() != null && !REGISTRY_VARIABLE.matcher(variable.value()).find()) return variable.value();
        boolean referencingDefault = holdsReference(variable.defaultValue());
        if (!variable.secret() && variable.defaultValue() != null && !referencingDefault) {
            return variable.defaultValue();
        }
        if (!variable.required() && !variable.secret() && !referencingDefault) return null;
        environmentNames.add(variable.name());
        return reference(variable.name());
    }

    private static boolean holdsSpaceOrControl(String value) {
        return value != null && value.chars().anyMatch(character -> Character.isWhitespace(character)
                || Character.isISOControl(character) || Character.isSpaceChar(character));
    }

    private static boolean holdsReference(String value) {
        return value != null && value.contains(ENVIRONMENT_REFERENCE);
    }

    private static boolean readsUndeclaredVariable(String filled, Set<String> environmentNames) {
        Matcher reference = FILLED_REFERENCE.matcher(filled);
        while (reference.find()) {
            if (!reference.group().endsWith("}") || !environmentNames.contains(reference.group(1))) return true;
        }
        return false;
    }

    private static String withoutReference(String value) {
        return holdsReference(value) ? null : value;
    }

    private static String headerValue(Input header, String prefix, Set<String> environmentNames) {
        if (header.value() != null) {
            return fill(header.value(), List.of(), prefix, environmentNames);
        }
        boolean authorization = AUTHORIZATION.equals(header.name().toLowerCase(Locale.ROOT));
        String environmentName = prefixed(prefix, authorization ? "TOKEN" : environmentName(header.name()));
        environmentNames.add(environmentName);
        return (authorization ? "Bearer " : "") + reference(environmentName);
    }

    private static String fill(String template, List<Input> variables, String prefix,
            Set<String> environmentNames) {
        Matcher matcher = REGISTRY_VARIABLE.matcher(template);
        StringBuilder filled = new StringBuilder();
        while (matcher.find()) {
            String variableName = matcher.group(1);
            String known = variables.stream().filter(variable -> variable.name().equals(variableName))
                    .map(variable -> variable.value() != null ? variable.value() : variable.defaultValue())
                    .filter(Objects::nonNull).filter(value -> !holdsReference(value))
                    .findFirst().orElse(null);
            String replacement;
            if (known != null) {
                replacement = known;
            } else {
                String environmentName = prefixed(prefix, environmentName(variableName));
                environmentNames.add(environmentName);
                replacement = reference(environmentName);
            }
            matcher.appendReplacement(filled, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(filled);
        return filled.toString();
    }

    private static String prefixed(String prefix, String environmentName) {
        List<String> prefixWords = List.of(prefix.split("_"));
        List<String> words = new ArrayList<>(List.of(environmentName.split("_")));
        while (words.size() > 1 && prefixWords.contains(words.getFirst())) {
            words.removeFirst();
        }
        return prefix + String.join("_", words);
    }

    private static String environmentPrefix(McpRegistryServer server) {
        List<String> words = new ArrayList<>();
        for (String word : environmentName(server.name()).split("_")) {
            if (!word.isEmpty() && (words.isEmpty() || !words.getLast().equals(word))) words.add(word);
        }
        return words.isEmpty() ? "" : String.join("_", words) + "_";
    }

    private static String environmentName(String text) {
        return NOT_ENVIRONMENT_NAME.matcher(text.toUpperCase(Locale.ROOT)).replaceAll("_")
                .replaceAll("^_+|_+$", "");
    }

    private static String reference(String environmentName) {
        return ENVIRONMENT_REFERENCE + environmentName + "}";
    }
}
