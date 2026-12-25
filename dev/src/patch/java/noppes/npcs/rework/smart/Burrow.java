package noppes.npcs.rework.smart;

import net.minecraft.block.BlockFalling;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/**
 * The hole every player has dug in his first night: three blocks straight down, one on top, a meal, and out again when he is
 * well or the sun is up. Against arrows it is worth more than any running away.
 */
final class Burrow {
    private static final int DEEP = 3;

    private final Mind m;
    private final BlockPos top;
    private final int from;
    /** Until the morning, not only until he is well. */
    private final boolean night;
    private int fails;

    private Burrow(Mind m, BlockPos top, boolean night) { this.m = m; this.top = top; this.night = night; from = m.npc.ticksExisted; }

    /** Here and now, or null when the ground is no good for it. */
    static Burrow at(Mind m, boolean night) {
        if (!m.npc.onGround || m.npc.isInWater() || !m.npc.world.provider.isSurfaceWorld()) { return null; }
        BlockPos top = new BlockPos(m.npc.posX, m.npc.posY + 0.2, m.npc.posZ).down();
        if (!m.npc.world.isAirBlock(top.up()) && !m.at(top.up()).getBlock().isReplaceable(m.npc.world, top.up())) { return null; }
        double work = 0;
        for (int i = 0; i < DEEP; i++) {
            BlockPos p = top.down(i);
            IBlockState s = m.at(p);
            if (!ground(m, p) || s.getBlock() instanceof BlockFalling || !m.rules.mayBreak(p, s)) { return null; }
            boolean rock = s.getMaterial() == net.minecraft.block.material.Material.ROCK;
            if (rock && m.pack.pickTier() < 0) { return null; }
            work += s.getBlockHardness(m.npc.world, p);
            for (EnumFacing d : EnumFacing.HORIZONTALS) { if (!ground(m, p.offset(d))) { return null; } }
        }
        if (!ground(m, top.down(DEEP)) || work > 5) { return null; }
        for (Mind f : m.team.live) { if (f != m && f.npc.world == m.npc.world && f.npc.getDistanceSqToCenter(top) < 2.5) { return null; } }
        return new Burrow(m, top, night);
    }

    private static boolean ground(Mind m, BlockPos p) { return m.at(p).isOpaqueCube(); }

    String text() { return night ? "vkopan čakam jutro" : "vkopan si celim rane"; }

    /** One tick of it. False when it is over. */
    boolean tick() {
        int age = m.npc.ticksExisted - from;
        BlockPos in = new BlockPos(m.npc.posX, m.npc.posY + 0.2, m.npc.posZ);
        if (m.npc.isInWater() || fails > 14 || in.getX() != top.getX() || in.getZ() != top.getZ() || in.getY() > top.getY() + 1) { return false; }
        m.hands.guard(false);
        m.hands.draw = 0;
        if (m.body.moving()) { m.body.halt(); }
        if (Math.abs(m.npc.posX - top.getX() - 0.5) > 0.18 || Math.abs(m.npc.posZ - top.getZ() - 0.5) > 0.18) { m.body.toward(top.getX() + 0.5, top.getZ() + 0.5, false); if (age < 12) { return true; } }
        if (in.getY() > top.getY() - DEEP + 1) {
            if (age > 300) { return false; }
            // Caught half way down is worse than standing up to him.
            for (EntityLivingBase e : m.fight.around()) { if (m.npc.getDistanceSq(e) < 6) { return false; } }
            // Somebody jumped in, or a cave below: no shelter then.
            if (!ground(m, in.down(2))) { return false; }
            if (m.npc.onGround) { m.hands.dig(in.down()); }
            return true;
        }
        if (!m.at(top).getMaterial().blocksMovement()) {
            if (m.npc.ticksExisted % 3 == 0 && !m.hands.place(top, Know::filler)) { fails++; }
            return true;
        }
        if (m.hunger.wants(m)) { m.hunger.eat(m); return true; }
        boolean well = m.npc.getHealth() > m.npc.getMaxHealth() * 0.9, meal = m.hunger.food >= 18 || m.pack.has(Know::edible);
        if (night) { return m.night() && age < 14000; }
        // With nothing to eat it only waits until they have lost him.
        return !well && age < (meal ? 1200 : 300);
    }

    /** Whether those who are after him leave him the three seconds it takes. */
    static boolean time(Mind m, Iterable<EntityLivingBase> threats) {
        for (EntityLivingBase e : threats) {
            double d = m.npc.getDistanceSq(e);
            if (d < (e instanceof net.minecraft.entity.monster.AbstractSkeleton || e instanceof net.minecraft.entity.monster.EntityWitch ? 9 : 100)) { return false; }
        }
        return true;
    }
}
