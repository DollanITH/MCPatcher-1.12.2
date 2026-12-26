package com.falsepattern.mcpatcher.ctm.client;

import com.falsepattern.mcpatcher.ctm.CtmRule;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockStainedGlassPane;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Bakes the shipped pane JSONs, then exercises the same model wrapper used by the renderer. */
class PaneRenderingTest {
    private static final String ROOT = "/resourcepacks/mcpatcher_ctm/assets/minecraft/models/block/";
    private static final BlockPos POS = new BlockPos(0, 64, 0);
    private static final EnumFacing[] DIRECTIONS = {EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST};
    private static final TextureAtlasSprite GLASS = new Sprite("minecraft:blocks/glass", 0);
    private static final TextureAtlasSprite EDGE = new Sprite("minecraft:blocks/glass_pane_top", 16);
    private static final TextureAtlasSprite TARGET = new Sprite("test:ctm", 32);

    @BeforeAll static void bootstrap() { Bootstrap.register(); }

    @Test void everyStackedShapeCullsOnlyTheCoveredCaps() throws Exception {
        // 16 current shapes x 16 adjacent shapes x top/bottom, including straight/T/cross transitions.
        for (int current = 0; current < 16; current++) {
            IBakedModel base = bake(current);
            for (int neighbor = 0; neighbor < 16; neighbor++) {
                for (EnumFacing face : new EnumFacing[]{EnumFacing.UP, EnumFacing.DOWN}) {
                    Map<BlockPos, IBlockState> states = new HashMap<>();
                    placeShape(states, POS, current, Blocks.GLASS_PANE.getDefaultState());
                    placeShape(states, POS.offset(face), neighbor, Blocks.GLASS_PANE.getDefaultState());
                    CtmModel model = new CtmModel(base, world(states), POS, Collections.emptyList());
                    List<BakedQuad> quads = model.getQuads(states.get(POS), null, 0);
                    long remaining = quads.stream().filter(q -> q.getFace() == face).count();
                    // Center is always covered. An arm remains visible iff the adjacent shape lacks it.
                    assertEquals(Integer.bitCount(current & ~neighbor), remaining,
                        "current=" + current + ", neighbor=" + neighbor + ", face=" + face);
                }
            }
        }
    }

    @Test void exposedCapsAndDifferentDyesRemainVisible() throws Exception {
        IBakedModel base = bake(15);
        IBlockState white = Blocks.STAINED_GLASS_PANE.getDefaultState().withProperty(BlockStainedGlassPane.COLOR, EnumDyeColor.WHITE);
        IBlockState red = white.withProperty(BlockStainedGlassPane.COLOR, EnumDyeColor.RED);
        Map<BlockPos, IBlockState> states = new HashMap<>();
        placeShape(states, POS, 15, white);
        placeShape(states, POS.up(), 15, red);
        CtmModel model = new CtmModel(base, world(states), POS, Collections.emptyList());
        List<BakedQuad> quads = model.getQuads(white, null, 0);
        assertEquals(5, quads.stream().filter(q -> q.getFace() == EnumFacing.UP).count());
        assertEquals(5, quads.stream().filter(q -> q.getFace() == EnumFacing.DOWN).count());
    }

    @Test void blockOnlyRuleIncludesEdgesAndTileRulesRestrictTheirSprite() throws Exception {
        IBakedModel base = bake(1);
        IBlockState state = Blocks.GLASS_PANE.getDefaultState();
        CtmResources.LoadedRule blockRule = rule("minecraft:glass_pane", null, TARGET);
        CtmModel model = new CtmModel(base, world(Collections.singletonMap(POS, state)), POS, Collections.singletonList(blockRule));
        List<BakedQuad> edge = model.getQuads(state, EnumFacing.NORTH, 0);
        assertEquals(1, edge.size());
        assertSame(TARGET, edge.get(0).getSprite());
        assertTrue(model.getQuads(state, null, 0).stream()
            .filter(q -> q.getFace().getAxis() != EnumFacing.Axis.Y).allMatch(q -> q.getSprite() == TARGET));
        CtmResources.LoadedRule edgeRule = rule(null, EDGE.getIconName(), TARGET);
        model = new CtmModel(base, world(Collections.singletonMap(POS, state)), POS, Collections.singletonList(edgeRule));
        assertSame(TARGET, model.getQuads(state, EnumFacing.NORTH, 0).get(0).getSprite());
        assertTrue(model.getQuads(state, null, 0).stream()
            .filter(q -> q.getFace().getAxis() != EnumFacing.Axis.Y).allMatch(q -> q.getSprite() == GLASS));
    }

