package noppes.npcs.rework.smart;

import java.util.Locale;

/** What a team was told to do, as one line of text: kind, then the target or thing, then a number. */
public final class Task {
    public enum Kind { FREE, BEAT, KILL, RAID, SETTLE, GATHER, FOLLOW, GUARD, GO, RECRUIT, FIGHT, STOP, SERVE }

    public final Kind kind;
    public final String arg;
    public final int n;

    public Task(Kind kind, String arg, int n) { this.kind = kind; this.arg = arg == null ? "" : arg.trim(); this.n = n; }

    public static final Task FREE = new Task(Kind.FREE, "", 0);

    @Override public String toString() { return kind.name().toLowerCase(Locale.ROOT) + (arg.isEmpty() ? "" : " " + arg) + (n == 0 ? "" : " " + n); }

    /** Reads "kill Jaka", "gather diamond 10", "go 100 64 -20", "beat". Null when the first word is unknown. */
    public static Task parse(String s) {
        if (s == null || s.trim().isEmpty()) { return null; }
        String[] w = s.trim().split("\\s+");
        Kind k = kind(w[0]);
        if (k == null) { return null; }
        int n = 0, end = w.length;
        boolean place = k == Kind.RAID && w.length == 4 && s.trim().matches("\\S+( +-?\\d+){3}");
        if (end > 1 && !w[1].startsWith("@") && k != Kind.GO && k != Kind.GUARD && !place && w[end - 1].matches("\\d{1,6}")) { n = Integer.parseInt(w[--end]); }
        StringBuilder a = new StringBuilder();
        for (int i = 1; i < end; i++) { if (a.length() > 0) { a.append(' '); } a.append(w[i]); }
        return new Task(k, a.toString(), n);
    }

    static Kind kind(String w) {
        switch (w.toLowerCase(Locale.ROOT)) {
            case "free": case "live": case "prosto": case "zivi": case "živi": return Kind.FREE;
            case "beat": case "win": case "dragon": case "zmaj": case "konec": case "premagaj": return Kind.BEAT;
            case "kill": case "assassinate": case "ubij": case "atentat": return Kind.KILL;
            case "raid": case "attack": case "napad": case "napadi": case "vojska": return Kind.RAID;
            case "settle": case "base": case "baza": case "naseli": return Kind.SETTLE;
            case "gather": case "get": case "naberi": case "prinesi": return Kind.GATHER;
            case "follow": case "sledi": return Kind.FOLLOW;
            case "guard": case "varuj": return Kind.GUARD;
            case "go": case "pojdi": return Kind.GO;
            case "fight": case "duel": case "dvoboj": case "spopad": return Kind.FIGHT;
            case "recruit": case "rekrutiraj": case "zberi": return Kind.RECRUIT;
            case "stop": case "stoj": case "nehaj": return Kind.STOP;
            case "serve": case "služi": case "sluzi": return Kind.SERVE;
            default: return null;
        }
    }

    /** Three numbers out of the argument, or null. */
    public int[] place() {
        String[] w = arg.split("[\\s,;]+");
        if (w.length < 2) { return null; }
        try {
            if (w.length == 2) { return new int[] {Integer.parseInt(w[0]), -1, Integer.parseInt(w[1])}; }
            return new int[] {Integer.parseInt(w[0]), Integer.parseInt(w[1]), Integer.parseInt(w[2])};
        } catch (NumberFormatException e) { return null; }
    }
}
