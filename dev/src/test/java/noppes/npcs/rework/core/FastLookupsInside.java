package noppes.npcs.rework.core;

import static org.junit.Assert.*;
import com.google.common.base.Predicate;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.ClassInheritanceMultiMap;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.chunk.Chunk;

/** Runs in the class loader of {@link FastLookupsPatchTest}, where the game's classes are patched. */
public final class FastLookupsInside {
    private static <T> T shell(Class<T> type) throws Exception {
        Class<?> u = Class.forName("sun.misc.Unsafe");
        Field f = u.getDeclaredField("theUnsafe"); f.setAccessible(true);
        return type.cast(u.getMethod("allocateInstance", Class.class).invoke(f.get(null), type));
    }

    public static class Thing extends Entity {
        Entity[] parts;
        public Thing() { super(null); }
        @Override protected void entityInit() { }
        @Override protected void readEntityFromNBT(NBTTagCompound c) { }
        @Override protected void writeEntityToNBT(NBTTagCompound c) { }
        @Override public boolean equals(Object o) { return this == o; }
        @Override public int hashCode() { return System.identityHashCode(this); }
        @Override public String toString() { return "thing"; }
        @Override public Entity[] getParts() { return this.parts; }
        @Override public void notifyDataManagerChange(DataParameter<?> key) { }
    }

    /** Answers with another box than the stored one. */
    public static final class Odd extends Thing {
        AxisAlignedBB own;
        @Override public AxisAlignedBB getEntityBoundingBox() { return this.own; }
    }

    /** Data of a mod on an item: another number, another kind of tag, or nothing at all. */
    private static final class Mod implements net.minecraftforge.common.capabilities.ICapabilityProvider, net.minecraftforge.common.util.INBTSerializable<net.minecraft.nbt.NBTBase> {
        final net.minecraft.nbt.NBTBase tag;
        Mod(net.minecraft.nbt.NBTBase tag) { this.tag = tag; }
        @Override public boolean hasCapability(net.minecraftforge.common.capabilities.Capability<?> c, net.minecraft.util.EnumFacing f) { return false; }
        @Override public <T> T getCapability(net.minecraftforge.common.capabilities.Capability<T> c, net.minecraft.util.EnumFacing f) { return null; }
        @Override public net.minecraft.nbt.NBTBase serializeNBT() { return this.tag; }
        @Override public void deserializeNBT(net.minecraft.nbt.NBTBase t) { }
    }

    public static void items() throws Exception {
        net.minecraft.init.Bootstrap.register();
        Field stored = noppes.npcs.api.wrapper.ItemStackWrapper.class.getDeclaredField("storedData"); stored.setAccessible(true);
        Random rnd = new Random(20);
        List<net.minecraftforge.common.capabilities.CapabilityDispatcher> all = new ArrayList<net.minecraftforge.common.capabilities.CapabilityDispatcher>();
        for (int i = 0; i < 70; ++i) {
            java.util.Map<net.minecraft.util.ResourceLocation, net.minecraftforge.common.capabilities.ICapabilityProvider> of = new java.util.LinkedHashMap<net.minecraft.util.ResourceLocation, net.minecraftforge.common.capabilities.ICapabilityProvider>();
            int kind = rnd.nextInt(8);
            for (int k = 0; k < 2; ++k) {
                boolean first = kind == 7 ? k == 1 : k == 0; // now and then in the other order
                if (first && kind != 0) {
                    noppes.npcs.api.wrapper.ItemStackWrapper w = shell(noppes.npcs.api.wrapper.ItemStackWrapper.class);
                    NBTTagCompound c = new NBTTagCompound();
                    if (rnd.nextInt(3) == 0) { c.setInteger("a", rnd.nextInt(2)); }
                    stored.set(w, c);
                    of.put(new net.minecraft.util.ResourceLocation("customnpcs", "itemscripteddata"), w);
                } else if (!first && kind > 3) {
                    NBTTagCompound c = new NBTTagCompound();
                    if (rnd.nextBoolean()) { c.setInteger("b", rnd.nextInt(2)); }
                    of.put(new net.minecraft.util.ResourceLocation(rnd.nextInt(4) == 0 ? "other" : "mod", "x"), new Mod(rnd.nextInt(3) == 0 ? new net.minecraft.nbt.NBTTagInt(rnd.nextInt(2)) : c));
                }
            }
            all.add(new net.minecraftforge.common.capabilities.CapabilityDispatcher(of));
        }
        int same = 0;
        for (net.minecraftforge.common.capabilities.CapabilityDispatcher a : all) {
            for (net.minecraftforge.common.capabilities.CapabilityDispatcher b : all) {
                boolean want = a.serializeNBT().equals(b.serializeNBT());
                for (int mode = 0; mode <= 2; ++mode) {
                    EntityTable.setMode(mode);
                    assertEquals("mode " + mode, want, a.areCompatible(b));
                }
                if (want) { ++same; }
            }
            assertEquals(a.serializeNBT().hasNoTags(), a.areCompatible(null));
        }
        assertTrue(same > 200 && same < 4000);
        assertTrue(ItemCaps.compared() > 1000);
        assertEquals(0, ItemCaps.mismatches());
        EntityTable.setMode(0);
    }