    @Test void firstEffectiveRuleWinsAndParticleTextureDoesNotControlMatching() throws Exception {
        IBakedModel baked = bake(1);
        IBakedModel base = new SimpleBakedModel(baked.getQuads(null, null, 0), faceQuads(baked), false, false,
            EDGE, ItemCameraTransforms.DEFAULT, ItemOverrideList.NONE);
        IBlockState state = Blocks.GLASS_PANE.getDefaultState();
        CtmResources.LoadedRule higherBlock = rule("minecraft:glass_pane", null, TARGET);
        CtmResources.LoadedRule lowerTile = rule(null, GLASS.getIconName(), GLASS);
        CtmModel model = new CtmModel(base, world(Collections.singletonMap(POS, state)), POS, Arrays.asList(higherBlock, lowerTile));
        assertTrue(model.getQuads(state, null, 0).stream()
            .filter(q -> q.getFace().getAxis() != EnumFacing.Axis.Y).allMatch(q -> q.getSprite() == TARGET));
    }

    @Test void paneCtmUsesFaceDirectionsRegardlessOfIndividualArmUv() throws Exception {
        Properties properties = new Properties();
        properties.setProperty("method", "ctm");
        properties.setProperty("matchBlocks", "minecraft:glass_pane");
        properties.setProperty("tiles", "0-46");
        properties.setProperty("faces", "sides");
        List<TextureAtlasSprite> tiles = new ArrayList<>();
        for (int i = 0; i < 47; i++) tiles.add(new Sprite("test:tile_" + i, 0));
        CtmResources.LoadedRule rule = new CtmResources.LoadedRule(CtmRule.parse(properties, "test.properties"),
            tiles, Collections.emptySet());
        EnumFacing[] left = {EnumFacing.SOUTH, EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.WEST};
        EnumFacing[] faces = {EnumFacing.EAST, EnumFacing.WEST, EnumFacing.NORTH, EnumFacing.SOUTH};
        IBlockState state = Blocks.GLASS_PANE.getDefaultState();
        for (int shape = 0; shape < 16; shape++) {
            Map<BlockPos, IBlockState> states = new HashMap<>();
            placeShape(states, POS, shape, state);
            IBakedModel baked = bake(shape);
            List<BakedQuad> withMirroredUvs = new ArrayList<>(baked.getQuads(state, null, 0));
            for (BakedQuad quad : baked.getQuads(state, null, 0)) {
                if (quad.getFace().getAxis() == EnumFacing.Axis.Y) continue;
                int[] data = quad.getVertexData().clone();
                int stride = quad.getFormat().getIntegerSize();
                int uv = quad.getFormat().getUvOffsetById(0) / 4;
                TextureAtlasSprite sprite = quad.getSprite();
                for (int vertex = 0; vertex < 4; vertex++) {
                    int offset = vertex * stride + uv;
                    data[offset] = Float.floatToRawIntBits(sprite.getMinU() + sprite.getMaxU()
                        - Float.intBitsToFloat(data[offset]));
                }
                withMirroredUvs.add(new BakedQuad(data, quad.getTintIndex(), quad.getFace(), sprite,
                    quad.shouldApplyDiffuseLighting(), quad.getFormat()));
            }
            IBakedModel base = new SimpleBakedModel(withMirroredUvs, faceQuads(baked), false, false,
                GLASS, ItemCameraTransforms.DEFAULT, ItemOverrideList.NONE);
            CtmModel model = new CtmModel(base, world(states), POS, Collections.singletonList(rule));
            List<BakedQuad> output = model.getQuads(state, null, 0);
            for (int f = 0; f < faces.length; f++) {
                int mask = 0;
                if (states.containsKey(POS.offset(left[f]))) mask |= 1;
                if (states.containsKey(POS.offset(left[f].getOpposite()))) mask |= 2;
                TextureAtlasSprite expected = tiles.get(com.falsepattern.mcpatcher.ctm.CtmIndex.index(mask));
                for (BakedQuad quad : output) if (quad.getFace() == faces[f]) {
                    assertSame(expected, quad.getSprite(), "shape=" + shape + ", face=" + faces[f]);
                }
            }
        }
    }

