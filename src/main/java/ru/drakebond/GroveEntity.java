package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static ru.drakebond.Art.*;

/** Short-lived, attackable summons. They never edit the chunk or survive a chunk unload. */
public final class GroveEntity extends PathfinderMob {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Drakebond.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Drakebond.ID);
    public static final RegistryObject<EntityType<GroveEntity>> GUARD=type("woodland_guard",.78f,1.58f);
    public static final RegistryObject<EntityType<GroveEntity>> ANCIENT=type("life_tree",1.58f,5.1f);
    public static final RegistryObject<Item> FRUIT=ITEMS.register("sunfruit",()->new Item(new Item.Properties()
            .stacksTo(16).food(new FoodProperties.Builder().alwaysEat().nutrition(3).saturationMod(.4f).fast().build())){
        @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity eater){
            if(!level.isClientSide)eater.heal(5);
            return super.finishUsingItem(stack,level,eater);
        }
    });
    private static RegistryObject<EntityType<GroveEntity>> type(String name,float width,float height){
        return TYPES.register(name,()->EntityType.Builder.of(GroveEntity::new,MobCategory.MISC)
                .sized(width,height).clientTrackingRange(9).updateInterval(2).noSave().noSummon()
                .build(Drakebond.ID+":"+name));
    }
    static void register(IEventBus bus){
        TYPES.register(bus);ITEMS.register(bus);
        bus.addListener((EntityAttributeCreationEvent event)->{
            event.put(GUARD.get(),Mob.createMobAttributes().add(Attributes.MAX_HEALTH,22)
                    .add(Attributes.MOVEMENT_SPEED,.325).add(Attributes.ARMOR,4)
                    .add(Attributes.ATTACK_DAMAGE,3).add(Attributes.FOLLOW_RANGE,24).build());
            event.put(ANCIENT.get(),Mob.createMobAttributes().add(Attributes.MAX_HEALTH,50)
                    .add(Attributes.ARMOR,5).add(Attributes.KNOCKBACK_RESISTANCE,1).build());
        });
    }

    private EndDrake caster;
    private UUID summoner;
    private int rank;
    private long expires;
    private int swing;

    private GroveEntity(EntityType<? extends GroveEntity> type, Level level){
        super(type,level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        setMaxUpStep(1.05f);
    }

    public boolean tree(){return getType()==ANCIENT.get();}
    public float strike(float pt){return Math.max(0,(swing-pt)/10f);}
    boolean serves(EndDrake d){return d==caster||summoner!=null&&summoner.equals(d.getOwnerUUID());}
    boolean ownedBy(Player p){return p.getUUID().equals(summoner);}
    @Override public boolean isAlliedTo(Entity entity){
        return entity==caster || entity instanceof Player p && ownedBy(p)
                || entity instanceof GroveEntity g && summoner!=null&&summoner.equals(g.summoner)
                || super.isAlliedTo(entity);
    }
    @Override public boolean isPushable(){return !tree()&&super.isPushable();}
    @Override public boolean canBeLeashed(Player p){return false;}
    @Override public int getExperienceReward(){return 0;}
    @Override public boolean removeWhenFarAway(double dist){return false;}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){
        return NetworkHooks.getEntitySpawningPacket(this);
    }
    @Override public void handleEntityEvent(byte id){
        if(id==70)swing=10;else super.handleEntityEvent(id);
    }
    @Override public boolean hurt(DamageSource source,float amount) {
        if(source.getEntity()!=null&&isAlliedTo(source.getEntity()))return false;
        return super.hurt(source,amount);
    }
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(tree()?3:1);}

    private static boolean fits(EndDrake d,Vec3 pos,EntityType<GroveEntity> type) {
        var world=d.level();
        var box=type.getDimensions().makeBoundingBox(pos);
        return world.hasChunkAt(BlockPos.containing(pos))&&world.getWorldBorder().isWithinBounds(box)
                &&world.noCollision(null,box)&&!world.containsAnyLiquid(box)
                &&world.getBlockCollisions(d,box.move(0,-.2,0)).iterator().hasNext()
                &&world.getEntitiesOfClass(LivingEntity.class,box).isEmpty();
    }
    static Vec3 treeSite(EndDrake d,Vec3 aim){
        if(fits(d,aim,ANCIENT.get()))return aim;
        // A mob at the reticle must not make planting impossible, especially for AI.
        // Try the same patch of ground around it, checking clearance and sight again.
        for(int i=0;i<16;i++){
            double angle=i*Math.PI/4, width=i<8?2.1:3.4;
            Vec3 from=aim.add(Math.cos(angle)*width,1.42,Math.sin(angle)*width);
            if(!d.level().hasChunkAt(BlockPos.containing(from)))continue;
            var result=Targeting.clip(d,from,from.add(0,-3.3,0));
            if(result.getType()!=HitResult.Type.BLOCK)continue;
            Vec3 pos=result.getLocation().add(0,.08,0);
            if(fits(d,pos,ANCIENT.get())&&Targeting.clear(d,d.getEyePosition(),pos.add(0,.8,0)))return pos;
        }
        return null;
    }

    private static List<Vec3> spots(EndDrake d,int count) {
        List<Vec3> points=new ArrayList<>(count);
        for(int i=0;i<16 && points.size()<count;i++){
            double a=i*2.399963;
            Vec3 from=d.position().add(3.2*Math.cos(a),1.6,3.2*Math.sin(a));
            var hit=Targeting.clip(d,from,from.add(0,-24,0));
            if(hit.getType()==HitResult.Type.MISS)continue;
            Vec3 pos=hit.getLocation().add(0,.04,0);
            if(fits(d,pos,GUARD.get())&&points.stream().noneMatch(p->p.distanceToSqr(pos)<1.9))points.add(pos);
        }
        return points;
    }
    static boolean canSummon(EndDrake d){return !spots(d,1).isEmpty();}
    static void summon(EndDrake d,int rank){
        for(Vec3 spot:spots(d,rank==3?3:2))spawn(d,spot,rank,false);
    }
    static void plant(EndDrake d,Vec3 pos,int rank){
        Vec3 site=treeSite(d,pos);
        if(site!=null)spawn(d,site,rank,true);
    }
    private static void spawn(EndDrake d,Vec3 pos,int rank,boolean tree){
        var level=(ServerLevel)d.level();
        var mob=(tree?ANCIENT:GUARD).get().create(level);
        if(mob==null)return;
        mob.caster=d;mob.summoner=d.getOwnerUUID();mob.rank=rank;
        int id=tree?TREE:GUARDS;
        mob.expires=level.getGameTime()+ElementRules.duration(id,rank);
        mob.moveTo(pos.x,pos.y,pos.z,d.getYRot(),0);
        if (rank==3) {
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(tree?80:32);
            mob.setHealth(mob.getMaxHealth());
        }
        if(tree)mob.setNoGravity(true);
        if(level.addFreshEntity(mob)){
            Sigils.fx(d,id,rank,Elements.BURST,pos,Vec3.ZERO);
            level.playSound(null,mob.blockPosition(),SoundEvents.AZALEA_PLACE,SoundSource.NEUTRAL,1.2f,.74f);
        }
    }

    @Override public void tick(){
        if(swing>0)swing--;
        if(level() instanceof ServerLevel world){
            if(caster==null||!Drakebond.pet(caster)||caster.level()!=world||!servesOwner()
                    ||world.getGameTime()>=expires){
                if(caster!=null && caster.level()==world)
                    Sigils.fx(caster,tree()?TREE:GUARDS,rank,Elements.BREAK,position(),Vec3.ZERO);
                discard();return;
            }
            if(tree())setDeltaMovement(Vec3.ZERO);
        }
        super.tick();
        if(level() instanceof ServerLevel server && isAlive()){
            if(tree())grow(server);else guard(server);
        }
    }
    private boolean servesOwner(){return summoner!=null&&summoner.equals(caster.getOwnerUUID());}
    private boolean enemy(LivingEntity v){
        return v!=null && v.level()==level() && Elements.enemy(caster,v)
                && (v==caster.getTarget()||v instanceof Enemy||v instanceof Mob m && (m.getTarget()==caster
                ||m.getTarget()==caster.getOwner() && m.getTarget()!=null || m.getTarget()==this));
    }
    private void guard(ServerLevel l){
        if(tickCount%6==1){
            var v=caster.getTarget();
            if(!enemy(v)||distanceToSqr(v)>24*24)
                v=l.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(14),this::enemy).stream()
                        .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            setTarget(v);
            if(v!=null)getNavigation().moveTo(v,1.15);
            else if(distanceToSqr(caster)>16)getNavigation().moveTo(caster,1);
            else getNavigation().stop();
        }
        var v=getTarget();
        if(!enemy(v))return;
        getLookControl().setLookAt(v,32,28);
        if(tickCount%21!=0||v.getBoundingBox().distanceToSqr(getEyePosition())>3.1||!hasLineOfSight(v))return;
        l.broadcastEntityEvent(this,(byte)70);
        if(Elements.hit(caster,v,getEyePosition(),rank==3?5:3)){
            if(v instanceof Mob m&&Elements.hardControl(m)&&m.canAttack(this))m.setTarget(this);
            playSound(SoundEvents.WOOD_BREAK,.82f,.7f);
            Sigils.fx(caster,GUARDS,rank,Elements.HIT,v.getBoundingBox().getCenter(),Vec3.ZERO);
        }
    }
    private void grow(ServerLevel l){
        if(tickCount<38)return;
        double radius=ElementRules.radius(TREE,rank,false);
        Vec3 center=position().add(0,1.25,0);
        if(tickCount%20==0)for(var v:Elements.friends(caster,center,radius)){
            if(v==this)continue;
            SpellEngine.effect(v,MobEffects.DAMAGE_RESISTANCE,2,1,caster);
            if(tickCount%60==0&&v.getHealth()<v.getMaxHealth()){
                v.heal(rank==3?3:2);Elements.bindFx(caster,GRACE,rank,v,14);
            }
        }
        if(tickCount%100==50){
            int n=0;
            for(var v:Elements.foes(caster,center,radius)){
                if(!enemy(v)||!Elements.hardControl(v)||v.getY()>getY()+2)continue;
                Elements.snare(caster,v,ROOTS,1,30);
                if(v instanceof Mob mob && mob.canAttack(this))mob.setTarget(this);
                if(++n==4)break;
            }
            Sigils.fx(caster,TREE,rank,Elements.FIELD,position(),new Vec3(radius,24,0));
        }
        if(tickCount%180==100) {
            var fruit=spawnAtLocation(new ItemStack(FRUIT.get()),3.65f);
            if(fruit!=null){
                float a=tickCount*.044f;
                fruit.setDeltaMovement(Math.cos(a)*.23,.07,Math.sin(a)*.23);
                fruit.setDefaultPickUpDelay();
                playSound(SoundEvents.AMETHYST_BLOCK_CHIME,1,1.3f);
            }
        }
    }
}
