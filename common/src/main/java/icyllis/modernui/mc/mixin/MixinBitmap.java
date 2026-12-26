package icyllis.modernui.mc.mixin;

import icyllis.modernui.graphics.Bitmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Core 3.13.0 checks the destination first, but passes the source coordinates to it. */
@Mixin(value = Bitmap.class, remap = false)
public abstract class MixinBitmap {
    @Inject(method = "checkOutOfBounds(IIII)V", at = @At("HEAD"), require = 1, allow = 1)
    private void modernui$checkRectangleSum(int x, int y, int width, int height, CallbackInfo ci) {
        // Core compares the right and bottom edges using signed int addition.
        if ((long) x + width > Integer.MAX_VALUE || (long) y + height > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Bitmap rectangle exceeds the integer coordinate range");
        }
    }

    @ModifyArgs(method = "setPixels(Licyllis/modernui/graphics/Bitmap;IIIIII)V",
            at = @At(value = "INVOKE", target = "Licyllis/modernui/graphics/Bitmap;checkOutOfBounds(IIII)V",
                    ordinal = 0), require = 1, allow = 1)
    private void modernui$checkDestination(Args args, Bitmap src, int srcX, int srcY,
                                          int dstX, int dstY, int width, int height) {
        args.set(0, dstX);
        args.set(1, dstY);
    }

    @ModifyArgs(method = "setPixels(Licyllis/modernui/graphics/Bitmap;IIIIII)V",
            at = @At(value = "INVOKE", target = "Licyllis/modernui/graphics/Bitmap;checkOutOfBounds(IIII)V",
                    ordinal = 1), require = 1, allow = 1)
    private void modernui$checkSource(Args args, Bitmap src, int srcX, int srcY,
                                     int dstX, int dstY, int width, int height) {
        args.set(0, srcX);
        args.set(1, srcY);
    }
}
