/* Copyright (c) 2025-2026, Nostr Game Engine */
package org.jmonkeyengine.gradle.webimage;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.teavm.classlib.ReflectionContext;
import org.teavm.classlib.ReflectionSupplier;
import org.teavm.model.AccessLevel;
import org.teavm.model.ClassReader;
import org.teavm.model.ElementModifier;
import org.teavm.model.FieldReader;
import org.teavm.model.MethodDescriptor;
import org.teavm.model.MethodReader;
import org.teavm.model.ValueType;

/**
 * Combine the reflection registrations from the application and its dependencies.
 */
@SuppressWarnings("deprecation")
public final class GraalReflection implements ReflectionSupplier {
    private final Map<String, Profile> profiles = new HashMap<>();

    private static final class Profile {
        private boolean fields;
        private boolean methods;
        private boolean constructors;
        private boolean publicMethods;
        private boolean publicConstructors;
        private boolean publicFields;
        private final Set<String> namedFields = new HashSet<>();
        private final Set<String> namedMethods = new HashSet<>();
    }

    public GraalReflection() throws IOException {
        try (BufferedReader loaders = resource("loaders");
                BufferedReader extra = resource("extra");
                BufferedReader files = resource("profiles")) {
            loaders.lines().forEach(type -> register(type, false));
            extra.lines().forEach(type -> register(type, true));
            for (String file : files.lines().toList()) {
                try (BufferedReader reader = resource(file)) {
                    read(reader);
                }
            }
        }
    }

    private static BufferedReader resource(String name) throws IOException {
        InputStream stream = GraalReflection.class.getResourceAsStream("/META-INF/jme-reflection/" + name);
        if (stream == null) {
            throw new IOException("Missing jME reflection metadata: " + name);
        }
        return new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }

    private void register(String name, boolean all) {
        Profile profile = profiles.computeIfAbsent(name, key -> new Profile());
        profile.constructors = true;
        profile.fields |= all;
        profile.methods |= all;
    }

    private void read(Reader input) {
        JsonElement json = JsonParser.parseReader(input);
        if (json.isJsonObject()) {
            json = json.getAsJsonObject().get("reflection");
        }
        if (json == null) {
            return;
        }
        for (JsonElement entry : json.getAsJsonArray()) {
            JsonObject type = entry.getAsJsonObject();
            JsonElement key = type.has("type") ? type.get("type") : type.get("name");
            if (key == null || !key.isJsonPrimitive()) {
                continue;
            }
            String name = key.getAsString();
            if (name.startsWith("[") || name.startsWith("jdk.") || name.startsWith("sun.")
                    || name.startsWith("com.jme3.scene.plugins.ogre.")) {
                continue;
            }
            if (name.startsWith("java.")) {
                // Cloner needs explicitly registered methods such as ArrayList.clone().
                // Class-wide JVM flags also expose implementation details absent on the web.
                if (type.has("methods")) {
                    readMethods(type, profiles.computeIfAbsent(name, ignored -> new Profile()));
                }
                continue;
            }
            Profile p = profiles.computeIfAbsent(name, ignored -> new Profile());
            p.constructors |= flag(type, "allDeclaredConstructors");
            p.publicConstructors |= flag(type, "allPublicConstructors");
            p.fields |= flag(type, "allDeclaredFields");
            p.publicFields |= flag(type, "allPublicFields");
            p.methods |= flag(type, "allDeclaredMethods");
            p.publicMethods |= flag(type, "allPublicMethods");
            if (type.has("fields")) {
                for (JsonElement field : type.getAsJsonArray("fields")) {
                    p.namedFields.add(field.getAsJsonObject().get("name").getAsString());
                }
            }
            readMethods(type, p);
        }
    }

    private static void readMethods(JsonObject type, Profile p) {
        if (type.has("methods")) {
            for (JsonElement element : type.getAsJsonArray("methods")) {
                JsonObject method = element.getAsJsonObject();
                String id = method.get("name").getAsString();
                if (method.has("parameterTypes")) {
                    List<String> args = new ArrayList<>();
                    method.getAsJsonArray("parameterTypes").forEach(arg -> args.add(arg.getAsString()));
                    id += "(" + String.join(",", args) + ")";
                }
                p.namedMethods.add(id);
            }
        }
    }

    private static boolean flag(JsonObject type, String key) {
        return type.has(key) && type.get(key).getAsBoolean();
    }

    @Override
    public boolean isClassFoundByName(ReflectionContext context, String name) {
        return profiles.containsKey(name) && context.getClassSource().get(name) != null;
    }

    @Override
    public Collection<String> getAccessibleFields(ReflectionContext context, String name) {
        Profile p = profiles.get(name);
        ClassReader type = p == null ? null : context.getClassSource().get(name);
        if (type == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (FieldReader field : type.getFields()) {
            if (p.fields || p.namedFields.contains(field.getName())
                    || (p.publicFields && field.getLevel() == AccessLevel.PUBLIC)) {
                result.add(field.getName());
            }
        }
        return result;
    }

    @Override
    public Collection<MethodDescriptor> getAccessibleMethods(ReflectionContext context, String name) {
        Profile p = profiles.get(name);
        ClassReader type = p == null ? null : context.getClassSource().get(name);
        if (type == null) {
            return List.of();
        }
        List<MethodDescriptor> result = new ArrayList<>();
        for (MethodReader method : type.getMethods()) {
            String id = method.getName();
            // JSO rewrites direct calls to browser bindings. Their native declarations
            // have no Java body for a reflection invocation thunk.
            if (id.equals("<clinit>") || method.hasModifier(ElementModifier.NATIVE)) {
                continue;
            }
            boolean isPublic = method.getLevel() == AccessLevel.PUBLIC;
            boolean all = id.equals("<init>") ? p.constructors || (isPublic && p.publicConstructors)
                    : p.methods || (isPublic && p.publicMethods);
            if (all || p.namedMethods.contains(id) || (!p.namedMethods.isEmpty()
                    && p.namedMethods.contains(methodSignature(method.getDescriptor())))) {
                result.add(method.getDescriptor());
            }
        }
        return result;
    }

    private static String methodSignature(MethodDescriptor descriptor) {
        StringBuilder result = new StringBuilder(descriptor.getName()).append('(');
        for (int index = 0; index < descriptor.parameterCount(); index++) {
            if (index > 0) {
                result.append(',');
            }
            result.append(javaTypeName(descriptor.parameterType(index)));
        }
        return result.append(')').toString();
    }

    private static String javaTypeName(ValueType type) {
        if (type instanceof ValueType.Object) {
            return ((ValueType.Object) type).getClassName();
        }
        if (type instanceof ValueType.Array) {
            return javaTypeName(((ValueType.Array) type).getItemType()) + "[]";
        }
        if (type instanceof ValueType.Primitive) {
            switch (((ValueType.Primitive) type).getKind()) {
                case BOOLEAN:
                    return "boolean";
                case BYTE:
                    return "byte";
                case SHORT:
                    return "short";
                case INTEGER:
                    return "int";
                case LONG:
                    return "long";
                case FLOAT:
                    return "float";
                case CHARACTER:
                    return "char";
                case DOUBLE:
                    return "double";
                default:
                    throw new IllegalArgumentException("Unsupported primitive type " + type);
            }
        }
        return "void";
    }
}
