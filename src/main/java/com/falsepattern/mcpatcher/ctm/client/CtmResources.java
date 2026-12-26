/* Right Proper MCPatcher 1.12.2 port. LGPL-3.0-only; see LICENSE. */
package com.falsepattern.mcpatcher.ctm.client;

import com.falsepattern.mcpatcher.CtmConfig;
import com.falsepattern.mcpatcher.builtin.CtmBuiltinPack;
import com.falsepattern.mcpatcher.ctm.CtmRule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.AbstractResourcePack;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Scans selected user packs; the resource manager resolves pack priority for every file. */
public final class CtmResources {
    private static final Logger LOG = LogManager.getLogger("MCPatcher-CTM");
    private static volatile List<LoadedRule> active = Collections.emptyList();
    private List<LoadedRule> pending = Collections.emptyList();

    public static List<LoadedRule> rules() { return active; }

    public static final class LoadedRule {
        public final CtmRule rule;
        public final List<TextureAtlasSprite> sprites;
        public final Set<String> matchSprites;
        LoadedRule(CtmRule rule, List<TextureAtlasSprite> sprites, Set<String> matchSprites) {
            this.rule = rule;
            this.sprites = Collections.unmodifiableList(sprites);
            this.matchSprites = Collections.unmodifiableSet(matchSprites);
        }
    }

    @SubscribeEvent
    public void stitchPre(TextureStitchEvent.Pre event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.getMap() != mc.getTextureMapBlocks()) return;
        active = Collections.emptyList();
        pending = Collections.emptyList();

