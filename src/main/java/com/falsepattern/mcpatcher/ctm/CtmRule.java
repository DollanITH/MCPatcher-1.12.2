/*
 * Right Proper MCPatcher — Copyright (C) 2025 FalsePattern. All Rights Reserved.
 * Include this copyright and permission notice in all copies or substantial portions.
 * GNU Lesser General Public License, version 3 only; no warranty.
 * https://www.gnu.org/licenses/
 */
package com.falsepattern.mcpatcher.ctm;

import java.util.*;

/** Immutable, Minecraft-independent representation of the supported CTM rule subset. */
public final class CtmRule {
    public final String source, method, connect;
    public final List<String> tiles, matchBlocks, matchTiles;
    public final Set<String> faces;
    public final Set<Integer> metadata;
    public final boolean innerSeams;

    private CtmRule(Properties p, String source) {
        this.source = source;
        for (String key : p.stringPropertyNames()) {
            switch (key) {
                case "method": case "connect": case "tiles": case "matchBlocks":
                case "matchTiles": case "faces": case "metadata": case "innerSeams": break;
                default: throw new IllegalArgumentException("Unsupported property: " + key);
            }
        }
        String requestedMethod = p.getProperty("method", "ctm").trim();
        method = "ctm_compact".equals(requestedMethod) ? "compact" : requestedMethod;
        tiles = Collections.unmodifiableList(expand(p.getProperty("tiles")));
        switch (method) {
            case "ctm": require(tiles.size() >= 47, "ctm requires at least 47 tiles"); break;
            case "compact": require(tiles.size() == 5, "compact requires exactly five tiles"); break;
            case "fixed": case "top": require(tiles.size() == 1, method + " requires one tile"); break;
            case "horizontal": case "vertical": require(tiles.size() == 4, method + " requires four tiles"); break;
            default: throw new IllegalArgumentException("Unsupported method: " + method);
        }
        List<String> blocks = tokens(p.getProperty("matchBlocks"));
        List<String> textures = tokens(p.getProperty("matchTiles"));
        if (blocks.isEmpty() && textures.isEmpty()) {
            String name = source.substring(source.lastIndexOf('/') + 1).replaceFirst("\\.properties$", "");
            if (name.matches("block[0-9]+.*")) blocks.add(name.substring(5).replaceFirst("[^0-9].*$", ""));
            else if (!name.isEmpty()) textures.add(name);
        }
        matchBlocks = Collections.unmodifiableList(blocks);
        matchTiles = Collections.unmodifiableList(textures);
        require(!blocks.isEmpty() || !textures.isEmpty(), "No matchBlocks or matchTiles");
        connect = p.getProperty("connect", blocks.isEmpty() ? "tile" : "block").trim();
        require(Arrays.asList("block", "tile", "material", "sides").contains(connect), "Unsupported connect: " + connect);
        Set<String> parsedFaces = new LinkedHashSet<>();
        for (String face : tokens(p.getProperty("faces", "all"))) {
            switch (face) {
                case "all": parsedFaces.addAll(Arrays.asList("bottom", "top", "north", "south", "west", "east")); break;
                case "sides": parsedFaces.addAll(Arrays.asList("north", "south", "west", "east")); break;
                case "down": parsedFaces.add("bottom"); break;
                case "up": parsedFaces.add("top"); break;
                case "bottom": case "top": case "north": case "south": case "west": case "east":
                    parsedFaces.add(face); break;
                default: throw new IllegalArgumentException("Unsupported face: " + face);
            }
        }
        require(!parsedFaces.isEmpty(), "No faces");
        faces = Collections.unmodifiableSet(parsedFaces);
        Set<Integer> values = new LinkedHashSet<>();
        for (String token : expand(p.getProperty("metadata"))) {
            int value = Integer.parseInt(token);
            require(value >= 0 && value <= 65535, "Metadata out of range: " + value);
            values.add(value);
        }
        metadata = Collections.unmodifiableSet(values);
        String seams = p.getProperty("innerSeams", "false").trim();
        require("true".equalsIgnoreCase(seams) || "false".equalsIgnoreCase(seams), "Invalid innerSeams: " + seams);
        innerSeams = Boolean.parseBoolean(seams);
        require(!innerSeams, "innerSeams=true is unsupported");
    }

    public static CtmRule parse(Properties p, String source) {
        try {
            return new CtmRule(Objects.requireNonNull(p), Objects.requireNonNull(source));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(source + ": " + ex.getMessage(), ex);
        }
    }

    private static List<String> tokens(String value) {
        if (value == null || value.trim().isEmpty()) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(value.trim().split("[\\s,]+")));
    }

    private static List<String> expand(String value) {
        List<String> result = new ArrayList<>();
        for (String token : tokens(value)) {
            if (token.matches("[0-9]+-[0-9]+")) {
                String[] endpoints = token.split("-");
                int start = Integer.parseInt(endpoints[0]), end = Integer.parseInt(endpoints[1]);
                require(end >= start && end - start <= 65535, "Invalid interval: " + token);
                for (long n = start; n <= end; n++) result.add(Long.toString(n));
            } else result.add(token);
        }
        return result;
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }
}
