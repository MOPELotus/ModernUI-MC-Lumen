package icyllis.modernui.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import icyllis.arc3d.compiler.SPIRVVersion;
import icyllis.arc3d.engine.Swizzle;
import icyllis.arc3d.vulkan.VKUtil;
import icyllis.arc3d.vulkan.VulkanBackendContext;
import icyllis.arc3d.vulkan.VulkanImage;
import icyllis.arc3d.vulkan.VulkanMemoryAllocator;
import icyllis.modernui.core.Core;
import icyllis.modernui.core.VulkanManager;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.*;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/** Optional bridge to Polydium's Mojang-style Vulkan backport, never loaded on other backends. */
public final class PolydiumVulkanIntegration {
    private static final String PREFIX = "org.polyfrost.polydium.vulkan.";
    private static final OwnedGpuRetirements RETIREMENTS = new OwnedGpuRetirements();
    private static final Map<GpuTexture, VulkanImage> LAYERS = new IdentityHashMap<>();
    private static final Unsafe UNSAFE;
    private static boolean shutdownSubmitted;
    private record MethodKey(Class<?> owner, String name, List<Class<?>> parameters) {}
    private record FieldKey(Class<?> owner, String name) {}
    private static final Map<MethodKey, Method> METHODS = new ConcurrentHashMap<>();
    private static final Map<FieldKey, Field> FIELDS = new ConcurrentHashMap<>();
    private static final Map<String, Class<?>> TYPES = new ConcurrentHashMap<>();

    static {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            UNSAFE = (Unsafe) field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private PolydiumVulkanIntegration() {}

    public static boolean isActive() {
        Object gpu;
        try { gpu = RenderSystem.getDevice(); }
        catch (IllegalStateException notInitialized) { return false; }
        if (gpu == null) return false;
        Object backend = get(gpu, "backend");
        return backend != null && backend.getClass().getName().equals(PREFIX + "VulkanDevice");
    }

    private static Class<?> type(String name) {
        return TYPES.computeIfAbsent(name, key -> {
            try { return Class.forName(PREFIX + key, false, PolydiumVulkanIntegration.class.getClassLoader()); }
            catch (ClassNotFoundException e) { throw failure(e); }
        });
    }

    private static Object device() {
        Object backend = get(RenderSystem.getDevice(), "backend");
        if (!backend.getClass().getName().equals(PREFIX + "VulkanDevice")) {
            throw new IllegalStateException("Polydium Vulkan is not the active backend");
        }
        return backend;
    }

    private static IllegalStateException failure(Throwable e) {
        return new IllegalStateException("Unsupported Polydium Vulkan bridge ABI", e);
    }

    private static Object call(Object owner, String method, Class<?>[] args, Object... values) {
        try {
            Class<?> clazz = owner instanceof Class<?> c ? c : owner.getClass();
            Method operation = METHODS.computeIfAbsent(new MethodKey(clazz, method, List.copyOf(Arrays.asList(args))), key -> {
                try { return clazz.getMethod(method, args); }
                catch (NoSuchMethodException e) { throw failure(e); }
            });
            return operation.invoke(owner instanceof Class<?> ? null : owner, values);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException r) throw r;
            if (cause instanceof Error r) throw r;
            throw failure(cause);
        } catch (ReflectiveOperationException e) { throw failure(e); }
    }

    private static Object call(Object owner, String method) { return call(owner, method, new Class<?>[0]); }

    private static Field field(Class<?> clazz, String name) {
        return FIELDS.computeIfAbsent(new FieldKey(clazz, name), key -> findField(clazz, name));
    }

    private static Field findField(Class<?> clazz, String name) {
        for (Class<?> c = clazz; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {}
        }
        throw failure(new NoSuchFieldException(clazz.getName() + "." + name));
    }

    private static Object get(Object owner, String name) {
        try { return field(owner.getClass(), name).get(owner); }
        catch (IllegalAccessException e) { throw failure(e); }
    }

    private static void put(Object owner, String name, Object value) {
        Field f = field(owner.getClass(), name);
        long offset = UNSAFE.objectFieldOffset(f);
        if (f.getType() == long.class) UNSAFE.putLong(owner, offset, (Long) value);
        else if (f.getType() == int.class) UNSAFE.putInt(owner, offset, (Integer) value);
        else if (f.getType() == boolean.class) UNSAFE.putBoolean(owner, offset, (Boolean) value);
        else UNSAFE.putObject(owner, offset, value);
    }

