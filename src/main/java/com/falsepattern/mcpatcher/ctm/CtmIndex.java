/*
 * Right Proper MCPatcher
 * Copyright (C) 2025 FalsePattern. All Rights Reserved.
 * Include this copyright and permission notice in all copies or substantial portions.
 * GNU Lesser General Public License, version 3 only; no warranty.
 * https://www.gnu.org/licenses/
 */
package com.falsepattern.mcpatcher.ctm;

public final class CtmIndex {
    private static final int[] BASE = {0,3,1,2,12,15,13,14,36,39,37,38,24,27,25,26};
    private static final int[] FULL = {26,32,33,11,44,10,35,20,45,34,23,8,22,21,9,46};
    private static final int[] DOWN = {14,29,31,7}, RIGHT = {25,30,28,6},
            LEFT = {27,43,41,19}, UP = {38,40,42,18};
    private CtmIndex() {}

    /** Connected bits: left, right, down, up, left/down, right/down, left/up, right/up. */
    public static int index(int mask) {
        int base = BASE[mask & 15];
        int missing = ~mask >>> 4;
        int a = (missing >>> 1) & 1, b = missing & 1;
        int c = (missing >>> 3) & 1, d = (missing >>> 2) & 1;
        switch (base) {
            case 13: return a == 0 ? 13 : 4;
            case 15: return b == 0 ? 15 : 5;
            case 37: return c == 0 ? 37 : 16;
            case 39: return d == 0 ? 39 : 17;
            case 14: return DOWN[a | (b << 1)];
            case 25: return RIGHT[a | (c << 1)];
            case 27: return LEFT[d | (b << 1)];
            case 38: return UP[d | (c << 1)];
            case 26: return FULL[a | (b << 1) | (c << 2) | (d << 3)];
            default: return base;
        }
    }
}
