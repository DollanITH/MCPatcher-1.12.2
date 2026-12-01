package com.falsepattern.mcpatcher.ctm.client;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CtmResourcesTest {
    private static final ResourceLocation SOURCE = new ResourceLocation("example:mcpatcher/ctm/glass/rule.properties");

    @Test void resolvesOutputTilesRelativeToTheirRule() {
        assertEquals(new ResourceLocation("example:mcpatcher/ctm/glass/2.png"), CtmResources.tilePath(SOURCE, "2"));
        assertEquals(new ResourceLocation("example:mcpatcher/ctm/other.png"), CtmResources.tilePath(SOURCE, "../other.png"));
        assertEquals(new ResourceLocation("example:mcpatcher/common.png"), CtmResources.tilePath(SOURCE, "~/common"));
        assertEquals(new ResourceLocation("other:textures/blocks/glass.png"), CtmResources.tilePath(SOURCE, "other:textures/blocks/glass"));
        assertThrows(IllegalArgumentException.class, () -> CtmResources.tilePath(SOURCE, "../../../../outside"));
    }

    @Test void resolvesMatchTilesToAtlasNames() {
        assertEquals(new ResourceLocation("minecraft:blocks/glass"), CtmResources.matchPath(SOURCE, "glass.png"));
        assertEquals(new ResourceLocation("other:blocks/glass"), CtmResources.matchPath(SOURCE, "other:textures/blocks/glass.png"));
        assertEquals(new ResourceLocation("example:mcpatcher/ctm/glass/2"), CtmResources.matchPath(SOURCE, "./2.png"));
    }

    @Test void initializesDimensionsBeforeTryingToLoadFrames() throws Exception {
        ResourceLocation png = CtmResources.tilePath(SOURCE, "2");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB), "png", bytes));
        AtomicInteger opens = new AtomicInteger();
        IResourceManager manager = (IResourceManager) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{IResourceManager.class}, (proxy, method, args) -> {
                    assertEquals("getResource", method.getName());
                    assertEquals(png, args[0]);
                    if (opens.incrementAndGet() == 2) throw new IOException("Stop before consulting the running Minecraft client");
                    ByteArrayInputStream stream = new ByteArrayInputStream(bytes.toByteArray());
                    return Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{IResource.class},
                            (resource, operation, arguments) -> {
                                switch (operation.getName()) {
                                    case "getInputStream": return stream;
                                    case "getResourceLocation": return png;
                                    case "getMetadata": return null;
                                    case "close": stream.close(); return null;
                                    default: throw new AssertionError(operation);
                                }
                            });
                });
        Class<?> type = Class.forName(CtmResources.class.getName() + "$PackSprite");
        Constructor<?> constructor = type.getDeclaredConstructor(String.class, ResourceLocation.class);
        constructor.setAccessible(true);
        TextureAtlasSprite sprite = (TextureAtlasSprite) constructor.newInstance("example:mcpatcher/ctm/glass/2", png);
        assertTrue(sprite.hasCustomLoader(manager, png));
        assertTrue(sprite.load(manager, png, ignored -> null));
        assertEquals(2, opens.get());
        assertEquals(16, sprite.getIconWidth());
        assertEquals(16, sprite.getIconHeight());
        assertEquals(0, sprite.getFrameCount());
    }
}
