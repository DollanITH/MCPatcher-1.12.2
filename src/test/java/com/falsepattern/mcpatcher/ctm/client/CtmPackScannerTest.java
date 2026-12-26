package com.falsepattern.mcpatcher.ctm.client;

import net.minecraft.client.resources.AbstractResourcePack;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.net.URL;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import static org.junit.jupiter.api.Assertions.*;

class CtmPackScannerTest {
    @TempDir Path temp;
    private static final String RULE = "assets/minecraft/mcpatcher/ctm/glass.properties";
    private static final String OTHER = "assets/minecraft/mcpatcher/ctm/other.properties";

    @Test void scansOnlySelectedNestedJarPack() throws Exception {
        Path jar = temp.resolve("packs.jar");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(jar))) {
            entry(zip, "resourcepacks/enabled/pack.mcmeta");
            entry(zip, "resourcepacks/enabled/" + RULE);
            entry(zip, "resourcepacks/enabled/" + OTHER); // not exposed by the active pack
            entry(zip, "resourcepacks/disabled/pack.mcmeta");
            entry(zip, "resourcepacks/disabled/assets/minecraft/mcpatcher/ctm/disabled.properties");
            entry(zip, "assets/minecraft/mcpatcher/ctm/root.properties");
        }
        Set<String> result = new TreeSet<>();
        CtmPackScanner.discover(new FakePack(jar.toFile(), "enabled", Collections.singleton(RULE)), result);
        assertEquals(Collections.singleton(RULE), result);
        assertEquals(1, Files.list(temp).count(), "must not extract files");
    }

    @Test void scansOrdinaryFolderAndFiltersThroughPack() throws Exception {
        Files.createDirectories(temp.resolve(RULE).getParent());
        Files.write(temp.resolve(RULE), new byte[0]);
        Files.write(temp.resolve(OTHER), new byte[0]);
        Set<String> result = new TreeSet<>();
        CtmPackScanner.discover(new FakePack(temp.toFile(), "folder", Collections.singleton(RULE)), result);
        assertEquals(Collections.singleton(RULE), result);
    }

    @Test void externalFolderNamedLikeBuiltinUsesItsOwnFiles() throws Exception {
        Files.createDirectories(temp.resolve(OTHER).getParent());
        Files.write(temp.resolve(OTHER), new byte[0]);
        Set<String> result = new TreeSet<>();
        CtmPackScanner.discover(new FakePack(temp.toFile(), "mcpatcher_ctm", Collections.singleton(OTHER)), result);
        assertEquals(Collections.singleton(OTHER), result);
    }

    @Test void locatesDevClasspathPackWhenBackingFileIsPlaceholder() throws Exception {
        Path root = temp.resolve("resourcepacks/enabled");
        Files.createDirectories(root.resolve(RULE).getParent());
        Files.write(root.resolve("pack.mcmeta"), new byte[0]);
        Files.write(root.resolve(RULE), new byte[0]);
        URL metadata = root.resolve("pack.mcmeta").toUri().toURL();
        String className = FakePack.class.getName();
        ClassLoader isolated = new ClassLoader(getClass().getClassLoader()) {
            @Override public URL getResource(String name) {
                return name.equals("resourcepacks/enabled/pack.mcmeta") ? metadata : super.getResource(name);
            }
            @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (!name.equals(className)) return super.loadClass(name, resolve);
                Class<?> loaded = findLoadedClass(name);
                if (loaded == null) {
                    try (InputStream input = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                        byte[] buffer = new byte[4096]; int n;
                        while ((n = input.read(buffer)) != -1) bytes.write(buffer, 0, n);
                        byte[] data = bytes.toByteArray();
                        loaded = defineClass(name, data, 0, data.length);
                    } catch (IOException e) { throw new ClassNotFoundException(name, e); }
                }
                if (resolve) resolveClass(loaded);
                return loaded;
            }
        };
        IResourcePack pack = (IResourcePack) isolated.loadClass(className)
            .getConstructor(File.class, String.class, Set.class)
            .newInstance(temp.resolve("missing-placeholder").toFile(), "enabled", Collections.singleton(RULE));
        Set<String> result = new TreeSet<>();
        CtmPackScanner.discover(pack, result);
        assertEquals(Collections.singleton(RULE), result);
        assertFalse(Files.exists(temp.resolve("missing-placeholder")));
    }

    private static void entry(ZipOutputStream zip, String path) throws IOException {
        zip.putNextEntry(new ZipEntry(path)); zip.closeEntry();
    }

    public static class FakePack extends AbstractResourcePack {
        private final String name;
        private final Set<String> exposed;
        public FakePack(File file, String name, Set<String> exposed) { super(file); this.name = name; this.exposed = exposed; }
        @Override public String getPackName() { return name; }
        @Override protected boolean hasResourceName(String name) { return exposed.contains(name); }
        @Override protected InputStream getInputStreamByName(String name) throws IOException { throw new FileNotFoundException(name); }
        @Override public Set<String> getResourceDomains() { return Collections.singleton("minecraft"); }
    }
}
