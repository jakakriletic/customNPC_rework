package noppes.npcs.rework.render;

import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.CustomNpcs;

/**
 * M14.5 (RwGearLodStart > 0): equipment level of detail. A CNPC NPC in the world farther than
 * {@code RwGearLodStart} blocks from the camera is drawn without its held-item layer (mode 1) or
 * without its held-item and armour layers (mode 2). Everything else (model, eyes, other layers,
 * name, arm pose) stays as drawn by the original renderer; nearer NPCs are unchanged. This changes
 * the look (D-033), so it is off by default.
 *
 * <p>Distance is the camera-relative offset the renderer is given, so GUI previews and impostor
 * bakes (drawn at the origin) always keep their equipment. The held-item layer is recognised as a {@link LayerHeldItem} or any layer
 * whose class name ends in {@code HeldItem} (mods such as Armourer's Workshop replace it).
 */
@SideOnly(Side.CLIENT)
public final class GearLod {
    /** Harness statistics (render thread): NPC draws with reduced equipment / layers skipped. */
    public static long farDraws, skippedLayers;

    private GearLod() { }

    /** Whether an NPC drawn at this squared camera distance gets reduced equipment. */
    public static boolean far(double distSq) {
        int start = CustomNpcs.RwGearLodStart;
        return start > 0 && Lod.far(distSq, start);
    }

    /** Whether this layer is left out for a far NPC. */
    public static boolean skips(LayerRenderer<?> layer) {
        if (layer instanceof LayerHeldItem || layer.getClass().getName().endsWith("HeldItem")) { return true; }
        return CustomNpcs.RwGearLodMode >= 2 && layer instanceof LayerArmorBase;
    }
}