    public static void table() throws Exception {
        net.minecraft.init.Bootstrap.register();
        List<DataParameter<Integer>> keys = new ArrayList<DataParameter<Integer>>();
        for (int i = 0; i < 40; ++i) { keys.add(EntityDataManager.<Integer>createKey(Thing.class, DataSerializers.VARINT)); }
        Thing thing = shell(Thing.class);
        for (int mode = 0; mode <= 2; ++mode) {
            EntityTable.setMode(mode);
            EntityTable.reset();
            EntityDataManager m = new EntityDataManager(thing);
            for (int i = keys.size() - 1; i >= 0; --i) { m.register(keys.get(i), i); }
            for (int i = 0; i < keys.size(); ++i) { assertEquals(i, (int) m.get(keys.get(i))); }
            m.set(keys.get(7), 700);
            assertEquals(700, (int) m.get(keys.get(7)));
            assertTrue(m.isDirty());
            assertEquals("new values are unsent too", 40, m.getDirty().size());
            m.set(keys.get(7), 701);
            assertEquals(1, m.getDirty().size());
            assertEquals(40, m.getAll().size());
            assertEquals(0, EntityTable.mismatches());
            assertEquals(mode == 2, EntityTable.compared() > 40);
            // An unknown key fails as in the original: no entry, so a NullPointerException.
            try {
                new EntityDataManager(thing).get(keys.get(3));
                fail();
            } catch (NullPointerException expected) { }
        }
        EntityTable.setMode(EntityTable.ON);
        EntityDataManager m = new EntityDataManager(thing);
        m.register(keys.get(0), 5);
        Field f = EntityDataManager.class.getDeclaredField(EntityTablePatch.FIELD);
        f.setAccessible(true);
        assertNotNull("the array is really used", ((Object[]) f.get(m))[keys.get(0).getId()]);
    }

    private static AxisAlignedBB box(double x, double y, double z, double w, double h) {
        return new AxisAlignedBB(x - w / 2, y, z - w / 2, x + w / 2, y + h, z + w / 2);
    }

    private static AxisAlignedBB somewhere(Random r) {
        return box(r.nextDouble() * 9, r.nextDouble() * 20, r.nextDouble() * 9, 0.3D + r.nextDouble() * 2, 0.5D + r.nextDouble() * 3);
    }

