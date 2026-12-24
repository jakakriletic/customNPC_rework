package si.ladja.xaerofleet.diorama;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;

/**
 * Block colours from the game's own models, textures and biome tints, so mod blocks and resource packs come out
 * right without a list. Models are only touched on the client thread; other threads ask and wait.
 */
final class BlockLooks implements LookSource {
    /** What a state looks like before the biome colours it. */
    private static final class Base {
        int kind, level;
        /** Average colours, and which tint they take (-1: none). */
        int top, side, topTint = -1, sideTint = -1;
    }

    private static final int WATER_COLOUR = 0x3B6CB4;

    private final Map<Long, Long> known = new ConcurrentHashMap<>();
    private final Map<Integer, Base> bases = new HashMap<>();
    private final Map<TextureAtlasSprite, int[]> sprites = new HashMap<>();
    private final Map<Integer, Integer> underneath = new ConcurrentHashMap<>();
    private final ThreadLocal<Set<Long>> missing = ThreadLocal.withInitial(HashSet::new);

    private static long key(int state, int biome) { return (long) biome << 32 | state & 0xFFFFFFFFL; }

    @Override public long look(int state, int biome) {
        long k = key(state, biome);
        Long l = known.get(k);
        if (l != null) return l;
        if (Minecraft.getMinecraft().isCallingFromMinecraftThread()) return find(k);
        missing.get().add(k);
        return PENDING;
    }

