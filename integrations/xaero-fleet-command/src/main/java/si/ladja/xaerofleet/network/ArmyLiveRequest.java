package si.ladja.xaerofleet.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import si.ladja.xaerofleet.integration.CnpcArmyBridge;

/** v0.1.17: the soldiers in the part of the map on the screen and the routes of the armies, a few times a second. */
public final class ArmyLiveRequest implements IMessage {
    /** Blocks around the middle of the screen, 0 = routes only (the map is zoomed out too far for soldiers). */
    public static final int MAX_REACH=400;
    private static final PacketRate RATE=new PacketRate(190);
    public int x,z,reach;
    public ArmyLiveRequest(){}
    public ArmyLiveRequest(int x,int z,int reach){this.x=x;this.z=z;this.reach=Math.max(0,Math.min(MAX_REACH,reach));}
    public void toBytes(ByteBuf b){b.writeInt(x).writeInt(z).writeShort(reach);}
    public void fromBytes(ByteBuf b){
        if(b.readableBytes()!=10)throw new IllegalArgumentException("Army live request length");
        x=b.readInt();z=b.readInt();reach=b.readUnsignedShort();
        if(reach>MAX_REACH || Math.abs((long)x)>29999984 || Math.abs((long)z)>29999984)throw new IllegalArgumentException("Army live request");
    }
    public static final class Handler implements IMessageHandler<ArmyLiveRequest,IMessage> {
        public IMessage onMessage(ArmyLiveRequest m,MessageContext context) {
            EntityPlayerMP p=context.getServerHandler().player;
            synchronized(RATE){if(!RATE.allow(p))return null;}
            p.getServerWorld().addScheduledTask(()->{
                if(p.getServer()==null || p.getServer().getPlayerList().getPlayerByUUID(p.getUniqueID())!=p)return;
                CnpcArmyBridge bridge=CnpcArmyBridge.discover();
                FleetNetwork.CHANNEL.sendTo(new ArmyLive(p.dimension,m.x,m.z,
                        m.reach==0?java.util.Collections.emptyMap():bridge.soldiers(p.getServer(),p.getUniqueID(),p.dimension,m.x,m.z,m.reach,ArmyLive.MAX_SOLDIERS),
                        bridge.routes(p.getServer(),p.getUniqueID(),p.dimension)),p);
            });
            return null;
        }
    }
}
