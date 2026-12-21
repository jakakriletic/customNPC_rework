package noppes.npcs.rework.nav;

import static org.junit.Assert.*;
import java.lang.reflect.Field;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.pathfinding.*;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

/** Real WalkNodeProcessor over real block states; no synthetic replacement for its neighbours. */
public class PathDiagonalTest {
    @BeforeClass public static void blocks() { Bootstrap.register(); }
    @After public void reset() { PathDiagonal.setMode(0); PathDiagonal.reset(); }

    // Allocate just the world/entity shells. No game, chunk provider, IO, or entity AI is launched.
    private static <T> T shell(Class<T> type) throws Exception {
        Class<?> u = Class.forName("sun.misc.Unsafe");
        Field f = u.getDeclaredField("theUnsafe"); f.setAccessible(true);
        return type.cast(u.getMethod("allocateInstance", Class.class).invoke(f.get(null), type));
    }
    private static final class Scene extends World {
        Map<BlockPos, IBlockState> blocks;
        private Scene() { super(null, null, null, null, false); }
        @Override protected IChunkProvider createChunkProvider() { return null; }
        @Override protected boolean isChunkLoaded(int x, int z, boolean empty) { return true; }
        @Override public IBlockState getBlockState(BlockPos p) {
            IBlockState state = blocks.get(p);
            return state != null ? state : (p.getY() < 4 ? Blocks.STONE : Blocks.AIR).getDefaultState();
        }
        @Override public boolean isAirBlock(BlockPos p) { return getBlockState(p).getMaterial() == Material.AIR; }
        @Override public boolean collidesWithAnyBlock(AxisAlignedBB box) {
            for (int x = (int)Math.floor(box.minX); x < Math.ceil(box.maxX); ++x) {
                for (int y = (int)Math.floor(box.minY); y < Math.ceil(box.maxY); ++y) {
                    for (int z = (int)Math.floor(box.minZ); z < Math.ceil(box.maxZ); ++z) {
                        BlockPos p = new BlockPos(x, y, z);
                        AxisAlignedBB b = getBlockState(p).getCollisionBoundingBox(this, p);
                        if (b != null && b.offset(p).intersects(box)) { return true; }
                    }
                }
            }
            return false;
        }
    }
    private static final class Mob extends EntityLiving {
        Map<PathNodeType, Float> priorities;
        private Mob() { super(null); }
        @Override public float getPathPriority(PathNodeType t) {
            return priorities.containsKey(t) ? priorities.get(t) : t.getPriority();
        }
        @Override public void setPathPriority(PathNodeType t, float v) { priorities.put(t, v); }
        @Override public int getMaxFallHeight() { return 3; }
    }
    private static Scene scene() throws Exception {
        Scene s = shell(Scene.class); s.blocks = new HashMap<BlockPos, IBlockState>(); return s;
    }
    private static Mob mob(Scene s, float width) throws Exception {
        Mob m = shell(Mob.class); m.priorities = new EnumMap<PathNodeType, Float>(PathNodeType.class);
        m.width = width; m.height = 1.8F; m.stepHeight = 0.6F; m.world = s; m.onGround = true;
        m.posX = 0.5D; m.posY = 4; m.posZ = 0.5D;
        m.setEntityBoundingBox(new AxisAlignedBB(0.5D-width/2, 4, 0.5D-width/2, 0.5D+width/2, 5.8D, 0.5D+width/2));
        return m;
    }
    private static PathPoint[] options(Scene s, Mob m, int mode) {
        RwWalkNodeProcessor p = new RwWalkNodeProcessor(); p.setCanEnterDoors(true);
        p.setCanOpenDoors(true); p.setDiagonal(mode == 1); p.init(s, m);
        try {
            PathPoint[] values = new PathPoint[32];
            int n = p.findPathOptions(values, new PathPoint(0, 4, 0), new PathPoint(5, 4, 5), 32);
            return java.util.Arrays.copyOf(values, n);
        } finally { p.postProcess(); }
    }
    private static boolean contains(PathPoint[] values, int x, int y, int z) {
        for (PathPoint p : values) { if (p.equals(new PathPoint(x,y,z))) { return true; } } return false;
    }
    private static int[] points(Path p) {
        if (p == null) { return new int[0]; }
        int[] values = new int[p.getCurrentPathLength()*3];
        for (int i=0; i<p.getCurrentPathLength(); ++i) {
            PathPoint q=p.getPathPointFromIndex(i); values[3*i]=q.x; values[3*i+1]=q.y; values[3*i+2]=q.z;
        } return values;
    }

