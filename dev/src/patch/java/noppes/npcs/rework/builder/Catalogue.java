package noppes.npcs.rework.builder;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;

final class Catalogue {
    enum Theme {
        OAK("Zeleni gaj", "Hrast", "oak forest gozd les", 0x94cc79, Blocks.PLANKS,0, Blocks.LOG,0, Blocks.PLANKS,5, 13),
        PINE("Sever", "Smreka", "spruce nord viking les", 0x83bdb0, Blocks.PLANKS,1, Blocks.LOG,1, Blocks.CONCRETE,9, 9),
        BIRCH("Vilini", "Breza", "birch elf elven les", 0xd4e686, Blocks.PLANKS,2, Blocks.LOG,2, Blocks.PRISMARINE,2, 5),
        FORT("Kronograd", "Kamnite opeke", "stone brick kamen castle vitez", 0xc3bbaf, Blocks.STONEBRICK,0, Blocks.STONE,5, Blocks.PLANKS,1, 11),
        SAND("Oaza", "Peščenjak", "desert sandstone sand puscava", 0xf1c67a, Blocks.SANDSTONE,2, Blocks.SANDSTONE,1, Blocks.STAINED_HARDENED_CLAY,1, 1),
        ABYSS("Podzemlje", "Peklenske opeke", "nether brick demon inferno", 0xe8756c, Blocks.NETHER_BRICK,0, Blocks.OBSIDIAN,0, Blocks.RED_NETHER_BRICK,0, 14),
        MOON("Mesečina", "Kremen", "quartz moon crystal bel", 0xc5cfff, Blocks.QUARTZ_BLOCK,0, Blocks.QUARTZ_BLOCK,2, Blocks.CONCRETE,11, 3),
        TIDE("Atlantida", "Prizmarin", "prismarine sea ocean morje", 0x69dfd1, Blocks.PRISMARINE,1, Blocks.PRISMARINE,2, Blocks.PRISMARINE,0, 9),
        DWARF("Škratje", "Andezit", "dwarf dwarven mountain gora stone kamen", 0xe3aa68, Blocks.STONE,6, Blocks.STONEBRICK,3, Blocks.STAINED_HARDENED_CLAY,14, 4),
        DUSK("Mrak", "Temni hrast", "dark oak les witch gothic", 0xc8a1e9, Blocks.PLANKS,5, Blocks.LOG2,1, Blocks.PURPUR_BLOCK,0, 10),
        EMBER("Žerjavica", "Opeka", "brick fire red ogenj", 0xe48d6e, Blocks.BRICK_BLOCK,0, Blocks.LOG,0, Blocks.PLANKS,5, 14),
        END("Zmaji", "Purpur", "dragon end purple", 0xe9a4db, Blocks.PURPUR_BLOCK,0, Blocks.PURPUR_PILLAR,0, Blocks.OBSIDIAN,0, 2);

        final String name, material, tags;
        final int color;
        final IBlockState wall, beam, roof, glass, cloth, light, base;
        Theme(String name, String material, String tags, int color, Block wall, int w,
              Block beam, int b, Block roof, int r, int dye) {
            this.name = name;
            this.material = material;
            this.tags = tags;
            this.color = color;
            this.wall = wall.getStateFromMeta(w);
            this.beam = beam.getStateFromMeta(b);
            this.roof = roof.getStateFromMeta(r);
            glass = Blocks.STAINED_GLASS.getStateFromMeta(dye);
            cloth = Blocks.WOOL.getStateFromMeta(dye);
            light = (dye == 3 || dye == 9 || dye == 5 ? Blocks.SEA_LANTERN : Blocks.GLOWSTONE).getDefaultState();
            base = wall == Blocks.PLANKS ? Blocks.COBBLESTONE.getDefaultState() : this.wall;
        }
    }

    enum Group {
        HOME("Domovi"), TOWER("Stolpi"), TRADE("Obrt"), FORT("Obramba"), MAGIC("Svetišča"), TOWN("Mesto");
        final String label;
        Group(String label) { this.label = label; }
    }

