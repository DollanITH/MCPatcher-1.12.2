/* LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher.mixin;

import com.falsepattern.mcpatcher.overlay.TextureOverlay;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.texture.ITextureMapPopulator;

@Mixin(value = TextureMap.class, priority = 900)
public abstract class TextureMapMixin {
    @Inject(method = "loadSprites", at = @At("HEAD"))
    private void mcpatcher$reset(IResourceManager manager, ITextureMapPopulator populator, CallbackInfo ci) {
        TextureOverlay.clear((TextureMap) (Object) this);
    }

    // In 1.12.2 TextureStitchEvent.Pre is fired by loadSprites BEFORE loadTextureAtlas.
    @ModifyVariable(method = "loadTextureAtlas", at = @At("HEAD"), argsOnly = true)
    private IResourceManager mcpatcher$overlay(IResourceManager backing) {
        return TextureOverlay.apply((TextureMap) (Object) this, backing);
    }
}
