package noppes.npcs.rework.smart;

/** One thing a smart NPC is doing. Called every tick while it lasts; a fight or a meal may come in between, so every tick must be able to pick up again. */
abstract class Act {
    enum R { RUN, DONE, FAIL }

    /** Why it failed, for the status line and for the next plan. */
    String why = "";
    int age;
    /** The smaller act this one is made of right now. */
    Act sub;
    R last = R.DONE;
    String lastWhy = "";

    abstract R tick(Mind m);

    /** What he is doing, in a few words. */
    abstract String text();

    /** Called when the act is dropped before its end. */
    void stop(Mind m) { if (sub != null) { sub.stop(m); sub = null; } }

    final R step(Mind m) { age++; return tick(m); }

    /** True while the smaller act runs. When it ends, its result is in {@link #last}. */
    final boolean busy(Mind m) {
        if (sub == null) { return false; }
        R r = sub.step(m);
        if (r == R.RUN) { return true; }
        last = r;
        lastWhy = sub.why;
        sub.stop(m);
        sub = null;
        return false;
    }

    final R begin(Act a) { sub = a; last = R.DONE; return R.RUN; }

    final R fail(String reason) { why = reason; return R.FAIL; }

    /** The whole chain: goal > iron_pickaxe > iron_ore > walking. */
    final String chain() { String s = sub == null ? "" : sub.chain(); return s.isEmpty() ? text() : s.startsWith(text()) ? s : text() + " > " + s; }
}
