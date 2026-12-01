package com.falsepattern.mcpatcher.builtin;

import com.falsepattern.mcpatcher.CtmConfig;
import net.minecraft.client.resources.AbstractResourcePack;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.util.ResourceLocation;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Hidden default pack, below other mods and player-selected resource packs. */
public final class CtmBuiltinPack extends AbstractResourcePack {
    public static final String NAME = "MCPatcher Built-in CTM";
    public static final ResourceLocation RULE_INDEX = new ResourceLocation("mcpatcher", "default-ctm.txt");
    private static final String PREFIX = "/resourcepacks/mcpatcher_ctm/";
    private static final Set<String> DOMAINS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList("minecraft", "mcpatcher")));
    private static final CtmBuiltinPack INSTANCE = new CtmBuiltinPack();

    private CtmBuiltinPack() { super(new File("mcpatcher_ctm")); }

    public static void sync(List<IResourcePack> packs, IResourcePack vanilla) {
        if (CtmConfig.enabled) {
            if (!packs.contains(INSTANCE)) packs.add(packs.indexOf(vanilla) + 1, INSTANCE);
        } else {
            packs.remove(INSTANCE);
        }
    }

    @Override protected InputStream getInputStreamByName(String name) throws IOException {
        InputStream stream = CtmBuiltinPack.class.getResourceAsStream(PREFIX + name);
        if (stream == null) throw new FileNotFoundException(name);
        return stream;
    }

    @Override protected boolean hasResourceName(String name) { return CtmBuiltinPack.class.getResource(PREFIX + name) != null; }
    @Override public Set<String> getResourceDomains() { return DOMAINS; }
    @Override public String getPackName() { return NAME; }
    @Override public BufferedImage getPackImage() { return null; }
}
