package com.falsepattern.mcpatcher.ctm;

import org.junit.jupiter.api.Test;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class CompactCtmDecoderTest {
    @Test void composesAll47DistinctTiles() {
        BufferedImage[] inputs = new BufferedImage[5];
        for (int i = 0; i < inputs.length; i++) {
            inputs[i] = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
            for (int q = 0; q < 4; q++) inputs[i].setRGB(q & 1, q >> 1, 0x80330000 | (1 + i * 4 + q));
        }
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < CompactCtmDecoder.TILE_COUNT; i++) {
            BufferedImage tile = CompactCtmDecoder.compose(inputs, i);
            StringBuilder key = new StringBuilder();
            for (int q = 0; q < 4; q++) {
                int pixel = tile.getRGB(q & 1, q >> 1);
                assertEquals(0x80, pixel >>> 24);
                key.append((char) ('a' + (pixel & 255) - 1));
            }
            assertTrue(seen.add(key.toString()));
            if (i == 0) assertEquals("abcd", key.toString());
            if (i == 1) assertEquals("ancp", key.toString());
            if (i == 46) assertEquals("qrst", key.toString());
        }
        assertEquals(47, seen.size());
    }

    @Test void parsesCompactAliasesAndPaneConnection() {
        Properties p = new Properties();
        p.setProperty("matchBlocks", "glass_pane");
        p.setProperty("matchTiles", "blocks/glass");
        p.setProperty("connect", "sides");
        p.setProperty("tiles", "0-4");
        for (String method : new String[]{"compact", "ctm_compact"}) {
            p.setProperty("method", method);
            CtmRule rule = CtmRule.parse(p, "glasspane.properties");
            assertEquals("compact", rule.method);
            assertEquals("sides", rule.connect);
            assertEquals(5, rule.tiles.size());
        }
        p.setProperty("tiles", "0-5");
        assertThrows(IllegalArgumentException.class, () -> CtmRule.parse(p, "glasspane.properties"));
    }
}
