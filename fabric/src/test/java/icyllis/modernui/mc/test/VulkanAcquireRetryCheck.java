package icyllis.modernui.mc.test;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.*;

import java.lang.invoke.MethodHandles;
import java.lang.reflect.InvocationTargetException;
import java.util.Map;
import java.util.jar.JarFile;

/** Verify the target method and run the production retry loop with scripted acquire results. */
public final class VulkanAcquireRetryCheck {
    private static final String MIXIN = "icyllis/modernui/mc/mixin/MixinVulkanAcquireRetry";
    private static final int OUT_OF_DATE = -1000001004;

    public interface BeginFrame {
        Object call(Object... args);
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) throw new AssertionError("Missing VulkanMod runtime JAR");
        for (String path : args) verifyTarget(path);
        var node = new ClassNode();
        try (var in = VulkanAcquireRetryCheck.class.getResourceAsStream("/" + MIXIN + ".class")) {
            new ClassReader(in).accept(node, 0);
        }
        node.access &= ~Opcodes.ACC_ABSTRACT;
        var out = new ClassWriter(0);
        node.accept(new ClassRemapper(out, new SimpleRemapper(Map.of(
                MIXIN, Type.getInternalName(VulkanAcquireRetryCheck.class) + "Renderer",
                "com/llamalad7/mixinextras/injector/wrapoperation/Operation", Type.getInternalName(BeginFrame.class),
                "org/spongepowered/asm/mixin/injection/callback/CallbackInfo", "java/lang/Object"))));
        var type = MethodHandles.lookup().defineClass(out.toByteArray());
        var lookup = MethodHandles.privateLookupIn(type, MethodHandles.lookup());
        var check = lookup.findVirtual(type, "modernui$checkImageIndex",
                java.lang.invoke.MethodType.methodType(void.class, Object.class, int.class));
        var retry = type.getDeclaredMethod("modernui$retryFrame", BeginFrame.class);
        retry.setAccessible(true);
        var depth = lookup.findVarHandle(type, "recursion", int.class);
        var recreate = lookup.findStaticVarHandle(type, "swapChainUpdate", boolean.class);
        for (int failures : new int[]{0, 1, 3, 32, 33}) {
            for (int valid : new int[]{0, 1000001003}) {
                var renderer = type.getConstructor().newInstance();
                recreate.set(false);
                int[] counts = new int[3]; // attempts, index reads, closed stack frames
                BeginFrame begin = ignored -> {
                    require((int) depth.get(renderer) == 0);
                    require((boolean) recreate.get() == (counts[0] != 0));
                    recreate.set(false);
                    depth.set(renderer, 1);
                    int result = counts[0]++ < failures ? OUT_OF_DATE : valid;
                    try {
                        check.invoke(renderer, null, result);
                        counts[1]++;
                        require(result == valid);
                        return null;
                    } catch (RuntimeException | Error e) {
                        throw e;
                    } catch (Throwable e) {
                        throw new AssertionError(e);
                    } finally {
                        counts[2]++;
                    }
                };
                try {
                    retry.invoke(renderer, begin);
                    require(failures <= 32 && counts[1] == 1 && (int) depth.get(renderer) == 1);
                } catch (InvocationTargetException e) {
                    require(failures == 33 && e.getCause() instanceof IllegalStateException);
                    require(counts[1] == 0 && (int) depth.get(renderer) == 0);
                }
                require(counts[0] == Math.min(failures + 1, 33) && counts[2] == counts[0]);
            }
        }
        var failure = new IllegalStateException("device lost");
        try {
            retry.invoke(type.getConstructor().newInstance(), (BeginFrame) args0 -> { throw failure; });
            throw new AssertionError("Unexpected retry of a different failure");
        } catch (InvocationTargetException e) {
            require(e.getCause() == failure);
        }
        System.out.println("PASS VulkanMod out-of-date retry, stack cleanup and acquire result handling");
    }

    private static void verifyTarget(String path) throws Exception {
        var node = new ClassNode();
        try (var jar = new JarFile(path);
             var in = jar.getInputStream(jar.getJarEntry("net/vulkanmod/vulkan/Renderer.class"))) {
            new ClassReader(in).accept(node, ClassReader.SKIP_DEBUG);
        }
        require(node.fields.stream().anyMatch(f -> f.name.equals("recursion") && f.desc.equals("I")));
        require(node.fields.stream().anyMatch(f -> f.name.equals("swapChainUpdate") && f.desc.equals("Z")
                && (f.access & Opcodes.ACC_STATIC) != 0));
        var method = node.methods.stream().filter(m -> m.name.equals("beginFrame") && m.desc.equals("()V"))
                .findFirst().orElseThrow();
        int acquire = -1, read = -1;
        for (var insn : method.instructions) {
            if (!(insn instanceof MethodInsnNode call)) continue;
            if (call.name.equals("vkAcquireNextImageKHR")) {
                require(acquire == -1 && call.getNext().getOpcode() == Opcodes.ISTORE);
                acquire = method.instructions.indexOf(call);
            }
            if (call.owner.equals("java/nio/IntBuffer") && call.name.equals("get") && call.desc.equals("(I)I")) {
                require(read == -1 && acquire >= 0);
                read = method.instructions.indexOf(call);
            }
        }
        require(read > acquire && acquire >= 0);
        int index = read;
        require(method.tryCatchBlocks.stream().anyMatch(t -> "java/lang/Throwable".equals(t.type)
                && method.instructions.indexOf(t.start) < index && index < method.instructions.indexOf(t.end)));
    }

    private static void require(boolean ok) {
        if (!ok) throw new AssertionError("Unexpected VulkanMod beginFrame behavior");
    }
}
