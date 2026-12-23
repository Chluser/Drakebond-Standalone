package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import ru.drakebond.worldgen.boss.CrownMotherEntity;

import java.util.*;

import static ru.drakebond.Art.*;

/** All timed fields and crowd control belong to a single logical level. No terrain
 * snapshots, delayed threads, permanent attribute modifiers or persistent NoAI flags. */
final class Elements {
    @SubscribeEvent public void obsoleteTree(net.minecraftforge.registries.MissingMappingsEvent event) {
        // The prototype tree type used noSave(). Only its old registry entry can
        // survive in Forge metadata. Do not ignore any other missing mappings.
        for(var mapping:event.getMappings(Registries.ENTITY_TYPE,Drakebond.ID))
            if(mapping.getKey().getPath().equals("life_tree"))mapping.ignore();
    }
    static final int CAST=10, FIELD=11, HIT=12, BIND=13, BURST=14, FALL=15,
            LINE=16, TRAIL_NODE=17, BREAK=18, THAW=20, SIPHON=21, SPROUT=22;
    static final ResourceKey<DamageType> ELEMENTAL = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"elemental"));

    private static final Map<ServerLevel,Scene> scenes=new IdentityHashMap<>();
    static final class Scene {
        final List<ElementCast> effects=new ArrayList<>();
        final Map<LivingEntity,Cold> ice=new HashMap<>();
        final Map<LivingEntity,Snare> trapped=new HashMap<>();
        final Map<LivingEntity,Infection> infected=new HashMap<>();
        boolean empty(){return effects.isEmpty()&&ice.isEmpty()&&trapped.isEmpty()&&infected.isEmpty();}
    }
    private static Scene scene(ServerLevel l){return scenes.computeIfAbsent(l,k->new Scene());}
    private record Cold(int amount,long until,long immuneUntil){}
    private record Snare(int spell,long until,EndDrake dragon,int rank){}
    private record Infection(EndDrake dragon,int rank,long until,int generation,Set<UUID> struck){}

    static boolean self(int id) {
        return switch(id) {
            case MANTLE,PHOENIX,SHELL,ZERO,CLEANSE,DOME,GUARDS,THORNS,
                 VEIL,DOUBLE,ARMY,BASTION,TEMPEST -> true;
            default -> false;
        };
    }

    static boolean friend(EndDrake d,LivingEntity v) {
        if (!v.isAlive() || v.isSpectator()) return false;
        if (d==v || d.isOwnedBy(v) || d.isAlliedTo(v)) return true;
        if (v instanceof Player && Art.config.hurtOtherPlayers && SpellEngine.allowed(d,v)) return false;
        return SpellEngine.allies(d,v) && v!=d.getTarget() && !(v instanceof EnderDragon || v instanceof CrownMotherEntity);
    }
    static boolean hardControl(LivingEntity x){
        return !(x instanceof EnderDragon || x instanceof CrownMotherEntity || x instanceof GroveEntity || x instanceof Revenant)
                && !x.getType().is(Tags.EntityTypes.BOSSES) && !x.isPassenger() && !x.isVehicle();
    }
    static boolean enemy(EndDrake d,LivingEntity v){
        return SpellEngine.allowed(d,v) && !(v instanceof GroveEntity g && g.serves(d));
    }
    static void repelEnemies(EndDrake d,Vec3 center,double radius) {
        for(var foe:foes(d,center,radius))if(!friend(d,foe))hit(d,foe,center,IMPACT);
    }
    static boolean inRange(EndDrake d,LivingEntity v,Vec3 center,double radius) {
        Entity part=EndCombat.nearest(v,center);
        var box=EndCombat.bounds(part);
        return box.distanceToSqr(center)<=radius*radius && Targeting.clear(d,center,box.getCenter());
    }
    static List<LivingEntity> foes(EndDrake d,Vec3 point,double radius) {
        return d.level().getEntitiesOfClass(LivingEntity.class,new AABB(point,point).inflate(radius+3),
                v->enemy(d,v)&&inRange(d,v,point,radius));
    }
    static List<LivingEntity> friends(EndDrake d,Vec3 point,double radius) {
        return d.level().getEntitiesOfClass(LivingEntity.class,new AABB(point,point).inflate(radius),
                v->friend(d,v)&&inRange(d,v,point,radius));
    }
    static boolean hit(EndDrake d, LivingEntity v, Vec3 point, float amount){
        if(!enemy(d,v)||amount<=0||!Drakebond.caster(d)||v.level()!=d.level())return false;
        return EndCombat.hurt(EndCombat.nearest(v,point),EndCombat.source(d,ELEMENTAL),amount);
    }
    static void impulse(LivingEntity v,Vec3 force,double max) {
        if(!hardControl(v))return;
        Vec3 next=v.getDeltaMovement().add(force);
        if(next.lengthSqr()>max*max)next=next.normalize().scale(max);
        v.setDeltaMovement(next);v.hasImpulse=true;v.hurtMarked=true;
    }
    static void stop(LivingEntity v){
        if(v instanceof Mob mob)mob.getNavigation().stop();
        v.setDeltaMovement(Vec3.ZERO);
        v.hasImpulse=true;v.hurtMarked=true;
    }
    static boolean wants(EndDrake d,LivingEntity foe,int i,int rank,double distance){
        var level=(ServerLevel)d.level();
        return switch(i) {
            case PHOENIX -> foes(d,d.getBoundingBox().getCenter(),range(i,rank)).stream().anyMatch(Entity::isOnFire);
            case ZERO -> foes(d,d.getBoundingBox().getCenter(),range(i,rank)).stream().anyMatch(x->cold(level,x)>0);
            case CLEANSE -> friends(d,d.getBoundingBox().getCenter(),range(i,rank))
                    .stream().anyMatch(x->x.getHealth()<x.getMaxHealth()*.78f||x.isOnFire()||x.getActiveEffects().stream().anyMatch(Elements::harmful));
            case PRISON -> hardControl(foe)&&!frozen(level,foe);
            case DEPTHS -> hardControl(foe);
            case MANTLE -> distance<range(i,rank)+2;
            case SHELL,THORNS -> distance<=12 || d.getHealthFraction()<.75f;
            case DOME -> d.isInWaterOrBubble() || distance<24;
            case GUARDS -> distance<24;
            case TRAIL -> distance>5;
            case FANG -> distance>2;
            case VEIL -> d.getHealthFraction() < .45f && !d.veiled();
            case BASTION -> distance < 12 || d.getHealthFraction() < .65f;
            case DIVE -> d.isFlying() && d.getY()-foe.getY()>=4;
            case DASH -> d.isFlying() && distance>8;
            case DOUBLE,ARMY,TEMPEST -> distance<=range(i,rank)+3;
            case ERUPT -> d.onGround();
            case CHAINS,SEAL -> hardControl(foe);
            case BLINK -> distance>6;
            default -> true;
        };
    }

    static boolean begin(EndDrake d,int i,int rank,Vec3 dir,LivingEntity target,boolean manual) {
        ServerPlayer rider=manual && d.getControllingPassenger() instanceof ServerPlayer p?p:null;
        if(manual&&rider==null)return false;
        ServerLevel world=(ServerLevel)d.level();
        if ((i==DEPTHS || i==PRISON || i==CHAINS || i==SEAL) && (target==null||!hardControl(target))) {
            if(rider!=null)SpellEngine.say(rider,"drakebond.element.control");
            return false;
        }
        Vec3 point=d.position();
        if(Targeting.area(i)) {
            point=rider!=null ? Targeting.location(d,rider,i,rank,config.hurtOtherPlayers,config.friendlyFire).point()
                    : EndCombat.center(target);
            boolean ground=i==ROOTS||i==TREE;
            if(ground||i==METEOR||i==BLIZZARD||i==VORTEX) {
                Vec3 probe=point.add(0, .35, 0);
                var floor=Targeting.clip(d,probe,probe.add(0,-(ground?Math.min(32,range(i,rank)):4),0));
                if(floor.getType()==HitResult.Type.BLOCK) point=floor.getLocation().add(0,.08,0);
                else if(ground) {
                    if(rider!=null)SpellEngine.say(rider,"drakebond.element.floor");
                    return false;
                }
            }
            if(i==TREE)point=LifeTree.site(d,point);
            if (point==null || !world.hasChunkAt(BlockPos.containing(point)) || !world.getWorldBorder().isWithinBounds(BlockPos.containing(point))) {
                if(rider!=null)SpellEngine.say(rider,"drakebond.element.floor");
                return false;
            }
        }
        if(i==GUARDS && !GroveEntity.canSummon(d)) {
            if(rider!=null)SpellEngine.say(rider,"drakebond.element.floor");
            return false;
        }
        if(i==ZERO && foes(d,d.getBoundingBox().getCenter(),range(i,rank)).stream().noneMatch(v->cold(world,v)>0)) {
            if(rider!=null)SpellEngine.say(rider,"drakebond.element.chill");
            return false;
        }
        if(i>=LEECH) return Otherworld.begin(d,i,rank,point,dir,target,rider);
        ElementCast cast=new ElementCast(d,i,rank,point,dir,target,rider);
        var effects=scene(world).effects;
        if(manual && rider.isCreative()){
            for(var active:effects)if(active.dragon==d&&active.id==i)active.supersede();
        }
        effects.add(cast);
        d.perform(i);
        ElementSounds.cast(d,i,d.getEyePosition());
        Sigils.fx(d,i,rank,CAST,d.position(),dir);
        return true;
    }

    static void bless(EndDrake d,int rank){
        d.perform(GRACE);
        ElementSounds.cast(d,GRACE,d.getEyePosition());
        Sigils.fx(d,GRACE,rank,CAST,d.position(),Vec3.ZERO);
    }

    static boolean harmful(MobEffectInstance effect){return effect.getEffect().getCategory()==MobEffectCategory.HARMFUL;}
    static void clean(EndDrake d,LivingEntity v,int rank){
        for (var effect:new ArrayList<>(v.getActiveEffects())) if(harmful(effect))v.removeEffect(effect.getEffect());
        Scene s=scene((ServerLevel)d.level());
        s.trapped.remove(v);s.ice.remove(v);s.infected.remove(v);
        v.clearFire();v.setTicksFrozen(0);v.heal(5*multiplier(rank));
        bindFx(d,CLEANSE,rank,v,14);
    }

    static void bindFx(EndDrake d,int id,int rank,LivingEntity v,int ticks) {
        Sigils.fx(d,id,rank,BIND,v.getBoundingBox().getCenter(),new Vec3(v.getId(),ticks,v.getBbWidth()));
    }

    static int cold(ServerLevel w,LivingEntity v){
        Scene s=scenes.get(w);
        Cold c=s==null?null:s.ice.get(v);
        return c==null || w.getGameTime()>=c.until?0:c.amount;
    }
    static boolean frozen(ServerLevel w,LivingEntity v) {
        Scene s=scenes.get(w);
        Snare t=s==null?null:s.trapped.get(v);
        return t!=null && t.spell==PRISON && t.until>w.getGameTime();
    }
    static void chill(EndDrake d,LivingEntity v,int amount,int rank) {
        if(!hardControl(v)||!v.canFreeze()||!v.isAlive())return;
        ServerLevel w=(ServerLevel)d.level();
        Scene s=scene(w);
        long now=w.getGameTime();
        Cold old=s.ice.get(v);
        long immune=old==null?0:old.immuneUntil;
        if(now<immune || frozen(w,v))return;
        int n=Math.min(100,cold(w,v)+amount);
        s.ice.put(v,new Cold(n,now+160,immune));
        v.setTicksFrozen(Math.max(v.getTicksFrozen(),v.getTicksRequiredToFreeze()*n/100));
        if(n==100) snare(d,v,PRISON,rank,rank==3?55:40);
        else bindFx(d,FROST,rank,v,n);
    }
    static void snare(EndDrake d,LivingEntity v,int spell,int rank,int ticks) {
        if(!hardControl(v)||!v.isAlive())return;
        var level=(ServerLevel)d.level();
        Scene s=scene(level);
        if (frozen(level,v) && spell!=PRISON) return;
        if(v instanceof Player)ticks=Math.min(35,ticks);
        long until=level.getGameTime()+ticks;
        Snare prior=s.trapped.get(v);
        if(prior!=null && prior.until>=until)return;
        s.trapped.put(v,new Snare(spell,until,d,rank));
        if(spell==PRISON) {
            v.clearFire();
            s.ice.put(v,new Cold(100,until,until+60));
            if(v.canFreeze())v.setTicksFrozen(v.getTicksRequiredToFreeze()+ticks*2);
        }
        stop(v);
        bindFx(d,spell,rank,v,ticks);
    }
    static void shatter(EndDrake d,LivingEntity v,int rank) {
        var world=(ServerLevel)d.level();
        Scene s=scene(world);
        s.trapped.remove(v);v.setTicksFrozen(0);
        s.ice.put(v,new Cold(0,0,world.getGameTime()+60));
        Sigils.fx(d,PRISON,rank,THAW,v.getBoundingBox().getCenter(),new Vec3(v.getId(),0,0));
    }
    static void infect(EndDrake d,LivingEntity v,int rank,int generation,Set<UUID> struck){
        int m=multiplier(rank);
        SpellEngine.effect(v,MobEffects.POISON,5*m,m,d);
        SpellEngine.effect(v,MobEffects.WEAKNESS,6*m,m,d);
        var w=(ServerLevel)d.level();
        scene(w).infected.put(v,new Infection(d,rank,w.getGameTime()+100*m,generation,struck));
        if(struck.add(v.getUUID()))hit(d,v,v.getBoundingBox().getCenter(),IMPACT);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void death(LivingDeathEvent e) {
        var v=e.getEntity();
        if(!(v.level() instanceof ServerLevel w))return;
        var s=scenes.get(w);if(s==null)return;
        Infection inf=s.infected.remove(v);
        if(inf==null||inf.until<=w.getGameTime()||inf.generation>=2||!Drakebond.caster(inf.dragon)||inf.dragon.level()!=w)return;
        var point=v.getBoundingBox().getCenter();
        Sigils.fx(inf.dragon,SPORES,inf.rank,BURST,point,Vec3.ZERO);
        int count=0;
        for(var next:foes(inf.dragon,point,4*multiplier(inf.rank))) {
            if(next==v||s.infected.containsKey(next))continue;
            infect(inf.dragon,next,inf.rank,inf.generation+1,inf.struck);
            if(++count==6)break;
        }
    }

    @SubscribeEvent public void bind(LivingEvent.LivingTickEvent e){
        LivingEntity v=e.getEntity();
        if(!(v.level() instanceof ServerLevel w)||!v.isAlive())return;
        Scene s=scenes.get(w);if(s==null)return;
        Snare hold=s.trapped.get(v);
        if (hold==null||hold.until<=w.getGameTime())return;
        if(hold.spell==ROOTS && (hold.until-w.getGameTime())%20==1)
            hit(hold.dragon,v,v.position().add(0,1,0),baseDamage(ROOTS,hold.rank));
        if(v instanceof Mob mob)mob.getNavigation().stop();
        v.setDeltaMovement(0,hold.spell==PRISON?0:Math.min(0,v.getDeltaMovement().y),0);
        if(hold.spell==PRISON && v instanceof Mob && e.isCancelable()) {
            if(v.hurtTime>0)v.hurtTime--;
            if(v.invulnerableTime>0)v.invulnerableTime--;
            e.setCanceled(true);
        } else v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,3,7,false,false,false));
    }
    @SubscribeEvent public void attack(LivingAttackEvent e){
        if(e.getEntity().level() instanceof ServerLevel w && e.getSource().getEntity() instanceof LivingEntity attacker
                && frozen(w,attacker) && e.getSource().getDirectEntity()==attacker) e.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.LOW)
    public void defend(LivingHurtEvent e){
        if(!(e.getEntity() instanceof EndDrake d)||!(d.level() instanceof ServerLevel w)
                || e.getAmount()<=0||e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        Scene s=scenes.get(w);if(s==null)return;
        for (int j=s.effects.size()-1;j>=0;j--) {
            var f=s.effects.get(j);
            if(f.dragon==d&&f.active()&&!f.finished)f.defend(e);
        }
    }

    @SubscribeEvent public void step(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel w))return;
        LifeTree.tick(w);
        Scene s=scenes.get(w);if(s==null)return;
        for(int i=s.effects.size()-1;i>=0;i--) {
            var f=s.effects.get(i);
            if(f.finished || !f.active() || !f.step()) {
                f.stop();
                s.effects.remove(i);
            }
        }
        long now=w.getGameTime();
        s.ice.entrySet().removeIf(x->x.getKey().isRemoved() || now>=Math.max(x.getValue().until,x.getValue().immuneUntil));
        s.trapped.entrySet().removeIf(x->x.getKey().isRemoved() || now>=x.getValue().until);
        s.infected.entrySet().removeIf(x->x.getKey().isRemoved() || now>=x.getValue().until);
        if(s.empty())scenes.remove(w);
    }
    @SubscribeEvent public void stop(ServerStoppedEvent e){scenes.clear();}
    @SubscribeEvent public void unload(LevelEvent.Unload e){if(e.getLevel() instanceof ServerLevel w)scenes.remove(w);}
}