        IResourceManager manager = mc.getResourceManager();
        logPaneModelSources(manager);
        Set<String> paths = new LinkedHashSet<>();
        Map<String, Integer> packPriority = new HashMap<>();
        int priority = 0;
        List<ResourcePackRepository.Entry> entries = new ArrayList<>(mc.getResourcePackRepository().getRepositoryEntries());
        Collections.reverse(entries); // Repository entries are ordered from low to high priority.
        for (ResourcePackRepository.Entry entry : entries) {
            IResourcePack pack = entry.getResourcePack();
            try {
                Set<String> packPaths = new TreeSet<>();
                CtmPackScanner.discover(pack, packPaths);
                for (String path : packPaths) {
                    paths.add(path);
                    packPriority.putIfAbsent(path, priority);
                }
            } catch (Exception ex) { LOG.warn("Cannot scan CTM pack {}", pack.getPackName(), ex); }
            priority++;
        }
        // Keep the mod-provided block rule behind explicitly selected CTM rules.
        Set<String> orderedPaths = new LinkedHashSet<>(paths);
        Set<String> defaultPaths = new LinkedHashSet<>();
        try (IResource index = manager.getResource(CtmBuiltinPack.RULE_INDEX);
             BufferedReader reader = new BufferedReader(new InputStreamReader(index.getInputStream(), java.nio.charset.StandardCharsets.US_ASCII))) {
            if (CtmBuiltinPack.NAME.equals(index.getResourcePackName())) {
                for (String line; (line = reader.readLine()) != null;) {
                    if (isRule(line)) defaultPaths.add(line);
                }
            }
        } catch (FileNotFoundException ignored) {
            // No built-in pack is mounted. Selected packs still supply their own rules.
        } catch (IOException ex) {
            LOG.warn("Cannot read bundled CTM rule list", ex);
        }
        orderedPaths.addAll(defaultPaths);
        List<LoadedRule> loaded = new ArrayList<>();
        Map<CtmRule, Integer> rulePriority = new IdentityHashMap<>();
        for (String path : orderedPaths) {
            String[] parts = path.split("/", 3);
            ResourceLocation source = new ResourceLocation(parts[1], parts[2]);
            try (IResource resource = manager.getResource(source)) {
                Properties props = new Properties();
                props.load(resource.getInputStream());
                CtmRule rule = CtmRule.parse(props, source.toString());
                // State expressions are intentionally not guessed or silently broadened.
                for (String block : rule.matchBlocks) {
                    if (!block.matches("[0-9]+|[a-z0-9_.-]+:[a-z0-9_./-]+|[a-z0-9_./-]+"))
                        throw new IllegalArgumentException("Unsupported matchBlocks expression: " + block);
                }
                List<ResourceLocation> inputs = new ArrayList<>();
                for (String tile : rule.tiles) inputs.add(tilePath(source, tile));
                // Explicit pack rules can reference bundled art. For automatic defaults,
                // the switch controls only whether MCPatcher's own PNGs can fill missing tiles.
                String excludedPack = defaultPaths.contains(path) && !paths.contains(path) && !CtmConfig.enableBundledDefaults
                    ? CtmBuiltinPack.NAME : null;
                if (!allTilesAvailable(manager, inputs, excludedPack)) {
                    LOG.debug("Skipping CTM rule {} because a required tile is missing", source);
                    continue;
                }
                List<TextureAtlasSprite> sprites = new ArrayList<>();
                if ("compact".equals(rule.method)) {
                    com.falsepattern.mcpatcher.ctm.CompactCtmDecoder decoder =
                        new com.falsepattern.mcpatcher.ctm.CompactCtmDecoder(inputs);
                    for (int index = 0; index < 47; index++) {
                        ResourceLocation output = new ResourceLocation(source.getNamespace(),
                            "mcpatcher_generated/" + source.getPath() + "/" + index + ".png");
                        com.falsepattern.mcpatcher.overlay.TextureOverlay.register(event.getMap(), output, decoder.generator(index));
                        sprites.add(register(event.getMap(), output));
                    }
                } else {
                    for (String tile : rule.tiles) sprites.add(register(event.getMap(), tilePath(source, tile)));
                }
                Set<String> matches = new HashSet<>();
                for (String tile : rule.matchTiles) matches.add(matchPath(source, tile).toString());
                loaded.add(new LoadedRule(rule, sprites, matches));
                rulePriority.put(rule, packPriority.getOrDefault(path, priority));
            } catch (Exception ex) { LOG.warn("Skipping CTM rule {}: {}", source, ex.toString()); }
        }
        // Pack priority takes precedence; within a pack tile rules precede block rules.
        loaded.sort(Comparator.<LoadedRule>comparingInt(r -> rulePriority.get(r.rule))
            .thenComparingInt(r -> r.matchSprites.isEmpty() ? 1 : 0));
        pending = Collections.unmodifiableList(loaded);
        LOG.info("Prepared {} CTM rules from selected resource packs", loaded.size());
    }

    private static void logPaneModelSources(IResourceManager manager) {
        for (String part : Arrays.asList("post", "side", "side_alt", "noside", "noside_alt")) {
            ResourceLocation location = new ResourceLocation("minecraft", "models/block/pane_" + part + ".json");
            try (IResource resource = manager.getResource(location)) {
                LOG.info("Glass pane model {} supplied by {}", location, resource.getResourcePackName());
            } catch (IOException ex) {
                LOG.warn("Cannot resolve glass pane model {}: {}", location, ex.toString());
            }
        }
        // A pack can bypass the shared pane models by replacing a child model or its blockstate.
        List<String> names = new ArrayList<>(Collections.singletonList("glass_pane"));
        for (net.minecraft.item.EnumDyeColor dye : net.minecraft.item.EnumDyeColor.values())
            names.add(dye.getName() + "_stained_glass_pane");
        for (String name : names) {
            List<String> paths = new ArrayList<>(Collections.singletonList("blockstates/" + name + ".json"));
            for (String part : Arrays.asList("post", "side", "side_alt", "noside", "noside_alt"))
                paths.add("models/block/" + name + "_" + part + ".json");
            for (String path : paths) {
                try (IResource resource = manager.getResource(new ResourceLocation("minecraft", path))) {
                    if (!"Default".equals(resource.getResourcePackName()))
                        LOG.info("Glass pane asset override {} supplied by {}", path, resource.getResourcePackName());
                } catch (IOException ex) {
                    LOG.warn("Cannot resolve glass pane asset {}: {}", path, ex.toString());
                }
            }
        }
    }

    @SubscribeEvent
    public void stitchPost(TextureStitchEvent.Post event) {
        if (event.getMap() == Minecraft.getMinecraft().getTextureMapBlocks()) active = pending;
    }

    static boolean allTilesAvailable(IResourceManager manager, List<ResourceLocation> tiles) throws IOException {
        return allTilesAvailable(manager, tiles, null);
    }

    static boolean allTilesAvailable(IResourceManager manager, List<ResourceLocation> tiles, String excludedPack) throws IOException {
        for (ResourceLocation tile : new LinkedHashSet<>(tiles)) {
            try (IResource resource = manager.getResource(tile)) {
                if (excludedPack != null && excludedPack.equals(resource.getResourcePackName())) return false;
            } catch (FileNotFoundException missing) {
                return false;
            }
        }
        return true;
    }

    private static boolean isRule(String name) {
        return name.matches("assets/[^/]+/(mcpatcher|optifine)/ctm/.+\\.properties");
    }

    private static void discover(File file, Set<String> paths) throws IOException {
        if (file.isDirectory()) {
            Path root = file.toPath();
            Path assets = root.resolve("assets");
            if (!Files.isDirectory(assets)) return;
            try (Stream<Path> stream = Files.walk(assets)) {
                stream.filter(Files::isRegularFile).forEach(p -> {
                    String relative = root.relativize(p).toString().replace('\\', '/');
                    if (isRule(relative)) paths.add(relative);
                });
            }
        } else if (file.isFile()) {
            try (ZipFile zip = new ZipFile(file)) {
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    String name = entries.nextElement().getName();
                    if (isRule(name)) paths.add(name);
                }
            }
        }
    }

    static ResourceLocation tilePath(ResourceLocation source, String token) {
        String value = token.endsWith(".png") ? token.substring(0, token.length() - 4) : token;
        if (value.startsWith("~/")) value = "mcpatcher/" + value.substring(2);
        String domain = source.getNamespace();
        if (value.contains(":")) {
            ResourceLocation explicit = new ResourceLocation(value);
            domain = explicit.getNamespace();
            value = explicit.getPath();
        } else if (value.startsWith("/")) value = value.substring(1);
        else if (!value.startsWith("textures/") && !value.startsWith("mcpatcher/") && !value.startsWith("optifine/"))
            value = source.getPath().substring(0, source.getPath().lastIndexOf('/') + 1) + value;
        value = Paths.get(value).normalize().toString().replace('\\', '/');
        if (value.startsWith("../")) throw new IllegalArgumentException("Invalid tile path: " + token);
        return new ResourceLocation(domain, value + ".png");
    }

    static ResourceLocation matchPath(ResourceLocation source, String token) {
        String value = token.endsWith(".png") ? token.substring(0, token.length() - 4) : token;
        if (value.startsWith("./") || value.startsWith("../") || value.startsWith("~/")) {
            ResourceLocation path = tilePath(source, value);
            return spriteName(path);
        }
        ResourceLocation path = new ResourceLocation(value);
        String name = path.getPath();
        if (name.startsWith("textures/")) name = name.substring(9);
        if (!name.contains("/")) name = "blocks/" + name;
        return new ResourceLocation(path.getNamespace(), name);
    }

    private static ResourceLocation spriteName(ResourceLocation png) {
        String path = png.getPath();
        if (path.startsWith("textures/")) path = path.substring(9);
        return new ResourceLocation(png.getNamespace(), path.substring(0, path.length() - 4));
    }

    private static TextureAtlasSprite register(TextureMap map, ResourceLocation png) {
        ResourceLocation sprite = spriteName(png);
        if (png.getPath().startsWith("textures/")) return map.registerSprite(sprite);
        TextureAtlasSprite existing = map.getTextureExtry(sprite.toString());
        if (existing != null) return existing;
        TextureAtlasSprite custom = new PackSprite(sprite.toString(), png);
        map.setTextureEntry(custom);
        return custom;
    }

    private static final class PackSprite extends TextureAtlasSprite {
        private final ResourceLocation png;
        PackSprite(String name, ResourceLocation png) { super(name); this.png = png; }
        @Override public boolean hasCustomLoader(IResourceManager manager, ResourceLocation location) { return true; }
        @Override public boolean load(IResourceManager manager, ResourceLocation location,
                                      Function<ResourceLocation, TextureAtlasSprite> getter) {
            try {
                // Custom loaders bypass vanilla's size/animation initialization.
                try (IResource size = manager.getResource(png)) {
                    loadSprite(net.minecraft.client.renderer.texture.PngSizeInfo.makeFromResource(size),
                        size.getMetadata("animation") != null);
                }
                try (IResource resource = manager.getResource(png)) {
                    loadSpriteFrames(resource, Minecraft.getMinecraft().getTextureMapBlocks().getMipmapLevels() + 1);
                }
                return false;
            } catch (IOException | RuntimeException ex) {
                LOG.warn("Cannot load CTM tile {}", png, ex);
                return true;
            }
        }
    }
}
