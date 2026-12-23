package ru.drakebond;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Mod(Drakebond.ID)
public final class Drakebond {
    public static final String ID="drakebond";
    static final String KEY="drakebond_v1";
    private static final UUID[] IDS=new UUID[4];
    private static final Attribute[] ATTRS={Attributes.ATTACK_DAMAGE,Attributes.ARMOR,Attributes.MAX_HEALTH,Attributes.FLYING_SPEED};
    static {
        for(int i=0;i<IDS.length;i++)IDS[i]=UUID.nameUUIDFromBytes((ID+":rank:"+i).getBytes(StandardCharsets.UTF_8));
    }
    public Drakebond(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext context) {
        context.registerConfig(net.minecraftforge.fml.config.ModConfig.Type.COMMON,Pace.SPEC,"drakebond-pace.toml");
        Nest.init(context.getModEventBus());
        ru.drakebond.worldgen.CrownWorldgen.register(context.getModEventBus());
        ru.drakebond.worldgen.boss.CrownEncounter.register(context.getModEventBus());
        new ru.drakebond.legacy.ForgeModImpl(context);
        // Append the two encounter sounds after the four existing dragon sound IDs.
        ru.drakebond.worldgen.boss.CrownBossRegistry.register(context.getModEventBus());
        GateStaff.register(context.getModEventBus());
        CargoMenu.register(context.getModEventBus());
        GroveEntity.register(context.getModEventBus());
        Revenant.register(context.getModEventBus());
        GroveBlocks.register(context.getModEventBus());
        ElementSounds.register(context.getModEventBus());
        CrownLocator.register(context.getModEventBus());
        ru.drakebond.realm.DragonRealm.register(context.getModEventBus());
        Net.init();
        MinecraftForge.EVENT_BUS.register(new Gates());
        MinecraftForge.EVENT_BUS.register(new Orders.Events());
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new SpellEngine());
        MinecraftForge.EVENT_BUS.register(new Elements());
        MinecraftForge.EVENT_BUS.register(new Otherworld());
        MinecraftForge.EVENT_BUS.register(new WildPopulation());
    }

    static boolean pet(EndDrake d) {
        return !d.level().isClientSide && d.isAlive() && d.isTame() && d.getOwnerUUID()!=null;
    }
    // Permission to execute a spell never grants ownership, cargo access or orders.
    static boolean caster(EndDrake d) {
        return pet(d) || d.wild!=null && d.isAlive() && !d.isRemoved();
    }
    static CompoundTag data(EndDrake d) {
        CompoundTag root=d.getPersistentData();
        if(!root.contains(KEY,10))root.put(KEY,new CompoundTag());
        return root.getCompound(KEY);
    }
    static int xp(CompoundTag t) {
        return Math.max(0,Math.min(Rules.MAX_XP,t.getInt("Xp")));
    }
    static int[] ranks(CompoundTag t) {
        return Rules.checked(t.getIntArray("Ranks"),Rules.level(xp(t)));
    }
    static int combat(EndDrake d,CompoundTag t) {
        long left=t.getLong("RestAt")-d.level().getGameTime();
        return left>0 && left<=200?(int)((left+19)/20):0;
    }
    static void apply(EndDrake d,int[] ranks,boolean adjustHealth) {
        // Use distinct modifier IDs. Never touch the breed's base values or size modifier.
        float oldMax=d.getMaxHealth(), oldHp=d.getHealth();
        for(int i=0;i<ATTRS.length;i++) {
            var a=d.getAttribute(ATTRS[i]);
            if(a==null)continue;
            double v=Rules.boost(i,ranks);
            var old=a.getModifier(IDS[i]);
            var op=i==3?AttributeModifier.Operation.MULTIPLY_TOTAL:AttributeModifier.Operation.ADDITION;
            if(old!=null && old.getAmount()==v && old.getOperation()==op)continue;
            if(old!=null)a.removeModifier(IDS[i]);
            if(v==0)continue;
            var mod=new AttributeModifier(IDS[i],"Drakebond "+i,v,op);
            // Only MAX_HEALTH must exist while vanilla reads Health from the save.
            if(i==2)a.addPermanentModifier(mod);else a.addTransientModifier(mod);
        }
        if(adjustHealth && oldMax>0 && oldHp>0 && oldMax!=d.getMaxHealth())
            d.setHealth(Math.min(d.getMaxHealth(),oldHp/oldMax*d.getMaxHealth()));
    }
    @SubscribeEvent
    public void join(EntityJoinLevelEvent e) {
        if(e.getEntity() instanceof EndDrake d && caster(d) && d.getPersistentData().contains(KEY,10))
            apply(d,ranks(data(d)),false);
    }
    private static void grant(EndDrake d,CompoundTag t,int amount) {
        int start=xp(t);
        if(amount<=0||start==Rules.MAX_XP)return;
        int now=Math.min(Rules.MAX_XP,start+amount);
        t.putInt("Xp",now);
        int level=Rules.level(now);
        if(!(d.getOwner() instanceof ServerPlayer p))return;
        if(level>Rules.level(start)){
            String add=level==50?"legend":level==10||level==25||level==40?"talent":"point";
            p.displayClientMessage(Component.translatable("drakebond.reward."+add,d.getName(),level)
                .withStyle(ChatFormatting.GOLD),true);
            p.playNotifySound(SoundEvents.PLAYER_LEVELUP,SoundSource.PLAYERS,.48f,1.22f);
            ((ServerLevel)d.level()).sendParticles(ParticleTypes.END_ROD,d.getX(),d.getY()+d.getBbHeight()*.6,d.getZ(),16,1,.6,1,.025);
        } else if(amount>=4) {
            p.displayClientMessage(Component.translatable("drakebond.reward.xp",d.getName(),now-start).withStyle(ChatFormatting.AQUA),true);
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void kill(LivingDeathEvent e) {
        LivingEntity v=e.getEntity();
        if(!(v instanceof Enemy)||v.level().isClientSide||v instanceof TamableAnimal a && a.isTame())return;
        Entity killer=e.getSource().getEntity();
        EndDrake d;
        boolean personal=killer instanceof EndDrake;
        if(personal)d=(EndDrake)killer;
        else if(killer instanceof ServerPlayer p) {
            if(p.getVehicle() instanceof EndDrake ride && ride.isTamedFor(p))d=ride;
            else d=p.level().getEntitiesOfClass(EndDrake.class,p.getBoundingBox().inflate(16),
                x->x.isAlive() && x.isTamedFor(p) && !x.isOrderedToSit() && x.distanceToSqr(p)<=256)
                .stream().min(Comparator.comparingDouble(x->x.distanceToSqr(p))).orElse(null);
        }else return;
        if(d==null||!pet(d)||d==v||d.isAlliedTo(v))return;
        CompoundTag t=data(d);
        String key=personal?"Kills":"Assists";
        t.putInt(key,Math.min(999999999,t.getInt(key)+1));
        if(personal&&ranks(t)[6]==1)d.heal(4);
        grant(d,t,Rules.reward(v.getMaxHealth())/(personal?1:2));
    }

    @SubscribeEvent
    public void hit(LivingHurtEvent e) {
        LivingEntity victim=e.getEntity();
        if(victim.level().isClientSide||e.getAmount()<=0)return;
        if((e.getSource().is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK) || e.getSource().is(EndCombat.MELEE))
                && e.getSource().getDirectEntity() instanceof EndDrake d && caster(d)
                && e.getSource().getEntity()==d && (victim instanceof Enemy || d.wild!=null && d.getTarget()==victim) && !d.isAlliedTo(victim)){
            CompoundTag t=data(d);
            int[] r=ranks(t);
            t.putLong("RestAt",d.level().getGameTime()+200);
            float mul=r[7]==1 && victim.getHealth()>=victim.getMaxHealth() ? 1.4f:1;
            if(r[5]>0 && d.getRandom().nextInt(100)<Rules.critical(r)) {
                mul*=r[8]==1?2:1.5f;
                ((ServerLevel)d.level()).sendParticles(ParticleTypes.CRIT,victim.getX(),victim.getY()+victim.getBbHeight()*.6,victim.getZ(),10,.35,.3,.35,.2);
            }
            if(mul!=1)e.setAmount(e.getAmount()*mul);
        }
        if(victim instanceof EndDrake d && caster(d) && d.getHealth()<=d.getMaxHealth()*.5f
                && ranks(data(d))[6]==2 && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_RESISTANCE))
            e.setAmount(e.getAmount()*.8f);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void hurt(LivingDamageEvent e) {
        if(e.getEntity() instanceof EndDrake d && pet(d) && e.getAmount()>0)
            data(d).putLong("RestAt",d.level().getGameTime()+200);
    }

    private record Sample(long tick,Vec3 pos,UUID rider){}
    // Separate logical servers never share an entity. Avoid keeping references after unload.
    private final Map<EndDrake,Sample> samples=new WeakHashMap<>();

    @SubscribeEvent
    public void tick(LivingEvent.LivingTickEvent e) {
        if(!(e.getEntity() instanceof EndDrake d)||d.tickCount%10!=0||!pet(d))return;
        CompoundTag t=data(d);
        if(d.tickCount%20==0){
            Gates.track(d);
            if(d.getHealth()<d.getMaxHealth() && combat(d,t)==0) {
                int[] r=ranks(t);
                float rate=.2f*r[4]+(r[8]==2&&d.isOrderedToSit()?1.5f:0);
                if(rate>0)d.heal(rate);
            }
            if(d.tickCount%200==0 && t.contains("Ranks"))apply(d,ranks(t),false);
        }
        if(!d.isFlying() || !(d.getControllingPassenger() instanceof ServerPlayer p) || !d.isTamedFor(p)){
            samples.remove(d);return;
        }
        var now=new Sample(d.level().getGameTime(),d.position(),p.getUUID());
        var last=samples.put(d,now);
        if(last==null || !last.rider.equals(now.rider) || now.tick-last.tick!=10)return;
        double blocks=now.pos.subtract(last.pos).horizontalDistance();
        if(blocks<.5||blocks>40||!Double.isFinite(blocks))return;
        double before=t.getDouble("Flight");
        if(!Double.isFinite(before)||before<0)before=0;
        double after=before+blocks;
        t.putDouble("Flight",after);
        double progress=t.contains("FlightProgress") ? t.getDouble("FlightProgress") : Rules.previousFlightProgress(before);
        if(!Double.isFinite(progress)||progress<0||progress>=Rules.FLIGHT_INTERVAL)progress=0;
        double total=progress+blocks;
        t.putDouble("FlightProgress",total%Rules.FLIGHT_INTERVAL);
        grant(d,t,Rules.flightReward(total));
    }
}
