package si.ladja.xaerofleet.client;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ArmyPlanTest {
    private static ArmyPlan.Unit unit(String name,double x,double z,int men){return new ArmyPlan.Unit(name,x,z,men,Double.NaN,Double.NaN);}

    @Test public void placesAreTheOnesTheServerGives(){
        // FormationShape.legion(50, width 10): 10 files, a block more after the fifth; five ranks two apart.
        assertArrayEquals(new double[]{19,8},ArmyPlan.size(0,50,0),1e-9);
        assertEquals(50,ArmyPlan.slots(0,50,0).length);
        assertEquals(50,ArmyPlan.slots(2,50,0).length);
        double[] wide=ArmyPlan.size(0,52,30);assertTrue(wide[0]<=30.5 && wide[0]>28);
        double[] file=ArmyPlan.size(1,40,0);assertTrue(file[0]<file[1]);
        for(int shape=0;shape<3;shape++)for(int n=1;n<90;n+=7){
            Set<String> seen=new HashSet<>();double lo=0,hi=0;
            for(double[] s:ArmyPlan.slots(shape,n,0)){assertTrue(seen.add(Math.round(s[0]*100)+","+Math.round(s[1]*100)));lo=Math.min(lo,s[0]);hi=Math.max(hi,s[0]);}
            if(shape!=2)assertEquals(0,lo+hi,1e-6);
        }
    }
    @Test public void aLineDrawnLeftToRightFacesNorthAndIsSharedByStrength(){
        ArmyPlan.Unit a=unit("a",100,50,30),b=unit("b",-100,50,10);
        ArmyPlan.line(Arrays.asList(a,b),0,-22,0,22,0);
        assertEquals(180,Math.abs(a.yaw),1e-6);assertEquals(a.yaw,b.yaw,0);
        assertTrue("b stands in the west and stays there",b.goalX<a.goalX);
        assertEquals(30,a.front,1e-6);assertEquals(10,b.front,1e-6);
        // The first rank is on the line, the rest behind it (south of it).
        double first=Double.MAX_VALUE;for(double[] g:ArmyPlan.ghosts(a,0)){first=Math.min(first,g[1]);assertTrue(g[1]>-1e-6);}
        assertEquals(0,first,1e-6);
        ArmyPlan.line(Arrays.asList(a,b),0,22,0,-22,0);
        assertEquals("drawn the other way it faces south",0,Math.abs(a.yaw),1e-6);
    }
    @Test public void oneArmyGoesWhereThePlayerClicksAndSeveralStandSideBySide(){
        ArmyPlan.Unit one=unit("a",0,0,40);ArmyPlan.point(Collections.singletonList(one),0,100,30);
        assertEquals(100,one.goalX,0);assertEquals(30,one.goalZ,0);assertTrue(Double.isNaN(one.yaw));assertEquals(0,one.front,0);
        List<ArmyPlan.Unit> many=new ArrayList<>();
        for(int i=0;i<8;i++)many.add(unit("m"+i,(i%4)*30-45,-(i/4)*20,60));
        ArmyPlan.point(many,0,0,300);
        double cx=0,cz=0;for(ArmyPlan.Unit u:many){cx+=u.goalX/8;cz+=u.goalZ/8;assertEquals("they face the way they go",0,u.yaw,3);}
        assertEquals(0,cx,3);assertEquals(300,cz,3);
        for(int i=0;i<many.size();i++)for(int j=0;j<i;j++){
            double near=Double.MAX_VALUE;
            for(double[] p:ArmyPlan.ghosts(many.get(i),0))for(double[] q:ArmyPlan.ghosts(many.get(j),0))near=Math.min(near,Math.hypot(p[0]-q[0],p[1]-q[1]));
            assertTrue("armies "+i+" and "+j+" stand in each other: "+near,near>=3);
        }
        // Whoever stands more to one side stays there.
        assertTrue(many.get(0).goalX<many.get(3).goalX);
    }
    @Test public void carriedArmiesFaceWhereTheWheelTurnedThem(){
        ArmyPlan.Unit one=unit("a",0,0,40);ArmyPlan.point(Collections.singletonList(one),0,100,30,-90);
        assertEquals(100,one.goalX,1e-9);assertEquals(30,one.goalZ,1e-9);assertEquals(-90,one.yaw,1e-9);
        // Facing east two armies stand beside each other from north to south.
        List<ArmyPlan.Unit> two=new ArrayList<>(Arrays.asList(unit("a",0,-20,40),unit("b",0,20,40)));
        ArmyPlan.point(two,0,200,0,-90);
        for(ArmyPlan.Unit u:two)assertEquals(-90,u.yaw,1);
        assertTrue(Math.abs(two.get(0).goalZ-two.get(1).goalZ)>Math.abs(two.get(0).goalX-two.get(1).goalX));
    }
    @Test public void soldiersGlideBetweenTwoAnswers(){
        ArmyField.clear();
        ArmyField.update(0,Collections.singletonMap("a",new int[]{7,0,0,1, 8,1000,0,0}),Collections.<String,double[]>emptyMap(),10000);
        ArmyField.update(0,Collections.singletonMap("a",new int[]{7,20,0,1, 8,3000,0,0}),Collections.singletonMap("A",new double[]{90,5,6}),10250);
        Map<Integer,ArmyField.Man> men=ArmyField.men(0,10250).get("a");long step=ArmyField.step();
        assertEquals(0,men.get(7).atX(10250,step),1e-9);assertEquals(1,men.get(7).atX(10250+step/2,step),0.05);assertEquals(2,men.get(7).atX(10250+step,step),1e-9);
        assertEquals("moved far at once: no gliding over the map",300,men.get(8).atX(10250,step),1e-9);
        assertNotNull(ArmyField.route("a",0));assertNull(ArmyField.route("a",1));assertTrue(ArmyField.men(1,10250).isEmpty());
        assertTrue("old news is not drawn",ArmyField.men(0,20000).isEmpty());
        ArmyField.clear();
    }
}
