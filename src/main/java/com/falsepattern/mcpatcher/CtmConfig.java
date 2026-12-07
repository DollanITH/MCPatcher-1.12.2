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

    @Config.Comment("When Actinium is loaded, force-disable its resource-pack feature options that overlap MCPatcher.")
    public static boolean forceDisableActiniumConflicts = false;

    @Config.Comment("Render regular glass, glass panes and beacons as translucent so resource packs can use semi-transparent textures.")
    public static boolean betterGlass = true;

    static {
        ConfigAnytime.register(CtmConfig.class);
    }


    private CtmConfig() {}
}
