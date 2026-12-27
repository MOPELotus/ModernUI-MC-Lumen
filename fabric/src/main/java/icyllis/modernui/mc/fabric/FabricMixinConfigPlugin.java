package icyllis.modernui.mc.fabric;

import icyllis.modernui.mc.MixinConfigPlugin;
import net.fabricmc.loader.api.FabricLoader;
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
        if (mixinClassName.endsWith(".MixinPolydiumReloadOverlay") && !PolydiumCompat.shouldReplaceOverlay()) return false;
        if (mixinClassName.endsWith(".MixinPolydiumVulkanSlots") && !PolydiumCompat.shouldRepairSlots()) return false;
        if (mixinClassName.endsWith(".MixinVulkanAcquireRetry")) {
            String vk = version("vulkanmod");
            if (!vk.equals("0.6.7+26.1.2") && !vk.equals("0.6.8+26.1.2")) return false;
        }
        if (mixinClassName.endsWith(".MixinVulkanIndirectSupport") ||
                mixinClassName.endsWith(".MixinVulkanIndirectFeatures") ||
                mixinClassName.endsWith(".MixinVulkanIndirectDraw")) {
            String mc = version("minecraft");
            String vk = version("vulkanmod");
            if (!(mc.equals("26.1") || mc.equals("26.1.1") || mc.equals("26.1.2")) ||
                    !(vk.equals("0.6.6") || vk.equals("0.6.7+26.1.2") || vk.equals("0.6.8+26.1.2"))) return false;
            if (targetClassName.equals("net.beryl.render.ShadowMap")) {
                String beryl = version("beryl");
                if (!beryl.equals("0.2.0-alpha") && !beryl.equals("0.2.1-alpha")) return false;
            }
        }
        return super.shouldApplyMixin(targetClassName, mixinClassName);
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        super.postApply(targetClassName, targetClass, mixinClassName, mixinInfo);
        if (mixinClassName.endsWith(".MixinPolydiumReloadOverlay")) PolydiumCompat.postApplyOverlay(targetClass);
    }

    private static String version(String modId) {
        return FabricLoader.getInstance().getModContainer(modId)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
    }
}