    @Override public boolean resolve() {
        Set<Long> ask = missing.get();
        if (ask.isEmpty()) return false;
        List<Long> all = new ArrayList<>(ask);
        ask.clear();
        try {
            // In small bites, so that a region full of new blocks does not hold up a frame.
            for (int i = 0; i < all.size(); i += 24) {
                final List<Long> part = all.subList(i, Math.min(all.size(), i + 24));
                Minecraft.getMinecraft().addScheduledTask(() -> { for (long k : part) if (!known.containsKey(k)) find(k); })
                        .get(20, TimeUnit.SECONDS);
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    @Override public int under(int state, int depth) {
        return underneath.computeIfAbsent(state << 1 | (depth > 3 ? 1 : 0), k -> below(state, depth > 3));
    }

    private static int below(int id, boolean deep) {
        IBlockState s = Block.getStateById(id);
        Block b = s.getBlock();
        Material m = s.getMaterial();
        if (b == Blocks.SAND) {
            boolean red = b.getMetaFromState(s) == 1;
            return deep ? Block.getStateId((red ? Blocks.RED_SANDSTONE : Blocks.SANDSTONE).getDefaultState()) : id;
        }
        if (m == Material.GRASS || b == Blocks.GRASS_PATH || b == Blocks.FARMLAND || b == Blocks.MYCELIUM) {
            return Block.getStateId((deep ? Blocks.STONE : Blocks.DIRT).getDefaultState());
        }
        if (m == Material.GROUND || b == Blocks.GRAVEL) return deep ? Block.getStateId(Blocks.STONE.getDefaultState()) : id;
        if (m == Material.SNOW || m == Material.CRAFTED_SNOW) return Block.getStateId((deep ? Blocks.STONE : Blocks.DIRT).getDefaultState());
        return id;
    }

    /** Forgets every colour, after the resource packs changed. */
    void clear() {
        known.clear();
        bases.clear();
        sprites.clear();
    }

    // -------------------------------------------------------- client thread

    private long find(long k) {
        long look;
        try {
            look = paint((int) k, (int) (k >> 32));
        } catch (RuntimeException | LinkageError e) {
            look = Look.of(Look.SOLID, 0, 0x7F7F7F, 0x7F7F7F);
        }
        known.put(k, look);
        return look;
    }

    private long paint(int id, int biome) {
        IBlockState state = Block.getStateById(id);
        Base b = bases.get(id);
        if (b == null) bases.put(id, b = base(state));
        if (b.kind == Look.AIR) return 0;
        return Look.of(b.kind, b.level, tinted(b.top, b.topTint, state, biome), tinted(b.side, b.sideTint, state, biome));
    }

    private static int tinted(int colour, int tint, IBlockState state, int biome) {
        if (tint < 0) return colour;
        int by = Minecraft.getMinecraft().getBlockColors().colorMultiplier(state, new OneBiome(state, biome), HERE, tint);
        if (by == -1) return colour;
        return (colour >> 16 & 255) * (by >> 16 & 255) / 255 << 16 | (colour >> 8 & 255) * (by >> 8 & 255) / 255 << 8
                | (colour & 255) * (by & 255) / 255;
    }

    private Base base(IBlockState state) {
        Base b = new Base();
        Block block = state.getBlock();
        Material m = state.getMaterial();
        if (block == Blocks.AIR || m == Material.AIR || block == Blocks.BARRIER) return b;
        b.level = Math.min(15, state.getLightValue());
        if (m == Material.WATER && (block == Blocks.WATER || block == Blocks.FLOWING_WATER || state.getRenderType() == EnumBlockRenderType.LIQUID)) {
            b.kind = Look.WATER;
            b.level = 0;
            b.top = b.side = WATER_COLOUR;
            b.topTint = b.sideTint = 0;
            return b;
        }
        if (m == Material.LAVA) {
            b.kind = Look.LAVA;
            b.level = 15;
            b.top = b.side = 0xD2621B;
            return b;
        }
        if (state.getRenderType() == EnumBlockRenderType.INVISIBLE) return b;
        if (m.isLiquid()) {
            b.kind = Look.WATER;
            int c = m.getMaterialMapColor().colorValue;
            b.top = b.side = c == 0 ? WATER_COLOUR : c;
            return b;
        }
        shape(b, state, m);
        IBakedModel model = Minecraft.getMinecraft().getBlockRendererDispatcher().getModelForState(state);
        int[] top = new int[2], side = new int[2];
        boolean t = colour(model, state, EnumFacing.UP, top), s = colour(model, state, EnumFacing.SOUTH, side);
        if (!t && !s) {
            // Drawn by a tile entity (chests, heads, mod machines): the breaking particles say its colour.
            int[] p = average(model.getParticleTexture());
            top[0] = p[1] > 8 && !"missingno".equals(model.getParticleTexture().getIconName()) ? p[0] : mapColour(state);
            top[1] = -1;
            t = true;
        }
        if (!t) top = side;
        if (!s) side = top;
        b.top = top[0];
        b.topTint = top[1];
        b.side = side[0];
        b.sideTint = side[1];
        return b;
    }

    /** Whole blocks and what comes close stand up; thin and low things only colour the ground they are on. */
    private static void shape(Base b, IBlockState state, Material m) {
        if (m == Material.LEAVES) { b.kind = Look.LEAVES; return; }
        if (state.isOpaqueCube()) { b.kind = Look.SOLID; return; }
        if (m == Material.ICE || m == Material.PACKED_ICE || state.isFullCube() && m != Material.PLANTS && m != Material.VINE) { b.kind = Look.SOLID; return; }
        AxisAlignedBB box = Block.FULL_BLOCK_AABB;
        try {
            box = state.getBoundingBox(new OneBiome(state, 1), HERE);
        } catch (RuntimeException | LinkageError ignored) { }
        double wide = Math.min(1, box.maxX - box.minX), deep = Math.min(1, box.maxZ - box.minZ), high = box.maxY - box.minY;
        boolean grows = m == Material.PLANTS || m == Material.VINE || m == Material.WEB;
        if (!grows && high >= 0.4 && wide >= 0.45 && deep >= 0.45) { b.kind = m == Material.GLASS ? Look.GLASS : Look.SOLID; return; }
        b.kind = Look.COVER;
        int light = b.level;
        // Snow and carpets hide the ground, flowers and torches only speckle it.
        double cover = grows ? 0.4 : wide * deep >= 0.95 ? 1 : Math.max(0.15, wide * deep * 0.8);
        b.level = (int) Math.round(Math.min(1, cover + light / 60.0) * 15);
    }

    private static int mapColour(IBlockState state) {
        int c = state.getMapColor(new OneBiome(state, 1), HERE).colorValue;
        return c == 0 ? 0x8A8A8A : c;
    }

    /** Average colour of the quads facing this way, all others if there are none; {@code out}: colour, tint. */
    private boolean colour(IBakedModel model, IBlockState state, EnumFacing side, int[] out) {
        List<BakedQuad> quads = new ArrayList<>(model.getQuads(state, side, 0L));
        List<BakedQuad> loose = model.getQuads(state, null, 0L);
        for (BakedQuad q : loose) if (q.getFace() == side) quads.add(q);
        if (quads.isEmpty()) quads.addAll(loose);
        float r = 0, g = 0, b = 0, w = 0;
        int tint = -1;
        boolean plain = false;
        for (BakedQuad q : quads) {
            if (q.getSprite() == null) continue;
            int[] c = average(q.getSprite());
            if (c[1] == 0) continue;
            if (q.hasTintIndex()) {
                // Grass sides: the overlay is a thin rim; what counts is the earth below it.
                if (plain && c[1] < 128) continue;
                tint = q.getTintIndex();
            } else {
                plain = true;
            }
            r += Look.linear(c[0] >> 16) * c[1];
            g += Look.linear(c[0] >> 8) * c[1];
            b += Look.linear(c[0]) * c[1];
            w += c[1];
        }
        if (w == 0) return false;
        out[0] = Look.srgb(r / w) << 16 | Look.srgb(g / w) << 8 | Look.srgb(b / w);
        out[1] = tint;
        return true;
    }

    /** Average colour and opacity (0..255) of a texture. */
    private int[] average(TextureAtlasSprite sprite) {
        int[] done = sprites.get(sprite);
        if (done != null) return done;
        int[] pixels = null;
        try {
            int[][] frame = sprite.getFrameCount() > 0 ? sprite.getFrameTextureData(0) : null;
            if (frame != null && frame.length > 0) pixels = frame[0];
        } catch (RuntimeException ignored) { }
        if (pixels == null) pixels = file(sprite.getIconName());
        int[] out = {0x7F7F7F, 255};
        if (pixels != null && pixels.length > 0) {
            float r = 0, g = 0, b = 0;
            long w = 0;
            for (int p : pixels) {
                int a = p >>> 24;
                if (a < 26) continue;
                r += Look.linear(p >> 16) * a;
                g += Look.linear(p >> 8) * a;
                b += Look.linear(p) * a;
                w += a;
            }
            out = w == 0 ? new int[] {0, 0} : new int[] {Look.srgb(r / w) << 16 | Look.srgb(g / w) << 8 | Look.srgb(b / w), (int) (w / pixels.length)};
        }
        sprites.put(sprite, out);
        return out;
    }

    /** Some mods let the game forget texture data once it is on the graphics card: read the picture itself. */
    private static int[] file(String icon) {
        ResourceLocation name = new ResourceLocation(icon);
        try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(
                new ResourceLocation(name.getNamespace(), "textures/" + name.getPath() + ".png")).getInputStream()) {
            BufferedImage image = ImageIO.read(in);
            int w = image.getWidth(), h = Math.min(w, image.getHeight());
            return image.getRGB(0, 0, w, h, null, 0, w);
        } catch (Exception e) {
            return null;
        }
    }

    private static final BlockPos HERE = new BlockPos(0, 64, 0);

    /** A world of one block in one biome, for tints and shapes. */
    private static final class OneBiome implements IBlockAccess {
        private final IBlockState state;
        private final Biome biome;
        OneBiome(IBlockState state, int biome) {
            this.state = state;
            this.biome = Biome.getBiome(biome, Biomes.PLAINS);
        }
        @Override public TileEntity getTileEntity(BlockPos pos) { return null; }
        @Override public int getCombinedLight(BlockPos pos, int light) { return 15 << 20; }
        @Override public IBlockState getBlockState(BlockPos pos) { return pos.equals(HERE) ? state : Blocks.AIR.getDefaultState(); }
        @Override public boolean isAirBlock(BlockPos pos) { return !pos.equals(HERE); }
        @Override public Biome getBiome(BlockPos pos) { return biome; }
        @Override public int getStrongPower(BlockPos pos, EnumFacing direction) { return 0; }
        @Override public WorldType getWorldType() { return WorldType.DEFAULT; }
        @Override public boolean isSideSolid(BlockPos pos, EnumFacing side, boolean fallback) { return fallback; }
    }
}
