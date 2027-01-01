package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.block.BlockChest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.slave.Foreman;

/** One civilian crossing at a time. Cargo travels in each carrier's saved entity data. */
public final class Freight {
    private enum Step { IDLE, LAND, LOAD, BOARD, SAIL, UNLOAD }
    private static final String BAG = "RwPorterCargo", HOME = "RwPorterHome";
    private final Puppet p;
    private final EntityNPCInterface me;
    private final List<EntityNPCInterface> party = new ArrayList<>();
    private Step step = Step.IDLE;
    private Foreman crew;
    private UUID ship, owner;
    private Consumer<String> tell;
    private BlockPos goal, drop;
    private final List<BlockPos> sources = new ArrayList<>();
    private String item;
    private int remaining, age, loaded, delivered;
    private boolean deliver, together;
    /** So long he waits for those who do not come (ticks); then he says so and, when loading, goes on without them. */
    static final int PATIENCE = 400;
    private boolean noted;

    Freight(Puppet p) { this.p = p; me = p.npc(); }
    private Ferry ferry() { return p.m.team.ferry; }
    private Object hull() { return ship == null ? null : Ships.ship(me.world, ship); }
    private Vessel vessel() { Object h = hull(); return h == null ? null : ferry().vessel(h); }
    private static void need(boolean ok, String why) { if (!ok) { throw new IllegalStateException(why); } }

    private static final String CARRIER = "RwPorterId";
    public static void spill(EntityNPCInterface n) {
        if (!n.getEntityData().hasKey(BAG) || n.world.isRemote) { return; }
        ItemStackHandler b = bag(n);
        n.getEntityData().removeTag(BAG);
        for (int i = 0; i < b.getSlots(); i++) {
            ItemStack stack = b.getStackInSlot(i);
            if (!stack.isEmpty()) { n.entityDropItem(stack, 0.5f); }
        }
    }

    private static ItemStackHandler bag(EntityNPCInterface n) {
        ItemStackHandler b = new ItemStackHandler(9);
        if (n.getUniqueID().toString().equals(n.getEntityData().getString(CARRIER)) && n.getEntityData().hasKey(BAG)) { b.deserializeNBT(n.getEntityData().getCompoundTag(BAG)); }
        return b;
    }
    private static int cargo(EntityNPCInterface n) {
        if (!n.getEntityData().hasKey(BAG)) { return 0; }
        ItemStackHandler b = bag(n);
        int k = 0;
        for (int i = 0; i < b.getSlots(); i++) { k += b.getStackInSlot(i).getCount(); }
        return k;
    }
    private int total() { int k = 0; for (EntityNPCInterface n : party) { k += cargo(n); } return k; }

    /** Only standard chest inventories and our bags are sources. Never consume a rejected remainder. */
    static int transfer(IItemHandler from, IItemHandler into, String item, int limit) {
        int moved = 0;
        for (int i = 0; i < from.getSlots() && moved < limit; i++) {
            ItemStack s = from.extractItem(i, limit - moved, true);
            if (s.isEmpty() || !fits(s, item)) { continue; }
            int fit = s.getCount() - ItemHandlerHelper.insertItemStacked(into, s.copy(), true).getCount();
            if (fit == 0) { continue; }
            ItemStack taken = from.extractItem(i, fit, false);
            int k = taken.getCount();
            ItemStack rest = ItemHandlerHelper.insertItemStacked(into, taken, false);
            moved += k - rest.getCount();
            if (!rest.isEmpty()) { from.insertItem(i, rest, false); }
        }
        return moved;
    }

    private static boolean fits(ItemStack s, String item) {
        return "all".equals(item) || "food".equals(item) && Know.edible(s) || item.equals(Know.name(s)) || item.equals(String.valueOf(s.getItem().getRegistryName()));
    }
    static boolean holds(IItemHandler from, String item) {
        for (int i = 0; i < from.getSlots(); i++) { ItemStack s = from.getStackInSlot(i); if (!s.isEmpty() && fits(s, item)) { return true; } }
        return false;
    }
    /** The names of a list that nobody bears; whoever is named comes first in the list of porters. */
    static List<String> named(String names, List<String> there, List<Integer> chosen) {
        List<String> lost = new ArrayList<>();
        for (String raw : names.split(",| and | in ")) {
            String name = raw.trim();
            if (name.isEmpty()) { continue; }
            int at = -1;
            for (int i = 0; i < there.size() && at < 0; i++) { if (there.get(i).equalsIgnoreCase(name) && !chosen.contains(i)) { at = i; } }
            if (at < 0) { lost.add(name); } else { chosen.add(at); }
        }
        return lost;
    }
    /** Says once in every stage that something is stuck, at once and not only when it has failed. */
    private void note(String what) { if (!noted) { noted = true; tell.accept("Still at " + step + ", but stuck: " + what + ". Tell your lord honestly in one short sentence."); } }
    private static String names(List<EntityNPCInterface> l) { StringBuilder b = new StringBuilder(); for (EntityNPCInterface n : l) { b.append(b.length() > 0 ? ", " : "").append(n.getName()).append(" at ").append((int) n.posX).append(' ').append((int) n.posY).append(' ').append((int) n.posZ); } return b.toString(); }

