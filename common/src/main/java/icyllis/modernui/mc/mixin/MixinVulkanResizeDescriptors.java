package icyllis.modernui.mc.mixin;

import net.vulkanmod.vulkan.shader.Pipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.vulkanmod.vulkan.Renderer", remap = false)
public abstract class MixinVulkanResizeDescriptors {
    @Shadow private int framesNum;

    @Inject(method = "recreateSwapChain()V", at = @At("TAIL"), require = 1, allow = 1)
    private void modernui$invalidateResizeDescriptors(CallbackInfo ci) {
        // The renderer resets only recently used pipelines in the current slot.
        // After recreation a recycled VkImageView can compare equal to a retired
        // view in another slot. Invalidate every slot while the device is idle.
        for (Pipeline pipeline : AccessVulkanPipelines.modernui$getRegisteredPipelines()) {
            for (int frame = 0; frame < framesNum; frame++) {
                pipeline.resetDescriptorPool(frame);
            }
        }
    }
}
