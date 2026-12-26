package icyllis.modernui.mc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.vulkanmod.vulkan.device.DeviceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Use the direct paths for terrain and Beryl shadows when the selected GPU lacks indirect support. */
@Pseudo
@Mixin(targets = {"net.vulkanmod.render.chunk.WorldRenderer", "net.beryl.render.ShadowMap"}, remap = false)
public abstract class MixinVulkanIndirectDraw {
    @ModifyExpressionValue(method = {"renderSectionLayer", "renderOpaqueLayer"},
            at = @At(value = "FIELD", target = "Lnet/vulkanmod/config/Config;indirectDraw:Z"), require = 1, allow = 1)
    private boolean modernui$useIndirectDraw(boolean configured) {
        return configured && DeviceManager.device.isDrawIndirectSupported();
    }
}
