/* Right Proper MCPatcher 1.12.2 port. LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Keeps the optional Actinium bridge from becoming a hard dependency. */
public final class McpMixinConfigPlugin implements IMixinConfigPlugin {
    private static final String ACTINIUM_PACK_MIXIN = "com.falsepattern.mcpatcher.mixin.MixinActiniumBuiltinPacks";
    private static final String ACTINIUM_PACK_CLASS = "com/dhj/actinium/resourcepack/BuiltinResourcePacks.class";

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!ACTINIUM_PACK_MIXIN.equals(mixinClassName)) return true;
        // This callback runs before Forge has initialized Loader.namedMods, so Forge's
        // mod lookup APIs are unsafe here. A resource lookup checks presence without
        // defining or transforming the target class, avoiding the earlier circular load.
        ClassLoader loader = McpMixinConfigPlugin.class.getClassLoader();
        return loader != null && loader.getResource(ACTINIUM_PACK_CLASS) != null;
    }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