    private IItemHandler chest(BlockPos pos) {
        World w = me.world;
        need(w.isBlockLoaded(pos) && w.getBlockState(pos).getBlock() instanceof BlockChest, "no loaded chest at " + pos);
        IInventory inv = ((BlockChest) w.getBlockState(pos).getBlock()).getContainer(w, pos, false);
        need(inv != null && (!(inv instanceof net.minecraft.world.ILockableContainer)
            || !((net.minecraft.world.ILockableContainer) inv).isLocked()), "chest blocked or locked at " + pos);
        return new InvWrapper(inv);
    }

    public String order(String action, Foreman f, EntityPlayer lord, int hands, BlockPos near, BlockPos to,
                        List<BlockPos> boxes, BlockPos deposit, String filter, int limit, boolean together, String who, Consumer<String> done) {
        if ("report".equals(action)) {
            StringBuilder b = new StringBuilder(step + ", " + ferry().report());
            b.append(" cargo on ").append(me.getName()).append(" ").append(cargo(me));
            for (EntityNPCInterface n : f.porters(me)) { b.append(", ").append(n.getName()).append(" ").append(cargo(n)); }
            return b.toString();
        }
        if ("stop".equals(action)) { finish("stopped", false); return "Orders stopped. Cargo stays with carriers."; }
        need(step == Step.IDLE, "already working: " + step);
        need(lord != null && lord.getUniqueID().equals(p.lord()) && lord.world == me.world, "the owner must be here in this world");
        need(action.matches("board|sail|fetch|deliver|ashore"), "unknown freight order");
        owner = p.lord();
        crew = f;
        tell = done;
        loaded = delivered = 0;
        drop = deposit;
        item = filter;
        remaining = limit;
        sources.clear();
        sources.addAll(boxes);
        this.together = together && action.equals("sail");
        deliver = action.equals("fetch") || action.equals("deliver");
        goal = to;
        if (action.equals("fetch")) {
            need(!boxes.isEmpty(), "which chests?");
            if (goal == null && me.getEntityData().hasKey(HOME)) { goal = BlockPos.fromLong(me.getEntityData().getLong(HOME)); }
            need(goal != null, "where is the return harbour?");
        }
        if (action.equals("sail")) { need(goal != null, "which destination?"); }
        party.clear();
        List<EntityNPCInterface> available = f.porters(me);
        List<EntityNPCInterface> aboard = ferry().men(null);
        for (EntityNPCInterface n : available) {
            if (aboard.contains(n) || cargo(n) > 0) { party.add(n); }
        }
        List<String> there = new ArrayList<>();
        for (EntityNPCInterface n : available) { there.add(n.getName()); }
        List<Integer> chosen = new ArrayList<>();
        List<String> lost = named(who, there, chosen);
        need(lost.isEmpty(), "no porter of your crew named " + lost + " within reach; there are " + there);
        for (int i : chosen) {
            EntityNPCInterface n = available.get(i);
            if (party.contains(n)) { continue; }
            need(!n.isRiding(), n.getName() + " sits elsewhere");
            party.add(n);
        }
        if (hands < 0 || !chosen.isEmpty()) { hands = Math.max(hands, party.size()); }
        need(hands >= party.size() && hands <= 32, "keep all loaded or embarked porters together");
        for (EntityNPCInterface n : available) {
            if (party.size() >= hands) { break; }
            if (!n.isRiding() && !party.contains(n)) { party.add(n); }
        }
        need(party.size() == hands, "only " + party.size() + " available porters nearby");
        party.add(me);
        Object h = null;
        if (!action.equals("deliver") || aboard.contains(me)) {
            if (aboard.contains(me)) {
                for (Vessel v : ferry().ships) { if (v.in.contains(me.getUniqueID())) { h = v.ship; } }
            } else if (near != null) { h = Ferry.meant(me.world, null, near); }
            else {
                h = Ships.under(me);
                if (h == null && lord.getDistanceSq(me) < 160 * 160) { h = Ships.under(lord); }
                if (h == null) {
                    List<Object> ships = Ferry.lying(me.world, me.getPositionVector());
                    need(ships.size() == 1, "specify ship coordinates, " + ships.size() + " ships nearby");
                    h = ships.get(0);
                }
            }
            need(h != null && Fleet.gap(h, me.getPositionVector()) <= 160, "no such ship nearby");
            ship = Ships.id(h);
            checkShip();
        } else { ship = null; }
        if (action.equals("board") || action.equals("sail")) {
            if (!aboard.contains(me)) { me.getEntityData().setLong(HOME, new BlockPos(me).toLong()); }
        }
        if (action.equals("board")) { goal = null; }
        if (action.equals("ashore")) { drop = to; }
        p.dropWork();
        p.stay(new BlockPos(me));
        try {
            if (deliver || action.equals("ashore")) {
                if (aboard.contains(me)) { land(sources.isEmpty() ? drop : sources.get(0)); }
                else { need(deliver, "already ashore"); next(sources.isEmpty() ? Step.UNLOAD : Step.LOAD); }
            } else { board(); }
        } catch (RuntimeException e) { finish("", false); throw e; }
        return step + " started with " + hands + " porters. Wait for the result.";
    }

