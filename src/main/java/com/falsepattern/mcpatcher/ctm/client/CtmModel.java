/*
 * Right Proper MCPatcher — Copyright (C) 2025 FalsePattern. All Rights Reserved.
 * Include this copyright and permission notice in all copies or substantial portions.
 * GNU Lesser General Public License, version 3 only; no warranty.
 * https://www.gnu.org/licenses/
 */
package com.falsepattern.mcpatcher.ctm.client;

import com.falsepattern.mcpatcher.ctm.CtmIndex;
import com.falsepattern.mcpatcher.ctm.CtmRule;
import net.minecraft.block.Block;
import net.minecraft.block.BlockPane;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;
import org.apache.commons.lang3.tuple.Pair;

import javax.vecmath.Matrix4f;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CtmModel implements IBakedModel {
    private static final int[] STRIP = {3, 2, 0, 1};
    private final IBakedModel original;
    private final IBlockAccess world;
    private final BlockPos pos;
    private final List<CtmResources.LoadedRule> rules;

    CtmModel(IBakedModel model, IBlockAccess world, BlockPos pos, List<CtmResources.LoadedRule> rules) {
        this.original = model;
        this.world = world;
        this.pos = pos.toImmutable();
        this.rules = rules;
    }

    public static IBakedModel wrap(IBakedModel model, IBlockAccess world, BlockPos pos) {
        List<CtmResources.LoadedRule> rules = CtmResources.rules();
        return world == null || pos == null || rules.isEmpty() || model.isBuiltInRenderer()
                ? model : new CtmModel(model, world, pos, rules);
    }

    @Override public List<BakedQuad> getQuads(IBlockState state, EnumFacing side, long rand) {
        List<BakedQuad> quads = original.getQuads(state, side, rand);
        if (state == null || quads.isEmpty()) return quads;
        List<BakedQuad> output = null;
        for (int i = 0; i < quads.size(); i++) {
            BakedQuad quad = quads.get(i);
            BakedQuad replacement = replace(state, quad);
            if (replacement != quad && output == null) output = new ArrayList<>(quads.subList(0, i));
            if (output != null && replacement != null) output.add(replacement);
        }
        return output == null ? quads : output;
    }

    private BakedQuad replace(IBlockState state, BakedQuad quad) {
        TextureAtlasSprite sprite = quad.getSprite();
        EnumFacing face = quad.getFace();
        if (sprite == null || face == null) return quad;
        boolean pane = state.getBlock() instanceof BlockPane;
        if (pane && face.getAxis() == EnumFacing.Axis.Y && sharedPaneCap(state, quad, face)) return null;
        if (!fullFace(quad, face) && !pane) return quad;
        for (CtmResources.LoadedRule entry : rules) {
            CtmRule rule = entry.rule;
            boolean usesTiles = !entry.matchSprites.isEmpty();
            if (usesTiles && !entry.matchSprites.contains(sprite.getIconName())) continue;
            if (!rule.matchBlocks.isEmpty() && !matchBlock(rule, state.getBlock())) continue;
            if (!rule.faces.contains(faceName(face))) continue;
            if (!rule.metadata.isEmpty() && !rule.metadata.contains(state.getBlock().getMetaFromState(state))) continue;
            int index = choose(rule, state, face, sprite, quad);
            if (index >= 0 && index < entry.sprites.size()) {
                TextureAtlasSprite target = entry.sprites.get(index);
                if (target != null) return remap(quad, sprite, target);
            }
        }
        return quad;
    }

    private static boolean matchBlock(CtmRule rule, Block block) {
        ResourceLocation id = block.getRegistryName();
        for (String token : rule.matchBlocks) {
            if (token.equals(Integer.toString(Block.getIdFromBlock(block)))) return true;
            if (id != null && (token.equals(id.toString()) || (token.indexOf(':') < 0 && ("minecraft:" + token).equals(id.toString())))) return true;
        }
        return false;
    }

    private static String faceName(EnumFacing face) {
        if (face == EnumFacing.DOWN) return "bottom";
        if (face == EnumFacing.UP) return "top";
        return face.name().toLowerCase(Locale.ROOT);
    }

    private int choose(CtmRule rule, IBlockState state, EnumFacing face, TextureAtlasSprite sprite, BakedQuad quad) {
        if ("fixed".equals(rule.method)) return 0;
        boolean connectedTiles = "ctm".equals(rule.method) || "compact".equals(rule.method);
        if (face.getAxis() == EnumFacing.Axis.Y && !connectedTiles) return -1;
        if ("top".equals(rule.method)) return connectedSegment(rule, state, face, sprite, quad, pos.up()) ? 0 : -1;
        EnumFacing left;
        switch (face) {
            case NORTH: left = EnumFacing.EAST; break;
            case WEST: left = EnumFacing.NORTH; break;
            case EAST: left = EnumFacing.SOUTH; break;
            default: left = EnumFacing.WEST;
        }
        EnumFacing right = left.getOpposite();
        EnumFacing down = face == EnumFacing.DOWN ? EnumFacing.NORTH
                : face == EnumFacing.UP ? EnumFacing.SOUTH : EnumFacing.DOWN;
        EnumFacing up = down.getOpposite();
        if ("horizontal".equals(rule.method)) return strip(rule, state, face, sprite, quad, left, right);
        if ("vertical".equals(rule.method)) return strip(rule, state, face, sprite, quad, down, up);
        if (!connectedTiles) return -1;
        int mask = 0;
        if (connectedSegment(rule, state, face, sprite, quad, pos.offset(left))) mask |= 1;
        if (connectedSegment(rule, state, face, sprite, quad, pos.offset(right))) mask |= 2;
        if (connectedSegment(rule, state, face, sprite, quad, pos.offset(down))) mask |= 4;
        if (connectedSegment(rule, state, face, sprite, quad, pos.offset(up))) mask |= 8;
        if ((mask & 5) == 5 && connectedSegment(rule, state, face, sprite, quad, pos.offset(left).offset(down))) mask |= 16;
        if ((mask & 6) == 6 && connectedSegment(rule, state, face, sprite, quad, pos.offset(right).offset(down))) mask |= 32;
        if ((mask & 9) == 9 && connectedSegment(rule, state, face, sprite, quad, pos.offset(left).offset(up))) mask |= 64;
        if ((mask & 10) == 10 && connectedSegment(rule, state, face, sprite, quad, pos.offset(right).offset(up))) mask |= 128;
        return CtmIndex.index(mask);
    }

    private int strip(CtmRule rule, IBlockState state, EnumFacing face, TextureAtlasSprite sprite, BakedQuad quad, EnumFacing first, EnumFacing second) {
        int mask = connectedSegment(rule, state, face, sprite, quad, pos.offset(first)) ? 1 : 0;
        if (connectedSegment(rule, state, face, sprite, quad, pos.offset(second))) mask |= 2;
        return STRIP[mask];
    }

    private boolean connectedSegment(CtmRule rule, IBlockState state, EnumFacing face,
            TextureAtlasSprite sprite, BakedQuad quad, BlockPos neighbor) {
        // A pane above may cover just the post, not the current pane's arms. Removing the
        // top border for every arm creates a gap across a T junction with an isolated riser.
        Block block = state.getBlock();
        if (face.getAxis() != EnumFacing.Axis.Y
                && (block == net.minecraft.init.Blocks.GLASS_PANE || block == net.minecraft.init.Blocks.STAINED_GLASS_PANE)
                && neighbor.getX() == pos.getX() && neighbor.getZ() == pos.getZ()
                && Math.abs(neighbor.getY() - pos.getY()) == 1) {
            IBlockState other = world.getBlockState(neighbor);
            if (other.getBlock() == block
                    && !coveredPaneFootprint(other.getActualState(world, neighbor), quad, null)) return false;
        }
        return connected(rule, state, face, sprite, neighbor);
    }

    private boolean connected(CtmRule rule, IBlockState state, EnumFacing face, TextureAtlasSprite sprite, BlockPos neighbor) {
        IBlockState other = world.getBlockState(neighbor);
        switch (rule.connect) {
            case "sides":
                // Actinium uses this mode for both stained glass blocks and panes.
                // The caller probes only offsets in the plane of the rendered face.
            case "block": return other.getBlock() == state.getBlock()
                    && other.getBlock().getMetaFromState(other) == state.getBlock().getMetaFromState(state);
            case "material": return other.getMaterial() == state.getMaterial();
            case "tile":
                try {
                    IBlockState actual = other.getActualState(world, neighbor);
                    IBakedModel model = Minecraft.getMinecraft().getBlockRendererDispatcher().getModelForState(actual);
                    long seed = MathHelper.getPositionRandom(neighbor);
                    IBlockState extended = actual.getBlock().getExtendedState(actual, world, neighbor);
                    return hasSprite(model.getQuads(extended, face, seed), face, sprite)
                            || hasSprite(model.getQuads(extended, null, seed), face, sprite);
                } catch (RuntimeException unavailableNeighborModel) {
                    return false;
                }
            default: return false;
        }
    }

    private static boolean hasSprite(List<BakedQuad> quads, EnumFacing face, TextureAtlasSprite sprite) {
        for (BakedQuad quad : quads) if (quad.getFace() == face && quad.getSprite() == sprite) return true;
        return false;
    }

    private static int offset(VertexFormat format, VertexFormatElement.EnumUsage usage, int count) {
        for (int i = 0; i < format.getElementCount(); i++) {
            VertexFormatElement e = format.getElement(i);
            if (e.getUsage() == usage && e.getIndex() == 0 && e.getType() == VertexFormatElement.EnumType.FLOAT
                    && e.getElementCount() >= count && (format.getOffset(i) & 3) == 0) return format.getOffset(i) >>> 2;
        }
        return -1;
    }

    private boolean sharedPaneCap(IBlockState state, BakedQuad quad, EnumFacing face) {
        Block block = state.getBlock();
        if (block != net.minecraft.init.Blocks.GLASS_PANE && block != net.minecraft.init.Blocks.STAINED_GLASS_PANE) return false;
        BlockPos neighbor = pos.offset(face);
        IBlockState other = world.getBlockState(neighbor);
        if (other.getBlock() != block || block.getMetaFromState(other) != block.getMetaFromState(state)) return false;
        return coveredPaneFootprint(other.getActualState(world, neighbor), quad, face);
    }

    private static boolean coveredPaneFootprint(IBlockState other, BakedQuad quad, EnumFacing capFace) {
        VertexFormat format = quad.getFormat();
        int start = offset(format, VertexFormatElement.EnumUsage.POSITION, 3);
        int stride = format.getIntegerSize();
        int[] data = quad.getVertexData();
        if (start < 0 || data.length != 4 * stride) return false;
        int boundary = capFace == EnumFacing.UP ? 1 : 0;
        float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        for (int v = 0; v < 4; v++) {
            float y = Float.intBitsToFloat(data[v * stride + start + 1]);
            if (capFace != null && !(Math.abs(y - boundary) < 0.0001f)) return false;
            float x = Float.intBitsToFloat(data[v * stride + start]);
            float z = Float.intBitsToFloat(data[v * stride + start + 2]);
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minZ = Math.min(minZ, z);
            maxZ = Math.max(maxZ, z);
        }
        // Test each cap against the neighbor's covered footprint, not equality of the whole pane shape.
        // This also works when a straight pane meets a T-junction or crossing on the next level.
        float low = 7 / 16f, high = 9 / 16f, epsilon = 0.0001f;
        boolean coveredAlongZ = minX >= low - epsilon && maxX <= high + epsilon
            && minZ >= (other.getValue(BlockPane.NORTH) ? 0 : low) - epsilon
            && maxZ <= (other.getValue(BlockPane.SOUTH) ? 1 : high) + epsilon;
        boolean coveredAlongX = minZ >= low - epsilon && maxZ <= high + epsilon
            && minX >= (other.getValue(BlockPane.WEST) ? 0 : low) - epsilon
            && maxX <= (other.getValue(BlockPane.EAST) ? 1 : high) + epsilon;
        return coveredAlongZ || coveredAlongX;
    }

    private static boolean fullFace(BakedQuad quad, EnumFacing face) {
        VertexFormat format = quad.getFormat();
        int start = offset(format, VertexFormatElement.EnumUsage.POSITION, 3);
        int stride = format.getIntegerSize();
        int[] data = quad.getVertexData();
        if (start < 0 || data.length != 4 * stride) return false;
        int axis = face.getAxis() == EnumFacing.Axis.X ? 0 : face.getAxis() == EnumFacing.Axis.Y ? 1 : 2;
        int fixed = face.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE ? 1 : 0;
        int mask = 0;
        for (int v = 0; v < 4; v++) {
            int corner = 0, bit = 1;
            for (int i = 0; i < 3; i++) {
                float value = Float.intBitsToFloat(data[v * stride + start + i]);
                int edge = Math.abs(value) < 0.0001f ? 0 : Math.abs(value - 1) < 0.0001f ? 1 : -1;
                if (edge < 0 || (i == axis && edge != fixed)) return false;
                if (i != axis) {
                    corner |= edge * bit;
                    bit <<= 1;
                }
            }
            mask |= 1 << corner;
        }
        return mask == 15;
    }

    private static BakedQuad remap(BakedQuad quad, TextureAtlasSprite from, TextureAtlasSprite to) {
        if (from == to) return quad;
        VertexFormat format = quad.getFormat();
        int offset = offset(format, VertexFormatElement.EnumUsage.UV, 2);
        float width = from.getMaxU() - from.getMinU(), height = from.getMaxV() - from.getMinV();
        if (offset < 0 || width <= 0 || height <= 0) return quad;
        int stride = format.getIntegerSize();
        int[] data = quad.getVertexData().clone();
        for (int v = 0; v < 4; v++) {
            int i = v * stride + offset;
            float u = (Float.intBitsToFloat(data[i]) - from.getMinU()) / width;
            float w = (Float.intBitsToFloat(data[i + 1]) - from.getMinV()) / height;
            data[i] = Float.floatToRawIntBits(to.getInterpolatedU(u * 16));
            data[i + 1] = Float.floatToRawIntBits(to.getInterpolatedV(w * 16));
        }
        return new BakedQuad(data, quad.getTintIndex(), quad.getFace(), to, quad.shouldApplyDiffuseLighting(), format);
    }

    @Override public boolean isAmbientOcclusion() { return original.isAmbientOcclusion(); }
    @Override public boolean isAmbientOcclusion(IBlockState state) { return original.isAmbientOcclusion(state); }
    @Override public boolean isGui3d() { return original.isGui3d(); }
    @Override public boolean isBuiltInRenderer() { return original.isBuiltInRenderer(); }
    @Override public TextureAtlasSprite getParticleTexture() { return original.getParticleTexture(); }
    @Override public ItemCameraTransforms getItemCameraTransforms() { return original.getItemCameraTransforms(); }
    @Override public ItemOverrideList getOverrides() { return original.getOverrides(); }
    @Override public Pair<? extends IBakedModel, Matrix4f> handlePerspective(ItemCameraTransforms.TransformType type) {
        return original.handlePerspective(type);
    }
}
