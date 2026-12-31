package noppes.npcs.rework.smart;

import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.ForgeEventFactory;
import noppes.npcs.NpcDamageSource;
import noppes.npcs.api.NpcAPI;
import noppes.npcs.entity.EntityNPCInterface;

/** Everything a player does with the mouse: dig, place, use, strike and shoot, with the reach and the speed of a player. */
final class Hands {
    static final double REACH = 4.5;

    private final Mind m;
    private final EntityNPCInterface npc;
    private Ghost ghost;
    private BlockPos digging;
    private float progress;
    private int lastDig;
    int nextBlow, draw;
    private ItemStack shown = ItemStack.EMPTY;

    Hands(Mind m) { this.m = m; this.npc = m.npc; }

    WorldServer world() { return (WorldServer) npc.world; }

    Ghost ghost() {
        if (ghost == null || ghost.world != npc.world) { ghost = new Ghost(world(), npc.getName()); }
        return ghost;
    }

    Vec3d eyes() { return new Vec3d(npc.posX, npc.posY + npc.getEyeHeight(), npc.posZ); }

    void look(double x, double y, double z) {
        if (!m.role().soul.isEmpty() && !m.fight.busy()) { turn(x, y, z); return; }
        npc.getLookHelper().setLookPosition(x, y, z, 40, 40);
        double dx = x - npc.posX, dz = z - npc.posZ, dy = y - (npc.posY + npc.getEyeHeight());
        npc.rotationYawHead = (float) (MathHelper.atan2(dz, dx) * 57.29577951308232) - 90;
        npc.rotationPitch = (float) -(MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 57.29577951308232);
        if (!m.body.moving()) { npc.renderYawOffset = npc.rotationYaw = npc.rotationYawHead; }
    }

    /** As people turn: the head first and not with a jerk, the shoulders after it only when the neck would not do. */
    private void turn(double x, double y, double z) {
        double dx = x - npc.posX, dz = z - npc.posZ, dy = y - (npc.posY + npc.getEyeHeight());
        int k = m.role().temper;
        float most = k == 0 ? 11 : k == 1 ? 18 : 32;
        float yaw = (float) (MathHelper.atan2(dz, dx) * 57.29577951308232) - 90, pitch = (float) -(MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 57.29577951308232);
        float a = MathHelper.wrapDegrees(yaw - npc.rotationYawHead), b = pitch - npc.rotationPitch;
        float head = npc.rotationYawHead + (Math.abs(a) < 1 ? a : MathHelper.clamp(a * 0.3F + Math.signum(a) * 0.6F, -most, most)), nod = npc.rotationPitch + MathHelper.clamp(b * 0.3F, -most * 0.7F, most * 0.7F);
        double r = Math.toRadians(head + 90), q = Math.toRadians(-nod);
        npc.getLookHelper().setLookPosition(npc.posX + Math.cos(r) * Math.cos(q) * 8, npc.posY + npc.getEyeHeight() + Math.sin(q) * 8, npc.posZ + Math.sin(r) * Math.cos(q) * 8, most, most);
        npc.rotationYawHead = head;
        npc.rotationPitch = nod;
        if (m.body != null && !m.body.moving()) {
            float off = MathHelper.wrapDegrees(head - npc.rotationYaw), free = 28;
            if (Math.abs(off) > free) { shoulders = true; } else if (Math.abs(off) < 4) { shoulders = false; }
            if (shoulders) { npc.rotationYaw += MathHelper.clamp(off * 0.25F, -most, most); }
            npc.renderYawOffset = npc.rotationYaw;
        }
    }
    private boolean shoulders;

