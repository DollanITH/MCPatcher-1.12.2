package com.falsepattern.mcpatcher.overlay;

import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class OverlayResourceManagerTest {
    private static final ResourceLocation A = new ResourceLocation("extra:a");
    private static final ResourceLocation B = new ResourceLocation("extra:b");
    private static final IResourceManager EMPTY = new IResourceManager() {
        @Override public Set<String> getResourceDomains() { return Collections.singleton("minecraft"); }
        @Override public IResource getResource(ResourceLocation location) throws IOException { throw new FileNotFoundException(location.toString()); }
        @Override public List<IResource> getAllResources(ResourceLocation location) throws IOException { throw new FileNotFoundException(location.toString()); }
    };

    @Test void cachedBytesAreIndependentOfOpenStreamsAndInputMutation() throws IOException {
        AtomicInteger generated = new AtomicInteger();
        IMetadataSection section = new IMetadataSection() {};
        byte[] source = {13, 27};
        OverlayResourceManager manager = new OverlayResourceManager(EMPTY, Collections.singletonMap(A, ignored -> {
            generated.incrementAndGet();
            return new OverlayResourceManager.GeneratedResource(source, "custom pack", Collections.singletonMap("test", section));
        }));
        assertTrue(manager.getResourceDomains().contains("extra"));
        try (IResource first = manager.getResource(A); IResource second = manager.getResource(A)) {
            assertNotSame(first, second);
            assertNotSame(first.getInputStream(), second.getInputStream());
            assertEquals(13, first.getInputStream().read());
            source[0] = 0;
            assertEquals(13, second.getInputStream().read());
            assertEquals("custom pack", second.getResourcePackName());
            assertTrue(second.hasMetadata());
            assertSame(section, second.getMetadata("test"));
        }
        List<IResource> only = manager.getAllResources(A);
        assertEquals(1, only.size());
        try (IResource fresh = only.get(0)) {
            assertEquals(13, fresh.getInputStream().read());
        }
        assertEquals(1, generated.get());
        assertThrows(FileNotFoundException.class, () -> manager.getAllResources(B));
    }

    @Test void overlayHasHighestPriority() throws IOException {
        OverlayResourceManager low = new OverlayResourceManager(EMPTY, Collections.singletonMap(A,
                ignored -> new OverlayResourceManager.GeneratedResource(new byte[]{1})));
        OverlayResourceManager high = new OverlayResourceManager(low, Collections.singletonMap(A,
                ignored -> new OverlayResourceManager.GeneratedResource(new byte[]{2})));
        List<IResource> both = high.getAllResources(A);
        assertEquals(2, both.size());
        try (IResource first = both.get(0); IResource second = both.get(1); IResource preferred = high.getResource(A)) {
            assertEquals(1, first.getInputStream().read());
            assertEquals(2, second.getInputStream().read());
            assertEquals(2, preferred.getInputStream().read());
        }
    }

    @Test void detectsIndirectCyclesAndClearsResolutionStateAfterFailure() {
        Map<ResourceLocation, ResourceGenerator> entries = new HashMap<>();
        entries.put(A, manager -> { manager.getResource(B); throw new AssertionError(); });
        entries.put(B, manager -> { manager.getResource(A); throw new AssertionError(); });
        OverlayResourceManager manager = new OverlayResourceManager(EMPTY, entries);
        IOException error = assertThrows(IOException.class, () -> manager.getResource(A));
        assertTrue(error.getMessage().contains("extra:a"));
        assertTrue(error.getMessage().contains("extra:b"));
        IOException retry = assertThrows(IOException.class, () -> manager.getResource(B));
        assertTrue(retry.getMessage().contains("extra:a"));
        assertTrue(retry.getMessage().contains("extra:b"));
    }
}
