package com.falsepattern.mcpatcher.mixin;

import com.falsepattern.mcpatcher.builtin.CtmBuiltinPack;
import net.minecraft.client.resources.DefaultResourcePack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResourcePack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(Minecraft.class)
public abstract class MinecraftResourcePacksAccessor {
    @Shadow @Final private List<IResourcePack> defaultResourcePacks;
    @Shadow @Final private DefaultResourcePack defaultResourcePack;

    @Inject(method = "refreshResources", at = @At("HEAD"))
    private void mcpatcher$syncCtmPack(CallbackInfo ci) {
        CtmBuiltinPack.sync(defaultResourcePacks, defaultResourcePack);
    }
}
