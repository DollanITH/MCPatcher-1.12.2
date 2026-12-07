/* Right Proper MCPatcher 1.12.2 port. LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher.mixin;

import com.falsepattern.mcpatcher.compat.ActiniumCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Path;

/** Conditional bridge; the config plugin excludes this mixin when Actinium is absent. */
@Mixin(targets = "com.dhj.actinium.resourcepack.BuiltinResourcePacks", remap = false)
public abstract class MixinActiniumBuiltinPacks {
    @Inject(method = "install", at = @At("HEAD"), cancellable = true, require = 0)
    private static void mcpatcher$keepOwnBuiltinPack(Path directory, CallbackInfo ci) {
        if (ActiniumCompat.shouldDisableBuiltinPacks()) {
            ActiniumCompat.removeBuiltinPacks(directory);
            ci.cancel();
        }
    }
}
