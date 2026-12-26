package icyllis.modernui.mc.fabric;

import icyllis.modernui.mc.MixinConfigPlugin;
import net.fabricmc.loader.api.FabricLoader;

public final class FabricMixinConfigPlugin extends MixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".MixinVulkanIndirectSupport") ||
                mixinClassName.endsWith(".MixinVulkanIndirectFeatures") ||
                mixinClassName.endsWith(".MixinVulkanIndirectDraw")) {
            String mc = version("minecraft");
            String vk = version("vulkanmod");
            if (!mc.equals("1.21.9") ||
                    !(vk.equals("0.6.5") || vk.equals("0.6.6"))) return false;
            if (targetClassName.replace('/', '.').equals("net.beryl.render.ShadowMap")) {
                String beryl = version("beryl");
                if (!beryl.equals("0.1.3-alpha+1")) return false;
            }
        }
        return super.shouldApplyMixin(targetClassName, mixinClassName);
    }

    private static String version(String modId) {
        return FabricLoader.getInstance().getModContainer(modId)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
    }
}
