package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import java.util.*;

import static ru.drakebond.Art.*;
import static ru.drakebond.Elements.*;
import static ru.drakebond.RealmFx.*;

/** One finite timeline per cast. Decisions, collisions and budgets are server-only. */
final class RealmCast {
    private static final UUID WIND_SPEED=UUID.fromString("dd80df5e-43ea-4ec3-8f32-636a78a25053");
    final EndDrake dragon;
    final LivingEntity target;
    final int id,rank;
    private final ServerLevel world;
    private final ServerPlayer rider;
    private final UUID owner;
    private final double radius;
    private final int m,reach,life,wind;
    private Vec3 heading;
    private Vec3 point,last;
    private final Set<UUID> struck=new HashSet<>();
    private final Set<LivingEntity> bound=new LinkedHashSet<>();
    private final List<Drop> falling=new ArrayList<>();
    private final List<Revenant> minions=new ArrayList<>();
    private int age,delay,absorbed;
    private double height,travelled;
    private float charge;
    private boolean closed,settled,airborne,started;
    private record Drop(Vec3 impact,int due){}

    RealmCast(EndDrake d,int art,int rank,Vec3 at,Vec3 dir,LivingEntity target,ServerPlayer rider) {
        this.dragon=d; this.target=target;this.rider=rider;owner=d.getOwnerUUID();id=art;this.rank=rank;
        world=(ServerLevel)d.level();
        heading=dir.lengthSqr()>.0001?dir.normalize():d.getLookAngle();
        point=at; last=center();
        m=multiplier(rank);reach=range(art,rank);life=ElementRules.duration(art,rank);
        radius=ElementRules.radius(art,rank,false);wind=ElementRules.windup(art);
    }
    boolean valid(){
        return !closed && dragon.level()==world && Drakebond.caster(dragon) && java.util.Objects.equals(owner,dragon.getOwnerUUID())
                && !dragon.isRemoved() && School.of(dragon).index(id)>=0;
    }
    boolean active(){return started && valid() && !settled;}
    boolean moves(){return id==DASH || id==DIVE;}
    private boolean enemyHere(LivingEntity x){return x!=null && x.level()==world && enemy(dragon,x);}
    private boolean sameDriver(){return rider==null?!dragon.isVehicle():dragon.getControllingPassenger()==rider;}
    String prepare(){
        if(Targeting.locks(id) && !enemyHere(target))return "lost";
        if(id==ARMY && Otherworld.fallen(dragon,rank,false).isEmpty())return "fallen";
        if(id==BLINK && RealmSpace.behind(dragon,target)==null)return "blink_site";
        if(id==DIVE && (!dragon.isFlying() || dragon.getY()-target.getY()<4))return "dive_height";
        if(id==DASH && !RealmSpace.route(dragon,heading.scale(1.45)))return "airway";
        if(id==ERUPT && (heading.horizontalDistanceSqr()<.001 || RealmSpace.floor(dragon,dragon.position(),1,7)==null))return "floor";
        if(id==RIFT){
            Vec3 ground=RealmSpace.floor(dragon,point,1,16);
            if(ground==null)return "floor";
            point=ground;
            Vec3 top=Targeting.clip(dragon,ground.add(0,.1,0),ground.add(0,11,0)).getLocation();
            height=top.y-ground.y-.6;
            if(height<3)return "high_roof";
        }
        if(id==COLLAPSE || id==GRAVITY){
            Vec3 to=point.subtract(dragon.getEyePosition()).normalize();
            point=point.subtract(to.scale(.23));
            Vec3 above=Targeting.clip(dragon,point,point.add(0,id==GRAVITY?.6:1.55,0)).getLocation();
            point=point.lerp(above,.94);
        }
        return null;
    }
    boolean tick() {
        int t=++age-wind;
        if(t<=0 && (!sameDriver()||dragon.isOrderedToSit()||dragon.isInSittingPose()))return false;
        if(t<0)return true;
        if(t==0) {
            if(Targeting.locks(id) && (!enemyHere(target) || !Targeting.visible(dragon,target,rider)
                    || EndCombat.center(target).distanceTo(dragon.getEyePosition())>reach+2)){
                refund("lost");return false;
            }
            started=true;
        }
        return switch(id){
            case VEIL -> vanish(t);
            case DREAD -> fear(t);
            case DOUBLE,ARMY -> summon(t);
            case ECHO -> echo(t);
            case ERUPT -> eruption(t);
            case CHAINS -> chains(t);
            case BASTION -> armor(t);
            case RIFT -> rift(t);
            case BOLT -> lightning(t);
            case BLADE -> blade(t);
            case DASH -> dash(t);
            case DIVE -> dive(t);
            case TEMPEST -> storm(t);
            case BLINK -> blink(t);
            case MIASMA -> cloud(t);
            case GRAVITY -> gravity(t);
            case SEAL -> seal(t);
            case COLLAPSE -> singularity(t);
            default -> false;
        };
    }
    private void refund(String key){
        Sigils.get(dragon).remove(Sigils.CD[id]);
        Sigils.get(dragon).remove("GlobalUntil");
        if(rider!=null&&sameDriver()){
            SpellEngine.say(rider,"drakebond.element."+key);
            Sigils.sendBar(dragon,rider);
        }
    }
    void close(){
        if(closed)return;
        closed=true;
        if(!started)return;
        if(moves())dragon.rush(Vec3.ZERO);
        if(id==VEIL)dragon.veil(false);
        if(id==BASTION && dragon.armor()==BASTION)dragon.armor(0);
        if(id==TEMPEST){
            var speed=dragon.getAttribute(Attributes.FLYING_SPEED);
            if(speed!=null)speed.removeModifier(WIND_SPEED);
        }
        for(var shade:minions)if(shade.isAlive())shade.dissolve();
        if(dragon.level()==world&&!dragon.isRemoved() && switch(id){
            case VEIL,DREAD,ECHO,CHAINS,BASTION,RIFT,TEMPEST,BLINK,MIASMA,GRAVITY,SEAL,COLLAPSE -> true;
            default -> false;
        })fx(RealmFx.END,center(),Vec3.ZERO);
    }

