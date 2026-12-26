package icyllis.modernui.mc.neoforge;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

import java.lang.invoke.MethodHandles;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;

import static org.objectweb.asm.Opcodes.ACC_ABSTRACT;

/** Run the compiled resize callback with frame slots that retain the previous swapchain's bindings. */
public final class ReforgedResizeDescriptorsCheck {
    private static final String MIXIN = "icyllis/modernui/mc/mixin/MixinReforgedResizeDescriptors";
    private static final String PIPELINE = "net/vulkanmod/vulkan/shader/Pipeline";

    public static final class TestPipeline {
        public static final List<TestPipeline> PIPELINES = new ArrayList<>();
        final int[] resets;

        TestPipeline(int frames) { resets = new int[frames]; }
        public void resetDescriptorPool(int frame) { resets[frame]++; }
    }

    public static void main(String[] args) throws Exception {
        try (var jar = new JarFile(args[0])) {
            var renderer = read(jar, "net/vulkanmod/vulkan/Renderer");
            var pipeline = read(jar, PIPELINE);
            require(renderer.fields.stream().anyMatch(f -> f.name.equals("framesNum") && f.desc.equals("I")));
            require(pipeline.fields.stream().anyMatch(f -> f.name.equals("PIPELINES") && f.desc.equals("Ljava/util/List;")));
            checkCall(renderer, "recreateSwapChain", "()V", "net/vulkanmod/vulkan/Vulkan", "waitIdle");
            checkCall(pipeline, "resetDescriptorPool", "(I)V", PIPELINE + "$DescriptorSets", "resetIdx");
        }

        // Substitute only the native pipeline boundary and the unused Mixin callback parameter.
        var node = new ClassNode();
        try (var in = ReforgedResizeDescriptorsCheck.class.getResourceAsStream("/" + MIXIN + ".class")) {
            new ClassReader(in).accept(node, 0);
        }
        node.access &= ~ACC_ABSTRACT;
        var out = new ClassWriter(0);
        node.accept(new ClassRemapper(out, new SimpleRemapper(Map.of(
                MIXIN, Type.getInternalName(ReforgedResizeDescriptorsCheck.class) + "Callback",
                PIPELINE, Type.getInternalName(TestPipeline.class),
                "org/spongepowered/asm/mixin/injection/callback/CallbackInfo", "java/lang/Object"))));
        var type = MethodHandles.lookup().defineClass(out.toByteArray());
        var callback = type.getDeclaredMethod("modernui$invalidateResizeDescriptors", Object.class);
        var count = type.getDeclaredField("framesNum");
        callback.setAccessible(true);
        count.setAccessible(true);
        var renderer = type.getConstructor().newInstance();
        for (int frames : new int[]{2, 1, 3}) {
            count.setInt(renderer, frames);
            TestPipeline.PIPELINES.clear();
            for (int i = 0; i < 4; i++) TestPipeline.PIPELINES.add(new TestPipeline(frames));
            for (int resize = 1; resize <= 3; resize++) {
                callback.invoke(renderer, new Object[]{null});
                for (var pipeline : TestPipeline.PIPELINES) {
                    for (int resets : pipeline.resets) require(resets == resize);
                }
            }
        }
        System.out.println("PASS Reforged resize descriptor invalidation across all pipelines and frame slots");
    }

    private static ClassNode read(JarFile jar, String name) throws Exception {
        try (var in = jar.getInputStream(jar.getJarEntry(name + ".class"))) {
            var node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }

    private static void checkCall(ClassNode type, String method, String desc, String owner, String target) {
        var body = type.methods.stream().filter(m -> m.name.equals(method) && m.desc.equals(desc)).findFirst().orElseThrow();
        for (var insn : body.instructions) {
            if (insn instanceof MethodInsnNode call && call.owner.equals(owner) && call.name.equals(target)) return;
        }
        throw new AssertionError(method + " no longer calls " + target);
    }

    private static void require(boolean condition) {
        if (!condition) throw new AssertionError("Unexpected Reforged descriptor reset contract");
    }
}