    @Test void bottomFaceConnectsNorthBelowTheTextureAndSouthAboveIt() {
        Properties properties = new Properties();
        properties.setProperty("method", "ctm");
        properties.setProperty("matchBlocks", "minecraft:glass_pane");
        properties.setProperty("tiles", "0-46");
        List<TextureAtlasSprite> tiles = new ArrayList<>();
        for (int i = 0; i < 47; i++) tiles.add(new Sprite("test:tile_" + i, 0));
        CtmResources.LoadedRule rule = new CtmResources.LoadedRule(CtmRule.parse(properties, "test.properties"),
            tiles, Collections.emptySet());
        BakedQuad bottom = new FaceBakery().makeBakedQuad(new org.lwjgl.util.vector.Vector3f(0, 0, 0),
            new org.lwjgl.util.vector.Vector3f(16, 16, 16),
            new BlockPartFace(null, -1, "#pane", new BlockFaceUV(new float[]{0, 0, 16, 16}, 0)),
            GLASS, EnumFacing.DOWN, ModelRotation.X0_Y0, null, false, true);
        Map<EnumFacing, List<BakedQuad>> culled = new EnumMap<>(EnumFacing.class);
        for (EnumFacing face : EnumFacing.values()) culled.put(face, Collections.emptyList());
        IBakedModel base = new SimpleBakedModel(Collections.singletonList(bottom), culled, false, false,
            GLASS, ItemCameraTransforms.DEFAULT, ItemOverrideList.NONE);
        IBlockState state = Blocks.GLASS_PANE.getDefaultState();
        for (EnumFacing neighbor : new EnumFacing[]{EnumFacing.NORTH, EnumFacing.SOUTH}) {
            Map<BlockPos, IBlockState> states = new HashMap<>();
            states.put(POS, state);
            states.put(POS.offset(neighbor), state);
            CtmModel model = new CtmModel(base, world(states), POS, Collections.singletonList(rule));
            assertSame(tiles.get(neighbor == EnumFacing.NORTH ? 12 : 36),
                model.getQuads(state, null, 0).get(0).getSprite());
        }
    }

    @Test void stackedPaneConnectionsFollowEachArmForAllShapePairs() throws Exception {
        Properties p = new Properties();
        p.setProperty("method", "vertical");
        p.setProperty("matchBlocks", "minecraft:glass_pane");
        p.setProperty("faces", "sides");
        p.setProperty("tiles", "0-3");
        List<TextureAtlasSprite> tiles = Arrays.asList(new Sprite("test:up", 0),
            new Sprite("test:both", 0), new Sprite("test:down", 0), new Sprite("test:none", 0));
        CtmResources.LoadedRule rule = new CtmResources.LoadedRule(CtmRule.parse(p, "test.properties"),
            tiles, Collections.emptySet());
        IBlockState state = Blocks.GLASS_PANE.getDefaultState();
        for (int current = 0; current < 16; current++) {
            IBakedModel base = bake(current);
            for (int neighbor = 0; neighbor < 16; neighbor++) {
                for (EnumFacing direction : new EnumFacing[]{EnumFacing.UP, EnumFacing.DOWN}) {
                    Map<BlockPos, IBlockState> states = new HashMap<>();
                    placeShape(states, POS, current, state);
                    placeShape(states, POS.offset(direction), neighbor, state);
                    CtmModel model = new CtmModel(base, world(states), POS, Collections.singletonList(rule));
                    List<BakedQuad> quads = model.getQuads(state, null, 0);
                    TextureAtlasSprite connected = tiles.get(direction == EnumFacing.UP ? 0 : 2);
                    long count = quads.stream().filter(q -> q.getSprite() == connected).count();
                    // Shared arms contribute two walls; missing arms contribute one central post wall.
                    assertEquals(2 * Integer.bitCount(current & neighbor) + 4 - Integer.bitCount(current), count,
                        "current=" + current + ", neighbor=" + neighbor + ", direction=" + direction);
                    assertTrue(quads.stream().allMatch(BakedQuad::shouldApplyDiffuseLighting));
                }
            }
        }
    }

    @Test void tJunctionWithIsolatedRiserKeepsTheTopBorderOnItsArms() throws Exception {
        Properties p = new Properties();
        p.setProperty("method", "ctm");
        p.setProperty("matchBlocks", "minecraft:stained_glass_pane");
        p.setProperty("faces", "sides");
        p.setProperty("tiles", "0-46");
        List<TextureAtlasSprite> tiles = new ArrayList<>();
        for (int i = 0; i < 47; i++) tiles.add(new Sprite("test:tile_" + i, 0));
        CtmResources.LoadedRule rule = new CtmResources.LoadedRule(CtmRule.parse(p, "test.properties"),
            tiles, Collections.emptySet());
        IBlockState state = Blocks.STAINED_GLASS_PANE.getDefaultState();
        Map<BlockPos, IBlockState> states = new HashMap<>();
        placeShape(states, POS, 14, state); // west/east/south T, matching the reported scene.
        placeShape(states, POS.up(), 0, state);
        CtmModel model = new CtmModel(bake(14), world(states), POS, Collections.singletonList(rule));
        List<BakedQuad> quads = model.getQuads(state, null, 0);
        List<BakedQuad> north = new ArrayList<>();
        for (BakedQuad quad : quads) if (quad.getFace() == EnumFacing.NORTH) north.add(quad);
        assertEquals(3, north.size());
        assertEquals(2, north.stream().filter(q -> q.getSprite() == tiles.get(2)).count());
        assertEquals(1, north.stream().filter(q -> q.getSprite() == tiles.get(18)).count());
        assertTrue(north.stream().allMatch(BakedQuad::shouldApplyDiffuseLighting));
    }

