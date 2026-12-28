package noppes.npcs.rework.staffs;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** One spell at work, on the server. Clients hear that it began and what happened, and draw the rest themselves. */
abstract class Cast {
    private static int next = 1;
    final int id = next++;
    final World w;
    final EntityLivingBase by;
    final Spell spell;
    final ItemStack stack;
    final float power;
    /** Whom he looked at: magic that spares friends does not spare him. */
    EntityLivingBase meant;
    int age;

    Cast(EntityLivingBase by, Spell spell, ItemStack stack) { this.by = by; this.w = by.world; this.spell = spell; this.stack = stack.copy(); this.power = Staffs.power(by, stack); }

    /** Whom it holds, and for how much longer. */
    private final java.util.Map<EntityLivingBase, Integer> held = new java.util.HashMap<EntityLivingBase, Integer>();
    private boolean taught;
    /** Its work is done; it stays only as long as it holds somebody. */
    boolean done;

    /** @return false when it is over */
    abstract boolean tick();

    /** @return for how long he is held; 0 when he is too big for that */
    int grip(EntityLivingBase e, int ticks) { int t = Staffs.hold(e, ticks); held.put(e, t); return t; }
    void loosen() { held.clear(); }
    boolean grips() {
        boolean any = false;
        for (java.util.Map.Entry<EntityLivingBase, Integer> e : held.entrySet()) { if (e.getValue() > 0 && e.getKey().isEntityAlive()) { Staffs.still(e.getKey()); any = true; } e.setValue(e.getValue() - 1); }
        return any;
    }

    /** A spell that has struck an enemy teaches more. */
    void strikes() { if (!taught && by instanceof net.minecraft.entity.player.EntityPlayer) { taught = true; Staffs.learns((net.minecraft.entity.player.EntityPlayer) by, Wizard.of((net.minecraft.entity.player.EntityPlayer) by), spell.mana); } }
    /** He who cast it is struck, with so much; what is left of it. */
    float suffers(net.minecraft.util.DamageSource by, float much) { return much; }
    /** He who cast it strikes somebody. */
    float strikes(EntityLivingBase e, float much) { return much; }

    PacketBuffer begin() { PacketBuffer b = Staffs.packet(Staffs.BEGIN); b.writeVarInt(id); b.writeByte(spell.ordinal()); b.writeVarInt(by.getEntityId()); return b; }
    PacketBuffer event(int kind) { PacketBuffer b = Staffs.packet(Staffs.EVENT); b.writeVarInt(id); b.writeByte(kind); return b; }
    static PacketBuffer put(PacketBuffer b, Vec3d v) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); return b; }
    static PacketBuffer way(PacketBuffer b, Vec3d v) { b.writeFloat((float) v.x); b.writeFloat((float) v.y); b.writeFloat((float) v.z); return b; }
    void tell(Vec3d at, PacketBuffer b) { Staffs.tell(w, at, b); }

    boolean spares(EntityLivingBase e) { return e != meant && Staffs.friend(by, e) || e == by; }
}
