package icyllis.modernui.mc.mixin;

import org.lwjgl.vulkan.VkPhysicalDeviceFeatures2;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Terrain indirect commands carry a nonzero section offset in firstInstance. */
@Pseudo
@Mixin(targets = "net.vulkanmod.vulkan.device.Device", remap = false)
public abstract class MixinVulkanIndirectSupport {
    @Shadow @Final public VkPhysicalDeviceFeatures2 availableFeatures;
    @Shadow private boolean drawIndirectSupported;

    @Inject(method = "<init>(Lorg/lwjgl/vulkan/VkPhysicalDevice;)V", at = @At("RETURN"), require = 1, allow = 1)
    private void modernui$checkFirstInstance(CallbackInfo ci) {
        if (drawIndirectSupported && !availableFeatures.features().drawIndirectFirstInstance()) {
            drawIndirectSupported = false;
        }
    }
}