    @SuppressWarnings("unchecked")
    /** A box written past the setter: a sampled search notices, from then on the original runs. */
    public static void unseen() throws Exception {
        Chunk chunk = shell(Chunk.class);
        ClassInheritanceMultiMap<Entity>[] lists = new ClassInheritanceMultiMap[] { new ClassInheritanceMultiMap<Entity>(Entity.class) };
        Field f = Chunk.class.getDeclaredField("entityLists");
        f.setAccessible(true);
        f.set(chunk, lists);
        AxisAlignedBB far = new AxisAlignedBB(50, 1, 50, 51, 2, 51), here = new AxisAlignedBB(0, 1, 0, 1, 2, 1);
        Thing last = null;
        for (int i = 0; i < 40; ++i) {
            last = shell(Thing.class);
            last.setEntityBoundingBox(far);
            lists[0].add(last);
        }
        Crowd.setMode(Crowd.ON);
        List<Entity> out = new ArrayList<Entity>();
        chunk.getEntitiesWithinAABBForEntity(null, here, out, null);
        assertEquals(0, out.size());
        Field box = Entity.class.getDeclaredField("boundingBox");
        box.setAccessible(true);
        box.set(last, here);
        chunk.getEntitiesWithinAABBForEntity(null, here, out, null);
        assertEquals("the copy cannot know", 0, out.size());
        for (int i = 0; i < Crowd.SAMPLE; ++i) { chunk.getEntitiesWithinAABBForEntity(null, here, out, null); }
        assertEquals(1, Crowd.mismatches());
        for (int i = 0; i < 3; ++i) {
            out.clear();
            chunk.getEntitiesWithinAABBForEntity(null, here, out, null);
            assertEquals(java.util.Collections.<Entity>singletonList(last), out);
        }
    }

    public static void crowd() throws Exception {
        final Predicate<Entity> filter = new Predicate<Entity>() {
            @Override public boolean apply(Entity e) { return (System.identityHashCode(e) & 3) != 0; }
        };
        int found = 0, typed = 0;
        for (int seed = 0; seed < 60; ++seed) {
            Random r = new Random(seed);
            Chunk chunk = shell(Chunk.class);
            ClassInheritanceMultiMap<Entity>[] lists = new ClassInheritanceMultiMap[4];
            for (int i = 0; i < lists.length; ++i) { lists[i] = new ClassInheritanceMultiMap<Entity>(Entity.class); }
            Field f = Chunk.class.getDeclaredField("entityLists");
            f.setAccessible(true);
            f.set(chunk, lists);
            List<Thing> all = new ArrayList<Thing>();
            int[] at = new int[600];
            for (int i = 0; i < 30 + r.nextInt(300); ++i) {
                Thing t = i % 20 == 5 ? shell(Odd.class) : shell(Thing.class);
                AxisAlignedBB b = somewhere(r);
                t.setEntityBoundingBox(b);
                if (t instanceof Odd) { ((Odd) t).own = somewhere(r); }
                if (i % 30 == 7) {
                    Thing part = shell(Thing.class);
                    part.setEntityBoundingBox(b.offset(0.5D, 0, 0));
                    t.parts = new Entity[] { part };
                }
                at[i] = r.nextInt(lists.length);
                all.add(t);
                lists[at[i]].add(t);
                // Listed in two sections, as a careless mod does.
                if (i % 50 == 9) { lists[(at[i] + 1) % lists.length].add(t); }
            }
            for (int step = 0; step < 200; ++step) {
                int i = r.nextInt(all.size());
                Thing t = all.get(i);
                switch (r.nextInt(6)) {
                    case 0:
                        lists[at[i]].remove(t);
                        at[i] = r.nextInt(lists.length);
                        lists[at[i]].add(t);
                        break;
                    case 1:
                        lists[at[i]].remove(t);
                        break;
                    case 2:
                        if (!lists[at[i]].contains(t)) { lists[at[i]].add(t); }
                        break;
                    default:
                        t.setEntityBoundingBox(somewhere(r));
                        if (t instanceof Odd) { ((Odd) t).own = somewhere(r); }
                }
                AxisAlignedBB search = all.get(r.nextInt(all.size())).getEntityBoundingBox().grow(r.nextInt(3));
                Entity exclude = r.nextInt(4) == 0 ? null : t;
                Predicate<Entity> use = r.nextBoolean() ? filter : null;
                List<Entity> expected = new ArrayList<Entity>(), fast = new ArrayList<Entity>(), verified = new ArrayList<Entity>();
                Crowd.setMode(Crowd.ORIGINAL);
                chunk.getEntitiesWithinAABBForEntity(exclude, search, expected, use);
                Crowd.setMode(Crowd.ON);
                chunk.getEntitiesWithinAABBForEntity(exclude, search, fast, use);
                Crowd.setMode(Crowd.VERIFY);
                chunk.getEntitiesWithinAABBForEntity(exclude, search, verified, use);
                assertEquals("seed " + seed + " step " + step, expected, fast);
                assertEquals(expected, verified);
                found += expected.size();
                Class<? extends Entity> type = r.nextInt(3) == 0 ? Odd.class : r.nextBoolean() ? Thing.class : Entity.class;
                List<Entity> byClass = new ArrayList<Entity>(), quick = new ArrayList<Entity>(), checked = new ArrayList<Entity>();
                Crowd.setMode(Crowd.ORIGINAL);
                chunk.getEntitiesOfTypeWithinAABB(type, search, byClass, use);
                Crowd.setMode(Crowd.ON);
                chunk.getEntitiesOfTypeWithinAABB(type, search, quick, use);
                Crowd.setMode(Crowd.VERIFY);
                chunk.getEntitiesOfTypeWithinAABB(type, search, checked, use);
                assertEquals("by class, seed " + seed + " step " + step, byClass, quick);
                assertEquals(byClass, checked);
                typed += byClass.size();
            }
        }
        assertTrue("typed " + typed, typed > 5000);
        assertTrue("found " + found, found > 10000);
        assertEquals(0, Crowd.mismatches());
        assertTrue(Crowd.compared() > 1000);
        assertTrue(SectionBoxes.ownBox(Odd.class));
        assertFalse(SectionBoxes.ownBox(Thing.class));
    }

