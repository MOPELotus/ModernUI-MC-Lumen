package icyllis.modernui.mc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import icyllis.modernui.mc.fabric.OutdatedSwapChainException;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static org.lwjgl.vulkan.KHRSwapchain.VK_ERROR_OUT_OF_DATE_KHR;

/** VulkanMod 0.6.7 and 0.6.8 schedule recreation but still read an unsuccessful acquire. */
@Pseudo
@Mixin(targets = "net.vulkanmod.vulkan.Renderer", remap = false)
public abstract class MixinVulkanAcquireRetry {
    @Shadow int recursion;
    @Shadow private static boolean swapChainUpdate;

    @Inject(method = "beginFrame()V", at = @At(value = "INVOKE",
            target = "Ljava/nio/IntBuffer;get(I)I"), require = 1, allow = 1)
    private void modernui$checkImageIndex(CallbackInfo ci, @Local(ordinal = 0) int result) {
        // SUBOPTIMAL still supplies an image and signals the semaphore. OUT_OF_DATE
        // supplies neither. Unwind through the renderer's MemoryStack.close().
        if (result == VK_ERROR_OUT_OF_DATE_KHR) throw new OutdatedSwapChainException();
    }

    @WrapMethod(method = "beginFrame()V", require = 1, allow = 1)
    private void modernui$retryFrame(Operation<Void> original) {
        for (int retries = 0; ; retries++) {
            try {
                original.call();
                return;
            } catch (OutdatedSwapChainException e) {
                // No render pass began. Undo beginFrame's increment so the next
                // attempt takes the normal top-level recreation path.
                recursion--;
                swapChainUpdate = true;
                if (recursion != 0 || retries >= 32 || e.getSuppressed().length != 0) {
                    throw new IllegalStateException("Unable to acquire a current Vulkan swapchain image", e);
                }
            }
        }
    }
}
