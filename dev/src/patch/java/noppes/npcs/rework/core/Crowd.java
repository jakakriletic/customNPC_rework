package noppes.npcs.rework.core;

import com.google.common.base.Predicate;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.util.ClassInheritanceMultiMap;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import noppes.npcs.LogWriter;

/**
 * M18: {@code Chunk.getEntitiesWithinAABBForEntity} with {@link SectionBoxes} for crowded sections. The result is
 * the same list in the same order (pushing adds up speeds, so the order matters); sections with few entities keep
 * the original loop. Every 1024th search is compared with the original; after a difference the original stays.
 */
public final class Crowd {
    public static final int ORIGINAL = 0;
    public static final int ON = 1;
    public static final int VERIFY = 2;
    static final int MIN = 16;
    static final int SAMPLE = 1024;

    private static int mode = ORIGINAL;
    private static int asked;
    private static volatile boolean distrusted;
    static long compared;
    static long mismatches;

    private Crowd() {
    }

    public static void setMode(int m) {
        mode = m >= ORIGINAL && m <= VERIFY ? m : ORIGINAL;
    }

    public static int mode() {
        return mode;
    }

    public static void reset() {
        compared = 0;
        mismatches = 0;
    }

    public static long compared() {
        return compared;
    }

    public static long mismatches() {
        return mismatches;
    }

    /** From the start of the method. False: the original runs. */
    public static boolean query(ClassInheritanceMultiMap<Entity>[] lists, Entity exclude, AxisAlignedBB box, List<Entity> out,
            Predicate<? super Entity> filter) {
        if (mode == ORIGINAL || distrusted || !CrowdPatch.followed()) {
            return false;
        }
        boolean sample = mode == VERIFY || (++asked & SAMPLE - 1) == 0;
        int from = MathHelper.clamp(MathHelper.floor((box.minY - World.MAX_ENTITY_RADIUS) / 16.0D), 0, lists.length - 1);
        int to = MathHelper.clamp(MathHelper.floor((box.maxY + World.MAX_ENTITY_RADIUS) / 16.0D), 0, lists.length - 1);
        for (int k = from; k <= to; ++k) {
            ClassInheritanceMultiMap<Entity> list = lists[k];
            int size = list.size();
            if (size < MIN || !(list instanceof SectionHolder)) {
                original(list, exclude, box, out, filter);
                continue;
            }
            SectionHolder holder = (SectionHolder) (Object) list;
            SectionBoxes boxes = holder.rwBoxes();
            if (boxes == null) {
                holder.rwBoxes(boxes = new SectionBoxes());
            }
            boolean own = boxes.owner == Thread.currentThread();
            if (own && !sample) {
                boxes.query(holder.rwValues(), exclude, box, out, filter);
                continue;
            }
            if (own) {
                verify(list, holder, boxes, exclude, box);
            }
            original(list, exclude, box, out, filter);
        }
        return true;
    }

    /** M23: the same for {@code Chunk.getEntitiesOfTypeWithinAABB}, by which NPCs look for enemies, friends and players. */
    public static boolean typed(ClassInheritanceMultiMap<Entity>[] lists, Class<? extends Entity> type, AxisAlignedBB box, List<Entity> out,
            Predicate<? super Entity> filter) {
        if (mode == ORIGINAL || distrusted || !CrowdPatch.followed()) {
            return false;
        }
        boolean sample = mode == VERIFY || (++asked & SAMPLE - 1) == 0;
        int from = MathHelper.clamp(MathHelper.floor((box.minY - World.MAX_ENTITY_RADIUS) / 16.0D), 0, lists.length - 1);
        int to = MathHelper.clamp(MathHelper.floor((box.maxY + World.MAX_ENTITY_RADIUS) / 16.0D), 0, lists.length - 1);
        for (int k = from; k <= to; ++k) {
            ClassInheritanceMultiMap<Entity> list = lists[k];
            if (list.isEmpty()) {
                continue;
            }
            SectionBoxes boxes = null;
            if (list.size() >= MIN && list instanceof SectionHolder) {
                SectionHolder holder = (SectionHolder) (Object) list;
                boxes = holder.rwBoxes();
                if (boxes == null) {
                    holder.rwBoxes(boxes = new SectionBoxes());
                }
                if (boxes.owner != Thread.currentThread()) {
                    boxes = null;
                } else if (sample) {
                    verifyTyped(list, holder, boxes, type, box);
                } else {
                    boxes.typed(holder.rwValues(), type, box, out, filter);
                    continue;
                }
            }
            originalTyped(list, type, box, out, filter);
        }
        return true;
    }

    private static void originalTyped(ClassInheritanceMultiMap<Entity> list, Class<? extends Entity> type, AxisAlignedBB box,
            List<Entity> out, Predicate<? super Entity> filter) {
        for (Entity e : list.getByClass(type)) {
            if (e.getEntityBoundingBox().intersects(box) && (filter == null || filter.apply(e))) {
                out.add(e);
            }
        }
    }

    private static void verifyTyped(ClassInheritanceMultiMap<Entity> list, SectionHolder holder, SectionBoxes boxes,
            Class<? extends Entity> type, AxisAlignedBB box) {
        List<Entity> original = new ArrayList<Entity>(), fast = new ArrayList<Entity>();
        originalTyped(list, type, box, original, null);
        boxes.typed(holder.rwValues(), type, box, fast, null);
        judge(original, fast);
    }

    private static void original(ClassInheritanceMultiMap<Entity> list, Entity exclude, AxisAlignedBB box, List<Entity> out,
            Predicate<? super Entity> filter) {
        if (!list.isEmpty()) {
            for (Entity e : list) {
                SectionBoxes.one(e, exclude, box, out, filter);
            }
        }
    }

    private static void verify(ClassInheritanceMultiMap<Entity> list, SectionHolder holder, SectionBoxes boxes,
            Entity exclude, AxisAlignedBB box) {
        List<Entity> original = new ArrayList<Entity>(), fast = new ArrayList<Entity>();
        original(list, exclude, box, original, null);
        boxes.query(holder.rwValues(), exclude, box, fast, null);
        judge(original, fast);
    }

    private static void judge(List<Entity> original, List<Entity> fast) {
        ++compared;
        boolean same = original.size() == fast.size();
        for (int i = 0; same && i < original.size(); ++i) {
            same = original.get(i) == fast.get(i);
        }
        if (!same && ++mismatches <= 5) {
            LogWriter.info("RWFAST crowd mismatch: original=" + original + " fast=" + fast);
        }
        if (!same && mode == ON) {
            distrusted = true;
            LogWriter.error("RWFAST crowd: a box changed unseen, the original search stays until the restart");
        }
    }
}