    private static void set(Class<?> c, Object o, String name, Object v) throws Exception {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        f.set(o, v);
    }

    private static net.minecraft.world.chunk.storage.ExtendedBlockStorage[] terrain(Random r) {
        // No fences or stairs: those look at their neighbours, also in a chunk that is missing here.
        net.minecraft.block.state.IBlockState[] palette = { net.minecraft.init.Blocks.STONE.getDefaultState(),
                net.minecraft.init.Blocks.HOPPER.getDefaultState(), net.minecraft.init.Blocks.STONE_SLAB.getDefaultState(),
                net.minecraft.init.Blocks.WATER.getDefaultState(), net.minecraft.init.Blocks.SNOW_LAYER.getDefaultState(),
                net.minecraft.init.Blocks.CAULDRON.getDefaultState(), net.minecraft.init.Blocks.LADDER.getDefaultState() };
        net.minecraft.world.chunk.storage.ExtendedBlockStorage[] all = new net.minecraft.world.chunk.storage.ExtendedBlockStorage[16];
        for (int s : new int[] { 0, 1, 15 }) {
            all[s] = new net.minecraft.world.chunk.storage.ExtendedBlockStorage(s << 4, true);
            for (int i = 0; i < 900; ++i) {
                all[s].set(r.nextInt(16), r.nextInt(16), r.nextInt(16), palette[r.nextInt(palette.length)]);
            }
        }
        return all;
    }

