package noppes.npcs.rework.nav;

import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.WalkNodeProcessor;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;

/**
 * M5.11 (S14b): node procesor kopenskega NPC-ja. Od {@link WalkNodeProcessor} se razlikuje samo
 * med {@link #beginMemo()} in {@link #endMemo()}: tam si posamezno oceno
 * {@link #getPathNodeType(IBlockAccess, int, int, int)} zapomni po poziciji.
 *
 * <p>Zakaj je to enako originalu (Forge 14.23.5.2847): posamezna ocena je odvisna od sveta,
 * pozicije in polja {@code currentEntity} (Forge kavelj {@code getAiPathNodeType}). Pomnjenje je
 * vklopljeno samo za cas enega {@code PathNavigateGround.isDirectPathBetweenPoints}; tam vse ocene
 * pridejo iz kvadrne {@code getPathNodeType(..., entity, sizeX, ...)}, ki {@code currentEntity}
 * sama nastavi na entiteto navigatorja, svet je {@code navigator.world} in se med klicem ne
 * spremeni (ena nit, brez postavljanja blokov). Preslikave vrat in tirnic so v kvadrni zanki,
 * izven pomnjene metode, torej se izvedejo kot v originalu. Iskanje poti ({@code PathFinder},
 * {@code ChunkCache}) tece izven tega okna in pomnilnika ne vidi.
 *
 * <p>Pomnjena metoda ne klice sama sebe ({@code getPathNodeTypeRaw}, {@code checkNeighborBlocks}),
 * zato pomnilnik ne vsebuje vmesnih izidov.
 */
public class RwWalkNodeProcessor extends WalkNodeProcessor {
    private final NodeTypeMemo<PathNodeType> memo = new NodeTypeMemo<PathNodeType>(256, false);
    private boolean active;
    /** M5.17: v preverbi se vsaka ocena izracuna in primerja s pomnjeno. */
    private boolean verify;
    private long mismatches;
    private boolean diagonal;

    void setDiagonal(boolean enabled) { this.diagonal = enabled; }

    @Override
    public int findPathOptions(PathPoint[] options, PathPoint current, PathPoint target, float range) {
        int count = super.findPathOptions(options, current, target, range);
        if (!this.diagonal) { return count; }
        // Keep cardinal step/fall/door logic, but subject ALL diagonals (also vanilla's) to
        // the same rule. Rebuild them in vanilla's NW/NE/SW/SE order, without duplicates.
        int kept = 0;
        for (int i = 0; i < count; ++i) {
            PathPoint p = options[i];
            if (p.x == current.x || p.z == current.z) { options[kept++] = p; }
        }
        for (int dz = -1; dz <= 1; dz += 2) {
            for (int dx = -1; dx <= 1; dx += 2) {
                int x = current.x + dx, z = current.z + dz;
                if (!this.safeDiagonal(current, dx, dz)) { continue; }
                PathPoint next = this.openPoint(x, current.y, z);
                if (!next.visited && next.distanceTo(target) < range) {
                    next.nodeType = PathNodeType.WALKABLE;
                    next.costMalus = 0.0F;
                    options[kept++] = next;
                }
            }
        }
        return kept;
    }

