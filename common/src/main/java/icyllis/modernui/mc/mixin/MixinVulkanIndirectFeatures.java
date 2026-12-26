package icyllis.modernui.mc.mixin;

import org.lwjgl.vulkan.VkPhysicalDeviceFeatures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Enable the firstInstance feature when VulkanMod enables multi-draw on the selected device. */
@Pseudo
@Mixin(targets = "net.vulkanmod.vulkan.device.DeviceManager", remap = false)
public abstract class MixinVulkanIndirectFeatures {
    @ModifyArg(method = "createLogicalDevice()V", index = 0,
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkDeviceCreateInfo;" +
                    "pEnabledFeatures(Lorg/lwjgl/vulkan/VkPhysicalDeviceFeatures;)Lorg/lwjgl/vulkan/VkDeviceCreateInfo;"),
            require = 1, allow = 1)
    private static VkPhysicalDeviceFeatures modernui$enableFirstInstance(VkPhysicalDeviceFeatures enabled) {
        if (enabled.multiDrawIndirect()) enabled.drawIndirectFirstInstance(true);
        return enabled;
    }
}
