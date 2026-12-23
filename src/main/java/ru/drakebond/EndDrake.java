package ru.drakebond;

import ru.drakebond.legacy.dragon.TameableDragon;
import ru.drakebond.legacy.dragon.breed.*;
import ru.drakebond.realm.DragonRealm;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import net.minecraft.world.level.Level;

/** The stable Alpha 1 entity id now runs the integrated Dragon Mounts engine. */
public final class EndDrake extends TameableDragon {
    private static final EntityDataAccessor<Long> STRIKE =
        SynchedEntityData.defineId(EndDrake.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> FLYING =
        SynchedEntityData.defineId(EndDrake.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> BREATH =
        SynchedEntityData.defineId(EndDrake.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> FOCUS =
        SynchedEntityData.defineId(EndDrake.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> REACH =
        SynchedEntityData.defineId(EndDrake.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> FORM =
        SynchedEntityData.defineId(EndDrake.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Vector3f> RUSH =
        SynchedEntityData.defineId(EndDrake.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> WARD =
        SynchedEntityData.defineId(EndDrake.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> VEILED =
        SynchedEntityData.defineId(EndDrake.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> WILD_LEVEL =
        SynchedEntityData.defineId(EndDrake.class, EntityDataSerializers.INT);
    WildDragon wild;
    final CompanionCombat combat = new CompanionCombat(this);
    private final FlightBank turn = new FlightBank();
    private final SaddleLayout saddle = new SaddleLayout();

    @Override public void tick() {
        super.tick();
        turn.update(position(), (isTame() || isWild()) && isFlying() && isAlive());
        saddle.update(position(),isFlying());
        if(isServer() && isAlive() && isVehicle() && getControllingPassenger()==null){
            // A disconnect can leave the guests on board. Land first. An
            // obstructed exit can be retried without ejecting anybody in midair.
            if(tickCount%5==0 && SaddleExit.grounded(this)){
                for(Entity passenger:getPassengers())if(passenger instanceof Player guest
                        && !isOwnedBy(guest) && SaddleExit.find(this,guest)!=null)guest.stopRiding();
            }
        }
    }

    public float bank(float partial) { return turn.angle(partial); }

    public boolean isWild(){return entityData.get(WILD_LEVEL)>0;}
    void makeWild(CompoundTag state){
        if(wild!=null || isTame() || !isServer())return;
        // Natural adults have their own schedule, never the hatchling hunting goals.
        goalSelector.removeAllGoals(g->true);
        targetSelector.removeAllGoals(g->true);
        entityData.set(WILD_LEVEL,Rules.level(Drakebond.xp(Drakebond.data(this))));
        wild=new WildDragon(this,state);
    }

    @Override protected Component getTypeName(){
        return isWild()?Component.translatable("drakebond.wild.name",super.getTypeName(),entityData.get(WILD_LEVEL)):super.getTypeName();
    }
    @Override public boolean shouldRenderAtSqrDistance(double distance){
        return isWild()?distance<512*512:super.shouldRenderAtSqrDistance(distance);
    }
    private boolean untameable(){return isWild() || level().dimension()==DragonRealm.KEY;}
    @Override public InteractionResult mobInteract(Player player,InteractionHand hand){
        if(!isTame() && untameable()){
            if(player instanceof ServerPlayer p && getBreed()!=null &&
                    getBreed().tamingItems().contains(player.getItemInHand(hand).getItem().builtInRegistryHolder()))
                p.displayClientMessage(Component.translatable("drakebond.wild.untameable"),true);
            return InteractionResult.PASS;
        }
        return super.mobInteract(player,hand);
    }
    @Override public void tamedFor(Player player,boolean success){
        if(!untameable())super.tamedFor(player,success);
    }
    @Override public void tame(Player player){
        if(!untameable())super.tame(player);
    }
    @Override public boolean canBeLeashed(Player player){return !isWild() && super.canBeLeashed(player);}
    @Override public boolean hurt(DamageSource source,float damage){
        boolean accepted=super.hurt(source,damage);
        if(accepted && wild!=null && isAlive() && source.getEntity() instanceof LivingEntity attacker)
            wild.provoke(attacker);
        return accepted;
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        if(wild!=null)wild.tick();
    }

    @Override public Player getControllingPassenger(){
        // Packet replay and a returning owner can change vanilla passenger order.
        // A guest in the first position must never inherit the controls.
        if(!isVehicle() || !isTame())return null;
        for(var e:getPassengers())if(e instanceof Player p && p.isAlive() && !p.isRemoved()
                && p.getUUID().equals(getOwnerUUID()))return p;
        return null;
    }

    public boolean hasGuests(){
        return isVehicle() && (getPassengers().size()>1 || getControllingPassenger()==null);
    }

    @Override protected boolean couldAcceptPassenger(){
        return getPassengers().size()<SaddleLayout.CAPACITY && super.couldAcceptPassenger();
    }

    @Override protected boolean canAddPassenger(Entity entity){
        return entity instanceof Player p && p.isAlive() && !p.isSpectator() && isSaddled()
                && isSaddleable() && SaddleLayout.canBoard(getPassengers().size(),isOwnedBy(p),getControllingPassenger()!=null);
    }

    public InteractionResult board(Player player){
        if(player.isSpectator()||player.isPassenger()||!isSaddleable()||!isSaddled())return InteractionResult.PASS;
        if(!canAddPassenger(player)){
            if(player instanceof ServerPlayer p)p.displayClientMessage(Component.translatable(
                    getPassengers().size()>=SaddleLayout.CAPACITY?"drakebond.mount.full":"drakebond.mount.owner_first"),true);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if(isServer() && player.startRiding(this)){
            if(isOwnedBy(player)){
                getNavigation().stop();
                combat.stop();
                setTarget(null);
                setOrderedToSit(false);
                setInSittingPose(false);
            }
            for(Entity e:getPassengers())positionRider(e);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public float sharedPitch(float pt){
        return saddle.pitch(pt)*(1-breathWeight(pt));
    }

    @Override protected void positionRider(Entity rider,MoveFunction move){
        if(!hasPassenger(rider))return;
        Player pilot=getControllingPassenger();
        int seat=0;
        if(rider!=pilot){
            for(var p:getPassengers()){
                if(p==pilot)continue;
                seat++;
                if(p==rider)break;
            }
        }
        int guests=getPassengers().size()-(pilot==null?0:1);
        Vec3 shift=SaddleLayout.offset(getScale(),seat,guests,yBodyRot,
                guests==0?0:sharedPitch(1),guests==0?0:bank(1));
        move.accept(rider,getX()+shift.x,getY()+getPassengersRidingOffset()+rider.getMyRidingOffset()+shift.y,getZ()+shift.z);
        rider.fallDistance=0;
        rider.setYBodyRot(yBodyRot);
    }

    @Override public boolean doHurtTarget(Entity target) {
        if (Drakebond.pet(this) && EndCombat.parent(target) instanceof EnderDragon boss) {
            Entity part = EndCombat.nearest(target,getEyePosition());
            if (!EndCombat.hurt(part,EndCombat.source(this,EndCombat.MELEE),
                    (float)getAttributeValue(Attributes.ATTACK_DAMAGE))) return false;
            doEnchantDamageEffects(this,boss);
            return true;
        }
        return super.doHurtTarget(target);
    }

    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 pos = isTame() ? SaddleExit.find(this, passenger) : null;
        if (pos == null) return super.getDismountLocationForPassenger(passenger);
        passenger.fallDistance = 0;
        passenger.setDeltaMovement(Vec3.ZERO);
        return pos;
    }

    @Override protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(3, new CompanionCombat.Defend(this));
        goalSelector.addGoal(4, new CompanionLanding(this));
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STRIKE, 0L);
        entityData.define(FLYING, false);
        entityData.define(BREATH, 0);
        entityData.define(FOCUS, new Vector3f());
        entityData.define(REACH, 0f);
        entityData.define(FORM, 0L);
        entityData.define(RUSH, new Vector3f());
        entityData.define(WARD, 0);
        entityData.define(VEILED, false);
        entityData.define(WILD_LEVEL,0);
    }

    void armor(int id) { entityData.set(WARD,id); }
    int armor() { return entityData.get(WARD); }
    void veil(boolean on) { entityData.set(VEILED,on); }
    public boolean veiled() { return entityData.get(VEILED); }

    void perform(int id) { entityData.set(FORM, level().getGameTime()<<8 | id+1); }
    public ElementPose elementPose(float partial) {
        return ElementPose.sample(entityData.get(FORM),level().getGameTime(),partial);
    }

    void rush(Vec3 velocity) {
        entityData.set(RUSH,velocity.toVector3f());
        if(velocity==Vec3.ZERO && !isVehicle())setDeltaMovement(getDeltaMovement().scale(.15));
    }
    boolean rushing() { return entityData.get(RUSH).lengthSquared()>.0001f; }
    public Vec3 skyMotion(){
        int art=(int)(entityData.get(FORM)&255)-1;
        return (art==Art.DASH || art==Art.DIVE) && rushing()?new Vec3(entityData.get(RUSH)):Vec3.ZERO;
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);
        if(key==RUSH && !rushing() && isVehicle()){
            // The local rider owns vehicle motion. Also bleed off the residual burst
            // here when the server clears it, or flight drag carries us past the reticle.
            setDeltaMovement(getDeltaMovement().scale(.12));
        }
    }

    @Override public void travel(Vec3 input) {
        if(!rushing()||!isAlive()){
            super.travel(input);
            return;
        }
        // The controlling client drives mounted travel. Both sides use the same
        // collision-aware movement instead of teleporting the rider across blocks.
        if(isControlledByLocalInstance()) {
            Vec3 v=new Vec3(entityData.get(RUSH));
            if(!isFlying()) v=new Vec3(v.x,onGround()?-.08:Math.max(-.55,getDeltaMovement().y-.08),v.z);
            setDeltaMovement(v);
            move(MoverType.SELF,v);
            setDeltaMovement(getDeltaMovement().scale(.3));
        }
        calculateEntityAnimation(isFlying());
    }

    void breathe(int state, Vec3 offset, float reach) {
        entityData.set(FOCUS, offset.toVector3f());
        entityData.set(REACH, reach);
        entityData.set(BREATH, state);
    }

    boolean breathing() { return entityData.get(BREATH) != 0; }
    public float breathWeight(float pt) {
        return breathing() ? BreathPose.blend((entityData.get(BREATH) & 255) + pt) : 0;
    }

    private BreathPose cachedPose;
    private int cachedTick, cachedState;
    private float cachedPartial;

    public BreathPose breathPose(float pt) {
        int state = entityData.get(BREATH);
        if (state == 0) return null;
        if (cachedPose == null || cachedTick != tickCount || cachedPartial != pt || cachedState != state) {
            cachedState = state;
            cachedPartial = pt;
            cachedTick = tickCount;
            cachedPose = new BreathPose(getPosition(pt), Mth.rotLerp(pt, yBodyRotO, yBodyRot),
                    bank(pt), getScale(), new Vec3(entityData.get(FOCUS)), state, pt, entityData.get(REACH));
        }
        return cachedPose;
    }

    @Override public void setFlying(boolean flying) {
        super.setFlying(flying);
        if (isServer()) entityData.set(FLYING, flying);
    }

    @Override public boolean shouldFly() {
        if(rushing() && (isTame()||isWild()) && School.of(this)==School.AETHER)return true;
        // A low pursuit may never cross the usual height threshold on a remote client.
        if (!isServer() && (isTame()||isWild()) && !hasLocalDriver()) return entityData.get(FLYING);
        return super.shouldFly();
    }

    void showStrike(DragonStrike strike) {
        entityData.set(STRIKE, strike == null ? 0L : strike.encode(level().getGameTime()));
    }

    public DragonStrike.Frame strikeFrame(float partial) {
        return DragonStrike.frame(entityData.get(STRIKE), level().getGameTime(), partial);
    }

    public EndDrake(EntityType<? extends EndDrake> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }
    void setEndBreedForLegacyEgg() {
        var breed = BreedRegistry.registry(level().registryAccess()).get(DragonBreed.BuiltIn.END);
        if (breed != null) setBreed(breed);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);
        if(wild!=null)tag.put("WildRoam",wild.save());
    }
    @Override public void readAdditionalSaveData(CompoundTag original) {
        boolean legacy = !original.contains(NBT_BREED, 8)
            && (original.contains("Harness") || original.contains("Clutches") || original.contains("GrowthDuration"));
        CompoundTag tag = original;
        if (legacy) {
            tag = original.copy();
            tag.putString(NBT_BREED, "drakebond:end");
            tag.putBoolean("Saddle", tag.getBoolean("Harness"));
            tag.putInt("ReproCount", Math.max(0, tag.getInt("Clutches")));
            int ticks=tag.getInt("Age"), previous=tag.getInt("GrowthDuration");
            if (ticks < 0 && previous > 0) tag.putInt("Age", Math.round(Math.max(-1f,ticks/(float)previous)*BASE_GROWTH_TIME));
        }
        super.readAdditionalSaveData(tag);
        if(tag.contains("WildRoam",10))makeWild(tag.getCompound("WildRoam"));
        if (legacy && tag.contains("Health",99))
            setHealth(net.minecraft.util.Mth.clamp(tag.getFloat("Health"),0F,getMaxHealth()));
    }
}
