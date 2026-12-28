package noppes.npcs.rework.staffs.client;

import net.minecraft.entity.Entity;
import net.minecraft.network.PacketBuffer;
import noppes.npcs.rework.staffs.Spell;

/** Which looks belong to which spell. */
final class Shows {
    private Shows() { }

    /** @param ready blades that were forged  @return null when there is nothing to see besides the one who holds it */
    static Show of(Spell k, int id, Entity e, PacketBuffer b, int ready) {
        switch (k) {
            case SPLINTERS: return new WoodShow.Splinters(id, e, b);
            case BRIAR: return new Earth.Roots(id, e, b);
            case HORNETS: return new WoodShow.Hornets(id, e, b);
            case BLOSSOM: return new WoodShow.Blossom(id, e, b);
            case FIST: return new WoodShow.Fist(id, e, b);
            case TREE: return new WoodShow.Tree(id, e, b);
            case SKIP: return new StoneShow.Skip(id, e, b);
            case FANGS: return new StoneShow.Fangs(id, e, b);
            case BOULDER: return new Earth.Boulder(id, e, b);
            case BASTION: return new StoneShow.Bastion(id, e, b);
            case FAULT: return new StoneShow.Fault(id, e, b);
            case MOUNTAIN: return new StoneShow.Mountain(id, e, b);
            case SPARK: return new StormShow.Spark(id, e, b);
            case CLAP: return new StormShow.Clap(id, e, b);
            case FORK: return new Metal.Lightning(id, e, b);
            case ROD: return new StormShow.Rod(id, e, b);
            case STRIDE: return new StormShow.Stride(id, e, b);
            case CLOUD: return new StormShow.Cloud(id, e, b);
            case RETURN: return new IronShow.Return(id, e, b);
            case LODESTONE: return new IronShow.Lodestone(id, e, b);
            case BLADES: return new Metal.Blades(id, e, ready);
            case SHACKLES: return new IronShow.Shackles(id, e, b);
            case WHEEL: return new IronShow.Wheel(id, e, b);
            case GIANT: return new IronShow.Giant(id, e, b);
            case SUNBURST: return new SunShow.Sunburst(id, e, b);
            case HALO: return new SunShow.Halo(id, e, b);
            case SUN: return new Metal.Sun(id, e, b);
            case MIDAS: return new SunShow.Midas(id, e, b);
            case PHOENIX: return new SunShow.Phoenix(id, e, b);
            case NOON: return new SunShow.Noon(id, e, b);
            case SHARD: return new LightShow.Shard(id, e, b);
            case FACETS: return new LightShow.Facets(id, e, b);
            case GARDEN: return new LightShow.Garden(id, e, b);
            case LATTICE: return new LightShow.Lattice(id, e, b);
            case BRILLIANT: return new LightShow.Brilliant(id, e, b);
            case COIN: return new JadeShow.Coin(id, e, b);
            case MIRROR: return new Light.Mirror(id, e, b);
            case TRADE: return new JadeShow.Trade(id, e, b);
            case WHIRL: return new JadeShow.Whirl(id, e, b);
            case TROUPE: return new JadeShow.Troupe(id, e, b);
            case DRAGON: return new JadeShow.Dragon(id, e, b);
            case ICICLES: return new WinterShow.Icicles(id, e, b);
            case ROAD: return new WinterShow.Road(id, e, b);
            case LANCE: return new Dark.Lance(id, e, b);
            case AVALANCHE: return new WinterShow.Avalanche(id, e, b);
            case CROWN: return new WinterShow.Crown(id, e, b);
            case ZERO: return new WinterShow.Zero(id, e, b);
            case ARROW: return new MoonShow.Arrow(id, e, b);
            case VEIL: return new MoonShow.Veil(id, e, b);
            case WARD: return new Light.Ward(id, e, b);
            case STARS: return new MoonShow.Stars(id, e, b);
            case STAG: return new MoonShow.Stag(id, e, b);
            case MOON: return new MoonShow.Moon(id, e, b);
            case SKULL: return new ShadowShow.Skull(id, e, b);
            case HANDS: return new ShadowShow.Hands(id, e, b);
            case REAPING: return new Dark.Reaping(id, e, b);
            case LEASH: return new ShadowShow.Leash(id, e, b);
            case MAW: return new ShadowShow.Maw(id, e, b);
            case HORNED: return new ShadowShow.Horned(id, e, b);
            default: return null;
        }
    }
}
