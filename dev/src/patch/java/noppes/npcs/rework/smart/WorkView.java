package noppes.npcs.rework.smart;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import si.ladja.npcbaritone.core.Baritone;
import si.ladja.npcbaritone.core.api.work.IWorkContext;
import si.ladja.npcbaritone.forge.Attach;
import si.ladja.npcbaritone.forge.BaritonePathNavigate;
import si.ladja.npcbaritone.forge.work.WorkerInventory;

/**
 * M23: NPC Baritone asks "has he a block to place" several times a tick while he walks, and for every answer it writes down what stands
 * under every creature within 72 blocks; in a battle a tenth of the server's tick. That picture is only for a search. A search takes the
 * tools first, on the server thread, and only then is it made; the short question looks into the pack. The short answers are the same.
 * If the library is not as expected, everything stays as it was.
 */
final class WorkView implements IWorkContext {
    private static Field supplier;
    private static boolean broken;

    private final Asked by;
    private IWorkContext full;

    private WorkView(Asked by) { this.by = by; }

    @SuppressWarnings("unchecked")
    private static void put(EntityNPCInterface npc, Pack pack) throws ReflectiveOperationException {
        if (supplier == null) { Field f = Baritone.class.getDeclaredField("workContext"); f.setAccessible(true); supplier = f; }
        Baritone b = Attach.get(npc);
        Supplier<IWorkContext> was = b == null ? null : (Supplier<IWorkContext>) supplier.get(b);
        if (was == null || was instanceof Asked) { return; }
        b.setWorkContext(new Asked(was, b, npc, pack));
    }

    /** After every registration of the worker, which puts the original back. */
    static void on(EntityNPCInterface npc, Pack pack) {
        if (broken) { return; }
        try { put(npc, pack); } catch (ReflectiveOperationException | LinkageError | RuntimeException e) { broken = true; LogWriter.info("RWSMART the work view of this NPC Baritone stays the original: " + e); }
    }

    private static final class Asked implements Supplier<IWorkContext> {
        private final Supplier<IWorkContext> original;
        private final Baritone baritone;
        private final EntityNPCInterface npc;
        private final Pack pack;
        private IWorkContext last;
        private int lastAt, lastVersion;
        Asked(Supplier<IWorkContext> original, Baritone baritone, EntityNPCInterface npc, Pack pack) { this.original = original; this.baritone = baritone; this.npc = npc; this.pack = pack; }
        /** Half a second old at most and of the same pack: the hands look again at the moment they dig, so nobody falls for it. */
        IWorkContext full() {
            if (last == null || npc.ticksExisted - lastAt > 9 || npc.ticksExisted < lastAt || pack.version != lastVersion) { last = original.get(); lastAt = npc.ticksExisted; lastVersion = pack.version; }
            return last;
        }
        @Override public IWorkContext get() {
            // A way that the game's own AI asked for is one without hands, as in the original.
            if (npc.getNavigator() instanceof BaritonePathNavigate && ((BaritonePathNavigate) npc.getNavigator()).vanillaRequest()) { return null; }
            return new WorkView(this);
        }
    }

    @Override public List<ItemStack> tools() {
        if (full == null) { full = by.full(); }
        return full == null ? Collections.<ItemStack>emptyList() : full.tools();
    }
    @Override public boolean hasThrowaway() { return full != null ? full.hasThrowaway() : new WorkerInventory(by.pack, () -> by.baritone.getSettings().acceptableThrowawayItems.value).hasThrowaway(); }
    @Override public boolean mayBreak(int x, int y, int z, IBlockState state) { return full != null && full.mayBreak(x, y, z, state); }
    @Override public boolean mayPlace(int x, int y, int z) { return full != null && full.mayPlace(x, y, z); }
}
