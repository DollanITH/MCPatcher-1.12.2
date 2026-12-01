/* Right Proper MCPatcher — Copyright (C) 2025 FalsePattern. All Rights Reserved.
 * Include this copyright and permission notice in all copies or substantial portions.
 * GNU Lesser General Public License, version 3 only; no warranty.
 * https://www.gnu.org/licenses/
 */
package com.falsepattern.mcpatcher.overlay;

import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.util.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** A resource manager overlay scoped to a single resource reload. */
public final class OverlayResourceManager implements IResourceManager {
    private final IResourceManager backing;
    private final Map<ResourceLocation, ResourceGenerator> generators;
    private final Map<ResourceLocation, GeneratedResource> cache = new HashMap<>();
    private final Set<ResourceLocation> resolving = new LinkedHashSet<>();

    public OverlayResourceManager(IResourceManager backing, Map<ResourceLocation, ResourceGenerator> generators) {
        this.backing = Objects.requireNonNull(backing, "backing");
        this.generators = generators == null ? Collections.emptyMap() : new HashMap<>(generators);
    }

    @Override public Set<String> getResourceDomains() {
        Set<String> domains = new LinkedHashSet<>(backing.getResourceDomains());
        for (ResourceLocation location : generators.keySet()) domains.add(location.getNamespace());
        return domains;
    }

    private synchronized GeneratedResource resolve(ResourceLocation location) throws IOException {
        GeneratedResource previous = cache.get(location);
        if (previous != null) return previous;
        ResourceGenerator generator = generators.get(location);
        if (generator == null) return null;
        if (!resolving.add(location)) throw new IOException("Cyclic overlay dependency: " + resolving + " -> " + location);
        try {
            GeneratedResource result = generator.gen(this);
            if (result == null) throw new IOException("Overlay generator returned null: " + location);
            cache.put(location, result);
            return result;
        } finally {
            resolving.remove(location);
        }
    }

    @Override public IResource getResource(ResourceLocation location) throws IOException {
        GeneratedResource generated = resolve(location);
        return generated == null ? backing.getResource(location) : generated.open(location);
    }

    @Override public List<IResource> getAllResources(ResourceLocation location) throws IOException {
        GeneratedResource generated = resolve(location);
        if (generated == null) return backing.getAllResources(location);
        List<IResource> resources = new ArrayList<>();
        try {
            resources.addAll(backing.getAllResources(location));
        } catch (FileNotFoundException missingBacking) {
            // A generated resource may be the only resource for this location.
        }
        resources.add(generated.open(location));
        return resources;
    }

    /** Immutable bytes and metadata map. Section values supplied by the generator must be immutable. */
    public static final class GeneratedResource {
        private final byte[] bytes;
        private final String packName;
        private final Map<String, IMetadataSection> metadata;

        public GeneratedResource(byte[] bytes) {
            this(bytes, "MCPatcher overlay", Collections.emptyMap());
        }

        public GeneratedResource(byte[] bytes, String packName, Map<String, ? extends IMetadataSection> metadata) {
            this.bytes = bytes.clone();
            this.packName = Objects.requireNonNull(packName, "packName");
            this.metadata = Collections.unmodifiableMap(new HashMap<>(metadata));
        }

        private IResource open(final ResourceLocation location) {
            return new IResource() {
                private final InputStream stream = new ByteArrayInputStream(bytes);
                @Override public ResourceLocation getResourceLocation() { return location; }
                @Override public InputStream getInputStream() { return stream; }
                @Override public boolean hasMetadata() { return !metadata.isEmpty(); }
                @SuppressWarnings("unchecked")
                @Override public <T extends IMetadataSection> T getMetadata(String section) { return (T) metadata.get(section); }
                @Override public String getResourcePackName() { return packName; }
                @Override public void close() throws IOException { stream.close(); }
            };
        }
    }
}
