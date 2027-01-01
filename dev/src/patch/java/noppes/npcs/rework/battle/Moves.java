package noppes.npcs.rework.battle;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** All moves, and the choice among them. */
final class Moves {
    final List<Move> all = new ArrayList<Move>();

    Moves(List<Move> moves) { all.addAll(moves); }

    Move get(int id) { return id >= 0 && id < all.size() ? all.get(id) : null; }

    /** One that fits what he holds; rarely the same twice, heavy ones where it is hot. Null when there is none. */
    Move pick(Move.Kind kind, Arms arms, Move last, double heat, Random rnd) { return pick(kind, arms, null, last, heat, rnd); }

    /** The same, and made for what his weapon does. */
    Move pick(Move.Kind kind, Arms arms, Edge edge, Move last, double heat, Random rnd) {
        double sum = 0;
        for (Move m : all) { if (m.kind == kind && m.fits(arms, edge)) { sum += weight(m, last, heat); } }
        double at = rnd.nextDouble() * sum;
        for (Move m : all) {
            if (m.kind != kind || !m.fits(arms, edge)) { continue; }
            at -= weight(m, last, heat);
            if (at < 0) { return m; }
        }
        return null;
    }

    /** The horse has already predicted contact using the first clip's hit tick. */
    Move riding(Move first, Arms arms, Edge edge, double right) {
        if (first == null || first.lane == Move.ANY) { return first; }
        int lane = right < -0.65 ? -1 : right > 0.65 ? 1 : 0;
        if (first.lane == lane) { return first; }
        for (Move m : all) {
            if (m.kind == Move.Kind.RIDE && m.hit == first.hit && m.lane == lane && m.fits(arms, edge)) { return m; }
        }
        return first;
    }

    private static double weight(Move m, Move last, double heat) {
        return m.weight * (m == last ? 0.25 : 1) * (m.heavy ? 0.3 + 1.4 * heat : 1);
    }
}
