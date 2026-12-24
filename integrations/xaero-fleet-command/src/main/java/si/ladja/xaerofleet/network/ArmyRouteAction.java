package si.ladja.xaerofleet.network;

import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import si.ladja.xaerofleet.integration.ArmyGround;
import si.ladja.xaerofleet.integration.CnpcArmyBridge;

/**
 * v0.1.17 (wire 0.6.3-armies): a move with a place of its own for every army or flag: destination, the way the
 * formation faces there, the width of its front, and whether it is one more point after the present march.
 * No identity or authority in the payload; every entry gets an independent server result.
 */
public final class ArmyRouteAction implements IMessage {
    public static final int MAX=16;
    private static final PacketRate RATE=new PacketRate(100);
    public static final class Entry {
        public final String name;
        /** The flag the player picked, NaN for the whole army; destination; yaw (NaN = as it comes); front in blocks (0 = automatic). */
        public final double flagX,flagZ,x,z,yaw,front;
        public Entry(String name,double flagX,double flagZ,double x,double z,double yaw,double front){
            this.name=name;this.flagX=flagX;this.flagZ=flagZ;this.x=x;this.z=z;this.yaw=yaw;this.front=front;
        }
        private boolean bad(){
            return name==null || name.isEmpty() || name.length()>64 || Double.isNaN(flagX)!=Double.isNaN(flagZ)
                    || !Double.isNaN(flagX) && (!coord(flagX) || !coord(flagZ)) || !coord(x) || !coord(z)
                    || !Double.isNaN(yaw) && !(Math.abs(yaw)<=360) || !(front>=0 && front<=1000);
        }
    }
    public List<Entry> entries=Collections.emptyList();
    public int dimension,shape;
    public double speed;
    public boolean engage,append;
    public ArmyRouteAction(){}
    public ArmyRouteAction(List<Entry> entries,int dimension,int shape,double speed,boolean engage,boolean append){
        this.entries=Collections.unmodifiableList(new ArrayList<>(entries));this.dimension=dimension;this.shape=shape;
        this.speed=speed;this.engage=engage;this.append=append;validate();
    }
    private static boolean coord(double v){return Double.isFinite(v) && Math.abs(v)<=29999984;}
    private void validate(){
        if(entries.isEmpty() || entries.size()>MAX || shape<0 || shape>=ArmyAction.SHAPES.length
                || !Double.isFinite(speed) || speed<0.5 || speed>6)throw new IllegalArgumentException("Invalid army route");
        for(Entry e:entries)if(e.bad())throw new IllegalArgumentException("Invalid army route entry");
    }
    public void toBytes(ByteBuf b){
        validate();b.writeByte(entries.size());
        for(Entry e:entries){
            ArmyMarker.text(b,e.name);
            b.writeDouble(e.flagX).writeDouble(e.flagZ).writeDouble(e.x).writeDouble(e.z).writeFloat((float)e.yaw).writeFloat((float)e.front);
        }
        b.writeInt(dimension).writeByte(shape).writeDouble(speed).writeBoolean(engage).writeBoolean(append);
    }
    public void fromBytes(ByteBuf b){
        try {
            int n=b.readUnsignedByte();
            if(n<1 || n>MAX)throw new IllegalArgumentException("Army route bound");
            List<Entry> in=new ArrayList<>();
            for(int i=0;i<n;i++)in.add(new Entry(ArmyMarker.text(b),b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble(),b.readFloat(),b.readFloat()));
            entries=Collections.unmodifiableList(in);dimension=b.readInt();shape=b.readUnsignedByte();speed=b.readDouble();
            engage=b.readBoolean();append=b.readBoolean();validate();
            if(b.isReadable())throw new IllegalArgumentException("Army route trailing bytes");
        }catch(IndexOutOfBoundsException ex){throw new IllegalArgumentException("Truncated army route",ex);}
    }
    public static final class Handler implements IMessageHandler<ArmyRouteAction,IMessage> {
        public IMessage onMessage(ArmyRouteAction m,MessageContext context){
            EntityPlayerMP p=context.getServerHandler().player;
            synchronized(RATE){if(!RATE.allow(p))return null;}
            p.getServerWorld().addScheduledTask(()->handle(p,m));return null;
        }
        private static void handle(EntityPlayerMP p,ArmyRouteAction m){
            if(p.getServer()==null || p.getServer().getPlayerList().getPlayerByUUID(p.getUniqueID())!=p)return;
            CnpcArmyBridge bridge=CnpcArmyBridge.discover();
            CommandFeedback out;
            if(!bridge.isAvailable() || m.dimension!=p.dimension)out=new CommandFeedback(false,0,m.entries.size(),"army_integration_unavailable");
            else {
                int accepted=0,rejected=0;String reason="",refused="";
                for(Entry e:m.entries){
                    BlockPos ground=ArmyGround.resolve(p.getServerWorld(),e.x,e.z);
                    CommandFeedback f=ground==null?new CommandFeedback(false,0,1,"Army target needs safe ground within "+ArmyGround.SEARCH+" blocks")
                            :bridge.route(p.getServer(),p.getUniqueID(),e.name,p.dimension,e.flagX,e.flagZ,e.x,ground.getY(),e.z,
                                    m.shape==0 && !bridge.supportsRoutes()?"freeforall":ArmyAction.SHAPES[m.shape],m.speed,m.engage?"engage":"passive",e.yaw,e.front,m.append);
                    accepted+=f.acceptedCount;rejected+=f.rejectedCount;reason=f.reason;
                    if(f.rejectedCount>0)refused=f.reason;
                }
                out=new CommandFeedback(rejected==0,accepted,rejected,rejected>0?refused:reason);
            }
            FleetNetwork.CHANNEL.sendTo(new ArmyFeedback(out),p);
        }
    }
}
