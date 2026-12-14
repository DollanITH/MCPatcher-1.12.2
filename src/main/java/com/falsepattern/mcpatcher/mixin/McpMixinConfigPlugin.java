/* Right Proper MCPatcher 1.12.2 port. LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import net.minecraftforge.fml.common.Loader;

import java.util.List;
import java.util.Set;

/** Keeps the optional Actinium bridge from becoming a hard dependency. */
public final class McpMixinConfigPlugin implements IMixinConfigPlugin {
    private static final String ACTINIUM_PACK_MIXIN = "com.falsepattern.mcpatcher.mixin.MixinActiniumBuiltinPacks";

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!ACTINIUM_PACK_MIXIN.equals(mixinClassName)) return true;
        // Never probe the mixin target with Class.forName here. This callback may run
        // while ResourcePackRepository is being transformed, and loading Actinium's
        // BuiltinResourcePacks from that transform causes ClassCircularityError.
        return Loader.isModLoaded("actinium");
    }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
