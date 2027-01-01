package noppes.npcs.rework.battle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.pathfinding.Path;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.ArmyGround;
import noppes.npcs.rework.army.ArmyMarches;

/**
 * M19: armies fight like armies. Joins {@link Battle} (how men fight) to the game: who takes part, the ground, steps, real
 * blows and shots, and one packet per tick for the clients. Takes part: a member of an army ({@code RwArmy}) that answers
 * attacks, as soon as CNPC itself gives him an enemy, and then the men of the same army who have an enemy within sight.
 * While he fights his own CNPC attack, follow and wander tasks rest; strength, speed of blows, range, resistances, scripts
 * and events are those of the NPC. Server thread only. With {@code RwBattle=0} nothing is registered.
 */
public final class Battles {
    private static final Map<World, Field> FIELDS = new IdentityHashMap<World, Field>();
    private static Moves moves;
    /** Set while a blow of the battle is dealt: the reaction is the battle's own. */
    private static boolean dealing;
    private static boolean installed;

    private Battles() { }

    public static void install() {
        if (installed) { return; }
        installed = true;
        BattleNet.init();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Battles.Events());
    }

    public static final class Events {
        @SubscribeEvent public void tick(TickEvent.WorldTickEvent e) {
            if (e.world.isRemote || e.phase != TickEvent.Phase.START || FIELDS.isEmpty()) { return; }
            Field f = FIELDS.get(e.world);
            if (f == null) { return; }
            f.tick();
            if (f.over()) { f.close(); FIELDS.remove(e.world); }
        }
        /** A war horse that falls in a battle lies there like the men. */
        @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
        public void died(net.minecraftforge.event.entity.living.LivingDeathEvent e) {
            if (!(e.getEntityLiving() instanceof net.minecraft.entity.passive.AbstractHorse) || e.getEntityLiving().world.isRemote || CustomNpcs.RwBattleBodies != 1) { return; }
            Field f = FIELDS.get(e.getEntityLiving().world);
            if (f != null && e.getEntityLiving().getTags().contains(noppes.npcs.rework.mount.CloneMounts.TAG)) { noppes.npcs.rework.corpse.Corpses.leave((net.minecraft.entity.passive.AbstractHorse) e.getEntityLiving()); }
        }
        @SubscribeEvent public void unload(WorldEvent.Unload e) { if (!e.getWorld().isRemote) { FIELDS.remove(e.getWorld()); } }
    }

    private static final Set<EntityPlayerMP> smartViewers =
        java.util.Collections.newSetFromMap(new java.util.WeakHashMap<EntityPlayerMP, Boolean>());

    /** Only the pose travels over the wire. Hands owns timing, damage and arrows. */
    public static void smartSwing(EntityNPCInterface npc, ItemStack weapon, String soul, boolean shot) {
        if (npc.world.isRemote || fights(npc) || CustomNpcs.RwBattle != 1) { return; }
        String id = Field.name(weapon);
        Arms arms = shot ? Arms.BOW : Arms.of(id, Field.name(npc.getHeldItemOffhand()), false);
        Edge edge = Edge.of(id);
        Moves book = moves();
        Move move = book.pick(shot ? Move.Kind.SHOOT : Move.Kind.ATTACK, arms, edge, null, 0.6, npc.getRNG());
        if (!shot && !soul.isEmpty() && npc.getRNG().nextInt(4) == 0) {
            String special = soul.equals("sigurd") ? "spin|bash|heavy_sweep|spear_sweep"
                : soul.equals("bjarngrim") ? "leap_heavy|axe_hew|chop"
                : soul.equals("norman") ? "heavy_upper|thrust|spear_sweep" : "";
            for (Move x : book.all) {
                if (!special.isEmpty() && x.fits(arms, edge) && x.name.matches(special)) { move = x; break; }
            }
        }
        if (move == null) { return; }
        for (EntityPlayer p : npc.world.playerEntities) {
            if (!(p instanceof EntityPlayerMP) || p.getDistanceSq(npc) > 144 * 144) { continue; }
            EntityPlayerMP to = (EntityPlayerMP) p;
            if (smartViewers.add(to)) { BattleNet.send(BattleNet.names(book), to); }
            PacketBuffer b = BattleNet.buffer(BattleNet.ACTS);
            b.writeVarInt(npc.getEntityId());
            b.writeByte(BattleNet.MOVE + move.id);
            BattleNet.send(b, to);
        }
    }

    /** Reads the moves again. */
    public static int reload() {
        smartViewers.clear();
        moves = MoveFile.moves(MoveFile.read(new java.io.File(".")));
        for (Field f : FIELDS.values()) { f.close(); }
        FIELDS.clear();
        return moves.all.size();
    }

    static Moves moves() { if (moves == null) { reload(); } return moves; }

    public static void clear() { for (Field f : FIELDS.values()) { f.close(); } FIELDS.clear(); }

    /** This NPC of an army carries a pike (what the clients draw instead of the item). */
    public static boolean pikeman(EntityNPCInterface npc) { return CustomNpcs.RwBattle == 1 && !npc.getRwArmy().isEmpty() && (npc.rwDuty == Duty.AUTO ? Arms.pike(Field.name(npc.getHeldItemMainhand())) : npc.rwDuty == Duty.PIKE); }
    public static PikeStyle pikeStyle(EntityNPCInterface npc) {
        PikeStyle s = PikeStyle.of(npc.rwPikeLook);
        return s != null ? s : PikeStyle.by(Field.name(npc.getHeldItemMainhand()), npc.getRwArmy(), npc.display.getName(), npc.display.getTitle(), npc.getFaction() == null ? "" : npc.getFaction().name);
    }
    /** M31: he should shoot but has nothing to shoot. */
    public static boolean emptyQuiver(EntityNPCInterface npc) { return npc.rwDuty == Duty.BOW && npc.inventory.getProjectile() == null; }

    /** M29: kinds of soldiers as the general sees them. */
    public static final int SWORD = 0, SHIELD = 1, PIKE = 2, BOW = 3, HORSE = 4, AIR = 5, BEAST = 6, KINDS = 7;
    public static int kind(EntityNPCInterface npc) {
        if (npc.width > 2.2) { return BEAST; }
        if (npc.rwAir() != 0) { return AIR; }
        if (npc.isRiding()) { return HORSE; }
        Arms a = npc.rwDuty.arms(Field.name(npc.getHeldItemMainhand()), Field.name(npc.getHeldItemOffhand()), npc.inventory.getProjectile() != null);
        return a == Arms.BOW ? BOW : a == Arms.PIKE || a == Arms.SPEAR ? PIKE : a == Arms.SHIELD ? SHIELD : SWORD;
    }
    /** M29: his place in a formation ({@link noppes.npcs.rework.army.ArmyFreePlan#FOOT} and the others). */
    public static int place(EntityNPCInterface npc) {
        int k = kind(npc);
        return k == HORSE ? noppes.npcs.rework.army.ArmyFreePlan.HORSE : k == BOW ? noppes.npcs.rework.army.ArmyFreePlan.BOW : noppes.npcs.rework.army.ArmyFreePlan.FOOT;
    }

    /** This NPC fights in a battle right now. */
    public static boolean fights(EntityNPCInterface npc) { return npc.rwFighter != null; }

    /** M29: he has his enemy before him, or within shot; not only a battle somewhere on the field. */
    public static boolean close(EntityNPCInterface npc) {
        Ref r = (Ref) npc.rwFighter;
        if (r != null && r.fighter.foe != null) { return r.fighter.distance(r.fighter.foe) < (npc.inventory.getProjectile() != null ? 30 : 6); }
        EntityLivingBase t = npc.getAttackTarget();
        return t != null && t.isEntityAlive() && npc.getDistance(t) < (npc.inventory.getProjectile() != null ? npc.stats.ranged.getRange() : 6);
    }

    /** What he is about, for diagnostics. */
    public static String describe(EntityNPCInterface npc) {
        Ref r = (Ref) npc.rwFighter;
        if (r == null) { return "-"; }
        Fighter f = r.fighter;
        return f.state + (f.line ? " line" : " way" + f.way) + (f.foe == null ? "" : String.format(Locale.ROOT, " foe %.0f", f.distance(f.foe))) + String.format(Locale.ROOT, " wish %.2f", Body.len(f.wx, f.wz));
    }

    /** One line per world for diagnostics. */
    public static String status() {
        StringBuilder s = new StringBuilder();
        for (Field f : FIELDS.values()) { s.append(f.status()).append("; "); }
        return s.length() == 0 ? "no battle" : s.toString();
    }

    private static boolean on(EntityNPCInterface npc) { return installed && !npc.world.isRemote && CustomNpcs.RwArmies >= 1 && (!npc.getRwArmy().isEmpty() || Block.legionary(npc.display.getName())); }

    private static boolean eligible(EntityNPCInterface npc) {
        return npc.isEntityAlive() && !npc.isKilled() && !npc.rwAloft && npc.ais.onAttack == 0 && npc.ais.movementType == 0 && ArmyMarches.eligible(npc, true)
                && !ArmyMarches.isPassive(npc) && npc.advanced.role != 6 && !noppes.npcs.rework.commandstaff.StaffOrder.active(npc);
    }

    /** CNPC gave him an enemy (EntityNPCInterface.setAttackTarget). */
    public static void spark(EntityNPCInterface npc, EntityLivingBase enemy) {
        if (enemy == null || !on(npc)) { return; }
        Ref r = (Ref) npc.rwFighter;
        if (r != null) {
            if (r.setting) { return; }
            r.field.quarrel(npc, enemy);
            return;
        }
        if (!eligible(npc) || !enemy.isEntityAlive() || npc.getDistance(enemy) > Battle.SIGHT) { return; }
        Field f = FIELDS.get(npc.world);
        if (f == null) { FIELDS.put(npc.world, f = new Field(npc.world)); }
        f.sparks.put(npc, enemy);
    }

    /** He was wounded by something that is not a blow of the battle: an arrow, a player, a monster. */
    public static void wounded(EntityNPCInterface npc, DamageSource source) {
        Ref r = (Ref) npc.rwFighter;
        if (r == null || dealing) { return; }
        Entity by = source.getTrueSource();
        boolean hard = !source.isProjectile() && by instanceof EntityPlayer;
        if (by instanceof EntityLivingBase) { r.field.quarrel(npc, (EntityLivingBase) by); }
        if (npc.rwClimb != null && by != null && npc.getRNG().nextInt(100) < (source.isProjectile() ? 22 : 60)) { noppes.npcs.rework.climb.Climbs.letGo(npc, 0.16); }
        if (source instanceof EntityDamageSource) { r.field.happens(npc, hard ? BattleNet.HIT_HARD : BattleNet.HIT); r.field.battle.hurt(r.fighter, hard ? 9 : 5, hard); }
    }

    /** Knocked back from outside: the push goes into his legs. */
    public static boolean shoved(EntityNPCInterface npc, double x, double z, double strength) {
        Ref r = (Ref) npc.rwFighter;
        if (r == null) { return false; }
        if (dealing || r.fighter.mounted) { return true; }
        double l = Body.len(x, z);
        if (l > 1e-4) { r.fighter.shoveX -= x / l * strength * 0.5; r.fighter.shoveZ -= z / l * strength * 0.5; }
        return true;
    }

    /** M28: somebody terrible comes down on them: his enemies within so many blocks run for a while. */
    public static void scare(EntityNPCInterface by, double x, double z, double r, int ticks) {
        Field f = FIELDS.get(by.world);
        if (f == null || r <= 0) { return; }
        int own = f.side(by).index;
        for (Side s : new ArrayList<Side>(f.byIndex)) { if (f.hostile(own, s.index)) { f.battle.scare(s.index, x, z, r, ticks); } }
    }
    /** M28: he goes up into the air: the battle has no hold on him any more. */
    public static void leave(EntityNPCInterface npc) { Ref r = (Ref) npc.rwFighter; if (r != null) { r.field.release(r); r.field.sweep(); } }
    /** M28: whom the battle around him counts as his enemies, within so many blocks. */
    public static List<EntityLivingBase> foes(EntityNPCInterface npc, double r) {
        List<EntityLivingBase> out = new ArrayList<EntityLivingBase>();
        Field f = FIELDS.get(npc.world);
        if (f == null || !on(npc) || ArmyMarches.isPassive(npc)) { return out; }
        int own = f.side(npc).index;
        for (Body b : f.battle.bodies) {
            double dx = b.x - npc.posX, dz = b.z - npc.posZ;
            if (b.alive && dx * dx + dz * dz < r * r && f.hostile(own, b.side) && b.owner instanceof EntityLivingBase) { out.add((EntityLivingBase) b.owner); }
        }
        return out;
    }
    /** M28: he is ice for so many ticks. */
    public static void freeze(EntityNPCInterface npc, int ticks) { Ref r = (Ref) npc.rwFighter; if (r != null) { r.field.battle.freeze(r.fighter, ticks); } }

    /** He has fallen. True: his body stays on the field (a battle leaves its dead). */
    public static boolean fell(EntityNPCInterface npc) {
        Ref r = (Ref) npc.rwFighter;
        if (r == null) { return npc.rwAloft && CustomNpcs.RwBattleBodies == 1 && on(npc); }
        Entity horse = npc.getRidingEntity();
        if (horse instanceof net.minecraft.entity.passive.AbstractHorse && r.fighter.foe != null && r.fighter.foe.owner instanceof EntityLivingBase) {
            ((EntityLivingBase) horse).setRevengeTarget((EntityLivingBase) r.fighter.foe.owner); // it bolts
        }
        // What flies out of his hands or off his head; the body lies there without it.
        java.util.Random rnd = npc.getRNG();
        lost = (npc.getHeldItemMainhand().isEmpty() || rnd.nextInt(100) >= 55 ? 0 : 1)
                | (npc.getItemStackFromSlot(net.minecraft.inventory.EntityEquipmentSlot.HEAD).isEmpty() || rnd.nextInt(100) >= 40 ? 0 : 2)
                | (npc.getHeldItemOffhand().isEmpty() || rnd.nextInt(100) >= 60 ? 0 : 4) | (pikeman(npc) ? 1 : 0);
        r.field.happens(npc, BattleNet.FELL + lost);
        r.field.dead(r);
        return CustomNpcs.RwBattleBodies == 1;
    }
    private static int lost;
    /** What the man who has just fallen lost: 1 weapon, 2 helmet, 4 what he held in the other hand. Asked once. */
    public static int lost() { int l = lost; lost = 0; return l; }

    /** An arrow of the battle hit the ground; false when no battle is left to tell it. */
    public static boolean stuck(noppes.npcs.entity.EntityProjectile p) {
        Field f = FIELDS.get(p.world);
        if (f == null) { return false; }
        double l = Math.sqrt(p.motionX * p.motionX + p.motionY * p.motionY + p.motionZ * p.motionZ);
        if (l < 1e-4) { return false; }
        f.stuck.add(new float[] {(float) (p.posX + p.motionX), (float) (p.posY + p.motionY), (float) (p.posZ + p.motionZ), (float) (p.motionX / l), (float) (p.motionY / l), (float) (p.motionZ / l)});
        return true;
    }

    /** High shot over the heads of others: as steep as the distance allows without leaving the picture. */
    public static void lob(EntityNPCInterface npc, noppes.npcs.entity.EntityProjectile p, double dx, double dy, double dz) {
        if (npc.rwFighter == null || !p.hasGravity()) { return; }
        double g = p.rwGravity(), d = Body.len(dx, dz);
        if (g <= 0 || d < 4) { return; }
        double a = Math.toRadians(50 - Math.min(14, d * 0.35) + (npc.getRNG().nextDouble() - 0.5) * 6), c = Math.cos(a);
        double under = d * Math.tan(a) - dy;
        if (under <= 0.5) { return; }
        // The flight is stepped, not continuous: half a step of gravity.
        double v = Math.sqrt(g * d * d / (2 * c * c * under)), spread = 0.035 * v, ux = dx / d, uz = dz / d;
        p.motionX = ux * c * v + npc.getRNG().nextGaussian() * spread;
        p.motionZ = uz * c * v + npc.getRNG().nextGaussian() * spread;
        p.motionY = Math.sin(a) * v + g / 2;
    }

    /** What an NPC in a battle carries. */
    static final class Ref {
        final Field field; final EntityNPCInterface npc; final Fighter fighter; final Task task; final float step;
        boolean setting, hands;
        double lastX, lastZ, setX, setZ;
        int stance = -1, walkedAt = -100, seen;
        noppes.npcs.rework.army.ArmyWays.Own own;
        Ref(Field field, EntityNPCInterface npc, Fighter fighter) { this.field = field; this.npc = npc; this.fighter = fighter; this.task = new Task(this); step = npc.stepHeight; }
    }

    /** Above every CNPC task and the march; attack, follow, wander, look and home tasks rest. */
    static final class Task extends EntityAIBase {
        private final Ref r;
        Task(Ref r) { this.r = r; setMutexBits(1 | 2); }
        @Override public boolean shouldExecute() { return r.npc.rwFighter == r; }
        @Override public boolean shouldContinueExecuting() { return r.npc.rwFighter == r; }
        @Override public void updateTask() { r.field.walk(r); }
    }

    static final class Side {
        final int index; final boolean npcs; final int faction; Entity sample; int most, living, horn; double x, y, z;
        Side(int index, boolean npcs, int faction, Entity sample) { this.index = index; this.npcs = npcs; this.faction = faction; this.sample = sample; }
    }

    static final class Field implements Battle.World {
        final World world;
        final Battle battle;
        final Map<EntityNPCInterface, EntityLivingBase> sparks = new IdentityHashMap<EntityNPCInterface, EntityLivingBase>();
        private final Map<Entity, Body> bodies = new IdentityHashMap<Entity, Body>();
        private final List<Ref> men = new ArrayList<Ref>();
        private final Map<String, Side> sides = new HashMap<String, Side>();
        private final List<Side> byIndex = new ArrayList<Side>();
        private boolean[][] foes = new boolean[8][8];
        /** Quarrels outside the factions, until this tick. */
        private int[][] grudge = new int[8][8];
        private final Set<EntityPlayerMP> told = new HashSet<EntityPlayerMP>();
        private int[] acts = new int[256];
        private int actCount, paths, idle;
        final List<float[]> stuck = new ArrayList<float[]>();
        long nanos;
        private final ArmyGround ground;
        /** Ways of each side to its enemies, and the time they take. */
        private final Map<Integer, noppes.npcs.rework.army.ArmyWays> ways = new HashMap<Integer, noppes.npcs.rework.army.ArmyWays>();
        private long wayNanos;
        private static final long WAY_NANOS = 450000L;

        Field(World world) { this.world = world; this.battle = new Battle(this, moves(), world.rand.nextLong()); this.ground = new ArmyGround(world); }

        boolean over() { return men.isEmpty() && sparks.isEmpty(); }

        String status() {
            int[] n = new int[Fighter.State.values().length];
            for (Ref r : men) { n[r.fighter.state.ordinal()]++; }
            StringBuilder s = new StringBuilder("dim=" + world.provider.getDimension() + " fighters=" + men.size() + " ms=" + String.format(Locale.ROOT, "%.2f ways=%.2f", nanos / 1e6, wayNanos / 1e6) + noppes.npcs.rework.army.Siege.status());
            int climbing = 0, cut = 0, led = 0;
            for (Ref r : men) { Fighter f = r.fighter; if (f.climbs) { climbing++; } else if (f.led) { led++; } else if (!f.line && f.way == Fighter.CUT) { cut++; } }
            s.append(" climbing=").append(climbing).append(" led=").append(led).append(" cut=").append(cut);
            for (Fighter.State st : Fighter.State.values()) { s.append(' ').append(st).append('=').append(n[st.ordinal()]); }
            // How close they stand: distance to the next living one, the nearest twentieth and the median.
            double[] gap = new double[men.size()];
            int bows = 0;
            for (int i = 0; i < gap.length; i++) {
                Fighter f = men.get(i).fighter;
                gap[i] = 99;
                if (f.arms == Arms.BOW) { bows++; }
                for (Ref r : men) { if (r.fighter != f) { gap[i] = Math.min(gap[i], f.distance(r.fighter)); } }
            }
            Arrays.sort(gap);
            return s.append(" bows=").append(bows).append(" blocks=").append(battle.blocks.all.size())
                    .append(gap.length == 0 ? "" : String.format(Locale.ROOT, " gap p5=%.2f p50=%.2f", gap[gap.length / 20], gap[gap.length / 2])).toString();
        }

        void close() { for (Ref r : new ArrayList<Ref>(men)) { release(r); } flush(); }

        // ---- who takes part

        private Side side(Entity e) {
            boolean npc = e instanceof EntityNPCInterface;
            String key = npc ? "f" + ((EntityNPCInterface) e).faction.id : "e" + e.getEntityId();
            Side s = sides.get(key);
            if (s == null) {
                s = new Side(byIndex.size(), npc, npc ? ((EntityNPCInterface) e).faction.id : -1, e);
                sides.put(key, s); byIndex.add(s);
                if (byIndex.size() > foes.length) {
                    int n = foes.length * 2;
                    foes = Arrays.copyOf(foes, n); grudge = Arrays.copyOf(grudge, n);
                    for (int i = 0; i < n; i++) {
                        foes[i] = foes[i] == null ? new boolean[n] : Arrays.copyOf(foes[i], n);
                        grudge[i] = grudge[i] == null ? new int[n] : Arrays.copyOf(grudge[i], n);
                    }
                }
                for (Side o : byIndex) { relate(s, o); }
            }
            if (s.sample.isDead) { s.sample = e; }
            return s;
        }

        /** Hostile as soon as one of the two is: nobody lets himself be cut down. */
        private void relate(Side a, Side b) {
            if (a == b) { return; }
            boolean f = attacks(a, b) || attacks(b, a);
            foes[a.index][b.index] = foes[b.index][a.index] = f;
        }
        private static boolean attacks(Side a, Side b) {
            if (!a.npcs) { return false; }
            EntityNPCInterface npc = (EntityNPCInterface) a.sample;
            if (b.npcs) { return npc.faction.isAggressiveToNpc((EntityNPCInterface) b.sample); }
            return b.sample instanceof EntityPlayer && !((EntityPlayer) b.sample).capabilities.disableDamage && npc.faction.isAggressiveToPlayer((EntityPlayer) b.sample);
        }

        void quarrel(EntityNPCInterface npc, EntityLivingBase enemy) {
            if (enemy instanceof EntityPlayer && ((EntityPlayer) enemy).capabilities.disableDamage) { return; }
            Body b = body(enemy);
            int a = side(npc).index;
            if (b == null || b.side == a) { return; }
            grudge[a][b.side] = grudge[b.side][a] = battle.now + 600;
        }

        @Override public boolean hostile(int a, int b) { return a != b && (foes[a][b] || grudge[a][b] > battle.now); }

        /** Somebody the men can fight who is not one of them. */
        private Body body(Entity e) {
            Body b = bodies.get(e);
            if (b != null) { return b; }
            if (!(e instanceof EntityLivingBase) || !e.isEntityAlive()) { return null; }
            if (e instanceof EntityNPCInterface && on((EntityNPCInterface) e) && eligible((EntityNPCInterface) e)) { return join((EntityNPCInterface) e); }
            b = new Body();
            fill(b, e);
            battle.bodies.add(b);
            bodies.put(e, b);
            return b;
        }

        private void fill(Body b, Entity e) {
            b.owner = e; b.id = e.getEntityId(); b.side = side(e).index; b.mounted = e.isRiding() || e.width > 1.2;
            b.radius = e.width / 2; b.giant = e.width > 2.2; b.aloft = e instanceof EntityNPCInterface && ((EntityNPCInterface) e).rwAloft;
            b.x = e.posX; b.y = e.getLowestRidingEntity().posY; b.z = e.posZ;
        }

        private Fighter join(EntityNPCInterface npc) {
            Fighter f = new Fighter();
            fill(f, npc);
            long h = npc.getUniqueID().getLeastSignificantBits();
            f.bold = (h >>> 4 & 1023) / 1023.0; f.wild = (h >>> 14 & 1023) / 1023.0; f.hand = (h >>> 24 & 1) == 0 ? 1 : -1;
            double yaw = Math.toRadians(npc.rotationYaw);
            f.lookX = -Math.sin(yaw); f.lookZ = Math.cos(yaw);
            Ref r = new Ref(this, npc, f);
            r.lastX = npc.posX; r.lastZ = npc.posZ;
            npc.rwFighter = r;
            stats(r);
            battle.bodies.add(f); battle.fighters.add(f);
            bodies.put(npc, f); men.add(r);
            Side s = byIndex.get(f.side);
            s.most++;
            npc.getNavigator().clearPath();
            npc.targetTasks.disableControlFlag(1); // the battle looks for enemies itself
            f.tempo = Tempo.of(npc.getEntityId());
            f.thinkAt = battle.now + (npc.getEntityId() & 3);
            return f;
        }

        private void stats(Ref r) {
            EntityNPCInterface npc = r.npc;
            Fighter f = r.fighter;
            ItemStack main = npc.getHeldItemMainhand(), off = npc.getHeldItemOffhand();
            f.arms = npc.rwDuty.arms(name(main), name(off), npc.inventory.getProjectile() != null);
            f.shield = noppes.npcs.rework.entity.RwHitbox.isShield(off, npc);
            f.edge = Edge.of(name(main));
            f.legion = Block.legionary(npc.display.getName()) && f.arms != Arms.BOW && f.arms != Arms.PIKE
                    ? npc.getRwArmy() : null;
            double range = npc.stats.melee.getRange();
            f.reach = Math.max(1.9, Math.min(4.5, Math.sqrt(range * range + 0.6)));
            if (f.arms == Arms.PIKE) { if (f.mounted) { f.arms = Arms.SPEAR; } else { f.reach = 5; } }
            f.delay = Math.max(8, npc.stats.melee.getDelay());
            f.pace = Math.max(0.85, Math.min(1.35, 0.9 + (npc.ais.getWalkingSpeed() - 4) * 0.05)) ;
            if (f.arms == Arms.BOW) {
                f.range = Math.max(8, npc.stats.ranged.getRange());
                int burst = Math.max(1, npc.stats.ranged.getBurst());
                f.shotDelay = Math.max(20, ((npc.stats.ranged.getDelayMin() + npc.stats.ranged.getDelayMax()) / 2 + burst * npc.stats.ranged.getBurstDelay()) / burst);
            }
            f.holds = ArmyMarches.stands(npc);
            f.keeps = !npc.getRwArmy().isEmpty() && !ArmyMarches.sent(npc);
        }
        private static String name(ItemStack s) {
            if (s == null || s.isEmpty() || s.getItem().getRegistryName() == null) { return ""; }
            String id = s.getItem().getRegistryName().getResourcePath();
            if (s.hasDisplayName() && Arms.pike(s.getDisplayName().toLowerCase(Locale.ROOT))) { id = "pike"; } // anything named so is one
            id = id.toLowerCase(Locale.ROOT);
            // An axe of a mod that calls it something else.
            return s.getItem() instanceof net.minecraft.item.ItemAxe && Edge.of(id) == Edge.SWORD && !id.contains("sword") ? id + "_axe" : id;
        }
        @Override public void shy(Fighter f) {
            Entity horse = ((Entity) f.owner).getRidingEntity();
            if (horse instanceof net.minecraft.entity.passive.AbstractHorse) { ((net.minecraft.entity.passive.AbstractHorse) horse).makeMad(); } // rears and neighs
        }

        private void release(Ref r) {
            EntityNPCInterface npc = r.npc;
            if (npc.rwFighter == r) {
                npc.rwFighter = null;
                npc.tasks.removeTask(r.task);
                npc.targetTasks.enableControlFlag(1);
                npc.stepHeight = r.step;
                npc.rwMarching = false;
                if (npc.isEntityAlive()) { npc.setAttackTarget(null); npc.setRevengeTarget(null); happens(npc, 0); }
            }
            drop(r);
        }
        void dead(Ref r) {
            r.npc.rwFighter = null;
            r.npc.tasks.removeTask(r.task);
            r.npc.targetTasks.enableControlFlag(1);
            r.npc.stepHeight = r.step;
            drop(r);
        }
        private void drop(Ref r) { r.fighter.alive = false; gone |= men.remove(r) | bodies.remove(r.npc) != null; }
        private boolean gone;

        /** Every half second: who else is near, who is hostile to whom. */
        private void gather() {
            for (Side a : byIndex) { a.living = 0; a.x = a.y = a.z = 0; for (Side b : byIndex) { if (b.index < a.index) { relate(a, b); } } }
            Set<String> armies = new HashSet<String>();
            double x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9;
            for (Ref r : men) {
                armies.add(r.npc.getRwArmy());
                Side s = byIndex.get(r.fighter.side);
                s.living++; s.x += r.npc.posX; s.y += r.npc.posY; s.z += r.npc.posZ;
                x0 = Math.min(x0, r.npc.posX); x1 = Math.max(x1, r.npc.posX); z0 = Math.min(z0, r.npc.posZ); z1 = Math.max(z1, r.npc.posZ);
            }
            double m = Battle.SIGHT;
            for (Entity e : new ArrayList<Entity>(world.loadedEntityList)) {
                if (!(e instanceof EntityLivingBase) || bodies.containsKey(e) || !e.isEntityAlive()) { continue; }
                if (e.posX < x0 - m || e.posX > x1 + m || e.posZ < z0 - m || e.posZ > z1 + m) { continue; }
                if (e instanceof EntityNPCInterface) {
                    EntityNPCInterface npc = (EntityNPCInterface) e;
                    if (npc.isKilled()) { continue; }
                    boolean one = armies.contains(npc.getRwArmy()) && on(npc) && eligible(npc);
                    if (one ? enemyNear(npc) : against(side(npc).index)) { body(npc); }
                } else if (e instanceof EntityPlayer ? against(side(e).index) : e instanceof EntityLiving && ((EntityLiving) e).getAttackTarget() instanceof EntityNPCInterface
                        && ((EntityNPCInterface) ((EntityLiving) e).getAttackTarget()).rwFighter != null) {
                    if (!(e instanceof EntityPlayer)) { quarrel((EntityNPCInterface) ((EntityLiving) e).getAttackTarget(), (EntityLivingBase) e); }
                    body(e);
                }
            }
            horns();
        }
        private boolean against(int side) { for (Side s : byIndex) { if (s.living > 0 && hostile(side, s.index)) { return true; } } return false; }
        private boolean enemyNear(EntityNPCInterface npc) {
            int side = side(npc).index;
            for (Body b : battle.bodies) {
                double dx = b.x - npc.posX, dz = b.z - npc.posZ;
                if (b.alive && dx * dx + dz * dz < Battle.SIGHT * Battle.SIGHT && Math.abs(b.y - npc.posY) < 12 && hostile(side, b.side)) { return true; }
            }
            return false;
        }

        /** The horn calls when a troop charges, when more than half of it has fallen, and when the field is won. */
        private void horns() {
            for (Side s : byIndex) {
                if (s.most < 12 || s.living == 0) { continue; }
                double x = s.x / s.living, y = s.y / s.living, z = s.z / s.living;
                if (s.horn == 0) { s.horn = 1; horn(BattleNet.CHARGE, x, y, z); }
                else if (s.horn == 1 && s.living * 100 < s.most * 45 && s.living >= 4) { s.horn = 2; horn(BattleNet.RETREAT, x, y, z); }
                else if (s.horn < 3 && battle.now > 200 && battle.clear(s.index, x, z, 1e9)) { s.horn = 3; horn(BattleNet.VICTORY, x, y, z); }
            }
        }
        private void horn(int kind, double x, double y, double z) {
            for (EntityPlayer p : world.playerEntities) { if (p instanceof EntityPlayerMP && p.getDistanceSq(x, y, z) < 220 * 220) { BattleNet.send(BattleNet.horn(kind, x, y, z), (EntityPlayerMP) p); } }
        }

        // ---- one tick

        void tick() {
            long t0 = System.nanoTime();
            if (!sparks.isEmpty()) {
                Map<EntityNPCInterface, EntityLivingBase> now = new IdentityHashMap<EntityNPCInterface, EntityLivingBase>(sparks);
                sparks.clear();
                for (Map.Entry<EntityNPCInterface, EntityLivingBase> e : now.entrySet()) {
                    if (e.getKey().world != world || !eligible(e.getKey()) || !e.getValue().isEntityAlive()) { continue; }
                    body(e.getKey());
                    if (!hostile(side(e.getKey()).index, side(e.getValue()).index)) { quarrel(e.getKey(), e.getValue()); } else { body(e.getValue()); }
                }
            }
            if (battle.now % 10 == 0) { gather(); ground.time(); }
            for (Iterator<Map.Entry<Entity, Body>> it = bodies.entrySet().iterator(); it.hasNext();) {
                Map.Entry<Entity, Body> en = it.next();
                Entity e = en.getKey();
                Body b = en.getValue();
                if (!e.isEntityAlive() || e.world != world || !e.addedToChunk || e instanceof EntityNPCInterface && ((EntityNPCInterface) e).isKilled()
                        || e instanceof EntityPlayer && ((EntityPlayer) e).isSpectator()) {
                    b.alive = false; gone = true;
                    if (!(b instanceof Fighter)) { it.remove(); }
                    continue;
                }
                boolean aloft = e instanceof EntityNPCInterface && ((EntityNPCInterface) e).rwAloft;
                // Down again he is one of the men, no longer just a body.
                if (b.aloft && !aloft && !(b instanceof Fighter) && !b.giant) { b.alive = false; gone = true; it.remove(); continue; }
                b.aloft = aloft;
                b.vx = e.posX - b.x; b.vz = e.posZ - b.z;
                b.x = e.posX; b.y = e.getLowestRidingEntity().posY; b.z = e.posZ;
                b.mounted = e.isRiding() || e.width > 1.2;
            }
            if (gone) { sweep(); }
            for (int i = men.size() - 1; i >= 0; i--) {
                Ref r = men.get(i);
                Fighter f = r.fighter;
                f.health = r.npc.getHealth() / Math.max(1, r.npc.getMaxHealth());
                if ((battle.now + f.id) % 40 == 0) {
                    stats(r);
                    if (!eligible(r.npc)) { release(r); continue; }
                }
                if (f.lostAt >= 0 && battle.now - f.lostAt > 110 + (f.id & 31) && !f.busy(battle.now)) { release(r); }
            }
            if (gone) { sweep(); }
            paths = 0;
            long w0 = System.nanoTime();
            ways();
            wayNanos += (System.nanoTime() - w0 - wayNanos) / 20;
            battle.tick();
            for (Ref r : men) { after(r); }
            flush();
            nanos += (System.nanoTime() - t0 - nanos) / 20;
        }

        /** The shared ways of the sides, a slice per tick; and ladders for those who stand before a wall. */
        private void ways() {
            for (Ref r : men) { r.fighter.climbs = r.npc.rwClimb != null; r.fighter.bears = r.npc.rwSiege != null; }
            if (ways.isEmpty()) { return; }
            long until = System.nanoTime() + WAY_NANOS;
            int k = 0;
            for (Map.Entry<Integer, noppes.npcs.rework.army.ArmyWays> e : ways.entrySet()) {
                noppes.npcs.rework.army.ArmyWays w = e.getValue();
                int side = e.getKey();
                if (w.due(battle.now) && (battle.now + k++) % 2 == 0) {
                    int n = battle.bodies.size(), a = 0, b = 0, c = 0;
                    double[] foot = new double[n * 3], horse = new double[n * 3], foe = new double[n * 3];
                    for (Body o : battle.bodies) {
                        if (!o.alive || o instanceof Fighter && ((Fighter) o).climbs) { continue; }
                        if (hostile(side, o.side)) { foe[c * 3] = o.x; foe[c * 3 + 1] = o.y; foe[c * 3 + 2] = o.z; c++; }
                        else if (o.side == side && o instanceof Fighter) {
                            double[] to = o.mounted ? horse : foot;
                            int i = o.mounted ? b++ : a++;
                            to[i * 3] = o.x; to[i * 3 + 1] = o.y; to[i * 3 + 2] = o.z;
                        }
                    }
                    if (c > 0) { w.begin(battle.now, foot, a, horse, b, foe, c); }
                }
                w.work(until);
                if ((battle.now + side) % 20 == 0 && CustomNpcs.RwSiege > 0 && w.asked(battle.now) && w.ready()) {
                    List<EntityNPCInterface> able = new ArrayList<EntityNPCInterface>();
                    int held = 0;
                    for (Ref r : men) {
                        Fighter f = r.fighter;
                        if (f.side != side || f.mounted) { continue; }
                        able.add(r.npc);
                        if (!f.line && !f.holds && (f.way == Fighter.CUT || f.wayLeft > 26 || f.way == Fighter.WAITS || f.climbs)) { held++; }
                    }
                    if (held * 10 > able.size()) { w.siege(byIndex.get(side).faction, able); }
                }
            }
        }

        private noppes.npcs.rework.army.ArmyWays waysOf(int side) {
            noppes.npcs.rework.army.ArmyWays w = ways.get(side);
            if (w == null) { ways.put(side, w = new noppes.npcs.rework.army.ArmyWays(world)); }
            return w;
        }

        @Override public boolean open(Fighter f, Body foe) { return waysOf(f.side).open(battle.now, f.x, f.y, f.z, foe.x, foe.y, foe.z, f.mounted); }
        @Override public int way(Fighter f) {
            Ref r = (Ref) ((EntityNPCInterface) f.owner).rwFighter;
            if (r == null) { return Fighter.UNKNOWN; }
            if (r.own == null) { r.own = new noppes.npcs.rework.army.ArmyWays.Own(); }
            noppes.npcs.rework.army.ArmyWays w = waysOf(f.side);
            int k = w.way(battle.now, r.npc, f.y, f.mounted, f.keeps, r.own, r.npc.collidedHorizontally);
            if (k == Fighter.LED) { f.wayX = w.x; f.wayZ = w.z; f.wayLeft = w.left; } else if (k == Fighter.CLIMBS) { f.climbs = true; }
            return k;
        }
        private final double[] to = new double[2];
        @Override public int bear(Fighter f) {
            int k = noppes.npcs.rework.army.Siege.guide((EntityNPCInterface) f.owner, to);
            f.wayX = k == 0 ? 0 : to[0]; f.wayZ = k == 0 ? 0 : to[1];
            return k == 0 ? Fighter.UNKNOWN : k == 1 ? Fighter.LED : Fighter.WAITS;
        }
        @Override public double space(Fighter f) { return f.mounted ? 1 : waysOf(f.side).space(f.x, f.y, f.z); }
        @Override public boolean brink(Fighter f, double dx, double dz) { return waysOf(f.side).brink(f.x, f.y, f.z, dx, dz); }
        @Override public void drop(Fighter f) { noppes.npcs.rework.climb.Climbs.letGo((EntityNPCInterface) f.owner, 0.16); f.climbs = false; }
        private java.util.function.IntPredicate enemies(int side) {
            return faction -> { for (Side s : byIndex) { if (s.npcs && s.faction == faction && hostile(side, s.index)) { return true; } } return false; };
        }
        @Override public double[] post(Fighter f, double reach) { return noppes.npcs.rework.army.Siege.head(world, f.x, f.y, f.z, reach, enemies(f.side)); }
        @Override public boolean topple(Fighter f) { return noppes.npcs.rework.army.Siege.topple(world, f.x, f.y, f.z, enemies(f.side)); }
        @Override public double stand(double x, double y, double z) { return ground.stand(x, y, z); }

        private void sweep() {
            gone = false;
            for (Iterator<Ref> it = men.iterator(); it.hasNext();) {
                Ref r = it.next();
                if (!r.fighter.alive) {
                    it.remove(); bodies.remove(r.npc);
                    if (r.npc.rwFighter == r) { r.npc.rwFighter = null; r.npc.tasks.removeTask(r.task); r.npc.targetTasks.enableControlFlag(1); r.npc.stepHeight = r.step; }
                }
            }
            for (Iterator<Body> it = battle.bodies.iterator(); it.hasNext();) { if (!it.next().alive) { it.remove(); } }
            for (Iterator<Fighter> it = battle.fighters.iterator(); it.hasNext();) { if (!it.next().alive) { it.remove(); } }
        }

        /** What the others see of him, his CNPC target, his task. */
        private void after(Ref r) {
            Fighter f = r.fighter;
            int kind = f.state == Fighter.State.CHEER || f.state == Fighter.State.IDLE ? BattleNet.NONE : f.mounted ? BattleNet.RIDE
                    : f.block != null && f.block.legion != null ? (f.runs ? BattleNet.RUN : BattleNet.GUARD)
                    : f.block != null && f.block.level && !f.runs ? Math.min(BattleNet.REAR_RANK, BattleNet.FIRST_RANK + f.rank) : f.block != null ? BattleNet.RUN
                    : f.runs && Body.len(f.vx, f.vz) > 0.11 ? BattleNet.RUN : BattleNet.GUARD;
            if (kind == BattleNet.GUARD && r.stance >> 3 == BattleNet.RUN && battle.now - f.since < 6) { kind = BattleNet.RUN; }
            // Only the visual stance changes. Target selection, reach and attacks stay spearman ones.
            if (r.npc.rwJakavasGuard() && !f.mounted && f.arms == Arms.SPEAR
                    && SpearCarry.weapon(r.npc.getHeldItemMainhand().getItem().getRegistryName())) {
                boolean target = f.foe != null && f.foe.alive;
                kind = SpearCarry.engaged(target, target ? f.distance(f.foe) : 0, f.reach,
                        BattleNet.kind(r.stance) == BattleNet.GUARD) ? BattleNet.GUARD : BattleNet.NONE;
            }
            int stance = kind * 8 + f.arms.ordinal();
            if (stance != r.stance || (battle.now + f.id) % 40 == 0) { r.stance = stance; happens(r.npc, stance); }
            if (f.state == Fighter.State.CHEER && !f.busy(battle.now)) {
                Move m = battle.cheer(f);
                if (m != null) { act(f, m); }
            }
            if ((battle.now + f.id) % 10 == 0) {
                Object foe = f.foe != null && f.foe.alive ? f.foe.owner : null;
                if (foe instanceof EntityLivingBase && r.npc.getAttackTarget() != foe) {
                    r.setting = true;
                    try { r.npc.setAttackTarget((EntityLivingBase) foe); } finally { r.setting = false; }
                }
                ensure(r);
            }
            r.npc.rwMarching = true; // walks although his navigator has no path
        }

        private void ensure(Ref r) {
            for (EntityAITasks.EntityAITaskEntry e : r.npc.tasks.taskEntries) { if (e.action == r.task) { return; } }
            r.npc.tasks.addTask(-2, r.task);
        }

        /** Carries out the step he wants; called by his own AI task inside his own update. */
        void walk(Ref r) {
            EntityNPCInterface npc = r.npc;
            Fighter f = r.fighter;
            npc.stepHeight = 1.0f;
            if (npc.rwClimb != null) { if (!npc.getNavigator().noPath()) { npc.getNavigator().clearPath(); } return; }
            Body foe = f.foe;
            if (npc.collidedHorizontally && f.led) { noppes.npcs.rework.army.ArmyWays.door(npc, f.wayX, f.wayZ); }
            if (f.mounted) {
                double v = Body.len(f.wx, f.wz);
                if (v < 0.02) { npc.getMoveHelper().action = EntityMoveHelper.Action.WAIT; }
                else { npc.getMoveHelper().setMoveTo(npc.posX + f.wx / v * 3, f.y, npc.posZ + f.wz / v * 3, ArmyGround.speed(npc, v)); }
                return;
            }
            // Not one whom the shared way leads: he only waits behind the others at a ladder or a gate.
            if (f.stuck && !f.led && foe != null && f.hitAt < 0 && !f.bears && battle.now >= f.overUntil) {
                // Straight on there is a wall: a real path, a few searches per tick for the whole field.
                if (battle.now - r.walkedAt > 30 && paths < 6) {
                    paths++; r.walkedAt = battle.now;
                    Path p = npc.getNavigator().getPathToEntityLiving((Entity) foe.owner);
                    if (p != null) { npc.getNavigator().setPath(p, 1.25); }
                }
                if (!npc.getNavigator().noPath()) { return; }
            } else if (!npc.getNavigator().noPath()) { npc.getNavigator().clearPath(); }
            npc.getMoveHelper().action = EntityMoveHelper.Action.WAIT;
            npc.setMoveForward(0); npc.setMoveStrafing(0);
            // Pushed by others since the last step.
            double px = npc.motionX - r.setX * 0.546, pz = npc.motionZ - r.setZ * 0.546, pl = Body.len(px, pz);
            if (pl > 0.12) { px *= 0.12 / pl; pz *= 0.12 / pl; }
            if (!npc.onGround) { px *= 0.3; pz *= 0.3; }
            r.setX = f.wx + f.shoveX + px * 0.6; r.setZ = f.wz + f.shoveZ + pz * 0.6;
            npc.motionX = r.setX; npc.motionZ = r.setZ;
            if (npc.isInWater() && npc.collidedHorizontally) { npc.motionY = Math.max(npc.motionY, 0.2); }
            float want = (float) (MathHelper.atan2(f.lookZ, f.lookX) * 180 / Math.PI) - 90;
            float by = MathHelper.wrapDegrees(want - npc.rotationYaw);
            npc.rotationYaw += MathHelper.clamp(by, -16, 16);
            if (foe != null && foe.alive && foe.owner instanceof Entity) { npc.getLookHelper().setLookPositionWithEntity((Entity) foe.owner, 20, 20); }
        }

        // ---- the world as the battle sees it

        @Override public boolean free(Fighter f, double dx, double dz) {
            if (f.mounted) { return true; } // a rider has looked where he goes ({@link Battle#rider})
            double on = f.runs ? 0.75 : 0.5;
            return ground.step(f.x, f.y, f.z, f.x + dx * on, f.z + dz * on, f.led ? 3 : 2, false);
        }

        @Override public double clear(Fighter f, double dx, double dz, double most) { return ground.clear(f.x, f.y, f.z, dx, dz, most, 3, true); }
        @Override public boolean dismount(Fighter f) {
            EntityNPCInterface npc = (EntityNPCInterface) f.owner;
            noppes.npcs.rework.mount.Rider.down(npc, 200);
            if (npc.isRiding()) { return false; }
            Ref r = (Ref) npc.rwFighter;
            f.mounted = false; stats(r); r.lastX = npc.posX; r.lastZ = npc.posZ;
            return true;
        }

        @Override public void act(Fighter f, Move move) { happens((Entity) f.owner, BattleNet.MOVE + move.id); }

        void happens(Entity e, int code) {
            if (actCount + 2 > acts.length) { acts = Arrays.copyOf(acts, acts.length * 2); }
            acts[actCount++] = e.getEntityId(); acts[actCount++] = code;
            where.add(e);
        }
        private final List<Entity> where = new ArrayList<Entity>();

        @Override public void strike(Fighter f, Body foe, Move move, boolean warded) {
            EntityNPCInterface npc = (EntityNPCInterface) f.owner;
            EntityLivingBase target = (EntityLivingBase) foe.owner;
            if (!npc.isEntityAlive() || !target.isEntityAlive() || !npc.canEntityBeSeen(target)) { return; }
            if (warded) {
                happens(target, BattleNet.WARDED);
                if (foe instanceof Fighter && ((Fighter) foe).openUntil > battle.now + 40 && target instanceof EntityNPCInterface) { noppes.npcs.rework.shield.Shields.open((EntityNPCInterface) target, 46); }
                return;
            }
            dealing = true;
            boolean hit;
            try { hit = npc.attackEntityAsMob(target); } finally { dealing = false; }
            if (hit && target.isEntityAlive()) { happens(target, move.heavy ? BattleNet.HIT_HARD : BattleNet.HIT); }
        }

        @Override public void shoot(Fighter f, Body foe, boolean high) {
            EntityNPCInterface npc = (EntityNPCInterface) f.owner;
            EntityLivingBase target = (EntityLivingBase) foe.owner;
            // Over a parapet, a hedge or a hill in an arc.
            if (npc.isEntityAlive() && target.isEntityAlive()) { npc.attackEntityWithRangedAttack(target, high || !npc.canEntityBeSeen(target) ? 1 : 0); }
        }

        /** One packet for everybody who is near enough to see or hear it. */
        private void flush() {
            if (actCount > 0) {
                for (EntityPlayer p : world.playerEntities) {
                    if (!(p instanceof EntityPlayerMP)) { continue; }
                    EntityPlayerMP to = (EntityPlayerMP) p;
                    PacketBuffer b = null;
                    int n = 0;
                    for (int i = 0; i < actCount; i += 2) {
                        Entity e = where.get(i / 2);
                        double dx = e.posX - p.posX, dz = e.posZ - p.posZ;
                        if (dx * dx + dz * dz > 144 * 144) { continue; }
                        if (b == null) { b = BattleNet.buffer(BattleNet.ACTS); }
                        b.writeVarInt(acts[i]); b.writeByte(acts[i + 1]); n++;
                    }
                    if (b == null) { continue; }
                    if (told.add(to)) { BattleNet.send(BattleNet.names(moves()), to); }
                    BattleNet.send(b, to);
                }
            }
            if (!stuck.isEmpty()) {
                for (EntityPlayer p : world.playerEntities) {
                    if (!(p instanceof EntityPlayerMP)) { continue; }
                    PacketBuffer b = null;
                    for (float[] a : stuck) {
                        double dx = a[0] - p.posX, dz = a[2] - p.posZ;
                        if (dx * dx + dz * dz > 144 * 144) { continue; }
                        if (b == null) { b = BattleNet.buffer(BattleNet.ARROWS); }
                        for (int i = 0; i < 3; i++) { b.writeFloat(a[i]); }
                        for (int i = 3; i < 6; i++) { b.writeByte(Math.round(a[i] * 127)); }
                    }
                    if (b != null) { BattleNet.send(b, (EntityPlayerMP) p); }
                }
                stuck.clear();
            }
            actCount = 0; where.clear();
            if (battle.now % 200 == 0) { told.retainAll(world.playerEntities); }
        }
    }
}
