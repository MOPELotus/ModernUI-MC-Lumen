package icyllis.modernui.mc.mixin;

import icyllis.modernui.mc.RendererBootstrap;
import icyllis.modernui.mc.VulkanIntegration;
import icyllis.modernui.mc.neoforge.UIManagerForge;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Polydium may replace initRenderer without invoking its original TAIL injections. */
@Mixin(Minecraft.class)
public abstract class MixinPolydiumRendererBootstrap {
    @Inject(method = "<init>", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;initRenderer(JIZLcom/mojang/blaze3d/shaders/ShaderSource;Z)V",
            shift = At.Shift.AFTER), require = 1)
    private void modernui$afterPolydiumDevicePublished(CallbackInfo ci) {
        if (VulkanIntegration.isPolydium()) {
            RendererBootstrap.initialize(UIManagerForge::initialize);
        }
    }
}
