package dev.hiddeninvis.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Loads optional compatibility injections only when the target mod is actually present. */
public final class HiddenInvisMixinPlugin implements IMixinConfigPlugin {

    private static final String KINETIC_MIXIN = "dev.hiddeninvis.mixin.compat.KineticRendererMixin";

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (KINETIC_MIXIN.equals(mixinClassName)) {
            return HiddenInvisMixinPlugin.class.getClassLoader().getResource(
                    "com/kinetic/geckolib3/geo/GeoReplacedEntityRenderer.class") != null;
        }
        return true;
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
