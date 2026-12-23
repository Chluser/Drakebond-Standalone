package ru.drakebond;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.*;

import static ru.drakebond.Art.*;

/** The logical server owns all active effects. No flags, target references or buffs
 * are written to entity NBT. Each dimension has its own short, bounded death history. */
final class Otherworld {
    private static final Map<ServerLevel,Scene> scenes=new IdentityHashMap<>();
    private static final class Scene {
        final List<RealmCast> casts=new ArrayList<>();
        final Deque<Remnant> dead=new ArrayDeque<>();
        final Map<LivingEntity,Silence> dry=new IdentityHashMap<>();
        boolean empty(){return casts.isEmpty() && dry.isEmpty() && dead.isEmpty();}
    }
    record Remnant(EntityType<?> type,Vec3 pos,long expires){}
    private record Silence(EndDrake dragon,UUID owner,long expires){}
    private static Scene scene(ServerLevel w){return scenes.computeIfAbsent(w,l->new Scene());}

    static boolean begin(EndDrake d,int art,int rank,Vec3 point,Vec3 dir,LivingEntity target,ServerPlayer rider) {
        ServerLevel w=(ServerLevel)d.level();
        var cast=new RealmCast(d,art,rank,point,dir,target,rider);
        String error=cast.prepare();
        if(error!=null){
            if(rider!=null)SpellEngine.say(rider,"drakebond.element."+error);
            return false;
        }
        var active=scene(w).casts;
        for(var f:active)if(f.dragon==d && (f.id==art || f.moves()&&cast.moves())) f.close();
        active.add(cast);
        d.perform(art);
        ElementSounds.cast(d,art,d.getEyePosition());
        Sigils.fx(d,art,rank,Elements.CAST,d.position(),dir);
        return true;
    }
    static void breakVeil(EndDrake d){
        Scene s=scenes.get(d.level());
        if(s==null)return;
        for(var f:s.casts)if(f.id==VEIL&&f.dragon==d)f.close();
    }
    private static EndDrake veiled(Entity x){
        if(x==null)return null;
        if(x instanceof EndDrake d && d.veiled())return d;
        return x.getVehicle() instanceof EndDrake d && d.veiled() && d.getControllingPassenger()==x?d:null;
    }

    static void denyHealing(EndDrake d,LivingEntity v,int rank) {
        if(!Elements.hardControl(v))return;
        Scene s=scene((ServerLevel)d.level());
        long until=d.level().getGameTime()+ElementRules.duration(WITHER,rank);
        var prev=s.dry.get(v);
        if(prev==null || prev.expires<until)s.dry.put(v,new Silence(d,d.getOwnerUUID(),until));
        if(prev==null)Sigils.fx(d,WITHER,rank,RealmFx.MARK,v.position(),new Vec3(v.getId(),until-d.level().getGameTime(),0));
    }
    @SubscribeEvent public void heal(LivingHealEvent e){
        LivingEntity v=e.getEntity();
        if(!(v.level() instanceof ServerLevel w))return;
        var s=scenes.get(w);if(s==null)return;
        var mute=s.dry.get(v);
        if(mute!=null && mute.expires>w.getGameTime() && Drakebond.caster(mute.dragon) && mute.dragon.level()==w
                && Objects.equals(mute.owner,mute.dragon.getOwnerUUID()) && Elements.enemy(mute.dragon,v))e.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST) public void death(LivingDeathEvent e){
        if(!(e.getEntity() instanceof Mob mob)||!(mob.level() instanceof ServerLevel w)
                ||!Revenant.eligible(mob))return;
        // Only remember deaths close to an eligible pet. Never serialize gear, UUIDs, AI, inventories or loot.
        if(w.getEntitiesOfClass(EndDrake.class,mob.getBoundingBox().inflate(40),
                d->Drakebond.caster(d)&&School.of(d)==School.GHOST).isEmpty())return;
        var q=scene(w).dead;
        if(q.size()>=64)q.removeFirst();
        q.addLast(new Remnant(mob.getType(),mob.position(),w.getGameTime()+600));
    }
    static List<Remnant> fallen(EndDrake d,int rank,boolean take) {
        var s=scenes.get(d.level());
        List<Remnant> picked=new ArrayList<>();
        if(s==null)return picked;
        double max=range(ARMY,rank);
        for(var it=s.dead.descendingIterator();it.hasNext() && picked.size()<RealmRules.limit(ARMY,rank);){
            var soul=it.next();
            if(soul.expires<=d.level().getGameTime() || d.distanceToSqr(soul.pos)>max*max
                    || !RealmSpace.loaded(d.level(),soul.pos,2))continue;
            picked.add(soul);
            if(take)it.remove();
        }
        return picked;
    }

