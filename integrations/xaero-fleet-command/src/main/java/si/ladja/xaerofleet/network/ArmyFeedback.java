package si.ladja.xaerofleet.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import si.ladja.xaerofleet.client.MapToast;

public final class ArmyFeedback implements IMessage {
    private boolean accepted;
    private int ok,refused;
    private String message="";
    public ArmyFeedback(){}
    public ArmyFeedback(CommandFeedback f){accepted=f.accepted;ok=f.acceptedCount;refused=f.rejectedCount;
        message=f.reason==null?"":f.reason.substring(0,Math.min(100,f.reason.length()));}
    public void toBytes(ByteBuf b){b.writeBoolean(accepted).writeByte(ok).writeByte(refused);ArmyMarker.text(b,message);}
    public void fromBytes(ByteBuf b){accepted=b.readBoolean();ok=b.readUnsignedByte();refused=b.readUnsignedByte();message=ArmyMarker.text(b);
        if(ok+refused>16 || b.isReadable())throw new IllegalArgumentException("Army feedback bound");}
    public static final class Handler implements IMessageHandler<ArmyFeedback,IMessage>{
        public IMessage onMessage(ArmyFeedback m,MessageContext c){Minecraft.getMinecraft().addScheduledTask(()->
            MapToast.show(text(m),m.accepted?MapToast.GOOD:MapToast.BAD));return null;}
        /** v0.1.14: one sentence for the player instead of the raw CNPC reply. */
        static String text(ArmyFeedback m){
            String last=si.ladja.xaerofleet.client.ArmyText.reply(m.message);
            if(m.ok+m.refused<=1)return m.accepted?last:"Refused: "+last;
            if(m.refused==0)return m.ok+" armies: order accepted";
            return m.ok+" accepted, "+m.refused+" refused: "+last;
        }
    }
}
