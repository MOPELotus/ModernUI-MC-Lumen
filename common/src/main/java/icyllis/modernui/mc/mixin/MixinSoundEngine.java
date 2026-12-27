package icyllis.modernui.mc.mixin;

import icyllis.modernui.mc.BlurHandler;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.function.Consumer;

/** Handles channel shutdown and inactive-window volume on the older sound API. */
@Mixin(SoundEngine.class)
public abstract class MixinSoundEngine {
    @Redirect(method = "stopAll()V",
            slice = @Slice(
                    from = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundEngineExecutor;flush()V"),
                    to = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/ChannelAccess;clear()V")),
            at = @At(value = "INVOKE", target = "Ljava/util/Collection;forEach(Ljava/util/function/Consumer;)V",
                    remap = false), require = 1, allow = 1)
    private void modernui$skipQueuedStops(Collection<?> channels, Consumer<?> enqueueStop) {
        // ChannelAccess.clear calls Channel.destroy, which stops each source before deleting it.
        // A second stop queued after flush() could run on the sound thread after deletion.
    }

    @Inject(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F",
            at = @At("RETURN"), cancellable = true)
    private void modernui$scaleChannelVolume(float volume, SoundSource source,
                                             CallbackInfoReturnable<Float> ci) {
        ci.setReturnValue(ci.getReturnValueF() * BlurHandler.INSTANCE.getChannelVolumeMultiplier());
    }
    @ModifyArg(method = {"updateCategoryVolume(Lnet/minecraft/sounds/SoundSource;F)V", "loadLibrary()V"},
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/audio/Listener;setGain(F)V"),
            index = 0, require = 2, allow = 2)
    private float modernui$scaleGlobalVolume(float gain) {
        return gain * BlurHandler.INSTANCE.getGlobalVolumeMultiplier();
    }
}
