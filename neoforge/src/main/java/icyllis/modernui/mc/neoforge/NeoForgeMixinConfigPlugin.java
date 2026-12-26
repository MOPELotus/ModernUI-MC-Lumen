package icyllis.modernui.mc.neoforge;

import icyllis.modernui.mc.MixinConfigPlugin;
import net.neoforged.fml.loading.FMLLoader;

/** Keep renderer entry repairs limited to the audited Reforged renderer ABI. */
public final class NeoForgeMixinConfigPlugin extends MixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".MixinVulkanIndirectSupport") ||
                mixinClassName.endsWith(".MixinVulkanIndirectFeatures")) {
            var mods = FMLLoader.getCurrent().getLoadingModList().getMods();
            if (mods.stream().noneMatch(mod -> mod.getModId().equals("minecraft") &&
                    mod.getVersion().toString().equals("1.21.11")) ||
                    mods.stream().noneMatch(mod -> mod.getModId().equals("vulkanmod") &&
                            mod.getVersion().toString().equals("0.3.0-ALPHA+1.21.11"))) {
                return false;
            }
        }
        return super.shouldApplyMixin(targetClassName, mixinClassName);
    }
}
