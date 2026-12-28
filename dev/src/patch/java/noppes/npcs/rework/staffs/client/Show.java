package noppes.npcs.rework.staffs.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import noppes.npcs.rework.staffs.Spell;

/** What one sees of one spell at work. */
abstract class Show {
    final Minecraft mc = Minecraft.getMinecraft();
    final World w = mc.world;
    final int id;
    final Spell spell;
    final EntityLivingBase by;
    int age;

    Show(int id, Spell spell, Entity by) { this.id = id; this.spell = spell; this.by = by instanceof EntityLivingBase ? (EntityLivingBase) by : null; }

    /** @return false when there is nothing left to see */
    abstract boolean tick();
    abstract void draw(Paint p);
    void event(int kind, PacketBuffer b) { }
    /** Whether light it gives belongs to its middle; null when it gives none. */
    void solid(Paint p) { }

    Motes.Mote mote(int look, int cell, Vec3d at) { return StaffClient.it.motes.add(look, cell, at); }
    static Vec3d read(PacketBuffer b) { return new Vec3d(b.readDouble(), b.readDouble(), b.readDouble()); }
    static Vec3d way(PacketBuffer b) { return new Vec3d(b.readFloat(), b.readFloat(), b.readFloat()); }

    static Vec3d pos(Entity e, float t) { return new Vec3d(e.lastTickPosX + (e.posX - e.lastTickPosX) * t, e.lastTickPosY + (e.posY - e.lastTickPosY) * t, e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * t); }
    static Vec3d mid(Entity e, float t) { return pos(e, t).addVector(0, e.height * 0.55, 0); }
    static Vec3d mix(Vec3d a, Vec3d b, double k) { return a.add(b.subtract(a).scale(k)); }

    static double clamp(double k) { return k < 0 ? 0 : k > 1 ? 1 : k; }
    static double soft(double k) { k = clamp(k); return k * k * (3 - 2 * k); }
    static double out(double k) { k = 1 - clamp(k); return 1 - k * k * k; }
    /** Goes a little too far and comes back. */
    static double back(double k) { k = clamp(k) - 1; return 1 + 2.7 * k * k * k + 1.7 * k * k; }
    static double noise(int a) { a = a * 374761393 + 668265263; a = (a ^ a >>> 13) * 1274126177; return ((a ^ a >>> 16) & 0xFFFF) / 65535.0; }
    static double noise(int a, double from, double to) { return from + noise(a) * (to - from); }
}
