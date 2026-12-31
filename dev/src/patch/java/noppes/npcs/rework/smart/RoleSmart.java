package noppes.npcs.rework.smart;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.roles.RoleInterface;

/** Role 8: an NPC who plays Minecraft like a player. Settings from the editor; the thinking is in {@link Mind}. */
public final class RoleSmart extends RoleInterface {
    public static final int ID = 8;

    public String team = "";
    /** What the editor asked for; given to the team when it starts. */
    public String goal = "";
    public Persona persona = Persona.BRAVE;
    public int buddies;
    /** How many men he gathers around himself, and how well he fights: 1 clumsy, 2 good, 3 a master. */
    public int company, skill = 2;
    public boolean claude;
    /** M27: the character whose soul lives in him, "" for none. */
    public String soul = "";
    /** M30: he wears no armour over his looks. */
    public boolean bare;
    /** How much harder than another man he strikes with the same weapon. */
    public double might;
    /** M35: how restless one with a soul is: 0 calm, 1 as others, 2 lively. */
    public int temper;
    /** M22.1: a man of the cavalry has a horse of his own, given to him; anybody else has to catch one. */
    public boolean cavalry;
    /** M22.2: with Start he becomes the general of the team, over this army if one is named. */
    public boolean general;
    public String army = "";
    /** Set by the editor's start button until the server has started him. */
    public boolean start;
    /** For the editor: lines about the team. */
    public final java.util.List<String> status = new java.util.ArrayList<String>();
    /** Friends one can bring along in the editor. */
    public static final int MOST = 23;
    Mind mind;
    private NBTTagCompound saved;

