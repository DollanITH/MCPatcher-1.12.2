/* Right Proper MCPatcher — Copyright (C) 2025 FalsePattern. All Rights Reserved.
 * Include this copyright and permission notice in all copies or substantial portions.
 * GNU Lesser General Public License, version 3 only; no warranty. See LICENSE.
 */
package com.falsepattern.mcpatcher.ctm;

import com.falsepattern.mcpatcher.overlay.OverlayResourceManager.GeneratedResource;
import com.falsepattern.mcpatcher.overlay.ResourceGenerator;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/** Expands five compact source textures using the original MCPatcher quadrant table. */
public final class CompactCtmDecoder {
    public static final int TILE_COUNT = 47;
    private static final String[] QUADRANTS = (
            "abcd ancp mnop mbod ankt mbsl irkt mnst qfst qrsh ergt efst " +
            "abkl ankh mngh mbgl ircp qjod qrop qjsl erst qrgt qrgh qfsh " +
            "ijkl ifkh efgh ejgl irkh mngt ifkt mnsh efgt efsh qfgt ersh " +
            "ijcd ifcp efop ejod qfop ejsl erop qjgl ergh qfgh qrst").split(" ");

    private final ResourceLocation[] sources;
    private BufferedImage[] images;

    /** Create one decoder per rule and atlas reload. */
    public CompactCtmDecoder(List<ResourceLocation> sources) {
        if (sources.size() != 5) throw new IllegalArgumentException("Compact CTM requires five source textures");
        this.sources = sources.toArray(new ResourceLocation[5]);
    }

    public ResourceGenerator generator(int index) {
        if (index < 0 || index >= TILE_COUNT) throw new IndexOutOfBoundsException("CTM tile index: " + index);
        return manager -> {
            BufferedImage tile = compose(load(manager), index);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            if (!ImageIO.write(tile, "PNG", bytes)) throw new IOException("PNG encoder unavailable");
            return new GeneratedResource(bytes.toByteArray());
        };
    }

    private synchronized BufferedImage[] load(IResourceManager manager) throws IOException {
        if (images != null) return images;
        BufferedImage[] loaded = new BufferedImage[5];
        for (int i = 0; i < loaded.length; i++) {
            try (IResource resource = manager.getResource(sources[i])) {
                loaded[i] = ImageIO.read(resource.getInputStream());
            }
            BufferedImage tile = loaded[i];
            if (tile == null || tile.getWidth() < 2 || tile.getWidth() != tile.getHeight() || (tile.getWidth() & 1) != 0)
                throw new IOException("Compact CTM needs static, square, even-sized PNG tiles: " + sources[i]);
        }
        images = loaded;
        return loaded;
    }

    static BufferedImage compose(BufferedImage[] images, int index) {
        int size = 0;
        for (BufferedImage image : images) size = Math.max(size, image.getWidth());
        BufferedImage output = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        int half = size / 2;
        Graphics2D g = output.createGraphics();
        try {
            g.setComposite(AlphaComposite.Src);
            for (int quadrant = 0; quadrant < 4; quadrant++) {
                int code = QUADRANTS[index].charAt(quadrant) - 'a';
                BufferedImage source = images[code / 4];
                int sourceHalf = source.getWidth() / 2;
                int sx = (code & 1) * sourceHalf;
                int sy = ((code >>> 1) & 1) * sourceHalf;
                int dx = (quadrant & 1) * half;
                int dy = (quadrant >>> 1) * half;
                g.drawImage(source, dx, dy, dx + half, dy + half, sx, sy, sx + sourceHalf, sy + sourceHalf, null);
            }
        } finally {
            g.dispose();
        }
        return output;
    }
}