    enum Kind {
        COTTAGE(Group.HOME,"Koča", "hiša hišica kuča cottage hut house"),
        LODGE(Group.HOME,"Lovska hiša", "koča hunter lodge cabin house"),
        INN(Group.HOME,"Gostilna", "krčma taverna tavern inn pub"),
        MANOR(Group.HOME,"Dvorec", "graščina villa manor mansion house"),
        HALL(Group.HOME,"Dolga dvorana", "viking longhouse hall"),
        WATCH(Group.TOWER,"Stražni stolp", "guard watchtower tower"),
        MAGE(Group.TOWER,"Čarovniški stolp", "čarovnik wizard witch mage tower"),
        BEACON(Group.TOWER,"Svetilnik", "lighthouse beacon tower stolp"),
        BELL(Group.TOWER,"Zvonik", "bell tower stolp"),
        KEEP(Group.TOWER,"Grajski stolp", "grad keep donjon tower"),
        SMITH(Group.TRADE,"Kovačnica", "kovač smith forge blacksmith"),
        LIBRARY(Group.TRADE,"Knjižnica", "knjige library books"),
        MILL(Group.TRADE,"Mlin na veter", "windmill mlinar"),
        STABLE(Group.TRADE,"Konjušnica", "konji hlev stables horse"),
        BARN(Group.TRADE,"Skedenj", "kmetija barn farm"),
        GATE(Group.FORT,"Mestna vrata", "grad gate gatehouse"),
        WALL(Group.FORT,"Obzidje", "grad wall rampart zid"),
        CASTLE(Group.FORT,"Grad", "castle fortress trdnjava"),
        BARRACKS(Group.FORT,"Vojašnica", "army soldiers barracks"),
        CAMP(Group.FORT,"Predstraža", "camp tabor outpost"),
        CHAPEL(Group.MAGIC,"Kapela", "cerkev church cathedral chapel"),
        SHRINE(Group.MAGIC,"Tempelj", "temple shrine oltar"),
        PORTAL(Group.MAGIC,"Runski lok", "portal arch rune"),
        CRYSTAL(Group.MAGIC,"Kristalni krog", "crystal circle ritual"),
        RUINS(Group.MAGIC,"Ruševine", "ruins ancient"),
        WELL(Group.TOWN,"Vodnjak", "well water voda"),
        MARKET(Group.TOWN,"Tržnica", "trg market stall shop"),
        BRIDGE(Group.TOWN,"Most", "bridge crossing"),
        FOUNTAIN(Group.TOWN,"Fontana", "fountain voda water"),
        GAZEBO(Group.TOWN,"Paviljon", "park gazebo pavilion garden vrt");

        final Group group;
        final String name, tags;
        Kind(Group group, String name, String tags) {
            this.group = group;
            this.name = name;
            this.tags = tags;
        }
    }

    static final Theme[] THEMES = Theme.values();
    static final Group[] GROUPS = Group.values();
    static final List<Entry> ALL = new ArrayList<>();
    static {
        for (Theme theme : THEMES) {
            for (Kind kind : Kind.values()) { ALL.add(new Entry(theme, kind, ALL.size())); }
        }
    }

    static final class Entry {
        final Theme theme;
        final Kind kind;
        final int id;
        final String search;
        Entry(Theme theme, Kind kind, int id) {
            this.theme = theme;
            this.kind = kind;
            this.id = id;
            search = normalize(kind.name + " " + kind.tags + " " + kind.group.label + " "
                    + theme.name + " " + theme.tags + " " + theme.material);
        }
    }

    private static String normalize(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
    }

    static List<Entry> filter(String query, int theme, int group, Set<Integer> favorites) {
        String[] words = normalize(query.trim()).split("\\s+");
        List<Entry> result = new ArrayList<>();
        next: for (Entry e : ALL) {
            if (theme >= 0 && e.theme.ordinal() != theme || group >= 0 && e.kind.group.ordinal() != group
                    || favorites != null && !favorites.contains(e.id)) { continue; }
            for (String word : words) { if (!e.search.contains(word)) { continue next; } }
            result.add(e);
        }
        return result;
    }

    private Catalogue() {}
}