    @Test public void actualFlatGraphHasFourNewDiagonalsOnlyWhenOn() throws Exception {
        Scene s=scene(); Mob m=mob(s,0.6F);
        for (int dx : new int[]{-1,1}) { for (int dz : new int[]{-1,1}) {
            assertFalse(contains(options(s,m,0),dx,4,dz));
            assertTrue(contains(options(s,m,1),dx,4,dz));
        } }
        assertEquals(4,options(s,m,0).length); assertEquals(8,options(s,m,1).length);
    }
    @Test public void cornersFencesWaterDangerDoorsAndStepsHaveNoShortcut() throws Exception {
        for (IBlockState state : new IBlockState[]{Blocks.STONE.getDefaultState(), Blocks.OAK_FENCE.getDefaultState(),
                Blocks.WATER.getDefaultState(), Blocks.FIRE.getDefaultState(), Blocks.CACTUS.getDefaultState(),
                Blocks.OAK_DOOR.getDefaultState(), Blocks.OAK_DOOR.getDefaultState().withProperty(BlockDoor.OPEN,true)}) {
            Scene s=scene(); Mob m=mob(s,0.6F);
            s.blocks.put(new BlockPos(1,4,0),state);
            assertFalse(state.toString(),contains(options(s,m,1),1,4,1));
        }
    }
    @Test public void unsupportedOrUnevenDiagonalDoesNotSkipFallRules() throws Exception {
        Scene s=scene(); Mob m=mob(s,0.6F);
        s.blocks.put(new BlockPos(1,3,1),Blocks.AIR.getDefaultState());
        assertFalse(contains(options(s,m,1),1,4,1));
        s.blocks.put(new BlockPos(1,3,1),Blocks.STONE_SLAB.getDefaultState());
        assertFalse(contains(options(s,m,1),1,4,1));
    }
    @Test public void fullWideHitboxAndLowCeilingAreChecked() throws Exception {
        Scene s=scene(); Mob m=mob(s,1.4F);
        assertTrue(contains(options(s,m,1),1,4,1));
        s.blocks.put(new BlockPos(2,5,0),Blocks.STONE.getDefaultState());
        assertFalse(contains(options(s,m,1),1,4,1));
        assertTrue("normal hitbox does not touch that corner",contains(options(s,mob(s,0.6F),1),1,4,1));
    }
    @Test public void forgeDangerHookSeesEntityAndCannotBeBypassed() throws Exception {
        final Mob[] expected=new Mob[1]; final int[] seen={0};
        Block danger=new Block(Material.ROCK) {
            @Override public PathNodeType getAiPathNodeType(IBlockState state, net.minecraft.world.IBlockAccess w,
                    BlockPos pos, EntityLiving e) {
                if (e == expected[0]) { ++seen[0]; } return PathNodeType.DAMAGE_OTHER;
            }
        };
        Scene s=scene(); Mob m=mob(s,0.6F); expected[0]=m;
        s.blocks.put(new BlockPos(1,3,1),danger.getDefaultState());
        assertFalse(contains(options(s,m,1),1,4,1)); assertTrue(seen[0]>0);
    }
    @Test public void positiveAndNegativeEntityPrioritiesAreNotOverridden() throws Exception {
        Scene s=scene(); Mob m=mob(s,0.6F);
        for (float cost : new float[]{3,-1}) {
            m.setPathPriority(PathNodeType.WALKABLE,cost);
            assertFalse(contains(options(s,m,1),1,4,1));
        }
        m.setPathPriority(PathNodeType.WALKABLE,0);
        m.setPathPriority(PathNodeType.WATER,7);
        options(s,m,1); assertEquals(7,m.getPathPriority(PathNodeType.WATER),0);
    }
    @Test public void zeroModeBothOverloadsMatchVanillaAndRoundTripIsFresh() throws Exception {
        Scene s=scene(); Mob m=mob(s,0.6F), target=mob(s,0.6F);
        target.posX=5.8D; target.posZ=5.2D;
        RwWalkNodeProcessor p=new RwWalkNodeProcessor();
        PathFinder f=PathDiagonal.finder(p,false);
        BlockPos goal=new BlockPos(5,4,5);
        int[] original=points(new PathFinder(new WalkNodeProcessor()).findPath(s,m,goal,32));
        PathDiagonal.setMode(0); assertArrayEquals(original,points(f.findPath(s,m,goal,32)));
        assertArrayEquals(points(new PathFinder(new WalkNodeProcessor()).findPath(s,m,target,32)),
                points(f.findPath(s,m,target,32)));
        PathDiagonal.setMode(1);
        assertTrue(points(f.findPath(s,m,goal,32)).length<original.length);
        assertTrue(points(f.findPath(s,m,target,32)).length<original.length);
        PathDiagonal.setMode(0); assertArrayEquals(original,points(f.findPath(s,m,goal,32)));
    }
    @Test public void epochRemembersUnobservedRoundTrip() {
        PathDiagonal.setMode(0); long epoch=PathDiagonal.epoch();
        PathDiagonal.setMode(1); PathDiagonal.setMode(0);
        assertEquals(epoch+2,PathDiagonal.epoch());
        PathDiagonal.setMode(7); assertEquals(epoch+2,PathDiagonal.epoch());
    }

    @Test public void bothNavigatorOverloadsInvalidateOldPathsAndNegativeEntries() throws Exception {
        Scene s=scene(); Mob m=mob(s,0.6F); m.onGround=false;
        NegativePathCache.setMode(0); PathSearchMemo.setMode(0); PathSearch.setTiming(false); PathResume.setMode(0);
        RwPathNavigateGround nav=new RwPathNavigateGround(m,s);
        Field oldPath=PathNavigate.class.getDeclaredField("currentPath"); oldPath.setAccessible(true);
        Field fail=RwPathNavigateGround.class.getDeclaredField("memoHasFail"); fail.setAccessible(true);
        // canNavigate=false: the only effect of either call should be mode invalidation,
        // not an actual ChunkCache search in this shell world.
        nav.getPathToPos(new BlockPos(4,4,4));
        for (boolean entityTarget : new boolean[]{false,true}) {
            oldPath.set(nav,new Path(new PathPoint[]{new PathPoint(0,4,0),new PathPoint(4,4,4)}));
            fail.setBoolean(nav,true);
            PathDiagonal.setMode(1); PathDiagonal.setMode(0);
            if (entityTarget) { nav.getPathToEntityLiving(m); } else { nav.getPathToPos(new BlockPos(4,4,4)); }
            assertNull(nav.getPath()); assertFalse(fail.getBoolean(nav));
        }
    }
}
