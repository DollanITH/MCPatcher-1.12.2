/* Right Proper MCPatcher 1.12.2 port. LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher.ctm.client;

import com.falsepattern.mcpatcher.CtmConfig;
import com.falsepattern.mcpatcher.compat.ActiniumCompat;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;

/** Apply stable external edits on the client thread; never rewrite the edited file. */
public final class CtmConfigReload {
    private static final Logger LOG = LogManager.getLogger("MCPatcher-CTM");
    private static final long POLL_INTERVAL = 250_000_000L;
    private final File file;
    private long nextPoll = System.nanoTime();
    private byte[] processed;
    private byte[] pending;

    public CtmConfigReload(File file) {
        this.file = file;
        // Force the annotated configuration to initialize before taking the baseline.
        LOG.debug("Initial CTM settings: enabled={}, bundled={}, betterGlass={}, disableActinium={}",
            CtmConfig.enabled, CtmConfig.enableBundledDefaults, CtmConfig.betterGlass,
            CtmConfig.forceDisableActiniumConflicts);
        try {
            processed = Files.readAllBytes(file.toPath());
        } catch (IOException ex) {
            LOG.debug("CTM configuration not yet readable: {}", file);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || System.nanoTime() - nextPoll < 0) return;
        nextPoll = System.nanoTime() + POLL_INTERVAL;
        // Actinium may finish constructing its runtime options after Forge preInit.
        boolean refreshScheduled = ActiniumCompat.applyForcedResourcePackDisables();
        if (refreshScheduled) Minecraft.getMinecraft().scheduleResourcesRefresh();
        if (!file.isFile()) {
            pending = null;
            return;
        }
        try {
            byte[] contents = Files.readAllBytes(file.toPath());
            if (Arrays.equals(contents, processed)) {
                pending = null;
                return;
            }
            if (!Arrays.equals(contents, pending)) {
                pending = contents;
                return;
            }
            pending = null;
            // Log each invalid revision only once. Never modify the live fields until both keys validate.
            processed = contents;
            Candidate candidate = new Candidate(file);
            candidate.read();
            boolean enabled = readBoolean(candidate, "enabled");
            boolean bundled = readBoolean(candidate, "enableBundledDefaults");
            boolean betterGlass = readBoolean(candidate, "betterGlass");
            boolean disableActinium = readBoolean(candidate, "forceDisableActiniumConflicts");
            if (!Arrays.equals(contents, Files.readAllBytes(file.toPath()))) {
                processed = null;
                return;
            }
            boolean changed = enabled != CtmConfig.enabled
                || bundled != CtmConfig.enableBundledDefaults
                || betterGlass != CtmConfig.betterGlass
                || disableActinium != CtmConfig.forceDisableActiniumConflicts;
            CtmConfig.enabled = enabled;
            CtmConfig.enableBundledDefaults = bundled;
            CtmConfig.betterGlass = betterGlass;
            CtmConfig.forceDisableActiniumConflicts = disableActinium;
            if (changed) {
                LOG.info("CTM configuration changed; refreshing resources (enabled={}, bundled={}, betterGlass={}, disableActinium={})",
                    enabled, bundled, betterGlass, disableActinium);
                com.falsepattern.mcpatcher.compat.ActiniumCompat.applyForcedResourcePackDisables();
                if (!refreshScheduled) Minecraft.getMinecraft().scheduleResourcesRefresh();
            }
        } catch (IOException | RuntimeException ex) {
            LOG.warn("Cannot reload {}: {}", file, ex.toString());
        }
    }

    private static boolean readBoolean(Configuration config, String key) {
        Property property = config.hasKey("ctm", key) ? config.getCategory("ctm").get(key) : null;
        if (property == null || property.isList() || property.getType() != Property.Type.BOOLEAN)
            throw new IllegalArgumentException("Missing or invalid boolean: ctm/" + key);
        String value = property.getString();
        if ("true".equalsIgnoreCase(value)) return true;
        if ("false".equalsIgnoreCase(value)) return false;
        throw new IllegalArgumentException("Invalid boolean: ctm/" + key);
    }

    private static final class Candidate extends Configuration {
        Candidate(File file) { super(file); }
        // Bypass the constructor's recovery path, which can rename a malformed file.
        @Override public void load() {}
        void read() { super.load(); }
    }
}
