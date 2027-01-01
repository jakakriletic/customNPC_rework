package noppes.npcs.rework.battle;

/**
 * One movement of the body: a blow, a block, a stagger, a cheer. Its picture and its timing come from the same clip in
 * {@code assets/customnpcs/battle/moves.animation.json}, so a new one is a change of that file only.
 */
final class Move {
    /** What it is for. */
    enum Kind { ATTACK, CHARGE, RIDE, SHOOT, SHOVE, BLOCK, HURT, DOWN, FEINT, TAUNT, CHEER, STANCE }

    final int id;
    final String name;
    final Kind kind;
    /** Weapons it fits, one bit per {@link Arms}; how often it is chosen. */
    final int arms;
    /** Weapons it is made for, one bit per {@link Edge}; 0 = all. */
    int with;
    /** Mounted attack lane, from the rider's seat. Unspecified clips work on either side. */
    int lane = ANY;
    static final int ANY = 2;
    final double weight;
    /** Ticks: when it lands, when it is over. */
    final int hit, length;
    /** Blocks he may step in with it, blocks it throws the other back, chance factor to ward it off. */
    final double step, push, ward;
    final boolean heavy;

    Move(int id, String name, Kind kind, int arms, double weight, int hit, int length, double step, double push, double ward, boolean heavy) {
        this.id = id; this.name = name; this.kind = kind; this.arms = arms; this.weight = weight; this.hit = hit; this.length = length;
        this.step = step; this.push = push; this.ward = ward; this.heavy = heavy;
    }

    boolean fits(Arms a) { return (arms & 1 << a.ordinal()) != 0; }

    boolean fits(Arms a, Edge e) { return fits(a) && (with == 0 || e == null || (with & 1 << e.ordinal()) != 0); }
}