    private static VkDevice vkDevice() { return (VkDevice) call(device(), "vkDevice"); }

    public static VulkanBackendContext wrapContext() {
        RenderSystem.assertOnRenderThread();
        Object d = device();
        validateImageAbi();
        VkDevice vk = vkDevice();
        VkPhysicalDevice physical = vk.getPhysicalDevice();
        int api;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPhysicalDeviceProperties props = VkPhysicalDeviceProperties.calloc(stack);
            VK10.vkGetPhysicalDeviceProperties(physical, props);
            api = Math.min(props.apiVersion(), VK12.VK_API_VERSION_1_2);
        }
        VkPhysicalDeviceFeatures2 features = requiredFeatures();
        VulkanMemoryAllocator allocator;
        try {
            allocator = VulkanMemoryAllocator.make(physical.getInstance(), physical, vk, api, 0);
            if (allocator == null) throw new IllegalStateException("Failed to create Arc3D allocator");
        } catch (RuntimeException | Error e) {
            VulkanManager.freeFeaturesExtensionsStructs(features);
            features.free();
            throw e;
        }
        VulkanManager manager = VulkanManager.get();
        manager.setPhysicalDeviceFeatures2(features);
        manager.setMemoryAllocator(allocator);
        Object queue = call(d, "graphicsQueue");
        VulkanBackendContext result = new VulkanBackendContext();
        result.mInstance = physical.getInstance();
        result.mPhysicalDevice = physical;
        result.mDevice = vk;
        result.mQueue = (VkQueue) call(queue, "vkQueue");
        result.mGraphicsQueueIndex = (Integer) call(queue, "queueFamilyIndex");
        result.mDeviceFeatures2 = features;
        result.mMemoryAllocator = allocator;
        result.mMaxAPIVersion = api;
        return result;
    }

    private static void validateImageAbi() {
        for (String name : new String[]{"device", "vkImage", "vmaAllocation", "closed", "views", "gpuFormat"}) {
            field(type("VulkanGpuTexture"), name);
        }
        for (String name : new String[]{"device", "vkImageView", "closed"}) {
            field(type("VulkanGpuTextureView"), name);
        }
    }

    private static VkPhysicalDeviceFeatures2 requiredFeatures() {
        VkPhysicalDeviceFeatures2 features = VkPhysicalDeviceFeatures2.calloc().sType$Default();
        try {
            // Only the subset Polydium guarantees to enable, not every physical-device capability.
            Object required = type("VulkanBackend").getField("REQUIRED_DEVICE_FEATURES").get(null);
            for (Object feature : (Iterable<?>) required) {
                Object struct = call(feature, "struct");
                long found = (Long) call(struct, "findStructInPNextChain", new Class<?>[]{long.class}, features.address());
                if (found == 0) {
                    int size = (Integer) call(struct, "structSize");
                    int sType = (Integer) call(struct, "sType");
                    long address = MemoryUtil.nmemCallocChecked(1, size);
                    VkPhysicalDeviceFeatures2.nsType(address, sType);
                    VkPhysicalDeviceFeatures2.npNext(address, features.pNext());
                    features.pNext(address);
                }
                if (!(Boolean) call(feature, "set", new Class<?>[]{VkPhysicalDeviceFeatures2.class, boolean.class}, features, true)) {
                    throw new IllegalStateException("Cannot copy Polydium required device feature");
                }
            }
            return features;
        } catch (ReflectiveOperationException e) {
            VulkanManager.freeFeaturesExtensionsStructs(features);
            features.free();
            throw failure(e);
        } catch (RuntimeException | Error e) {
            VulkanManager.freeFeaturesExtensionsStructs(features);
            features.free();
            throw e;
        }
    }

    public static void configureShaderCaps() {
        Core.requireImmediateContext().getCaps().shaderCaps().mSPIRVVersion = SPIRVVersion.SPIRV_1_5;
        ModernUIMod.LOGGER.info(ModernUIMod.MARKER, "Arc3D using Polydium Vulkan (1.2, SPIR-V 1.5)");
    }

    private static Object gpuFormat(TextureFormat format) {
        return call(type("VulkanConst"), "toGpuFormat", new Class<?>[]{TextureFormat.class}, format);
    }

    private static int vkFormat(TextureFormat format) {
        return (Integer) call(type("VulkanConst"), "toVk", new Class<?>[]{type("compat.GpuFormat")}, gpuFormat(format));
    }

    public static GpuTexture wrapTextureImageFromArc3D(VulkanImage image) {
        Core.checkRenderThread();
        var desc = image.getVulkanDesc();
        TextureFormat format = null;
        for (TextureFormat f : TextureFormat.values()) {
            if (vkFormat(f) == desc.mVkFormat) { format = f; break; }
        }
        if (format == null) throw new IllegalArgumentException("Unsupported shared Vulkan image format");
        try {
            GpuTexture texture = (GpuTexture) UNSAFE.allocateInstance(type("VulkanGpuTexture"));
            GpuTexture prototype = new TexturePrototype(GpuTexture.USAGE_TEXTURE_BINDING, image.getLabel(), format,
                    desc.getWidth(), desc.getHeight(), Math.max(1, desc.getLayerCount()),
                    Math.max(1, desc.getMipLevelCount()));
            copyTextureMetadata(prototype, texture);
            put(texture, "device", device());
            put(texture, "vkImage", image.vkImage());
            put(texture, "vmaAllocation", 0L);
            put(texture, "closed", false);
            // No image-owner reference: the bridge releases the views and Arc3D owns the image.
            put(texture, "views", 0);
            put(texture, "gpuFormat", gpuFormat(format));
            LAYERS.put(texture, image);
            return texture;
        } catch (InstantiationException e) { throw failure(e); }
    }

    /** Initialize base metadata through its actual constructor, independent of mapped field names. */
    private static final class TexturePrototype extends GpuTexture {
        private TexturePrototype(int usage, String label, TextureFormat format, int width, int height, int layers, int mips) {
            super(usage, label, format, width, height, layers, mips);
        }
        @Override public void close() {}
        @Override public boolean isClosed() { return false; }
    }

    private static void copyTextureMetadata(GpuTexture from, GpuTexture to) {
        for (Field f : GpuTexture.class.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            long offset = UNSAFE.objectFieldOffset(f);
            if (f.getType() == int.class) UNSAFE.putInt(to, offset, UNSAFE.getInt(from, offset));
            else if (f.getType() == boolean.class) UNSAFE.putBoolean(to, offset, UNSAFE.getBoolean(from, offset));
            else if (f.getType() == long.class) UNSAFE.putLong(to, offset, UNSAFE.getLong(from, offset));
            else if (!f.getType().isPrimitive()) UNSAFE.putObject(to, offset, UNSAFE.getObject(from, offset));
            else throw new IllegalStateException("Unsupported base texture metadata type: " + f.getType());
        }
    }

    public static boolean sameImage(GpuTexture texture, VulkanImage image) {
        return ((Long) call(texture, "vkImage")) == image.vkImage();
    }

    /** Disarm the non-owning wrapper without invoking Polydium's owning VMA destroy. */
    public static void releaseWrappedTexture(GpuTexture texture) {
        Core.checkRenderThread();
        if (!LAYERS.containsKey(texture)) throw new IllegalArgumentException("Not a Lumen image wrapper");
        if ((Integer) get(texture, "views") != 0) throw new IllegalStateException("Shared image still has views");
        put(texture, "closed", true);
        LAYERS.remove(texture);
    }

    public static void closeLayerView(GpuTextureView view) {
        Core.checkRenderThread();
        if (view.isClosed()) return;
        GpuTexture texture = view.texture();
        if (!LAYERS.containsKey(texture)) throw new IllegalArgumentException("Not a Lumen layer view");
        // Do not invoke close(): it schedules destruction outside our retirement ledger.
        Runnable destroy = RETIREMENTS.track(() -> call(view, "destroy"));
        put(view, "closed", true);
        call(texture, "removeViews");
        queue(destroy);
    }

    private static void queue(Runnable callback) {
        Class<?> destroyable = type("Destroyable");
        Object entry = Proxy.newProxyInstance(destroyable.getClassLoader(), new Class<?>[]{destroyable}, (p, m, a) -> {
            return switch (m.getName()) {
                case "destroy" -> { callback.run(); yield null; }
                case "toString" -> "Lumen owned Polydium retirement";
                case "hashCode" -> System.identityHashCode(p);
                case "equals" -> p == a[0];
                default -> throw new UnsupportedOperationException(m.getName());
            };
        });
        call(call(device(), "createCommandEncoder"), "queueForDestroy", new Class<?>[]{destroyable}, entry);
    }

    public static void addFrameOp(Runnable callback) { queue(RETIREMENTS.track(callback)); }

    public static void syncImageLayoutFromArc3D(GpuTexture texture, VulkanImage image) {
        Core.checkRenderThread();
        int old = image.getVulkanMutableState().getImageLayout();
        if (old == VK10.VK_IMAGE_LAYOUT_GENERAL) return;
        Object encoder = call(device(), "createCommandEncoder");
        VkCommandBuffer cmd = (VkCommandBuffer) call(encoder, "allocateAndBeginTransientCommandBuffer");
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var barriers = VkImageMemoryBarrier.calloc(1, stack).sType$Default()
                    .oldLayout(old).newLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                    .srcAccessMask(old == VK10.VK_IMAGE_LAYOUT_UNDEFINED ? 0 : VK10.VK_ACCESS_MEMORY_WRITE_BIT)
                    .dstAccessMask(VK10.VK_ACCESS_SHADER_READ_BIT)
                    .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .image(image.vkImage());
            barriers.subresourceRange().aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                    .baseMipLevel(0).levelCount(texture.getMipLevels())
                    .baseArrayLayer(0).layerCount(texture.getDepthOrLayers());
            VK10.vkCmdPipelineBarrier(cmd, VK10.VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,
                    VK10.VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT, 0, null, null, barriers);
        }
        VKUtil._CHECK_(VK10.vkEndCommandBuffer(cmd));
        call(encoder, "execute", new Class<?>[]{VkCommandBuffer.class}, cmd);
        image.getVulkanMutableState().setImageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL);
    }

    public static void syncImageLayoutFromVulkan(GpuTexture texture, VulkanImage image) {
        image.getVulkanMutableState().setImageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL);
    }

    public static void replaceMainImageViewWithSwizzle(GpuTextureView view, short swizzle) {
        Core.checkRenderThread();
        GpuTexture texture = view.texture();
        long newView;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var info = VkImageViewCreateInfo.calloc(stack).sType$Default()
                    .image((Long) call(texture, "vkImage"))
                    .viewType(VK10.VK_IMAGE_VIEW_TYPE_2D).format(vkFormat(texture.getFormat()));
            info.components().set(VKUtil.toVkComponentSwizzle(Swizzle.getR(swizzle)),
                    VKUtil.toVkComponentSwizzle(Swizzle.getG(swizzle)),
                    VKUtil.toVkComponentSwizzle(Swizzle.getB(swizzle)),
                    VKUtil.toVkComponentSwizzle(Swizzle.getA(swizzle)));
            info.subresourceRange().aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                    .baseMipLevel(view.baseMipLevel()).levelCount(view.mipLevels())
                    .baseArrayLayer(0).layerCount(texture.getDepthOrLayers());
            var pointer = stack.mallocLong(1);
            VKUtil._CHECK_(VK10.vkCreateImageView(vkDevice(), info, null, pointer));
            newView = pointer.get(0);
        }
        VK10.vkDestroyImageView(vkDevice(), (Long) call(view, "vkImageView"), null);
        put(view, "vkImageView", newView);
    }

    public static void drainFrameOps() {
        Core.checkRenderThread();
        if (!shutdownSubmitted) {
            call(call(device(), "createCommandEncoder"), "submit");
            shutdownSubmitted = true;
        }
        RETIREMENTS.close(() -> VKUtil._CHECK_(VK10.vkDeviceWaitIdle(vkDevice())));
        if (!LAYERS.isEmpty()) throw new IllegalStateException("Shared Polydium layers remain alive at shutdown");
    }

    public static void closeContext(Thread thread) {
        VulkanContextLifecycle.close(VulkanManager.get(), thread,
                Core.peekImmediateContext(), Core.peekUiRecordingContext());
    }
}