    private static CtmResources.LoadedRule rule(String block, String tile, TextureAtlasSprite target) {
        Properties p = new Properties();
        p.setProperty("method", "fixed");
        p.setProperty("tiles", "0");
        p.setProperty("faces", "sides");
        if (block != null) p.setProperty("matchBlocks", block);
        if (tile != null) p.setProperty("matchTiles", tile);
        return new CtmResources.LoadedRule(CtmRule.parse(p, "test.properties"), Collections.singletonList(target),
            tile == null ? Collections.emptySet() : Collections.singleton(tile));
    }

    private static IBakedModel bake(int shape) throws Exception {
        List<BakedQuad> general = new ArrayList<>();
        Map<EnumFacing, List<BakedQuad>> culled = new EnumMap<>(EnumFacing.class);
        for (EnumFacing side : EnumFacing.values()) culled.put(side, new ArrayList<>());
        bakePart("pane_post", ModelRotation.X0_Y0, general, culled);
        for (int i = 0; i < 4; i++) {
            if ((shape & (1 << i)) == 0) {
                String[] parts = {"pane_noside", "pane_noside_alt", "pane_noside_alt", "pane_noside"};
                ModelRotation[] rotations = {ModelRotation.X0_Y0, ModelRotation.X0_Y0, ModelRotation.X0_Y90, ModelRotation.X0_Y270};
                bakePart(parts[i], rotations[i], general, culled);
                continue;
            }
            String part = i < 2 ? "pane_side" : "pane_side_alt";
            ModelRotation rotation = (i & 1) == 0 ? ModelRotation.X0_Y0 : ModelRotation.X0_Y90;
            bakePart(part, rotation, general, culled);
        }
        return new SimpleBakedModel(general, culled, false, false, GLASS,
            ItemCameraTransforms.DEFAULT, ItemOverrideList.NONE);
    }

    private static Map<EnumFacing, List<BakedQuad>> faceQuads(IBakedModel model) {
        Map<EnumFacing, List<BakedQuad>> faces = new EnumMap<>(EnumFacing.class);
        for (EnumFacing face : EnumFacing.values()) faces.put(face, model.getQuads(null, face, 0));
        return faces;
    }

    private static void bakePart(String name, ModelRotation rotation, List<BakedQuad> general,
            Map<EnumFacing, List<BakedQuad>> culled) throws Exception {
        try (InputStream stream = PaneRenderingTest.class.getResourceAsStream(ROOT + name + ".json")) {
            assertNotNull(stream, name);
            ModelBlock model = ModelBlock.deserialize(new InputStreamReader(stream, StandardCharsets.UTF_8));
            FaceBakery bakery = new FaceBakery();
            for (BlockPart part : model.getElements()) {
                for (Map.Entry<EnumFacing, BlockPartFace> entry : part.mapFaces.entrySet()) {
                    BlockPartFace face = entry.getValue();
                    BakedQuad quad = bakery.makeBakedQuad(part.positionFrom, part.positionTo, face,
                        "#edge".equals(face.texture) ? EDGE : GLASS, entry.getKey(), rotation, part.partRotation, false, part.shade);
                    if (face.cullFace == null) general.add(quad);
                    else culled.get(rotation.rotateFace(face.cullFace)).add(quad);
                }
            }
        }
    }

    private static void placeShape(Map<BlockPos, IBlockState> states, BlockPos pos, int mask, IBlockState state) {
        states.put(pos, state);
        for (int i = 0; i < 4; i++) if ((mask & (1 << i)) != 0) states.put(pos.offset(DIRECTIONS[i]), state);
    }

    private static IBlockAccess world(Map<BlockPos, IBlockState> states) {
        return (IBlockAccess) Proxy.newProxyInstance(PaneRenderingTest.class.getClassLoader(), new Class<?>[]{IBlockAccess.class},
            (proxy, method, args) -> {
                if ("getBlockState".equals(method.getName())) return states.getOrDefault(args[0], Blocks.AIR.getDefaultState());
                if ("isAirBlock".equals(method.getName())) return !states.containsKey(args[0]);
                if (method.getReturnType() == boolean.class) return false;
                if (method.getReturnType() == int.class) return 0;
                return null;
            });
    }

    private static final class Sprite extends TextureAtlasSprite {
        Sprite(String name, int x) {
            super(name);
            setIconWidth(16);
            setIconHeight(16);
            initSprite(128, 128, x, 0, false);
        }
    }
}