    private Vec3 center(){return EndCombat.center(dragon);}
    private void fx(int kind,Vec3 at,Vec3 data){Sigils.fx(dragon,id,rank,kind,at,data);}
    private void nova(Vec3 at,double size){fx(NOVA,at,new Vec3(size,0,0));}
    private void field(Vec3 at,double size,int ticks){fx(RealmFx.FIELD,at,new Vec3(size,ticks,0));}
    private void mark(LivingEntity x,int ticks,double size){fx(MARK,x.position(),new Vec3(x.getId(),ticks,size));}
    private void sound(String key,Vec3 at,float volume){
        if(!dragon.isSilent())ElementSounds.play(world,key,at,volume,1);
    }
    private boolean strike(LivingEntity x,Vec3 from,float base) {
        boolean bonus=!struck.contains(x.getUUID());
        if(!hit(dragon,x,from,base+(bonus?IMPACT:0)))return false;
        if(bonus)struck.add(x.getUUID());
        return true;
    }
    private static Vec3 flat(Vec3 v){return v.multiply(1,0,1).normalize();}
    private static Vec3 away(LivingEntity x,Vec3 center){return flat(x.position().subtract(center));}
    private Vec3 muzzle(){
        Vec3 mouth=dragon.getEyePosition().add(heading.scale(1.85*dragon.getScale()));
        return Targeting.clear(dragon,dragon.getEyePosition(),mouth)?mouth:dragon.getEyePosition();
    }

