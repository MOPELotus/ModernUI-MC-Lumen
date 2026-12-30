package icyllis.modernui.mc.text.mixin;

import icyllis.modernui.graphics.text.FontFamily;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Use Core's normal family and style creation for a resource pack's filtered face. */
@Mixin(value = FontFamily.class, remap = false)
public interface AccessFontFamily {

    @Invoker("createFamily")
    static FontFamily modernui$createFamily(java.awt.Font font, boolean register) {
        throw new AssertionError();
    }
}
