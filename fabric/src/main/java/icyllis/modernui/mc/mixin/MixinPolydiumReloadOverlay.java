package icyllis.modernui.mc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import icyllis.modernui.mc.fabric.PolydiumCompat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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

    @Unique private static final ThreadLocal<Integer> modernui$completionDepth = new ThreadLocal<>();
    @Unique private static final ThreadLocal<Boolean> modernui$drainingReload = new ThreadLocal<>();

    @WrapMethod(method = "render")
    private void modernui$renderHiddenReload(GuiGraphics graphics, int mouseX, int mouseY,
                                            float partialTick, Operation<Void> original) {
        if (!PolydiumCompat.hideReloadOverlay() || !fadeIn ||
                (minecraft.level == null && modernui$screen() == null)) {
            original.call(graphics, mouseX, mouseY, partialTick);
            return;
        }
        // 1.21.1's render(false) world-loading loop skips normal client tasks. A reload
        // started by the completion callback needs those tasks before it can finish.
        if (modernui$completionDepth.get() != null && !Boolean.TRUE.equals(modernui$drainingReload.get()) &&
                !reload.isDone()) {
            modernui$drainingReload.set(true);
            try {
                // Advance one queued task per nested loading frame.
                minecraft.pollTask();
            } finally {
                modernui$drainingReload.remove();
            }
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
            Optional<Throwable> result = failure;
            modernui$runCompletion(() -> onFinish.accept(result));
            Screen screen = modernui$screen();
            if (screen != null) {
                var window = minecraft.getWindow();
                screen.resize(minecraft, window.getGuiScaledWidth(), window.getGuiScaledHeight());
            }
        }
        Screen screen = modernui$screen();
        if (screen != null) {
            screen.renderWithTooltip(graphics, mouseX, mouseY, partialTick);
        }
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target =
            "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V", remap = false), require = 1)
    private void modernui$finishOriginalReload(Consumer<?> consumer, Object result, Operation<Void> original) {
        boolean completing = PolydiumCompat.hideReloadOverlay() && consumer == onFinish;
        if (completing && modernui$ownsOverlay()) {
            fadeOutStart = Util.getMillis();
            modernui$closeOwnedOverlay();
        }
        if (completing) {
            modernui$runCompletion(() -> original.call(consumer, result));
        } else {
            original.call(consumer, result);
        }
    }

    @Unique
    private static void modernui$runCompletion(Runnable callback) {
        Integer previous = modernui$completionDepth.get();
        modernui$completionDepth.set(previous == null ? 1 : previous + 1);
        try {
            callback.run();
        } finally {
            if (previous == null) modernui$completionDepth.remove();
            else modernui$completionDepth.set(previous);
        }
    }

    // The Fabric plugin adds Polydium's optional interface only when that interface exists.
    @Unique
    public boolean polydium$passesInput() {
        return PolydiumCompat.hideReloadOverlay() && fadeIn && fadeOutStart == -1L && minecraft.level != null;
    }

    @Unique
    private Screen modernui$screen() {
        return minecraft.screen;
    }

    @Unique
    private boolean modernui$ownsOverlay() {
        return minecraft.getOverlay() == (Object) this;
    }

    @Unique
    private void modernui$closeOwnedOverlay() {
        if (modernui$ownsOverlay()) {
            minecraft.setOverlay(null);
        }
    }
}
