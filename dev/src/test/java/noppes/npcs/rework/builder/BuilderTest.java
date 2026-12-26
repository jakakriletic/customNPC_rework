package noppes.npcs.rework.builder;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.*;
import static noppes.npcs.rework.builder.Catalogue.*;

public class BuilderTest {
    @BeforeClass public static void bootstrap() { Bootstrap.register(); }

    private static final BlockPos HIT = new BlockPos(50,65,21);
    private static class Hill implements Site.Ground {
        int level(BlockPos p) { return 65; }
        public boolean loaded(BlockPos p) { return true; }
        public IBlockState at(BlockPos p) {
            return (p.getY()<=level(p) ? Blocks.GRASS : Blocks.AIR).getDefaultState();
        }
    }

    @Test public void search() {
        assertEquals(360,filter("",-1,-1,null).size());
        assertEquals(1,filter("  CAROVNISKI  stolp  smreka ",-1,-1,null).size());
        assertEquals(1,filter("mage spruce",-1,-1,null).size());
        assertEquals(5,filter("",2,1,null).size());
        assertEquals(0,filter("unknown",-1,-1,null).size());
        assertEquals(7,filter("",-1,-1,Collections.singleton(7)).get(0).id);
    }

    @Test public void uniquePlansAndRotationParity() {
        Set<String> shapes = new HashSet<>();
        for (Entry e : ALL) {
            Blueprint plan = new Blueprint(e);
            String key = e.kind + " " + e.theme;
            assertTrue(key,plan.blocks.size()>30 && plan.blocks.size()<8000);
            assertTrue(key,plan.height<=42 && plan.x0>=-22 && plan.x1<=22);
            // Compare occupied positions, ignoring materials and insertion order.
            String shape = plan.blocks.keySet().stream().mapToLong(BlockPos::toLong).sorted()
                    .collect(StringBuilder::new,(s,v)->s.append(v).append(','),StringBuilder::append).toString();
            assertTrue("duplicate " + key, shapes.add(shape));
            for (Rotation r : Rotation.values()) {
                Site site = new Site(new Hill(),plan,HIT,r,false,256);
                assertNull(key,site.error);
                assertEquals(key,plan.blocks.size(),site.changes.size());
                plan.blocks.forEach((p,state)->assertEquals(key,state.withRotation(r),
                        site.changes.get(HIT.up().add(p.rotate(r)))));
            }
            Site smart = new Site(new Hill(),plan,HIT,Rotation.NONE,true,256);
            assertNull(key,smart.error);
            assertEquals(key,HIT,smart.origin);
            assertTrue(smart.footing.isEmpty());
        }
    }

    @Test public void terrainAndObstacles() {
        Blueprint plan = new Blueprint(ALL.get(0));
        Hill hill = new Hill() {
            @Override int level(BlockPos p) { return 65+Integer.signum(p.getX()-50)*2; }
        };
        Site adjusted = new Site(hill,plan,HIT,Rotation.NONE,true,256);
        assertNull(adjusted.error);
        assertTrue(adjusted.cut>0);
        assertTrue(adjusted.changes.containsKey(HIT.west().down()));
        Site preview = new Site(hill,plan,HIT,Rotation.NONE,true,256,false);
        assertEquals(adjusted.footing,preview.footing);
        assertEquals(adjusted.cut,preview.cut);
        assertEquals(adjusted.origin,preview.origin);
        assertTrue(preview.changes.isEmpty());
        assertNotNull(new Site(hill,plan,HIT,Rotation.NONE,false,256).error);
        assertNotNull(new Site(new Hill(),plan,HIT,Rotation.NONE,true,68).error);
        assertNotNull(new Site(new Hill() {
            @Override public boolean loaded(BlockPos p) { return p.getX()<=50; }
        },plan,HIT,Rotation.NONE,true,256).error);
        assertNotNull(new Site(new Hill() {
            @Override int level(BlockPos p) { return p.getX()<50 ? 50 : 65; }
        },plan,HIT,Rotation.NONE,true,256).error);
        for (boolean smart : new boolean[]{true,false}) {
            assertNotNull(new Site(new Hill() {
                @Override public IBlockState at(BlockPos p) {
                    return p.equals(HIT.up(2)) ? Blocks.CHEST.getDefaultState() : super.at(p);
                }
            },plan,HIT,Rotation.NONE,smart,256).error);
        }
    }
}
