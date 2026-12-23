package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import java.util.*;

import static ru.drakebond.Art.*;
import static ru.drakebond.Elements.*;
import static ru.drakebond.ElementRules.*;

/** One finite server simulation per cast. No client-supplied damage, positions or durations. */
final class ElementCast {
    final EndDrake dragon;
    final int id,rank;
    final ServerLevel world;
    private final UUID owner;
    private final Vec3 point,dir;
    private final LivingEntity target;
    private final ServerPlayer rider;
    private final int duration,m,range;
    private final double radius;
    private final boolean wet,master;
    private boolean submerged;
    private final Map<Integer,Integer> hits=new HashMap<>();
    private final Set<UUID> struck=new HashSet<>();
    private final List<Vec3> nodes=new ArrayList<>();
    private Vec3 cursor;
    private int age;
    private float armor;
    boolean finished;

    ElementCast(EndDrake d,int id,int rank,Vec3 point,Vec3 dir,LivingEntity target,ServerPlayer rider) {
        this.dragon=d;world=(ServerLevel)d.level();owner=d.getOwnerUUID();
        this.id=id;this.rank=rank;this.point=point;this.target=target;this.rider=rider;
        this.dir=dir.lengthSqr()<.001 ? Vec3.directionFromRotation(0,d.getYRot()) : dir.normalize();
        wet=d.isInWaterOrBubble() || world.getFluidState(BlockPos.containing(point)).is(net.minecraft.tags.FluidTags.WATER);
        submerged=wet || id==DEPTHS && target!=null && (target.isInWaterOrBubble()
                || world.getFluidState(target.blockPosition()).is(net.minecraft.tags.FluidTags.WATER));
        master=rank==3;m=multiplier(rank);range=range(id,rank);duration=duration(id,rank);
        radius=radius(id,rank,wet);
        armor=16*m;
    }
    boolean active(){return Drakebond.caster(dragon)&&dragon.level()==world&&Objects.equals(owner,dragon.getOwnerUUID());}
    private Vec3 middle(){return dragon.getBoundingBox().getCenter();}
    private Vec3 floor(){return dragon.position().add(0,.15,0);}
    private Vec3 forward() {
        Vec3 flat=dir.multiply(1,0,1);
        return flat.lengthSqr()>.001?flat.normalize():Vec3.directionFromRotation(0,dragon.getYRot());
    }
    private boolean validTarget() {
        return target!=null&&target.level()==world&&enemy(dragon,target)&&!target.isInvisible();
    }
    private boolean reachable() {
        return validTarget()&&Targeting.visible(dragon,target,rider)
                &&EndCombat.center(target).distanceTo(dragon.getEyePosition())<=range+1;
    }
    private void fx(int type,Vec3 at,Vec3 data){Sigils.fx(dragon,id,rank,type,at,data);}
    private void sound(Vec3 at,String key,float volume) {
        if(!dragon.isSilent())ElementSounds.play(world,key,at,volume,1);
    }
    private void pop(Vec3 at){fx(BURST,at,new Vec3(radius,0,0));}
    private int firstHit(LivingEntity victim){return struck.add(victim.getUUID())?IMPACT:0;}
    private void field(Vec3 at){fx(FIELD,at,new Vec3(radius,duration,wet?1:0));}
    private boolean castBySameDriver(){
        return rider==null?!dragon.isVehicle():rider.getVehicle()==dragon && rider.isAlive();
    }
    boolean step(){
        int t=++age-windup(id);
        if(t<0)return true;
        if(!world.hasChunkAt(BlockPos.containing(point)) && !self(id))return false;
        switch(id) {
            case FANG: return fang(t);
            case TRAIL: return trail(t);
            case METEOR: return meteors(t);
            case MANTLE,SHELL,THORNS,DOME: return ward(t);
            case PHOENIX: phoenix();break;
            case LANCE: return spear(t);
            case PRISON:
                if(reachable()){
                    hit(dragon,target,middle(),IMPACT);
                    snare(dragon,target,PRISON,rank,duration);
                }
                break;
            case BLIZZARD,VORTEX,SPORES: return area(t);
            case ZERO: freeze();break;
            case WAVE: return wave(t);
            case CLEANSE:
                for(var v:friends(dragon,middle(),range))clean(dragon,v,rank);
                repelEnemies(dragon,middle(),range);
                pop(middle());
                break;
            case DEPTHS: return pressure(t);
            case ROOTS: roots();break;
            case GUARDS: GroveEntity.summon(dragon,rank);break;
            case TREE:
                // A mob or a claim can block the site during the wind-up.
                if(!LifeTree.plant(dragon,point,rank)) {
                    Sigils.get(dragon).remove(Sigils.CD[TREE]);
                    if(rider!=null){
                        SpellEngine.say(rider,"drakebond.element.floor");
                        if(dragon.getControllingPassenger()==rider)Sigils.sendBar(dragon,rider);
                    }
                }
                break;
        }
        return false;
    }
    void stop(){
        if(id==FANG||id==TRAIL)dragon.rush(Vec3.ZERO);
        if(id==SHELL||id==THORNS)dragon.armor(0);
        if(id==SHELL&&!finished&&active())breakShell();
    }

