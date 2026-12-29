package com.jme3.shader.shaderc;

import com.jme3.asset.AssetInfo;
import com.jme3.asset.AssetKey;
import com.jme3.asset.AssetLoader;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import jme3tools.shader.ShaderDebug;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.shaderc.Shaderc;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.lwjgl.system.MemoryUtil.NULL;

/**
 * Loads GLSL source and compiles it to SPIR-V with Shaderc.
 */
public class ShadercLoader implements AssetLoader {

    /**
     * Optimization level of compilation.
     */
    public enum Optimization {

        /**
         * No optimization.
         */
        None(Shaderc.shaderc_optimization_level_zero),
        /**
         * Optimize for size.
         */
        Size(Shaderc.shaderc_optimization_level_size),
        /**
         * Optimize for performance.
         */
        Performance(Shaderc.shaderc_optimization_level_performance);

        private final int optimization;

        Optimization(int optimization) {
            this.optimization = optimization;
        }

        /**
         * Returns the enum.
         *
         * @return enum
         */
        public int getEnum() {
            return optimization;
        }

    }

    private static final Logger LOG = Logger.getLogger(ShadercLoader.class.getName());
    private static final Compiler shaderc = new Compiler();

    @Override
    public Object load(AssetInfo assetInfo) throws IOException {
        if (!(assetInfo.getKey() instanceof Key)) {
            throw new IllegalArgumentException("Requires " + Key.class.getName());
        }
        Key key = (Key)assetInfo.getKey();
        try (InputStream in = assetInfo.openStream()) {
            BufferedReader reader = new BufferedReader(new InputStreamReader(in));
            StringBuilder code = new StringBuilder();
            for (String line; (line = reader.readLine()) != null; ) {
                code.append(line).append('\n');
            }
            return compile(key, code.toString());
        }
    }

    /**
     * Compiles GLSL source to SPIR-V.
     *
     * @param key key naming the stage, entry point and optimization
     * @param code GLSL source
     * @return SPIR-V bytecode
     * @throws RuntimeException if compilation fails
     */
    public static ByteBuffer compile(Key key, String code) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long preprocessed = Shaderc.shaderc_compile_into_preprocessed_text(shaderc.getHandle(), code,
                    key.getType().getEnum(ShadercEnums.instance), key.getPath(), key.getEntryPoint(), NULL);
            handleCompileCodes(preprocessed, key.getPath(), code);
            ByteBuffer bytecode = Objects.requireNonNull(Shaderc.shaderc_result_get_bytes(preprocessed));
            long options = Shaderc.shaderc_compile_options_initialize();
            Shaderc.shaderc_compile_options_set_optimization_level(options, key.getOptimization().getEnum());
            long compiled = Shaderc.shaderc_compile_into_spv(shaderc.getHandle(), bytecode,
                    key.getType().getEnum(ShadercEnums.instance), stack.UTF8(key.getPath()), stack.UTF8(key.getPath()), options);
            Shaderc.shaderc_compile_options_release(options);
            handleCompileCodes(compiled, key.getPath(), code);
            return Shaderc.shaderc_result_get_bytes(compiled);
        }
    }

    private static void handleCompileCodes(long result, String name, String code) {
        int status = Shaderc.shaderc_result_get_compilation_status(result);
        if (status != Shaderc.shaderc_compilation_status_success) {
            LOG.log(Level.SEVERE, "Bad compile of {0}:\n{1}", new Object[] {name, ShaderDebug.formatShaderSource(code)});
            throw new RuntimeException("Failed to compile " + name + ":\n" + Shaderc.shaderc_result_get_error_message(result));
        }
        long warnings = Shaderc.shaderc_result_get_num_warnings(result);
        if (warnings > 0) {
            LOG.log(Level.WARNING, "Compiled with {0} warning{1}: {2}", new Object[]{warnings, (warnings == 1 ? "" : "s"), name});
        } else {
            LOG.log(Level.FINER, "Compiled with no warnings: {0}", name);
        }
    }

    /**
     * Creates a key with the entry point {@code main}.
     *
     * @param name asset path
     * @param stage shader stage
     * @return key
     */
    public static Key key(String name, ShaderType stage) {
        return new Key(name, stage, "main");
    }

    /**
     * Creates a key.
     *
     * @param name asset path
     * @param stage shader stage
     * @param entry entry point
     * @return key
     */
    public static Key key(String name, ShaderType stage, String entry) {
        return new Key(name, stage, entry);
    }

    private static class Compiler implements Destructable {

        private final ResourceLifecycle lifecycle;
        private final long handle;

        private Compiler() {
            handle = Shaderc.shaderc_compiler_initialize();
            if (handle == NULL) {
                throw new NullPointerException("Failed to initialize Shaderc compiler.");
            }
            lifecycle = new ResourceLifecycle(this, () -> Shaderc.shaderc_compiler_release(handle));
        }

        @Override
        public ResourceLifecycle getLifecycle() {
            return lifecycle;
        }

        public long getHandle() {
            return handle;
        }

    }

    /**
     * Key of a shader compiled by {@link ShadercLoader}.
     */
    public static class Key extends AssetKey<ByteBuffer> {

        private final ShaderType type;
        private final String entryPoint;
        private Optimization optimization = Optimization.Performance;

        /**
         * Creates a key.
         *
         * @param name asset path
         * @param type shader stage
         * @param entryPoint entry point
         */
        public Key(String name, ShaderType type, String entryPoint) {
            super(name);
            this.type = type;
            this.entryPoint = entryPoint;
        }

        /**
         * Sets the optimization.
         *
         * @param optimization optimization
         */
        public void setOptimization(Optimization optimization) {
            this.optimization = optimization;
        }

        /**
         * Returns the type.
         *
         * @return type
         */
        public ShaderType getType() {
            return type;
        }

        /**
         * Returns the entry point.
         *
         * @return entry point
         */
        public String getEntryPoint() {
            return entryPoint;
        }

        /**
         * Returns the optimization.
         *
         * @return optimization
         */
        public Optimization getOptimization() {
            return optimization;
        }

        @Override
        public boolean equals(Object o) {
            if (o == null || getClass() != o.getClass()) return false;
            if (!super.equals(o)) return false;
            Key key = (Key) o;
            return type == key.type && Objects.equals(entryPoint, key.entryPoint) && Objects.equals(optimization, key.optimization);
        }

        @Override
        public int hashCode() {
            return Objects.hash(super.hashCode(), type, entryPoint, optimization);
        }

    }

}
