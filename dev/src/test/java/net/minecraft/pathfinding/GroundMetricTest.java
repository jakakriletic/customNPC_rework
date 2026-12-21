package net.minecraft.pathfinding;

import static org.junit.Assert.*;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.junit.Test;

/** Explicit graph controls for cost, heuristic, malus, range, partial result and node budget. */
public class GroundMetricTest {
    private static class Grid extends NodeProcessor {
        boolean penalty; int expanded; int stop=1000;
        @Override public void init(IBlockAccess w, EntityLiving e) { pointMap.clearMap(); expanded=0; }
        @Override public void postProcess() { }
        @Override public PathPoint getStart() { return openPoint(0,4,0); }
        @Override public PathPoint getPathPointToCoords(double x,double y,double z) { return openPoint((int)x,(int)y,(int)z); }
        @Override public int findPathOptions(PathPoint[] out,PathPoint c,PathPoint goal,float range) {
            ++expanded; int n=0;
            for (int dx=0;dx<=1;++dx) { for (int dz=0;dz<=1;++dz) {
                if (dx+dz==0 || c.x+dx>stop) { continue; }
                PathPoint p=openPoint(c.x+dx,4,c.z+dz);
                p.costMalus=penalty && p.x==1 && p.z==1 ? 8:0;
                if (!p.visited && p.distanceTo(goal)<range) { out[n++]=p; }
            } } return n;
        }
        @Override public PathNodeType getPathNodeType(IBlockAccess w,int x,int y,int z,EntityLiving e,int a,int b,int c,boolean d,boolean f) { return PathNodeType.WALKABLE; }
        @Override public PathNodeType getPathNodeType(IBlockAccess w,int x,int y,int z) { return PathNodeType.WALKABLE; }
    }
    @Test public void costAndHeuristicAreOctileWithCardinalHeight() {
        PathPoint a=new PathPoint(0,4,0);
        assertEquals(Math.sqrt(2),RwPathFinder.groundDistance(a,new PathPoint(1,4,1)),1e-6);
        assertEquals(3,RwPathFinder.groundDistance(a,new PathPoint(1,6,0)),0);
        assertEquals(5+3*(Math.sqrt(2)-1)+2,RwPathFinder.groundDistance(a,new PathPoint(-3,6,5)),1e-6);
    }
    @Test public void diagonalCostAndMalusAreChargedOnceWithoutPenaltyInH() {
        Grid g=new Grid(); RwPathFinder f=new RwPathFinder(g,200,true);
        Path p=f.findPath(null,null,new BlockPos(2,4,2),32);
        assertEquals(2*Math.sqrt(2),p.getFinalPathPoint().totalPathDistance,1e-6);
        assertEquals(3,p.getCurrentPathLength());
        g.penalty=true; p=f.findPath(null,null,new BlockPos(2,4,2),32);
        assertEquals(2+Math.sqrt(2),p.getFinalPathPoint().totalPathDistance,1e-6);
        PathPoint costly=g.openPoint(1,4,1);
        assertEquals(Math.sqrt(2)+8,costly.totalPathDistance,1e-6);
        assertEquals(Math.sqrt(2),costly.distanceToNext,1e-6);
    }
    @Test public void manhattanRangeNotCheaperGStillLimitsDiagonalTravel() {
        Path p=new RwPathFinder(new Grid(),200,true).findPath(null,null,new BlockPos(4,4,4),7);
        assertNotNull(p); assertFalse(p.getFinalPathPoint().equals(new PathPoint(4,4,4)));
        assertTrue(p.getFinalPathPoint().distanceFromOrigin<7);
    }
    @Test public void partialUnreachableAndBudgetRemainBounded() {
        Grid g=new Grid(); g.stop=2;
        Path p=new RwPathFinder(g,200,true).findPath(null,null,new BlockPos(8,4,0),32);
        assertEquals(new PathPoint(2,4,0),p.getFinalPathPoint());
        assertTrue(g.expanded<=199);
        g.stop=0; assertNull(new RwPathFinder(g,200,true).findPath(null,null,new BlockPos(8,4,0),32));
        g=new Grid(); new RwPathFinder(g,200,true).findPath(null,null,new BlockPos(300,4,0),1000);
        assertEquals(199,g.expanded);
    }
}
