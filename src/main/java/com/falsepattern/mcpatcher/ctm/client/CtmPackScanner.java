/* Right Proper MCPatcher 1.12.2 port. LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher.ctm.client;

import net.minecraft.client.resources.AbstractResourcePack;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import java.io.File;
import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URL;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Enumeration;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Enumerates only resources exposed by the supplied active pack; never extracts archives. */
public final class CtmPackScanner {
    private CtmPackScanner() {}

    /** Optional explicit enumeration contract for virtual packs with no discoverable container. */
    public interface EnumerableCtmPack {
        Iterable<ResourceLocation> ctmRuleLocations() throws IOException;
    }

    public static void discover(IResourcePack pack, Set<String> paths) throws IOException {
        if (pack instanceof EnumerableCtmPack) {
            for (ResourceLocation location : ((EnumerableCtmPack) pack).ctmRuleLocations()) {
                accept(pack, "assets/" + location.getNamespace() + "/" + location.getPath(), paths);
            }
            return;
        }
        String name = pack.getPackName();
        if (pack instanceof AbstractResourcePack) {
            File root;
            try {
                java.lang.reflect.Field field = AbstractResourcePack.class.getDeclaredField("resourcePackFile");
                field.setAccessible(true);
                root = (File) field.get(pack);
            } catch (NoSuchFieldException productionMappings) {
                root = ObfuscationReflectionHelper.getPrivateValue(AbstractResourcePack.class,
                    (AbstractResourcePack) pack, "field_110597_b");
            } catch (IllegalAccessException ex) {
                throw new IOException("Cannot locate resource pack backing file", ex);
            }
            // A packaged virtual pack may expose its JAR as the backing file without a classpath URL.
            if (name != null && name.matches("[a-zA-Z0-9_.-]+") && root != null && root.isFile()) {
                String prefix = "resourcepacks/" + name + "/";
                try (ZipFile zip = new ZipFile(root)) {
                    if (zip.getEntry(prefix + "pack.mcmeta") != null) {
                        scan(root, prefix, pack, paths);
                        return;
                    }
                }
            }
            if (root != null && root.exists()) {
                scan(root, "", pack, paths);
                return;
            }
        }
        if (name != null && name.matches("[a-zA-Z0-9_.-]+")) {
            String prefix = "resourcepacks/" + name + "/";
            ClassLoader loader = pack.getClass().getClassLoader();
            URL metadata = loader == null ? null : loader.getResource(prefix + "pack.mcmeta");
            if (metadata != null) {
                try {
                    if ("jar".equals(metadata.getProtocol())) {
                        JarURLConnection connection = (JarURLConnection) metadata.openConnection();
                        connection.setUseCaches(false);
                        scan(Paths.get(connection.getJarFileURL().toURI()).toFile(), prefix, pack, paths);
                        return;
                    }
                    if ("file".equals(metadata.getProtocol())) {
                        scan(Paths.get(metadata.toURI()).getParent().toFile(), "", pack, paths);
                        return;
                    }
                } catch (URISyntaxException ex) { throw new IOException("Invalid classpath pack URL: " + metadata, ex); }
            }
        }
    }

    private static void scan(File file, String prefix, IResourcePack pack, Set<String> paths) throws IOException {
        if (file.isDirectory()) {
            Path root = file.toPath().resolve(prefix);
            Path assets = root.resolve("assets");
            if (!Files.isDirectory(assets)) return;
            try (Stream<Path> stream = Files.walk(assets)) {
                stream.filter(Files::isRegularFile).forEach(path ->
                    accept(pack, root.relativize(path).toString().replace('\\', '/'), paths));
            }
        } else if (file.isFile()) {
            try (ZipFile zip = new ZipFile(file)) {
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    String name = entries.nextElement().getName();
                    if (name.startsWith(prefix)) accept(pack, name.substring(prefix.length()), paths);
                }
            }
        }
    }

    private static void accept(IResourcePack pack, String path, Set<String> paths) {
        if (!path.matches("assets/[a-z0-9_.-]+/(mcpatcher|optifine)/ctm/.+\\.properties")
                || path.contains("/../") || path.contains("/./") || path.indexOf('\\') >= 0) return;
        String[] parts = path.split("/", 3);
        ResourceLocation location = new ResourceLocation(parts[1], parts[2]);
        if (pack.resourceExists(location)) paths.add(path);
    }
}
