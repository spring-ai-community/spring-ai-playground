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
package org.springaicommunity.playground.service.tool.runtime;

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.tool.policy.EffectivePolicyResolver.EffectivePolicy;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.DatagramSocket;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.nio.channels.Channel;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.spi.FileSystemProvider;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class SandboxClassSurfaceTest {

    private static final Path SHIPPED_CONFIGURATION = Path.of("src/main/resources/application.yaml");
    private static final Path TEST_CONFIGURATION = Path.of("src/test/resources/application.yaml");
    private static final Path REVIEWED_CLASS_LIST = Path.of("src/test/resources/tool/sandbox-reviewed-jdk-classes.txt");
    private static final String CLASS_FILE_SUFFIX = ".class";
    private static final String HOW_TO_CLASSIFY = "Check what each class can do beyond computing a value: open a "
            + "file or a socket, start a thread or a process, load a class, read the host configuration, or change "
            + "state shared by the whole JVM. Add a class that can do any of these to js-sandbox.deny-classes in "
            + "both application.yaml files, and every other class to " + REVIEWED_CLASS_LIST;
    private static final List<Class<?>> TYPES_NO_TOOL_MAY_OBTAIN = List.of(
            File.class, Path.class, FileSystem.class, FileSystemProvider.class, Channel.class,
            URL.class, URLConnection.class, Socket.class, ServerSocket.class, DatagramSocket.class,
            Process.class, ProcessHandle.class, Runtime.class, Module.class, ModuleLayer.class,
            ClassLoader.class, MethodHandles.Lookup.class, Member.class);

    private static final ClassLists SHIPPED = ClassLists.read(SHIPPED_CONFIGURATION);
    private static final EffectivePolicy DEFAULT_POLICY = new EffectivePolicy(SHIPPED.allow(), SHIPPED.deny(),
            false, false, false, false, false, 500_000L, 30L, true, null, null, null);
    private static final List<Class<?>> REACHABLE_BY_NAME = publicJdkClasses().stream()
            .filter(type -> JsToolExecutor.isClassAllowed(type.getName(), DEFAULT_POLICY))
            .toList();

    private record ClassLists(Set<String> allow, Set<String> deny) {

        static ClassLists read(Path configuration) {
            try (Reader reader = Files.newBufferedReader(configuration, StandardCharsets.UTF_8)) {
                for (Object document : new Yaml().loadAll(reader)) {
                    Map<?, ?> sandbox = findSandbox(document);
                    if (sandbox != null) {
                        return new ClassLists(names(sandbox.get("allow-classes")), names(sandbox.get("deny-classes")));
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            throw new IllegalStateException("no js-sandbox block in " + configuration);
        }

        private static Map<?, ?> findSandbox(Object node) {
            if (!(node instanceof Map<?, ?> map)) return null;
            if (map.get("js-sandbox") instanceof Map<?, ?> sandbox) return sandbox;
            for (Object child : map.values()) {
                Map<?, ?> found = findSandbox(child);
                if (found != null) return found;
            }
            return null;
        }

        private static Set<String> names(Object node) {
            Set<String> names = new TreeSet<>();
            if (node instanceof List<?> entries) entries.forEach(entry -> names.add(entry.toString()));
            return names;
        }
    }

    @Test
    void everyJdkClassAToolCanLookUpHasBeenReviewed() {
        Set<String> reviewed = reviewedClassNames();

        List<String> unreviewed = REACHABLE_BY_NAME.stream().map(Class::getName)
                .filter(name -> !reviewed.contains(name))
                .toList();

        assertThat(unreviewed).as("JDK %s classes a tool without capabilities can look up but nobody reviewed. %s",
                Runtime.version().feature(), HOW_TO_CLASSIFY).isEmpty();
    }

    @Test
    void noReviewedClassIsAlsoDenied() {
        List<String> deniedButListed = reviewedClassNames().stream()
                .filter(name -> !JsToolExecutor.isClassAllowed(name, DEFAULT_POLICY))
                .toList();

        assertThat(deniedButListed).as("classes in %s that the default lists deny", REVIEWED_CLASS_LIST).isEmpty();
    }

    @Test
    void noLookUpLeadsToAnObjectThatOpensFilesSocketsProcessesOrClasses() {
        Map<String, String> obtainable = new TreeMap<>();

        reachableThroughPublicMembers().forEach((type, origin) -> {
            if (TYPES_NO_TOOL_MAY_OBTAIN.stream().anyMatch(forbidden -> forbidden.isAssignableFrom(type))) {
                obtainable.put(type.getName(), origin);
            }
        });

        assertThat(obtainable).as("types a tool without capabilities can obtain, with the member that returns them")
                .isEmpty();
    }

    @Test
    void noDeniedClassIsNestedInAClassAToolCanLookUp() {
        List<String> reachableAsAMember = REACHABLE_BY_NAME.stream()
                .flatMap(type -> Stream.of(type.getDeclaredClasses()))
                .filter(nested -> Modifier.isPublic(nested.getModifiers()))
                .map(Class::getName)
                .filter(name -> !JsToolExecutor.isClassAllowed(name, DEFAULT_POLICY))
                .toList();

        assertThat(reachableAsAMember).as("denied classes a tool can still reach as a member of an allowed class")
                .isEmpty();
    }

    @Test
    void aClassNestedInADeniedClassIsDenied() {
        assertThat(JsToolExecutor.isClassAllowed("java.lang.ProcessBuilder$Redirect", DEFAULT_POLICY)).isFalse();
        assertThat(JsToolExecutor.isClassAllowed("java.lang.System$Logger$Level", DEFAULT_POLICY)).isFalse();
        assertThat(JsToolExecutor.isClassAllowed("java.util.Map$Entry", DEFAULT_POLICY)).isTrue();
    }

    @Test
    void theTestConfigurationDeniesTheSameClassesAsTheShippedOne() {
        assertThat(ClassLists.read(TEST_CONFIGURATION).deny()).as("deny-classes in %s", TEST_CONFIGURATION)
                .isEqualTo(SHIPPED.deny());
    }

    private static Map<Class<?>, String> reachableThroughPublicMembers() {
        Set<Class<?>> withoutMemberAccess = JsToolExecutor.hostClassesWithoutMemberAccess(DEFAULT_POLICY);
        Map<Class<?>, String> originByType = new LinkedHashMap<>();
        Set<Class<?>> lookedUp = new LinkedHashSet<>(REACHABLE_BY_NAME);
        Deque<Class<?>> pending = new ArrayDeque<>(REACHABLE_BY_NAME);
        while (!pending.isEmpty()) {
            Class<?> current = pending.poll();
            if (withoutMemberAccess.stream().anyMatch(denied -> denied.isAssignableFrom(current))) continue;
            boolean staticMembersToo = lookedUp.contains(current);
            for (Method method : current.getMethods()) {
                if (!staticMembersToo && Modifier.isStatic(method.getModifiers())) continue;
                visit(method.getReturnType(), current.getName() + "#" + method.getName(), lookedUp, originByType,
                        pending);
            }
            for (Field field : current.getFields()) {
                if (!staticMembersToo && Modifier.isStatic(field.getModifiers())) continue;
                visit(field.getType(), current.getName() + "." + field.getName(), lookedUp, originByType, pending);
            }
        }
        return originByType;
    }

    private static void visit(Class<?> declared, String origin, Set<Class<?>> lookedUp,
                              Map<Class<?>, String> originByType, Deque<Class<?>> pending) {
        Class<?> type = declared;
        while (type.isArray()) type = type.getComponentType();
        if (type.isPrimitive() || lookedUp.contains(type) || originByType.containsKey(type)) return;
        originByType.put(type, origin);
        pending.add(type);
    }

    private static Set<String> reviewedClassNames() {
        try (Stream<String> lines = Files.lines(REVIEWED_CLASS_LIST, StandardCharsets.UTF_8)) {
            Set<String> names = new TreeSet<>();
            lines.map(String::strip).filter(line -> !line.isEmpty()).forEach(names::add);
            return names;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<Class<?>> publicJdkClasses() {
        List<Class<?>> found = new ArrayList<>();
        FileSystem runtimeImage = FileSystems.getFileSystem(URI.create("jrt:/"));
        try (Stream<Path> modules = Files.list(runtimeImage.getPath("/modules"))) {
            for (Path module : modules.toList()) {
                try (Stream<Path> files = Files.walk(module)) {
                    files.map(file -> module.relativize(file).toString())
                            .filter(file -> file.endsWith(CLASS_FILE_SUFFIX))
                            .map(file -> file.substring(0, file.length() - CLASS_FILE_SUFFIX.length())
                                    .replace('/', '.'))
                            .filter(SandboxClassSurfaceTest::isInAnAllowedPackage)
                            .map(SandboxClassSurfaceTest::loadIfPublic)
                            .filter(type -> type != null)
                            .forEach(found::add);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return found.stream().sorted((left, right) -> left.getName().compareTo(right.getName())).toList();
    }

    private static boolean isInAnAllowedPackage(String className) {
        return SHIPPED.allow().stream()
                .filter(pattern -> pattern.endsWith(".*"))
                .anyMatch(pattern -> className.startsWith(pattern.substring(0, pattern.length() - 1)));
    }

    private static Class<?> loadIfPublic(String className) {
        Class<?> type;
        try {
            type = Class.forName(className, false, ClassLoader.getSystemClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
        if (type.isAnonymousClass() || type.isLocalClass()) return null;
        if (!type.getModule().isExported(type.getPackageName())) return null;
        for (Class<?> enclosing = type; enclosing != null; enclosing = enclosing.getEnclosingClass()) {
            if (!Modifier.isPublic(enclosing.getModifiers())) return null;
        }
        return type;
    }
}
