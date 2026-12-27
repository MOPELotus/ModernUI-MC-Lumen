package icyllis.modernui.mc.test;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.*;

import java.lang.invoke.MethodHandles;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;

/** Run the actual resize hook with descriptor caches left over from a previous swapchain. */
public final class VulkanResizeDescriptorsCheck {
    private static final String MIXIN = "icyllis/modernui/mc/mixin/MixinVulkanResizeDescriptors";
    private static final String ACCESSOR = "icyllis/modernui/mc/mixin/AccessVulkanPipelines";
    private static final String PIPELINE = "net/vulkanmod/vulkan/shader/Pipeline";

    public interface Registry {
        List<SlotCache> pipelines = new ArrayList<>();
        static List<SlotCache> modernui$getRegisteredPipelines() { return pipelines; }
    }

    public static final class SlotCache {
        final int[] resets;
        SlotCache(int frames) { resets = new int[frames]; }
        public void resetDescriptorPool(int frame) { resets[frame]++; }
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) throw new AssertionError("VulkanMod JAR required");
        for (String path : args) {
            try (var jar = new JarFile(path)) {
                var renderer = read(jar, "net/vulkanmod/vulkan/Renderer");
                var pipeline = read(jar, PIPELINE);
                require(renderer.fields.stream().anyMatch(f -> f.name.equals("framesNum") && f.desc.equals("I")));
                require(pipeline.fields.stream().anyMatch(f -> f.name.equals("PIPELINES") &&
                        f.desc.equals("Ljava/util/List;") && (f.access & Opcodes.ACC_STATIC) != 0));
                checkCall(renderer, "recreateSwapChain", "()V", "net/vulkanmod/vulkan/Vulkan", "waitIdle");
                checkCall(pipeline, "resetDescriptorPool", "(I)V", "net/vulkanmod/vulkan/shader/DescriptorSets", "resetIdx");
            }
        }
        var node = new ClassNode();
        try (var in = VulkanResizeDescriptorsCheck.class.getResourceAsStream("/" + MIXIN + ".class")) {
            new ClassReader(in).accept(node, 0);
        }
        node.access &= ~Opcodes.ACC_ABSTRACT;
        var out = new ClassWriter(0);
        node.accept(new ClassRemapper(out, new SimpleRemapper(Map.of(
                MIXIN, Type.getInternalName(VulkanResizeDescriptorsCheck.class) + "Callback",
                ACCESSOR, Type.getInternalName(Registry.class),
                PIPELINE, Type.getInternalName(SlotCache.class),
                "org/spongepowered/asm/mixin/injection/callback/CallbackInfo", "java/lang/Object"))));
        var type = MethodHandles.lookup().defineClass(out.toByteArray());
        var callback = type.getDeclaredMethod("modernui$invalidateResizeDescriptors", Object.class);
        var count = type.getDeclaredField("framesNum");
        callback.setAccessible(true);
        count.setAccessible(true);
        var renderer = type.getConstructor().newInstance();
        for (int frames : new int[]{2, 1, 3}) {
            count.setInt(renderer, frames);
            Registry.pipelines.clear();
            callback.invoke(renderer, new Object[]{null});
            for (int i = 0; i < 4; i++) Registry.pipelines.add(new SlotCache(frames));
            for (int resize = 1; resize <= 3; resize++) {
                callback.invoke(renderer, new Object[]{null});
                for (var pipeline : Registry.pipelines) {
                    for (int resets : pipeline.resets) require(resets == resize);
                }
            }
        }
        System.out.println("PASS VulkanMod descriptor invalidation across all registered pipelines and frame slots");
    }

    private static ClassNode read(JarFile jar, String name) throws Exception {
        try (var in = jar.getInputStream(jar.getJarEntry(name + ".class"))) {
            var node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }

    private static void checkCall(ClassNode node, String name, String desc, String owner, String target) {
        var method = node.methods.stream().filter(m -> m.name.equals(name) && m.desc.equals(desc)).findFirst().orElseThrow();
        for (var instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && call.owner.equals(owner) &&
                    call.name.equals(target) && call.desc.equals("()V")) return;
        }
        throw new AssertionError(node.name + "." + name + " must call " + owner + "." + target);
    }

    private static void require(boolean ok) {
        if (!ok) throw new AssertionError("Unexpected VulkanMod descriptor lifecycle");
    }
}