    /** Turns towards somebody as a hand turns a mouse, not at once and not quite steady. True when he is before the cross. */
    boolean aim(EntityLivingBase t) {
        int skill = m.role().skill;
        double d = Math.max(0.5, npc.getDistance(t)), lead = skill == 1 ? 0 : 1.5;
        if (npc.ticksExisted % 7 == 0) { double w = skill == 1 ? 0.45 : skill == 2 ? 0.2 : 0.07; wx = npc.getRNG().nextGaussian() * w; wy = npc.getRNG().nextGaussian() * w; }
        double x = t.posX + (t.posX - t.prevPosX) * lead + wx - npc.posX, z = t.posZ + (t.posZ - t.prevPosZ) * lead - wx - npc.posZ;
        double y = t.posY + t.height * (d < 2 ? 0.6 : 0.75) + wy * 0.5 - npc.posY - npc.getEyeHeight();
        float yaw = (float) (MathHelper.atan2(z, x) * 57.29577951308232) - 90, pitch = (float) -(MathHelper.atan2(y, Math.sqrt(x * x + z * z)) * 57.29577951308232);
        float off = MathHelper.wrapDegrees(yaw - npc.rotationYaw), most = skill == 1 ? 18 : skill == 2 ? 34 : 60;
        float now = npc.rotationYaw + MathHelper.clamp(off * 0.75F + Math.signum(off) * 2, -Math.min(most, Math.abs(off)), Math.min(most, Math.abs(off)));
        double r = Math.toRadians(now + 90), q = Math.toRadians(-pitch);
        npc.getLookHelper().setLookPosition(npc.posX + Math.cos(r) * Math.cos(q) * 8, npc.posY + npc.getEyeHeight() + Math.sin(q) * 8, npc.posZ + Math.sin(r) * Math.cos(q) * 8, 90, 90);
        npc.rotationYaw = npc.rotationYawHead = now;
        npc.rotationPitch = pitch;
        return Math.abs(MathHelper.wrapDegrees(yaw - now)) < 10 + 40 / d;
    }
    private double wx, wy;

    /** The eyes are needed for something else than the way. */
    boolean busy() { return draw > 0; }

    void look(BlockPos p) { look(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5); }

    /** Shows a stack of the pack in the main hand. */
    void hold(ItemStack s) {
        ItemStack now = npc.getHeldItemMainhand();
        // Something else may have emptied the hand meanwhile; then he would fight on with his fist.
        if (s == shown && !s.isEmpty() && now.getItem() == s.getItem()) { return; }
        shown = s;
        if (ItemStack.areItemsEqualIgnoreDurability(now, s) && now.isEmpty() == s.isEmpty()) { return; }
        ItemStack copy = s.copy();
        if (!copy.isEmpty()) { copy.setCount(1); }
        npc.inventory.weapons.put(0, NpcAPI.Instance().getIItemStack(copy));
    }

    /** The stack that digs this block fastest; one that gets the drop goes before a faster one that does not. */
    ItemStack toolFor(IBlockState state) {
        int i = m.pack.bestSlot(s -> Pack.kind(s) >= 0 && s.getMaxDamage() - s.getItemDamage() > 1, s -> {
            float v = s.getItem().getDestroySpeed(s, state);
            boolean gets = state.getMaterial().isToolNotRequired() || s.canHarvestBlock(state);
            return (gets ? 100 : 0) + v - Pack.tier(s) * (v <= 1 ? 1 : 0.001);
        });
        ItemStack best = i < 0 ? ItemStack.EMPTY : m.pack.getStackInSlot(i);
        return !best.isEmpty() && best.getDestroySpeed(state) <= 1 && state.getMaterial().isToolNotRequired() ? ItemStack.EMPTY : best;
    }

    double distance(BlockPos p) { return eyes().distanceTo(new Vec3d(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5)); }