    /** The real World and ChunkProviderServer over real chunks. */
    @SuppressWarnings("unchecked")
    /** The bytes of a save: sections of few and many kinds of blocks, also with numbers past 4095, in every mode. */
    private static void saving(List<Chunk> chunks, Random r) {
        List<net.minecraft.world.chunk.BlockStateContainer> all = new ArrayList<net.minecraft.world.chunk.BlockStateContainer>();
        for (Chunk c : chunks) { for (net.minecraft.world.chunk.storage.ExtendedBlockStorage s : c.getBlockStorageArray()) { if (s != null) { all.add(s.getData()); } } }
        List<net.minecraft.block.state.IBlockState> states = new ArrayList<net.minecraft.block.state.IBlockState>();
        for (net.minecraft.block.state.IBlockState s : net.minecraft.block.Block.BLOCK_STATE_IDS) { states.add(s); }
        for (int kinds : new int[] { 1, 2, 15, 16, 17, 31, 40, 70, 130, 250, 256, 257, 600 }) {
            net.minecraft.world.chunk.BlockStateContainer c = new net.minecraft.world.chunk.BlockStateContainer();
            for (int i = 0; i < 4096; ++i) { c.set(i & 15, i >> 8, i >> 4 & 15, states.get((r.nextInt(kinds) * 31 + kinds) % states.size())); }
            all.add(c);
        }
        int high = 0, quick = 0;
        for (net.minecraft.world.chunk.BlockStateContainer c : all) {
            byte[][] blocks = new byte[3][4096];
            net.minecraft.world.chunk.NibbleArray[] low = new net.minecraft.world.chunk.NibbleArray[3], add = new net.minecraft.world.chunk.NibbleArray[3];
            for (int mode = 0; mode < 3; ++mode) {
                ChunkMap.setMode(mode);
                low[mode] = new net.minecraft.world.chunk.NibbleArray();
                java.util.Arrays.fill(low[mode].getData(), (byte) 0x5A);
                add[mode] = c.getDataForNBT(blocks[mode], low[mode]);
                org.junit.Assert.assertArrayEquals(blocks[0], blocks[mode]);
                org.junit.Assert.assertArrayEquals(low[0].getData(), low[mode].getData());
                assertEquals(add[0] == null, add[mode] == null);
                if (add[0] != null) { ++high; org.junit.Assert.assertArrayEquals(add[0].getData(), add[mode].getData()); }
            }
            ++quick;
        }
        assertTrue("sections " + quick, quick > 60);
        assertEquals(0, ChunkMap.mismatches());
    }

