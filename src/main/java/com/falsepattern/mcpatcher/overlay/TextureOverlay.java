/* LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher.overlay;

import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Per-atlas, one-reload resource generators. Register during TextureStitchEvent.Pre. */
public final class TextureOverlay {
    private static final Map<TextureMap, Map<ResourceLocation, ResourceGenerator>> PENDING = new IdentityHashMap<>();
    private TextureOverlay() {}

    public static synchronized void register(TextureMap atlas, ResourceLocation location, ResourceGenerator generator) {
        PENDING.computeIfAbsent(atlas, ignored -> new LinkedHashMap<>()).put(location, generator);
    }

    /** Consume atomically so an earlier reload cannot leak generators into a later reload. */
    public static synchronized IResourceManager apply(TextureMap atlas, IResourceManager backing) {
        Map<ResourceLocation, ResourceGenerator> generators = PENDING.remove(atlas);
        return generators == null || generators.isEmpty() ? backing : new OverlayResourceManager(backing, generators);
    }

    public static synchronized void clear(TextureMap atlas) { PENDING.remove(atlas); }
}
