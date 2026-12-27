package noppes.npcs.rework.general.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import noppes.npcs.rework.formation.FormationMath;
import noppes.npcs.rework.formation.Slot;
import noppes.npcs.rework.general.Deploy;
import noppes.npcs.rework.general.Formation;
import noppes.npcs.rework.general.Order;

/** M29: where the chosen men would go: every place of every man, before the order is given. */
final class Plan {
    Formation formation;
    double x, y, z, yaw, front;
    List<War.Pick> picks;
    Deploy.Place[] places;
    double[] ys;
    /** World places of the men, x y z after one another. */
    double[] dots = new double[0];
    final long made = System.currentTimeMillis();

    void set(List<War.Pick> who, Formation f, double gx, double gy, double gz, double turn, double wide) {
        picks = who; formation = f; x = gx; y = gy; z = gz; yaw = turn; front = wide;
        List<Deploy.Unit> units = new ArrayList<Deploy.Unit>();
        int n = 0;
        for (War.Pick p : who) { units.add(p.unit); n += p.men.size(); }
        places = Deploy.plan(units, f, x, z, yaw, front);
        ys = new double[places.length]; dots = new double[3 * n];
        int k = 0;
        for (int i = 0; i < places.length; i++) {
            Deploy.Place p = places[i];
            ys[i] = View.feet(Minecraft.getMinecraft().world, p.x, p.z, y);
            for (Slot s : p.slots) {
                double a = FormationMath.worldX(p.x, p.yaw, s), c = FormationMath.worldZ(p.z, p.yaw, s);
                if (k + 2 < dots.length) { dots[k++] = a; dots[k++] = View.feet(Minecraft.getMinecraft().world, a, c, y); dots[k++] = c; }
            }
        }
    }
    void turn(double by) { set(picks, formation, x, y, z, yaw + by, front); }
    void as(Formation f) { set(picks, f, x, y, z, yaw, front); }

    Order order(int flags) {
        Order o = new Order();
        o.what = Order.Do.MOVE; o.flags = flags; o.formation = formation.ordinal();
        for (int i = 0; i < places.length; i++) {
            Order.Group g = War.group(picks.get(i));
            g.x = (float) places[i].x; g.y = (float) ys[i]; g.z = (float) places[i].z; g.yaw = (float) places[i].yaw; g.files = places[i].files;
            o.groups.add(g);
        }
        return o;
    }
}
