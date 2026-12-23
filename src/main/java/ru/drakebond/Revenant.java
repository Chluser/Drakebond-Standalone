package ru.drakebond;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.*;
import java.util.*;

import static ru.drakebond.Art.*;

/** An attackable apparition. Only its silhouette is borrowed from the fallen mob.
 * No original mob, equipment, AI, trades or death loot are restored on the server. */
public final class Revenant extends PathfinderMob {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Drakebond.ID);
    static final RegistryObject<EntityType<Revenant>> TYPE=TYPES.register("revenant",
            ()->EntityType.Builder.of(Revenant::new,MobCategory.MISC).sized(.88f,1.63f)
                    .clientTrackingRange(9).updateInterval(2).noSave().noSummon().build("drakebond:revenant"));
    private static final EntityDataAccessor<Integer> SCHOOL=SynchedEntityData.defineId(Revenant.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> SHAPE=SynchedEntityData.defineId(Revenant.class,EntityDataSerializers.STRING);
    private EndDrake caster;
    private UUID owner;
    private Set<UUID> pack;
    private long expires;
    private int rank,nextSwing;
    int swing;
    // Render-only puppet. Never added to the world or ticked by it.
    LivingEntity model;
    int frame=-1;

    private Revenant(EntityType<? extends Revenant> type,Level level){
        super(type,level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        setMaxUpStep(1.05f);
    }
    static void register(IEventBus bus){
        TYPES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e)->e.put(TYPE.get(),Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH,16).add(Attributes.MOVEMENT_SPEED,.32)
                .add(Attributes.ARMOR,2).add(Attributes.FOLLOW_RANGE,28).build()));
    }
    @Override protected void defineSynchedData(){
        super.defineSynchedData();
        entityData.define(SCHOOL,ARMY);entityData.define(SHAPE,"minecraft:zombie");
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);
        if(key==SCHOOL||key==SHAPE){model=null;refreshDimensions();}
    }
    int art(){return entityData.get(SCHOOL);}
    EntityType<?> shape(){
        var type=ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.tryParse(entityData.get(SHAPE)));
        return type!=null && type!=TYPE.get()?type:EntityType.ZOMBIE;
    }
    @Override public EntityDimensions getDimensions(Pose pose){
        if(entityData!=null && art()==DOUBLE)return EntityDimensions.scalable(2.35f,1.9f);
        if(entityData!=null && art()==RIFT)return EntityDimensions.scalable(1.06f,1.06f);
        return super.getDimensions(pose);
    }
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(art()==DOUBLE?4:1);}
    @Override public boolean removeWhenFarAway(double dist){return false;}
    @Override public boolean canBeLeashed(Player p){return false;}
    @Override public int getExperienceReward(){return 0;}
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public void handleEntityEvent(byte data){if(data==70)swing=10;else super.handleEntityEvent(data);}
    @Override public boolean fireImmune(){return art()==RIFT||super.fireImmune();}
    boolean serves(EndDrake d){return d==caster||owner!=null&&owner.equals(d.getOwnerUUID());}
    @Override public boolean isAlliedTo(Entity x){
        return x==caster||owner!=null&&(owner.equals(x.getUUID())||x instanceof OwnableEntity pet && owner.equals(pet.getOwnerUUID())
                ||x instanceof Revenant r && owner.equals(r.owner)||x instanceof GroveEntity g && g.serves(caster))||super.isAlliedTo(x);
    }
    @Override public boolean hurt(DamageSource source,float amount) {
        if(source.getEntity()!=null&&isAlliedTo(source.getEntity()))return false;
        return super.hurt(source,amount);
    }
    static boolean eligible(Mob x) {
        if(x instanceof Revenant || x instanceof GroveEntity || x instanceof EndDrake || x instanceof OwnableEntity own && own.getOwnerUUID()!=null
                || x.isPersistenceRequired() && x.hasCustomName() || !Elements.hardControl(x) || x.getMaxHealth()>100)return false;
        var id=ForgeRegistries.ENTITY_TYPES.getKey(x.getType());
        if(id==null||!"minecraft".equals(id.getNamespace()))return false;
        return switch(x.getType().getCategory()){
            case MONSTER,CREATURE,AMBIENT,WATER_CREATURE,WATER_AMBIENT,UNDERGROUND_WATER_CREATURE,AXOLOTLS -> true;
            default -> false;
        };
    }
    static Revenant create(EndDrake d,int art,int rank,EntityType<?> type,Vec3 at,Set<UUID> pack){
        ServerLevel w=(ServerLevel)d.level();
        var key=ForgeRegistries.ENTITY_TYPES.getKey(type);
        var r=TYPE.get().create(w);
        if(r==null||key==null)return null;
        r.caster=d;r.owner=d.getOwnerUUID();r.rank=rank;r.pack=pack;
        r.entityData.set(SHAPE,key.toString());r.entityData.set(SCHOOL,art);
        r.setNoGravity(art!=RIFT);
        r.expires=w.getGameTime()+RealmRules.swarmTime(art,rank);
        int hp=(art==DOUBLE?24:art==RIFT?12:10)*multiplier(rank);
        r.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);r.setHealth(hp);
        for(int k=0;k<15;k++){
            double a=2.4*k,radius=k==0?0:1.55+.24*k;
            Vec3 pos=at.add(Math.cos(a)*radius,.14,Math.sin(a)*radius);
            if(art==RIFT)pos=RealmSpace.floor(d,pos,1.35,3.8);
            else if(art==DOUBLE)pos=pos.add(0,.27*(k%5),0);
            if(pos==null||!RealmSpace.stand(r,pos,art!=RIFT))continue;
            r.moveTo(pos.x,pos.y,pos.z,d.getYRot(),0);
            if(w.addFreshEntity(r)){
                Sigils.fx(d,art,rank,RealmFx.NOVA,pos,new Vec3(1.95,0,0));
                return r;
            }
            break;
        }
        r.discard();
        return null;
    }
    void dissolve(){
        if(isRemoved())return;
        if(caster!=null && caster.level()==level() && !caster.isRemoved())
            Sigils.fx(caster,art(),rank,RealmFx.NOVA,EndCombat.center(this),new Vec3(1.6,0,0));
        discard();
    }
    private boolean foe(LivingEntity x){
        if(x==null || x.level()!=level() || !Elements.enemy(caster,x)||isAlliedTo(x))return false;
        return x==caster.getTarget()||x instanceof Enemy||x instanceof Mob mob && mob.getTarget()!=null &&
                (mob.getTarget()==caster || mob.getTarget()==caster.getOwner() || mob.getTarget()==this);
    }
    @Override public void tick(){
        if(swing>0)swing--;
        if(level() instanceof ServerLevel w && (caster==null || !Drakebond.caster(caster)||caster.level()!=w ||
                !java.util.Objects.equals(owner,caster.getOwnerUUID())||w.getGameTime()>=expires || distanceToSqr(caster)>100*100)){
            dissolve();return;
        }
        super.tick();
        if(!(level() instanceof ServerLevel world)||!isAlive())return;
        int art=art();
        if(tickCount%5==1){
            var v=caster.getTarget();
            if(!foe(v) || distanceToSqr(v)>30*30)v=world.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(20),
                    this::foe).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            setTarget(v);
            if(art==DOUBLE && tickCount%15==1){
                for(Mob x:world.getEntitiesOfClass(Mob.class,getBoundingBox().inflate(11),
                        x->foe(x)&&Elements.hardControl(x)&&x.canAttack(this)&&x.hasLineOfSight(this)))x.setTarget(this);
            }
        }
        LivingEntity v=getTarget();
        boolean engage=foe(v);
        Entity part=engage?EndCombat.nearest(v,getEyePosition()):caster;
        Vec3 dest=engage?EndCombat.bounds(part).getCenter():caster.position().add(0,art==DOUBLE?2:1,0);
        Vec3 gap=dest.subtract(EndCombat.center(this));
        float heading=(float)Math.atan2(-gap.x,gap.z)*Mth.RAD_TO_DEG;
        setYRot(Mth.approachDegrees(getYRot(),heading,28));
        yBodyRot=yHeadRot=getYRot();
        double edge=Math.sqrt(EndCombat.bounds(part).distanceToSqr(getEyePosition()));
        if(art==RIFT){
            if(onGround() && tickCount%9==1 && edge>1.1){
                Vec3 toward=gap.multiply(1,0,1).normalize();
                setDeltaMovement(toward.scale(.48).add(0,.46,0));hasImpulse=true;
            }
        }else{
            double step=art==DOUBLE?.55:.39;
            Vec3 desired=edge>(engage?(art==DOUBLE?2.45:1.1):3.1)?gap.normalize().scale(step):Vec3.ZERO;
            desired=desired.add(0,Math.sin(tickCount*.29)*.034+(horizontalCollision?.28:0),0);
            setDeltaMovement(getDeltaMovement().lerp(desired,.68));
        }
        if(!engage||tickCount<nextSwing||edge>(art==DOUBLE?3.5:2)||!Targeting.clear(this,getEyePosition(),dest))return;
        nextSwing=tickCount+(art==DOUBLE?22:27);
        world.broadcastEntityEvent(this,(byte)70);
        int amount=(art==RIFT?2:baseDamage(art,rank))+(pack.contains(v.getUUID())?0:IMPACT);
        if(Elements.hit(caster,v,getEyePosition(),amount)){
            pack.add(v.getUUID());
            if(v instanceof Mob x && Elements.hardControl(x)&&x.canAttack(this))x.setTarget(this);
            Sigils.fx(caster,art,rank,RealmFx.SHARD,dest,Vec3.ZERO);
            if(!caster.isSilent())ElementSounds.play(world,art==RIFT?"magma_hit":"ghost_hit",dest,.52f,1);
        }
    }
}