    void supersede(){
        // A creative recast replaces the old field or ward without duplicating
        // retaliation, discharges or a stale movement impulse.
        finished=true;
        if(id==FANG||id==TRAIL)dragon.rush(Vec3.ZERO);
        if(id==SHELL||id==THORNS)dragon.armor(0);
    }

    private boolean fang(int t) {
        if(!castBySameDriver()||!reachable())return false;
        var part=EndCombat.nearest(target,middle());
        Vec3 aim=part.getBoundingBox().getCenter();
        Vec3 gap=aim.subtract(middle());
        double distance=Math.sqrt(part.getBoundingBox().distanceToSqr(middle()));
        if(distance>5.3*dragon.getScale() && t<14){
            Vec3 heading=dragon.isFlying()?gap:gap.multiply(1,0,1);
            if(heading.lengthSqr()<.01)return false;
            Vec3 dash=heading.normalize().scale(Math.min(1.14,distance-4.8*dragon.getScale()));
            if(!world.noCollision(dragon,dragon.getBoundingBox().move(dash)))return false;
            dragon.rush(dash);
            if(t%2==0)fx(LINE,middle(),dash);
            return true;
        }
        if(distance>5.8*dragon.getScale()||!Targeting.clear(dragon,middle(),aim))return false;
        boolean burns=target.isOnFire();
        if(hit(dragon,target,middle(),damage(FANG,rank))){
            fx(HIT,aim,dir);sound(aim,"bite",.98f);
            if(burns){
                pop(aim);sound(aim,"fire_hit",.61f);
                for(var foe:foes(dragon,aim,radius)){
                    hit(dragon,foe,aim,4*m);
                    foe.setSecondsOnFire(3*m);
                }
            }else target.setSecondsOnFire(3*m);
        }
        return false;
    }
    private boolean trail(int t) {
        int travel=master?24:16;
        if(t<travel && castBySameDriver()) {
            Vec3 velocity=(dragon.isFlying()?dir:forward()).scale(range/(double)travel);
            if(world.noCollision(dragon,dragon.getBoundingBox().move(velocity)))
                dragon.rush(velocity);
            else dragon.rush(Vec3.ZERO);
            Vec3 node=floor().add(0,dragon.isFlying()?.8:0,0);
            if(nodes.isEmpty()||nodes.get(nodes.size()-1).distanceToSqr(node)>1.4) {
                Vec3 back=nodes.isEmpty()?Vec3.ZERO:nodes.get(nodes.size()-1).subtract(node);
                nodes.add(node);
                fx(TRAIL_NODE,node,back);
            }
        } else if(t<=travel)dragon.rush(Vec3.ZERO);
        if(t%5==0) {
            // One damage pulse per victim regardless of overlapping trail segments.
            for(Vec3 p:nodes)for(var v:foes(dragon,p,master?1.6:1.15)){
                if(hits.getOrDefault(v.getId(),0)>t)continue;
                hits.put(v.getId(),t+15);
                hit(dragon,v,p,baseDamage(id,rank)+firstHit(v));v.setSecondsOnFire(4*m);
            }
        }
        return t<travel+duration;
    }
    private boolean meteors(int t) {
        int count=master?7:5, delay=24;
        if(t%5==0 && t/5<count){
            int k=t/5;
            double angle=2.39996*k;
            double dist=k==0?0:(master?4.7:3.3)*(.72+.13*(k%3));
            Vec3 p=point.add(Math.sin(angle)*dist,0,Math.cos(angle)*dist);
            var ground=Targeting.clip(dragon,p.add(0,2,0),p.add(0,-5,0));
            if(ground.getType()==HitResult.Type.BLOCK)p=ground.getLocation().add(0,.08,0);
            Vec3 above=Targeting.clip(dragon,p,p.add(0,19,0)).getLocation();
            nodes.add(p);
            fx(FALL,p,new Vec3(radius,Math.max(0,above.y-p.y-.15),delay));
        }
        if(t>=delay && (t-delay)%5==0) {
            Vec3 p=nodes.get((t-delay)/5);
            pop(p);sound(p,"fire_hit",.68f);
            for(var v:foes(dragon,p,radius)){
                int n=hits.getOrDefault(v.getId(),0);
                if(n>=2)continue;
                hits.put(v.getId(),n+1);
                hit(dragon,v,p,n==0?damage(id,rank):baseDamage(id,rank)*.5f);
                v.setSecondsOnFire(3*m);
                impulse(v,v.position().subtract(p).normalize().scale(.32).add(0,.22,0),.9);
            }
        }
        return t<delay+5*(count-1);
    }
    private void phoenix() {
        Vec3 center=middle();
        var nearby=foes(dragon,center,radius);
        int healed=0;
        for(var v:nearby) {
            if(!v.isOnFire())continue;
            v.clearFire();
            if(++healed<=8)fx(SIPHON,v.getBoundingBox().getCenter(),center.subtract(v.getBoundingBox().getCenter()));
        }
        dragon.heal(Math.min(healed,5)*(master?5:3));
        pop(center);
        for(var v:nearby){
            hit(dragon,v,center,damage(id,rank));
            impulse(v,v.position().subtract(center).multiply(1,0,1).normalize().scale(master?1.45:1.08).add(0,.44,0),1.6);
        }
    }

