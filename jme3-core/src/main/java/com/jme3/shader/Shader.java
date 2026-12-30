package com.jme3.shader;

import com.jme3.backend.Engine;
import com.jme3.backend.FrameCycle;
import com.jme3.backend.GraphicsAPI;
import com.jme3.buffer.GpuBuffer;
import com.jme3.commands.CommandBuffer;
import com.jme3.descriptors.*;
import com.jme3.formats.Format;
import com.jme3.mesh.Mesh;
import com.jme3.mesh.VertexInput;
import com.jme3.pipeline.PushConstantRange;
import com.jme3.pipeline.SpecializationConstants;
import com.jme3.shader.vars.*;
import com.jme3.util.struct.RuntimeArrayField;
import com.jme3.util.struct.Std430Struct;

import java.lang.invoke.MethodType;
import java.lang.invoke.SerializedLambda;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Shader written in Java, Groovy or Kotlin, whose methods generate GLSL code.
 *
 * <p>Methods annotated with {@link EntryPoint} are the entry points of the shader's stages,
 * selected by the shader's name among their tags; other methods become GLSL functions when called
 * through {@code call}. Code is written with {@link com.jme3.shader.vars.Var vars}, whose
 * operations emit GLSL as they run, together with the control flow builders of this class, such as
 * {@link #If(Bool, Runnable)} and {@link #For(int, int, Consumer)}, the built-in variables of
 * {@link #gl}, and the functions of {@link #math}. Fields holding {@link Global globals} declare
 * the shader's inputs, outputs, uniforms and other resources.
 *
 * <p>{@link #compile(Engine, FrameCycle, int, boolean)} generates the code of every stage, creates
 * a shader module for each, and creates the descriptor set layouts for the globals used. Other
 * shaders can be imported as libraries with {@link #Import(Shader)}.
 */
public abstract class Shader implements SpecializationTarget {

    /** Graphics API the code is generated for. */
    protected final GraphicsAPI target = GraphicsAPI.Vulkan;
    /** Name of the shader, which selects its entry points by tag. */
    protected final String name;
    /** Generator of the stage being generated, or null outside of generation. */
    protected ShaderLogic logic;
    private final String namespace = getClass().getName().replace('.', '_');
    // descriptor globals in the order they are first generated, by key, and the placeholder index of each
    private final Map<DescriptorId, DescriptorGlobal<?>> generatedDescriptors = new LinkedHashMap<>();
    private final Map<DescriptorId, Integer> bindingPlaceholders = new HashMap<>();
    // binding assigned to each descriptor global used, once every stage is generated
    private final Map<DescriptorId, Integer> assignedBindings = new HashMap<>();
    private final int version = fetchSourceVersion();
    private final Map<Object, Global<?, ?>> availableGlobals = new HashMap<>();
    private final Map<Object, Global<?, ?>> usedGlobals = new HashMap<>();
    private final Map<ShaderStage, String> sources = new EnumMap<>(ShaderStage.class);
    private static final StackWalker STACK = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    // shader function whose body is about to be generated, until it asks calling()
    private Method pendingBody;
    // method each shader function reference refers to, by the reference's class
    private static final Map<Class<?>, Method> REFERENCED_FUNCTIONS = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<ShaderStage, ShaderModule> modules = new EnumMap<>(ShaderStage.class);
    private final Map<String, Integer> vertexAttributeLocations = new HashMap<>();
    private final Map<Integer, Format> nullAttributeFormats = new HashMap<>();
    private final List<DescriptorSetCache<Object>> descriptors = new ArrayList<>();
    private final Map<Integer, Integer> specialization = new HashMap<>();
    // constant_id of each specialization constant used, numbered in the order they are generated
    private final Map<ConstantId, Integer> specializationIds = new HashMap<>();
    // a shader's generation state is its own, so only one thread may compile it at a time
    private final AtomicBoolean compiling = new AtomicBoolean(false);
    private List<DescriptorSetLayout> orderedSetLayouts;
    private DescriptorPool pool;
    /** Built-in variables of the stage being generated. */
    protected BuiltIn gl;
    /** GLSL built-in math functions. */
    protected final GlslMath math = new GlslMath();

    /**
     * Creates a shader.
     */
    public Shader() {
        this("default");
    }

    /**
     * Creates a shader.
     *
     * @param name name of the shader, which selects its entry points by tag
     */
    public Shader(String name) {
        this.name = name;
    }

    private int fetchSourceVersion() {
        ShadingLangs v = getClass().getAnnotation(ShadingLangs.class);
        return v != null ? v.glsl() : 460;
    }

    /**
     * Returns the version.
     *
     * @return version
     */
    public int getVersion() {
        return version;
    }

    /**
     * Generates the code of each stage and creates the shader's resources from it, without debug
     * output.
     *
     * @param engine engine to create the shader's resources with
     * @param frames cycle of frames in flight; descriptor sets are kept per slot of it
     * @param descriptorKeyCount number of different keys each descriptor set is to be allocated
     *                           for; a {@link DescriptorSetKeys} counts once for each set by
     *                           the key it gives that set
     */
    public void compile(Engine engine, FrameCycle frames, int descriptorKeyCount) {
        compile(engine, frames, descriptorKeyCount, false);
    }

    /**
     * Generates the code of each stage and creates the shader's resources from it.
     *
     * <p>Generating the code only touches this shader, so different shaders can be generated on
     * different threads at once. Creating the resources is not yet safe to do concurrently,
     * since they register with the engine's device lifecycle, which allows one thread at a time.
     * This shader can only be compiled by one thread at a time.</p>
     *
     * @param engine engine to create the shader's resources with
     * @param frames cycle of frames in flight; descriptor sets are kept per slot of it
     * @param descriptorKeyCount number of different keys each descriptor set is to be allocated
     *                           for; a {@link DescriptorSetKeys} counts once for each set by
     *                           the key it gives that set
     * @param debug true to generate readable code that marks where each block comes from
     * @throws IllegalStateException if this shader is compiled or being compiled already
     */
    public void compile(Engine engine, FrameCycle frames, int descriptorKeyCount, boolean debug) {
        if (!compiling.compareAndSet(false, true)) {
            throw new IllegalStateException("Shader \"" + name + "\" is already being compiled by another thread.");
        }
        try {
            compileExclusive(engine, frames, descriptorKeyCount, debug);
        } finally {
            compiling.set(false);
        }
    }

    private void compileExclusive(Engine engine, FrameCycle frames, int descriptorKeyCount, boolean debug) {
        if (orderedSetLayouts != null) {
            throw new IllegalStateException("Shader \"" + name + "\" is already compiled.");
        }
        // discard anything left over from a compilation that failed partway
        availableGlobals.clear();
        usedGlobals.clear();
        specializationIds.clear();
        specialization.clear();
        generatedDescriptors.clear();
        bindingPlaceholders.clear();
        assignedBindings.clear();
        sources.clear();
        vertexAttributeLocations.clear();
        nullAttributeFormats.clear();
        for (ShaderModule m : modules.values()) {
            m.destroy();
        }
        modules.clear();
        Map<ShaderStage, Method> entries = findEntryPoints(name);
        for (Map.Entry<ShaderStage, Method> e : entries.entrySet()) {
            sources.put(e.getKey(), compileStage(e.getKey(), e.getValue(), debug));
        }
        // bindings are assigned once every stage is generated, so automatic bindings avoid
        // bindings chosen by hand however late those are generated
        assignBindings();
        sources.replaceAll((stage, source) -> fillBindingPlaceholders(source));
        // modules are only created once every stage generated, so a bad stage creates none
        for (Map.Entry<ShaderStage, String> e : sources.entrySet()) {
            modules.put(e.getKey(), engine.createShaderModule(e.getKey(), e.getValue()));
        }
        createSetLayouts(engine, frames, descriptorKeyCount);
    }

    private String compileStage(ShaderStage stage, Method entry, boolean debug) {
        // the generator is only current on this thread while the stage is generated, so other
        // threads can generate other shaders at the same time
        try (ShaderLogic l = ShaderLogic.begin(this, target, stage, debug)) {
            logic = l;
            return generateStage(stage, entry);
        } finally {
            logic = null;
        }
    }

    private String generateStage(ShaderStage stage, Method entry) {
        logic.addHeaderLine("#version %d", version);
        logic.addHeaderLine("#define %s 1", stage.getDirectiveName());
        gl = new BuiltIn();
        if (stage == ShaderStage.Task || stage == ShaderStage.Mesh) {
            logic.requireExtension("GL_EXT_mesh_shader");
        }
        compileGlobals(this);
        compileComputeWork(entry, stage);
        compileMeshOutput(entry, stage);
        Var[] args = compileFunction(entry, "main", false);
        if (args == null) {
            throw new IllegalStateException("Entry point was not compiled.");
        }
        compileEntryPointArguments(stage, entry, args);
        return logic.compileBlocks();
    }

    /**
     * Prepares this shader to be called as a library by another shader that is being generated.
     *
     * @param host shader being generated
     * @throws IllegalStateException if this library uses a newer GLSL version than its host
     */
    protected void compileAsLibrary(Shader host) {
        if (host.version < version) {
            throw new IllegalStateException("Library uses a newer source version than its host.");
        }
        logic = host.logic;
        gl = new BuiltIn();
        compileGlobals(host);
    }

    private void compileComputeWork(Method entry, ShaderStage stage) {
        boolean workgroups = stage == ShaderStage.Compute || stage == ShaderStage.Task || stage == ShaderStage.Mesh;
        Work work = entry.getAnnotation(Work.class);
        if (work != null) {
            if (!workgroups) {
                throw new IllegalStateException("@Work can only be attached to compute, task, and mesh shaders.");
            }
            logic.addHeaderLine("layout(local_size_x=%d,local_size_y=%d,local_size_z=%d)in;",
                    work.x(), work.y(), work.z());
        } else if (workgroups) {
            throw new IllegalStateException("Work group size not defined on " + stage + " shader.");
        }
    }

    private void compileMeshOutput(Method entry, ShaderStage stage) {
        MeshOutput output = entry.getAnnotation(MeshOutput.class);
        if (output != null) {
            if (stage != ShaderStage.Mesh) {
                throw new IllegalStateException("@MeshOutput can only be attached to mesh shaders.");
            }
            if (output.maxVertices() <= 0 || output.maxPrimitives() <= 0) {
                throw new IllegalStateException("Mesh shader must be able to output at least one vertex and primitive.");
            }
            logic.addHeaderLine("layout(%s,max_vertices=%d,max_primitives=%d)out;",
                    output.primitive().getGlsl(), output.maxVertices(), output.maxPrimitives());
        } else if (stage == ShaderStage.Mesh) {
            throw new IllegalStateException("Mesh output not defined on mesh shader.");
        }
    }

    private Map<ShaderStage, Method> findEntryPoints(String name) {
        Map<ShaderStage, Method> entries = new EnumMap<>(ShaderStage.class);
        EnumSet<ShaderStage> declared = EnumSet.noneOf(ShaderStage.class);
        // a subclass's entry point replaces any inherited one for the same stage
        for (Class<?> clazz = getClass(); clazz != Shader.class; clazz = clazz.getSuperclass()) {
            declared.clear();
            for (Method m : clazz.getDeclaredMethods()) {
                EntryPoint entry = m.getAnnotation(EntryPoint.class);
                if (entry == null) {
                    continue;
                }
                for (String t : entry.tags()) {
                    if (name.equals(t)) {
                        if (!declared.add(entry.stage())) {
                            throw new IllegalStateException("Multiple " + entry.stage() + " entry points named \"" + name + "\".");
                        }
                        entries.putIfAbsent(entry.stage(), m);
                        break;
                    }
                }
            }
        }
        if (entries.isEmpty()) {
            throw new IllegalStateException("No entry points named \"" + name + "\".");
        }
        return entries;
    }

    /**
     * Records the formats to read the vertex input at {@code location} with from the null binding:
     * a single 32-bit component of the input's numeric type, one per location it occupies. The
     * remaining components of a vector input are filled in by the vertex input stage as (0, 0, 1).
     */
    private void putNullAttributeFormats(int location, String type) {
        Format format;
        if (type.startsWith("i")) {
            format = Format.R32_SInt;
        } else if (type.startsWith("u")) {
            format = Format.R32_UInt;
        } else {
            format = Format.R32_SFloat;
        }
        int locations = type.equals(Mat3.TYPE) ? 3 : type.equals(Mat4.TYPE) ? 4 : 1;
        for (int i = 0; i < locations; i++) {
            nullAttributeFormats.put(location + i, format);
        }
    }

    private void compileEntryPointArguments(ShaderStage stage, Method entry, Var[] args) {
        Parameter[] params = entry.getParameters();
        for (int i = 0; i < params.length; i++) {
            Parameter p = params[i];
            Attr attr = p.getAnnotation(Attr.class);
            In in = p.getAnnotation(In.class);
            Out out = p.getAnnotation(Out.class);
            if (attr != null) {
                if (stage != ShaderStage.Vertex) {
                    throw new IllegalStateException("Attribute annotation can only be used on vertex stages.");
                }
                if (out != null) {
                    throw new IllegalStateException("Shader parameter cannot be both an attribute and an output.");
                }
                String name = attr.name();
                if (name.isEmpty()) {
                    name = p.getName();
                }
                logic.addInputVarying(attr.loc(), args[i]);
                vertexAttributeLocations.put(name, attr.loc());
                putNullAttributeFormats(attr.loc(), args[i].getType());
            } else if (in != null) {
                if (stage == ShaderStage.Vertex) {
                    throw new IllegalStateException("In annotation cannot be used on vertex stages.");
                }
                if (out != null) {
                    throw new IllegalStateException("Shader parameter cannot be both in and out.");
                }
                logic.addInputVarying(in.value(), args[i]);
            } else if (out != null) {
                logic.addOutputVarying(out.value(), args[i]);
            }
        }
    }

    private Var[] compileFunction(Method func, String shaderName, boolean writeArguments) {
        if (logic.startBlock(func)) {
            logic.markFunctionBody();
            Parameter[] params = func.getParameters();
            Var[] args = new Var[params.length];
            StringBuilder signiture = new StringBuilder();
            signiture.append(Var.getVariableType(getFunctionReturnType(func)));
            signiture.append(' ').append(shaderName).append('(');
            for (int i = 0; i < params.length; i++) {
                Parameter p = params[i];
                args[i] = Var.createElementVariable(p.getType(), p, p.getName());
                if (writeArguments) {
                    if (i > 0) signiture.append(',');
                    if (p.getAnnotation(Out.class) != null) {
                        if (p.getAnnotation(In.class) != null) {
                            signiture.append("inout ");
                        } else {
                            signiture.append("out ");
                        }
                    }
                    signiture.append(args[i].getType()).append(' ').append(p.getName());
                }
            }
            signiture.append("){");
            logic.add(signiture.toString());
            func.setAccessible(true);
            Object ret;
            // lets calling() tell func it is generating its body, rather than being called
            Method previousBody = pendingBody;
            pendingBody = func;
            try {
                ret = func.invoke(this, (Object[])args);
            } catch (IllegalAccessException | InvocationTargetException e) {
                throw new RuntimeException(e);
            } finally {
                pendingBody = previousBody;
            }
            // a function returning its result, rather than calling Return, returns it at its end
            if (ret != null) {
                logic.add(String.format("return %s;", ret));
            }
            logic.add("}");
            logic.endBlock();
            return args;
        }
        return null;
    }

    /**
     * Finds the method named {@code name} that accepts {@code args}, declared by this shader's
     * class or any superclass, so private functions of a superclass can be called too. Each
     * parameter only needs to accept its argument, so an argument may be a subclass of the
     * parameter's type.
     */
    private Method getFunction(String name, Var... args) {
        for (Class<?> clazz = getClass(); clazz != Object.class; clazz = clazz.getSuperclass()) {
            for (Method m : clazz.getDeclaredMethods()) {
                if (m.getName().equals(name) && acceptsArguments(m, args)) {
                    return m;
                }
            }
        }
        throw new IllegalArgumentException("Function \"" + name + "\" accepting the given arguments does not exist in "
                + getClass().getName() + ".");
    }

    private static boolean acceptsArguments(Method m, Var... args) {
        Class<?>[] params = m.getParameterTypes();
        if (params.length != args.length) {
            return false;
        }
        for (int i = 0; i < params.length; i++) {
            if (args[i] != null && !params[i].isInstance(args[i])) {
                return false;
            }
        }
        return true;
    }

    /**
     * Gets the GLSL name of {@code func}: its declaring class's name followed by its own, without
     * leading underscores, since GLSL reserves names containing two underscores in a row.
     */
    private static String getFunctionName(Method func) {
        String name = func.getName();
        int start = 0;
        while (start < name.length() - 1 && name.charAt(start) == '_') {
            start++;
        }
        return func.getDeclaringClass().getName().replace('.', '_').replace('$', '_')
                + '_' + name.substring(start);
    }

    /**
     * Makes this shader generate into the stage being generated, as a library of the shader
     * generating it, if it is not already generating into that stage.
     */
    private void attachToCurrentStage() {
        ShaderLogic current = ShaderLogic.get();
        if (current == null) {
            throw new IllegalStateException("No shader stage is being generated.");
        }
        if (logic != current) {
            compileAsLibrary(current.getSource());
        }
    }

    /**
     * Gets the type {@code func} returns in GLSL: its {@link Return} annotation's if it has one,
     * otherwise the {@link Var} type the method itself returns, or void.
     */
    private Class getFunctionReturnType(Method func) {
        Return ret = func.getAnnotation(Return.class);
        if (ret != null) {
            return ret.value();
        }
        Class<?> type = func.getReturnType();
        if (type == void.class || Var.class.isAssignableFrom(type)) {
            return type;
        }
        throw new IllegalStateException("Shader function " + func + " must return void or a " + Var.class.getSimpleName() + ".");
    }

    private String buildFunctionCallSite(String shaderName, Var... args) {
        StringBuilder callSite = new StringBuilder(shaderName).append('(');
        for (int i = 0; i < args.length; i++) {
            if (i > 0) callSite.append(',');
            callSite.append(args[i].toString());
        }
        return callSite.append(')').toString();
    }

    private void compileGlobals(Shader host) {
        // push constants come only from getPushConstants(), so an override replaces them entirely
        makeAvailable(host, getPushConstants());
        try {
            for (Class clazz = getClass(); clazz != Object.class; clazz = clazz.getSuperclass()) {
                for (Field f : clazz.getDeclaredFields()) {
                    if (Global.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        Global g = (Global)f.get(this);
                        // fields holding push constants are left to getPushConstants() to supply
                        if (g != null && !(g instanceof PushConstants)) {
                            makeAvailable(host, g);
                        }
                    }
                }
            }
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    private static void makeAvailable(Shader host, Global<?, ?> g) {
        // a global hidden by another at the same location must not write to that location
        if (g != null && host.availableGlobals.putIfAbsent(g.getKey(), g) == null) {
            g.setShader(host);
        }
    }

    /**
     * Gets the placeholder to write in place of {@code g}'s binding number, which is not known
     * until every stage is generated. Called while generating, by each stage declaring {@code g}.
     *
     * @param g descriptor global being declared
     * @return placeholder, which no generated code otherwise contains
     */
    String bindingPlaceholder(DescriptorGlobal<?> g) {
        generatedDescriptors.putIfAbsent(g.getKey(), g);
        // '$' never appears in GLSL, and the closing '$' keeps $1$ from matching inside $10$
        return "$binding" + bindingPlaceholders.computeIfAbsent(g.getKey(), k -> bindingPlaceholders.size()) + "$";
    }

    /**
     * Assigns a binding to each descriptor global generated. Bindings chosen by hand are reserved
     * first; then each automatic global, in the order it was first generated, is given the lowest
     * binding left free in its set.
     *
     * @throws IllegalStateException if two globals choose the same binding in the same set
     */
    private void assignBindings() {
        Map<Integer, BitSet> occupied = new HashMap<>();
        Map<Long, DescriptorGlobal<?>> chosen = new HashMap<>();
        for (DescriptorGlobal<?> g : generatedDescriptors.values()) {
            int binding = g.getRequestedBinding();
            if (binding == DescriptorGlobal.AUTO_BINDING) {
                continue;
            }
            DescriptorGlobal<?> other = chosen.putIfAbsent(((long)g.getSet() << 32) | binding, g);
            if (other != null) {
                throw new IllegalStateException("Shader \"" + name + "\" uses two descriptors at set "
                        + g.getSet() + ", binding " + binding + ": " + describe(other) + " and " + describe(g) + ".");
            }
            occupied.computeIfAbsent(g.getSet(), k -> new BitSet()).set(binding);
            assignedBindings.put(g.getKey(), binding);
        }
        for (DescriptorGlobal<?> g : generatedDescriptors.values()) {
            if (g.getRequestedBinding() == DescriptorGlobal.AUTO_BINDING) {
                BitSet bits = occupied.computeIfAbsent(g.getSet(), k -> new BitSet());
                int binding = bits.nextClearBit(0);
                bits.set(binding);
                assignedBindings.put(g.getKey(), binding);
            }
        }
    }

    private static String describe(DescriptorGlobal<?> g) {
        Object value = g.getValue();
        return g.getClass().getSimpleName() + " of "
                + (value instanceof Var ? ((Var)value).getType() : value.getClass().getName());
    }

    private String fillBindingPlaceholders(String source) {
        for (Map.Entry<DescriptorId, Integer> e : bindingPlaceholders.entrySet()) {
            source = source.replace("$binding" + e.getValue() + "$", String.valueOf(assignedBindings.get(e.getKey())));
        }
        return source;
    }

    /**
     * Marks the global at a location as used, and returns it.
     *
     * @param location location the global was declared at
     * @return global
     * @throws NullPointerException if no global is declared at the location
     */
    public Global useGlobalByLocation(Object location) {
        Global g = availableGlobals.get(location);
        if (g == null) {
            throw new NullPointerException("No global declared at " + location + ".");
        }
        usedGlobals.put(g.getKey(), g);
        return g;
    }

    /**
     * Gets the binding {@code g} occupies within its descriptor set. Bindings are assigned when
     * this shader is compiled, the same way each time its class is compiled with the same tag.
     *
     * @param g descriptor global
     * @return binding slot of {@code g}, or -1 if {@code g} is not used by any compiled stage,
     *         for example because another global overrides it
     */
    public int getBinding(DescriptorGlobal<?> g) {
        return usedGlobals.get(g.getKey()) == g ? assignedBindings.getOrDefault(g.getKey(), -1) : -1;
    }

    /**
     * Creates a layout for every descriptor set used by the compiled stages, containing a binding for
     * each {@link DescriptorGlobal} used in that set, visible to every stage that used it. Vulkan requires a
     * pipeline layout's set layouts to be contiguous, so any set number below the highest one used
     * that no stage uses is given an empty layout.
     */
    @SuppressWarnings("unchecked")
    private void createSetLayouts(Engine engine, FrameCycle frames, int keys) {
        Map<Integer, DescriptorSetLayout.Builder> builders = new HashMap<>();
        Map<DescriptorType, Integer> perKey = new EnumMap<>(DescriptorType.class);
        BitSet usedSets = new BitSet();
        for (Global<?, ?> used : usedGlobals.values()) {
            if (used instanceof DescriptorGlobal) {
                DescriptorGlobal<?> g = (DescriptorGlobal<?>)used;
                builders.computeIfAbsent(g.getSet(), k -> engine.createDescriptorSetLayout())
                        .addBinding(g.getType(), getBinding(g), g.getDescriptorCount(), g.getStages(), g.getBindingLogic(engine.getDescriptorPlaceholders()));
                perKey.merge(g.getType(), g.getDescriptorCount(), Integer::sum);
                usedSets.set(g.getSet());
            }
        }
        int sets = usedSets.length();
        List<DescriptorSetLayout> ordered = new ArrayList<>(sets);
        for (int i = 0; i < sets; i++) {
            ordered.add(builders.getOrDefault(i, engine.createDescriptorSetLayout()).build());
        }
        orderedSetLayouts = Collections.unmodifiableList(ordered);
        int setsPerKey = frames.count() + 1;
        PoolSize[] sizes = new PoolSize[perKey.size()];
        int i = 0;
        for (Map.Entry<DescriptorType, Integer> e : perKey.entrySet()) {
            sizes[i++] = new PoolSize(e.getKey(), e.getValue() * keys * setsPerKey);
        }
        pool = engine.createDescriptorPool(Math.max(usedSets.cardinality() * keys * setsPerKey, 1), sizes);
        // sets without any bindings get no cache
        for (int s = 0; s < orderedSetLayouts.size(); s++) {
            descriptors.add(usedSets.get(s) ? new DescriptorSetCache<>(pool, orderedSetLayouts.get(s), frames) : null);
        }
    }

    /**
     * Returns the layouts of the descriptor sets.
     *
     * @return layouts of every descriptor set up to the highest one used, ordered by set number
     * @throws IllegalStateException if this shader is not {@link #compile compiled}
     */
    public List<DescriptorSetLayout> getSetLayouts() {
        checkCompiled();
        return orderedSetLayouts;
    }

    /**
     * Returns the generated sources.
     *
     * @return compiled source of each stage
     * @throws IllegalStateException if this shader is not {@link #compile compiled}
     */
    public Map<ShaderStage, String> getSources() {
        checkCompiled();
        return Collections.unmodifiableMap(sources);
    }

    /**
     * Returns the shader modules.
     *
     * @return module of each compiled stage, created by the engine this shader was compiled with
     * @throws IllegalStateException if this shader is not {@link #compile compiled}
     */
    public Map<ShaderStage, ShaderModule> getModules() {
        checkCompiled();
        return Collections.unmodifiableMap(modules);
    }

    /**
     * Tests whether the shader is compiled.
     *
     * @return true if this shader is {@link #compile compiled}
     */
    public boolean isCompiled() {
        return orderedSetLayouts != null;
    }

    private void checkCompiled() {
        if (orderedSetLayouts == null) {
            throw new IllegalStateException("Shader \"" + name + "\" is not compiled.");
        }
    }

    /**
     * Gets the push constants this shader declares. This is the only way a shader declares push
     * constants: unlike other globals, fields holding push constants are not picked up. Shaders
     * declaring push constants override this to return their own, which replace any a superclass
     * returns, and may narrow the return type to their struct.
     * <p>
     * Called whenever a stage is generated, so it must return the same instance every time, and
     * must not depend on state set after construction.
     *
     * @return push constants, or null to declare none (the default)
     */
    public PushConstants<?> getPushConstants() {
        return null;
    }

    /**
     * Gets the push constants used by the compiled stages, from which the pipeline layout's push
     * constant range is made: {@link PushConstants#getSize() size} bytes at offset 0, visible to
     * the {@link Global#getStages() stages} that use it.
     *
     * @return {@link #getPushConstants() push constants}, or null if no stage uses them
     * @throws IllegalStateException if this shader is not {@link #compile compiled}
     */
    public PushConstants<?> getUsedPushConstants() {
        checkCompiled();
        // push constants are keyed by their class, as a shader has only one block of them
        return (PushConstants<?>)usedGlobals.get(PushConstants.class);
    }

    /**
     * Gets the push constant ranges a pipeline layout needs for this shader: one covering the
     * {@link #getUsedPushConstants() push constants}, if any stage uses them.
     *
     * @return push constant ranges, empty if no stage uses push constants
     * @throws IllegalStateException if this shader is not {@link #compile compiled}
     */
    public List<PushConstantRange> getPushConstantRanges() {
        PushConstants<?> pc = getUsedPushConstants();
        return pc != null ? Collections.singletonList(new PushConstantRange(pc.getStages(), 0, pc.getSize()))
                : Collections.emptyList();
    }

    /**
     * Returns the globals used.
     *
     * @return globals used by the compiled stages, by key
     */
    public Map<Object, Global<?, ?>> getUsedGlobals() {
        return Collections.unmodifiableMap(usedGlobals);
    }

    /**
     * Returns the location of each vertex attribute the shader reads, by attribute name.
     *
     * @return unmodifiable map of attribute locations
     */
    public Map<String, Integer> getVertexAttributeLocations() {
        return Collections.unmodifiableMap(vertexAttributeLocations);
    }

    /**
     * Gets the format to read each vertex input location with when a mesh has no attribute for it,
     * for a {@link VertexInput#VertexInput(Function, Map, Mesh) vertex input
     * layout's} null binding. Each is a single 32-bit component matching the input's numeric type,
     * so a buffer of at least 4 zero bytes serves every location.
     *
     * @return null attribute format of every vertex input location, by location
     */
    public Map<Integer, Format> getNullAttributeFormats() {
        return Collections.unmodifiableMap(nullAttributeFormats);
    }

    /**
     * Gets the descriptor sets to render {@code key} with this frame, writing any changed resources first.
     *
     * @param key key to render; a {@link DescriptorSetKeys} keys each set by its key for the set
     * @return sets indexed by set number, matching the shader's set layouts; null where a set has no bindings
     */
    public DescriptorSet[] updateDescriptors(Object key) {
        checkCompiled();
        DescriptorSet[] sets = new DescriptorSet[descriptors.size()];
        for (int i = 0; i < sets.length; i++) {
            DescriptorSetCache<Object> c = descriptors.get(i);
            if (c != null) {
                sets[i] = c.update(DescriptorSetKeys.resolve(key, i));
            }
        }
        return sets;
    }

    /**
     * Assigns the resource mapped to element {@code descriptor} of {@code g} for {@code key}. The
     * resource is written to the device on {@code key}'s next {@link #updateDescriptors(Object) update}.
     *
     * @param g global the resource is mapped to
     * @param descriptor descriptor index within the global
     * @param key key (typically a node) the resource belongs to; a {@link DescriptorSetKeys}
     *            gives the key of {@code g}'s set
     * @param resource resource
     * @throws IllegalArgumentException if {@code g} is not used by this shader
     */
    public void setDescriptorResource(DescriptorGlobal<?> g, int descriptor, Object key, Object resource) {
        checkCompiled();
        if (usedGlobals.get(g.getKey()) != g) {
            throw new IllegalArgumentException("Global is not a descriptor used by shader \"" + name + "\": " + g.getKey());
        }
        descriptors.get(g.getSet()).get(DescriptorSetKeys.resolve(key, g.getSet())).set(getBinding(g), descriptor, resource);
    }

    /**
     * Assigns the value {@code g} is specialized to in pipelines created from this shader's
     * {@link #getSpecializationConstants() constants} from now on.
     *
     * @param g specialization constant
     * @param value value, as {@link SpecializationConstants#encode(String, Object) accepted} for the constant's type
     * @throws IllegalArgumentException if {@code g} is not used by this shader, or {@code value}
     *                                  doesn't suit its type
     */
    public void setSpecializationValue(Specialization<?> g, Object value) {
        checkCompiled();
        if (usedGlobals.get(g.getKey()) != g) {
            throw new IllegalArgumentException("Global is not a specialization constant used by shader \"" + name + "\": " + g.getKey());
        }
        specialization.put(specializationIds.get(g.getKey()), SpecializationConstants.encode(g.getValue().getType(), value));
    }

    /**
     * Same as {@link #setSpecializationValue}.
     */
    @Override
    public void specialize(Specialization<?> constant, Object value) {
        setSpecializationValue(constant, value);
    }

    /**
     * Gets the {@code constant_id} this shader assigned to the constant with {@code g}'s key.
     * Ids are assigned from 0 in the order constants are first used while generating, so they
     * are the same every time this shader's class is compiled with the same tag.
     *
     * @param g specialization constant, or a constant it overrides or is overridden by
     * @return the constant's id, or -1 if no stage uses it
     */
    public int getSpecializationId(Specialization<?> g) {
        return specializationIds.getOrDefault(g.getKey(), -1);
    }

    /**
     * Assigns the next {@code constant_id} to the constant with {@code key}, unless it has one.
     * Called while generating, by each stage declaring the constant.
     *
     * @param key key of the constant
     * @return the constant's id
     */
    int assignSpecializationId(ConstantId key) {
        return specializationIds.computeIfAbsent(key, k -> specializationIds.size());
    }

    /**
     * Gets the values to give this shader's specialization constants when creating a pipeline: the
     * value last assigned to each. Constants never assigned keep the default they were declared with.
     *
     * @return specialization constants
     */
    public SpecializationConstants getSpecializationConstants() {
        return SpecializationConstants.of(specialization);
    }

    /**
     * Discards every value assigned to this shader's specialization constants, so each keeps the
     * default value its {@link Specialization} was declared with in pipelines created from now on.
     */
    public void resetSpecializationValues() {
        specialization.clear();
    }

    /**
     * {@link #updateDescriptors Updates} the descriptor sets of {@code key} and binds them. The
     * sets of {@link DescriptorGlobal#makeDynamic() dynamic} globals are bound at the offsets of
     * the regions currently assigned to them within their buffers, so a set shared by draws reading
     * different regions of one buffer is shifted to each draw's region, as long as the region is
     * assigned before binding for that draw.
     *
     * @param cmd command buffer to record to
     * @param key descriptor key of the draw
     */
    public void bindDescriptors(CommandBuffer cmd, Object key) {
        cmd.cmdBindDescriptors(updateDescriptors(key));
    }

    /**
     * Releases every descriptor set of {@code key}, e.g. when the node is no longer rendered with
     * this shader. Resources must be assigned again if {@code key} is rendered later. A
     * {@link DescriptorSetKeys} releases the key it gives each set, which other keys giving the
     * same key to a set share.
     *
     * @param key key to release
     */
    public void releaseDescriptors(Object key) {
        checkCompiled();
        for (int i = 0; i < descriptors.size(); i++) {
            DescriptorSetCache<Object> c = descriptors.get(i);
            if (c != null) {
                c.release(DescriptorSetKeys.resolve(key, i));
            }
        }
    }

    /**
     * Binds the vertex buffers of a mesh to the shader's attribute locations.
     *
     * @param cmd command buffer to record to
     * @param mesh mesh to bind
     */
    public void bindVertices(CommandBuffer cmd, Mesh mesh) {
        cmd.cmdBindVertices(mesh, vertexAttributeLocations::get);
    }

    /**
     * Binds the vertex buffers of a mesh and draws it.
     *
     * @param cmd command buffer to record to
     * @param mesh mesh to draw
     */
    public void draw(CommandBuffer cmd, Mesh mesh) {
        bindVertices(cmd, mesh);
        cmd.cmdDraw(mesh);
    }

    /**
     * Binds {@code mesh}'s vertex buffers for a pipeline whose vertex input layout was built with
     * this shader's {@link #getNullAttributeFormats() null formats}, binding {@code nullBuffer}
     * for the attributes {@code mesh} lacks.
     *
     * @param cmd command buffer to record to
     * @param mesh mesh to bind
     * @param nullBuffer zero-filled vertex buffer of at least 4 bytes
     */
    public void bindVertices(CommandBuffer cmd, Mesh mesh, GpuBuffer nullBuffer) {
        cmd.cmdBindVertices(mesh, vertexAttributeLocations::get, nullAttributeFormats, nullBuffer);
    }

    /**
     * Like {@link #draw(CommandBuffer, Mesh)}, but binds {@code nullBuffer} for the attributes
     * {@code mesh} lacks (see {@link #bindVertices(CommandBuffer, Mesh, GpuBuffer)}).
     *
     * @param cmd command buffer to record to
     * @param mesh mesh to draw
     * @param nullBuffer buffer bound for missing attributes
     */
    public void draw(CommandBuffer cmd, Mesh mesh, GpuBuffer nullBuffer) {
        bindVertices(cmd, mesh, nullBuffer);
        cmd.cmdDraw(mesh);
    }

    /**
     * Like {@link #draw(CommandBuffer, Mesh, GpuBuffer)}, but draws {@code instanceCount} instances
     * of {@code mesh} (see {@link CommandBuffer#cmdDraw(Mesh, int)}).
     *
     * @param cmd command buffer to record to
     * @param mesh mesh to draw
     * @param nullBuffer buffer bound for missing attributes
     * @param instanceCount number of instances
     */
    public void draw(CommandBuffer cmd, Mesh mesh, GpuBuffer nullBuffer, int instanceCount) {
        bindVertices(cmd, mesh, nullBuffer);
        cmd.cmdDraw(mesh, instanceCount);
    }

    /**
     * Like {@link #draw(CommandBuffer, Mesh, GpuBuffer, int)}, but draws {@code lod} of
     * {@code mesh} (see {@link CommandBuffer#cmdDraw(Mesh, int, int)}).
     *
     * @param cmd command buffer to record to
     * @param mesh mesh to draw
     * @param nullBuffer buffer bound for missing attributes
     * @param lod level of detail to draw
     * @param instanceCount number of instances
     */
    public void draw(CommandBuffer cmd, Mesh mesh, GpuBuffer nullBuffer, int lod, int instanceCount) {
        bindVertices(cmd, mesh, nullBuffer);
        cmd.cmdDraw(mesh, lod, instanceCount);
    }

    /**
     * Compiles the function and emits a variable that captures the return type.
     * Only emits code at the call site if the function returns void.
     *
     * @param name name of the function to call
     * @param returnType return variable type
     * @param args arguments passed to the function
     * @return variable capturing the return value
     * @param <T> return variable type
     */
    protected <T extends Var> Result<T> call(String name, Class<T> returnType, Var... args) {
        return call(name, args);
    }

    /**
     * Calls the shader function of this shader named {@code name} whose parameters match
     * {@code args}.
     *
     * @param name name of the shader function
     * @param args arguments
     * @param <T> type of the result
     * @return result of the call
     */
    protected <T extends Var> Result<T> call(String name, Var... args) {
        return call(getFunction(name, args), args);
    }

    /**
     * Compiles the function and emits a variable representing the function call site.
     *
     * @param func function to compile and call
     * @param args arguments to pass into the function
     * @return variable returned from the function, or null if the function returned void
     * @param <T> returned variable type
     */
    @SuppressWarnings("unchecked")
    private <T extends Var> Result<T> call(Method func, Var... args) {
        if (func.getAnnotation(EntryPoint.class) != null) {
            throw new IllegalArgumentException("Cannot invoke entry point from a shader.");
        }
        // libraries are called from the shader using them, so they may not be attached yet
        attachToCurrentStage();
        String shaderName = getFunctionName(func);
        compileFunction(func, shaderName, true);
        String callSite = buildFunctionCallSite(shaderName, args);
        Class ret = getFunctionReturnType(func);
        if (ret != void.class) {
            // stored in a variable, so the call is made once, where it is made, even if its result is unused
            return new Result<>(logic.value((T)Var.createElementVariable(ret, func, callSite)));
        } else {
            logic.add(callSite);
            logic.add(";");
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private <T extends Var> Result<T> buildFunc(Method func, Var... args) {
        if (func.getAnnotation(EntryPoint.class) != null) {
            throw new IllegalArgumentException("Cannot invoke entry point from a shader.");
        }
        String shaderName = namespace + '_' + func.getName();
        compileFunction(func, shaderName, true);
        String callSite = buildFunctionCallSite(shaderName, args);
        Class ret = getFunctionReturnType(func);
        if (ret != void.class) {
            // stored in a variable, so the call is made once, where it is made, even if its result is unused
            return new Result<>(logic.value((T)Var.createElementVariable(ret, func, callSite)));
        } else {
            logic.add(callSite);
            logic.add(";");
            return null;
        }
    }

    /*------------------------*\
    | TYPED FUNCTION CALLS     |
    \*------------------------*/

    // Each call method compiles the shader function referenced, e.g. this::_brdf, into the stage
    // the first time it is called, and calls it with the arguments, which the compiler checks
    // against the function's parameters. A function is called on the shader it is referenced on,
    // so a library's functions can be referenced on the library. A function returning a value
    // returns the expression of the call; a void one emits the call as a statement.

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param <R> return type
     * @return result
     */
    protected <R extends Var> R call(ShaderFunction.Func0<R> function) {
        return callReference(function);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     */
    protected void call(ShaderFunction.Proc0 function) {
        callReference(function);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param <A> type of argument {@code a}
     * @param <R> return type
     * @return result
     */
    protected <A extends Var, R extends Var> R call(ShaderFunction.Func1<A, R> function, A a) {
        return callReference(function, a);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param <A> type of argument {@code a}
     */
    protected <A extends Var> void call(ShaderFunction.Proc1<A> function, A a) {
        callReference(function, a);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <R> return type
     * @return result
     */
    protected <A extends Var, B extends Var, R extends Var> R call(ShaderFunction.Func2<A, B, R> function, A a, B b) {
        return callReference(function, a, b);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     */
    protected <A extends Var, B extends Var> void call(ShaderFunction.Proc2<A, B> function, A a, B b) {
        callReference(function, a, b);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <R> return type
     * @return result
     */
    protected <A extends Var, B extends Var, C extends Var, R extends Var> R call(ShaderFunction.Func3<A, B, C, R> function, A a, B b, C c) {
        return callReference(function, a, b, c);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     */
    protected <A extends Var, B extends Var, C extends Var> void call(ShaderFunction.Proc3<A, B, C> function, A a, B b, C c) {
        callReference(function, a, b, c);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <R> return type
     * @return result
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, R extends Var> R call(ShaderFunction.Func4<A, B, C, D, R> function, A a, B b, C c, D d) {
        return callReference(function, a, b, c, d);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var> void call(ShaderFunction.Proc4<A, B, C, D> function, A a, B b, C c, D d) {
        callReference(function, a, b, c, d);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <R> return type
     * @return result
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, R extends Var> R call(ShaderFunction.Func5<A, B, C, D, E, R> function, A a, B b, C c, D d, E e) {
        return callReference(function, a, b, c, d, e);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var> void call(ShaderFunction.Proc5<A, B, C, D, E> function, A a, B b, C c, D d, E e) {
        callReference(function, a, b, c, d, e);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <R> return type
     * @return result
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, R extends Var> R call(ShaderFunction.Func6<A, B, C, D, E, F, R> function, A a, B b, C c, D d, E e, F f) {
        return callReference(function, a, b, c, d, e, f);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var> void call(ShaderFunction.Proc6<A, B, C, D, E, F> function, A a, B b, C c, D d, E e, F f) {
        callReference(function, a, b, c, d, e, f);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param g operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <R> return type
     * @return result
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, R extends Var> R call(ShaderFunction.Func7<A, B, C, D, E, F, G, R> function, A a, B b, C c, D d, E e, F f, G g) {
        return callReference(function, a, b, c, d, e, f, g);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param g operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var> void call(ShaderFunction.Proc7<A, B, C, D, E, F, G> function, A a, B b, C c, D d, E e, F f, G g) {
        callReference(function, a, b, c, d, e, f, g);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param g operand
     * @param h operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <R> return type
     * @return result
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, R extends Var> R call(ShaderFunction.Func8<A, B, C, D, E, F, G, H, R> function, A a, B b, C c, D d, E e, F f, G g, H h) {
        return callReference(function, a, b, c, d, e, f, g, h);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param g operand
     * @param h operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var> void call(ShaderFunction.Proc8<A, B, C, D, E, F, G, H> function, A a, B b, C c, D d, E e, F f, G g, H h) {
        callReference(function, a, b, c, d, e, f, g, h);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param g operand
     * @param h operand
     * @param i index
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <R> return type
     * @return result
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, R extends Var> R call(ShaderFunction.Func9<A, B, C, D, E, F, G, H, I, R> function, A a, B b, C c, D d, E e, F f, G g, H h, I i) {
        return callReference(function, a, b, c, d, e, f, g, h, i);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param g operand
     * @param h operand
     * @param i index
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var> void call(ShaderFunction.Proc9<A, B, C, D, E, F, G, H, I> function, A a, B b, C c, D d, E e, F f, G g, H h, I i) {
        callReference(function, a, b, c, d, e, f, g, h, i);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param g operand
     * @param h operand
     * @param i index
     * @param j operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <J> type of argument {@code j}
     * @param <R> return type
     * @return result
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, R extends Var> R call(ShaderFunction.Func10<A, B, C, D, E, F, G, H, I, J, R> function, A a, B b, C c, D d, E e, F f, G g, H h, I i, J j) {
        return callReference(function, a, b, c, d, e, f, g, h, i, j);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param g operand
     * @param h operand
     * @param i index
     * @param j operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <J> type of argument {@code j}
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var> void call(ShaderFunction.Proc10<A, B, C, D, E, F, G, H, I, J> function, A a, B b, C c, D d, E e, F f, G g, H h, I i, J j) {
        callReference(function, a, b, c, d, e, f, g, h, i, j);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param g operand
     * @param h operand
     * @param i index
     * @param j operand
     * @param k operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <J> type of argument {@code j}
     * @param <K> type of argument {@code k}
     * @param <R> return type
     * @return result
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, K extends Var, R extends Var> R call(ShaderFunction.Func11<A, B, C, D, E, F, G, H, I, J, K, R> function, A a, B b, C c, D d, E e, F f, G g, H h, I i, J j, K k) {
        return callReference(function, a, b, c, d, e, f, g, h, i, j, k);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param g operand
     * @param h operand
     * @param i index
     * @param j operand
     * @param k operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <J> type of argument {@code j}
     * @param <K> type of argument {@code k}
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, K extends Var> void call(ShaderFunction.Proc11<A, B, C, D, E, F, G, H, I, J, K> function, A a, B b, C c, D d, E e, F f, G g, H h, I i, J j, K k) {
        callReference(function, a, b, c, d, e, f, g, h, i, j, k);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param g operand
     * @param h operand
     * @param i index
     * @param j operand
     * @param k operand
     * @param l operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <J> type of argument {@code j}
     * @param <K> type of argument {@code k}
     * @param <L> type of argument {@code l}
     * @param <R> return type
     * @return result
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, K extends Var, L extends Var, R extends Var> R call(ShaderFunction.Func12<A, B, C, D, E, F, G, H, I, J, K, L, R> function, A a, B b, C c, D d, E e, F f, G g, H h, I i, J j, K k, L l) {
        return callReference(function, a, b, c, d, e, f, g, h, i, j, k, l);
    }

    /**
     * Calls the shader function {@code function} refers to, which may be on an imported library.
     *
     * @param function operand
     * @param a operand
     * @param b operand
     * @param c component value
     * @param d divisor
     * @param e exponent
     * @param f operand
     * @param g operand
     * @param h operand
     * @param i index
     * @param j operand
     * @param k operand
     * @param l operand
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <J> type of argument {@code j}
     * @param <K> type of argument {@code k}
     * @param <L> type of argument {@code l}
     */
    protected <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, K extends Var, L extends Var> void call(ShaderFunction.Proc12<A, B, C, D, E, F, G, H, I, J, K, L> function, A a, B b, C c, D d, E e, F f, G g, H h, I i, J j, K k, L l) {
        callReference(function, a, b, c, d, e, f, g, h, i, j, k, l);
    }

    /**
     * Tells a shader function whether it is being called, or is generating its body. This lets
     * one public method be both the function's body and the way to call it, starting with:
     * <pre>{@code
     * public Vec3 fresnel(Flt vh, Vec3 f0) {
     *     if (calling()) return call(this::fresnel, vh, f0);
     *     // the body, which returns the function's result
     * }
     * }</pre>
     * Calling the function compiles it into the stage, by invoking the method again with its
     * parameters, for which this returns false, then emits the call. Must be the first call the
     * function makes, from the function itself.
     *
     * @return true if the calling method is being called, false if it is generating its body
     */
    protected boolean calling() {
        Method body = pendingBody;
        if (body == null) {
            return true;
        }
        StackWalker.StackFrame caller = STACK.walk(frames -> frames.skip(1).findFirst()).orElseThrow();
        if (caller.getDeclaringClass() == body.getDeclaringClass() && caller.getMethodName().equals(body.getName())
                && caller.getMethodType().equals(MethodType.methodType(body.getReturnType(), body.getParameterTypes()))) {
            // consumed, so functions the body calls are called rather than generated
            pendingBody = null;
            return false;
        }
        return true;
    }

    /**
     * Calls the shader function {@code function} refers to, on the shader it was referenced on,
     * which may be a library rather than this shader.
     */
    private <T extends Var> T callReference(ShaderFunction function, Var... args) {
        SerializedLambda lambda = serialize(function);
        if (lambda.getCapturedArgCount() == 0 || !(lambda.getCapturedArg(0) instanceof Shader)) {
            throw new IllegalArgumentException("Shader function must be referenced on a shader instance, e.g. this::_function.");
        }
        Shader target = (Shader)lambda.getCapturedArg(0);
        Method func = REFERENCED_FUNCTIONS.computeIfAbsent(function.getClass(),
                c -> findReferencedMethod(lambda, target.getClass().getClassLoader()));
        Result<T> result = target.call(func, args);
        return result != null ? result.use() : null;
    }

    private static SerializedLambda serialize(ShaderFunction function) {
        try {
            Method writeReplace = function.getClass().getDeclaredMethod("writeReplace");
            writeReplace.setAccessible(true);
            return (SerializedLambda)writeReplace.invoke(function);
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException | ClassCastException e) {
            throw new IllegalArgumentException("Shader function must be a method reference.", e);
        }
    }

    /**
     * @param loader class loader of the shader the function was referenced on, which may not be
     *               this class's, e.g. for a shader written in a script
     */
    private static Method findReferencedMethod(SerializedLambda lambda, ClassLoader loader) {
        String name = lambda.getImplMethodName();
        if (name.startsWith("lambda$")) {
            throw new IllegalArgumentException("Shader function must be a method reference, not a lambda expression.");
        }
        try {
            Class<?> owner = Class.forName(lambda.getImplClass().replace('/', '.'), false, loader);
            for (Method m : owner.getDeclaredMethods()) {
                if (m.getName().equals(name) && descriptor(m).equals(lambda.getImplMethodSignature())) {
                    return referencedThroughAdapter(m);
                }
            }
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Class of shader function " + name + " not found.", e);
        }
        throw new IllegalStateException("Shader function " + lambda.getImplClass() + "." + name + " not found.");
    }

    /**
     * Gets the method a synthetic adapter forwards to. Kotlin compiles a reference such as
     * {@code this::fresnel} to a static adapter, {@code fresnel$fresnel(Shader, Vec3)}, which
     * takes the shader first and calls {@code fresnel(Vec3)} on it.
     *
     * @param adapter method a function reference refers to
     * @return the instance method of the adapter's class it forwards to, or {@code adapter}
     *         itself if it is not such an adapter
     */
    private static Method referencedThroughAdapter(Method adapter) {
        Class<?>[] params = adapter.getParameterTypes();
        int sep = adapter.getName().indexOf('$');
        if (!java.lang.reflect.Modifier.isStatic(adapter.getModifiers()) || sep <= 0 || params.length == 0
                || !params[0].isAssignableFrom(adapter.getDeclaringClass())) {
            return adapter;
        }
        String target = adapter.getName().substring(0, sep);
        Class<?>[] args = Arrays.copyOfRange(params, 1, params.length);
        for (Class<?> c = adapter.getDeclaringClass(); c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(target, args);
                if (!m.isSynthetic() && !java.lang.reflect.Modifier.isStatic(m.getModifiers())) {
                    return m;
                }
            } catch (NoSuchMethodException ignored) {
                // declared further up, if anywhere
            }
        }
        return adapter;
    }

    private static String descriptor(Method m) {
        StringBuilder d = new StringBuilder("(");
        for (Class<?> p : m.getParameterTypes()) {
            d.append(descriptor(p));
        }
        return d.append(')').append(descriptor(m.getReturnType())).toString();
    }

    private static String descriptor(Class<?> c) {
        if (c.isArray()) return c.getName().replace('.', '/');
        if (c == void.class) return "V";
        if (c == boolean.class) return "Z";
        if (c == byte.class) return "B";
        if (c == char.class) return "C";
        if (c == short.class) return "S";
        if (c == int.class) return "I";
        if (c == long.class) return "J";
        if (c == float.class) return "F";
        if (c == double.class) return "D";
        return "L" + c.getName().replace('.', '/') + ";";
    }

    // The literal helpers make constants, written in place wherever they are used, so they can be
    // used where GLSL requires constant expressions, e.g. as switch cases. Constructors, such as
    // new Flt(1f), make variables instead, which can be written.

    /**
     * Creates a boolean constant.
     *
     * @param b value
     * @return constant {@code b}, written in place wherever it is used
     */
    protected Bool Bool(boolean b) {
        return new Bool(Boolean.toString(b));
    }

    /**
     * Creates the constant {@code true}.
     *
     * @return constant {@code true}, written in place wherever it is used
     */
    protected Bool True() {
        return new Bool("true");
    }

    /**
     * Creates the constant {@code false}.
     *
     * @return constant {@code false}, written in place wherever it is used
     */
    protected Bool False() {
        return new Bool("false");
    }

    /**
     * Creates an int constant.
     *
     * @param i value
     * @return constant {@code i}, written in place wherever it is used
     */
    protected Int Int(int i) {
        return new Int(Integer.toString(i));
    }

    /**
     * Creates a uint constant.
     *
     * @param i value, as unsigned
     * @return constant {@code i}, written in place wherever it is used
     */
    protected UInt UInt(int i) {
        return new UInt(Integer.toUnsignedString(i) + "u");
    }

    /**
     * Creates a float constant.
     *
     * @param f value
     * @return constant {@code f}, written in place wherever it is used
     */
    protected Flt Float(float f) {
        return new Flt(literal(f));
    }

    /**
     * Creates a vec2 constant.
     *
     * @param x x component
     * @param y y component
     * @return constant vector, written in place wherever it is used
     */
    protected Vec2 vec2(float x, float y) {
        return new Vec2("vec2(" + literal(x) + ',' + literal(y) + ')');
    }

    /**
     * Creates a vec3 constant.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @return constant vector, written in place wherever it is used
     */
    protected Vec3 vec3(float x, float y, float z) {
        return new Vec3("vec3(" + literal(x) + ',' + literal(y) + ',' + literal(z) + ')');
    }

    /**
     * Creates a vec4 constant.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     * @return constant vector, written in place wherever it is used
     */
    protected Vec4 vec4(float x, float y, float z, float w) {
        return new Vec4("vec4(" + literal(x) + ',' + literal(y) + ',' + literal(z) + ',' + literal(w) + ')');
    }

    private static String literal(float f) {
        if (!Float.isFinite(f)) {
            throw new IllegalArgumentException("GLSL has no literal for " + f + ".");
        }
        // Float.toString always has a period or exponent, and never depends on the locale
        return Float.toString(f);
    }

    /**
     * Runs {@code body} if {@code condition} is true. The returned chain continues with
     * {@link IfChain#ElseIf ElseIf} and {@link IfChain#Else Else}, which must be called directly
     * after, with nothing generated in between.
     *
     * @param condition condition
     * @param body generates the code run if the condition is true
     * @return chain for further branches
     */
    protected IfChain If(Bool condition, Runnable body) {
        logic.add(String.format("if(%s){", condition));
        body.run();
        logic.add("}");
        return new IfChain();
    }

    /**
     * Writes {@code #if condition}. The condition is written in place, see {@link ShaderLogic#lazy},
     * and must be an expression the preprocessor can evaluate.
     *
     * @param condition condition, written in place
     * @param body generates the code within the directive
     * @return chain for further branches
     */
    protected DirectiveIfChain IfDir(Supplier<Bool> condition, Runnable body) {
        logic.addDirective("#if %s", logic.lazy(condition));
        body.run();
        return new DirectiveIfChain();
    }

    /**
     * Writes {@code #if condition}, the code {@code body} generates, and {@code #endif}.
     *
     * @param condition condition, written in place
     * @param body generates the code within the directive
     */
    protected void IfDirEnd(Supplier<Bool> condition, Runnable body) {
        logic.addDirective("#if %s", logic.lazy(condition));
        body.run();
        logic.addDirective("#endif");
    }

    /**
     * Runs {@code body} while {@code condition} is true. The condition is made before each run,
     * where it is tested, so it may generate any code, e.g. call shader functions.
     *
     * @param condition condition, made before each run
     * @param body generates the loop body
     */
    protected void While(Supplier<Bool> condition, Runnable body) {
        logic.add("for(;;){");
        breakUnless(condition);
        body.run();
        logic.add("}");
    }

    /**
     * Runs {@code body}, then again while {@code condition} is true. The condition is made after
     * each run, where it is tested, so it may generate any code, e.g. call shader functions.
     * {@link #Continue()} goes on to the condition.
     *
     * @param body generates the loop body
     * @param condition condition, made after each run
     */
    protected void DoWhile(Runnable body, Supplier<Bool> condition) {
        String first = logic.generateUniqueName();
        logic.add(String.format("for(bool %1$s=true;;%1$s=false){if(!%1$s){", first));
        breakUnless(condition);
        logic.add("}");
        body.run();
        logic.add("}");
    }

    /**
     * Runs {@code body} with a variable starting at a copy of {@code iterator}, updated by
     * {@code update} after each run, while {@code condition} is true. The condition is made
     * before each run, where it is tested, so it may generate any code, e.g. call shader
     * functions. {@link #Continue()} goes on to {@code update}.
     *
     * @param <T> type of the loop variable
     * @param iterator initial value of the loop variable
     * @param condition makes the condition from the loop variable
     * @param update updates the loop variable
     * @param body generates the loop body from the loop variable
     */
    protected <T extends Var> void For(T iterator, Function<T, Bool> condition, Consumer<T> update, Consumer<T> body) {
        logic.add("{");
        T it = declared(iterator);
        String first = logic.generateUniqueName();
        logic.add(String.format("for(bool %1$s=true;;%1$s=false){if(!%1$s){", first));
        update.accept(it);
        logic.add("}");
        breakUnless(() -> condition.apply(it));
        body.accept(it);
        logic.add("}}");
    }

    /**
     * Runs {@code body} with a variable starting at a copy of {@code iterator} while
     * {@code condition} is true. The condition is made before each run, where it is tested, so
     * it may generate any code, e.g. call shader functions.
     *
     * @param <T> type of the loop variable
     * @param iterator initial value of the loop variable
     * @param condition makes the condition from the loop variable
     * @param body generates the loop body from the loop variable
     */
    protected <T extends Var> void For(T iterator, Function<T, Bool> condition, Consumer<T> body) {
        logic.add("{");
        T it = declared(iterator);
        logic.add("for(;;){");
        breakUnless(() -> condition.apply(it));
        body.accept(it);
        logic.add("}}");
    }

    private void breakUnless(Supplier<Bool> condition) {
        logic.add(String.format("if(!%s)break;", condition.get()));
    }

    @SuppressWarnings("unchecked")
    private static <T extends Var> T declared(T var) {
        return (T)var.declare();
    }

    /**
     * Runs {@code body} in an endless loop, which must be left with {@link #Break()} or {@link
     * #Return(Var)}.
     *
     * @param <T> unused
     * @param body generates the loop body
     */
    protected <T extends Var> void For(Runnable body) {
        logic.add("for(;;){");
        body.run();
        logic.add("}");
    }

    /**
     * Runs {@code body} for each index from {@code start} to {@code end}, exclusive.
     *
     * @param start first index
     * @param end index to stop before
     * @param body generates the loop body from the index
     */
    protected void For(int start, int end, Consumer<Int> body) {
        For(Int(start), Int(end), body);
    }

    /**
     * Runs {@code body} for each index from {@code start} to {@code end}, exclusive. {@code end}
     * is tested before each run; if it is the result of an operation, it was computed once,
     * before the loop.
     *
     * @param start first index
     * @param end index to stop before
     * @param body generates the loop body from the index
     */
    protected void For(int start, Int end, Consumer<Int> body) {
        For(Int(start), end, body);
    }

    /**
     * Runs {@code body} for each index from {@code start} to {@code end}, exclusive. {@code end}
     * is tested before each run; if it is the result of an operation, it was computed once,
     * before the loop.
     *
     * @param start first index
     * @param end index to stop before
     * @param body generates the loop body from the index
     */
    protected void For(Int start, Int end, Consumer<Int> body) {
        Int i = new Int(logic.generateUniqueName());
        logic.add(String.format("for(int %1$s=%2$s;%1$s<%3$s;%1$s++){", i, start, end));
        body.accept(i);
        logic.add("}");
    }

    /**
     * Writes a {@code switch} on a value; continue it with the returned builder's cases.
     *
     * @param <T> type of the value
     * @param value value switched on
     * @return builder of the cases
     */
    protected <T extends Var> Switch<T> Switch(T value) {
        logic.add("switch(%s){", value);
        return new Switch<>();
    }

    /**
     * Writes {@code discard;}.
     */
    protected void Discard() {
        logic.add("discard;");
    }

    /**
     * Writes {@code break;}.
     */
    protected void Break() {
        logic.add("break;");
    }

    /**
     * Writes {@code continue;}.
     */
    protected void Continue() {
        logic.add("continue;");
    }

    /**
     * Writes {@code return ret;}.
     *
     * @param ret value to return
     */
    protected void Return(Var ret) {
        logic.add(String.format("return %s;", ret));
    }

    /**
     * Imports a library shader, whose shader functions can then be called from this shader.
     *
     * @param <T> type of the library
     * @param library library shader
     * @return {@code library}
     */
    protected <T extends Shader> T Import(T library) {
        library.compileAsLibrary(this);
        return library;
    }

    /**
     * If in debug mode, inserts a line directive into the shader source code that more
     * accurately pinpoints where the following shader code is generated from in Java.
     *
     * <p>The call site to this method is assumed to be generating the shader code.
     * Otherwise, the line directive will be inaccurate.</p>
     */
    protected void insertDebugTrace() {
        if (logic.isDebug()) {
            StackTraceElement[] el = Thread.currentThread().getStackTrace();
            if (el.length <= 1) {
                throw new IllegalStateException("Not enough information to insert a proper trace here.");
            }
            logic.addDirective("#line %d \"%s.%s\"", el[1].getLineNumber(), el[1].getClassName(), el[1].getMethodName());
        }
    }

    /**
     * Chain of {@code else if} and {@code else} branches following {@link #If(Bool, Runnable)}.
     */
    protected class IfChain {

        // statements written when the chain's last part ended, to check nothing came in between
        private long end = logic.getStatementCount();

        private IfChain() {}

        private void checkContinues() {
            if (logic.getStatementCount() != end) {
                throw new IllegalStateException("ElseIf and Else must directly follow the If or ElseIf before them, "
                        + "with no code generated in between.");
            }
        }

        /**
         * Runs {@code body} if the previous conditions are false and {@code condition} is true.
         * The condition is only made if the previous conditions are false, so it may generate any
         * code, e.g. call shader functions, which only runs then. Written as an {@code else} block
         * holding the condition and an {@code if}, closed once the chain ends.
         *
         * @param condition condition, made only if the previous conditions are false
         * @param body generates the code run if the condition is true
         * @return this chain
         */
        public IfChain ElseIf(Supplier<Bool> condition, Runnable body) {
            checkContinues();
            int open = logic.takePendingCloses();
            logic.add("else{");
            logic.add(String.format("if(%s){", condition.get()));
            body.run();
            logic.add("}");
            logic.closeLater(open + 1);
            end = logic.getStatementCount();
            return this;
        }

        /**
         * Runs {@code body} if the previous conditions are false.
         *
         * @param body generates the code run if the previous conditions are false
         */
        public void Else(Runnable body) {
            checkContinues();
            int open = logic.takePendingCloses();
            logic.add("else{");
            body.run();
            logic.add("}");
            logic.closeLater(open);
        }

    }

    /**
     * Chain of {@code #elif} and {@code #else} directives following {@link #IfDir(Supplier,
     * Runnable)}. The chain must end with {@link #end()}, {@link #ElseIfEnd(Supplier, Runnable)} or
     * {@link #Else(Runnable)}.
     */
    protected class DirectiveIfChain {

        private DirectiveIfChain() {}

        /**
         * Writes {@code #elif condition} and the code {@code body} generates.
         *
         * @param condition condition, written in place
         * @param body generates the code within the directive
         * @return this chain
         */
        public DirectiveIfChain ElseIf(Supplier<Bool> condition, Runnable body) {
            logic.addDirective("#elif %s", logic.lazy(condition));
            body.run();
            return this;
        }

        /**
         * Writes {@code #elif condition}, the code {@code body} generates, and {@code #endif}.
         *
         * @param condition condition, written in place
         * @param body generates the code within the directive
         */
        public void ElseIfEnd(Supplier<Bool> condition, Runnable body) {
            logic.addDirective("#elif %s", logic.lazy(condition));
            body.run();
            logic.addDirective("#endif");
        }

        /**
         * Writes {@code #else}, the code {@code body} generates, and {@code #endif}.
         *
         * @param body generates the code within the directive
         */
        public void Else(Runnable body) {
            logic.addDirective("#else");
            body.run();
            logic.addDirective("#endif");
        }

        /**
         * Writes {@code #endif}.
         */
        public void end() {
            logic.addDirective("#endif");
        }

    }

    /**
     * Builder of the cases of a {@code switch}, which must end with {@link #CaseEnd} or {@link
     * #Default}.
     *
     * @param <T> type of the value switched on
     */
    protected class Switch <T extends Var> {

        private Switch() {}

        /**
         * Writes a case, ending with {@code break}.
         *
         * @param value case value
         * @param body generates the code of the case
         * @return this builder
         */
        public Switch<T> Case(T value, Runnable body) {
            logic.add("case %s:{", value);
            body.run();
            logic.add("}break;");
            return this;
        }

        /**
         * Writes the last case, ending with {@code break}, and closes the switch.
         *
         * @param value case value
         * @param body generates the code of the case
         */
        public void CaseEnd(T value, Runnable body) {
            logic.add("case %s:{", value);
            body.run();
            logic.add("}break;}");
        }

        /**
         * Writes the default case, ending with {@code break}, and closes the switch.
         *
         * @param body generates the code of the case
         */
        public void Default(Runnable body) {
            logic.add("default:{");
            body.run();
            logic.add("}break;}");
        }

    }

    /**
     * GLSL's built-in variables for Vulkan (GLSL 4.60 with {@code GL_KHR_vulkan_glsl}). Each is only
     * valid in the stages noted, and in the direction noted (read for "in", write for "out");
     * using one elsewhere fails when the generated source is compiled.
     * <p>
     * Variables that require a GLSL extension are methods instead of fields, and add the
     * extension's {@code #extension} directive to the stage when called.
     */
    protected class BuiltIn {

        private BuiltIn() {}

        /*------------------------*\
        | VERTEX                   |
        \*------------------------*/

        /** Vertex: in. Index of the vertex, including the vertex offset or base vertex of the draw. */
        public final Int vertexIndex = new Int(logic.getTarget() == GraphicsAPI.Vulkan ? "gl_VertexIndex" : "gl_VertexID");

        /** Vertex: in. Index of the instance, including the first instance of the draw. */
        public final Int instanceIndex = new Int(logic.getTarget() == GraphicsAPI.Vulkan ? "gl_InstanceIndex" : "gl_InstanceID");

        /** Vertex: in. Index of the draw within a multi-draw indirect command. */
        public final Int drawId = new Int("gl_DrawID");

        /** Vertex: in. Vertex offset of the draw ({@code vertexOffset} or {@code firstVertex}). */
        public final Int baseVertex = new Int("gl_BaseVertex");

        /** Vertex: in. First instance of the draw. */
        public final Int baseInstance = new Int("gl_BaseInstance");

        /*------------------------*\
        | PER-VERTEX OUTPUTS       |
        \*------------------------*/

        /**
         * Vertex, tessellation evaluation, geometry: out. Clip-space position of the vertex. In
         * tessellation control shaders, use {@link #out(Int)} instead.
         */
        public final Vec4 clipPosition = new Vec4("gl_Position");

        /** Vertex, tessellation evaluation, geometry: out. Size of a rasterized point in pixels. */
        public final Flt pointSize = new Flt("gl_PointSize");

        /**
         * Vertex, tessellation evaluation, geometry: out. Fragment: in. Clip distances of the
         * vertex, interpolated in fragment shaders. Must be redeclared with a size to be written.
         */
        public final Array1D<Flt> clipDistance = new Array1D<>("gl_ClipDistance", Flt.class, -1);

        /**
         * Vertex, tessellation evaluation, geometry: out. Fragment: in. Cull distances of the
         * vertex, interpolated in fragment shaders. Must be redeclared with a size to be written.
         */
        public final Array1D<Flt> cullDistance = new Array1D<>("gl_CullDistance", Flt.class, -1);

        /*------------------------*\
        | TESSELLATION             |
        \*------------------------*/

        /** Tessellation control, tessellation evaluation: in. Number of vertices in the input patch. */
        public final Int patchVerticesIn = new Int("gl_PatchVerticesIn");

        /**
         * Tessellation control, geometry: in. Index of the shader invocation: the output patch
         * vertex in tessellation control shaders, the instance in geometry shaders.
         */
        public final Int invocationId = new Int("gl_InvocationID");

        /** Tessellation evaluation: in. Coordinate of the vertex within the abstract patch. */
        public final Vec3 tessCoord = new Vec3("gl_TessCoord");

        /** Tessellation control: out (patch). Tessellation evaluation: in. Outer tessellation levels. */
        public final Array1D<Flt> tessLevelOuter = new Array1D<>("gl_TessLevelOuter", Flt.class, 4);

        /** Tessellation control: out (patch). Tessellation evaluation: in. Inner tessellation levels. */
        public final Array1D<Flt> tessLevelInner = new Array1D<>("gl_TessLevelInner", Flt.class, 2);

        /*------------------------*\
        | GEOMETRY                 |
        \*------------------------*/

        /** Geometry: in. Index of the input primitive. */
        public final Int primitiveIdIn = new Int("gl_PrimitiveIDIn");

        /**
         * Tessellation control, tessellation evaluation, fragment: in. Geometry: out. Index of the
         * primitive within the draw.
         */
        public final Int primitiveId = new Int("gl_PrimitiveID");

        /** Geometry: out. Fragment: in. Layer of a layered framebuffer the primitive is rendered to. */
        public final Int layer = new Int("gl_Layer");

        /** Geometry: out. Fragment: in. Viewport the primitive is rendered to. */
        public final Int viewportIndex = new Int("gl_ViewportIndex");

        /*------------------------*\
        | FRAGMENT                 |
        \*------------------------*/

        /** Fragment: in. Window-space coordinate of the fragment: pixel center, depth, and 1/w. */
        public final Vec4 fragCoord = new Vec4("gl_FragCoord");

        /** Fragment: in. True if the fragment belongs to a front-facing primitive. */
        public final Bool frontFacing = new Bool("gl_FrontFacing");

        /** Fragment: in. Coordinate of the fragment within a point primitive, from 0 to 1. */
        public final Vec2 pointCoord = new Vec2("gl_PointCoord");

        /** Fragment: in. Index of the sample being shaded. Forces per-sample shading. */
        public final Int sampleId = new Int("gl_SampleID");

        /** Fragment: in. Position of the sample being shaded within the pixel. Forces per-sample shading. */
        public final Vec2 samplePosition = new Vec2("gl_SamplePosition");

        /** Fragment: in. Coverage mask of the fragment, 32 samples per element. */
        public final Array1D<Int> sampleMaskIn = new Array1D<>("gl_SampleMaskIn", Int.class, -1);

        /** Fragment: in. True if the invocation is a helper invocation that writes no outputs. */
        public final Bool helperInvocation = new Bool("gl_HelperInvocation");

        /** Fragment: out. Depth of the fragment, replacing the interpolated depth. */
        public final Flt fragDepth = new Flt("gl_FragDepth");

        /** Fragment: out. Coverage mask of the fragment, 32 samples per element. */
        public final Array1D<Int> sampleMask = new Array1D<>("gl_SampleMask", Int.class, -1);

        /*------------------------*\
        | COMPUTE, TASK, MESH      |
        \*------------------------*/

        /** Compute, task, mesh: in. Number of workgroups dispatched. */
        public final UVec3 numWorkGroups = new UVec3("gl_NumWorkGroups");

        /** Compute, task, mesh: constant. Size of a workgroup, as set by {@link Work}. */
        public final UVec3 workGroupSize = new UVec3("gl_WorkGroupSize");

        /** Compute, task, mesh: in. Index of the invocation's workgroup. */
        public final UVec3 workGroupId = new UVec3("gl_WorkGroupID");

        /** Compute, task, mesh: in. Index of the invocation within its workgroup. */
        public final UVec3 localInvocationId = new UVec3("gl_LocalInvocationID");

        /** Compute, task, mesh: in. Index of the invocation within the dispatch. */
        public final UVec3 globalInvocationId = new UVec3("gl_GlobalInvocationID");

        /** Compute, task, mesh: in. Flattened index of the invocation within its workgroup. */
        public final UInt localInvocationIndex = new UInt("gl_LocalInvocationIndex");

        /*------------------------*\
        | ARRAYED PER-VERTEX       |
        \*------------------------*/

        /**
         * Tessellation control, tessellation evaluation, geometry: in. Gets the per-vertex outputs
         * of the previous stage for input vertex {@code vertex}.
         *
         * @param vertex input vertex index
         * @return per-vertex outputs of the vertex
         */
        public PerVertex in(int vertex) {
            return new PerVertex("gl_in[" + vertex + "]");
        }

        /**
         * Like {@link #in(int)}, with a dynamic index.
         *
         * @param vertex input vertex index
         * @return per-vertex outputs of the vertex
         */
        public PerVertex in(Int vertex) {
            return new PerVertex("gl_in[" + vertex + "]");
        }

        /**
         * Tessellation control: out. Gets the per-vertex outputs of output patch vertex
         * {@code vertex}. An invocation may only write its own vertex, at {@link #invocationId}.
         *
         * @param vertex output vertex index
         * @return per-vertex outputs of the vertex
         */
        public PerVertex out(Int vertex) {
            return new PerVertex("gl_out[" + vertex + "]");
        }

        /*------------------------*\
        | MESH (GL_EXT_mesh_shader)|
        \*------------------------*/

        /** Mesh: out. Vertex indices of each point primitive output, when {@link MeshOutput#primitive()} is points. */
        public final Array1D<UInt> primitivePointIndices = new Array1D<>("gl_PrimitivePointIndicesEXT", UInt.class, Array1D.LENGTH_UNBOUNDED);

        /** Mesh: out. Vertex indices of each line primitive output, when {@link MeshOutput#primitive()} is lines. */
        public final Array1D<UVec2> primitiveLineIndices = new Array1D<>("gl_PrimitiveLineIndicesEXT", UVec2.class, Array1D.LENGTH_UNBOUNDED);

        /** Mesh: out. Vertex indices of each triangle primitive output, when {@link MeshOutput#primitive()} is triangles. */
        public final Array1D<UVec3> primitiveTriangleIndices = new Array1D<>("gl_PrimitiveTriangleIndicesEXT", UVec3.class, Array1D.LENGTH_UNBOUNDED);

        /**
         * Mesh: out. Gets the built-in outputs of output vertex {@code vertex}
         * ({@code gl_MeshVerticesEXT}).
         *
         * @param vertex output vertex index
         * @return built-in outputs of the vertex
         */
        public PerVertex meshVertex(int vertex) {
            return new PerVertex("gl_MeshVerticesEXT[" + vertex + "]");
        }

        /**
         * Like {@link #meshVertex(int)}, with a dynamic index.
         *
         * @param vertex output vertex index
         * @return built-in outputs of the vertex
         */
        public PerVertex meshVertex(Int vertex) {
            return new PerVertex("gl_MeshVerticesEXT[" + vertex + "]");
        }

        /**
         * Like {@link #meshVertex(int)}, with a dynamic index.
         *
         * @param vertex output vertex index
         * @return built-in outputs of the vertex
         */
        public PerVertex meshVertex(UInt vertex) {
            return new PerVertex("gl_MeshVerticesEXT[" + vertex + "]");
        }

        /**
         * Mesh: out. Gets the built-in outputs of output primitive {@code primitive}
         * ({@code gl_MeshPrimitivesEXT}).
         *
         * @param primitive output primitive index
         * @return built-in outputs of the primitive
         */
        public MeshPrimitive meshPrimitive(int primitive) {
            return new MeshPrimitive("gl_MeshPrimitivesEXT[" + primitive + "]");
        }

        /**
         * Like {@link #meshPrimitive(int)}, with a dynamic index.
         *
         * @param primitive output primitive index
         * @return built-in outputs of the primitive
         */
        public MeshPrimitive meshPrimitive(Int primitive) {
            return new MeshPrimitive("gl_MeshPrimitivesEXT[" + primitive + "]");
        }

        /**
         * Like {@link #meshPrimitive(int)}, with a dynamic index.
         *
         * @param primitive output primitive index
         * @return built-in outputs of the primitive
         */
        public MeshPrimitive meshPrimitive(UInt primitive) {
            return new MeshPrimitive("gl_MeshPrimitivesEXT[" + primitive + "]");
        }

        /**
         * Mesh: sets the number of vertices and primitives the workgroup outputs
         * ({@code SetMeshOutputsEXT}). Must be called before writing any output, with the same
         * values in every invocation.
         *
         * @param vertexCount number of output vertices, at most {@link MeshOutput#maxVertices()}
         * @param primitiveCount number of output primitives, at most {@link MeshOutput#maxPrimitives()}
         */
        public void setMeshOutputs(UInt vertexCount, UInt primitiveCount) {
            logic.add("SetMeshOutputsEXT(%s,%s);", vertexCount, primitiveCount);
        }

        /*------------------------*\
        | TASK (GL_EXT_mesh_shader)|
        \*------------------------*/

        /**
         * Task: launches a grid of mesh shader workgroups and ends the task shader invocation
         * ({@code EmitMeshTasksEXT}). Must be called exactly once, in uniform control flow, with the
         * same values in every invocation. The task payload, if any, is passed to the mesh shaders.
         *
         * @param x number of mesh workgroups in x
         * @param y number of mesh workgroups in y
         * @param z number of mesh workgroups in z
         */
        public void emitMeshTasks(UInt x, UInt y, UInt z) {
            logic.add("EmitMeshTasksEXT(%s,%s,%s);", x, y, z);
        }

        /*------------------------*\
        | EXTENSIONS               |
        \*------------------------*/

        /**
         * All graphics stages: in. Index of the view being rendered with multiview
         * ({@code GL_EXT_multiview}, Vulkan only).
         *
         * @return {@code gl_ViewIndex}
         */
        public Int viewIndex() {
            requireVulkan("gl_ViewIndex");
            logic.requireExtension("GL_EXT_multiview");
            return new Int("gl_ViewIndex");
        }

        /**
         * All stages: in. Index of the physical device executing the shader in a device group
         * ({@code GL_EXT_device_group}, Vulkan only).
         *
         * @return {@code gl_DeviceIndex}
         */
        public Int deviceIndex() {
            requireVulkan("gl_DeviceIndex");
            logic.requireExtension("GL_EXT_device_group");
            return new Int("gl_DeviceIndex");
        }

        /**
         * All stages: in. Number of invocations in a subgroup ({@code GL_KHR_shader_subgroup_basic}).
         *
         * @return {@code gl_SubgroupSize}
         */
        public UInt subgroupSize() {
            logic.requireExtension("GL_KHR_shader_subgroup_basic");
            return new UInt("gl_SubgroupSize");
        }

        /**
         * All stages: in. Index of the invocation within its subgroup ({@code GL_KHR_shader_subgroup_basic}).
         *
         * @return {@code gl_SubgroupInvocationID}
         */
        public UInt subgroupInvocationId() {
            logic.requireExtension("GL_KHR_shader_subgroup_basic");
            return new UInt("gl_SubgroupInvocationID");
        }

        /**
         * Compute, task, mesh: in. Number of subgroups in the workgroup ({@code GL_KHR_shader_subgroup_basic}).
         *
         * @return {@code gl_NumSubgroups}
         */
        public UInt numSubgroups() {
            logic.requireExtension("GL_KHR_shader_subgroup_basic");
            return new UInt("gl_NumSubgroups");
        }

        /**
         * Compute, task, mesh: in. Index of the subgroup within the workgroup ({@code GL_KHR_shader_subgroup_basic}).
         *
         * @return {@code gl_SubgroupID}
         */
        public UInt subgroupId() {
            logic.requireExtension("GL_KHR_shader_subgroup_basic");
            return new UInt("gl_SubgroupID");
        }

        /**
         * All stages: in. Mask of the invocation's own bit in its subgroup ({@code GL_KHR_shader_subgroup_ballot}).
         *
         * @return {@code gl_SubgroupEqMask}
         */
        public UVec4 subgroupEqMask() {
            return subgroupMask("gl_SubgroupEqMask");
        }

        /**
         * All stages: in. Mask of the invocation's bit and every higher bit ({@code GL_KHR_shader_subgroup_ballot}).
         *
         * @return {@code gl_SubgroupGeMask}
         */
        public UVec4 subgroupGeMask() {
            return subgroupMask("gl_SubgroupGeMask");
        }

        /**
         * All stages: in. Mask of every bit higher than the invocation's ({@code GL_KHR_shader_subgroup_ballot}).
         *
         * @return {@code gl_SubgroupGtMask}
         */
        public UVec4 subgroupGtMask() {
            return subgroupMask("gl_SubgroupGtMask");
        }

        /**
         * All stages: in. Mask of the invocation's bit and every lower bit ({@code GL_KHR_shader_subgroup_ballot}).
         *
         * @return {@code gl_SubgroupLeMask}
         */
        public UVec4 subgroupLeMask() {
            return subgroupMask("gl_SubgroupLeMask");
        }

        /**
         * All stages: in. Mask of every bit lower than the invocation's ({@code GL_KHR_shader_subgroup_ballot}).
         *
         * @return {@code gl_SubgroupLtMask}
         */
        public UVec4 subgroupLtMask() {
            return subgroupMask("gl_SubgroupLtMask");
        }

        private UVec4 subgroupMask(String name) {
            logic.requireExtension("GL_KHR_shader_subgroup_ballot");
            return new UVec4(name);
        }

        private void requireVulkan(String name) {
            if (logic.getTarget() != GraphicsAPI.Vulkan) {
                throw new UnsupportedOperationException(name + " is only available when targeting Vulkan.");
            }
        }

    }

    /**
     * The built-in per-vertex outputs of one vertex in {@code gl_in}, {@code gl_out}, or
     * {@code gl_MeshVerticesEXT}.
     */
    protected static class PerVertex {

        /** {@code gl_Position}: clip-space position. */
        public final Vec4 position;
        /** {@code gl_PointSize}: size of rasterized points. */
        public final Flt pointSize;
        /** {@code gl_ClipDistance}: distances to user clip planes. */
        public final Array1D<Flt> clipDistance;
        /** {@code gl_CullDistance}: distances to user cull planes. */
        public final Array1D<Flt> cullDistance;

        private PerVertex(String vertex) {
            position = new Vec4(vertex + ".gl_Position");
            pointSize = new Flt(vertex + ".gl_PointSize");
            clipDistance = new Array1D<>(vertex + ".gl_ClipDistance", Flt.class, -1);
            cullDistance = new Array1D<>(vertex + ".gl_CullDistance", Flt.class, -1);
        }

    }

    /**
     * The built-in per-primitive outputs of one primitive in {@code gl_MeshPrimitivesEXT}.
     */
    protected static class MeshPrimitive {

        private final ShaderLogic logic = ShaderLogic.get();
        private final String primitive;

        /** Index of the primitive, read by fragment shaders as {@code gl_PrimitiveID}. */
        public final Int primitiveId;

        /** Layer of a layered framebuffer the primitive is rendered to. */
        public final Int layer;

        /** Viewport the primitive is rendered to. */
        public final Int viewportIndex;

        /** True to cull the primitive. */
        public final Bool cullPrimitive;

        private MeshPrimitive(String primitive) {
            this.primitive = primitive;
            primitiveId = new Int(primitive + ".gl_PrimitiveID");
            layer = new Int(primitive + ".gl_Layer");
            viewportIndex = new Int(primitive + ".gl_ViewportIndex");
            cullPrimitive = new Bool(primitive + ".gl_CullPrimitiveEXT");
        }

        /**
         * Gets the fragment shading rate of the primitive ({@code GL_EXT_fragment_shading_rate}).
         *
         * @return shading rate output
         */
        public Int primitiveShadingRate() {
            logic.requireExtension("GL_EXT_fragment_shading_rate");
            return new Int(primitive + ".gl_PrimitiveShadingRateEXT");
        }

    }

    /**
     * GLSL's built-in math functions (angle/trigonometry, exponential, and common), exposed
     * as plain expression builders rather than through {@link #call}: these already exist in
     * every shader stage, so wrapping each one in a generated helper function - as the
     * removed {@code SMath} class used to - only adds an indirect call the driver has to
     * inline back out, and risks name clashes with the real built-in of the same name.
     */
    protected static class GlslMath {

        // each function's result is stored in a variable while a function body is generated
        private static <T extends Var> T value(T var) {
            ShaderLogic logic = ShaderLogic.get();
            return logic != null ? logic.value(var) : var;
        }

        private GlslMath() {}

        /**
         * Returns {@code min(a,b)}.
         *
         * @param a operand
         * @param b operand
         * @return result
         */
        public Int min(Int a, Int b) {
            return value(new Int(String.format("min(%s,%s)", a, b)));
        }

        /**
         * Returns {@code max(a,b)}.
         *
         * @param a operand
         * @param b operand
         * @return result
         */
        public Int max(Int a, Int b) {
            return value(new Int(String.format("max(%s,%s)", a, b)));
        }

        /**
         * Returns {@code min(a,b)}.
         *
         * @param a operand
         * @param b operand
         * @return result
         */
        public UInt min(UInt a, UInt b) {
            return value(new UInt(String.format("min(%s,%s)", a, b)));
        }

        /**
         * Returns {@code max(a,b)}.
         *
         * @param a operand
         * @param b operand
         * @return result
         */
        public UInt max(UInt a, UInt b) {
            return value(new UInt(String.format("max(%s,%s)", a, b)));
        }

        /**
         * Returns {@code min(a,b)}.
         *
         * @param a operand
         * @param b operand
         * @return result
         */
        public Flt min(Flt a, Flt b) {
            return value(new Flt(String.format("min(%s,%s)", a, b)));
        }

        /**
         * Returns {@code max(a,b)}.
         *
         * @param a operand
         * @param b operand
         * @return result
         */
        public Flt max(Flt a, Flt b) {
            return value(new Flt(String.format("max(%s,%s)", a, b)));
        }

        /**
         * Returns {@code abs(a)}.
         *
         * @param a operand
         * @return result
         */
        public Int abs(Int a) {
            return value(new Int(String.format("abs(%s)", a)));
        }

        /**
         * Returns {@code sign(a)}.
         *
         * @param a operand
         * @return result
         */
        public Int sign(Int a) {
            return value(new Int(String.format("sign(%s)", a)));
        }

        /**
         * Returns {@code clamp(a,min,max)}.
         *
         * @param a operand
         * @param min lower bound
         * @param max upper bound
         * @return result
         */
        public Int clamp(Int a, Int min, Int max) {
            return value(new Int(String.format("clamp(%s,%s,%s)", a, min, max)));
        }

        /**
         * Returns {@code clamp(a,min,max)}.
         *
         * @param a operand
         * @param min lower bound
         * @param max upper bound
         * @return result
         */
        public UInt clamp(UInt a, UInt min, UInt max) {
            return value(new UInt(String.format("clamp(%s,%s,%s)", a, min, max)));
        }

        /*------------------------*\
        | ANGLE & TRIGONOMETRY     |
        \*------------------------*/

        /**
         * Returns {@code radians(degrees)}.
         *
         * @param degrees operand
         * @return result
         */
        public Flt radians(Flt degrees) {
            return value(new Flt(String.format("radians(%s)", degrees)));
        }

        /**
         * Returns {@code degrees(radians)}.
         *
         * @param radians operand
         * @return result
         */
        public Flt degrees(Flt radians) {
            return value(new Flt(String.format("degrees(%s)", radians)));
        }

        /**
         * Returns {@code sin(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt sin(Flt a) {
            return value(new Flt(String.format("sin(%s)", a)));
        }

        /**
         * Returns {@code cos(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt cos(Flt a) {
            return value(new Flt(String.format("cos(%s)", a)));
        }

        /**
         * Returns {@code tan(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt tan(Flt a) {
            return value(new Flt(String.format("tan(%s)", a)));
        }

        /**
         * Returns {@code asin(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt asin(Flt a) {
            return value(new Flt(String.format("asin(%s)", a)));
        }

        /**
         * Returns {@code acos(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt acos(Flt a) {
            return value(new Flt(String.format("acos(%s)", a)));
        }

        /**
         * Returns {@code atan(yOverX)}.
         *
         * @param yOverX operand
         * @return result
         */
        public Flt atan(Flt yOverX) {
            return value(new Flt(String.format("atan(%s)", yOverX)));
        }

        /**
         * Returns {@code atan(y,x)}.
         *
         * @param y y component
         * @param x x component
         * @return result
         */
        public Flt atan(Flt y, Flt x) {
            return value(new Flt(String.format("atan(%s,%s)", y, x)));
        }

        /**
         * Returns {@code sinh(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt sinh(Flt a) {
            return value(new Flt(String.format("sinh(%s)", a)));
        }

        /**
         * Returns {@code cosh(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt cosh(Flt a) {
            return value(new Flt(String.format("cosh(%s)", a)));
        }

        /**
         * Returns {@code tanh(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt tanh(Flt a) {
            return value(new Flt(String.format("tanh(%s)", a)));
        }

        /**
         * Returns {@code asinh(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt asinh(Flt a) {
            return value(new Flt(String.format("asinh(%s)", a)));
        }

        /**
         * Returns {@code acosh(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt acosh(Flt a) {
            return value(new Flt(String.format("acosh(%s)", a)));
        }

        /**
         * Returns {@code atanh(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt atanh(Flt a) {
            return value(new Flt(String.format("atanh(%s)", a)));
        }

        /*------------------------*\
        | EXPONENTIAL              |
        \*------------------------*/

        /**
         * Returns {@code pow(a,exponent)}.
         *
         * @param a operand
         * @param exponent operand
         * @return result
         */
        public Flt pow(Flt a, Flt exponent) {
            return value(new Flt(String.format("pow(%s,%s)", a, exponent)));
        }

        /**
         * Returns {@code exp(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt exp(Flt a) {
            return value(new Flt(String.format("exp(%s)", a)));
        }

        /**
         * Returns {@code log(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt log(Flt a) {
            return value(new Flt(String.format("log(%s)", a)));
        }

        /**
         * Returns {@code exp2(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt exp2(Flt a) {
            return value(new Flt(String.format("exp2(%s)", a)));
        }

        /**
         * Returns {@code log2(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt log2(Flt a) {
            return value(new Flt(String.format("log2(%s)", a)));
        }

        /**
         * Returns {@code sqrt(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt sqrt(Flt a) {
            return value(new Flt(String.format("sqrt(%s)", a)));
        }

        /**
         * Returns {@code inversesqrt(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt inversesqrt(Flt a) {
            return value(new Flt(String.format("inversesqrt(%s)", a)));
        }

        /*------------------------*\
        | COMMON                   |
        \*------------------------*/

        /**
         * Returns {@code abs(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt abs(Flt a) {
            return value(new Flt(String.format("abs(%s)", a)));
        }

        /**
         * Returns {@code sign(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt sign(Flt a) {
            return value(new Flt(String.format("sign(%s)", a)));
        }

        /**
         * Returns {@code floor(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt floor(Flt a) {
            return value(new Flt(String.format("floor(%s)", a)));
        }

        /**
         * Returns {@code ceil(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt ceil(Flt a) {
            return value(new Flt(String.format("ceil(%s)", a)));
        }

        /**
         * Returns {@code trunc(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt trunc(Flt a) {
            return value(new Flt(String.format("trunc(%s)", a)));
        }

        /**
         * Returns {@code round(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt round(Flt a) {
            return value(new Flt(String.format("round(%s)", a)));
        }

        /**
         * Returns {@code roundEven(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt roundEven(Flt a) {
            return value(new Flt(String.format("roundEven(%s)", a)));
        }

        /**
         * Returns {@code fract(a)}.
         *
         * @param a operand
         * @return result
         */
        public Flt fract(Flt a) {
            return value(new Flt(String.format("fract(%s)", a)));
        }

        /**
         * Returns {@code mod(a,b)}.
         *
         * @param a operand
         * @param b operand
         * @return result
         */
        public Flt mod(Flt a, Flt b) {
            return value(new Flt(String.format("mod(%s,%s)", a, b)));
        }

        /**
         * Returns {@code clamp(a,min,max)}.
         *
         * @param a operand
         * @param min lower bound
         * @param max upper bound
         * @return result
         */
        public Flt clamp(Flt a, Flt min, Flt max) {
            return value(new Flt(String.format("clamp(%s,%s,%s)", a, min, max)));
        }

        /**
         * Returns {@code mix(a,b,t)}.
         *
         * @param a operand
         * @param b operand
         * @param t interpolation factor
         * @return result
         */
        public Flt mix(Flt a, Flt b, Flt t) {
            return value(new Flt(String.format("mix(%s,%s,%s)", a, b, t)));
        }

        /**
         * Returns {@code step(edge,a)}.
         *
         * @param edge edge
         * @param a operand
         * @return result
         */
        public Flt step(Flt edge, Flt a) {
            return value(new Flt(String.format("step(%s,%s)", edge, a)));
        }

        /**
         * Returns {@code smoothstep(edge0,edge1,a)}.
         *
         * @param edge0 lower edge
         * @param edge1 upper edge
         * @param a operand
         * @return result
         */
        public Flt smoothstep(Flt edge0, Flt edge1, Flt a) {
            return value(new Flt(String.format("smoothstep(%s,%s,%s)", edge0, edge1, a)));
        }

        /**
         * Returns {@code isnan(a)}.
         *
         * @param a operand
         * @return result
         */
        public Bool isnan(Flt a) {
            return value(new Bool(String.format("isnan(%s)", a)));
        }

        /**
         * Returns {@code isinf(a)}.
         *
         * @param a operand
         * @return result
         */
        public Bool isinf(Flt a) {
            return value(new Bool(String.format("isinf(%s)", a)));
        }

    }

    /**
     * Result of calling a shader function by name.
     *
     * @param <T> type of the result
     */
    public class Result <T extends Var> {

        private final T var;

        private Result(T var) {
            this.var = var;
        }

        /**
         * Uses the result as a value.
         *
         * @return result var
         */
        public T use() {
            return var;
        }

        /**
         * Writes the call as a statement, discarding its result.
         */
        public void Void() {
            logic.add("%s;", var);
        }

    }

    /**
     * Per-object transform data of the standard shaders.
     */
    public static class Transforms extends Std430Struct {
        /** World-view-projection matrix. */
        public final Mat4Field worldViewProjection = add(new Mat4Field());
        /**
         * Index of the first bone matrix skinning the mesh. Only read if the mesh is skinned.
         */
        public final IntField firstBone = add(new IntField());
    }

    /**
     * Storage block of bone matrices, used for skinning.
     */
    public static class BoneMatrixBlock extends Std430Struct {
        /** Bone matrices. */
        public final RuntimeArrayField<Std430Struct.Mat4Field> matrices = add(new RuntimeArrayField<>(new Mat4Field()));
    }

}
