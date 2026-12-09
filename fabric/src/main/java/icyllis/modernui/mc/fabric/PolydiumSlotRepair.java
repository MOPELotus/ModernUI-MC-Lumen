package icyllis.modernui.mc.fabric;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Objects;

/** Repairs the dropped slot initializer in old Polydium's 26.2 render pass mixin. */
public final class PolydiumSlotRepair {
    private static final String POOL = "org.polyfrost.polydium.client.perf.VulkanPassPool";

    private static final ClassValue<Access> ACCESS = new ClassValue<>() {
        @Override
        protected Access computeValue(Class<?> type) {
            try {
                Field uniforms = slotField(type, "polydium$uniformSlots");
                Field textures = slotField(type, "polydium$textureSlots");
                uniforms.setAccessible(true);
                textures.setAccessible(true);
                return new Access(uniforms, textures, initializer(type.getClassLoader()));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Unsupported Polydium slot ABI in " + type.getName(), e);
            }
        }
    };

    private PolydiumSlotRepair() {
    }

    public static void repair(Object renderPass) {
        Objects.requireNonNull(renderPass, "renderPass");
        // Resolve both fields and the pool method before borrowing either array.
        Access access = ACCESS.get(renderPass.getClass());
        try {
            Object uniforms = access.uniforms.get(renderPass);
            Object textures = access.textures.get(renderPass);
            if (uniforms == null) {
                uniforms = Objects.requireNonNull(access.slots.get(), "Polydium returned null uniform slots");
            }
            if (textures == null) {
                textures = Objects.requireNonNull(access.slots.get(), "Polydium returned null texture slots");
            }
            if (access.uniforms.get(renderPass) == null) {
                access.uniforms.set(renderPass, uniforms);
            }
            if (access.textures.get(renderPass) == null) {
                access.textures.set(renderPass, textures);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not repair Polydium slot initialization", e);
        }
    }

    private static Slots initializer(ClassLoader loader) throws ReflectiveOperationException {
        Class<?> pool;
        try {
            pool = Class.forName(POOL, false, loader);
        } catch (ClassNotFoundException absent) {
            // Released 1.4.30 predates the pool: its empty sentinel grows on the first setSlot write.
            Class<?> state = Class.forName("org.polyfrost.polydium.client.perf.VulkanDynamicState", false, loader);
            Field sentinel = state.getDeclaredField("NO_SLOTS");
            if (sentinel.getType() != Object[].class || !Modifier.isStatic(sentinel.getModifiers())) {
                throw new NoSuchFieldException("Expected static Object[] VulkanDynamicState.NO_SLOTS");
            }
            sentinel.setAccessible(true);
            Object[] slots = (Object[]) sentinel.get(null);
            if (slots == null || slots.length != 0) {
                throw new NoSuchFieldException("Expected non-null empty VulkanDynamicState.NO_SLOTS");
            }
            return () -> slots;
        }
        // A present but incompatible pool must not fall back to the older sentinel ABI.
        Method poll = pool.getDeclaredMethod("pollSlots");
        if (!Modifier.isStatic(poll.getModifiers()) || poll.getReturnType() != Object[].class) {
            throw new NoSuchMethodException(POOL + ".pollSlots must be static and return Object[]");
        }
        poll.setAccessible(true);
        return () -> (Object[]) poll.invoke(null);
    }

    private static Field slotField(Class<?> type, String name) throws NoSuchFieldException {
        // Mixin normally retains the exact private @Unique name. A collision may add a prefix.
        for (Class<?> owner = type; owner != null; owner = owner.getSuperclass()) {
            Field field;
            try {
                field = owner.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // Search the superclass before considering renamed fields.
                continue;
            }
            return checkedSlot(field);
        }
        Field candidate = null;
        for (Class<?> owner = type; owner != null; owner = owner.getSuperclass()) {
            for (Field field : owner.getDeclaredFields()) {
                if (field.getName().endsWith("$" + name)) {
                    if (candidate != null) {
                        throw new NoSuchFieldException("Ambiguous renamed Polydium field " + name);
                    }
                    candidate = checkedSlot(field);
                }
            }
        }
        if (candidate == null) {
            throw new NoSuchFieldException(type.getName() + "." + name);
        }
        return candidate;
    }

    private static Field checkedSlot(Field field) throws NoSuchFieldException {
        if (field.getType() != Object[].class || Modifier.isStatic(field.getModifiers())
                || Modifier.isFinal(field.getModifiers())) {
            throw new NoSuchFieldException("Expected mutable Object[] instance field: " + field);
        }
        return field;
    }

    @FunctionalInterface
    private interface Slots {
        Object[] get() throws ReflectiveOperationException;
    }

    private record Access(Field uniforms, Field textures, Slots slots) {
    }
}
