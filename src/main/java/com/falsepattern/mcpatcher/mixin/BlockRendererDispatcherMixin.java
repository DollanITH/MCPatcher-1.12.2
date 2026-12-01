/* LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher.mixin;

import com.falsepattern.mcpatcher.ctm.client.CtmModel;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(BlockRendererDispatcher.class)
public abstract class BlockRendererDispatcherMixin {
    // Wrap the model when stored, before either vanilla or Actinium consumes it.
    // No invocation selector or renderer-specific dependency is needed.
    @ModifyVariable(method = "renderBlock", at = @At("STORE"), ordinal = 0, require = 1, allow = 1)
    private IBakedModel mcpatcher$wrapModel(IBakedModel model, IBlockState state,
                                           BlockPos pos, IBlockAccess world, BufferBuilder buffer) {
        return CtmModel.wrap(model, world, pos);
    }
}
