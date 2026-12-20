package ru.drakebond.worldgen.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import ru.drakebond.CrownBossSpells;
import ru.drakebond.CrownBossSpells.Skill;
import ru.drakebond.legacy.dragon.TameableDragon;
import ru.drakebond.legacy.dragon.breed.BreedRegistry;
import ru.drakebond.legacy.dragon.breed.DragonBreed;

import java.util.Arrays;
import java.util.ArrayList;
import org.joml.Vector3f;

public final class CrownMotherEntity extends TameableDragon implements Enemy {
    private static final int DORMANT=0, WAKE=1, ASCEND=2, AIR=3, DESCEND=4, LAND=5, RETURN=6;
    private static final float MAX_HEALTH=164;
    private static final int GROUND_TIME=142, AIR_TIME=206, ABANDON=180;
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(CrownMotherEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(CrownMotherEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> STRIKE = SynchedEntityData.defineId(CrownMotherEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Vector3f> FOCUS = SynchedEntityData.defineId(CrownMotherEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> BODY = SynchedEntityData.defineId(CrownMotherEntity.class, EntityDataSerializers.FLOAT);
    private static final double STANDOFF=11.6;
    private static final Skill[] SKILLS=Skill.values();
    // Clockwise oval stays well inside the hooked ribs. The south part never descends over the altar.
    private static final double ORBIT_X=17, ORBIT_Z=14;
    private final ServerBossEvent bar = new ServerBossEvent(
            Component.translatable("entity.drakebond.crown_mother"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_12);
    private final int[] ready=new int[SKILLS.length], uses=new int[SKILLS.length];
    @Nullable private BlockPos arena;
    private int phaseTime, emptyTicks, attackWait, wrap, stalled;
    private double angle;
    private Vec3 landing;
    @Nullable private Skill winding;
    private final ArrayList<CrownBossSpells.Active> spells=new ArrayList<>();
    private final CrownPart[] parts;
    private CrownPose rig;
    private long poseTime;
    private Vec3 focus=new Vec3(0,0,16), lastFocus=focus;
    private float sit=1,lastSit=1,air,lastAir;
    @Nullable private Vec3 breathPoint;
    @Nullable private ServerPlayer attackTarget;
    @Nullable private java.util.UUID lastAttacker;
    private long lastAttackedTick;

    public CrownMotherEntity(EntityType<? extends CrownMotherEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setNoGravity(true);
        parts=CrownPart.create(this);
        // Reserve a contiguous id range as Forge does for the Ender Dragon.
        setId(ENTITY_COUNTER.getAndAdd(parts.length+1)+1);
        xpReward=100;
        bar.setVisible(false);
    }

    public static AttributeSupplier.Builder attributes() {
        return TameableDragon.createAttributes().add(Attributes.MAX_HEALTH,MAX_HEALTH)
                .add(Attributes.ARMOR,4).add(Attributes.ATTACK_DAMAGE,11)
                .add(Attributes.FOLLOW_RANGE,64);
    }

    @Override protected void registerGoals() {
        // This entity has no tame/breed/wander goals and no navigation that can leave the Crown.
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MODE,DORMANT);
        entityData.define(ACTION,-1);
        entityData.define(STRIKE,0L);
        entityData.define(FOCUS,new Vector3f(0,0,16));
        entityData.define(BODY,180f);
    }

    public void bindCrown(BlockPos anchor) {
        arena=anchor.immutable();
        installBreed();
        setHealth(getMaxHealth());
        setMode(DORMANT);
        setYRot(180);
        setYBodyRot(180);
        setYHeadRot(180);
    }

    private void installBreed() {
        if (getBreed()==null) {
            var end=BreedRegistry.registry(level().registryAccess()).get(DragonBreed.BuiltIn.END);
            if (end!=null) setBreed(end);
        }
        var health=getAttribute(Attributes.MAX_HEALTH);
        if (health!=null && health.getBaseValue()!=MAX_HEALTH) health.setBaseValue(MAX_HEALTH);
    }

    @Override public float getScale() { return CrownPose.SCALE; }
    @Override protected Component getTypeName() { return Component.translatable("entity.drakebond.crown_mother"); }
    @Override public boolean isSaddleable() { return false; }
    @Override public boolean canBeLeashed(Player player) { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canMate(net.minecraft.world.entity.animal.Animal other) { return false; }
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) { return InteractionResult.FAIL; }
    @Override public SoundSource getSoundSource() { return SoundSource.HOSTILE; }
    @Override protected ResourceLocation getDefaultLootTable() { return BuiltInLootTables.EMPTY; }

    private int mode() { return entityData.get(MODE); }
    public boolean isDormant() { return mode()==DORMANT; }
    public boolean isMotherFlying() { int s=mode();return s==ASCEND||s==AIR||s==DESCEND||s==RETURN; }
    @Override public boolean shouldFly() { return isMotherFlying(); }
    @Override public boolean isFlying() { return isMotherFlying(); }
    public boolean isTelegraphing() { return action()!=null && untilImpact()>0; }
    public boolean activeEncounter() { return isAlive()&&arena!=null&&!isDormant()&&mode()!=RETURN; }

    private void setMode(int s) {
        entityData.set(MODE,s);
        setInSittingPose(s==DORMANT);
        phaseTime=0;
        stalled=0;
        if (s==AIR) attackWait=Math.max(attackWait,18);
        if (s==LAND) attackWait=Math.max(attackWait,19);
        if (s==DESCEND) landing=null;
    }

    private Vec3 home() { return new Vec3(arena.getX()+.5,arena.getY()-5,arena.getZ()+105.5); }

    /** A true bounded arena volume, not radius-only aggro through an adjoining wall or floor. */
    public boolean validVictim(ServerPlayer p) {
        if (arena==null||p.level()!=level()||!p.isAlive()||p.isCreative()||p.isSpectator()) return false;
        Vec3 c=home();
        double dx=(p.getX()-c.x)/37.5,dz=(p.getZ()-c.z)/26.5;
        return dx*dx+dz*dz<=1.0 && p.getY()>=c.y-1.6 && p.getY()<=c.y+9.0;
    }

    private boolean clear(Vec3 from, Vec3 to) {
        return level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this))
                .getType()==HitResult.Type.MISS;
    }

    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.minecraftforge.entity.PartEntity<?>[] getParts() { return parts; }

    @Override public void setId(int id) {
        super.setId(id);
        if (parts!=null) for (int i=0;i<parts.length;i++) parts[i].setId(id+i+1);
    }

    public float untilImpact() { return entityData.get(STRIKE)-level().getGameTime(); }
    @Nullable public Skill action() {
        int id=entityData.get(ACTION);
        return id<0 || id>=SKILLS.length ? null : SKILLS[id];
    }

    public CrownPose rig() { return rig; }
    public float sittingBlend(float partial) { return Mth.lerp(partial,lastSit,sit); }

    public CrownPose pose(float partial) {
        // ClientLevel advances its clock between entity ticks and rendering. Sample
        // the flap at the same instant as the interpolated part boxes.
        float timeLeft=(entityData.get(STRIKE)-poseTime)+1-partial;
        float phase=(float)((poseTime%36000+partial-1)*(2*Math.PI/28.8));
        return new CrownPose(getPosition(partial),Mth.rotLerp(partial,yBodyRotO,yBodyRot),
                lastFocus.lerp(focus,partial),sittingBlend(partial),
                Mth.lerp(partial,lastAir,air),phase,action(),timeLeft);
    }

    private void updatePose() {
        poseTime=level().getGameTime();
        lastSit=sit; lastAir=air; lastFocus=focus;
        sit=Mth.approach(sit,isDormant()?1:0,.085f);
        air=Mth.approach(air,isMotherFlying()?1:0,.1f);
        var f=entityData.get(FOCUS);
        focus=new Vec3(f.x,f.y,f.z);
        rig=pose(1);
        for (CrownPart part:parts) part.follow(rig);
    }

    /** Rotation of the torso follows travel on the orbit. Track the target independently from the shoulders. */
    private void steer(@Nullable ServerPlayer player) {
        Vec3 movement=getDeltaMovement();
        float yaw=getYRot();
        if (isMotherFlying() && movement.horizontalDistanceSqr()>.002) {
            yaw=Mth.approachDegrees(yaw,bearing(movement),8);
        } else if (player!=null && !isMotherFlying()) {
            yaw=Mth.approachDegrees(yaw,bearing(player.position().subtract(position())),12);
        }
        setYRot(yaw);
        Vec3 shoulder=position().add(new Vec3(0,3.19,3).yRot(-yaw*Mth.DEG_TO_RAD));
        Vec3 point=player==null ? shoulder.add(Vec3.directionFromRotation(0,yaw).scale(14))
                : player.getBoundingBox().getCenter();
        if (breathPoint!=null) point=breathPoint;
        Vec3 delta=point.subtract(shoulder);
        float relative=Mth.clamp(Mth.wrapDegrees(bearing(delta)-yaw),-119,119);
        float pitch=(float)Math.atan2(-delta.y,delta.horizontalDistance());
        float turn=Mth.approach((float)focus.x,relative*Mth.DEG_TO_RAD,.235f);
        float nod=Mth.approach((float)focus.y,Mth.clamp(pitch,-.85f,1.20f),.14f);
        entityData.set(FOCUS,new Vector3f(turn,nod,(float)Mth.clamp(delta.length(),3,70)));
        setYHeadRot(yaw+turn*Mth.RAD_TO_DEG);
    }

    private static float bearing(Vec3 v) { return (float)Math.toDegrees(Math.atan2(-v.x,v.z)); }

    private boolean sees(ServerPlayer p) {
        Vec3 start=position().add(0,isDormant()?2.45:3.05,0);
        return clear(start,p.getBoundingBox().getCenter()) || clear(start,p.getEyePosition());
    }

    private ServerPlayer findPlayer(ServerLevel level, boolean requireSight) {
        ServerPlayer best=null;
        double distance=Double.MAX_VALUE;
        for (ServerPlayer p:level.players()) {
            if (!validVictim(p)||(requireSight&&!sees(p))) continue;
            double n=distanceToSqr(p);
            if (n<distance) {best=p;distance=n;}
        }
        return best;
    }

    // At one position update per tick, vanilla three-step interpolation can continually
    // replace an unfinished turn with a position-only packet. Interpolate at render time.
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps,boolean teleport) {
        super.lerpTo(x,y,z,yaw,pitch,1,teleport);
    }

    @Override public void tick() {
        if (level() instanceof ServerLevel server && isAlive()) {
            installBreed();
            if (arena!=null) fight(server);
            else setDeltaMovement(Vec3.ZERO);
        }
        super.tick();
        if (level().isClientSide) {
            float yaw=entityData.get(BODY);
            setYRot(yaw);
            yBodyRot=yaw;
        } else entityData.set(BODY,yBodyRot);
        updatePose();
        if (level() instanceof ServerLevel server && isAlive() && arena!=null) attacks(server);
    }

    @Override public void travel(Vec3 ignored) {
        // Native collisions and networking stay intact; only this boss replaces goal walking/flight.
        if (!level().isClientSide&&isAlive()) {
            move(MoverType.SELF,getDeltaMovement());
            if (horizontalCollision||verticalCollision) stalled++;
            else stalled=0;
        }
        calculateEntityAnimation(true);
    }

    private void fight(ServerLevel level) {
        int now=tickCount;
        int s=mode();
        Vec3 c=home();
        ServerPlayer p=findPlayer(level,s==DORMANT||s==RETURN);
        if (s==DORMANT) {
            drift(c,.18,.15);
            steer(null);
            if (p!=null) {
                setMode(WAKE);
                bar.setVisible(true);
                attackWait=30;
                emptyTicks=0;
                steer(p);
                level.playSound(null,blockPosition(),SoundEvents.ENDER_DRAGON_GROWL,SoundSource.HOSTILE,1.35f,.86f);
                level.sendParticles(ParticleTypes.ASH,getX(),getY()+1.1,getZ(),24,1.5,.9,1.5,.035);
            }
            return;
        }

        if (s==RETURN) {
            clearAttack();
            bar.setVisible(false);
            if (p!=null&&Math.hypot(getX()-c.x,getZ()-c.z)<23&&Math.abs(getY()-c.y)<17) {
                setMode(AIR); emptyTicks=0; return;
            }
            Vec3 up=c.add(0,7,0);
            Vec3 to=Math.hypot(getX()-c.x,getZ()-c.z)>1.1?up:c;
            drift(to,.43,.27);
            steer(null);
            if (position().distanceToSqr(c)<.29 || ++phaseTime>155) {
                if (level.noCollision(this,getBoundingBox().move(c.subtract(position())))) setPos(c);
                setHealth(getMaxHealth());
                setDeltaMovement(Vec3.ZERO);
                setYRot(180);setYBodyRot(180);setYHeadRot(180);
                Arrays.fill(ready,0);Arrays.fill(uses,0);wrap=0;
                setMode(DORMANT);
            }
            return;
        }

        bar.setProgress(getHealthFraction());
        phaseTime++;
        if (p==null) {
            clearAttack();
            if (++emptyTicks>=ABANDON) {setMode(RETURN);return;}
        } else {
            emptyTicks=0;
        }
        switch (s) {
            case WAKE -> {
                drift(c,.17,.13);
                if (phaseTime>=37 && winding==null) setMode(ASCEND);
            }
            case ASCEND -> {
                drift(c.add(Math.cos(angle)*2.8,11,Math.sin(angle)*2.8),.37,.30);
                if (getY()>=c.y+9.8||phaseTime>=48) { angle=Math.atan2(getZ()-c.z,getX()-c.x);setMode(AIR); }
            }
            case AIR -> {
                angle+=.0205;
                Vec3 dest=c.add(Math.cos(angle)*ORBIT_X,10.4+Math.sin(angle*1.6)*2.2,Math.sin(angle)*ORBIT_Z);
                drift(dest,.55,.23);
                if (phaseTime>=AIR_TIME+(getHealthFraction()<.45?15:0)&&winding==null) setMode(DESCEND);
            }
            case DESCEND -> {
                if (landing==null || (p!=null && phaseTime<80 && phaseTime%6==0
                        && landing.subtract(p.position()).horizontalDistance()<8.5))
                    landing=groundPoint(p,c);
                Vec3 approach=landing.add(0,4.0,0);
                double horiz=Math.hypot(getX()-landing.x,getZ()-landing.z);
                drift(horiz>1.45?approach:landing,.48,.29);
                if (horiz<1.6&&(onGround()||Math.abs(getY()-landing.y)<.22)) {
                    wrap++;
                    setMode(LAND);
                    level.playSound(null,blockPosition(),SoundEvents.ENDER_DRAGON_FLAP,SoundSource.HOSTILE,.95f,.64f);
                    level.sendParticles(ParticleTypes.ASH,getX(),getY()+.26,getZ(),31,1.6,.18,1.6,.06);
                } else if (phaseTime>110||stalled>18) { landing=c;drift(c,.3,.28); }
                if (phaseTime>170) setMode(RETURN);
            }
            case LAND -> {
                Vec3 walk=p==null?c:chasePoint(p,c);
                boolean crowded=p!=null && position().subtract(p.position()).horizontalDistance()<8.35;
                if (!crowded && (winding!=null || breathPoint!=null)) walk=position();
                boolean lunging=winding==Skill.BITE && p!=null && untilImpact()<=5 && distanceToSqr(p)>8.95*8.95;
                if (lunging) {
                    Vec3 lunge=position().add(Vec3.directionFromRotation(0,getYRot()).scale(.55));
                    Vec3 step=safeGround(lunge,c);
                    if (step!=null) walk=step;
                }
                double speed=lunging?.55:winding==Skill.BUFFET?.09:crowded?.36:.29;
                drift(walk,speed,.11);
                if (phaseTime>=GROUND_TIME&&winding==null) setMode(ASCEND);
            }
        }
        steer(attackTarget!=null && validVictim(attackTarget)?attackTarget:p);
        // External block placement or portals must never drag a live encounter out of the ring.
        if (Math.hypot(getX()-c.x,getZ()-c.z)>30||getY()>c.y+21||getY()<c.y-5) {
            clearAttack();
            setMode(RETURN);
        }
        if (now%10==0) bar.setVisible(activeEncounter());
    }

    private Vec3 groundPoint(@Nullable ServerPlayer p,Vec3 c) {
        if (p==null) return c;
        // Approach from our current side, then try alternate arcs at the arena boundary.
        Vec3 away=position().subtract(p.position()).multiply(1,0,1);
        if (away.horizontalDistanceSqr()<.01) away=Vec3.directionFromRotation(0,getYRot()).reverse();
        Vec3 best=c;
        double score=Double.MAX_VALUE;
        for (int i=0;i<12;i++) {
            Vec3 offset=away.normalize().yRot(i*Mth.PI/6).scale(STANDOFF);
            Vec3 dest=safeGround(p.position().add(offset),c);
            if (dest==null) continue;
            double error=Math.abs(dest.subtract(p.position()).horizontalDistance()-STANDOFF);
            double cost=error*5+dest.subtract(position()).horizontalDistance();
            if (cost<score) { score=cost; best=dest; }
        }
        return best;
    }

    private Vec3 chasePoint(ServerPlayer p,Vec3 c) {
        Vec3 away=position().subtract(p.position()).multiply(1,0,1);
        double distance=away.length();
        if (distance<.01) away=Vec3.directionFromRotation(0,getYRot()).reverse();
        if (distance>STANDOFF-.4 && distance<STANDOFF+.4) return position();
        if (distance<STANDOFF) return groundPoint(p,c);
        Vec3 dest=safeGround(p.position().add(away.normalize().scale(STANDOFF)),c);
        return dest!=null ? dest : position();
    }

    @Nullable private Vec3 safeGround(Vec3 target,Vec3 c) {
        double x=Mth.clamp(target.x-c.x,-17.0,17.0);
        double z=Mth.clamp(target.z-c.z,-10.5,8.0);
        Vec3 result=c.add(x,0,z);
        var standing=getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(result);
        return level().noCollision(this,standing)?result:null;
    }

    private void drift(Vec3 goal,double horizontal,double vertical) {
        Vec3 d=goal.subtract(position());
        double length=Math.hypot(d.x,d.z);
        double f=length==0?0:Math.min(horizontal,length)/length;
        double dy=Mth.clamp(d.y,-vertical,vertical);
        Vec3 step=new Vec3(d.x*f,dy,d.z*f);
        if (!level().hasChunkAt(BlockPos.containing(position().add(step)))) step=Vec3.ZERO;
        setDeltaMovement(step);
    }

    private void attacks(ServerLevel level) {
        if (!activeEncounter()) return;
        ServerPlayer p=findPlayer(level,false);
        if (p==null) return;
        if (attackWait>0) attackWait--;
        spells.removeIf(cast -> !cast.tick(this));
        if (untilImpact()<-18) {
            breathPoint=null;
            if (action()!=null) entityData.set(ACTION,-1);
        }

        double gap=p.position().subtract(position()).horizontalDistance();
        boolean grounded=mode()==LAND || mode()==WAKE || (mode()==DESCEND && getY()-home().y<2);
        // Never allow camping below the chest, even during a ranged windup or a landing.
        if (grounded && gap<6.4 && Math.abs(p.getY()-getY())<4 && sees(p)
                && winding!=Skill.BUFFET && ready[Skill.BUFFET.ordinal()]<=tickCount) {
            begin(Skill.BUFFET,p);
            return;
        }
        if (winding!=null) {
            if (attackTarget==null || !validVictim(attackTarget)) {
                cancelWindup();
                attackWait=6;
                return;
            }
            if (untilImpact()<=0) release(level,attackTarget);
            return;
        }
        if (attackWait>0 || !sees(p)) return;
        if (mode()==LAND && phaseTime<GROUND_TIME-12) {
            if (gap>=6.4 && gap<=STANDOFF+.4 && Math.abs(p.getY()-getY())<3.2 &&
                    ready[Skill.BITE.ordinal()]<=tickCount && facing(p,55) && canReachBite(p,gap)) {
                begin(Skill.BITE,p);
                return;
            }
            if (phaseTime<GROUND_TIME-32) choose(p,true);
        } else if (mode()==AIR && phaseTime>16 && phaseTime<AIR_TIME-28) choose(p,false);
    }

    private boolean canReachBite(ServerPlayer p,double gap) {
        if (gap<=9.4) return true;
        Vec3 toward=p.position().subtract(position()).multiply(1,0,1).normalize();
        Vec3 end=safeGround(position().add(toward.scale(3.3)),home());
        return end!=null && end.subtract(p.position()).horizontalDistance()<=9.4;
    }

    private boolean facing(ServerPlayer p,float limit) {
        return Math.abs(Mth.wrapDegrees(bearing(p.position().subtract(position()))-getYRot()))<=limit;
    }

    private void choose(ServerPlayer p,boolean ground) {
        Vec3 to=p.getBoundingBox().getCenter().subtract(rig.mouth());
        double distance=to.length();
        double bodyDistance=position().distanceTo(p.position());
        boolean aimed=facing(p,114) && distance>1.3 && clear(rig.mouth(),p.getBoundingBox().getCenter());
        Skill best=null;
        int score=Integer.MAX_VALUE;
        for (Skill sk:SKILLS) {
            int index=sk.ordinal();
            if (ready[index]>tickCount) continue;
            boolean usable=switch(sk) {
                case BLAST -> aimed && distance>=5 && distance<=38;
                case ARC -> aimed && distance>=4 && distance<=34;
                case FIRE -> aimed && distance<=13;
                case FROST -> aimed && distance<=11.5;
                case ROAR -> ground && bodyDistance<=10;
                case GRACE -> ground && getHealthFraction()<.60 && uses[index]<2;
                case BITE, BUFFET -> false;
            };
            if (!usable) continue;
            int value=uses[index]*10+(index+wrap)%SKILLS.length;
            if (sk==Skill.ROAR) value-=3;
            if (sk==Skill.GRACE) value-=5;
            if (value<score) {score=value;best=sk;}
        }
        if (best!=null) begin(best,p);
    }

    private void begin(Skill skill, ServerPlayer p) {
        winding=skill;
        attackTarget=p;
        breathPoint=null;
        entityData.set(ACTION,skill.ordinal());
        entityData.set(STRIKE,level().getGameTime()+skill.windup);
        CrownBossSpells.warn(this,skill,rig.mouth());
    }

    private void release(ServerLevel level,ServerPlayer target) {
        Skill sk=winding;
        winding=null;
        attackTarget=null;
        Vec3 from=rig.mouth();
        Vec3 point=target.getBoundingBox().getCenter();
        if (sk.ranged()) {
            // Complete the shot from the moving jaw, not the location where the windup began.
            Vec3 head=rig.world(rig.head.point());
            if (!clear(head,from) || !clear(position().add(0,3,0),head)
                    || from.subtract(head).normalize().dot(point.subtract(from).normalize())<.18) {
                cancelWindup();
                attackWait=6;
                return;
            }
        }
        int i=sk.ordinal();
        uses[i]++;
        ready[i]=tickCount+sk.cooldown;
        attackWait=sk==Skill.BITE || sk==Skill.BUFFET ? 17 : getHealthFraction()<.40?22:27;
        if (sk==Skill.FIRE || sk==Skill.FROST) breathPoint=point;
        var spell=CrownBossSpells.release(this,sk,rig,target);
        if (spell!=null) spells.add(spell);
    }

    private void cancelWindup() {
        winding=null;
        attackTarget=null;
        breathPoint=null;
        entityData.set(ACTION,-1);
    }

    private void clearAttack() {
        cancelWindup();
        spells.clear();
    }

    @Nullable private static ServerPlayer attacker(Entity source) {
        if (source instanceof ServerPlayer p) return p;
        if (source instanceof TamableAnimal t && t.getOwner() instanceof ServerPlayer p) return p;
        return null;
    }

    @Override public boolean hurt(DamageSource source,float amount) {
        ServerPlayer p=attacker(source.getEntity());
        if (!activeEncounter()||p==null||!validVictim(p)) return false;
        lastAttacker=p.getUUID();
        lastAttackedTick=level().getGameTime();
        return super.hurt(source,amount);
    }

    @Override public void die(DamageSource source) {
        boolean already=isDeadOrDying() && deathTime>0;
        super.die(source);
        if (!already&&level() instanceof ServerLevel server&&arena!=null) {
            ServerPlayer p=attacker(source.getEntity());
            if (p==null&&lastAttacker!=null&&server.getGameTime()-lastAttackedTick<=200)
                p=server.getServer().getPlayerList().getPlayer(lastAttacker);
            if (p!=null&&validVictim(p)) CrownEncounter.defeat(server,arena,getUUID(),p);
        }
        clearAttack();
        bar.setVisible(false);
    }

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }
    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override public void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        if (arena!=null) nbt.putLong("CrownAnchor",arena.asLong());
        nbt.putInt("MotherMode",mode());
        nbt.putInt("MotherPhase",phaseTime);
        nbt.putDouble("MotherAngle",angle);
        nbt.putInt("MotherRound",wrap);
        nbt.putIntArray("MotherUses",uses);
    }

    @Override public void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        if (nbt.contains("CrownAnchor",99)) arena=BlockPos.of(nbt.getLong("CrownAnchor"));
        setNoGravity(true);
        setPersistenceRequired();
        setSaddled(false);
        setTame(false);
        setBaby(false);
        installBreed();
        if (nbt.contains("Health",99)) setHealth(nbt.getFloat("Health"));
        setMode(Mth.clamp(nbt.getInt("MotherMode"),DORMANT,RETURN));
        phaseTime=Mth.clamp(nbt.getInt("MotherPhase"),0,220);
        angle=Double.isFinite(nbt.getDouble("MotherAngle"))?nbt.getDouble("MotherAngle"):0;
        wrap=Mth.clamp(nbt.getInt("MotherRound"),0,100000);
        int[] previous=nbt.getIntArray("MotherUses");
        for (int i=0;i<uses.length&&i<previous.length;i++) uses[i]=Mth.clamp(previous[i],0,1000);
        sit=lastSit=isDormant()?1:0;
        air=lastAir=isMotherFlying()?1:0;
        attackWait=28; clearAttack();
        bar.setVisible(activeEncounter());
    }
}
