package icyllis.modernui.mc.fabric;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Handle;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.Map;

/** Fabric-only repairs for Polydium implementations which predate upstream compatibility. */
public final class PolydiumCompat {
    private static final Logger LOGGER = LoggerFactory.getLogger("modernui/polydium");
    private static final String PREFIX = "org.polyfrost.polydium.";
    private static final String OVERLAY = PREFIX + "mixin.client.perf.MixinHideReloadOverlay";
    private static boolean installed;
    private static boolean replaceOverlay;
    private static boolean repairSlots;
    private static java.lang.reflect.Field hideOverlay;

    private PolydiumCompat() {
    }

    public static synchronized void install() {
        if (installed) return;
        installed = true;
        if (!FabricLoader.getInstance().isModLoaded("polydium")) return;
        var mod = FabricLoader.getInstance().getModContainer("polydium").orElseThrow();
        String version = mod.getMetadata().getVersion().getFriendlyString();
        String minecraft = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
                .getMetadata().getVersion().getFriendlyString();
        try {
            ClassNode overlay = read(OVERLAY);
            boolean legacy = legacyRange(version);
            if (legacy && overlay != null && overlayNeedsRepair(overlay) && overlayAllowed()) {
                replaceOverlay = registerOverlayCanceller();
                if (!replaceOverlay) return;
                LOGGER.info("Polydium {}: repairing reload overlay completion", version);
            }
            if (legacy && minecraft.equals("26.2") && beforeSlotFix(version) &&
                    !disabled(PREFIX + "mixin.client.perf.vulkan.MixinVulkanDescriptorPushSkip")) {
                ClassNode slots = read(PREFIX + "mixin.client.perf.vulkan.MixinVulkanDescriptorPushSkip");
                repairSlots = slots != null && slotsNeedRepair(slots);
                if (repairSlots) LOGGER.info("Polydium {}: repairing Vulkan slot initialization", version);
            }
            if (minecraft.equals("1.21.11") || minecraft.equals("26.1") || minecraft.startsWith("26.1.")) {
                ClassNode plugin = read(PREFIX + "mixin.PolydiumMixinPlugin");
                ClassNode mods = read(PREFIX + "compat.Mods");
                if (plugin != null && !nativeBridge(plugin, mods)) {
                    if (legacy) enableBackport(plugin, version);
                    else LOGGER.warn("Polydium {} is outside the audited legacy bridge range; keeping its protection", version);
                }
            }
        } catch (ReflectiveOperationException | java.io.IOException | LinkageError e) {
            throw new IllegalStateException("Could not install audited Polydium compatibility for " + version, e);
        }
    }

    private static ClassNode read(String name) throws java.io.IOException {
        var path = FabricLoader.getInstance().getModContainer("polydium").orElseThrow()
                .findPath(name.replace('.', '/') + ".class");
        if (path.isEmpty()) return null;
        var node = new ClassNode();
        new ClassReader(Files.readAllBytes(path.get())).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return node;
    }

    private static boolean beforeSlotFix(String version) {
        try {
            return net.fabricmc.loader.api.Version.parse(version).compareTo(
                    net.fabricmc.loader.api.Version.parse("1.4.32")) < 0;
        } catch (net.fabricmc.loader.api.VersionParsingException e) {
            LOGGER.warn("Unknown Polydium version {}; not applying the legacy Vulkan slot repair", version);
            return false;
        }
    }

    static boolean legacyRange(String version) {
        try {
            return net.fabricmc.loader.api.metadata.version.VersionPredicate.parse(">=1.4.30 <1.5.0")
                    .test(net.fabricmc.loader.api.Version.parse(version));
        } catch (net.fabricmc.loader.api.VersionParsingException e) {
            return false;
        }
    }

    static boolean nativeBridge(ClassNode plugin, ClassNode mods) {
        if (mods == null) return false;
        for (MethodNode guard : plugin.methods) {
            if (!guard.name.equals("standsDown")) continue;
            for (var instruction : guard.instructions) {
                if (!(instruction instanceof MethodInsnNode call) || !call.owner.equals(mods.name) || !call.desc.equals("()Z")) continue;
                if (readsBridgeCapability(mods, call.name + call.desc)) return true;
            }
        }
        return false;
    }

