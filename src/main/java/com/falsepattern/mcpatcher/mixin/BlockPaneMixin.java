/* LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher.mixin;

import com.falsepattern.mcpatcher.CtmConfig;
import net.minecraft.block.BlockPane;
import net.minecraft.block.material.Material;
import net.minecraft.util.BlockRenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enables alpha blending for regular glass pane textures supplied by resource packs. */
@Mixin(BlockPane.class)
public abstract class BlockPaneMixin {
    @Inject(method = "getRenderLayer", at = @At("HEAD"), cancellable = true)
    private void mcpatcher$betterGlass(CallbackInfoReturnable<BlockRenderLayer> callback) {
        BlockPane pane = (BlockPane) (Object) this;
        if (CtmConfig.betterGlass && pane.getDefaultState().getMaterial() == Material.GLASS)
            callback.setReturnValue(BlockRenderLayer.TRANSLUCENT);
    }
}
