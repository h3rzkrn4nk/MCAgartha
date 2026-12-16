package dev.agartha.mixin.compat;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class C2meOpenClMixinPlugin implements IMixinConfigPlugin {
    private static final String MOD_ID = "c2me_opts_accel_opencl";
    private static final String SUPPORTED_VERSION = "0.4.0-alpha.0.103+26.1.2";
    private boolean enabled;

    @Override public void onLoad(String mixinPackage) {
        if (!Boolean.getBoolean("agartha.terrain.opencl")) return;
        var file = FMLLoader.getCurrent().getLoadingModList().getModFileById(MOD_ID);
        enabled = file != null && file.getMods().stream().anyMatch(mod ->
                MOD_ID.equals(mod.getModId()) && SUPPORTED_VERSION.equals(mod.getVersion().toString()));
        if (!enabled) {
            LogUtils.getLogger().warn("Agartha OpenCL terrain requires C2ME OpenCL {}", SUPPORTED_VERSION);
        }
    }

    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return enabled; }
    @Override public String getRefMapperConfig() { return null; }
    @Override public List<String> getMixins() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
