package ru.drakebond;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.*;
import net.minecraftforge.network.*;
import java.util.*;
import static ru.drakebond.Art.*;
import static ru.drakebond.Net.CH;

final class Sigils {
    static final int BUY=1,EQUIP=2,CAST=3,OPEN_CARGO=4,RESET=5;
    static final String[] CD=Arrays.copyOf(new String[]{"BlastUntil","ArcaneUntil","RoarUntil","FlameUntil","FrostUntil","GraceUntil"},COUNT);
    static { for(int i=N;i<COUNT;i++)CD[i]=KEYS[i]+"Until"; }
    static final int RITUAL=100;
    static final int SLOTS=3;
    private static final String[] SLOT_KEYS={"Primary","Secondary","Tertiary"};
    static CompoundTag get(EndDrake d){
        var t=Drakebond.data(d);
        if(!t.contains("Abilities",10))t.put("Abilities",new CompoundTag());
        var a=t.getCompound("Abilities");
        if(d.isServer()&&d.getBreed()!=null)School.of(d).migrate(a);
        return a;
    }
    static int[] ranks(CompoundTag a){
        int[] r=a.getIntArray("Levels");
        return Rules.abilityRanks(r);
    }
    static int slot(CompoundTag a,int s){
        if(s<0||s>=SLOTS)return -1;
        int i=a.getInt(SLOT_KEYS[s])-1;return i>=0&&i<CARGO?i:-1;
    }
    static void slot(CompoundTag a,int s,int i){
        if(s<0||s>=SLOTS||i< -1||i>=CARGO)throw new IllegalArgumentException("Invalid ability slot or page");
        a.putInt(SLOT_KEYS[s],i+1);
    }
    static int[] loadout(CompoundTag a){
        int[] pages=new int[SLOTS];
        for(int s=0;s<SLOTS;s++)pages[s]=slot(a,s);
        return pages;
    }
    // Clicking an occupied slot swaps its contents with the old assignment.
    // Clicking the same skill twice frees that slot. Cargo is always passive.
    static String equip(CompoundTag a,int destination,int page){
        if(destination<0||destination>=SLOTS||page<0||page>=CARGO||ranks(a)[page]==0)
            return "drakebond.status.learn";
        int previous=slot(a,destination);
        for(int s=0;s<SLOTS;s++)if(s!=destination&&slot(a,s)==page){
            slot(a,s,previous);
            break;
        }
        slot(a,destination,previous==page?-1:page);
        a.putInt("Revision",a.getInt("Revision")+1);
        return previous==page?"drakebond.status.cleared":"drakebond.status.equipped";
    }
    static int left(CompoundTag a,String key,long t){
        long dt=a.getLong(key)-t;
        return dt>0&&dt<=12000?(int)dt:0;
    }
    static int lock(CompoundTag a,long tick){return Math.max(left(a,"RitualUntil",tick),left(a,"GlobalUntil",tick));}
    static void register(){
        CH.registerMessage(2,Action.class,Action::write,Action::read,(msg,s)->{
            var ctx=s.get();var p=ctx.getSender();
            if(p!=null)ctx.enqueueWork(()->act(p,msg));
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(3,Book.class,Book::write,Book::read,(msg,s)->{
            var ctx=s.get();ctx.enqueueWork(()->Rider.book(msg));ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(4,Bar.class,Bar::write,Bar::read,(msg,s)->{
            var ctx=s.get();ctx.enqueueWork(()->Rider.bar(msg));ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(5,Flash.class,Flash::write,Flash::read,(msg,s)->{
            var ctx=s.get();ctx.enqueueWork(()->Aura.accept(msg));ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    record Action(UUID id,int op,int index,int value,int rev){
        // CAST has no menu revision. Carry the visible target id in that integer.
        static Action cast(UUID id,int slot,int target){return new Action(id,CAST,slot,0,target);}
        void write(FriendlyByteBuf b){b.writeUUID(id);b.writeByte(op);b.writeByte(index);b.writeByte(value);b.writeInt(rev);}
        static Action read(FriendlyByteBuf b){return new Action(b.readUUID(),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),b.readInt());}
    }
    record Ingredient(Item icon,String key,int count,int stock){}
    record Page(int rank,int level,int seconds,int cd,Ingredient[] recipe,int[] gates){
        boolean enough(){for(var c:recipe)if(c.stock<c.count)return false;return true;}
    }
    record Book(UUID id,School school,int revision,int[] slots,Page[] pages,int ritual,boolean blocks,boolean autoBreak,boolean auto,boolean broken,String notice) {
        int assigned(int page){
            for(int s=0;s<SLOTS;s++)if(slots[s]==page)return s;
            return -1;
        }
        void write(FriendlyByteBuf b){
            b.writeUUID(id);b.writeByte(school.ordinal());b.writeInt(revision);
            for(int s=0;s<SLOTS;s++)b.writeByte(slots[s]);
            b.writeInt(ritual);b.writeBoolean(blocks);b.writeBoolean(autoBreak);b.writeBoolean(auto);b.writeBoolean(broken);b.writeUtf(notice,180);
            for(var p:pages){
                b.writeByte(p.rank);b.writeByte(p.level);b.writeShort(p.seconds);b.writeShort(p.cd);
                for(int gate:p.gates)b.writeByte(gate);
                b.writeByte(p.recipe.length);
                for(var c:p.recipe){ b.writeVarInt(Item.getId(c.icon));b.writeUtf(c.key,120);b.writeByte(c.count);b.writeByte(c.stock); }
            }
        }
        static Book read(FriendlyByteBuf b){
            var id=b.readUUID();School school=School.byId(b.readUnsignedByte());
            int rev=b.readInt();
            int[] slots=new int[SLOTS];
            for(int s=0;s<SLOTS;s++)slots[s]=b.readByte();
            int rit=b.readInt();
            boolean blocks=b.readBoolean(),autoB=b.readBoolean(),auto=b.readBoolean(),broken=b.readBoolean();String notice=b.readUtf(180);
            Page[] pages=new Page[N];
            for(int i=0;i<N;i++){
                int rank=b.readUnsignedByte(),level=b.readUnsignedByte(),sec=b.readUnsignedShort(),cd=b.readUnsignedShort();
                int[] gates={b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte()};
                Ingredient[] recipe=new Ingredient[b.readUnsignedByte()];
                for(int j=0;j<recipe.length;j++)recipe[j]=new Ingredient(Item.byId(b.readVarInt()),b.readUtf(120),b.readUnsignedByte(),b.readUnsignedByte());
                pages[i]=new Page(rank,level,sec,cd,recipe,gates);
            }
            return new Book(id,school,rev,slots,pages,rit,blocks,autoB,auto,broken,notice);
        }
    }
    record Quick(int spell,int rank,int remaining){
        boolean usable(){return spell>=0 && spell<COUNT && spell!=CARGO && rank>=2;}
    }
    record Bar(int id,Quick[] slots,int ritual,boolean pvp,boolean friends){
        void write(FriendlyByteBuf b){
            b.writeInt(id);
            for(int s=0;s<SLOTS;s++){
                var q=slots[s];
                b.writeByte(q.spell);b.writeByte(q.rank);b.writeShort(q.remaining);
            }
            b.writeShort(ritual);b.writeBoolean(pvp);b.writeBoolean(friends);
        }
        static Bar read(FriendlyByteBuf b){
            int id=b.readInt();
            Quick[] slots=new Quick[SLOTS];
            for(int s=0;s<SLOTS;s++)slots[s]=new Quick(b.readByte(),b.readUnsignedByte(),b.readUnsignedShort());
            return new Bar(id,slots,b.readUnsignedShort(),b.readBoolean(),b.readBoolean());
        }
    }
    record Flash(int dragon,int spell,int rank,int type,Vec3 pos,Vec3 vec){
        void write(FriendlyByteBuf b){
            b.writeInt(dragon);b.writeByte(spell);b.writeByte(rank);b.writeByte(type);
            b.writeDouble(pos.x);b.writeDouble(pos.y);b.writeDouble(pos.z);
            b.writeFloat((float)vec.x);b.writeFloat((float)vec.y);b.writeFloat((float)vec.z);
        }
        static Flash read(FriendlyByteBuf b){
            return new Flash(b.readInt(),b.readByte(),b.readByte(),b.readByte(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),new Vec3(b.readFloat(),b.readFloat(),b.readFloat()));
        }
    }
    static boolean accepts(ServerPlayer p){
        // A rider may already have disconnected, or be a Forge player without a network channel.
        if(p.connection==null)return false;
        var link=p.connection.connection;
        return link.isConnected() && (link.isMemoryConnection()||CH.isRemotePresent(link));
    }
    static void fx(ru.drakebond.legacy.dragon.TameableDragon d,int i,int rank,int type,Vec3 pos,Vec3 vec){
        var msg=new Flash(d.getId(),i,rank,type,pos,vec);
        for(var p:((ServerLevel)d.level()).players())
            if((p.distanceToSqr(pos)<4096 || d.getControllingPassenger()==p) && accepts(p))CH.send(PacketDistributor.PLAYER.with(()->p),msg);
    }
    static void sendBar(EndDrake d,ServerPlayer p){
        if(!accepts(p))return;
        var a=get(d);int[] r=ranks(a);
        School school=School.of(d);
        long now=d.level().getGameTime();
        Quick[] slots=new Quick[SLOTS];
        int shared=lock(a,now);
        for(int s=0;s<SLOTS;s++){
            int page=slot(a,s),spell=school.spell(page);
            slots[s]=page<0?new Quick(-1,0,0):new Quick(spell,r[page],Math.max(left(a,CD[spell],now),shared));
        }
        CH.send(PacketDistributor.PLAYER.with(()->p),new Bar(d.getId(),slots,
            left(a,"RitualUntil",now),config.hurtOtherPlayers,config.friendlyFire));
    }
    static void menu(ServerPlayer p,UUID id,String notice){
        if(!(p.serverLevel().getEntity(id) instanceof EndDrake d)|| !Drakebond.pet(d)||!d.isTamedFor(p))return;
        var a=get(d);int[] r=ranks(a);long t=d.level().getGameTime();
        School school=School.of(d);
        Page[] pages=new Page[N];
        for(int i=0;i<N;i++){
            int spell=school.spell(i);
            Spec spec=Art.spec(d,spell);Tier next=spec.tiers().get(Math.min(2,r[i]));
            var list=r[i]==3?List.<Cost>of():next.cost();
            Payment pay=new Payment(p,list); Ingredient[] recipe=new Ingredient[list.size()];
            for(int j=0;j<list.size();j++)recipe[j]=new Ingredient(pay.samples[j],list.get(j).key(),list.get(j).count(),pay.have[j]);
            pages[i]=new Page(r[i],next.level(),spec.seconds(),i==CARGO?0:left(a,CD[spell],t),recipe,
                    spec.tiers().stream().mapToInt(Tier::level).toArray());
        }
        CH.send(PacketDistributor.PLAYER.with(()->p),new Book(id,school,a.getInt("Revision"),loadout(a),pages,
            left(a,"RitualUntil",t),config.breakBlocks,config.autoBreakBlocks,config.autoCast,broken,notice));
    }
    private static final Map<ServerPlayer,Long> cooldown=new WeakHashMap<>();
    static void act(ServerPlayer p,Action msg){
        if(!p.isAlive()||p.isSpectator()||p.isRemoved()||msg.op<1||msg.op>RESET || p.containerMenu!=p.inventoryMenu)return;
        long now=p.serverLevel().getGameTime();
        if(Objects.equals(cooldown.put(p,now),now))return;
        if(!(p.serverLevel().getEntity(msg.id) instanceof EndDrake d)||!Drakebond.pet(d)||!d.isTamedFor(p)
          ||(p.getVehicle()!=d&&p.distanceToSqr(d)>144))return;
        if(msg.op==RESET){
            if(!p.isCreative()||p.gameMode.getGameModeForPlayer()!=net.minecraft.world.level.GameType.CREATIVE)return;
            var a=get(d);
            int count=clearEquipped(a,School.of(d));
            if(count>0){
                SpellEngine.resetBreath(d);
                Drakebond.data(d).remove("RestAt");
            }
            String message=count>0?"drakebond.reset.done":"drakebond.reset.empty";
            SpellEngine.say(p,message);
            if(d.getControllingPassenger()==p)sendBar(d,p);
            CH.send(PacketDistributor.PLAYER.with(()->p),Net.handle(p,new Net.Request(d.getUUID(),Net.SYNC,0,null)));
            menu(p,d.getUUID(),message);
            return;
        }
        if(msg.op==OPEN_CARGO){
            CargoMenu.open(p,d);
            return;
        }
        if(msg.op==CAST){
            if(msg.index<0||msg.index>=SLOTS||d.getControllingPassenger()!=p)return;
            SpellEngine.manual(p,d,msg.index,msg.rev);
            sendBar(d,p);return;
        }
        String report=modify(d,p,msg);
        menu(p,msg.id,report);
        if(d.getControllingPassenger()==p)sendBar(d,p);
    }
    // The client cannot request arbitrary spell IDs, a ritual reset or a new rank.
    static int clearEquipped(CompoundTag a,School school){
        int count=0;
        int[] ranks=ranks(a);
        for(int s=0;s<SLOTS;s++){
            int page=slot(a,s);
            if(page<0||ranks[page]<1)continue;
            a.remove(CD[school.spell(page)]);
            count++;
        }
        if(count>0)a.remove("GlobalUntil");
        return count;
    }
    static String modify(EndDrake d,ServerPlayer p,Action msg){
        CompoundTag a=get(d);int i=msg.index,rev=a.getInt("Revision");
        int[] r=ranks(a);long t=d.level().getGameTime();
        if(i<0||i>=N||rev!=msg.rev)return "drakebond.status.refresh";
        if(Drakebond.combat(d,Drakebond.data(d))>0)return "drakebond.status.wait";
        if(msg.op==EQUIP)return equip(a,msg.value,i);
        if(msg.op!=BUY||broken||r[i]>=3||r[i]!=msg.value)return "drakebond.status.locked";
        if(left(a,"RitualUntil",t)>0)return "drakebond.status.ritual";
        int spell=School.of(d).spell(i);
        Tier tier=spec(d,spell).tiers().get(r[i]);
        if(Rules.level(Drakebond.xp(Drakebond.data(d)))<tier.level())return "drakebond.status.level";
        if(!new Payment(p,tier.cost()).pay())return "drakebond.status.cost";
        r[i]++;
        a.putIntArray("Levels",r);a.putInt("Revision",rev+1);a.putLong("RitualUntil",t+RITUAL);
        fx(d,spell,r[i],0,d.position(),Vec3.ZERO);
        if(!d.isSilent())ElementSounds.play(d.level(),"ritual",d.position(),.89f,1);
        return "drakebond.status.learned";
    }
}