    /**
     * Conservative swept rectangle of the FULL hitbox, not a ray or a shrunken box.
     * Only level, fully supported, zero-penalty WALKABLE air volumes get new edges.
     * A rectangle is a superset of the diagonal sweep, so it may reject a usable edge;
     * cardinal vanilla paths remain available. No door remapping can hide a door here.
     */
    private boolean safeDiagonal(PathPoint from, int dx, int dz) {
        int x = from.x, y = from.y, z = from.z;
        if (!this.walkable(x, y, z) || !this.walkable(x + dx, y, z)
                || !this.walkable(x, y, z + dz) || !this.walkable(x + dx, y, z + dz)) { return false; }
        double half = this.entity.width / 2.0D;
        double cx = x + this.entitySizeX / 2.0D, cz = z + this.entitySizeZ / 2.0D;
        AxisAlignedBB box = new AxisAlignedBB(cx - half + Math.min(0, dx), y,
                cz - half + Math.min(0, dz), cx + half + Math.max(0, dx),
                y + this.entity.height, cz + half + Math.max(0, dz));
        int minX = MathHelper.floor(box.minX + 1.0E-7D), maxX = MathHelper.ceil(box.maxX - 1.0E-7D) - 1;
        int minZ = MathHelper.floor(box.minZ + 1.0E-7D), maxZ = MathHelper.ceil(box.maxZ - 1.0E-7D) - 1;
        // Scalar Forge hooks must see the same entity as the vanilla full-volume evaluator.
        this.currentEntity = this.entity;
        try {
            for (int bx = minX; bx <= maxX; ++bx) {
                for (int bz = minZ; bz <= maxZ; ++bz) {
                    BlockPos below = new BlockPos(bx, y - 1, bz);
                    if (!this.blockaccess.getBlockState(below).isFullCube()) { return false; }
                    for (int by = y; by < MathHelper.ceil(box.maxY); ++by) {
                        BlockPos pos = new BlockPos(bx, by, bz);
                        IBlockState state = this.blockaccess.getBlockState(pos);
                        PathNodeType type = this.getPathNodeType(this.blockaccess, bx, by, bz);
                        if (type != (by == y ? PathNodeType.WALKABLE : PathNodeType.OPEN)
                                || this.entity.getPathPriority(type) != 0.0F
                                || state.getMaterial() != Material.AIR) { return false; }
                        AxisAlignedBB collision = state.getCollisionBoundingBox(this.blockaccess, pos);
                        if (collision != null && collision.offset(pos).intersects(box)) { return false; }
                    }
                }
            }
            return true;
        } finally {
            this.currentEntity = null;
        }
    }

    private boolean walkable(int x, int y, int z) {
        PathNodeType type = this.getPathNodeType(this.blockaccess, x, y, z, this.entity,
                this.entitySizeX, this.entitySizeY, this.entitySizeZ, this.canOpenDoors, this.canEnterDoors);
        return type == PathNodeType.WALKABLE && this.entity.getPathPriority(type) == 0.0F;
    }

    /** Zacetek klica isDirectPathBetweenPoints: prazen pomnilnik, pomnjenje vklopljeno. */
    void beginMemo() {
        this.beginMemo(false);
    }

    /** M5.17: zacetek okna pomnjenja; v preverbi se ocene primerjajo, ne prihranijo. */
    void beginMemo(boolean verifyMode) {
        this.memo.reset();
        this.memo.setMaxCapacity(PathSearchMemo.MAX_SLOTS);
        this.active = true;
        this.verify = verifyMode;
    }

    /** Konec klica: pomnjenje izklopljeno, pomnilnik prazen. */
    void endMemo() {
        this.active = false;
        this.verify = false;
        this.memo.reset();
    }

    long memoMismatches() {
        return this.mismatches;
    }

    long memoLookups() {
        return this.memo.lookups();
    }

    long memoMisses() {
        return this.memo.misses();
    }

    @Override
    public PathNodeType getPathNodeType(IBlockAccess blockaccessIn, int x, int y, int z) {
        if (!this.active) {
            return super.getPathNodeType(blockaccessIn, x, y, z);
        }
        PathNodeType type = this.memo.get(x, y, z);
        if (this.verify) {
            PathNodeType fresh = super.getPathNodeType(blockaccessIn, x, y, z);
            if (type == null) {
                this.memo.put(x, y, z, fresh);
            } else if (type != fresh) {
                ++this.mismatches;
            }
            return fresh;
        }
        if (type == null) {
            type = super.getPathNodeType(blockaccessIn, x, y, z);
            this.memo.put(x, y, z, type);
        }
        return type;
    }
}
