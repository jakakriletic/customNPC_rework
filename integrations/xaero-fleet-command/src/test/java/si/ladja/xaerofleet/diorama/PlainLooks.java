package si.ladja.xaerofleet.diorama;

import java.util.HashMap;
import java.util.Map;

/** Fixed colours for the common vanilla blocks, so that maps can be drawn without a game. */
final class PlainLooks implements LookSource {
    private final Map<Integer, Long> looks = new HashMap<>();

    PlainLooks() {
        solid(1, 0x7D7D7D); solid(3, 0x79553A); solid(4, 0x7A7A7A); solid(5, 0x9C7F4E); solid(7, 0x545454); solid(12, 0xDBD3A0);
        solid(13, 0x7E7C7A); solid(17, 0x665131); solid(24, 0xD9D09B); solid(35, 0xDDDDDD); solid(43, 0x9E9E9E); solid(44, 0x9E9E9E);
        solid(45, 0x926456); solid(48, 0x677967); solid(49, 0x14121D); solid(80, 0xF0FAFA); solid(98, 0x7A7A7A); solid(79, 0x7DADFF);
        solid(82, 0x9FA4B1); solid(110, 0x6F6369); solid(155, 0xECE9E2); solid(159, 0xD1B1A1); solid(172, 0x965C42); solid(174, 0xA5C2F5);
        solid(208, 0x947A41); solid(251, 0xCFD5D6); solid(162, 0x3C2E1A); solid(125, 0x9C7F4E); solid(126, 0x9C7F4E); solid(60, 0x734B2D);
        looks.put(2, Look.of(Look.SOLID, 0, 0x7DB255, 0x86684A));
        looks.put(18, Look.of(Look.LEAVES, 0, 0x4C7A2E, 0x4C7A2E));
        looks.put(161, Look.of(Look.LEAVES, 0, 0x4C7A2E, 0x4C7A2E));
        for (int w : new int[] {8, 9}) looks.put(w, Look.of(Look.WATER, 0, 0x3B6CB4, 0x3B6CB4));
        for (int l : new int[] {10, 11}) looks.put(l, Look.of(Look.LAVA, 15, 0xD2621B, 0xD2621B));
        looks.put(20, Look.of(Look.GLASS, 0, 0xDDEEF0, 0xDDEEF0));
        for (int p : new int[] {31, 32, 37, 38, 39, 40, 59, 83, 106, 111, 175, 141, 142}) looks.put(p, Look.of(Look.COVER, 6, 0x6E9E45, 0x6E9E45));
        looks.put(78, Look.of(Look.COVER, 15, 0xF0FAFA, 0xF0FAFA));
        looks.put(50, Look.of(Look.COVER, 4, 0xFFD890, 0xFFD890));
    }
    private void solid(int id, int colour) { looks.put(id, Look.of(Look.SOLID, 0, colour, colour)); }

    @Override public long look(int state, int biome) {
        if (state == 0) return 0;
        Long l = looks.get(state & 4095);
        return l != null ? l : Look.of(Look.SOLID, 0, 0x6B6660 + (state * 31 & 0x0F0F0F), 0x6B6660);
    }
    @Override public int under(int state, int depth) {
        int id = state & 4095;
        return id == 2 || id == 3 || id == 110 || id == 208 || id == 60 ? depth > 3 ? 1 : 3 : id == 12 && depth > 3 ? 24 : state;
    }
    @Override public boolean resolve() { return false; }
}
