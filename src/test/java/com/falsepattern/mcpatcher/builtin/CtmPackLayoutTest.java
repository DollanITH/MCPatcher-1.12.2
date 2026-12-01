package com.falsepattern.mcpatcher.builtin;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class CtmPackLayoutTest {
    private static final String PACK = "/resourcepacks/mcpatcher_ctm/";

    @Test
    void builtinRuleIndexAndIndexedRulesArePackagedTogether() throws Exception {
        try (InputStream index = getClass().getResourceAsStream(PACK + "assets/mcpatcher/default-ctm.txt")) {
            assertNotNull(index, "Missing built-in CTM rule index");
            List<String> rules = new BufferedReader(new InputStreamReader(index, StandardCharsets.US_ASCII))
                .lines().distinct().collect(Collectors.toList());
            assertEquals(36, rules.size());
            for (String rule : rules) assertNotNull(getClass().getResource(PACK + rule), rule);
        }
    }
}
