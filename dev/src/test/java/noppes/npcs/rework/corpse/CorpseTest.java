package noppes.npcs.rework.corpse;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

/** Dead body: deterministic lying poses, the corpse's own NBT and its lifetime. */
public class CorpseTest {
    /** Without the game's bootstrap an Entity cannot be constructed here: allocate it, set the fields. */
    private static EntityRwCorpse body() {
        try {
            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            java.lang.reflect.Field f = unsafeClass.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            EntityRwCorpse body = (EntityRwCorpse) unsafeClass.getMethod("allocateInstance", Class.class)
                    .invoke(f.get(null), EntityRwCorpse.class);
            body.look = new NBTTagCompound();
            body.type = "customnpcs:customnpc";
            body.size = 5;
            body.of = -1;
            return body;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Flat ground at 4, and a wall from x 10 on. */
    private static final Fall.Ground FIELD = (a, b) -> {
        if (b.x > 10 && b.y < 30) { return new net.minecraft.util.math.RayTraceResult(net.minecraft.util.math.RayTraceResult.Type.BLOCK, a, net.minecraft.util.EnumFacing.WEST, net.minecraft.util.math.BlockPos.ORIGIN); }
        if (b.y >= 4) { return null; }
        double k = (a.y - 4) / (a.y - b.y);
        return new net.minecraft.util.math.RayTraceResult(net.minecraft.util.math.RayTraceResult.Type.BLOCK, new net.minecraft.util.math.Vec3d(a.x + (b.x - a.x) * k, 4, a.z + (b.z - a.z) * k),
                net.minecraft.util.EnumFacing.UP, net.minecraft.util.math.BlockPos.ORIGIN);
    };

    @Test
    public void aFlyerFallsFromWhereHeDied() {
        Fall f = Fall.read(Fall.plan(FIELD, 0, 64, 0, -0.9, 0.2, 0.3).write()); // as the client gets it
        assertEquals(4, f.restY, 1e-9);
        assertTrue("" + f.ticks, f.ticks > 30 && f.ticks < 70);
        assertEquals(64, f.at(0).y, 0);
        assertTrue(f.restX < -15 && f.restZ > 5); // carried on by its speed
        net.minecraft.util.math.Vec3d was = f.at(0);
        for (int t = 1; t <= f.ticks; ++t) {
            net.minecraft.util.math.Vec3d p = f.at(t);
            assertTrue("jumps at " + t, p.distanceTo(was) < 4 && p.y >= 4 - 1e-9 && (t < 5 || p.y < was.y));
            was = p;
        }
        assertEquals(f.restX, was.x, 0);
        assertEquals(0, f.turned(f.ticks) % 360, 0);
    }

    @Test
    public void atAWallItDropsStraightDown() {
        Fall f = Fall.plan(FIELD, 0, 28, 0, 1.2, 0, 0);
        assertEquals(4, f.restY, 1e-9);
        assertTrue(f.wall < f.ticks && f.restX <= 10 && f.restX > 6);
        assertEquals(f.restX, f.at(f.ticks - 1).x, 1e-9);
        assertEquals(null, Fall.plan((a, b) -> null, 0, 64, 0, 0, 0, 0)); // the void
    }

    @Test
    public void sameSeedSameBodyOnEveryClient() {
        for (int seed = -50; seed < 50; ++seed) {
            CorpseLook a = CorpseLook.of(seed, true), b = CorpseLook.of(seed, true);
            assertEquals(a.kind, b.kind);
            assertEquals(a.lay, b.lay, 0);
            assertEquals(a.roll, b.roll, 0);
            assertArrayEquals(a.rightArm, b.rightArm, 0);
            assertArrayEquals(a.leftLeg, b.leftLeg, 0);
        }
    }

    @Test
    public void humanoidsLieInAllThreeWaysWithLimbsOutwards() {
        int[] kinds = new int[3];
        for (int seed = 0; seed < 2000; ++seed) {
            CorpseLook l = CorpseLook.of(seed, true);
            ++kinds[l.kind];
            assertEquals(90, Math.abs(l.lay), 0);
            if (l.kind == CorpseLook.BACK) { assertEquals(90, l.lay, 0); }
            if (l.kind == CorpseLook.FACE) { assertEquals(-90, l.lay, 0); }
            if (l.kind == CorpseLook.SIDE) { assertTrue(Math.abs(l.roll) >= 80 && Math.abs(l.roll) <= 95); }
            else {
                assertTrue(Math.abs(l.roll) <= 12);
                // spread: right limbs Z >= 0, left limbs Z <= 0 (never crossed through the body)
                assertTrue(l.rightArm[2] >= 0 && l.leftArm[2] <= 0);
                assertTrue(l.rightLeg[2] > 0 && l.leftLeg[2] < 0);
                // an arm lies along the ground (by the side or over the head), never up into the air
                for (float[] arm : new float[][] {l.rightArm, l.leftArm}) {
                    assertTrue(arm[0] > -0.4F || arm[0] < -2.6F);
                }
            }
            assertTrue(l.lift > 0 && l.lift <= 8);
        }
        assertTrue(kinds[0] > 800 && kinds[0] < 1000);
        assertTrue(kinds[1] > 600 && kinds[1] < 800);
        assertTrue(kinds[2] > 300 && kinds[2] < 500);
    }

    @Test
    public void otherShapesLieOnTheirSide() {
        for (int seed = 0; seed < 200; ++seed) {
            assertEquals(CorpseLook.SIDE, CorpseLook.of(seed, false).kind);
        }
    }

    @Test
    public void fallIsClampedAndEasedIn() {
        assertEquals(0, CorpseLook.fall(-3), 0);
        assertEquals(0.25F, CorpseLook.fall(0.5F), 1e-6);
        assertEquals(1, CorpseLook.fall(7), 0);
    }

    @Test
    public void bodyKeepsItsLookInNbtAndSpawnData() {
        EntityRwCorpse body = body();
        body.look.setString("Name", "Winter Pikeman");
        body.type = "customnpcs:customnpcalex";
        body.seed = 1234;
        body.born = 98765L;
        body.yaw = 33.5F;
        body.size = 8;
        NBTTagCompound tag = new NBTTagCompound();
        body.writeEntityToNBT(tag);
        EntityRwCorpse back = body();
        back.readEntityFromNBT(tag);
        assertEquals("Winter Pikeman", back.look.getString("Name"));
        assertEquals("customnpcs:customnpcalex", back.type);
        assertEquals(1234, back.seed);
        assertEquals(98765L, back.born);
        assertEquals(33.5F, back.yaw, 0);
        assertEquals(8, back.size);
        io.netty.buffer.ByteBuf buf = io.netty.buffer.Unpooled.buffer();
        body.writeSpawnData(buf);
        EntityRwCorpse client = body();
        client.readSpawnData(buf);
        assertEquals(1234, client.seed);
        assertEquals("Winter Pikeman", client.look.getString("Name"));
    }

    @Test
    public void bodyIsNeverHitPushedOrCollided() {
        EntityRwCorpse body = body();
        assertFalse(body.canBeCollidedWith());
        assertFalse(body.canBePushed());
        assertFalse(body.canBeAttackedWithItem());
        assertEquals(null, body.getCollisionBoundingBox());
        assertFalse(body.attackEntityFrom(null, 100));
    }

    @Test
    public void lifetimeFromConfigZeroMeansForever() {
        EntityRwCorpse body = body();
        body.born = 1000;
        assertFalse(body.expired(1000 + 600 * 20, 600));
        assertTrue(body.expired(1000 + 600 * 20 + 1, 600));
        assertFalse(body.expired(Long.MAX_VALUE / 2, 0));
    }

    @Test
    public void stripsRoleJobAndClipFromTheLook() {
        java.util.List<String> strip = java.util.Arrays.asList(Corpses.STRIP);
        assertTrue(strip.containsAll(java.util.Arrays.asList("Role", "Job", "Puppet", "Companion", "RwRigClip", "RwDeadBody")));
    }
}
