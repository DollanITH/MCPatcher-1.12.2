/* Right Proper MCPatcher 1.12.2 port. LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher.compat;

import com.falsepattern.mcpatcher.CtmConfig;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Optional runtime bridge; MCPatcher does not take a compile-time dependency on Actinium. */
public final class ActiniumCompat {
    private static final Logger LOG = LogManager.getLogger("MCPatcher-CTM");
    private static final Map<Field, Boolean> originalResourcePackOptions = new HashMap<>();
    private static Object overriddenResourcePackSettings;
    private static boolean loggedOverrideFailure;

    private ActiniumCompat() {}

    public static boolean shouldDisableBuiltinPacks() {
        // This method is called from a mixin on Actinium's own class, so Actinium is
        // already known to be present. Its install hook runs before Loader.namedMods
        // is initialized; calling Loader.isModLoaded here crashes startup.
        return CtmConfig.enabled || CtmConfig.forceDisableActiniumConflicts;
    }

    public static void removeBuiltinPacks(Path directory) {
        if (!shouldDisableBuiltinPacks()) return;
        for (String name : new String[]{"Actinium-Connected-Textures.zip", "Actinium-Glass-Pane-Culling-Fix.zip"}) {
            try {
                if (Files.deleteIfExists(directory.resolve(name))) {
                    LOG.info("Removed Actinium optional resource pack {} because MCPatcher compatibility is enabled", name);
                }
            } catch (Exception ex) {
                LOG.warn("Cannot remove Actinium optional resource pack {}", name, ex);
            }
        }
    }

    public static boolean applyForcedResourcePackDisables() {
        if (!Loader.isModLoaded("actinium")) return false;
        if (!CtmConfig.forceDisableActiniumConflicts && overriddenResourcePackSettings == null) return false;
        try {
            Class<?> runtime = Class.forName("com.dhj.actinium.runtime.ActiniumRuntime");
            Method optionsMethod = runtime.getDeclaredMethod("options");
            Object options = optionsMethod.invoke(null);
            Field resourcePacks = findField(options.getClass(), "resourcePacks");
            if (resourcePacks == null) throw new NoSuchFieldException("resourcePacks");
            resourcePacks.setAccessible(true);
            Object settings = resourcePacks.get(options);
            if (settings == null) throw new IllegalStateException("Actinium resourcePacks is null");

            if (!CtmConfig.forceDisableActiniumConflicts) {
                int restored = 0;
                if (settings == overriddenResourcePackSettings) {
                    for (Class<?> type = settings.getClass(); type != null; type = type.getSuperclass()) {
                        for (Field field : type.getDeclaredFields()) {
                            Boolean original = originalResourcePackOptions.get(field);
                            if (original == null) continue;
                            field.setAccessible(true);
                            if (field.getBoolean(settings) != original) {
                                field.setBoolean(settings, original);
                                restored++;
                            }
                        }
                    }
                }
                overriddenResourcePackSettings = null;
                originalResourcePackOptions.clear();
                loggedOverrideFailure = false;
                if (restored > 0) {
                    LOG.info("Restored {} Actinium resource-pack option(s)", restored);
                }
                return restored > 0;
            }

            if (settings != overriddenResourcePackSettings) {
                overriddenResourcePackSettings = settings;
                originalResourcePackOptions.clear();
                for (Class<?> type = settings.getClass(); type != null; type = type.getSuperclass()) {
                    for (Field field : type.getDeclaredFields()) {
                        if (field.getType() != boolean.class || !isConflictingResourcePackOption(field.getName())) continue;
                        field.setAccessible(true);
                        originalResourcePackOptions.put(field, field.getBoolean(settings));
                    }
                }
            }

            int changed = 0;
            for (Class<?> type = settings.getClass(); type != null; type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (field.getType() != boolean.class || !isConflictingResourcePackOption(field.getName())) continue;
                    field.setAccessible(true);
                    if (field.getBoolean(settings)) {
                        field.setBoolean(settings, false);
                        changed++;
                    }
                }
            }
            loggedOverrideFailure = false;
            if (changed > 0) {
                LOG.info("Actinium compatibility override disabled {} resource-pack option(s)", changed);
            }
            return changed > 0;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            if (!loggedOverrideFailure) {
                LOG.warn("Cannot apply Actinium resource-pack compatibility override", ex);
                loggedOverrideFailure = true;
            }
            return false;
        }
    }

    private static boolean isConflictingResourcePackOption(String name) {
        return "connectedTextures".equals(name)
            || "ctmModTextures".equals(name)
            || "ctmConnectInside".equals(name);
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // Continue through the hierarchy.
            }
        }
        return null;
    }
}
