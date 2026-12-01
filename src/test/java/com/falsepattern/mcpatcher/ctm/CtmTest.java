package com.falsepattern.mcpatcher.ctm;

import java.util.HashSet;
import java.util.Properties;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class CtmTest {
    @Test public void visitsAll47TilesAndIgnoresIrrelevantCorners() {
        Set<Integer> indices = new HashSet<>();
        int[] edges = {5, 6, 9, 10};
        for (int mask = 0; mask < 256; mask++) {
            int normalized = mask;
            for (int i = 0; i < edges.length; i++) {
                if ((mask & edges[i]) != edges[i]) normalized &= ~(16 << i);
            }
            int index = CtmIndex.index(mask);
            assertTrue(index >= 0 && index < 47);
            assertEquals(index, CtmIndex.index(normalized));
            indices.add(index);
        }
        assertEquals(47, indices.size());
        assertEquals(26, CtmIndex.index(255));
        assertEquals(46, CtmIndex.index(15));
        assertEquals(4, CtmIndex.index(6));
        assertEquals(13, CtmIndex.index(38));
    }

    @Test public void parsesRangesAndDefaults() {
        Properties p = new Properties();
        p.setProperty("tiles", "0-11 16-27,32-43 48-58");
        p.setProperty("matchBlocks", "minecraft:glass");
        p.setProperty("faces", "sides top");
        p.setProperty("metadata", "0,2-4");
        CtmRule rule = CtmRule.parse(p, "glass.properties");
        assertEquals("ctm", rule.method);
        assertEquals("block", rule.connect);
        assertEquals(47, rule.tiles.size());
        assertEquals("58", rule.tiles.get(46));
        assertTrue(rule.faces.contains("north"));
        assertFalse(rule.faces.contains("bottom"));
        assertTrue(rule.metadata.contains(3));
        assertFalse(rule.metadata.contains(1));
    }

    @Test
    public void rejectsUnsupportedMethods() {
        Properties p = new Properties();
        p.setProperty("method", "repeat");
        p.setProperty("tiles", "0-4");
        assertThrows(IllegalArgumentException.class, () -> CtmRule.parse(p, "glass.properties"));
    }
}