    /** The block the eyes hit on the way to the middle of p: p itself, one in between, or null when nothing is hit. */
    BlockPos sight(BlockPos p) {
        Vec3d to = new Vec3d(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
        for (int i = -1; i < 6; i++) {
            Vec3d t = i < 0 ? to : to.add(new Vec3d(EnumFacing.getFront(i).getDirectionVec()).scale(0.45));
            RayTraceResult r = npc.world.rayTraceBlocks(eyes(), t, false, true, false);
            if (r == null || r.typeOfHit == RayTraceResult.Type.MISS || r.getBlockPos().equals(p)) { return p; }
        }
        RayTraceResult r = npc.world.rayTraceBlocks(eyes(), to, false, true, false);
        return r == null ? p : r.getBlockPos();
    }

    /** Digs at a block within reach. True when it is gone. */
    boolean dig(BlockPos p) {
        if (!m.role().canDig() && p.getY() < m.feet().getY()) { drop(); return false; }
        World w = npc.world;
        IBlockState state = w.getBlockState(p);
        if (state.getMaterial() == net.minecraft.block.material.Material.AIR || state.getMaterial().isLiquid()) { drop(); return true; }
        look(p);
        if (!p.equals(digging) || npc.ticksExisted - lastDig > 5) { drop(); digging = p; progress = 0; }
        lastDig = npc.ticksExisted;
        ItemStack tool = toolFor(state);
        hold(tool);
        Ghost g = ghost().as(npc, tool);
        // The game itself slows down whoever has his head under water, and once more whoever floats.
        g.onGround = npc.onGround || !npc.isInWater();
        progress += ForgeHooks.blockStrength(state, g, w, p);
        if (npc.ticksExisted % 5 == 0) {
            npc.swingArm(EnumHand.MAIN_HAND);
            SoundType s = state.getBlock().getSoundType(state, w, p, g);
            w.playSound(null, p, s.getHitSound(), SoundCategory.NEUTRAL, (s.getVolume() + 1) / 8, s.getPitch() * 0.5F);
        }
        w.sendBlockBreakProgress(npc.getEntityId(), p, Math.min(9, (int) (progress * 10)));
        if (progress < 1) { return false; }
        drop();
        if (ForgeHooks.onBlockBreakEvent(w, GameType.SURVIVAL, g, p) < 0) { m.ban(p); return true; }
        boolean gets = state.getBlock().canHarvestBlock(w, p, g);
        NonNullList<ItemStack> drops = NonNullList.create();
        if (gets) {
            int fortune = EnchantmentHelper.getEnchantmentLevel(Enchantments.FORTUNE, tool);
            state.getBlock().getDrops(drops, w, p, state, fortune);
            ForgeEventFactory.fireBlockHarvesting(drops, w, p, state, fortune, 1, false, g);
        }
        w.playEvent(2001, p, Block.getStateId(state));
        state.getBlock().onBlockHarvested(w, p, state, g);
        if (state.getBlock().removedByPlayer(state, w, p, g, false)) { state.getBlock().onBlockDestroyedByPlayer(w, p, state); }
        if (!tool.isEmpty()) { tool.onBlockDestroyed(w, state, p, g); m.pack.version++; }
        for (ItemStack s : drops) { m.keep(s); }
        m.rules.gone(p);
        // Lava behind it: the thing is snatched and the hole closed before it flows.
        boolean hot = false;
        for (EnumFacing f : EnumFacing.VALUES) { hot |= w.getBlockState(p.offset(f)).getMaterial() == net.minecraft.block.material.Material.LAVA; }
        if (hot && m.pack.has(Know::filler)) {
            for (EntityItem e : w.getEntitiesWithinAABB(EntityItem.class, new net.minecraft.util.math.AxisAlignedBB(p).grow(0.3))) { if (!e.isDead) { ItemStack got = e.getItem().copy(); e.setDead(); m.keep(got); } }
            if (place(p, Know::filler)) { m.ban(p, 2400); }
        }
        m.dug++;
        m.hunger.work(0.005F);
        return true;
    }

    void drop() {
        if (digging != null) { npc.world.sendBlockBreakProgress(npc.getEntityId(), digging, -1); digging = null; }
        progress = 0;
    }

    /** What stands between is a stopper against lava, or not his to break: from here p is not to be had. */
    boolean walled;

    /** Digs p, or first whatever stands between: true when p is gone. False also while it takes time; the caller watches the clock. */
    boolean digTo(BlockPos p) {
        BlockPos hit = sight(p);
        walled = !hit.equals(p) && m.banned(hit);
        if (walled) { return false; }
        if (!hit.equals(p) && m.rules.mayBreak(hit, npc.world.getBlockState(hit)) && distance(hit) <= REACH) { dig(hit); return false; }
        return dig(p);
    }

    /** Places a block of the pack at p. The neighbour it leans on may be anything solid. */
    boolean place(BlockPos p, Predicate<ItemStack> what) {
        World w = npc.world;
        // On board the blocks of the world are not those he sees.
        if (m.deck != null && m.deck.aboard()) { return false; }
        IBlockState at = w.getBlockState(p);
        if (!at.getBlock().isReplaceable(w, p) || !(m.pack.find(what).getItem() instanceof ItemBlock)) { return false; }
        ItemStack stack = m.pack.find(what);
        look(p);
        hold(stack);
        EnumFacing lean = EnumFacing.UP;
        for (EnumFacing f : EnumFacing.values()) { if (!w.getBlockState(p.offset(f)).getBlock().isReplaceable(w, p.offset(f))) { lean = f.getOpposite(); break; } }
        Ghost g = ghost().as(npc, stack);
        int had = stack.getCount();
        // Straight at the place itself: replaceable, so the item puts the block exactly there.
        net.minecraft.util.EnumActionResult r = ForgeHooks.onPlaceItemIntoWorld(stack, g, w, p, lean, 0.5F, 0.5F, 0.5F, EnumHand.MAIN_HAND);
        g.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        boolean done = r == net.minecraft.util.EnumActionResult.SUCCESS;
        if (!done && w.getBlockState(p).getBlock().isReplaceable(w, p)) {
            // The leaning rules of the item (torches at odd walls) said no: the plain block will do.
            Block b = ((ItemBlock) stack.getItem()).getBlock();
            if (w.checkNoEntityCollision(new net.minecraft.util.math.AxisAlignedBB(p)) && b.canPlaceBlockAt(w, p)) {
                done = w.setBlockState(p, b.getStateFromMeta(stack.getMetadata()), 3);
                if (done) { stack.shrink(1); }
            }
        }
        if (done) {
            if (stack.getCount() == had) { stack.shrink(1); }
            clean();
            m.pack.version++;
            npc.swingArm(EnumHand.MAIN_HAND);
            SoundType s = w.getBlockState(p).getBlock().getSoundType(w.getBlockState(p), w, p, g);
            w.playSound(null, p, s.getPlaceSound(), SoundCategory.BLOCKS, (s.getVolume() + 1) / 2, s.getPitch() * 0.8F);
            m.rules.placed(p);
        }
        return done;
    }

    /** Uses an item on a block, like a right click: flint on obsidian, an eye in a frame. */
    boolean use(BlockPos p, EnumFacing side, Predicate<ItemStack> what) {
        ItemStack stack = m.pack.find(what);
        if (stack.isEmpty()) { return false; }
        look(p);
        hold(stack);
        npc.swingArm(EnumHand.MAIN_HAND);
        net.minecraft.util.EnumActionResult r = stack.onItemUse(ghost().as(npc, stack), npc.world, p, EnumHand.MAIN_HAND, side, 0.5F, 0.5F, 0.5F);
        clean();
        m.pack.version++;
        return r == net.minecraft.util.EnumActionResult.SUCCESS;
    }

    /**
     * Uses what lies in this slot as a player's right click would, on a block, on somebody, or into the air towards a place; -1 = the bare hand. What comes of it
     * goes into the pack. True when something happened.
     */
    boolean apply(int slot, BlockPos p, Entity to) {
        ItemStack stack = slot < 0 ? ItemStack.EMPTY : m.pack.getStackInSlot(slot);
        World w = npc.world;
        ItemStack before = stack.copy();
        hold(stack);
        npc.swingArm(EnumHand.MAIN_HAND);
        Ghost g = ghost().as(npc, stack);
        double x = to != null ? to.posX : p.getX() + 0.5, y = to != null ? to.posY + to.height * 0.6 : p.getY() + 0.5, z = to != null ? to.posZ : p.getZ() + 0.5;
        double dx = x - npc.posX, dz = z - npc.posZ, dy = y - npc.posY - npc.getEyeHeight(), flat = Math.sqrt(dx * dx + dz * dz);
        // What is thrown falls on its way.
        g.rotationYaw = g.rotationYawHead = (float) (MathHelper.atan2(dz, dx) * 57.29577951308232) - 90;
        g.rotationPitch = (float) -(MathHelper.atan2(dy + (to != null ? flat * flat * 0.006 : 0), flat) * 57.29577951308232);
        boolean done = false;
        try {
            if (to != null) { done = flat < 5 && g.interactOn(to, EnumHand.MAIN_HAND) == net.minecraft.util.EnumActionResult.SUCCESS; }
            else {
                IBlockState s = w.getBlockState(p);
                EnumFacing side = w.isAirBlock(p.up()) ? EnumFacing.UP : EnumFacing.getFacingFromVector((float) -dx, 0, (float) -dz);
                boolean special = !stack.isEmpty() && stack.getItem().onItemUseFirst(g, w, p, side, 0.5F, 0.5F, 0.5F, EnumHand.MAIN_HAND) == net.minecraft.util.EnumActionResult.SUCCESS;
                done = special || s.getBlock().onBlockActivated(w, p, s, g, EnumHand.MAIN_HAND, side, 0.5F, 0.5F, 0.5F);
                if (!done && !stack.isEmpty()) { done = stack.onItemUse(g, w, p, EnumHand.MAIN_HAND, side, 0.5F, 0.5F, 0.5F) == net.minecraft.util.EnumActionResult.SUCCESS; }
            }
            if (!done && !stack.isEmpty()) {
                net.minecraft.util.ActionResult<ItemStack> r = stack.useItemRightClick(w, g, EnumHand.MAIN_HAND);
                done = r.getType() == net.minecraft.util.EnumActionResult.SUCCESS;
                if (g.getHeldItemMainhand() == stack) { g.setHeldItem(EnumHand.MAIN_HAND, r.getResult()); }
            }
        } catch (RuntimeException odd) { noppes.npcs.LogWriter.info("RWSMART " + npc.getName() + " cannot use " + before + ": " + odd); }
        g.resetActiveHand();
        if (g.openContainer != g.inventoryContainer) { g.closeContainer(); }
        if (slot >= 0) { m.pack.setStackInSlot(slot, g.getHeldItemMainhand()); } else if (!g.getHeldItemMainhand().isEmpty()) { m.keep(g.getHeldItemMainhand().copy()); }
        g.inventory.setInventorySlotContents(0, ItemStack.EMPTY);
        for (int i = 1; i < g.inventory.getSizeInventory(); i++) { ItemStack got = g.inventory.removeStackFromSlot(i); if (!got.isEmpty()) { m.keep(got); } }
        clean();
        if (!done && !before.isEmpty() && !ItemStack.areItemStacksEqual(before, slot < 0 ? ItemStack.EMPTY : m.pack.getStackInSlot(slot))) { done = true; }
        m.pack.version++;
        hold(ItemStack.EMPTY);
        return done;
    }

    /** Empties a bucket at p. */
    boolean pour(BlockPos p, Item full) {
        if (!m.pack.has(s -> s.getItem() == full)) { return false; }
        look(p);
        boolean ok = ((net.minecraft.item.ItemBucket) full).tryPlaceContainedLiquid(null, npc.world, p);
        if (ok) { m.pack.takeOne(s -> s.getItem() == full); m.pack.add(new ItemStack(Items.BUCKET)); npc.swingArm(EnumHand.MAIN_HAND); }
        return ok;
    }

    /** Fills an empty bucket from a source at p. */
    boolean scoop(BlockPos p) {
        IBlockState s = npc.world.getBlockState(p);
        Item full = s.getBlock() == Blocks.WATER ? Items.WATER_BUCKET : s.getBlock() == Blocks.LAVA ? Items.LAVA_BUCKET : null;
        if (full == null || s.getValue(net.minecraft.block.BlockLiquid.LEVEL) != 0 || !m.pack.has(b -> b.getItem() == Items.BUCKET)) { return false; }
        look(p);
        npc.world.setBlockState(p, Blocks.AIR.getDefaultState(), 11);
        npc.world.playSound(null, p, full == Items.WATER_BUCKET ? SoundEvents.ITEM_BUCKET_FILL : SoundEvents.ITEM_BUCKET_FILL_LAVA, SoundCategory.NEUTRAL, 1, 1);
        m.pack.takeOne(b -> b.getItem() == Items.BUCKET);
        m.keep(new ItemStack(full));
        npc.swingArm(EnumHand.MAIN_HAND);
        return true;
    }

    /** Drops slots whose stack ran out. */
    void clean() { for (int i = 0; i < m.pack.getSlots(); i++) { if (m.pack.getStackInSlot(i).isEmpty()) { m.pack.setStackInSlot(i, ItemStack.EMPTY); } } }

    // ---- fighting

    /** A beast killed by him counts as killed by a player: only then does the game give blaze rods and experience. */
    private void credit(EntityLivingBase e) {
        if (!(e instanceof net.minecraft.entity.EntityLiving) || e instanceof EntityNPCInterface) { return; }
        net.minecraftforge.fml.common.ObfuscationReflectionHelper.setPrivateValue(EntityLivingBase.class, e, ghost(), "attackingPlayer", "field_70717_bb");
        net.minecraftforge.fml.common.ObfuscationReflectionHelper.setPrivateValue(EntityLivingBase.class, e, 100, "recentlyHit", "field_70718_bc");
    }

    /** One blow with the best weapon, if the arm is ready and the target within a player's reach. */
    boolean strike(Entity target) {
        EntityLivingBase alive = target instanceof EntityLivingBase ? (EntityLivingBase) target : null;
        boolean shut = alive != null && alive.isActiveItemStackBlocking();
        int axe = shut ? m.pack.bestSlot(s -> s.getItem() instanceof net.minecraft.item.ItemAxe, Pack::damage) : -1;
        int slot = axe >= 0 ? axe : m.pack.weapon();
        ItemStack weapon = slot < 0 ? ItemStack.EMPTY : m.pack.getStackInSlot(slot);
        hold(weapon);
        if (npc.ticksExisted < nextBlow || gap(target) > 3.0) { return false; }
        nextBlow = npc.ticksExisted + Pack.cooldown(weapon);
        npc.resetActiveHand();
        npc.swingArm(EnumHand.MAIN_HAND);
        noppes.npcs.rework.battle.Battles.smartSwing(npc, weapon, m.role().soul, false);
        float dmg = (float) (Pack.damage(weapon) + m.role().might);
        if (alive != null) { dmg += EnchantmentHelper.getModifierForCreature(weapon, alive.getCreatureAttribute()); }
        boolean crit = m.saddle.gallops() || !npc.onGround && npc.motionY < 0 && !npc.isInWater() && !npc.isOnLadder() && !npc.isRiding() && !npc.isSprinting();
        if (crit) { dmg *= 1.5F; }
        if (alive != null) { credit(alive); }
        boolean hit = target.attackEntityFrom(source(target, weapon), dmg);
        World w = npc.world;
        // An axe beats a raised shield down, as from a player.
        if (axe >= 0 && alive instanceof net.minecraft.entity.player.EntityPlayer) { ((net.minecraft.entity.player.EntityPlayer) alive).disableShield(npc.isSprinting()); }
        if (hit) {
            if (alive != null) {
                int fire = EnchantmentHelper.getFireAspectModifier(npc);
                if (fire > 0) { alive.setFire(fire * 4); }
                if (npc.isSprinting()) { alive.knockBack(npc, 0.4F, npc.posX - target.posX, npc.posZ - target.posZ); npc.setSprinting(false); }
            }
            if (crit) { world().getEntityTracker().sendToTrackingAndSelf(target, new net.minecraft.network.play.server.SPacketAnimation(target, 4)); }
            w.playSound(null, npc.posX, npc.posY, npc.posZ, crit ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.PLAYERS, 1, 1);
            if (!weapon.isEmpty() && weapon.isItemStackDamageable()) { String what = weapon.getDisplayName(); weapon.damageItem(Pack.kind(weapon) == 3 ? 1 : 2, npc); if (weapon.isEmpty()) { m.broke(what); } clean(); m.pack.version++; }
        } else {
            w.playSound(null, npc.posX, npc.posY, npc.posZ, SoundEvents.ENTITY_PLAYER_ATTACK_NODAMAGE, SoundCategory.PLAYERS, 1, 1);
        }
        m.hunger.work(0.1F);
        return hit;
    }

    /** The dragon and its crystals only care about players. */
    DamageSource source(Entity target, ItemStack held) {
        if (target instanceof MultiPartEntityPart || target instanceof IEntityMultiPart || target instanceof net.minecraft.entity.item.EntityEnderCrystal) {
            return DamageSource.causePlayerDamage(ghost().as(npc, held));
        }
        return new NpcDamageSource("mob", npc);
    }

    /** From the eyes to the nearest point of the target's box. */
    double gap(Entity t) {
        Vec3d e = eyes();
        net.minecraft.util.math.AxisAlignedBB b = t.getEntityBoundingBox();
        double x = MathHelper.clamp(e.x, b.minX, b.maxX) - e.x, y = MathHelper.clamp(e.y, b.minY, b.maxY) - e.y, z = MathHelper.clamp(e.z, b.minZ, b.maxZ) - e.z;
        return Math.sqrt(x * x + y * y + z * z);
    }

    boolean sees(Entity t) {
        return npc.world.rayTraceBlocks(eyes(), new Vec3d(t.posX, t.posY + t.height * 0.8, t.posZ), false, true, false) == null
                || npc.world.rayTraceBlocks(eyes(), new Vec3d(t.posX, t.posY + t.height * 0.3, t.posZ), false, true, false) == null;
    }

    // ---- over the rim: a bow half drawn, so that the arrow comes down on what cannot be seen from below

    private double[] lob;
    private int lobbed;

    /** {elevation, speed} of the quickest free arc to a point, or null. */
    private double[] arc(net.minecraft.util.math.Vec3d to) {
        net.minecraft.util.math.Vec3d from = new net.minecraft.util.math.Vec3d(npc.posX, npc.posY + npc.getEyeHeight() - 0.1, npc.posZ);
        double dx = to.x - from.x, dz = to.z - from.z, flat = Math.sqrt(dx * dx + dz * dz), up = to.y - from.y;
        double[] best = null;
        int quick = 999, tries = 0;
        for (double v = 3; v > 1.3; v -= 0.15) {
            double was = 0;
            for (double e = Math.atan2(up, flat); e < 1.5; e += 0.02) {
                double miss = height(flat, e, v) - up;
                // Falling on it from above: past the top of the range the height at that distance goes down again.
                if (e > 0.6 && was > 0 && miss <= 0 || was < 0 && miss >= 0) {
                    double lo = e - 0.02, hi = e;
                    for (int i = 0; i < 8; i++) { double c = (lo + hi) / 2; if (height(flat, c, v) - up > 0 == was > 0) { lo = c; } else { hi = c; } }
                    int t = time(flat, lo, v);
                    if (t < quick && tries++ < 14 && open(from, dx / flat, dz / flat, flat, lo, v)) { quick = t; best = new double[] {lo, v}; }
                }
                was = miss;
            }
        }
        return best;
    }
    private static double height(double flat, double e, double v) { double x = 0, y = 0, mx = Math.cos(e) * v, my = Math.sin(e) * v; for (int i = 0; i < 160; i++) { if (x + mx >= flat) { return y + my * (flat - x) / mx; } x += mx; y += my; mx *= 0.99; my = my * 0.99 - 0.05; } return -1000; }
    private static int time(double flat, double e, double v) { double x = 0, mx = Math.cos(e) * v; int i = 0; for (; i < 160 && x < flat; i++) { x += mx; mx *= 0.99; } return i; }
    private boolean open(net.minecraft.util.math.Vec3d from, double ux, double uz, double flat, double e, double v) {
        double x = 0, y = 0, mx = Math.cos(e) * v, my = Math.sin(e) * v;
        net.minecraft.util.math.Vec3d a = from;
        for (int i = 0; i < 160 && x < flat - 1; i++) {
            double k = Math.min(1, (flat - 0.8 - x) / mx);
            x += mx * k; y += my * k; mx *= 0.99; my = my * 0.99 - 0.05;
            net.minecraft.util.math.Vec3d b = new net.minecraft.util.math.Vec3d(from.x + ux * x, from.y + y, from.z + uz * x);
            if (npc.world.rayTraceBlocks(a, b, false, true, false) != null) { return false; }
            a = b;
            if (k < 1) { break; }
        }
        return true;
    }

    /** One tick of such a shot: 1 when the arrow is off, 0 while he draws, -1 when there is no way for an arrow from here. */
    int lob(Entity t) {
        ItemStack bow = m.pack.find(s -> s.getItem() instanceof ItemBow);
        if (bow.isEmpty() || m.pack.arrows() == 0) { draw = 0; return -1; }
        if (draw == 0 || lob == null || lobbed != t.getEntityId()) {
            lob = arc(new net.minecraft.util.math.Vec3d(t.posX, t.posY + t.height * 0.5, t.posZ));
            lobbed = t.getEntityId();
            if (lob == null) { draw = 0; return -1; }
            draw = 0;
            npc.setActiveHand(EnumHand.MAIN_HAND);
        }
        hold(bow);
        double dx = t.posX - npc.posX, dz = t.posZ - npc.posZ, l = Math.max(0.1, Math.sqrt(dx * dx + dz * dz)), c = Math.cos(lob[0]), s = Math.sin(lob[0]);
        look(npc.posX + dx / l * c * 10, npc.posY + npc.getEyeHeight() + s * 10, npc.posZ + dz / l * c * 10);
        if (++draw < 2 + Math.ceil(20 * (Math.sqrt(1 + lob[1]) - 1))) { return 0; }
        loose(t, bow, dx / l * c, s, dz / l * c, (float) lob[1]);
        return 1;
    }

    /** An arrow that never turns on the one who shot it, whoever stands in as the shooter. */
    private static final class Arrow extends EntityTippedArrow {
        private final EntityLivingBase by;
        Arrow(EntityLivingBase by) { super(by.world, by); this.by = by; }
        @Override protected Entity findEntityOnPath(net.minecraft.util.math.Vec3d from, net.minecraft.util.math.Vec3d to) { Entity e = super.findEntityOnPath(from, to); return e == by ? null : e; }
    }

    /** Draws the bow at a target and lets go after a full draw. True when an arrow has just left. */
    boolean shoot(Entity t) {
        ItemStack bow = m.pack.find(s -> s.getItem() instanceof ItemBow);
        if (bow.isEmpty() || m.pack.arrows() == 0) { draw = 0; return false; }
        hold(bow);
        double d = Math.sqrt(npc.getDistanceSq(t));
        double fly = d / 2.7;
        // Leads the target by the time of flight.
        double tx = t.posX + (t.posX - t.prevPosX) * fly, tz = t.posZ + (t.posZ - t.prevPosZ) * fly;
        double ty = t.posY + t.height * 0.6 + (t.onGround ? 0 : (t.posY - t.prevPosY) * fly);
        double[] aim = aim(tx - npc.posX, ty - (npc.posY + npc.getEyeHeight() - 0.1), tz - npc.posZ);
        look(npc.posX + aim[0] * 10, npc.posY + npc.getEyeHeight() + aim[1] * 10, npc.posZ + aim[2] * 10);
        if (draw == 0) { npc.setActiveHand(EnumHand.MAIN_HAND); }
        if (++draw < 22) { return false; }
        loose(t, bow, aim[0], aim[1], aim[2], 3.0F);
        return true;
    }

    private void loose(Entity t, ItemStack bow, double x, double y, double z, float speed) {
        draw = 0;
        npc.resetActiveHand();
        EntityArrow a = new Arrow(npc);
        if (!(t instanceof EntityLivingBase) || t instanceof IEntityMultiPart) { a.shootingEntity = ghost().as(npc, bow); }
        a.shoot(x, y, z, speed, 1.0F);
        a.setIsCritical(speed > 2.9F);
        a.pickupStatus = EntityArrow.PickupStatus.ALLOWED;
        int power = EnchantmentHelper.getEnchantmentLevel(Enchantments.POWER, bow);
        if (power > 0) { a.setDamage(a.getDamage() + power * 0.5 + 0.5); }
        npc.world.spawnEntity(a);
        noppes.npcs.rework.battle.Battles.smartSwing(npc, bow, m.role().soul, true);
        npc.world.playSound(null, npc.posX, npc.posY, npc.posZ, SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 1, 1.2F);
        if (EnchantmentHelper.getEnchantmentLevel(Enchantments.INFINITY, bow) == 0) { m.pack.takeOne(Know::arrow); }
        bow.damageItem(1, npc);
        clean();
        m.pack.version++;
        if (t instanceof EntityLivingBase) { credit((EntityLivingBase) t); }
    }

    /** Direction for an arrow at speed 3 that falls 0.05 a tick with 1 % drag, so that it comes down at the point. */
    static double[] aim(double x, double y, double z) {
        double flat = Math.sqrt(x * x + z * z), best = Double.MAX_VALUE, angle = Math.atan2(y, flat);
        for (double a = Math.atan2(y, flat); a < 1.45; a += 0.004) {
            double vx = 3 * Math.cos(a), vy = 3 * Math.sin(a), px = 0, py = 0, near = Double.MAX_VALUE;
            for (int i = 0; i < 120 && px < flat + 3; i++) {
                double qx = px + vx, qy = py + vy;
                if (qx >= flat) { near = Math.abs(py + (qy - py) * (flat - px) / Math.max(1e-6, vx) - y); break; }
                px = qx; py = qy; vx *= 0.99; vy = vy * 0.99 - 0.05;
            }
            if (near < best) { best = near; angle = a; }
            else if (best < 0.4) { break; }
        }
        double c = Math.cos(angle), k = flat < 1e-6 ? 0 : 1 / flat;
        return new double[] {x * k * c, Math.sin(angle), z * k * c};
    }

    /** Raises or lowers the shield. */
    void guard(boolean up) {
        boolean has = m.shield();
        if (up && has) {
            if (!npc.isHandActive()) { npc.setActiveHand(EnumHand.OFF_HAND); }
        } else if (npc.isHandActive() && draw == 0) { npc.resetActiveHand(); }
    }

    /** Throws a stack to somebody who stands near, or at a place. */
    void toss(ItemStack s, Entity to) {
        if (s.isEmpty()) { return; }
        look(to.posX, to.posY + 1, to.posZ);
        EntityItem e = new EntityItem(npc.world, npc.posX, npc.posY + npc.getEyeHeight() - 0.3, npc.posZ, s);
        double x = to.posX - npc.posX, z = to.posZ - npc.posZ, d = Math.max(0.5, Math.sqrt(x * x + z * z));
        e.motionX = x / d * 0.3; e.motionY = 0.2; e.motionZ = z / d * 0.3;
        // Into the hands of a player, who else would have to look for it in the grass or down a hole.
        if (to instanceof net.minecraft.entity.player.EntityPlayer && d < 5) { e.setPosition(to.posX, to.posY + 0.6, to.posZ); e.motionX = e.motionZ = 0; }
        e.setPickupDelay(10);
        npc.world.spawnEntity(e);
        m.gave(e);
        npc.swingArm(EnumHand.MAIN_HAND);
    }
}
