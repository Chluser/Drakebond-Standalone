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

public final class CrownMotherEntity extends TameableDragon implements Enemy {
    private static final int DORMANT=0, WAKE=1, ASCEND=2, AIR=3, DESCEND=4, LAND=5, RETURN=6;
    private static final float MAX_HEALTH=164;
    private static final int GROUND_TIME=142, AIR_TIME=206, ABANDON=180;
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(CrownMotherEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> TELEGRAPH = SynchedEntityData.defineId(CrownMotherEntity.class, EntityDataSerializers.BOOLEAN);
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
    @Nullable private CrownBossSpells.Active activeSpell;
    @Nullable private ServerPlayer attackTarget;
    private Vec3 aim=Vec3.ZERO;
    private int windup;
    private boolean biting;
    @Nullable private java.util.UUID lastAttacker;
    private long lastAttackedTick;

    public CrownMotherEntity(EntityType<? extends CrownMotherEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setNoGravity(true);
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
        entityData.define(TELEGRAPH,false);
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

    @Override public float getScale() { return 1.5f; }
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
    public boolean isTelegraphing() { return entityData.get(TELEGRAPH); }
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

    private boolean sees(ServerPlayer p) { return clear(mouth(),p.getBoundingBox().getCenter()); }
    private Vec3 mouth() {
        return position().add(0,isInSittingPose()?2.45:3.05,0);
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

    @Override public void tick() {
        if (level() instanceof ServerLevel server && isAlive()) {
            installBreed();
            if (arena!=null) fight(server);
            else setDeltaMovement(Vec3.ZERO);
        }
        super.tick();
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
            if (p!=null) {
                setMode(WAKE);
                bar.setVisible(true);
                attackWait=30;
                emptyTicks=0;
                look(p.getEyePosition());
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
        if (p!=null) look(p.getEyePosition());
        if (activeSpell!=null&&!activeSpell.tick(this)) activeSpell=null;
        handleWindup(level);
        if (attackWait>0) attackWait--;

        switch (s) {
            case WAKE -> {
                drift(c,.17,.13);
                if (phaseTime>=37) setMode(ASCEND);
            }
            case ASCEND -> {
                drift(c.add(Math.cos(angle)*2.8,11,Math.sin(angle)*2.8),.37,.30);
                if (getY()>=c.y+9.8||phaseTime>=48) { angle=Math.atan2(getZ()-c.z,getX()-c.x);setMode(AIR); }
            }
            case AIR -> {
                angle+=.0205;
                Vec3 dest=c.add(Math.cos(angle)*ORBIT_X,10.4+Math.sin(angle*1.6)*2.2,Math.sin(angle)*ORBIT_Z);
                drift(dest,winding==null?.55:.29,.23);
                if (p!=null&&attackWait==0&&windup==0&&phaseTime>19&&phaseTime<AIR_TIME-28) choose(p,false);
                if (phaseTime>=AIR_TIME+(getHealthFraction()<.45?15:0)&&windup==0) setMode(DESCEND);
            }
            case DESCEND -> {
                if (landing==null) landing=groundPoint(p,c);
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
                if (windup>0) walk=position();
                drift(walk,.32,.11);
                if (p!=null&&attackWait==0&&windup==0&&phaseTime<GROUND_TIME-30) choose(p,true);
                if (phaseTime>=GROUND_TIME&&windup==0) setMode(ASCEND);
            }
        }
        // External block placement or portals must never drag a live encounter out of the ring.
        if (Math.hypot(getX()-c.x,getZ()-c.z)>30||getY()>c.y+21||getY()<c.y-5) {
            clearAttack();
            setMode(RETURN);
        }
        if (now%10==0) bar.setVisible(activeEncounter());
    }

    private Vec3 groundPoint(@Nullable ServerPlayer p,Vec3 c) {
        return p==null?c:safeGround(p.position(),c);
    }

    private Vec3 chasePoint(ServerPlayer p,Vec3 c) {
        Vec3 fromPlayer=new Vec3(getX()-p.getX(),0,getZ()-p.getZ());
        if (fromPlayer.lengthSqr()<12) return position();
        return safeGround(p.position().add(fromPlayer.normalize().scale(3.35)),c);
    }

    private Vec3 safeGround(Vec3 target,Vec3 c) {
        double x=Mth.clamp(target.x-c.x,-17.0,17.0);
        double z=Mth.clamp(target.z-c.z,-10.5,8.0);
        Vec3 result=c.add(x,0,z);
        var standing=getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(result);
        return level().noCollision(this,standing)?result:c;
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

    private void look(Vec3 target) {
        Vec3 to=target.subtract(mouth());
        if (to.horizontalDistanceSqr()<.004) return;
        float yaw=(float)Math.toDegrees(Math.atan2(-to.x,to.z));
        setYRot(Mth.approachDegrees(getYRot(),yaw,8.0f));
        setYBodyRot(Mth.approachDegrees(yBodyRot,yaw,9.0f));
        setYHeadRot(Mth.approachDegrees(getYHeadRot(),yaw,15.0f));
        setXRot(Mth.clamp((float)-Math.toDegrees(Math.atan2(to.y,to.horizontalDistance())),-45,45));
    }

    private void choose(ServerPlayer p,boolean ground) {
        double distance=mouth().distanceTo(p.getBoundingBox().getCenter());
        if (ground&&sees(p)&&distance<5.0&&(wrap+uses[Skill.ROAR.ordinal()])%3!=1
                &&ready[Skill.ROAR.ordinal()]>tickCount) {
            prepareBite(p);
            return;
        }

        Skill best=null;
        int score=Integer.MAX_VALUE;
        for (Skill sk:SKILLS) {
            int index=sk.ordinal();
            if (ready[index]>tickCount) continue;
            boolean usable=switch(sk) {
                case BLAST -> distance>=8 && distance<=35;
                case ARC -> distance>=6 && distance<=29;
                case FIRE -> distance<=13;
                case FROST -> distance<=11.5;
                case ROAR -> ground&&distance<=10;
                case GRACE -> ground&&getHealthFraction()<.60&&uses[index]<2;
            };
            if (!usable || (sk!=Skill.GRACE&&!sees(p))) continue;
            int value=uses[index]*10+(index+wrap)%SKILLS.length;
            if (ground&&sk==Skill.ROAR) value-=3;
            if (sk==Skill.GRACE) value-=5;
            if (value<score) {score=value;best=sk;}
        }
        if (best==null) {
            if (ground&&distance<5.0&&sees(p)) prepareBite(p);
            return;
        }

        winding=best;
        attackTarget=p;
        aim=p.getBoundingBox().getCenter().subtract(mouth()).normalize();
        windup=switch(best){case BLAST -> 27;case ARC -> 23;case ROAR -> 26;case FIRE,FROST -> 24;case GRACE -> 37;};
        entityData.set(TELEGRAPH,true);
        CrownBossSpells.warn(this,best,mouth(),aim);
    }

    private void prepareBite(ServerPlayer p) {
        biting=true;
        attackTarget=p;
        windup=15;
        entityData.set(TELEGRAPH,true);
        level().playSound(null,blockPosition(),SoundEvents.ENDER_DRAGON_GROWL,SoundSource.HOSTILE,.6f,1.24f);
    }

    private void handleWindup(ServerLevel level) {
        if (windup<=0) return;
        ServerPlayer p=attackTarget;
        if (p==null||!validVictim(p)) {clearAttack();attackWait=15;return;}
        if (windup>10 && winding==Skill.ARC) aim=p.getBoundingBox().getCenter().subtract(mouth()).normalize();
        if (--windup!=0) return;

        if (biting) {
            swing(InteractionHand.MAIN_HAND);
            if (distanceToSqr(p)<=25&&sees(p)) doHurtTarget(p);
            attackWait=30;
        } else if (winding!=null) {
            Skill sk=winding;
            int i=sk.ordinal();
            uses[i]++;
            ready[i]=tickCount+switch(sk){case BLAST -> 137;case ARC -> 114;case ROAR -> 150;case FIRE,FROST -> 110;case GRACE -> 540;};
            activeSpell=CrownBossSpells.release(this,sk,mouth(),aim,p);
            attackWait=getHealthFraction()<.40?27:33;
        }
        winding=null;biting=false;attackTarget=null;
        entityData.set(TELEGRAPH,false);
    }

    private void clearAttack() {
        winding=null;activeSpell=null;attackTarget=null;windup=0;biting=false;
        entityData.set(TELEGRAPH,false);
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
        attackWait=28; clearAttack();
        bar.setVisible(activeEncounter());
    }
}