    private static boolean readsBridgeCapability(ClassNode mods, String entry) {
        var pending = new java.util.ArrayDeque<String>();
        var visited = new java.util.HashSet<String>();
        pending.add(entry);
        while (!pending.isEmpty() && visited.size() < 128) {
            String signature = pending.removeFirst();
            if (!visited.add(signature)) continue;
            for (MethodNode method : mods.methods) {
                if (!signature.equals(method.name + method.desc)) continue;
                boolean marker = false;
                boolean metadataRead = false;
                for (var instruction : method.instructions) {
                    if (instruction instanceof LdcInsnNode literal &&
                            "modernui:polydium_vulkan_bridge_v1".equals(literal.cst)) marker = true;
                    if (instruction instanceof MethodInsnNode call) {
                        if (call.owner.equals(mods.name)) pending.add(call.name + call.desc);
                        if (call.owner.equals("net/fabricmc/loader/api/metadata/ModMetadata") &&
                                call.name.equals("getCustomValue")) metadataRead = true;
                    }
                    if (instruction instanceof InvokeDynamicInsnNode dynamic) {
                        for (Object argument : dynamic.bsmArgs) {
                            if (argument instanceof Handle handle && handle.getOwner().equals(mods.name)) {
                                pending.add(handle.getName() + handle.getDesc());
                            }
                        }
                    }
                }
                if (marker && metadataRead) return true;
            }
        }
        return false;
    }

    static boolean overlayNeedsRepair(ClassNode node) {
        MethodNode hidden = null;
        MethodNode originalCompletion = null;
        for (MethodNode method : node.methods) {
            if (method.name.equals("polydium$completeOriginalReload")) originalCompletion = method;
            if (method.name.equals("polydium$skipReloadRender")) hidden = method;
        }
        if (hidden == null) return false;
        boolean callback = false;
        boolean completion = false;
        for (var instruction : hidden.instructions) {
            if (instruction instanceof MethodInsnNode call && call.owner.equals("java/util/function/Consumer") &&
                    call.name.equals("accept") && call.desc.equals("(Ljava/lang/Object;)V")) callback = true;
            if (instruction instanceof FieldInsnNode field && field.getOpcode() == Opcodes.PUTFIELD &&
                    field.desc.equals("J")) completion = true;
        }
        if (originalCompletion == null) return callback && !completion;
        // The earlier completion-order fix still stalls 1.21.1 nested reloads unless it
        // also lets Minecraft's completion task queue progress while rendering recursively.
        String knownCallback = "(Ljava/util/function/Consumer;Ljava/lang/Object;Lcom/llamalad7/mixinextras/injector/wrapoperation/Operation;)V";
        if (!callback || !completion || !originalCompletion.desc.equals(knownCallback)) return false;
        return !progressesReloadTasks(node, hidden, originalCompletion);
    }

