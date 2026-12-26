package icyllis.modernui.mc.mixin;

import net.vulkanmod.vulkan.shader.Pipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Invalidate sampled image descriptors when Reforged replaces the swapchain. */
@Pseudo
@Mixin(targets = "net.vulkanmod.vulkan.Renderer", remap = false)
public abstract class MixinReforgedResizeDescriptors {
    @Shadow private int framesNum;

    @Inject(method = "recreateSwapChain()V", at = @At("TAIL"), require = 1, allow = 1)
    private void modernui$invalidateResizeDescriptors(CallbackInfo ci) {
        // preInitFrame can clear usedPipelines for the old frame before recreation
        // switches to slot zero. A recycled VkImageView handle then looks unchanged
        // even though the cached descriptor still references the retired image.
        // The device is idle here. Force the next bind in each slot to rewrite it.
        for (Pipeline pipeline : Pipeline.PIPELINES) {
            for (int frame = 0; frame < framesNum; frame++) {
                pipeline.resetDescriptorPool(frame);
            }
        }
    }
}
