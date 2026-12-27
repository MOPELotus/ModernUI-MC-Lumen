package icyllis.modernui.mc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import icyllis.modernui.mc.fabric.OneConfigModMenuCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.io.IOException;
import java.io.InputStream;

@Pseudo
@Mixin(targets = "org.polyfrost.oneconfig.internal.compat.ModMenuShimLoader", remap = false)
public abstract class MixinOneConfigModMenuShim {
    // Adapt the embedded API during OneConfig's own extraction. The installed
    // OneConfig and Mod Menu JARs are never modified.
    @ModifyExpressionValue(method = "extractShimJar()Ljava/nio/file/Path;", at = @At(value = "INVOKE",
            target = "Ljava/lang/ClassLoader;getResourceAsStream(Ljava/lang/String;)Ljava/io/InputStream;"),
            require = 1, allow = 1)
    private static InputStream modernui$mapModMenuShim(InputStream resource) throws IOException {
        return OneConfigModMenuCompat.adapt(resource);
    }
}
