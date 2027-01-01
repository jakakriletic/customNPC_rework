package noppes.npcs.rework.general;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** M29: one order from the screen of the general to the server. Pure; the server checks everything again. */
public final class Order {
    public enum Do { MOVE, CHARGE, HOLD, RETREAT, ATTACK, MERGE, FORM, RECRUIT, DUTY }
    /** Flags of a move: after what they already do; without fighting on the way. */
    public static final int THEN = 1, QUIET = 2, TRANSLATE = 4;
    static final int MOST = 2048, MAX_BYTES = 32000;

    public Do what = Do.MOVE;
    public int flags, formation, target = -1;
    /** M31, only with DUTY: what they shall be ({@code target} is the number of the Duty), and the item of their pikes; "" what they hold, "-" as it is. */
    public String look = "-";
    public final List<Group> groups = new ArrayList<Group>();

    /** A unit, or some of its men (then {@code men} are their entity ids). A recruit has no unit. */
    public static final class Group {
        public String unit = "";
        public int[] men;
        public float x, y, z, yaw;
        public int files;
    }

    public byte[] encode() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(256);
        try {
            DataOutputStream o = new DataOutputStream(bytes);
            o.writeByte(what.ordinal()); o.writeByte(flags); o.writeByte(formation); o.writeInt(target); o.writeShort(groups.size());
            for (Group g : groups) {
                o.writeUTF(g.unit); o.writeShort(g.men == null ? -1 : g.men.length);
                if (g.men != null) { for (int id : g.men) { o.writeInt(id); } }
                o.writeFloat(g.x); o.writeFloat(g.y); o.writeFloat(g.z); o.writeFloat(g.yaw); o.writeByte(g.files);
            }
            if (what == Do.DUTY) { o.writeUTF(look); }
        } catch (IOException e) { throw new IllegalStateException(e); }
        return bytes.toByteArray();
    }

    /** Null when it is no order. */
    public static Order decode(byte[] data) {
        if (data == null || data.length > MAX_BYTES) { return null; }
        try {
            DataInputStream i = new DataInputStream(new ByteArrayInputStream(data));
            Order r = new Order();
            int what = i.readUnsignedByte();
            if (what >= Do.values().length) { return null; }
            r.what = Do.values()[what]; r.flags = i.readByte(); r.formation = i.readByte(); r.target = i.readInt();
            int n = i.readShort(), all = 0;
            if (n < 0 || n > 256 || Formation.of(r.formation) == null) { return null; }
            for (; n > 0; n--) {
                Group g = new Group();
                g.unit = i.readUTF();
                int k = i.readShort();
                if (k > MOST || (all += Math.max(0, k)) > 2 * MOST || g.unit.length() > 32) { return null; }
                if (k >= 0) { g.men = new int[k]; for (int j = 0; j < k; j++) { g.men[j] = i.readInt(); } }
                g.x = i.readFloat(); g.y = i.readFloat(); g.z = i.readFloat(); g.yaw = i.readFloat(); g.files = i.readByte();
                if (Float.isNaN(g.x + g.y + g.z + g.yaw) || Float.isInfinite(g.x + g.y + g.z + g.yaw)) { return null; }
                r.groups.add(g);
            }
            if (r.what == Do.DUTY) {
                r.look = i.readUTF();
                if (noppes.npcs.rework.battle.Duty.of(r.target) == null || !r.look.equals("-") && !noppes.npcs.rework.battle.Duty.look(r.look)) { return null; }
            }
            return i.available() == 0 ? r : null;
        } catch (IOException e) { return null; }
    }
}
