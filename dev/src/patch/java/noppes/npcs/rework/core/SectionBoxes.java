package noppes.npcs.rework.core;

import com.google.common.base.Predicate;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * M18: the bounding boxes of the entities of one chunk section, side by side in the order of the section's list.
 * A search for neighbours looks at every entity of the section; reading the boxes from the objects costs most of it.
 *
 * <p>The boxes only choose the candidates. Every candidate then goes through the original test on its real box, so
 * the only possible error is a missing candidate. {@code Entity.setEntityBoundingBox} (the only writer of the box)
 * keeps the slot current, a change of the section's list drops the whole copy. What cannot be followed (an entity
 * in two lists, a class with its own box methods, a missing box) gets an endless box and is always a candidate.
 */
public final class SectionBoxes {
    private static final int STRIDE = 6;
    private static final ConcurrentHashMap<Class<?>, Boolean> OWN_BOX = new ConcurrentHashMap<Class<?>, Boolean>();

    /** The world's thread; any other thread uses the original loop and never touches the copy. */
    final Thread owner = Thread.currentThread();
    private Entity[] entities = new Entity[32];
    private double[] boxes = new double[32 * STRIDE];
    private int count;
    private boolean dirty = true;

    /** From {@code Entity.setEntityBoundingBox}. */
    public static void moved(Entity entity, SectionBoxes section, int slot, AxisAlignedBB box) {
        if (section != null && section.holds(entity, slot)) {
            section.write(slot, box);
        }
    }

    /** From {@code add} and {@code remove} of the section's list. */
    public static void changed(SectionBoxes boxes) {
        if (boxes != null && !boxes.dirty) {
            boxes.dirty = true;
            // No reference to a removed entity stays behind.
            Arrays.fill(boxes.entities, 0, boxes.count, null);
            boxes.count = 0;
        }
    }

    private boolean holds(Entity entity, int slot) {
        return this.entities[slot] == entity;
    }

    private void write(int slot, AxisAlignedBB b) {
        double[] a = this.boxes;
        int o = slot * STRIDE;
        if (b == null) {
            this.endless(slot);
            return;
        }
        a[o] = b.minX;
        a[o + 1] = b.maxX;
        a[o + 2] = b.minZ;
        a[o + 3] = b.maxZ;
        a[o + 4] = b.minY;
        a[o + 5] = b.maxY;
    }

    private void endless(int slot) {
        int o = slot * STRIDE;
        for (int i = 0; i < STRIDE; i += 2) {
            this.boxes[o + i] = Double.NEGATIVE_INFINITY;
            this.boxes[o + i + 1] = Double.POSITIVE_INFINITY;
        }
    }

    private void rebuild(List<?> values) {
        int n = values.size();
        if (n > this.entities.length) {
            int size = n + (n >> 1);
            this.entities = new Entity[size];
            this.boxes = new double[size * STRIDE];
        }
        for (int i = 0; i < n; ++i) {
            Entity e = (Entity) values.get(i);
            this.entities[i] = null;
            if (e instanceof SectionMember && !ownBox(e.getClass())) {
                SectionMember m = (SectionMember) e;
                SectionBoxes at = m.rwSection();
                if (at == null || !at.holds(e, m.rwSlot())) {
                    m.rwPlace(this, i);
                    this.write(i, e.getEntityBoundingBox());
                } else {
                    // Listed twice, here or in two sections: only one copy can be kept current.
                    this.endless(i);
                }
            } else {
                this.endless(i);
            }
            this.entities[i] = e;
        }
        this.count = n;
        this.dirty = false;
    }

    /** A subclass with its own box methods may answer with something else than the stored box. */
    static boolean ownBox(Class<?> c) {
        Boolean own = OWN_BOX.get(c);
        if (own == null) {
            own = false;
            for (Class<?> k = c; k != null && k != Entity.class && !own; k = k.getSuperclass()) {
                for (String n : new String[] { "getEntityBoundingBox", "func_174813_aQ" }) {
                    own |= declares(k, n);
                }
                for (String n : new String[] { "setEntityBoundingBox", "func_174826_a" }) {
                    own |= declares(k, n, AxisAlignedBB.class);
                }
            }
            OWN_BOX.put(c, own);
        }
        return own;
    }

    private static boolean declares(Class<?> c, String name, Class<?>... args) {
        try {
            c.getDeclaredMethod(name, args);
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        } catch (LinkageError e) {
            // A method of the class names a missing class: unknown, so not followed.
            return true;
        }
    }

    /** The loop of {@code Chunk.getEntitiesWithinAABBForEntity} over one section. */
    void query(List<?> values, Entity exclude, AxisAlignedBB box, List<Entity> out, Predicate<? super Entity> filter) {
        if (this.dirty) {
            this.rebuild(values);
        }
        double[] a = this.boxes;
        Entity[] es = this.entities;
        double x0 = box.minX, x1 = box.maxX, y0 = box.minY, y1 = box.maxY, z0 = box.minZ, z1 = box.maxZ;
        for (int i = 0, o = 0, n = this.count; i < n; ++i, o += STRIDE) {
            if (a[o] < x1 && a[o + 1] > x0 && a[o + 2] < z1 && a[o + 3] > z0 && a[o + 4] < y1 && a[o + 5] > y0) {
                one(es[i], exclude, box, out, filter);
            }
        }
    }

    /** The loop of {@code Chunk.getEntitiesOfTypeWithinAABB} over one section; the list by class keeps the order of this one. */
    void typed(List<?> values, Class<? extends Entity> type, AxisAlignedBB box, List<Entity> out, Predicate<? super Entity> filter) {
        if (this.dirty) {
            this.rebuild(values);
        }
        double[] a = this.boxes;
        Entity[] es = this.entities;
        double x0 = box.minX, x1 = box.maxX, y0 = box.minY, y1 = box.maxY, z0 = box.minZ, z1 = box.maxZ;
        for (int i = 0, o = 0, n = this.count; i < n; ++i, o += STRIDE) {
            if (a[o] < x1 && a[o + 1] > x0 && a[o + 2] < z1 && a[o + 3] > z0 && a[o + 4] < y1 && a[o + 5] > y0) {
                Entity e = es[i];
                if (type.isInstance(e) && e.getEntityBoundingBox().intersects(box) && (filter == null || filter.apply(e))) {
                    out.add(e);
                }
            }
        }
    }

    /** One entity of the original loop. */
    static void one(Entity entity, Entity exclude, AxisAlignedBB box, List<Entity> out, Predicate<? super Entity> filter) {
        if (entity != null && entity != exclude && entity.getEntityBoundingBox().intersects(box)) {
            if (filter == null || filter.apply(entity)) {
                out.add(entity);
            }
            Entity[] parts = entity.getParts();
            if (parts != null) {
                for (Entity part : parts) {
                    if (part != exclude && part.getEntityBoundingBox().intersects(box) && (filter == null || filter.apply(part))) {
                        out.add(part);
                    }
                }
            }
        }
    }
}