    private void checkShip() {
        need(hull() != null && Ships.sound(hull()) && Ships.helm(hull()) != null, "ship or helm missing");
        String side = Ships.captain(ship);
        need(side.isEmpty() || side.equals("ALLY"), "not an allied ship");
    }
    private void next(Step s) { step = s; age = 0; noted = false; }
    private void board() {
        checkShip();
        Vessel v = vessel();
        if (v == null || !allIn(v)) {
            ferry().board(me.world, hull(), party, null);
            ferry().freight(vessel(), party);
        }
        next(Step.BOARD);
    }
    private boolean allIn(Vessel v) {
        for (EntityNPCInterface n : party) { if (!v.in.contains(n.getUniqueID()) || !v.aboard(n)) { return false; } }
        return true;
    }
    private void land(BlockPos to) {
        ferry().ashore(hull(), party, to, null);
        next(Step.LAND);
    }
    private boolean atPost;
    private void releasePost() {
        if (atPost && ship.equals(Ships.stationed(me))) {
            me.dismountRidingEntity();
            Vessel v = vessel();
            if (v != null && v.ship != null) { v.back(me); }
        }
        atPost = false;
    }
    private void finish(String reason, boolean notify) {
        releasePost();
        if (step == Step.BOARD && vessel() != null) { ferry().cancelBoarding(vessel()); }
        if (step == Step.SAIL && ferry().sailing != null && ferry().sailing.id.equals(ship)) { ferry().relinquish(ferry().sailing); }
        if (step == Step.LOAD || step == Step.UNLOAD || step == Step.BOARD || step == Step.SAIL) { p.stay(new BlockPos(me)); }
        next(Step.IDLE);
        for (EntityNPCInterface n : party) { if (n != me) { crew.carry(me, n, null, true); } }
        if (notify) { tell.accept(reason + ". Loaded " + loaded + ", delivered " + delivered + ", still carried " + total()); }
        party.clear();
    }

