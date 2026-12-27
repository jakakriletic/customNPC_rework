package noppes.npcs.rework.general;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** M29: what the general sees from above, twice a second: every NPC round him, the units they belong to and what these were told. Pure. */
public final class Picture {
    public static final int MAX_MEN = 6000;
    public int time, x, y, z;
    public boolean operator;
    public final List<Side> sides = new ArrayList<Side>();
    public final List<Unit> units = new ArrayList<Unit>();
    public final List<Man> men = new ArrayList<Man>();

    public static final class Side {
        public int id, color;
        public String name = "";
        /** Bit i: he and the i-th side of this picture are enemies. */
        public long foes;
    }

    /** An army. Of one this player may not see only its being one unit is told. */
    public static final class Unit {
        public String name = "";
        public boolean mine;
        /** Its men in the whole world, state of its order ({@code ArmyOrder.State}, -1 none), stance (0 passive, 1 engage). */
        public int total, state = -1, stance, formation, files;
        public float yaw;
        /** x, y, z of the goal and of what comes after it. */
        public float[] way = new float[0];
        public boolean hunts;
    }

    public static final class Man {
        public int id, unit = -1, side, kind, health;
        public boolean fights, aloft;
        public float x, y, z;
    }

    private static void number(DataOutputStream o, int v) throws IOException { while ((v & ~127) != 0) { o.writeByte(v & 127 | 128); v >>>= 7; } o.writeByte(v); }
    private static int number(DataInputStream i, int most) throws IOException {
        int v = 0;
        for (int k = 0; k < 35; k += 7) { int b = i.readUnsignedByte(); v |= (b & 127) << k; if (b < 128) { if (v < 0 || v > most) { throw new IOException("number " + v); } return v; } }
        throw new IOException("long number");
    }

    public byte[] encode() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(4096);
        try {
            DataOutputStream o = new DataOutputStream(bytes);
            o.writeInt(time); o.writeInt(x); o.writeInt(y); o.writeInt(z); o.writeBoolean(operator);
            number(o, sides.size());
            for (Side s : sides) { o.writeInt(s.id); o.writeInt(s.color); o.writeUTF(s.name); o.writeLong(s.foes); }
            number(o, units.size());
            for (Unit u : units) {
                o.writeUTF(u.name); o.writeByte((u.mine ? 1 : 0) | (u.hunts ? 2 : 0)); number(o, u.total); o.writeByte(u.state); o.writeByte(u.stance); o.writeByte(u.formation); o.writeByte(u.files);
                o.writeFloat(u.yaw); o.writeByte(u.way.length / 3);
                for (int i = 0; i < u.way.length / 3 * 3; i++) { o.writeFloat(u.way[i]); }
            }
            int n = Math.min(MAX_MEN, men.size());
            number(o, n);
            for (int i = 0; i < n; i++) {
                Man m = men.get(i);
                number(o, m.id); number(o, m.unit + 1); o.writeByte(m.side); o.writeByte(m.kind | m.health << 3 | (m.fights ? 64 : 0) | (m.aloft ? 128 : 0));
                o.writeShort(Math.round((m.x - x) * 16)); o.writeShort(Math.round((m.y - y) * 16)); o.writeShort(Math.round((m.z - z) * 16));
            }
        } catch (IOException e) { throw new IllegalStateException(e); }
        return bytes.toByteArray();
    }

    /** Null when it is no picture. */
    public static Picture decode(byte[] data) {
        try {
            DataInputStream i = new DataInputStream(new ByteArrayInputStream(data));
            Picture p = new Picture();
            p.time = i.readInt(); p.x = i.readInt(); p.y = i.readInt(); p.z = i.readInt(); p.operator = i.readBoolean();
            for (int n = number(i, 64); n > 0; n--) { Side s = new Side(); s.id = i.readInt(); s.color = i.readInt(); s.name = i.readUTF(); s.foes = i.readLong(); p.sides.add(s); }
            for (int n = number(i, 4096); n > 0; n--) {
                Unit u = new Unit();
                u.name = i.readUTF(); int f = i.readByte(); u.mine = (f & 1) != 0; u.hunts = (f & 2) != 0; u.total = number(i, 100000); u.state = i.readByte(); u.stance = i.readByte(); u.formation = i.readByte(); u.files = i.readByte();
                u.yaw = i.readFloat(); u.way = new float[3 * (i.readByte() & 31)];
                for (int k = 0; k < u.way.length; k++) { u.way[k] = i.readFloat(); }
                p.units.add(u);
            }
            for (int n = number(i, MAX_MEN); n > 0; n--) {
                Man m = new Man();
                m.id = number(i, Integer.MAX_VALUE); m.unit = number(i, p.units.size()) - 1; m.side = i.readUnsignedByte(); int b = i.readUnsignedByte();
                if (m.side >= p.sides.size()) { return null; }
                m.kind = b & 7; m.health = b >> 3 & 7; m.fights = (b & 64) != 0; m.aloft = (b & 128) != 0;
                m.x = p.x + i.readShort() / 16F; m.y = p.y + i.readShort() / 16F; m.z = p.z + i.readShort() / 16F;
                p.men.add(m);
            }
            return i.available() == 0 ? p : null;
        } catch (IOException e) { return null; }
    }
}
