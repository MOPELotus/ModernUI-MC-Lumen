package icyllis.modernui.mc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import icyllis.modernui.mc.fabric.PolydiumCompat;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;
import java.util.function.Consumer;

/** Replaces only the audited Polydium overlay implementation with unsafe completion ordering. */
@Mixin(LoadingOverlay.class)
public abstract class MixinPolydiumReloadOverlay {
    @Shadow @Final private boolean fadeIn;
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private ReloadInstance reload;
    @Shadow @Final private Consumer<Optional<Throwable>> onFinish;
    @Shadow private long fadeOutStart;

    @WrapMethod(method = "extractRenderState")
    private void modernui$renderHiddenReload(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                            float partialTick, Operation<Void> original) {
        if (!PolydiumCompat.hideReloadOverlay() || !fadeIn ||
                (minecraft.level == null && modernui$screen() == null)) {
            original.call(graphics, mouseX, mouseY, partialTick);
            return;
        }
        if (fadeOutStart != -1L) {
            modernui$closeOwnedOverlay();
        } else if (reload.isDone()) {
            // World entry can reenter rendering while waiting for the overlay to disappear.
            fadeOutStart = Util.getMillis();
            modernui$closeOwnedOverlay();
            Optional<Throwable> failure;
            try {
                reload.checkExceptions();
                failure = Optional.empty();
            } catch (Throwable error) {
                failure = Optional.of(error);
            }
            onFinish.accept(failure);
            Screen screen = modernui$screen();
            if (screen != null) {
                var window = minecraft.getWindow();
                screen.resize(window.getGuiScaledWidth(), window.getGuiScaledHeight());
            }
        }
        Screen screen = modernui$screen();
        if (screen != null) {
            screen.extractRenderStateWithTooltipAndSubtitles(graphics, mouseX, mouseY, partialTick);
        }
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target =
            "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V", remap = false), require = 1)
    private void modernui$finishOriginalReload(Consumer<?> consumer, Object result, Operation<Void> original) {
        if (PolydiumCompat.hideReloadOverlay() && consumer == onFinish && modernui$ownsOverlay()) {
            fadeOutStart = Util.getMillis();
            modernui$closeOwnedOverlay();
        }
        original.call(consumer, result);
    }

    // The Fabric plugin adds Polydium's optional interface only when that interface exists.
    @Unique
    public boolean polydium$passesInput() {
        return PolydiumCompat.hideReloadOverlay() && fadeIn && fadeOutStart == -1L && minecraft.level != null;
    }

    @Unique
    private Screen modernui$screen() {
        return minecraft.gui.screen();
    }

    @Unique
    private boolean modernui$ownsOverlay() {
        return minecraft.gui.overlay() == (Object) this;
    }

    @Unique
    private void modernui$closeOwnedOverlay() {
        if (modernui$ownsOverlay()) {
            minecraft.gui.setOverlay(null);
        }
    }
}
