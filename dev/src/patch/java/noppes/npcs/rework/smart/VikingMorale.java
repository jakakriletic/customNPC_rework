package noppes.npcs.rework.smart;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.soul.Souls;
import noppes.npcs.rework.village.Villages;

/** Each leader remembers the muster for one encounter. Only a death counts as a loss. */
public final class VikingMorale {
    private static final Pattern SOLDIER = Pattern.compile(
        "(?i)(warrior|road warrior|shieldmaiden|huscarl|berserker|bowman|bowwoman|archer|axeman|spearwoman|bruiser|gate guard|tower guard|tower watch|caravan guard)( of .*)?");
    private final Set<UUID> roster = new HashSet<>();
    private final Set<UUID> dead = new HashSet<>();
    private String profile = "";
    private boolean viking, routed;
    private long lastDeath, nextScan;
    private BlockPos home;

    public static boolean soldier(String title) { return title != null && SOLDIER.matcher(title).matches(); }
    static boolean broken(int losses, int total) { return total > 0 && losses * 10 > total * 7; }

    private boolean active(Mind m) {
        String id = m.role().soul;
        if (!id.equals(profile)) {
            profile = id;
            returning = false;
            viking = !id.isEmpty() && Souls.viking(id);
            roster.clear();
            dead.clear();
            home = null;
            routed = false;
            nextScan = 0;
        }
        return viking;
    }

    private boolean ours(Mind m, EntityNPCInterface n) {
        if (RoleSmart.is(n)) { return false; }
        if (n.rwVassal != null) { return m.puppet().mine(n); }
        if (!m.team.army.isEmpty()) { return m.team.army.equalsIgnoreCase(n.getRwArmy()); }
        if (n.faction == null || m.npc.faction == null || n.faction.id != m.npc.faction.id) { return false; }
        return n.getRwArmy().isEmpty() ? soldier(n.display.getTitle()) : "vikings".equalsIgnoreCase(n.getRwArmy());
    }

    private void muster(Mind m, long now) {
        roster.clear();
        // An assigned army can be spread across a front wider than the village.
        if (!m.team.army.isEmpty()) {
            for (EntityNPCInterface n : noppes.npcs.rework.army.ArmyCommandService.members(
                    m.npc.world.getMinecraftServer(), m.team.army)) {
                if (n.world == m.npc.world && !RoleSmart.is(n) && !n.isKilled()) { roster.add(n.getUniqueID()); }
            }
        }
        for (EntityNPCInterface n : m.npc.world.getEntitiesWithinAABB(EntityNPCInterface.class,
                m.npc.getEntityBoundingBox().grow(96, 40, 96))) {
            if (n.isEntityAlive() && !n.isKilled() && ours(m, n)) { roster.add(n.getUniqueID()); }
        }
        nextScan = now + 100;
    }

    public static void fallen(EntityNPCInterface n) {
        Villages.fallen(n);
        if (RoleSmart.is(n) || noppes.npcs.CustomNpcs.RwSmart < 1) { return; }
        for (Puppet p : Puppet.all()) {
            Mind m = p.m;
            if (m.team == null || m.npc.world != n.world || !m.npc.isEntityAlive()) { continue; }
            VikingMorale v = m.morale;
            if (v.active(m)) { v.loss(m, n); }
        }
    }

    private void loss(Mind m, EntityNPCInterface n) {
        UUID id = n.getUniqueID();
        long now = n.world.getTotalWorldTime();
        if (dead.isEmpty()) {
            if (!ours(m, n)) { return; }
            if (!roster.contains(id) && m.team.army.isEmpty() && m.npc.getDistanceSq(n) > 96 * 96) { return; }
            // Refresh at first contact, including a formation summoned within the last five seconds.
            muster(m, now);
            roster.add(id);
        }
        if (!roster.contains(id) || !dead.add(id)) { return; }
        boolean speak = dead.size() == 1 || now - lastDeath >= 600;
        lastDeath = now;
        if (!routed && profile.equalsIgnoreCase("sigurd") && broken(dead.size(), roster.size())) {
            routed = true;
            home = Villages.post(m.npc.getUniqueID());
            if (home == null) { home = m.npc.ais.startPos(); }
            m.puppet().say("Preveč nas je padlo! Umik domov!");
        } else if (speak && (profile.equals("sigurd") || m.npc.getRNG().nextInt(4) == 0)) {
            m.puppet().say(angry() ? "Za padle brate! Držite vrsto!" : "Še eden od nas ... Ostanite skupaj!");
        }
    }

    private boolean angry() { return (profile.hashCode() & 1) == 0; }

    String report(Mind m) {
        if (!viking) { return ""; }
        boolean moved = !dead.isEmpty() && m.npc.world.getTotalWorldTime() - lastDeath < 600;
        return "; troops " + (roster.size() - dead.size()) + "/" + roster.size()
            + (moved ? angry() ? ", furious at the losses" : ", grieving the fallen" : "")
            + (home == null ? "" : ", falling back to base");
    }

    boolean tick(Mind m) {
        if (!active(m)) { return false; }
        long now = m.npc.world.getTotalWorldTime();
        if (home != null) {
            if (routed && !returning) {
                returning = true;
                m.team.war.order("retreat");
                m.newOrder();
                m.puppet().guard(home);
            }
            m.fight.clear();
            m.hands.draw = 0;
            if (m.npc.isHandActive() && m.npc.getActiveHand() == net.minecraft.util.EnumHand.MAIN_HAND) {
                m.npc.resetActiveHand();
            }
            m.hands.guard(true);
            if (m.npc.getDistanceSqToCenter(home) > 16) {
                if (m.body.near(home, 3) == Body.Way.FAILED && now % 40 == 0) { m.body.halt(); }
            }
            else {
                m.body.halt();
                if (now - lastDeath >= 600) { home = null; returning = false; m.hands.guard(false); }
            }
            return true;
        }
        if (!dead.isEmpty() && now - lastDeath >= 2400 && !m.fight.busy()) {
            dead.clear();
            routed = false;
            nextScan = 0;
        }
        if (dead.isEmpty() && now >= nextScan) { muster(m, now); }
        return false;
    }

    private boolean returning;
}
