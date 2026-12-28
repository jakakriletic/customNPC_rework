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

    Cast(EntityLivingBase by, Spell spell, ItemStack stack) { this.by = by; this.w = by.world; this.spell = spell; this.stack = stack.copy(); this.power = Staffs.power(stack); }

    /** @return false when it is over */
    abstract boolean tick();

    PacketBuffer begin() { PacketBuffer b = Staffs.packet(Staffs.BEGIN); b.writeVarInt(id); b.writeByte(spell.ordinal()); b.writeVarInt(by.getEntityId()); return b; }
    PacketBuffer event(int kind) { PacketBuffer b = Staffs.packet(Staffs.EVENT); b.writeVarInt(id); b.writeByte(kind); return b; }
    static PacketBuffer put(PacketBuffer b, Vec3d v) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); return b; }
    static PacketBuffer way(PacketBuffer b, Vec3d v) { b.writeFloat((float) v.x); b.writeFloat((float) v.y); b.writeFloat((float) v.z); return b; }
    void tell(Vec3d at, PacketBuffer b) { Staffs.tell(w, at, b); }

    boolean spares(EntityLivingBase e) { return e != meant && Staffs.friend(by, e) || e == by; }
}
