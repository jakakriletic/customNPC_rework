package noppes.npcs.rework.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * M5.15 (D-031): transformer CNPC reworka. Infrastrukturo (manifest, nalagalni vticnik, imena
 * SRG/MCP) je postavil M5.15, ko je bil transformer prazen; od M5.16 ima poseg
 * {@link CollisionBoxesPatch} v {@code net.minecraft.world.World}, od M5-V.5 se klientski
 * {@link RenderEntitiesPatch} v {@code net.minecraft.client.renderer.RenderGlobal}. Vsi drugi razredi
 * gredo skozi nespremenjeni.
 *
 * <p>Steje razrede, ki so sla skozi, in jih vsakih {@value #REPORT_EVERY} objavi v sistemski
 * lastnosti {@code rwcore.classes}, da jih vidi tudi koda moda (drug nalagalnik razredov).
 */
public class RwTransformer implements IClassTransformer {
    /** Na koliko razredov se osvezi sistemska lastnost in zapise vrstica v dnevnik. */
    public static final int REPORT_EVERY = 512;
    /** The classes this one needs come through here themselves while they load. */
    private static final String OWN = "noppes.npcs.rework.core.";

    private static final Logger LOG = LogManager.getLogger("customnpcs-rework-core");

    private static long seen;
    private static boolean first = true;

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        ++seen;
        if (first) {
            first = false;
            LOG.info(RwCoreMod.MARKER + " transformer aktiven, prvi razred=" + transformedName
                    + " deobf=" + (RwCoreMod.runtimeDeobf() ? 1 : 0));
        }
        if (seen % REPORT_EVERY == 0) {
            System.setProperty(RwCoreMod.PROP_CLASSES, Long.toString(seen));
        }
        if (basicClass != null && !transformedName.startsWith(OWN)) {
            CrowdPatch.watch(transformedName, basicClass);
        }
        if (basicClass != null && CollisionBoxesPatch.TARGET_CLASS.equals(transformedName)) {
            // M18: the same class; each patch leaves the bytes alone when it does not fit.
            return BlockReadsPatch.apply(transformedName, CollisionBoxesPatch.apply(basicClass));
        }
        if (basicClass != null && RenderEntitiesPatch.TARGET_CLASS.equals(transformedName)) {
            return RenderEntitiesPatch.apply(basicClass);
        }
        if (basicClass != null && AnimatedNpcPatch.TARGET_CLASS.equals(transformedName)) {
            return AnimatedNpcPatch.apply(basicClass);
        }
        if (basicClass != null && AnimatedModelPatch.TARGET_CLASS.equals(transformedName)) {
            return AnimatedModelPatch.apply(basicClass);
        }
        if (basicClass != null && CorpseModelPatch.TARGET_CLASS.equals(transformedName)) {
            return CorpseModelPatch.apply(basicClass);
        }
        if (basicClass != null && (RenderCallsPatch.MANAGER.equals(transformedName) || RenderCallsPatch.ARMOR.equals(transformedName))) {
            return RenderCallsPatch.apply(transformedName, basicClass);
        }
        if (basicClass != null && scene(transformedName)) {
            return SceneTapPatch.apply(transformedName, basicClass);
        }
        if (basicClass != null && (BlockReadsPatch.CHUNKS.equals(transformedName)
                || BlockReadsPatch.BLOCKS.equals(transformedName))) {
            return BlockReadsPatch.apply(transformedName, basicClass);
        }
        if (basicClass != null && EntityTablePatch.TARGET_CLASS.equals(transformedName)) {
            return EntityTablePatch.apply(basicClass);
        }
        if (basicClass != null && ItemCapsPatch.TARGET_CLASS.equals(transformedName)) {
            return ItemCapsPatch.apply(basicClass);
        }
        if (basicClass != null && (CrowdPatch.LIST.equals(transformedName) || CrowdPatch.ENTITY.equals(transformedName)
                || CrowdPatch.CHUNK.equals(transformedName))) {
            return CrowdPatch.apply(transformedName, basicClass);
        }
        if (basicClass != null && StaffPatch.TARGET_CLASS.equals(transformedName)) {
            return StaffPatch.apply(basicClass);
        }
        if (basicClass != null && StaffPatch.MAGIC_CLASS.equals(transformedName)) {
            return StaffPatch.quiet(basicClass);
        }
        return basicClass;
    }

    // M17: only compile-time constants here. A call into SceneTapPatch for every class would load that class
    // from inside its own transformation (ClassCircularityError).
    static boolean scene(String name) {
        return SceneTapPatch.GSM.equals(name) || SceneTapPatch.UPLOADER.equals(name) || SceneTapPatch.HELPER.equals(name)
                || SceneTapPatch.ITEM.equals(name) || SceneTapPatch.FORGE.equals(name);
    }

    /** Stevilo razredov, ki so sla skozi (natancno; samo v nalagalniku transformerja). */
    public static long seen() {
        return seen;
    }
}
