package com.falsepattern.mcpatcher.ctm.client;

import com.falsepattern.mcpatcher.ctm.CtmRule;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class CtmModelTest {
    private static final VertexFormat FORMAT = DefaultVertexFormats.BLOCK;

    @Test void remapsOnlyBaseUvAndPreservesQuadProperties() throws Exception {
        TextureAtlasSprite from = new Sprite("test:from", 0, 0);
        TextureAtlasSprite to = new Sprite("test:to", 32, 48);
        BakedQuad quad = quad(from, true);
        Method remap = CtmModel.class.getDeclaredMethod("remap", BakedQuad.class, TextureAtlasSprite.class, TextureAtlasSprite.class);
        remap.setAccessible(true);
        BakedQuad result = (BakedQuad) remap.invoke(null, quad, from, to);
        int[] expected = quad(to, true).getVertexData();
        int stride = FORMAT.getIntegerSize();
        int uv = FORMAT.getUvOffsetById(0) / Integer.BYTES;
        int[] input = quad.getVertexData();
        int[] actual = result.getVertexData();
        for (int i = 0; i < actual.length; i++) {
            int field = i % stride;
            if (field == uv || field == uv + 1) {
                assertEquals(Float.intBitsToFloat(expected[i]), Float.intBitsToFloat(actual[i]), 0.000001f);
            } else assertEquals(input[i], actual[i]);
        }
        assertArrayEquals(quad(from, true).getVertexData(), input);
        assertSame(to, result.getSprite());
        assertSame(FORMAT, result.getFormat());
        assertEquals(EnumFacing.SOUTH, result.getFace());
        assertEquals(7, result.getTintIndex());
        assertFalse(result.shouldApplyDiffuseLighting());
    }

    @Test void recognizesFullFaceAndRejectsPartialFace() throws Exception {
        Method fullFace = CtmModel.class.getDeclaredMethod("fullFace", BakedQuad.class, EnumFacing.class);
        fullFace.setAccessible(true);
        TextureAtlasSprite sprite = new Sprite("test:face", 0, 0);
        assertEquals(true, fullFace.invoke(null, quad(sprite, true), EnumFacing.SOUTH));
        assertEquals(false, fullFace.invoke(null, quad(sprite, false), EnumFacing.SOUTH));
    }

    @Test void rejectsUnsupportedOrInvalidRules() {
        assertRejected("method", "overlay", "Unsupported method");
        assertRejected("unknown", "true", "Unsupported property");
        assertRejected("metadata", "65536", "Metadata out of range");
        assertRejected("metadata", "4-2", "Invalid interval");
        assertRejected("faces", "north unknown", "Unsupported face");
    }

    private static void assertRejected(String key, String value, String message) {
        Properties props = new Properties();
        props.setProperty("method", "fixed");
        props.setProperty("tiles", "0");
        props.setProperty("matchTiles", "test:block");
        props.setProperty(key, value);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> CtmRule.parse(props, "invalid.properties"));
        assertTrue(error.getMessage().contains("invalid.properties"));
        assertTrue(error.getMessage().contains(message));
    }

    private static BakedQuad quad(TextureAtlasSprite sprite, boolean full) {
        int stride = FORMAT.getIntegerSize();
        int uv = FORMAT.getUvOffsetById(0) / Integer.BYTES;
        int[] data = new int[stride * 4];
        for (int v = 0; v < 4; v++) {
            int i = v * stride;
            for (int j = 0; j < stride; j++) data[i + j] = 100 * v + j;
            data[i] = Float.floatToRawIntBits((v & 1) * (full ? 1f : .5f));
            data[i + 1] = Float.floatToRawIntBits((v >>> 1));
            data[i + 2] = Float.floatToRawIntBits(1);
            data[i + uv] = Float.floatToRawIntBits(sprite.getInterpolatedU(4 + 8 * (v & 1)));
            data[i + uv + 1] = Float.floatToRawIntBits(sprite.getInterpolatedV(2 + 12 * (v >>> 1)));
        }
        return new BakedQuad(data, 7, EnumFacing.SOUTH, sprite, false, FORMAT);
    }

    private static final class Sprite extends TextureAtlasSprite {
        Sprite(String name, int x, int y) {
            super(name);
            setIconWidth(16);
            setIconHeight(16);
            initSprite(128, 128, x, y, false);
        }
    }
}
