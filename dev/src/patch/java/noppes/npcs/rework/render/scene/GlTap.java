package noppes.npcs.rework.render.scene;

/**
 * M17: the one flag read at the head of every patched GL helper (see rework.core.SceneTapPatch). False =
 * vanilla code runs untouched. It lives alone so that GlStateManager loads nothing else until it is set.
 */
public final class GlTap {
    public static boolean on;

    private GlTap() {
    }
}
