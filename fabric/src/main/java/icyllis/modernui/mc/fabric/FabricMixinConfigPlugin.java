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
        if (mixinClassName.endsWith(".MixinOneConfigModMenuShim")) return OneConfigModMenuCompat.applies();
        if (mixinClassName.endsWith(".MixinPolydiumReloadOverlay") && !PolydiumCompat.shouldReplaceOverlay()) return false;
        if (mixinClassName.endsWith(".MixinPolydiumVulkanSlots") && !PolydiumCompat.shouldRepairSlots()) return false;
        if (mixinClassName.endsWith(".MixinVulkanIndirectSupport") ||
                mixinClassName.endsWith(".MixinVulkanIndirectFeatures") ||
                mixinClassName.endsWith(".MixinVulkanIndirectDraw")) {
            String mc = version("minecraft");
            String vk = version("vulkanmod");
            if (!mc.equals("1.21.10") ||
                    !(vk.equals("0.6.5") || vk.equals("0.6.6"))) return false;
            if (targetClassName.replace('/', '.').equals("net.beryl.render.ShadowMap")) {
                String beryl = version("beryl");
                if (!beryl.equals("0.1.3-alpha+1")) return false;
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
