package icyllis.modernui.mc.mixin;

import icyllis.modernui.mc.fabric.PolydiumSlotRepair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.mojang.blaze3d.vulkan.VulkanRenderPass", remap = false)
public abstract class MixinPolydiumVulkanSlots {
    @Inject(method = "<init>", at = @At("RETURN"), require = 1, remap = false)
    private void modernui$repairPolydiumSlots(CallbackInfo ci) {
        PolydiumSlotRepair.repair(this);
    }
}
