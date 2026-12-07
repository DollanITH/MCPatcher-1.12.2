/* LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher.mixin;

import com.falsepattern.mcpatcher.CtmConfig;
import net.minecraft.block.BlockBeacon;
import net.minecraft.util.BlockRenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enables alpha blending for beacon glass textures supplied by resource packs. */
@Mixin(BlockBeacon.class)
public abstract class BlockBeaconMixin {
    @Inject(method = "getRenderLayer", at = @At("HEAD"), cancellable = true)
    private void mcpatcher$betterGlass(CallbackInfoReturnable<BlockRenderLayer> callback) {
        if (CtmConfig.betterGlass) callback.setReturnValue(BlockRenderLayer.TRANSLUCENT);
    }
}