    // Ghost. The veil affects the current rider only and does not change saved invisibility.
    private boolean vanish(int t){
        if(t==0){
            repelEnemies(dragon,center(),reach);
            dragon.veil(true);
            field(center(),2.6,life);
            for(Mob mob:world.getEntitiesOfClass(Mob.class,dragon.getBoundingBox().inflate(40))){
                if(mob.getTarget()==dragon || rider!=null && mob.getTarget()==rider) {
                    mob.setTarget(null); mob.getNavigation().stop();
                }
            }
        }
        return t<life;
    }
    boolean frightened(LivingEntity x){return !closed && bound.contains(x) && enemyHere(x) && hardControl(x);}
    private boolean fear(int t){
        if(t==0){
            nova(center(),reach);
            for(var x:foes(dragon,center(),reach)){
                hit(dragon,x,center(),IMPACT);
                if(!hardControl(x)){
                    SpellEngine.effect(x,MobEffects.WEAKNESS,life/20,2*m,dragon);
                    continue;
                }
                bound.add(x);
                mark(x,life,.68);
                if(x instanceof Mob mob)mob.setTarget(null);
            }
        }
        if(t%4==0)for(var x:bound)if(frightened(x)){
            if(x instanceof Mob mob){mob.getNavigation().stop();mob.setTarget(null);}
            Vec3 dir=away(x,dragon.position());
            impulse(x,dir.scale(.36).add(0,x.horizontalCollision&&x.onGround()?.36:0,0),.7);
        }
        return t<life && !bound.isEmpty();
    }
    private boolean summon(int t){
        if(t==0) {
            if(id==DOUBLE)spawn(EntityType.BAT,dragon.position().add(heading.scale(2.5)).add(0,1,0));
            else for(var dead:Otherworld.fallen(dragon,rank,true))spawn(dead.type(),dead.pos());
            if(minions.isEmpty()){refund(id==ARMY?"fallen":"floor");return false;}
        }
        return t<life && minions.stream().anyMatch(Entity::isAlive);
    }
    private void spawn(EntityType<?> type,Vec3 at){
        var minion=Revenant.create(dragon,id,rank,type,at,struck);
        if(minion!=null)minions.add(minion);
    }
    void record(float amount){charge=Math.min(300,charge+Math.max(0,amount));}
    private boolean echo(int t){
        if(!enemyHere(target))return false;
        if(t==0){mark(target,life,1);fx(THREAD,muzzle(),EndCombat.center(target).subtract(muzzle()));}
        if(t<life)return true;
        settled=true; // Never record our own replay.
        Vec3 end=EndCombat.center(target);
        hit(dragon,target,end,RealmRules.echo(rank,charge));
        sound("soul_break",end,1);
        nova(end,2.1+Math.min(3,charge*.03));
        return false;
    }