    public RoleSmart(EntityNPCInterface npc) { super(npc); }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound c) {
        c.setString("RwSmartTeam", team);
        c.setString("RwSmartGoal", goal);
        c.setString("RwSmartPersona", persona.name());
        c.setInteger("RwSmartBuddies", buddies);
        c.setInteger("RwSmartCompany", company);
        c.setInteger("RwSmartSkill", skill);
        c.setBoolean("RwSmartClaude", claude);
        c.setBoolean("RwSmartDigging", digging);
        if (!soul.isEmpty()) { c.setString("RwSmartSoul", soul); }
        if (bare) { c.setBoolean("RwSmartBare", true); }
        if (might != 0) { c.setDouble("RwSmartMight", might); }
        if (temper != 0) { c.setInteger("RwSmartTemper", temper); }
        c.setBoolean("RwSmartCavalry", cavalry);
        c.setBoolean("RwSmartGeneral", general);
        c.setString("RwSmartArmy", army);
        if (start) { c.setBoolean("RwSmartStart", true); }
        if (c.getBoolean("RoleData")) {
            // For the editor, not for the disk.
            net.minecraft.nbt.NBTTagList l = new net.minecraft.nbt.NBTTagList();
            if (mind != null) { for (String s : mind.report()) { l.appendTag(new net.minecraft.nbt.NBTTagString(s)); } }
            c.setTag("RwSmartStatus", l);
            return c;
        }
        if (mind != null) { c.setTag("RwSmartMind", mind.save()); } else if (saved != null) { c.setTag("RwSmartMind", saved); }
        return c;
    }

    @Override public void readFromNBT(NBTTagCompound c) {
        String was = team;
        team = c.getString("RwSmartTeam");
        goal = c.getString("RwSmartGoal");
        Persona p = Persona.of(c.getString("RwSmartPersona"));
        persona = p == null ? Persona.BRAVE : p;
        buddies = Math.max(0, Math.min(MOST, c.getInteger("RwSmartBuddies")));
        company = Math.max(0, Math.min(Company.MAX, c.getInteger("RwSmartCompany")));
        skill = c.hasKey("RwSmartSkill") ? Math.max(1, Math.min(3, c.getInteger("RwSmartSkill"))) : 2;
        claude = c.getBoolean("RwSmartClaude");
        digging = c.getBoolean("RwSmartDigging");
        soul = c.getString("RwSmartSoul");
        if (c.hasKey("RwSmartMight")) { might = c.getDouble("RwSmartMight"); }
        if (c.hasKey("RwSmartMind", 10) || c.hasKey("RwSmartBare")) { bare = c.getBoolean("RwSmartBare"); }
        if (c.hasKey("RwSmartMind", 10) || c.hasKey("RwSmartTemper")) { temper = Math.max(0, Math.min(2, c.getInteger("RwSmartTemper"))); }
        cavalry = c.getBoolean("RwSmartCavalry");
        general = c.getBoolean("RwSmartGeneral");
        army = c.getString("RwSmartArmy");
        start = c.getBoolean("RwSmartStart");
        // The editor sends settings only; what he carries and knows stays.
        if (c.hasKey("RwSmartMind", 10)) { saved = c.getCompoundTag("RwSmartMind"); if (mind != null) { mind.load(saved); } }
        if (mind != null && !was.equalsIgnoreCase(team)) { mind.leaveTeam(was); }
        status(c);
    }

    public void status(NBTTagCompound c) {
        status.clear();
        net.minecraft.nbt.NBTTagList l = c.getTagList("RwSmartStatus", 8);
        for (int i = 0; i < l.tagCount(); i++) { status.add(l.getStringTagAt(i)); }
    }

    /** The body of a player: 20 hearts' halves, no healing by itself, comes back after death. */
    boolean digging;
    boolean canDig() { return soul.isEmpty() || digging; }

    public static void mortal(noppes.npcs.entity.data.DataStats stats) {
        stats.healthRegen = 0;
        stats.combatRegen = 0;
        stats.spawnCycle = 3;
        stats.rwDeadBody = true;
        stats.hideKilledBody = true;
    }

    void setUp() {
        npc.stats.maxHealth = 20;
        npc.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20);
        mortal(npc.stats);
        npc.ais.returnToStart = false;
        npc.ais.onAttack = 0;
        npc.ais.doorInteract = 1;
        npc.ais.findShelter = 2;
        npc.ais.stopAndInteract = false;
        npc.ais.setWalkingSpeed(5);
        npc.advanced.attackOtherFactions = false;
        npc.advanced.defendFaction = false;
    }

    /** His head; with the first tick, or at once for one who is given things as he appears. */
    void wake() {
        if (mind != null) { return; }
        if (soul.isEmpty() && npc.stats.healthRegen != 0) { setUp(); }
        mortal(npc.stats);
        mind = new Mind(npc, this);
        // A copy of him (cloner, spawn egg) starts his own life: no doubled things.
        if (saved != null && npc.getUniqueID().toString().equals(saved.getString("Soul"))) { mind.load(saved); }
        saved = null;
    }

    /** Every server tick, before the NPC moves. */
    public void tick() {
        if (CustomNpcs.RwSmart < 1 || npc.world.isRemote) { return; }
        wake();
        try { mind.tick(); }
        catch (RuntimeException e) {
            // Whatever goes wrong in one head must not stop the world.
            if (npc.world.getTotalWorldTime() - failedAt > 200) { failedAt = npc.world.getTotalWorldTime(); noppes.npcs.LogWriter.error("RWSMART " + npc.getName() + " stumbled", e); }
        }
    }
    private long failedAt = -1000;

    @Override public void interact(EntityPlayer player) { if (mind != null) { mind.greet(player); } else { npc.say(player, npc.advanced.getInteractLine()); } }
    @Override public void killed() { if (mind != null) { mind.died(); } }
    @Override public void delete() { if (mind != null) { mind.removed(); } }
    @Override public boolean aiShouldExecute() { return false; }

    public Mind mind() { return mind; }

    // ---- hooks of the NPC class

    /** Armour counts for him as for a player, and wears out. */
    public void wear(DamageSource source, float damage) {
        if (source.isUnblockable() || mind == null) { return; }
        int d = (int) Math.max(1, damage / 4);
        for (EntityEquipmentSlot s : Mind.ARMOUR) {
            ItemStack a = npc.getItemStackFromSlot(s);
            if (a.isEmpty() || !a.isItemStackDamageable()) { continue; }
            a.damageItem(d, npc);
            if (a.isEmpty()) { npc.setItemStackToSlot(s, ItemStack.EMPTY); }
        }
    }

    public void wearShield(float damage) {
        ItemStack s = npc.getHeldItemOffhand();
        if (damage < 3 || s.isEmpty()) { return; }
        s.damageItem(1 + (int) damage, npc);
        if (s.isEmpty()) { npc.resetActiveHand(); npc.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, ItemStack.EMPTY); }
    }

    /** Somebody or something hit him. */
    public void hurt(DamageSource source) { if (mind != null) { mind.hurt(source); } }
    /** The keys he holds down in this tick, or null: {to the left, ahead}. He walks, runs and jumps by the numbers of a player then. */
    public float[] keys() { return mind == null || mind.body == null ? null : mind.body.steer(); }
    /** At a wall in the water he stands on the bottom while his breath lasts: afloat he digs 25 times slower. */
    public boolean stands() { return npc.isSwingInProgress && (npc.getAir() > 100 || mind.planted) && walks(); }
    /** One step more and there is lava or an abyss under him: whoever looks where he goes does not take it. A jump, a push and a portal are something else. */
    public static boolean edge(EntityNPCInterface n, double x, double z) {
        if (!n.onGround || n.isInLava() || n.isInWater() || noppes.npcs.rework.hook.Hooks.rides(n)) { return false; }
        double nx = n.posX + x * 1.5, nz = n.posZ + z * 1.5;
        Mind s = ((RoleSmart) n.roleInterface).mind;
        if (s != null && s.deck != null && s.deck.aboard()) { return !s.deck.leaves() && s.deck.holds(n.posX, n.posZ) && !s.deck.holds(nx, nz); }
        if (!abyss(n, nx, nz)) { return false; }
        Mind m = ((RoleSmart) n.roleInterface).mind;
        if (m == null || m.body == null || !m.body.moving()) { return !abyss(n, n.posX, n.posZ); }
        // On a planned way he may lean over the edge, as whoever builds a bridge does, while there is something under his heels.
        return abyss(n, nx - 0.27, nz - 0.27) && abyss(n, nx - 0.27, nz + 0.27) && abyss(n, nx + 0.27, nz - 0.27) && abyss(n, nx + 0.27, nz + 0.27);
    }

    /** Whether a leap this way could end in lava or an abyss. */
    static boolean leapless(EntityNPCInterface n, double dx, double dz, double far) {
        double l = Math.sqrt(dx * dx + dz * dz);
        if (l < 0.01) { return false; }
        Mind s = ((RoleSmart) n.roleInterface).mind;
        if (s != null && s.deck != null && s.deck.aboard()) { for (double d = 1; d <= far; d += 0.8) { if (!s.deck.holds(n.posX + dx / l * d, n.posZ + dz / l * d)) { return true; } } return false; }
        for (double d = 1; d <= far; d += 0.8) { if (abyss(n, n.posX + dx / l * d, n.posZ + dz / l * d)) { return true; } }
        return false;
    }

    private static boolean abyss(EntityNPCInterface n, double x, double z) {
        net.minecraft.util.math.BlockPos.MutableBlockPos p = new net.minecraft.util.math.BlockPos.MutableBlockPos();
        int y = net.minecraft.util.math.MathHelper.floor(n.posY + 0.01), px = net.minecraft.util.math.MathHelper.floor(x), pz = net.minecraft.util.math.MathHelper.floor(z);
        for (int i = 0; i < 8; i++) {
            p.setPos(px, y - i, pz);
            if (!n.world.isBlockLoaded(p)) { return false; }
            net.minecraft.block.state.IBlockState s = n.world.getBlockState(p);
            net.minecraft.block.material.Material k = s.getMaterial();
            if (k == net.minecraft.block.material.Material.LAVA) { return true; }
            if (k.blocksMovement() || k.isLiquid() || k == net.minecraft.block.material.Material.PORTAL || s.getBlock().isLadder(s, n.world, p, n)) { return false; }
        }
        return n.dimension != 1;
    }

    /** The AI tasks were rebuilt. */
    public void rebuilt() { if (mind != null && mind.body != null) { mind.body.rebuilt(); } }

    /** One who is on his way or at work is not shoved about by his own people: they let him by. */
    public static boolean passes(EntityNPCInterface a, net.minecraft.entity.Entity b) {
        if (a.world.isRemote || !(b instanceof EntityNPCInterface)) { return false; }
        EntityNPCInterface o = (EntityNPCInterface) b;
        boolean x = on(a), y = on(o);
        if (!x && !y || !(x && ((RoleSmart) a.roleInterface).walks() || y && ((RoleSmart) o.roleInterface).walks())) { return false; }
        return Teams.friends(a, o);
    }
    private boolean walks() { return mind != null && mind.body != null && mind.body.moving(); }

    /** Whether the smart head runs him now. */
    public static boolean on(EntityNPCInterface npc) { return CustomNpcs.RwSmart >= 1 && is(npc); }
    public static boolean is(EntityNPCInterface npc) { return npc.advanced != null && npc.advanced.role == ID && npc.roleInterface instanceof RoleSmart; }
    /** Whether the blow of one NPC on another counts although they are of one faction. */
    public static boolean foes(EntityNPCInterface a, EntityNPCInterface b) { return (is(a) || is(b)) && !Teams.friends(a, b) && !stray(a, b); }
    /** People of one faction round a character with a soul serve one side: a blow that was meant for somebody else does not start a quarrel among them. */
    private static boolean stray(EntityNPCInterface a, EntityNPCInterface b) {
        return a.faction != null && b.faction != null && a.faction.id == b.faction.id && (soul(a) || soul(b)) && !after(a, b) && !after(b, a);
    }
    private static boolean soul(EntityNPCInterface n) { return is(n) && !((RoleSmart) n.roleInterface).soul.isEmpty(); }
    /** Whether a really wants to fight b, by an order or because b wants to fight him. */
    private static boolean after(EntityNPCInterface a, EntityNPCInterface b) {
        if (a.getAttackTarget() == b) { return true; }
        Mind m = is(a) ? ((RoleSmart) a.roleInterface).mind : null;
        return m != null && m.fight != null && (m.fight.target() == b || m.fight.hunting(b));
    }
}
