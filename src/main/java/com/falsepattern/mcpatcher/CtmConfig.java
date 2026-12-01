/* Right Proper MCPatcher 1.12.2 port. LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher;

import com.cleanroommc.configanytime.ConfigAnytime;
import net.minecraftforge.common.config.Config;

@Config(modid = MCPatcher.ID, category = "ctm")
public final class CtmConfig {
    @Config.Comment("Load the built-in CTM resource pack (default rules, textures and glass pane models). Selected packs with their own CTM rules are unaffected.")
    public static boolean enabled = true;

    @Config.Comment("Allow bundled PNGs to activate default CTM automatically. External packs with complete tiles can still use the default rules.")
    public static boolean enableBundledDefaults = true;

    static {
        ConfigAnytime.register(CtmConfig.class);
    }

    private CtmConfig() {}
}