    static boolean hostile(EndDrake d,Projectile p) {
        if(!p.isAlive() || p.getDeltaMovement().lengthSqr()<.001 || p instanceof ThrownTrident
                || !(p instanceof AbstractArrow || p instanceof AbstractHurtingProjectile || p instanceof ShulkerBullet))return false;
        return p.getOwner() instanceof LivingEntity shooter && Elements.enemy(d,shooter)
                && (!Elements.friend(d,shooter)||shooter instanceof Enemy||shooter==d.getTarget());
    }
    static void reflect(EndDrake d,int rank) {
        int r=range(ROAR,rank);
        Vec3 center=EndCombat.center(d);
        Sigils.fx(d,ROAR,rank,RealmFx.NOVA,center,new Vec3(r,0,0));
        for(var p:d.level().getEntitiesOfClass(Projectile.class,d.getBoundingBox().inflate(r))) {
            if(p instanceof ShulkerBullet||!hostile(d,p)||p.distanceToSqr(center)>r*r ||
                    p.getDeltaMovement().dot(center.subtract(p.position()))<=0||!Targeting.clear(d,center,p.position()))continue;
            Vec3 away=p.getOwner().getEyePosition().subtract(p.position()).normalize();
            p.setOwner(d);
            p.setDeltaMovement(away.scale(Math.min(3,Math.max(1,p.getDeltaMovement().length()))));
            if(p instanceof AbstractHurtingProjectile h) {
                h.xPower=away.x*.1;h.yPower=away.y*.1;h.zPower=away.z*.1;
            }
            p.hurtMarked=true;p.hasImpulse=true;
            Sigils.fx(d,ROAR,rank,RealmFx.STREAK,p.position(),away.scale(1.7));
        }
    }

    @SubscribeEvent public void impact(ProjectileImpactEvent e){
        if(!(e.getProjectile().level() instanceof ServerLevel)||!(e.getProjectile().getOwner() instanceof EndDrake d)
                ||!Drakebond.caster(d)||!(e.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult hit))return;
        if(EndCombat.parent(hit.getEntity()) instanceof LivingEntity v&&!Elements.enemy(d,v))
            e.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
    }
    private static boolean afraid(Scene s,LivingEntity v){
        for(var f:s.casts)if(f.id==DREAD && f.frightened(v))return true;
        return false;
    }
    @SubscribeEvent public void target(LivingChangeTargetEvent e){
        var v=e.getEntity();
        if(!(v.level() instanceof ServerLevel w)||e.getNewTarget()==null)return;
        Scene s=scenes.get(w);
        if(veiled(e.getNewTarget())!=null || s!=null && afraid(s,v))e.setNewTarget(null);
    }
    @SubscribeEvent public void attack(LivingAttackEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel w))return;
        var s=scenes.get(w);if(s==null)return;
        var source=e.getSource();
        if(source.getEntity() instanceof LivingEntity attacker){
            if(afraid(s,attacker)){e.setCanceled(true);return;}
            if(source.getDirectEntity() instanceof Projectile && attacker instanceof EndDrake d && Drakebond.caster(d)
                    && !Elements.enemy(d,e.getEntity())){e.setCanceled(true);return;}
            EndDrake ghost=veiled(attacker);
            if(ghost!=null&&(source.is(DamageTypes.PLAYER_ATTACK)||source.is(DamageTypes.MOB_ATTACK)
                    ||source.is(EndCombat.MELEE)||source.getDirectEntity() instanceof Projectile))breakVeil(ghost);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOW) public void hurt(LivingHurtEvent e){
        var victim=e.getEntity();
        if(!(victim.level() instanceof ServerLevel w)||e.getAmount()<=0||e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        Scene s=scenes.get(w);if(s==null)return;
        for(var f:s.casts)if(f.active())f.hurt(e);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void damage(LivingDamageEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel w)||e.getAmount()<=0)return;
        var s=scenes.get(w);if(s==null)return;
        for(var f:s.casts)if(f.id==ECHO && f.active() && f.target==e.getEntity())f.record(e.getAmount());
    }
    @SubscribeEvent public void knock(LivingKnockBackEvent e){
        if(e.getEntity() instanceof EndDrake d && d.armor()==BASTION)e.setCanceled(true);
    }

    @SubscribeEvent public void step(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel w))return;
        Scene s=scenes.get(w);if(s==null)return;
        for(int k=s.casts.size()-1;k>=0;k--){
            var f=s.casts.get(k);
            if(!f.valid() || !f.tick()) {f.close();s.casts.remove(k);}
        }
        long now=w.getGameTime();
        while(!s.dead.isEmpty() && s.dead.peekFirst().expires<=now)s.dead.removeFirst();
        s.dry.entrySet().removeIf(x->!x.getKey().isAlive() || x.getValue().expires<=now || x.getValue().dragon.isRemoved());
        if(s.empty())scenes.remove(w);
    }
    @SubscribeEvent public void unload(LevelEvent.Unload event){
        if(event.getLevel() instanceof ServerLevel w){
            Scene s=scenes.remove(w);
            if(s!=null)s.casts.forEach(RealmCast::close);
        }
    }
    @SubscribeEvent public void stop(ServerStoppedEvent event){scenes.clear();}
}