    private boolean ward(int t){
        if(t==0){
            if(id==SHELL||id==THORNS)dragon.armor(id);
            else field(middle());
        }
        if(id==MANTLE && t%20==0) {
            for(var x:foes(dragon,middle(),radius)){
                hit(dragon,x,middle(),baseDamage(id,rank)+firstHit(x));x.setSecondsOnFire(3*m);
            }
        }
        if(id==DOME) {
            Vec3 center=middle();
            if(t==0)repelEnemies(dragon,center,radius);
            if(t%10==0)for(var v:friends(dragon,center,radius)){
                SpellEngine.effect(v,MobEffects.WATER_BREATHING,3,1,dragon);
                // Night vision needs >200 ticks to prevent the vanilla warning flicker.
                SpellEngine.effect(v,MobEffects.NIGHT_VISION,12,1,dragon);
            }
            for(var p:world.getEntitiesOfClass(Projectile.class,new AABB(center,center).inflate(radius))) {
                if(p.distanceToSqr(center)>radius*radius || hits.containsKey(p.getId()))continue;
                if(p.getOwner() instanceof LivingEntity shooter && friend(dragon,shooter))continue;
                hits.put(p.getId(),1);
                p.setDeltaMovement(p.getDeltaMovement().scale(master?.16:.33));
                p.hasImpulse=true;p.hurtMarked=true;
                fx(HIT,p.position(),Vec3.ZERO);
            }
        }
        return t+1<duration;
    }

    void defend(LivingHurtEvent e) {
        if(age<windup(id)||e.getAmount()<=0)return;
        var src=e.getSource();
        if(id==SHELL){
            float absorbed=Math.min(armor,e.getAmount());
            armor-=absorbed;e.setAmount(e.getAmount()-absorbed);
            if(armor>0)sound(middle(),"ice_tap",.64f);
            if(armor<=0)breakShell();
            return;
        }
        if(id!=THORNS&&id!=MANTLE)return;
        float incoming=e.getAmount();
        if(id==THORNS)e.setAmount(incoming*(master?.61f:.76f));
        if(src.is(ELEMENTAL)||src.is(DamageTypeTags.IS_PROJECTILE)||src.is(DamageTypeTags.IS_EXPLOSION)
                ||!(src.getDirectEntity() instanceof LivingEntity attacker)||!enemy(dragon,attacker))return;
        if(id==THORNS){
            hit(dragon,attacker,middle(),firstHit(attacker)+Math.min(4*m,incoming*(master?.65f:.4f)));
            fx(HIT,attacker.getBoundingBox().getCenter(),Vec3.ZERO);
        }else attacker.setSecondsOnFire(4*m);
    }