    // Nether. Every patch of magma is visual only. Only the classic blast may break blocks.
    private boolean eruption(int t){
        if(t==0)point=dragon.position();
        if(t%3!=0)return true;
        Vec3 dir=flat(heading);
        Vec3 next=point.add(dir.scale(2.25));
        Vec3 ground=RealmSpace.floor(dragon,next,1.55,travelled==0?7:2.55);
        if(ground==null||!Targeting.clear(dragon,point.add(0,1.65,0),ground.add(0,1.65,0)))return false;
        point=ground;travelled+=2.25;
        fx(SURGE,point,new Vec3(radius,0,0));
        if(t%6==0)sound("magma_hit",point,.57f);
        for(var x:foes(dragon,point.add(0,.84,0),radius)){
            if(!struck.contains(x.getUUID()) && strike(x,point,baseDamage(id,rank))){
                impulse(x,dir.scale(.24).add(0,m==2?1.07:.79,0),1.32);
                if(!x.fireImmune())x.setSecondsOnFire(3*m);
            }
        }
        return travelled<reach;
    }
    private boolean chains(int t){
        if(!enemyHere(target)||!hardControl(target))return false;
        if(t==0){
            point=target.position();
            mark(target,life,radius);
            fx(THREAD,muzzle(),EndCombat.center(target).subtract(muzzle()));
            strike(target,point,baseDamage(id,rank));
        }
        Vec3 pull=point.subtract(target.position());
        if(pull.length()>reach+4)return false;
        if(pull.length()>radius){
            if(target instanceof Mob mob)mob.getNavigation().stop();
            impulse(target,pull.normalize().scale(Math.min(1.05,.2+(pull.length()-radius)*.2)),1.18);
            if(t>=delay){
                strike(target,point,baseDamage(id,rank));
                sound("chain_snap",target.position(),.73f);
                fx(SHARD,EndCombat.center(target),Vec3.ZERO);
                delay=t+20;
            }
        }
        return t<life;
    }
    private boolean armor(int t){
        if(t==0){
            dragon.armor(BASTION);field(center(),2.55,life);
        }
        if(t<life)return true;
        settled=true;
        nova(center(),reach);sound("magma_hit",center(),1.15f);
        for(var x:foes(dragon,center(),reach))if(!friend(dragon,x)){
            hit(dragon,x,center(),RealmRules.wave(rank,charge));
            impulse(x,away(x,center()).scale(.85).add(0,.44,0),1.25);
        }
        return false;
    }
    private boolean rift(int t){
        if(t==0)fx(GATE,point,new Vec3(radius,life,height));
        if(t<life-10 && t%10==0 && RealmSpace.loaded(world,point,radius+1)){
            Vec3 from=point.add(0,height,0);
            Vec3 dest=point;
            if(t>0){
                double a=t*.24,dist=(.45+world.random.nextDouble()*.47)*radius;
                dest=point.add(Math.cos(a)*dist,0,Math.sin(a)*dist);
                var choices=foes(dragon,point.add(0,1,0),radius);
                if(!choices.isEmpty() && t%20==0)dest=EndCombat.center(choices.get(world.random.nextInt(choices.size())));
            }
            Vec3 end=Targeting.clip(dragon,from,dest.add(0,-1.7,0)).getLocation();
            if(end.y<point.y-1.6)end=dest;
            end=end.add(0,.16,0);
            fx(DROP,from,end.subtract(from));
            falling.add(new Drop(end,t+9));
        }
        for(var it=falling.iterator();it.hasNext();){
            var rock=it.next();
            if(rock.due>t)continue;
            it.remove();
            Vec3 land=rock.impact;
            double size=m==1?2.45:3.4;
            if(!RealmSpace.loaded(world,land,size))continue;
            nova(land,size);
            sound("magma_hit",land,.74f);
            for(var x:foes(dragon,land,size))if(strike(x,land,baseDamage(id,rank))&&!x.fireImmune())x.setSecondsOnFire(3*m);
            if(minions.size()<RealmRules.limit(RIFT,rank))spawn(EntityType.MAGMA_CUBE,land);
        }
        return t<life || minions.stream().anyMatch(Entity::isAlive);
    }
    void hurt(LivingHurtEvent e){
        LivingEntity v=e.getEntity();
        if((id==BASTION && v==dragon)||(id==VEIL && (v==dragon || v==dragon.getControllingPassenger()))){
            float absorbed=e.getAmount()*RealmRules.reduction(id,rank);
            e.setAmount(e.getAmount()-absorbed);
            if(id==BASTION){
                charge=Math.min(80,charge+absorbed);
                fx(SHARD,center(),Vec3.ZERO);
                sound("chain_snap",center(),.48f);
            }
        }
        if(id==BLINK && (e.getSource().is(DamageTypes.PLAYER_ATTACK)||e.getSource().is(DamageTypes.MOB_ATTACK)
                ||e.getSource().is(EndCombat.MELEE)) && e.getSource().getDirectEntity()==e.getSource().getEntity()
                && (e.getSource().getEntity()==dragon || rider!=null && rider==e.getSource().getEntity() && sameDriver())
                && enemyHere(v)){
            settled=true;
            e.setAmount(e.getAmount()+damage(BLINK,rank));
            nova(EndCombat.center(v),2.6);
            sound("warp_hit",v.position(),.87f);
        }
    }

