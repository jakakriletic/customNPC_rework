package si.ladja.xaerofleet.network;

import io.netty.buffer.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ArmyRoutePacketTest {
    private static ArmyRouteAction.Entry entry(String name,double yaw,double front){return new ArmyRouteAction.Entry(name,Double.NaN,Double.NaN,-32.25,44.5,yaw,front);}
    @Test public void routeRoundTripsAndRefusesBadInput(){
        ArmyRouteAction p=new ArmyRouteAction(Arrays.asList(entry("North",Double.NaN,0),new ArmyRouteAction.Entry("South",5,6,7,8,-90,24)),-1,2,1.5,true,true);
        ByteBuf b=Unpooled.buffer();p.toBytes(b);byte[] valid=new byte[b.readableBytes()];b.getBytes(0,valid);
        ArmyRouteAction q=new ArmyRouteAction();q.fromBytes(b);b.release();
        assertEquals(2,q.entries.size());assertEquals("North",q.entries.get(0).name);assertTrue(Double.isNaN(q.entries.get(0).yaw));assertTrue(Double.isNaN(q.entries.get(0).flagX));
        assertEquals(-32.25,q.entries.get(0).x,0);assertEquals(6,q.entries.get(1).flagZ,0);assertEquals(-90,q.entries.get(1).yaw,0);assertEquals(24,q.entries.get(1).front,0);
        assertEquals(-1,q.dimension);assertEquals(2,q.shape);assertEquals(1.5,q.speed,0);assertTrue(q.engage);assertTrue(q.append);
        for(int n=0;n<valid.length;n++){
            ByteBuf cut=Unpooled.wrappedBuffer(Arrays.copyOf(valid,n));
            try{new ArmyRouteAction().fromBytes(cut);fail("accepted length "+n);}catch(IllegalArgumentException expected){}finally{cut.release();}
        }
        refuse(entry("",0,0));refuse(entry("a",400,0));refuse(entry("a",0,-1));refuse(entry("a",0,Double.NaN));
        refuse(new ArmyRouteAction.Entry("a",1,Double.NaN,0,0,0,0));refuse(new ArmyRouteAction.Entry("a",Double.NaN,Double.NaN,Double.NaN,0,0,0));
    }
    private static void refuse(ArmyRouteAction.Entry e){
        try{new ArmyRouteAction(Collections.singletonList(e),0,0,1,true,false);fail("accepted");}catch(IllegalArgumentException expected){}
    }
    @Test public void soldiersAndRoutesRoundTrip(){
        Map<String,int[]> men=new LinkedHashMap<>();men.put("North",new int[]{12345,1005,-2003,2, 7,-100000,3999,0});
        Map<String,double[]> routes=new LinkedHashMap<>();routes.put("North",new double[]{Double.NaN,10,20,-30,40});
        ByteBuf b=Unpooled.buffer();new ArmyLive(0,100,-200,men,routes).toBytes(b);byte[] valid=new byte[b.readableBytes()];b.getBytes(0,valid);
        ArmyLive q=new ArmyLive();q.fromBytes(b);b.release();
        assertArrayEquals(new int[]{12345,1005,-2003,2},Arrays.copyOf(q.soldiers.get("North"),4));
        assertArrayEquals(new int[]{7,1000-32768},new int[]{q.soldiers.get("North")[4],q.soldiers.get("North")[5]});  // far outside the asked square: kept in range
        assertEquals(5,q.routes.get("North").length);assertTrue(Double.isNaN(q.routes.get("North")[0]));assertEquals(-30,q.routes.get("North")[3],0.6);
        for(int n=0;n<valid.length;n++){
            ByteBuf cut=Unpooled.wrappedBuffer(Arrays.copyOf(valid,n));
            try{new ArmyLive().fromBytes(cut);fail("accepted length "+n);}catch(IllegalArgumentException expected){}finally{cut.release();}
        }
    }
    @Test public void aBigBattleStaysWithinBoundsAndThePayload(){
        Map<String,int[]> men=new LinkedHashMap<>();for(int i=0;i<8;i++)men.put("army"+i,new int[4*400]);
        ByteBuf b=Unpooled.buffer();new ArmyLive(0,0,0,men,Collections.<String,double[]>emptyMap()).toBytes(b);
        assertTrue(b.readableBytes()<32000);
        ArmyLive q=new ArmyLive();q.fromBytes(b);b.release();int n=0;for(int[] v:q.soldiers.values())n+=v.length/4;assertEquals(ArmyLive.MAX_SOLDIERS,n);
    }
    @Test public void requestIsBounded(){
        ByteBuf b=Unpooled.buffer();new ArmyLiveRequest(-5,6,9999).toBytes(b);ArmyLiveRequest q=new ArmyLiveRequest();q.fromBytes(b);b.release();
        assertEquals(-5,q.x);assertEquals(ArmyLiveRequest.MAX_REACH,q.reach);
        ByteBuf bad=Unpooled.buffer().writeInt(0).writeInt(0).writeShort(401);
        try{new ArmyLiveRequest().fromBytes(bad);fail();}catch(IllegalArgumentException expected){}finally{bad.release();}
    }
}