    void tick() {
        if (step == Step.IDLE) { return; }
        try {
            need(owner.equals(p.lord()) && "harry".equals(p.soul()), "authority changed");
            need((age += 5) <= (step == Step.SAIL ? 72000 : 3000), "timed out at " + step);
            Vessel v = vessel();
            BlockPos at = null;
            EntityPlayer player = me.world.getPlayerEntityByUUID(owner);
            if (step == Step.LOAD) { at = sources.get(0); }
            if (step == Step.UNLOAD) {
                need(drop != null || player != null, "owner away, cargo retained");
                at = drop != null ? drop : new BlockPos(player);
            }
            if (step == Step.BOARD && v != null) { at = v.quay; }
            if (step == Step.UNLOAD && drop == null && me.getDistanceSq(player) > 160 * 160) {
                throw new IllegalStateException("owner is not at this harbour, specify a deposit chest");
            }
            for (EntityNPCInterface n : party) {
                need(n.isEntityAlive() && !n.isKilled() && n.world == me.world, "carrier missing");
                if (n != me) { need(crew.carry(me, n, at, false), "porter unavailable"); }
            }
            if (step == Step.LAND) {
                if (v != null && ferry().transferring(v)) { return; }
                need(ferry().aboard(party) == 0, "could not get everyone ashore");
                if (!deliver) { finish("Ashore", true); }
                else { next(sources.isEmpty() ? Step.UNLOAD : Step.LOAD); }
            } else if (step == Step.BOARD) {
                need(v != null, "ship gone");
                if (ferry().transferring(v)) {
                    if (age > PATIENCE) {
                        List<EntityNPCInterface> out = new ArrayList<>();
                        for (EntityNPCInterface n : party) { if (!v.aboard(n)) { out.add(n); } }
                        if (!out.isEmpty()) { note("not yet aboard: " + names(out)); }
                    }
                    return;
                }
                need(allIn(v), "not everyone aboard, staying put");
                if (goal == null) { finish("All aboard", true); return; }
                checkShip();
                if (together && (player == null || !v.aboard(player))) { return; }
                need(ferry().sailing == null, "helm busy");
                for (Team team : Teams.all()) {
                    need(team.ferry.sailing == null || !team.ferry.sailing.id.equals(ship), "another pilot is steering");
                    for (Vessel war : team.war.fleet.ships) { need(!war.id.equals(ship), "ship in military service"); }
                }
                next(Step.SAIL);
                ferry().sailing = v;
                // Keep the pilot on his reserved deck block through turns, like a Davinci captain.
                p.m.body.halt();
                if (!me.isRiding()) {
                    v.post(me);
                    atPost = ship.equals(Ships.stationed(me));
                }
                v.course(goal);
            } else if (step == Step.SAIL) {
                checkShip();
                need(v != null && ferry().sailing == v && allIn(v), "lost helm or passenger");
                need(!together || player != null && v.aboard(player), "owner left the ship");
                if (v.stage != Vessel.Stage.WAIT) { return; }
                releasePost();
                ferry().relinquish(v);
                need(Fleet.gap(hull(), new net.minecraft.util.math.Vec3d(goal)) < 128, "could not reach requested coast");
                if (deliver) { land(drop == null ? goal : drop); }
                else { finish("Reached coast near " + new BlockPos(v.at()), true); }
            } else {
                if (p.fights()) { return; }
                if (me.getDistanceSq(at) > 16 && (!at.equals(p.post()) || age % 200 == 5)) { p.walk(at, "prenašam tovor", ok -> {}); }
                boolean loading = step == Step.LOAD;
                List<EntityNPCInterface> away = new ArrayList<>();
                for (EntityNPCInterface n : party) { if (n.getDistanceSq(at) > 16 && (loading || cargo(n) > 0)) { away.add(n); } }
                if (away.contains(me) || away.size() == party.size()) { if (age > PATIENCE) { note("cannot get to " + at.getX() + " " + at.getY() + " " + at.getZ() + ": " + names(away)); } return; }
                IItemHandler inv = !loading && drop == null ? new PlayerMainInvWrapper(player.inventory) : chest(at);
                // Whoever is there sets to work, he himself too; nobody waits for the last one.
                for (EntityNPCInterface n : party) {
                    if (away.contains(n)) { continue; }
                    ItemStackHandler b = bag(n);
                    if (loading) {
                        int k = transfer(inv, b, item, remaining);
                        remaining -= k;
                        loaded += k;
                    } else { delivered += transfer(b, inv, "all", Integer.MAX_VALUE); }
                    n.getEntityData().setString(CARRIER, n.getUniqueID().toString());
                    n.getEntityData().setTag(BAG, b.serializeNBT());
                }
                if (!away.isEmpty() && (!loading || remaining > 0 && holds(inv, item))) {
                    if (age <= PATIENCE) { return; }
                    note((loading ? "going on without porters who did not reach the chest: " : "waiting for porters with cargo: ") + names(away));
                    if (!loading) { return; }
                }
                if (!loading) { finish(total() == 0 ? "Delivery complete" : "No room for the rest", true); }
                else {
                    sources.remove(0);
                    if (!sources.isEmpty() && remaining > 0) { next(Step.LOAD); return; }
                    need(loaded > 0, "nothing matched or no carrying space");
                    board();
                }
            }
        } catch (RuntimeException e) { finish("Stopped at " + step + ": " + e.getMessage(), true); }
    }
}
