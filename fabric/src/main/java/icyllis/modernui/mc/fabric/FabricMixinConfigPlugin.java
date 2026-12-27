package icyllis.modernui.mc.fabric;

import icyllis.modernui.mc.MixinConfigPlugin;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class FabricMixinConfigPlugin extends MixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
        PolydiumCompat.install();
        super.onLoad(mixinPackage);
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".MixinOneConfigModMenuShim")) return OneConfigModMenuCompat.applies();
        if (mixinClassName.endsWith(".MixinPolydiumReloadOverlay") && !PolydiumCompat.shouldReplaceOverlay()) return false;
        if (mixinClassName.endsWith(".MixinPolydiumVulkanSlots") && !PolydiumCompat.shouldRepairSlots()) return false;
        return super.shouldApplyMixin(targetClassName, mixinClassName);
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        super.postApply(targetClassName, targetClass, mixinClassName, mixinInfo);
        if (mixinClassName.endsWith(".MixinPolydiumReloadOverlay")) PolydiumCompat.postApplyOverlay(targetClass);
    }
}
