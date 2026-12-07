/* Right Proper MCPatcher 1.12.2 port. LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher;

import com.falsepattern.mcpatcher.ctm.client.CtmResources;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;
import com.falsepattern.mcpatcher.compat.ActiniumCompat;

@Mod(modid = MCPatcher.ID, name = "Right Proper MCPatcher (CTM Port)", version = "0.1.0-beta",
     acceptedMinecraftVersions = "[1.12.2]", acceptableRemoteVersions = "*",
     dependencies = "required-after:mixinbooter@[11.18,)", clientSideOnly = true)
public final class MCPatcher {
    public static final String ID = "mcpatcher";

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (event.getSide() == Side.CLIENT) {
            ActiniumCompat.applyForcedResourcePackDisables();
            MinecraftForge.EVENT_BUS.register(new CtmResources());
            MinecraftForge.EVENT_BUS.register(new com.falsepattern.mcpatcher.ctm.client.CtmConfigReload(event.getSuggestedConfigurationFile()));
        }
    }
}
