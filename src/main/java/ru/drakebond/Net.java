package ru.drakebond;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.*;
import java.util.function.Supplier;

final class Net {
    static final int OPEN=0, SAVE=1, SYNC=2;
    static final int OK=0, AWAY=1, BUSY=2, STALE=3, INVALID=4;
    private static final String VERSION="21";
    static final SimpleChannel CH=NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"main"),()->VERSION,
        NetworkRegistry.acceptMissingOr(VERSION),NetworkRegistry.acceptMissingOr(VERSION));
    private Net(){}
    static void init() {
        Sigils.register();
        Orders.register();
        CH.registerMessage(0,Request.class,Request::write,Request::read,Net::server,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(1,View.class,View::write,View::read,Net::client,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private static int[] readRanks(FriendlyByteBuf b) {
        int[] r=new int[Rules.SLOTS];
        for(int i=0;i<r.length;i++)r[i]=b.readUnsignedByte();
        return r;
    }
    record Request(UUID id,int action,int revision,int[] build) {
        void write(FriendlyByteBuf b){
            b.writeUUID(id);b.writeByte(action);b.writeInt(revision);
            if(action==SAVE)for(int v:build)b.writeByte(v);
        }
        static Request read(FriendlyByteBuf b){
            UUID u=b.readUUID();int a=b.readUnsignedByte(),rev=b.readInt();
            return new Request(u,a,rev,a==SAVE?readRanks(b):new int[0]);
        }
    }
    record View(UUID id,int action,int result,int revision,int xp,int[] build,int kills,int assists,
                long metres,int combat,float attack,float armor,float hp,float max,float fly,int growth) {
        int level(){return Rules.level(xp);}
        void write(FriendlyByteBuf b){
            b.writeUUID(id);b.writeByte(action);b.writeByte(result);b.writeInt(revision);b.writeInt(xp);
            for(int i:build)b.writeByte(i);
            b.writeInt(kills);b.writeInt(assists);b.writeLong(metres);b.writeByte(combat);
            b.writeFloat(attack);b.writeFloat(armor);b.writeFloat(hp);b.writeFloat(max);b.writeFloat(fly);b.writeByte(growth);
        }
        static View read(FriendlyByteBuf b){
            return new View(b.readUUID(),b.readUnsignedByte(),b.readUnsignedByte(),b.readInt(),b.readInt(),readRanks(b),
                b.readInt(),b.readInt(),b.readLong(),b.readUnsignedByte(),b.readFloat(),b.readFloat(),b.readFloat(),
                b.readFloat(),b.readFloat(),b.readUnsignedByte());
        }
    }
    private static final WeakHashMap<ServerPlayer,Long> LIMITS=new WeakHashMap<>();
    private static void server(Request req,Supplier<NetworkEvent.Context> context){
        var ctx=context.get();
        ServerPlayer p=ctx.getSender();
        if(p!=null)ctx.enqueueWork(()->{
            if(req.action>SYNC || p.isRemoved())return;
            long time=p.serverLevel().getGameTime();
            if(Objects.equals(LIMITS.put(p,time),time) && req.action!=SAVE)return;
            View view=handle(p,req);
            CH.send(PacketDistributor.PLAYER.with(()->p),view);
            if(view.result()!=AWAY)Sigils.menu(p,req.id,"");
        });
        ctx.setPacketHandled(true);
    }
    static View handle(ServerPlayer p,Request req) {
        if(!(p.serverLevel().getEntity(req.id) instanceof EndDrake d) || !Drakebond.pet(d)
                || !p.isAlive() || p.isSpectator() || !d.isTamedFor(p)
                || (p.getVehicle()!=d && p.distanceToSqr(d)>144))
            return new View(req.id,req.action,AWAY,0,0,new int[9],0,0,0,0,0,0,0,0,0,0);
        var t=Drakebond.data(d);
        int xp=Drakebond.xp(t);
        int rev=t.getInt("Revision");
        int lock=Drakebond.combat(d,t);
        int result=OK;
        if(req.action==SAVE) {
            if(req.revision!=rev)result=STALE;
            else if(lock>0)result=BUSY;
            else if(!Rules.valid(req.build,Rules.level(xp)))result=INVALID;
            else {
                Drakebond.apply(d,req.build,true);
                t.putIntArray("Ranks",req.build.clone());
                t.putInt("Revision",++rev);
            }
        }
        return new View(req.id,req.action,result,rev,xp,Drakebond.ranks(t),t.getInt("Kills"),t.getInt("Assists"),
            (long)t.getDouble("Flight"),lock,(float)d.getAttributeValue(Attributes.ATTACK_DAMAGE),
            (float)d.getAttributeValue(Attributes.ARMOR),d.getHealth(),d.getMaxHealth(),
            (float)d.getAttributeValue(Attributes.FLYING_SPEED),Math.round(100*d.getAgeProgress()));
    }
    private static void client(View v,Supplier<NetworkEvent.Context> context) {
        var ctx=context.get();
        ctx.enqueueWork(()->Client.receive(v));
        ctx.setPacketHandled(true);
    }
}
