package org.jmonkeyengine.screenshottests;

import com.jme3.asset.DesktopAssetManager;
import com.jme3.export.binary.BinaryExporter;
import com.jme3.math.Vector3f;
import com.jme3.scene.Spatial;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jmonkeyengine.screenshottests.testframework.ScreenshotTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Expands the shared screenshot factories and the desktop JUnit parameters on the build JVM.
 * The browser gets direct calls to the factories, without a test runner or runtime reflection.
 */
public final class GenerateScreenshotCatalog {
    private static final String PACKAGE = "org.jmonkeyengine.screenshottests.";
    private final Map<String, String> cases = new TreeMap<>();

    private GenerateScreenshotCatalog() {
    }

    public static void main(String[] args) throws ReflectiveOperationException, IOException {
        GenerateScreenshotCatalog catalog = new GenerateScreenshotCatalog();
        for (int i = 1; i < args.length; i++) {
            catalog.scan(Path.of(args[i]));
        }
        Path output = Path.of(args[0]);
        catalog.write(output);
        // The SAX-based Ogre loader runs here. Binary export, reimport and animation run in WebGL2.
        DesktopAssetManager assets = new DesktopAssetManager(true);
        Spatial oto = assets.loadModel("Models/Oto/Oto.mesh.xml");
        Path model = output.resolve("resources/Models/Oto/Converted.j3o");
        Files.createDirectories(model.getParent());
        BinaryExporter.getInstance().save(oto, model.toFile());
    }

    private void scan(Path root) throws IOException, ReflectiveOperationException {
        Path scenarios = root.resolve(PACKAGE.replace('.', '/') + "scenarios");
        if (!Files.isDirectory(scenarios)) {
            return;
        }
        try (Stream<Path> files = Files.walk(scenarios)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                String path = root.relativize(file).toString().replace(File.separatorChar, '.');
                if (!path.endsWith(".class") || path.contains("$")) {
                    continue;
                }
                Class<?> type = Class.forName(path.substring(0, path.length() - 6));
                for (Method method : type.getDeclaredMethods()) {
                    int modifiers = method.getModifiers();
                    if (Modifier.isStatic(modifiers) && Modifier.isPublic(modifiers)
                            && method.getReturnType() == ScreenshotTest.class
                            && method.getName().startsWith("test")) {
                        register(method);
                    }
                }
            }
        }
    }

    private void register(Method factory) throws ReflectiveOperationException {
        String owner = factory.getDeclaringClass().getName();
        String name = factory.getName();
        String call = owner + "." + name;
        if (factory.getParameterCount() == 0) {
            add(name, name.equals("testOgreConvert")
                    ? owner + ".roundTrip(\"Models/Oto/Converted.j3o\")" : call + "()");
            return;
        }

        Class<?> desktop = Class.forName(owner.replace(".scenarios.", ".").replace(".Scenario", ".Test"));
        Method test = Arrays.stream(desktop.getDeclaredMethods())
                .filter((Method method) -> method.getName().equals(name)).findFirst().orElseThrow();
        ValueSource values = test.getAnnotation(ValueSource.class);
        if (values != null && values.booleans().length > 0) {
            for (boolean value : values.booleans()) {
                add(name + "_" + value, call + "(" + value + ")");
            }
            return;
        }
        MethodSource source = test.getAnnotation(MethodSource.class);
        if (source == null || source.value().length != 1) {
            throw new IllegalArgumentException("Expected a single desktop parameter provider for " + call);
        }
        Method provider = desktop.getDeclaredMethod(source.value()[0]);
        provider.setAccessible(true);
        try (Stream<?> rows = (Stream<?>) provider.invoke(null)) {
            rows.forEach((Object row) -> {
                Object[] valuesForCase = ((Arguments) row).get();
                String parameters = Arrays.stream(valuesForCase).skip(1)
                        .map(GenerateScreenshotCatalog::literal).collect(Collectors.joining(", "));
                add(name + "_" + valuesForCase[0], call + "(" + parameters + ")");
            });
        }
    }

    private static String literal(Object value) {
        if (value instanceof Vector3f) {
            Vector3f v = (Vector3f) value;
            return "new com.jme3.math.Vector3f(" + v.x + "f, " + v.y + "f, " + v.z + "f)";
        }
        if (value instanceof Float) {
            return value + "f";
        }
        if (value instanceof Integer || value instanceof Boolean) {
            return value.toString();
        }
        throw new IllegalArgumentException("Unsupported screenshot argument " + value);
    }

    private void add(String name, String call) {
        if (!name.matches("[a-zA-Z0-9_]+") || cases.putIfAbsent(name, call) != null) {
            throw new IllegalArgumentException("Invalid or duplicate screenshot name " + name);
        }
    }

    private void write(Path output) throws IOException {
        if (cases.isEmpty()) {
            throw new IllegalStateException("No shared screenshot tests found");
        }
        Path list = output.resolve("resources/META-INF/jme-web/screenshots.txt");
        Files.createDirectories(list.getParent());
        Files.write(list, cases.keySet());
        StringBuilder source = new StringBuilder("package " + PACKAGE + "testframework;\n\n")
                .append("final class ScreenshotCatalog {\n")
                .append("    private ScreenshotCatalog() {\n    }\n\n")
                .append("    static ScreenshotTest create(String name) {\n")
                .append("        switch (name) {\n");
        for (Map.Entry<String, String> entry : cases.entrySet()) {
            source.append("            case \"").append(entry.getKey()).append("\":\n")
                    .append("                return ").append(entry.getValue()).append(";\n");
        }
        source.append("            default:\n")
                .append("                throw new IllegalArgumentException(")
                .append("\"Unknown screenshot \" + name);\n")
                .append("        }\n    }\n}\n");
        Path file = output.resolve("java").resolve(PACKAGE.replace('.', '/'))
                .resolve("testframework/ScreenshotCatalog.java");
        Files.createDirectories(file.getParent());
        Files.writeString(file, source);
    }
}