    public static void blocks() throws Exception {
        net.minecraft.init.Bootstrap.register();
        Random r = new Random(5);
        net.minecraft.world.WorldServer world = shell(net.minecraft.world.WorldServer.class);
        net.minecraft.world.gen.ChunkProviderServer provider = new net.minecraft.world.gen.ChunkProviderServer(world, null, null);
        assertTrue("the provider creates the new map", provider.id2ChunkMap instanceof ChunkMap);
        net.minecraft.world.storage.WorldInfo info = shell(net.minecraft.world.storage.WorldInfo.class);
        info.setTerrainType(net.minecraft.world.WorldType.DEFAULT);
        net.minecraft.world.border.WorldBorder border = new net.minecraft.world.border.WorldBorder();
        set(net.minecraft.world.World.class, world, "chunkProvider", provider);
        set(net.minecraft.world.World.class, world, "worldInfo", info);
        set(net.minecraft.world.World.class, world, "worldBorder", border);
        List<Chunk> chunks = new ArrayList<Chunk>();
        for (int x = -2; x <= 2; ++x) {
            for (int z = -2; z <= 2; ++z) {
                Chunk c = shell(Chunk.class);
                set(Chunk.class, c, "x", x);
                set(Chunk.class, c, "z", z);
                set(Chunk.class, c, "world", world);
                set(Chunk.class, c, "storageArrays", terrain(r));
                chunks.add(c);
                if (x != 1 || z != 1) { provider.id2ChunkMap.put(net.minecraft.util.math.ChunkPos.asLong(x, z), c); }
            }
        }
        java.lang.reflect.Method boxes = net.minecraft.world.World.class.getDeclaredMethod("getCollisionBoxes", Entity.class,
                AxisAlignedBB.class, boolean.class, List.class);
        boxes.setAccessible(true);
        Thing thing = shell(Thing.class);
        int found = 0;
        for (int i = 0; i < 6000; ++i) {
            // Around the origin and across the missing chunk, below and above the world, sometimes at a near border.
            if (i == 4000) { border.setTransition(30.0D); }
            double y = i % 10 == 0 ? -3 + r.nextDouble() * 4 : i % 10 == 1 ? 252 + r.nextDouble() * 6 : r.nextDouble() * 30;
            AxisAlignedBB box = box(r.nextDouble() * 60 - 30, y, r.nextDouble() * 60 - 30, 0.3D + r.nextDouble() * 2, 0.5D + r.nextDouble() * 3);
            Entity entity = r.nextInt(5) == 0 ? null : thing;
            thing.posX = (box.minX + box.maxX) / 2;
            thing.posZ = (box.minZ + box.maxZ) / 2;
            boolean outside = r.nextBoolean();
            List<AxisAlignedBB>[] out = new List[3];
            boolean[] result = new boolean[3], flag = new boolean[3], kept = new boolean[3];
            for (int mode = 0; mode < 3; ++mode) {
                ChunkMap.setMode(mode);
                for (Chunk c : chunks) { c.unloadQueued = true; }
                out[mode] = new ArrayList<AxisAlignedBB>();
                if (i % 3 == 0) { out[mode].add(box(1, 2, 3, 4, 5)); }
                thing.setOutsideBorder(outside);
                result[mode] = (Boolean) boxes.invoke(world, entity, box, false, out[mode]);
                flag[mode] = thing.isOutsideBorder();
                int bits = 0;
                for (Chunk c : chunks) { bits = bits * 2 + (c.unloadQueued ? 1 : 0); }
                kept[mode] = bits == (1 << 25) - 1;
                if (mode > 0) {
                    assertEquals("boxes " + i, out[0], out[mode]);
                    assertEquals(result[0], result[mode]);
                    assertEquals("border flag " + i, flag[0], flag[mode]);
                    assertEquals("chunks kept " + i, kept[0], kept[mode]);
                }
            }
            found += out[0].size();
            // The loaded chunks change in every way the game changes them.
            if (i % 40 == 0) {
                Chunk c = chunks.get(r.nextInt(chunks.size()));
                long key = net.minecraft.util.math.ChunkPos.asLong(c.x, c.z);
                ChunkMap.setMode(ChunkMap.ON);
                boolean loaded = provider.id2ChunkMap.get(key) != null;
                assertEquals(loaded, provider.chunkExists(c.x, c.z));
                if (loaded) { assertSame(provider.id2ChunkMap.get(key), world.getChunkFromChunkCoords(c.x, c.z)); }
                if (loaded && r.nextBoolean()) {
                    java.util.Iterator<Chunk> it = provider.id2ChunkMap.values().iterator();
                    while (it.hasNext()) { if (it.next() == c) { it.remove(); } }
                } else if (loaded) {
                    provider.id2ChunkMap.remove(key);
                } else {
                    provider.id2ChunkMap.put(key, c);
                }
                assertEquals(!loaded, provider.chunkExists(c.x, c.z));
                if (!loaded) { assertSame(c, world.getChunkFromChunkCoords(c.x, c.z)); }
            }
        }
        assertTrue("found " + found, found > 10000);
        saving(chunks, r);
        assertTrue(ChunkMap.compared() > 5000);
        assertEquals(0, ChunkMap.mismatches());
        // Every written block and every chunk that comes or goes is counted, on the watched thread only.
        BlockChanges.watch(Thread.currentThread());
        final net.minecraft.world.chunk.storage.ExtendedBlockStorage section = new net.minecraft.world.chunk.storage.ExtendedBlockStorage(0, true);
        int count = BlockChanges.count();
        section.set(1, 2, 3, net.minecraft.init.Blocks.STONE.getDefaultState());
        assertEquals(count + 1, BlockChanges.count());
        section.getData().set(4, 5, 6, net.minecraft.init.Blocks.STONE.getDefaultState());
        assertEquals(count + 2, BlockChanges.count());
        assertEquals(net.minecraft.init.Blocks.STONE.getDefaultState(), section.get(4, 5, 6));
        section.getData().setDataFromNBT(new byte[4096], new net.minecraft.world.chunk.NibbleArray(), null);
        assertEquals(count + 4098, BlockChanges.count());
        provider.id2ChunkMap.put(99L, chunks.get(0));
        provider.id2ChunkMap.remove(99L);
        assertEquals(count + 4100, BlockChanges.count());
        Thread writer = new Thread() { @Override public void run() { section.set(1, 2, 3, net.minecraft.init.Blocks.AIR.getDefaultState()); } };
        writer.start();
        writer.join();
        assertEquals(count + 4100, BlockChanges.count());
        // The map asked from another thread answers the original way.
        final net.minecraft.world.gen.ChunkProviderServer p = provider;
        final Chunk[] other = { chunks.get(0) };
        Thread t = new Thread() { @Override public void run() { other[0] = ChunkMap.near(p, 0, 0); } };
        t.start();
        t.join();
        assertNull(other[0]);
    }
}