    // Aether. Lightning does not spawn vanilla bolts or set blocks on fire.
    private void arc(Vec3 start,LivingEntity x,boolean cloud){
        Vec3 end=EndCombat.center(x);
        fx(THREAD,start,end.subtract(start));
        sound("thunder_hit",end,cloud?.73f:.88f);
        fx(SHARD,end,Vec3.ZERO);
        if(cloud)strike(x,start,baseDamage(id,rank));
        else {
            struck.add(x.getUUID());
            hit(dragon,x,start,RealmRules.bolt(rank,x.isInWaterOrRain(),!x.onGround()));
        }
    }
    private boolean lightning(int t) {
        if(t%3!=0)return true;
        if(t==0) {
            last=EndCombat.center(target);arc(muzzle(),target,false);
        } else {
            var next=foes(dragon,last,radius).stream()
                    .filter(x->!x.isInvisible()&&!struck.contains(x.getUUID()))
                    .min(Comparator.comparingDouble(x->x.distanceToSqr(last))).orElse(null);
            if(next==null)return false;
            arc(last,next,false);
            last=EndCombat.center(next);
        }
        return struck.size()<RealmRules.limit(BOLT,rank);
    }
    private void sweep(Vec3 from,Vec3 to,double size,float power,boolean flat){
        AABB box=new AABB(from,to).inflate(size+4);
        for(var x:world.getEntitiesOfClass(LivingEntity.class,box)){
            if(!enemyHere(x)||struck.contains(x.getUUID()))continue;
            var contact=EndCombat.clip(x,from,to,size);
            if(contact==null)continue;
            var part=EndCombat.bounds(contact.part());
            if(flat && (part.minY>Math.max(from.y,to.y)+.94*m || part.maxY<Math.min(from.y,to.y)-.94*m))continue;
            Vec3 pos=part.getCenter();
            if(!Targeting.clear(dragon,contact.point(),pos))continue;
            if(hit(dragon,x,contact.point(),power)){
                struck.add(x.getUUID());
                impulse(x,heading.scale(.35).add(0,.12,0),1);
                sound("gale_hit",pos,.61f);
                fx(SHARD,pos,Vec3.ZERO);
            }
        }
    }
    private boolean blade(int t){
        if(t==0){
            point=muzzle();
            charge=RealmRules.momentum(rank,Math.max(dragon.getDeltaMovement().length(),dragon.position()
                    .distanceTo(new Vec3(dragon.xo,dragon.yo,dragon.zo))));
        }
        double step=Math.min(reach-travelled,1.65*m);
        Vec3 next=point.add(heading.scale(step));
        if(!RealmSpace.loaded(world,next,1))return false;
        HitResult block=Targeting.clip(dragon,point,next);
        Vec3 end=block.getLocation();
        fx(STREAK,point,end.subtract(point));
        sweep(point,end,radius,charge,true);
        travelled+=step;point=end;
        if(block.getType()!=HitResult.Type.MISS||travelled>=reach){
            fx(SHARD,end,Vec3.ZERO);
            return false;
        }
        return true;
    }
    private boolean dash(int t){
        if(!sameDriver()||dragon.isOrderedToSit())return false;
        if(t==0){
            dragon.getNavigation().stop();last=dragon.position();
            if(rider==null && enemyHere(target)){
                Vec3 aim=EndCombat.center(target);
                // The AI can drift a few blocks during anticipation. Lock its line once,
                // at release, and keep enough clearance for the feet to skim the floor.
                double feet=Math.max(target.getY()+.18,aim.y-dragon.getBbHeight()*.5);
                Vec3 delta=new Vec3(aim.x,feet,aim.z).subtract(dragon.position());
                if(delta.lengthSqr()>.1)heading=delta.normalize();
            }
        }
        Vec3 here=dragon.position();
        double covered=last.distanceTo(here);
        if(covered>6)return false;
        if(t>0) {
            travelled+=covered;
            // Cover the mount's full vertical silhouette. Both passes share the hit set.
            sweep(last,here,radius,damage(id,rank),false);
            Vec3 top=new Vec3(0,dragon.getBbHeight(),0);
            sweep(last.add(top),here.add(top),radius,damage(id,rank),false);
            if(t%2==1)fx(RING,last.add(top.scale(.5)),heading);
        }
        last=here;
        if(travelled>=reach-.15 || t>=12*m+5)return false;
        Vec3 next=heading.scale(Math.min(reach-travelled,1.59));
        if(!RealmSpace.route(dragon,next)){
            if(rider!=null||next.y>=0||!RealmSpace.route(dragon,flat(next).scale(next.length())))return false;
            heading=flat(next);next=heading.scale(next.length());
        }
        dragon.setFlying(true);
        dragon.rush(next);
        return true;
    }
    private boolean dive(int t){
        if(!sameDriver()||dragon.isOrderedToSit())return false;
        if(t==0){height=dragon.getY();point=target.position();dragon.getNavigation().stop();}
        if(!settled) {
            if(t<8 && enemyHere(target) && Targeting.visible(dragon,target,rider))point=target.position();
            Vec3 delta=point.add(0,.25,0).subtract(dragon.position());
            Vec3 v=delta.normalize().scale(Math.min(1.65,delta.length()));
            if(t%2==0)fx(RING,center(),delta.normalize());
            if(delta.length()<2.1 || !RealmSpace.route(dragon,v) || t>24*m){
                settled=true;delay=t;
                if(delta.length()<=radius+1.6){
                    Vec3 at=dragon.position().add(0,.5,0);
                    nova(at,radius);
                    sound("gale_hit",at,1.25f);
                    for(var x:foes(dragon,at,radius)){
                        hit(dragon,x,at,RealmRules.dive(rank,height-dragon.getY()));
                        impulse(x,away(x,at).scale(.85).add(0,.67,0),1.45);
                    }
                }
            }else{
                dragon.setFlying(true);dragon.rush(v);return true;
            }
        }
        if(t-delay>=10 || dragon.getY()>=height+1.5)return false;
        Vec3 up=flat(heading).scale(.52).add(0,1.22,0);
        if(!RealmSpace.route(dragon,up))up=new Vec3(0,1.12,0);
        if(!RealmSpace.route(dragon,up))return false;
        dragon.setFlying(true);dragon.rush(up);
        if((t-delay)%3==0)fx(RING,center(),up.normalize());
        return true;
    }
    private boolean storm(int t){
        if(t==0){
            field(center(),reach,life);
            var speed=dragon.getAttribute(Attributes.FLYING_SPEED);
            if(speed!=null){
                speed.removeModifier(WIND_SPEED);
                speed.addTransientModifier(new AttributeModifier(WIND_SPEED,"Drakebond Tailwind",RealmRules.boost(rank),
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
        }
        if(t>=life)return false;
        if(t%20==0){
            Vec3 from=Targeting.clip(dragon,center(),center().add(0,6.2,0)).getLocation().add(0,-.08,0);
            List<LivingEntity> candidates=foes(dragon,center(),reach);
            candidates.removeIf(x->friend(dragon,x)||x.isInvisible()||!Targeting.clear(dragon,from,EndCombat.center(x)));
            candidates.sort(Comparator.comparingDouble(x->x.distanceToSqr(dragon)));
            for(int j=0;j<Math.min(m,candidates.size());j++)arc(from,candidates.get(j),true);
        }
        return true;
    }

    // End. A bad destination never forces a teleport into terrain or detaches a passenger.
    private boolean blink(int t){
        if(t==0) {
            Vec3 spot=RealmSpace.behind(dragon,target);
            if(spot==null){refund("blink_site");return false;}
            Vec3 origin=center();
            nova(origin,2.4);
            RealmSpace.jump(dragon,spot,EndCombat.center(target));
            fx(THREAD,origin,center().subtract(origin));
            field(center(),2,life);
            sound("warp_hit",center(),.95f);
        }
        return !settled && t<life;
    }
    private boolean cloud(int t){
        if(t==0)point=muzzle();
        if(!settled) {
            double step=Math.min(reach-travelled,1.22*m);
            Vec3 next=point.add(heading.scale(step));
            if(!RealmSpace.loaded(world,next,1))return false;
            var hit=Targeting.trace(dragon,point,next,rank,config.hurtOtherPlayers,config.friendlyFire);
            fx(STREAK,point,hit.point().subtract(point));
            point=hit.point();travelled+=step;
            if(!hit.hit() && travelled<reach)return true;
            point=point.subtract(heading.scale(.1));
            settled=true;delay=t;
            field(point,radius,life);
            sound("warp_hit",point,.83f);
        }
        if(t-delay>=life || !RealmSpace.loaded(world,point,1))return false;
        if((t-delay)%20==0)for(var x:foes(dragon,point,radius)){
            // Split the pulse into a physical and an arcane half. Both damage types
            // bypass hit cooldown, only the arcane half pierces armor.
            float half=(baseDamage(id,rank)+(struck.contains(x.getUUID())?0:IMPACT))*.5f;
            boolean first=hit(dragon,x,point,half);
            boolean second=enemyHere(x) && EndCombat.hurt(EndCombat.nearest(x,point),EndCombat.source(dragon,EndCombat.ARCANE),half);
            if(first||second)struck.add(x.getUUID());
        }
        return true;
    }
    private boolean gravity(int t){
        if(t==0){
            field(point,radius,life);
            for(var x:foes(dragon,point,radius)){
                if(hardControl(x)){bound.add(x);mark(x,life,.7);}
                else hit(dragon,x,point,damage(id,rank));
            }
        }
        for(var x:bound){
            if(!enemyHere(x)||!hardControl(x)||x.distanceToSqr(point)>(radius+7)*(radius+7))continue;
            x.fallDistance=0;
            if(t<life){
                if(x instanceof Mob mob)mob.getNavigation().stop();
                boolean canRise=world.noCollision(x,x.getBoundingBox().move(0,.35,0));
                Vec3 toward=flat(point.subtract(x.position())).scale(.035);
                x.setDeltaMovement(toward.add(0,canRise&&x.getY()<point.y+3*m?.235:.073,0));
                x.hasImpulse=x.hurtMarked=true;
            }else if(t==life){
                x.setDeltaMovement(0,-1.62,0);
                x.hurtMarked=x.hasImpulse=true;
            }else if(x.onGround()||x.verticalCollision||x.isInWater()||t>=life+10){
                if(!struck.contains(x.getUUID())){
                    strike(x,x.position(),baseDamage(id,rank));
                    nova(x.position(),1.7);
                    sound("warp_hit",x.position(),.6f);
                }
            }
        }
        return t<life+10;
    }
    private boolean seal(int t){
        if(!enemyHere(target)||!hardControl(target))return false;
        if(t==0){
            point=target.position();
            airborne=!target.onGround() && target instanceof FlyingMob;
            mark(target,life,1.22);
            fx(THREAD,muzzle(),EndCombat.center(target).subtract(muzzle()));
        }
        if(t<life)return true;
        Vec3 end=target.position();
        Vec3 spot=end.distanceTo(point)>reach+10?null:RealmSpace.recall(target,point,airborne);
        if(spot!=null){
            RealmSpace.jump(target,spot,null);
            fx(THREAD,end.add(0,.6,0),spot.subtract(end));
        }
        hit(dragon,target,target.position(),RealmRules.seal(rank,end.distanceTo(point)));
        nova(EndCombat.center(target),2.8);
        sound("warp_hit",target.position(),.96f);
        return false;
    }
    private boolean singularity(int t){
        if(t==0)field(point,radius,life);
        if(!RealmSpace.loaded(world,point,1))return false;
        if(t<life){
            if(t%2==0){
                for(var x:foes(dragon,point,radius)){
                    Vec3 diff=point.subtract(EndCombat.center(x));
                    if(x instanceof Mob mob && hardControl(x))mob.getNavigation().stop();
                    double strength=Math.min(.52,diff.length()*.18);
                    impulse(x,diff.normalize().scale(strength).add(0,.105,0),.96);
                }
            }
            AABB volume=new AABB(point,point).inflate(radius);
            for(var p:world.getEntitiesOfClass(Projectile.class,volume)){
                if(!Otherworld.hostile(dragon,p)||p.distanceToSqr(point)>radius*radius ||
                        !Targeting.clear(dragon,point,p.position()))continue;
                fx(THREAD,p.position(),point.subtract(p.position()));
                p.discard();
                if(absorbed<RealmRules.limit(COLLAPSE,rank))absorbed++;
            }
            return true;
        }
        sound("void_break",point,1.22f);nova(point,radius);
        for(var x:foes(dragon,point,radius)){
            hit(dragon,x,point,RealmRules.collapse(rank,absorbed));
            impulse(x,away(x,point).scale(1.05).add(0,.55,0),1.6);
        }
        return false;
    }
}
