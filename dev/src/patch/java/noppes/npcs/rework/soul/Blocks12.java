package noppes.npcs.rework.soul;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.common.base.Optional;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;

/** Block names as an architect writes them, the new ones too ("spruce_planks", "stone_brick_stairs[facing=east]"), as states of 1.12.2. */
final class Blocks12 {
    private Blocks12() { }

    private static final Map<String, IBlockState> KNOWN = new HashMap<String, IBlockState>();
    static final Map<String, String> ALIAS = new HashMap<String, String>();
    private static final Pattern WOOD = Pattern.compile("(oak|spruce|birch|jungle|acacia|dark_oak)_(planks|log|wood|leaves|sapling|slab|stairs|fence|fence_gate|door|trapdoor|pressure_plate|button|sign)");
    private static final Pattern DYE = Pattern.compile("(white|orange|magenta|light_blue|yellow|lime|pink|gray|light_gray|silver|cyan|purple|blue|brown|green|red|black)_(wool|carpet|concrete|concrete_powder|terracotta|stained_hardened_clay|stained_clay|stained_glass|stained_glass_pane|glazed_terracotta|bed)");

    private static void a(String to, String... from) { for (String f : from) { ALIAS.put(f, to); } }
    static {
        a("stone[variant=granite]", "granite"); a("stone[variant=smooth_granite]", "polished_granite");
        a("stone[variant=diorite]", "diorite"); a("stone[variant=smooth_diorite]", "polished_diorite");
        a("stone[variant=andesite]", "andesite"); a("stone[variant=smooth_andesite]", "polished_andesite");
        a("stonebrick", "stone_bricks", "stone_brick", "stonebricks"); a("stonebrick[variant=mossy_stonebrick]", "mossy_stone_bricks"); a("stonebrick[variant=cracked_stonebrick]", "cracked_stone_bricks"); a("stonebrick[variant=chiseled_stonebrick]", "chiseled_stone_bricks");
        a("brick_block", "bricks", "brick"); a("nether_brick", "nether_bricks"); a("red_nether_brick", "red_nether_bricks"); a("quartz_block[variant=lines_y]", "quartz_pillar"); a("quartz_block[variant=chiseled]", "chiseled_quartz_block"); a("quartz_block", "smooth_quartz");
        a("sandstone[type=smooth_sandstone]", "smooth_sandstone", "cut_sandstone"); a("sandstone[type=chiseled_sandstone]", "chiseled_sandstone");
        a("red_sandstone[type=smooth_red_sandstone]", "smooth_red_sandstone", "cut_red_sandstone"); a("red_sandstone[type=chiseled_red_sandstone]", "chiseled_red_sandstone");
        a("stone_stairs", "cobblestone_stairs"); a("stone_brick_stairs", "stonebrick_stairs");
        a("stone_slab[variant=stone]", "stone_slab", "smooth_stone_slab"); a("stone_slab[variant=cobblestone]", "cobblestone_slab"); a("stone_slab[variant=stone_brick]", "stone_brick_slab"); a("stone_slab[variant=brick]", "brick_slab"); a("stone_slab[variant=sandstone]", "sandstone_slab"); a("stone_slab[variant=quartz]", "quartz_slab"); a("stone_slab[variant=nether_brick]", "nether_brick_slab"); a("stone_slab2", "red_sandstone_slab"); a("purpur_slab", "purpur_slab");
        a("double_stone_slab", "smooth_stone"); a("cobblestone_wall[variant=mossy_cobblestone]", "mossy_cobblestone_wall"); a("hardened_clay", "terracotta");
        a("grass", "grass_block"); a("grass_path", "dirt_path", "path"); a("dirt[variant=coarse_dirt]", "coarse_dirt"); a("dirt[variant=podzol]", "podzol"); a("hay_block", "hay_bale", "hay"); a("web", "cobweb"); a("snow", "snow_block"); a("snow_layer", "snow_layer");
        a("glowstone", "lantern", "light", "lamp"); a("lit_pumpkin", "jack_o_lantern"); a("torch", "wall_torch"); a("waterlily", "lily_pad"); a("melon_block", "melon"); a("deadbush", "dead_bush"); a("brown_mushroom_block", "mushroom_block");
        a("red_flower", "poppy"); a("yellow_flower", "dandelion"); a("red_flower[type=blue_orchid]", "blue_orchid"); a("red_flower[type=allium]", "allium"); a("red_flower[type=houstonia]", "azure_bluet"); a("red_flower[type=red_tulip]", "red_tulip"); a("red_flower[type=orange_tulip]", "orange_tulip"); a("red_flower[type=white_tulip]", "white_tulip"); a("red_flower[type=oxeye_daisy]", "oxeye_daisy");
        a("tallgrass[type=tall_grass]", "tall_grass", "short_grass"); a("tallgrass[type=fern]", "fern"); a("noteblock", "note_block"); a("stained_glass", "stained_glass"); a("end_bricks", "end_stone_bricks"); a("prismarine[variant=prismarine_bricks]", "prismarine_bricks"); a("prismarine[variant=dark_prismarine]", "dark_prismarine"); a("golden_rail", "powered_rail"); a("fence", "oak_fence"); a("fence_gate", "oak_fence_gate"); a("wooden_door", "door"); a("planks", "planks"); a("water", "flowing_water"); a("lava", "flowing_lava"); a("chest", "barrel");
    }

    static final class Unknown extends RuntimeException { Unknown(String s) { super(s); } }

    static synchronized IBlockState of(String text) {
        if (text == null) { throw new Unknown("no block given"); }
        String s = text.trim().toLowerCase(Locale.ROOT);
        IBlockState k = KNOWN.get(s);
        if (k == null) { KNOWN.put(s, k = read(s)); }
        return k;
    }