    private void breakShell(){
        finished=true;
        fx(BREAK,middle(),Vec3.ZERO);
        sound(middle(),"shatter",1);
        for(var v:foes(dragon,middle(),radius)) {
            hit(dragon,v,middle(),4*m+IMPACT);
            SpellEngine.effect(v,MobEffects.MOVEMENT_SLOWDOWN,4*m,2,dragon);
            chill(dragon,v,30,rank);
        }
    }

    private boolean spear(int t) {
        double speed=master?3:2;
        if(t==0) {
            Vec3 eye=dragon.getEyePosition();
            var start=Targeting.clip(dragon,eye,eye.add(dir.scale(3.2*dragon.getScale())));
            cursor=start.getLocation();
            if(start.getType()!=HitResult.Type.MISS) {
                fx(HIT,cursor,dir);sound(cursor,"ice_hit",.72f);
                return false;
            }
        }
        Vec3 next=cursor.add(dir.scale(Math.min(speed,range-t*speed)));
        if(!world.hasChunkAt(BlockPos.containing(next)))return false;
        HitResult block=Targeting.clip(dragon,cursor,next);
        Vec3 end=block.getLocation();
        for(var v:world.getEntitiesOfClass(LivingEntity.class,new AABB(cursor,end).inflate(4))) {
            if(!enemy(dragon,v)||hits.containsKey(v.getId()))continue;
            var touch=EndCombat.clip(v,cursor,end,.32);
            if(touch==null)continue;
            hits.put(v.getId(),1);
            boolean encased=frozen(world,v);
            hit(dragon,v,cursor,baseDamage(id,rank)*(encased?2:1)+IMPACT);
            if(encased)shatter(dragon,v,rank);else chill(dragon,v,master?60:40,rank);
            fx(HIT,touch.point(),dir);
            if(hits.size()<=3)sound(touch.point(),encased?"shatter":"ice_hit",.81f);
        }
        fx(LINE,cursor,end.subtract(cursor));
        cursor=end;
        if(block.getType()!=HitResult.Type.MISS || (t+1)*speed>=range){
            fx(HIT,end,dir);
            if(block.getType()!=HitResult.Type.MISS)sound(end,"ice_hit",.66f);
            return false;
        }
        return true;
    }

    private boolean area(int t){
        if(t==0)field(point);
        int period=id==VORTEX?2:20;
        if(t%period!=0)return t+1<duration;
        Vec3 mid=point.add(0,.35,0);
        for(var v:foes(dragon,mid,radius)){
            if(id==BLIZZARD){
                hit(dragon,v,point,baseDamage(id,rank)+firstHit(v));
                SpellEngine.effect(v,MobEffects.MOVEMENT_SLOWDOWN,2,master?3:2,dragon);
                SpellEngine.effect(v,MobEffects.DIG_SLOWDOWN,2,master?3:2,dragon);
                chill(dragon,v,master?25:20,rank);
            }else if(id==SPORES)infect(dragon,v,rank,0,struck);
            else {
                if(firstHit(v)>0)hit(dragon,v,mid,IMPACT);
                Vec3 toward=mid.subtract(v.position());
                if(toward.lengthSqr()<.29)continue;
                double force=wet?.37:master?.28:.22;
                Vec3 pull=toward.multiply(1,wet?1:.25,1).normalize();
                impulse(v,pull.scale(force).add(-pull.z*.06,0,pull.x*.06),.82);
            }
        }
        return t+1<duration;
    }

