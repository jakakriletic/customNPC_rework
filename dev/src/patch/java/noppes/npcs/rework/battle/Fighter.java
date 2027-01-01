package noppes.npcs.rework.battle;

/** A man of an army who fights. {@link Battle} thinks for him; the adapter carries out what he wants. */
final class Fighter extends Body {
    enum State {
        /** Runs at the enemy. */
        CHARGE,
        /** Has his man in front of him. */
        DUEL,
        /** Behind the first line: keeps his distance, waits for a gap or goes round. */
        WAIT,
        /** Hurt: gives up his place to the man behind him. */
        BACK,
        /** In a block of pikes, at his place. */
        BLOCK,
        /** Shoots over the others. */
        SHOOT,
        /** On a horse: through them, out on the other side, round and again. */
        RIDE, WHEEL,
        /** Nobody left. */
        CHEER,
        /** No enemy he can get at. */
        IDLE
    }

    Arms arms = Arms.BLADE;
    boolean shield; // A spearman may have one too.
    /** What his weapon does; null: any move his arms allow. */
    Edge edge;
    /** From his stats: reach of a blow and shot (blocks), ticks between blows and shots, running factor, share of health. */
    double reach = 2.1, range, pace = 1, health = 1;
    /** His own measure ({@link Tempo}) of blows and steps, and how tired the fight has made him, 0..1. */
    double tempo = 1, tired;
    int delay = 30, shotDelay = 40;
    /** Stands where he is until they come close (an army that holds its ground). */
    boolean holds;
    /** His army was not sent against anybody: from a wall he does not go down to them. */
    boolean keeps;
    /** What makes him himself, 0..1, and the hand he circles to. */
    double bold = 0.5, wild = 0.5;
    int hand = 1;

    State state = State.IDLE;
    int since, thinkAt, readyAt, busyUntil, hitAt = -1, wardAt = -1, reelUntil, backUntil, retired, turnAt, lostAt = -1;
    /** His man, and whether he counts among those who go for him. */
    Body foe;
    boolean claimed, warded;
    Move move, last;
    /** His block and his place in it; until when he keeps out of one; for sorting. */
    Block block;
    /** Army key for Jug legionaries. Empty for independent clones, null for other troops. */
    String legion;
    int rank, file, loose;
    double key;
    /** Rides for the archers. */
    boolean hunts;
    /** His horse has shied: until when it is slow. */
    int shyAt, trampleAt;
    /** Where his horse should go now, how far it can, and until when it stays so; in a tight place he fights where he stands. */
    double headX, headZ, clear = 9;
    int headAt, tightUntil, cutSince = -1;
    /** Which side round he goes while he waits. */
    int drift;
    /** What his shield arm still takes, 1 = fresh; beaten aside until when. */
    double guard = 1;
    int guardAt, openUntil = -1;
    /** Push still in his legs (blocks per tick), fades. */
    double shoveX, shoveZ;
    /** Out of the melee on horseback: where to. */
    double outX, outZ;
    /** Where he last got nearer, for finding out that he does not. */
    double bestAway = 1e9;
    int bestAt, shunUntil = -1;
    Body shun;

    // ---- what he wants this tick
    /** Blocks per tick. */
    double wx, wz;
    /** Where he looks (blocks in the world). */
    double lookX, lookZ;
    boolean runs;
    /** Runs from something, until when and from where. */
    int fearUntil = -1;
    double fearX, fearZ;
    /** Straight on is blocked for him: the adapter may look for a path to his man. */
    boolean stuck;

    // ---- on ground that is not open
    static final int UNKNOWN = 0, LED = 1, CUT = 2, CLIMBS = 3, WAITS = 4;
    /** Straight on to his man is free; else what the way of his side says (a code of ArmyWays), its direction, and the blocks left. */
    boolean line = true;
    int way, wayAt;
    double wayX, wayZ, wayLeft;
    /** On his way he has come to the back of a crowd. */
    boolean packed;
    /** He follows the way now, also down three blocks. */
    boolean led;
    /** 1 on open ground, less between walls. */
    double space = 1;
    /** On a ladder; with a ladder of his own to raise. */
    boolean climbs, bears;
    /** At the head of an enemy ladder, until when. */
    double postX, postZ;
    int postUntil;
    /** Pushed over an edge. */
    int overUntil;

    boolean busy(int now) { return now < busyUntil; }
}