    private static boolean progressesReloadTasks(ClassNode node, MethodNode hidden, MethodNode completion) {
        var pending = new java.util.ArrayDeque<String>();
        var visited = new java.util.HashSet<String>();
        pending.add(hidden.name + hidden.desc);
        pending.add(completion.name + completion.desc);
        while (!pending.isEmpty() && visited.size() < 128) {
            String signature = pending.removeFirst();
            if (!visited.add(signature)) continue;
            for (MethodNode method : node.methods) {
                if (!signature.equals(method.name + method.desc)) continue;
                for (var instruction : method.instructions) {
                    if (instruction instanceof MethodInsnNode call) {
                        if (call.owner.equals(node.name)) pending.add(call.name + call.desc);
                        if ((call.owner.equals("net/minecraft/client/Minecraft") || call.owner.equals("net/minecraft/class_310")) &&
                                (call.name.equals("pollTask") || call.name.equals("method_16075")) && call.desc.equals("()Z")) return true;
                    }
                    if (instruction instanceof InvokeDynamicInsnNode dynamic) {
                        for (Object argument : dynamic.bsmArgs) {
                            if (argument instanceof Handle handle && handle.getOwner().equals(node.name)) {
                                pending.add(handle.getName() + handle.getDesc());
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    static boolean slotsNeedRepair(ClassNode node) {
        boolean uniform = node.fields.stream().anyMatch(f -> f.name.equals("polydium$uniformSlots") && f.desc.equals("[Ljava/lang/Object;"));
        boolean texture = node.fields.stream().anyMatch(f -> f.name.equals("polydium$textureSlots") && f.desc.equals("[Ljava/lang/Object;"));
        if (!uniform || !texture) return false;
        int implicitInitializers = 0;
        for (MethodNode method : node.methods) {
            boolean polls = false;
            for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call && call.name.equals("pollSlots") &&
                        call.owner.equals("org/polyfrost/polydium/client/perf/VulkanPassPool") &&
                        call.desc.equals("()[Ljava/lang/Object;")) {
                    polls = true;
                }
                if (method.name.equals("<init>") && instruction instanceof FieldInsnNode field &&
                        field.getOpcode() == Opcodes.PUTFIELD && field.desc.equals("[Ljava/lang/Object;") &&
                        (field.name.equals("polydium$uniformSlots") || field.name.equals("polydium$textureSlots"))) {
                    var previous = instruction.getPrevious();
                    while (previous != null && previous.getOpcode() < 0) previous = previous.getPrevious();
                    if (previous instanceof MethodInsnNode call && call.name.equals("pollSlots") &&
                            call.owner.equals("org/polyfrost/polydium/client/perf/VulkanPassPool")) implicitInitializers++;
                    else if (previous instanceof FieldInsnNode initial && initial.getOpcode() == Opcodes.GETSTATIC &&
                            initial.owner.equals("org/polyfrost/polydium/client/perf/VulkanDynamicState") &&
                            initial.name.equals("NO_SLOTS")) implicitInitializers++;
                }
            }
            // Upstream moved the initializers into an explicit constructor injection.
            if (polls && !method.name.equals("<init>")) return false;
        }
        return implicitInitializers == 2;
    }

    private static boolean overlayAllowed() {
        var loader = FabricLoader.getInstance();
        if (loader.isModLoaded("rrls") || loader.isModLoaded("forcecloseworldloadingscreen")) return false;
        return !disabled(OVERLAY);
    }

    static boolean disabled(String mixin) {
        for (String fragment : System.getProperty("polydium.disable", "").split(",")) {
            if (!fragment.isEmpty() && (mixin.contains(fragment) || fragment.contains(mixin))) return true;
        }
        return false;
    }

    private static boolean registerOverlayCanceller() throws ReflectiveOperationException {
        ClassLoader loader = PolydiumCompat.class.getClassLoader();
        Class<?> api;
        Class<?> registrar;
        try {
            api = Class.forName("com.bawnorton.mixinsquared.api.MixinCanceller", false, loader);
            registrar = Class.forName("com.bawnorton.mixinsquared.canceller.MixinCancellerRegistrar", false, loader);
        } catch (ClassNotFoundException missing) {
            LOGGER.warn("Polydium's MixinSquared API is unavailable; keeping the original reload overlay");
            return false;
        }
        Object canceller = Proxy.newProxyInstance(loader, new Class<?>[]{api}, (proxy, method, args) -> {
            return switch (method.getName()) {
                case "shouldCancel" -> OVERLAY.equals(args[1]);
                case "toString" -> "ModernUI Lumen reload overlay compatibility";
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                default -> throw new UnsupportedOperationException(method.toString());
            };
        });
        registrar.getMethod("register", api).invoke(null, canceller);
        return true;
    }

    private static void enableBackport(ClassNode node, String version) throws ReflectiveOperationException {
        boolean auditedShape = node.fields.stream().anyMatch(f -> f.name.equals("STAND_DOWN") && f.desc.equals("Ljava/util/Map;")) &&
                node.methods.stream().anyMatch(m -> m.name.equals("standsDown") && m.desc.equals("(Ljava/lang/String;)Z"));
        if (!auditedShape) {
            LOGGER.warn("Polydium {} has an unknown compatibility guard; keeping its protection", version);
            return;
        }
        Class<?> plugin = Class.forName(PREFIX + "mixin.PolydiumMixinPlugin", false, PolydiumCompat.class.getClassLoader());
        var field = plugin.getDeclaredField("STAND_DOWN");
        field.setAccessible(true);
        Object raw = field.get(null);
        if (!(raw instanceof Map<?, ?> map)) throw new IllegalStateException("Invalid Polydium STAND_DOWN map");
        Object backend = map.get("VulkanBackendList"), option = map.get("GraphicsApiOption");
        if (!(backend instanceof String[] first) || !(option instanceof String[] second)) {
            LOGGER.warn("Polydium {} has unknown Vulkan guards; keeping its protection", version);
            return;
        }
        if (!contains(first, "modernui") || !contains(second, "modernui")) {
            LOGGER.debug("Polydium {} already has no modernui Vulkan guard", version);
            return;
        }
        // Retain the immutable map and every other conflict, including both text guards.
        for (String[] guards : new String[][]{first, second}) {
            for (int i = 0; i < guards.length; i++) if (guards[i].equals("modernui")) guards[i] = "";
        }
        LOGGER.info("Polydium {}: enabling the Lumen Vulkan bridge", version);
    }

    private static boolean contains(String[] values, String wanted) {
        for (String value : values) if (wanted.equals(value)) return true;
        return false;
    }

    public static boolean shouldReplaceOverlay() {
        return replaceOverlay;
    }

    public static boolean shouldRepairSlots() {
        return repairSlots;
    }

    public static boolean hideReloadOverlay() {
        try {
            if (hideOverlay == null) {
                hideOverlay = Class.forName(PREFIX + "client.PolydiumToggles", false,
                        PolydiumCompat.class.getClassLoader()).getField("hideReloadOverlay");
            }
            return hideOverlay.getBoolean(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not read Polydium hideReloadOverlay toggle", e);
        }
    }

    public static void postApplyOverlay(ClassNode target) {
        String contract = "org/polyfrost/polydium/client/perf/HiddenReloadOverlay";
        try {
            if (replaceOverlay && read(contract.replace('/', '.')) != null && !target.interfaces.contains(contract)) {
                target.interfaces.add(contract);
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Could not inspect Polydium overlay contract", e);
        }
    }
}
