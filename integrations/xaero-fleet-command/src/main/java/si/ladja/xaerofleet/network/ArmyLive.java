package si.ladja.xaerofleet.network;

import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import si.ladja.xaerofleet.client.ArmyField;

/** v0.1.17: single soldiers (entity id, x, z in tenths of a block, 0 stands / 1 walks / 2 fights) and routes per army. */
public final class ArmyLive implements IMessage {
    public static final int MAX_SOLDIERS=1200, MAX_ARMIES=128, MAX_POINTS=17;
    public int dimension,x,z;
    /** Four numbers per soldier. */
    public Map<String,int[]> soldiers=Collections.emptyMap();
    /** yaw at the goal (or NaN), then x, z of every point still ahead. */
    public Map<String,double[]> routes=Collections.emptyMap();
    public ArmyLive(){}
    public ArmyLive(int dimension,int x,int z,Map<String,int[]> soldiers,Map<String,double[]> routes){
        this.dimension=dimension;this.x=x;this.z=z;this.soldiers=soldiers;this.routes=routes;
    }
    public void toBytes(ByteBuf b){
        b.writeInt(dimension).writeInt(x).writeInt(z);
        int armies=Math.min(MAX_ARMIES,soldiers.size()),left=MAX_SOLDIERS;
        b.writeByte(armies);
        for(Map.Entry<String,int[]> e:soldiers.entrySet()){
            if(armies--==0)break;
            int[] v=e.getValue();int n=Math.min(left,v.length/4);left-=n;
            ArmyMarker.text(b,e.getKey());b.writeShort(n);
            for(int i=0;i<n;i++)b.writeInt(v[4*i]).writeShort(near(v[4*i+1]-x*10L)).writeShort(near(v[4*i+2]-z*10L)).writeByte(v[4*i+3]);
        }
        int n=Math.min(MAX_ARMIES,routes.size());b.writeByte(n);
        for(Map.Entry<String,double[]> e:routes.entrySet()){
            if(n--==0)break;
            double[] v=e.getValue();int points=Math.min(MAX_POINTS,(v.length-1)/2);
            ArmyMarker.text(b,e.getKey());b.writeFloat((float)v[0]).writeByte(points);
            for(int i=0;i<points;i++)b.writeInt((int)Math.round(v[1+2*i])).writeInt((int)Math.round(v[2+2*i]));
        }
    }
    private static int near(long v){return (int)Math.max(Short.MIN_VALUE,Math.min(Short.MAX_VALUE,v));}
    public void fromBytes(ByteBuf b){
        try {
            dimension=b.readInt();x=b.readInt();z=b.readInt();
            int armies=b.readUnsignedByte(),left=MAX_SOLDIERS;
            if(armies>MAX_ARMIES)throw new IllegalArgumentException("Army live bound");
            Map<String,int[]> men=new LinkedHashMap<>();
            for(int a=0;a<armies;a++){
                String name=ArmyMarker.text(b);int n=b.readUnsignedShort();
                if((left-=n)<0)throw new IllegalArgumentException("Army live soldiers bound");
                int[] v=new int[4*n];
                for(int i=0;i<n;i++){v[4*i]=b.readInt();v[4*i+1]=x*10+b.readShort();v[4*i+2]=z*10+b.readShort();v[4*i+3]=b.readUnsignedByte();}
                men.put(name,v);
            }
            int n=b.readUnsignedByte();
            if(n>MAX_ARMIES)throw new IllegalArgumentException("Army live routes bound");
            Map<String,double[]> ways=new LinkedHashMap<>();
            for(int a=0;a<n;a++){
                String name=ArmyMarker.text(b);double yaw=b.readFloat();int points=b.readUnsignedByte();
                if(points>MAX_POINTS)throw new IllegalArgumentException("Army live points bound");
                double[] v=new double[1+2*points];v[0]=yaw;
                for(int i=0;i<2*points;i++)v[1+i]=b.readInt()+0.5;
                ways.put(name,v);
            }
            if(b.isReadable())throw new IllegalArgumentException("Army live trailing bytes");
            soldiers=men;routes=ways;
        }catch(IndexOutOfBoundsException ex){throw new IllegalArgumentException("Truncated army live",ex);}
    }
    public static final class Handler implements IMessageHandler<ArmyLive,IMessage>{
        public IMessage onMessage(ArmyLive m,MessageContext c){
            Minecraft.getMinecraft().addScheduledTask(()->ArmyField.update(m.dimension,m.soldiers,m.routes,System.currentTimeMillis()));return null;
        }
    }
}
