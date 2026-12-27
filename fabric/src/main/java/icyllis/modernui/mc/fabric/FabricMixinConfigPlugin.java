package icyllis.modernui.mc.fabric;

import icyllis.modernui.mc.MixinConfigPlugin;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Keep backend ownership repairs limited to the audited legacy VulkanMod release. */
public final class FabricMixinConfigPlugin extends MixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
        PolydiumCompat.install();
        super.onLoad(mixinPackage);
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        super.postApply(targetClassName, targetClass, mixinClassName, mixinInfo);
        if (mixinClassName.endsWith(".MixinPolydiumReloadOverlay")) PolydiumCompat.postApplyOverlay(targetClass);
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".MixinPolydiumReloadOverlay") && !PolydiumCompat.shouldReplaceOverlay()) return false;
        if (mixinClassName.endsWith(".MixinPolydiumVulkanSlots") && !PolydiumCompat.shouldRepairSlots()) return false;
        if (mixinClassName.endsWith(".MixinVulkanIndirectSupport") ||
                mixinClassName.endsWith(".MixinVulkanIndirectFeatures") ||
                mixinClassName.endsWith(".MixinVulkanIndirectDraw") ||
                mixinClassName.endsWith(".MixinFabricVulkanShutdown") ||
                mixinClassName.endsWith(".AccessVulkanPipelines") ||
                mixinClassName.endsWith(".MixinVulkanResizeDescriptors") ||
                mixinClassName.endsWith(".MixinVulkanAcquireRetry") ||
                mixinClassName.endsWith(".MixinVulkanRenderer") ||
                mixinClassName.endsWith(".MixinLegacyVulkanScreenshot") ||
                mixinClassName.endsWith(".MixinLegacyVulkanScreenshotRenderer") ||
                mixinClassName.endsWith(".AccessFabricVulkanLevelRenderer")) {
            var loader = FabricLoader.getInstance();
            if (targetClassName.replace('/', '.').equals("net.beryl.render.ShadowMap") &&
                    !loader.getModContainer("beryl").map(mod ->
                            mod.getMetadata().getVersion().getFriendlyString().equals("0.2.0-alpha")).orElse(false)) {
                return false;
            }
            if (!loader.getModContainer("minecraft").map(mod ->
                    switch (mod.getMetadata().getVersion().getFriendlyString()) {
                        case "1.21", "1.21.1" -> true;
                        default -> false;
                    }).orElse(false) ||
                    !loader.getModContainer("vulkanmod").map(mod ->
                    mod.getMetadata().getVersion().getFriendlyString().equals("0.6.7+1.21.1")).orElse(false)) {
                return false;
            }
        }
        return super.shouldApplyMixin(targetClassName, mixinClassName);
    }
}
