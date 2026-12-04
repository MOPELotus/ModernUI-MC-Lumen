package icyllis.modernui.mc;

import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import icyllis.arc3d.vulkan.VulkanBackendContext;
import icyllis.arc3d.vulkan.VulkanImage;

/** Selects a Vulkan bridge by the active device, never by a mod ID alone. */
public final class VulkanIntegration {
    private VulkanIntegration() {}

    public static boolean isPolydium() {
        return PolydiumVulkanIntegration.isActive();
    }

    public static boolean isSupported() {
        return ModernUIMod.isVulkanModLoaded() || isPolydium();
    }

    public static void closeLayerView(GpuTextureView view) {
        if (isPolydium()) PolydiumVulkanIntegration.closeLayerView(view);
        else view.close();
    }

    public static VulkanBackendContext wrapContext() {
        if (isPolydium()) { return PolydiumVulkanIntegration.wrapContext(); }
        else { return VulkanModIntegration.wrapContext(); }
    }

    public static void configureShaderCaps() {
        if (isPolydium()) { PolydiumVulkanIntegration.configureShaderCaps(); }
        else { VulkanModIntegration.configureShaderCaps(); }
    }

    public static GpuTexture wrapTextureImageFromArc3D(VulkanImage image) {
        if (isPolydium()) { return PolydiumVulkanIntegration.wrapTextureImageFromArc3D(image); }
        else { return VulkanModIntegration.wrapTextureImageFromArc3D(image); }
    }

    public static void syncImageLayoutFromArc3D(GpuTexture texture, VulkanImage image) {
        if (isPolydium()) { PolydiumVulkanIntegration.syncImageLayoutFromArc3D(texture, image); }
        else { VulkanModIntegration.syncImageLayoutFromArc3D(texture, image); }
    }

    public static void syncImageLayoutFromVulkan(GpuTexture texture, VulkanImage image) {
        if (isPolydium()) { PolydiumVulkanIntegration.syncImageLayoutFromVulkan(texture, image); }
        else { VulkanModIntegration.syncImageLayoutFromVulkan(texture, image); }
    }

    public static void releaseWrappedTexture(GpuTexture texture) {
        if (isPolydium()) { PolydiumVulkanIntegration.releaseWrappedTexture(texture); }
        else { VulkanModIntegration.releaseWrappedTexture(texture); }
    }

    public static boolean sameImage(GpuTexture texture, VulkanImage image) {
        if (isPolydium()) { return PolydiumVulkanIntegration.sameImage(texture, image); }
        else { return VulkanModIntegration.sameImage(texture, image); }
    }

    public static void replaceMainImageViewWithSwizzle(GpuTextureView view, short swizzle) {
        if (isPolydium()) { PolydiumVulkanIntegration.replaceMainImageViewWithSwizzle(view, swizzle); }
        else { VulkanModIntegration.replaceMainImageViewWithSwizzle(view, swizzle); }
    }

    public static void addFrameOp(Runnable runnable) {
        if (isPolydium()) { PolydiumVulkanIntegration.addFrameOp(runnable); }
        else { VulkanModIntegration.addFrameOp(runnable); }
    }

    public static void drainFrameOps() {
        if (isPolydium()) { PolydiumVulkanIntegration.drainFrameOps(); }
        else { VulkanModIntegration.drainFrameOps(); }
    }

    public static void closeContext(Thread uiThread) {
        if (isPolydium()) { PolydiumVulkanIntegration.closeContext(uiThread); }
        else { VulkanModIntegration.closeContext(uiThread); }
    }
}