    private void freeze(){
        var mid=middle();
        pop(mid);
        int cracks=0;
        for(var v:foes(dragon,mid,radius)){
            if(frozen(world,v)){
                shatter(dragon,v,rank);
                if(cracks++<3)sound(v.position(),"shatter",.61f);
                hit(dragon,v,mid,damage(id,rank));
            }else if(cold(world,v)>0){
                hit(dragon,v,mid,IMPACT);
                snare(dragon,v,PRISON,rank,master?100:60);
            }
        }
    }

    private boolean pressure(int t) {
        if(!validTarget() || !hardControl(target))return false;
        // A newly flooded block can contain water before Entity#isInWater is updated.
        // Latch the boost for the rest of the cast when lifting a victim out of water.
        submerged |= target.isInWaterOrBubble() || dragon.isInWaterOrBubble();
        if(t==0){
            if(!reachable())return false;
            bindFx(dragon,DEPTHS,rank,target,duration);
        }
        target.fallDistance=0;
        if(t<duration-2){
            Elements.stop(target);
            boolean rise=t<18 && world.noCollision(target,target.getBoundingBox().move(0,.29,0));
            target.setDeltaMovement(0,rise?.27:target.isInWater()?0:.075,0);
            target.hurtMarked=true;
            if(t%12==6) {
                hit(dragon,target,dragon.position(),baseDamage(id,rank)*(submerged?.375f:.25f)+IMPACT/4f);
            }
            return true;
        }
        target.setDeltaMovement(0,-1.28,0);
        target.hurtMarked=true;
        fx(HIT,target.getBoundingBox().getCenter(),Vec3.ZERO);
        sound(target.position(),"water_hit",.92f);
        return false;
    }

    private boolean wave(int t) {
        Vec3 ahead=forward();
        if(t==0){
            cursor=floor();
        }
        double speed=master?1.14:.88;
        Vec3 next=cursor.add(ahead.scale(speed));
        if(!world.hasChunkAt(BlockPos.containing(next)))return false;
        var obstacle=Targeting.clip(dragon,cursor.add(0,.8,0),next.add(0,.8,0));
        if(obstacle.getType()!=HitResult.Type.MISS)return false;
        var ground=Targeting.clip(dragon,next.add(0,.9,0),next.add(0,-1.6,0));
        cursor=ground.getType()==HitResult.Type.BLOCK ? ground.getLocation().add(0,.11,0) : next;
        double half=master?6:4;
        Vec3 center=cursor.add(0,1.1,0);
        if(t%2==0)fx(LINE,cursor,ahead.scale(speed));
        for(var v:world.getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(half+2,2,half+2))) {
            Vec3 offset=v.getBoundingBox().getCenter().subtract(center);
            if(Math.abs(offset.dot(ahead))>1.3+v.getBbWidth()*.5 || Math.abs(offset.x*ahead.z-offset.z*ahead.x)>half
                    || !Targeting.clear(dragon,center,v.getBoundingBox().getCenter()))continue;
            v.clearFire();
            if(!enemy(dragon,v))continue;
            if(hits.putIfAbsent(v.getId(),1)==null){
                hit(dragon,v,center,damage(id,rank));
                SpellEngine.effect(v,MobEffects.MOVEMENT_SLOWDOWN,2,3,dragon);
            }
            impulse(v,ahead.scale(master?.57:.44).add(0,.16,0),1.2);
        }
        if(config.breakBlocks && (rider!=null||config.autoBreakBlocks)
                && ForgeEventFactory.getMobGriefingEvent(world,dragon)){
            for(int j=-(int)half;j<=half;j++){
                BlockPos pos=BlockPos.containing(cursor.add(ahead.z*j,0,-ahead.x*j));
                if(world.hasChunkAt(pos)&&world.getBlockState(pos).is(BlockTags.FIRE)
                        &&Targeting.clear(dragon,center,Vec3.atCenterOf(pos)))world.removeBlock(pos,false);
            }
        }
        return (t+1)*speed<range;
    }

    private void roots(){
        pop(point);sound(point,"wood_hit",.69f);
        for(var x:foes(dragon,point.add(0,.35,0),radius)){
            if(!hardControl(x)||x.getY()>point.y+2.5)continue;
            hit(dragon,x,point,IMPACT);
            snare(dragon,x,ROOTS,rank,duration);
        }
    }
}