    private static IBlockState read(String s) {
        String name = s, props = "";
        int i = s.indexOf('[');
        if (i >= 0) { name = s.substring(0, i).trim(); props = s.substring(i + 1).replace("]", ""); }
        if (name.startsWith("minecraft:")) { name = name.substring(10); }
        if (name.equals("air")) { return net.minecraft.init.Blocks.AIR.getDefaultState(); }
        String to = ALIAS.get(name);
        if (to == null) { to = family(name); }
        if (to != null && !to.equals(name)) {
            int j = to.indexOf('[');
            if (j >= 0) { props = to.substring(j + 1, to.length() - 1) + (props.isEmpty() ? "" : "," + props); name = to.substring(0, j); } else { name = to; }
        }
        Block b = Block.REGISTRY.containsKey(new ResourceLocation(name)) ? Block.REGISTRY.getObject(new ResourceLocation(name)) : null;
        if (b == null) { throw new Unknown("unknown block '" + s + "'" + near(name)); }
        if (b instanceof net.minecraft.block.BlockCommandBlock || b == net.minecraft.init.Blocks.TNT || b == net.minecraft.init.Blocks.BEDROCK || b == net.minecraft.init.Blocks.BARRIER || b == net.minecraft.init.Blocks.MOB_SPAWNER || b == net.minecraft.init.Blocks.LAVA || b == net.minecraft.init.Blocks.PORTAL || b == net.minecraft.init.Blocks.END_PORTAL || b == net.minecraft.init.Blocks.STANDING_SIGN || b == net.minecraft.init.Blocks.WALL_SIGN) { throw new Unknown("'" + s + "' cannot be built by the slaves"); }
        IBlockState st = b.getDefaultState();
        if (b instanceof BlockLeaves) { st = st.withProperty(BlockLeaves.DECAYABLE, false).withProperty(BlockLeaves.CHECK_DECAY, false); }
        for (String p : props.split(",")) {
            if (p.trim().isEmpty()) { continue; }
            String[] kv = p.split("=", 2);
            if (kv.length < 2) { throw new Unknown("'" + p + "' in '" + s + "' is not name=value"); }
            st = with(st, kv[0].trim(), kv[1].trim(), s);
        }
        return st;
    }

    private static <T extends Comparable<T>> IBlockState put(IBlockState s, IProperty<T> p, String v) { Optional<T> o = p.parseValue(v); return o.isPresent() ? s.withProperty(p, o.get()) : null; }
    private static IBlockState with(IBlockState s, String k, String v, String text) {
        // slab[type=top] is how newer versions say it.
        if (k.equals("type") && s.getBlock() instanceof net.minecraft.block.BlockSlab) { k = "half"; if (v.equals("double")) { v = "bottom"; } }
        for (IProperty<?> p : s.getPropertyKeys()) {
            if (!p.getName().equals(k)) { continue; }
            IBlockState n = put(s, p, v);
            if (n == null) { StringBuilder b = new StringBuilder(); for (Object x : p.getAllowedValues()) { b.append(' ').append(x); } throw new Unknown("'" + text + "': " + k + " may be" + b); }
            return n;
        }
        // New names carry properties the old blocks do not know.
        if (Arrays.asList("waterlogged", "persistent", "lit", "north", "south", "east", "west", "up", "shape", "powered", "attachment", "face").contains(k)) { return s; }
        StringBuilder b = new StringBuilder();
        for (IProperty<?> p : s.getPropertyKeys()) { b.append(' ').append(p.getName()); }
        throw new Unknown("'" + text + "' has no property " + k + "; it has" + (b.length() == 0 ? " none" : b));
    }

    private static String family(String n) {
        Matcher m = WOOD.matcher(n);
        if (m.matches()) {
            String w = m.group(1), t = m.group(2);
            boolean late = w.equals("acacia") || w.equals("dark_oak");
            switch (t) {
                case "planks": return "planks[variant=" + w + "]";
                case "log": return (late ? "log2" : "log") + "[variant=" + w + "]";
                case "wood": return (late ? "log2" : "log") + "[variant=" + w + ",axis=none]";
                case "leaves": return (late ? "leaves2" : "leaves") + "[variant=" + w + "]";
                case "sapling": return "sapling[type=" + w + "]";
                case "slab": return "wooden_slab[variant=" + w + "]";
                case "door": return w.equals("oak") ? "wooden_door" : w + "_door";
                case "trapdoor": return "trapdoor";
                case "pressure_plate": return "wooden_pressure_plate";
                case "button": return "wooden_button";
                case "sign": return "standing_sign";
                default: return w + "_" + t;
            }
        }
        m = DYE.matcher(n);
        if (m.matches()) {
            String c = m.group(1).equals("light_gray") ? "silver" : m.group(1), t = m.group(2);
            switch (t) {
                case "terracotta": case "stained_clay": case "stained_hardened_clay": return "stained_hardened_clay[color=" + c + "]";
                case "bed": return "bed";
                case "glazed_terracotta": return c + "_glazed_terracotta";
                default: return t + "[color=" + c + "]";
            }
        }
        return null;
    }

    private static String near(String n) {
        String best = null;
        int low = 5;
        for (ResourceLocation r : Block.REGISTRY.getKeys()) {
            if (!r.getResourceDomain().equals("minecraft")) { continue; }
            int d = org.apache.commons.lang3.StringUtils.getLevenshteinDistance(r.getResourcePath(), n);
            if (d < low) { low = d; best = r.getResourcePath(); }
        }
        return best == null ? "; use names of Minecraft 1.12.2" : "; did you mean " + best + "?";
    }
}
