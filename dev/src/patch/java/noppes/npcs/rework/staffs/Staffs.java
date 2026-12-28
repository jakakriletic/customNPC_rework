package noppes.npcs.rework.staffs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

import io.netty.buffer.Unpooled;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ActionResult;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.Army;
import noppes.npcs.rework.army.ArmyWorldData;
import noppes.npcs.rework.dragon.Frost;

/**
 * M41: the staffs of Varied Commodities, each with a spell of its own. The staff is held and let go like a bow; the game itself tells both sides, so nothing
 * has to be asked of the server. The elemental staffs have no magic at all.
 */
public final class Staffs {
    public static final String CHANNEL = "rwstaffs";
    public static final byte BEGIN = 1, EVENT = 2, FORGED = 3, FIZZLE = 4;
    /** How far a spell is seen. */
    private static final double SEEN = 112;
    private static final ResourceLocation MANA = new ResourceLocation("variedcommodities", "mana");
    public static FMLEventChannel channel;
    private static final List<Cast> CASTS = new ArrayList<Cast>();

    private Staffs() { }

    public static void install() {
        channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL);
        MinecraftForge.EVENT_BUS.register(new Staffs());
    }

    // ---- called by the staff itself (StaffPatch)

    public static ActionResult<ItemStack> click(World w, EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        Spell k = Spell.of(s);
        if (k == null) { return new ActionResult<ItemStack>(EnumActionResult.PASS, s); }
        if (!free(p, s) && mana(p).isEmpty()) {
            if (!w.isRemote) {
                p.sendStatusMessage(new TextComponentString("No mana left"), true);
                sound(w, p.getPositionVector(), SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.35F, 1.7F);
                p.getCooldownTracker().setCooldown(s.getItem(), 10);
            }
            return new ActionResult<ItemStack>(EnumActionResult.FAIL, s);
        }
        p.setActiveHand(hand);
        if (!w.isRemote && p.isHandActive()) {
            if (k == Spell.IRON) { add(new Casts.Blades(p, s)); } else if (k == Spell.DIAMOND) { add(new Casts.Prism(p, s)); }
        }
        return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, s);
    }

    public static void using(ItemStack s, EntityLivingBase e, int left) {
        Spell k = Spell.of(s);
        if (k == null || e.world.isRemote) { return; }
        SpellSounds.held(k, e, s.getMaxItemUseDuration() - left);
    }

    public static void stopped(ItemStack s, World w, EntityLivingBase e, int left) {
        Spell k = Spell.of(s);
        if (k == null || w.isRemote || !(e instanceof EntityPlayer)) { return; }
        int held = s.getMaxItemUseDuration() - left;
        EntityPlayer p = (EntityPlayer) e;
        if (k == Spell.DIAMOND) { return; }
        if (k == Spell.IRON) { for (Cast c : CASTS) { if (c.by == e && c instanceof Casts.Blades && ((Casts.Blades) c).release()) { pay(p, s, k.rest); } } return; }
        if (held < k.charge) { return; }
        if (!free(p, s) && mana(p).isEmpty()) { return; }
        Cast c = Casts.of(k, p, s, look(p, 40, k == Spell.BRONZE ? 7 : 0));
        if (c == null) { sound(w, p.getPositionVector(), SoundEvents.BLOCK_NOTE_SNARE, 0.4F, 0.6F); p.getCooldownTracker().setCooldown(s.getItem(), 8); return; }
        add(c);
        pay(p, s, k.rest);
    }

    /** How the arms look is ours to say, not that of a bow. */
    public static EnumAction action(ItemStack s) { return EnumAction.NONE; }

    // ---- mana

    private static int level(String enchant, ItemStack s) {
        Enchantment e = Enchantment.getEnchantmentByLocation("variedcommodities:" + enchant);
        return e == null ? 0 : EnchantmentHelper.getEnchantmentLevel(e, s);
    }
    static float power(ItemStack s) { return 1 + 0.2F * level("vc_damage", s); }
    static boolean free(EntityPlayer p, ItemStack s) { return p.capabilities.isCreativeMode || level("vc_infinite", s) > 0; }
    static ItemStack mana(EntityPlayer p) {
        Item i = Item.REGISTRY.getObject(MANA);
        if (i == null) { return ItemStack.EMPTY; }
        for (EnumHand h : EnumHand.values()) { if (p.getHeldItem(h).getItem() == i) { return p.getHeldItem(h); } }
        for (int k = 0; k < p.inventory.getSizeInventory(); k++) { ItemStack s = p.inventory.getStackInSlot(k); if (s.getItem() == i) { return s; } }
        return ItemStack.EMPTY;
    }
    /** @return false when he has nothing to pay with */
    static boolean pay(EntityPlayer p, ItemStack s, int rest) {
        if (rest > 0) { p.getCooldownTracker().setCooldown(s.getItem(), rest); }
        if (free(p, s)) { return true; }
        ItemStack m = mana(p);
        if (m.isEmpty()) { return false; }
        m.shrink(1);
        return true;
    }

    // ---- spells at work

    static void add(Cast c) { CASTS.add(c); }
    static List<Cast> casts() { return CASTS; }

    @SubscribeEvent public void tick(TickEvent.WorldTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END || ev.world.isRemote || CASTS.isEmpty()) { return; }
        for (Cast c : new ArrayList<Cast>(CASTS)) {
            if (c.w != ev.world) { continue; }
            boolean on;
            try { on = c.by.world == c.w && c.tick(); } catch (RuntimeException e) { noppes.npcs.LogWriter.error("RWSTAFFS " + c.spell, e); on = false; }
            c.age++;
            if (!on) { CASTS.remove(c); }
        }
    }
    @SubscribeEvent public void unload(WorldEvent.Unload ev) { for (Iterator<Cast> i = CASTS.iterator(); i.hasNext(); ) { if (i.next().w == ev.getWorld()) { i.remove(); } } }

    // ---- packets

    public static PacketBuffer packet(byte kind) { PacketBuffer b = new PacketBuffer(Unpooled.buffer()); b.writeByte(kind); return b; }
    static void tell(World w, Vec3d at, PacketBuffer b) {
        for (EntityPlayer p : w.playerEntities) {
            if (p instanceof EntityPlayerMP && p.getDistanceSq(at.x, at.y, at.z) < SEEN * SEEN) { channel.sendTo(new FMLProxyPacket(new PacketBuffer(b.copy()), CHANNEL), (EntityPlayerMP) p); }
        }
        b.release();
    }
    static void sound(World w, Vec3d at, SoundEvent s, float volume, float pitch) { w.playSound(null, at.x, at.y, at.z, s, SoundCategory.PLAYERS, volume, pitch * (0.96F + w.rand.nextFloat() * 0.08F)); }

    // ---- friend and foe

    /** Whom his magic goes round: himself, his pets and his team, his army, NPCs who like him, and players he may not fight. */
    public static boolean friend(EntityLivingBase by, Entity e) {
        if (e == by || e.isRidingSameEntity(by) || by.getTeam() != null && by.isOnSameTeam(e)) { return true; }
        Entity rider = e.getControllingPassenger();
        if (rider != null && rider != e && !(e instanceof EntityPlayer)) { return friend(by, rider); }
        if (by instanceof EntityNPCInterface) { return !Frost.enemy((EntityNPCInterface) by, e); }
        if (e instanceof EntityPlayer) { return ((EntityPlayer) e).isSpectator() || ((EntityPlayer) e).isCreative() || by instanceof EntityPlayer && !((EntityPlayer) by).canAttackPlayer((EntityPlayer) e); }
        if (e instanceof IEntityOwnable && ((IEntityOwnable) e).getOwner() == by) { return true; }
        if (e instanceof AbstractHorse && by.getUniqueID().equals(((AbstractHorse) e).getOwnerUniqueId())) { return true; }
        if (!(e instanceof EntityNPCInterface) || !(by instanceof EntityPlayer)) { return false; }
        EntityNPCInterface n = (EntityNPCInterface) e;
        if (n.getAttackTarget() == by) { return false; }
        return n.getOwner() == by || army(n, (EntityPlayer) by) || n.faction != null && n.faction.isFriendlyToPlayer((EntityPlayer) by);
    }
    private static boolean army(EntityNPCInterface n, EntityPlayer p) {
        String a = n.getRwArmy();
        if (a == null || a.isEmpty() || p.getServer() == null) { return false; }
        Army army = ArmyWorldData.get(p.getServer()).registry().get(a);
        return army != null && army.ownerType() == Army.OwnerType.PLAYER && army.owner().equalsIgnoreCase(p.getUniqueID().toString());
    }

    /** Whom magic that looks for somebody by itself may take: those who fight him or his, and monsters that are awake. */
    static boolean foe(EntityLivingBase by, Entity e) {
        if (!(e instanceof EntityLivingBase) || !e.isEntityAlive() || !e.canBeCollidedWith() || friend(by, e)) { return false; }
        if (by instanceof EntityNPCInterface) { return true; }
        if (e instanceof EntityPlayer) { return by.getRevengeTarget() == e || ((EntityPlayer) e).getLastAttackedEntity() == by; }
        if (e.getControllingPassenger() instanceof EntityLivingBase && e.getControllingPassenger() != e) { return foe(by, e.getControllingPassenger()); }
        EntityLivingBase goal = e instanceof EntityLiving ? ((EntityLiving) e).getAttackTarget() : null;
        if (goal != null && friend(by, goal)) { return true; }
        if (e instanceof EntityNPCInterface) { EntityNPCInterface n = (EntityNPCInterface) e; return !n.isKilled() && n.faction != null && by instanceof EntityPlayer && n.faction.isAggressiveToPlayer((EntityPlayer) by); }
        if (e instanceof EntityEnderman || e instanceof EntityPigZombie) { return goal != null; }
        return e instanceof IMob;
    }

    /** Those a spell may look for around a place, the nearest first, whom it can see from there. */
    static List<EntityLivingBase> foes(Cast c, final Vec3d at, double r, double seen) {
        List<EntityLivingBase> l = new ArrayList<EntityLivingBase>();
        for (EntityLivingBase e : c.w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(at.x, at.y, at.z, at.x, at.y, at.z).grow(r))) {
            if (e != c.meant && !foe(c.by, e) || e == c.by || !e.isEntityAlive()) { continue; }
            Vec3d m = middle(e);
            if (m.distanceTo(at) > r + e.width / 2 || seen > 0 && wall(c.w, at, m) != null) { continue; }
            l.add(e);
        }
        Collections.sort(l, new Comparator<EntityLivingBase>() { @Override public int compare(EntityLivingBase a, EntityLivingBase b) { return Double.compare(middle(a).squareDistanceTo(at), middle(b).squareDistanceTo(at)); } });
        return l;
    }

    // ---- looking

    public static Vec3d middle(Entity e) { return new Vec3d(e.posX, e.getEntityBoundingBox().minY + e.height * 0.55, e.posZ); }
    /** The first thing magic does not go through; grass, water and the like it does. */
    public static RayTraceResult wall(World w, Vec3d a, Vec3d b) { return w.rayTraceBlocks(a, b, false, true, false); }
    /** The top of the ground under a place, NaN when there is none within so many blocks. */
    public static double ground(World w, double x, double top, double z, double deep) {
        RayTraceResult r = wall(w, new Vec3d(x, top, z), new Vec3d(x, top - deep, z));
        return r == null || r.sideHit != EnumFacing.UP ? Double.NaN : r.hitVec.y;
    }

    static final class Aim { Vec3d eye, dir, at; EntityLivingBase on; EnumFacing side; }
    /** Where he looks; so many degrees beside somebody still count as at him. */
    static Aim look(EntityLivingBase by, double reach, double near) {
        Aim a = new Aim();
        a.eye = by.getPositionEyes(1); a.dir = by.getLookVec();
        a.at = a.eye.add(a.dir.scale(reach));
        RayTraceResult r = wall(by.world, a.eye, a.at);
        if (r != null) { a.at = r.hitVec; a.side = r.sideHit; }
        double best = Double.MAX_VALUE;
        for (Entity e : by.world.getEntitiesWithinAABBExcludingEntity(by, new AxisAlignedBB(a.eye.x, a.eye.y, a.eye.z, a.at.x, a.at.y, a.at.z).grow(1 + reach * Math.tan(Math.toRadians(near))))) {
            if (!(e instanceof EntityLivingBase) || !e.isEntityAlive() || !e.canBeCollidedWith() || e.isRidingSameEntity(by) || e instanceof EntityPlayer && ((EntityPlayer) e).isSpectator()) { continue; }
            RayTraceResult h = e.getEntityBoundingBox().grow(0.2).calculateIntercept(a.eye, a.at);
            double d;
            if (h != null) { d = h.hitVec.distanceTo(a.eye); }
            else {
                if (near <= 0 || !foe(by, e)) { continue; }
                Vec3d m = middle(e).subtract(a.eye);
                double far = m.lengthVector(), off = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, m.dotProduct(a.dir) / far))));
                if (off > near || far > reach || wall(by.world, a.eye, middle(e)) != null) { continue; }
                d = far + 100;
            }
            if (d < best) { best = d; a.on = (EntityLivingBase) e; }
        }
        if (a.on != null) { a.at = middle(a.on); a.side = null; }
        return a;
    }

    // ---- harm

    private static final class Source extends EntityDamageSourceIndirect {
        private final Spell spell;
        Source(Entity who, Spell k) { super("rwstaff", who, who); spell = k; }
        @Override public ITextComponent getDeathMessage(EntityLivingBase dead) {
            String how;
            switch (spell) {
                case WOOD: how = " was dragged under the briars of "; break;
                case STONE: how = " was flattened by a boulder of "; break;
                case BRONZE: how = " was struck by the lightning of "; break;
                case IRON: how = " was run through by the blades of "; break;
                case GOLD: how = " stood too long in the sun of "; break;
                case DIAMOND: how = " was cut by the prism of "; break;
                case EMERALD: how = " broke together with the image of "; break;
                case FROST: how = " withered in the winter of "; break;
                case DEMONIC: how = " was reaped by "; break;
                default: how = " fell to the magic of ";
            }
            return new TextComponentString("").appendSibling(dead.getDisplayName()).appendText(how).appendSibling(getTrueSource().getDisplayName());
        }
    }
    static DamageSource source(Cast c) { DamageSource s = new Source(c.by, c.spell).setProjectile(); if (c.spell == Spell.GOLD) { s.setFireDamage(); } if (c.spell == Spell.FROST) { s.setMagicDamage(); } return s; }

    /** Every blow counts, without the half second of safety after the last; push and lift are in blocks a tick. */
    static boolean hurt(Cast c, EntityLivingBase v, float damage, Vec3d dir, double push, double lift) {
        double x = v.motionX, y = v.motionY, z = v.motionZ;
        v.hurtResistantTime = 0;
        if (!v.attackEntityFrom(source(c), damage * c.power)) { return false; }
        double k = 1 - Math.min(1, v.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue());
        v.motionX = x; v.motionY = y; v.motionZ = z;
        if (push > 0 || lift > 0) {
            Vec3d f = new Vec3d(dir.x, 0, dir.z);
            f = f.lengthVector() < 0.01 ? Vec3d.ZERO : f.normalize();
            Frost.throwBack(v, f.x, f.z, push * k, lift * k);
        }
        if (!v.isEntityAlive()) { return true; }
        int poison = level("vc_poison", c.stack), daze = level("vc_confusion", c.stack);
        if (poison > 0 && v.getRNG().nextInt(4) < poison) { v.addPotionEffect(new PotionEffect(MobEffects.POISON, 100)); }
        if (daze > 0 && v.getRNG().nextInt(4) < daze) { v.addPotionEffect(new PotionEffect(MobEffects.NAUSEA, 100)); }
        return true;
    }

    /** Somebody who is held cannot walk or jump; what is as big as a house is only slowed. */
    static int hold(EntityLivingBase e, int ticks) {
        if (!e.isNonBoss() || e.width > 2.4F) { e.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, ticks, 1, false, false)); return 0; }
        if (e instanceof EntityPlayer) { ticks = ticks * 2 / 3; }
        e.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, ticks, 6, false, false));
        return ticks;
    }
    static void still(EntityLivingBase e) {
        e.motionX = e.motionZ = 0;
        if (e.motionY > 0) { e.motionY = 0; }
        if (e instanceof EntityPlayer) { e.velocityChanged = true; }
        else if (e instanceof EntityLiving && !(e instanceof EntityNPCInterface)) { ((EntityLiving) e).getNavigator().clearPath(); }
    }
}
