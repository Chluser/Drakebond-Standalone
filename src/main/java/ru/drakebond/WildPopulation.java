package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import ru.drakebond.legacy.dragon.breed.BreedRegistry;
import ru.drakebond.realm.DragonRealm;

import java.util.ArrayList;
import java.util.List;

/** Only the Dragon Realm participates. Terrain probes read already loaded chunks. */
final class WildPopulation {
    static final List<School> BREEDS=List.of(School.EMBER,School.RIME,School.TIDE,School.GROVE,
            School.GHOST,School.NETHER,School.AETHER,School.END);
    private static final int LAND_LIMIT=4, SKY_LIMIT=2;
    private static final Heightmap.Types GROUND=Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
    private static final TicketType<Integer> PASSAGE=TicketType.create("drakebond_flight",Integer::compare,24);

    @SubscribeEvent public void update(TickEvent.LevelTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel w) ||
                w.dimension()!=DragonRealm.KEY || w.getGameTime()%10!=0)return;
        var players=w.players().stream().filter(p->p.isAlive() && !p.isSpectator()).toList();
        if(players.isEmpty())return;
        int view=Math.min(24,w.getServer().getPlayerList().getViewDistance());
        int simulation=w.getServer().getPlayerList().getSimulationDistance();
        int edge=Math.max(24,16*view-26);
        var all=new ArrayList<EndDrake>(w.getEntities(Nest.DRAKE.get(),d->d.wild!=null && d.isAlive()));
        int far=16*view-4;
        int inner=Math.max(0,simulation-2)*16;
        for(var d:all){
            double nearest=Double.MAX_VALUE;
            for(var p:players)nearest=Math.min(nearest,horizontal(d,p));
            if(nearest>far*far && !d.hasCustomName() && d.getTarget()==null){d.discard();continue;}
            // In the visible ring outside simulation distance, keep only the
            // flying mob's existing chunk ticking. Never reserve a 500-block path.
            if(d.isFlying() && nearest<=far*far && nearest>inner*inner
                    && loaded(w,d.getBoundingBox().inflate(15)))
                w.getChunkSource().addRegionTicket(PASSAGE,d.chunkPosition(),2,d.getId());
        }
        if(w.getGameTime()%40!=0)return;
        all.removeIf(d->!d.isAlive());
        if(!w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING) || Art.config==null || Art.broken)return;
        int cap=Math.min(36,players.size()*(LAND_LIMIT+SKY_LIMIT)+2);
        for(ServerPlayer p:players){
            if(all.size()>=cap)break;
            int local=0,sky=0;
            for(var d:all)if(horizontal(d,p)<(edge+40)*(edge+40)){
                if(d.wild.patrol)sky++;else local++;
            }
            if(local<LAND_LIMIT && (local<2 || w.random.nextInt(5)==0)){
                EndDrake d=spawn(w,p,false,Math.min(edge,16*simulation-10));
                if(d!=null)all.add(d);
            }
            if(all.size()<cap && sky<SKY_LIMIT && (sky==0 || w.random.nextInt(6)==0)){
                EndDrake d=spawn(w,p,true,edge);
                if(d!=null)all.add(d);
            }
        }
    }

    private static double horizontal(EndDrake d,ServerPlayer p){
        double x=p.getX()-d.getX(),z=p.getZ()-d.getZ();
        return x*x+z*z;
    }

    static EndDrake spawn(ServerLevel w,ServerPlayer player,boolean patrol,int edge){
        var rng=w.random;
        for(int i=0;i<28;i++){
            double angle=rng.nextDouble()*2*Math.PI;
            double radius=patrol?edge*(.88+.12*rng.nextDouble()):Math.min(edge*.86,23+55*rng.nextDouble());
            int x=Mth.floor(player.getX()+Math.cos(angle)*radius);
            int z=Mth.floor(player.getZ()+Math.sin(angle)*radius);
            BlockPos at=new BlockPos(x,80,z);
            if((!patrol && !w.isPositionEntityTicking(at)) || !w.getWorldBorder().isWithinBounds(at))continue;
            Vec3 point;
            if(patrol){
                int min=Math.max(80,ceiling(w,x,z)+4);
                if(min>w.getMaxBuildHeight()-18)continue;
                int high=Math.min(w.getMaxBuildHeight()-16,Math.max(min+24,Math.max(166,player.getBlockY()+36)));
                point=new Vec3(x+.5,min+rng.nextInt(high-min+1),z+.5);
            }else{
                point=perch(w,x,z);
                if(point==null || Math.abs(point.y-player.getY())>85)continue;
            }
            if(w.players().stream().anyMatch(p->p.distanceToSqr(point)<18*18))continue;
            var bounds=new AABB(point,point).inflate(14,12,14);
            if(!w.getEntitiesOfClass(EndDrake.class,bounds).isEmpty())continue;
            School school=BREEDS.get(rng.nextInt(BREEDS.size()));
            // Allow repeated breeds but make a local group less likely to be identical.
            School first=school;
            if(!w.getEntitiesOfClass(EndDrake.class,bounds.inflate(80),other->other.isWild() && School.of(other)==first).isEmpty())
                school=BREEDS.get(rng.nextInt(BREEDS.size()));
            double heading=patrol?angle+Math.PI+(rng.nextDouble()-.5)*.98:rng.nextDouble()*2*Math.PI;
            EndDrake d=create(w,school,point,heading,patrol);
            if(d!=null && w.noCollision(d) && w.addFreshEntity(d)){
                if(patrol && !w.isPositionEntityTicking(at))
                    w.getChunkSource().addRegionTicket(PASSAGE,d.chunkPosition(),2,d.getId());
                return d;
            }
        }
        return null;
    }

    static EndDrake create(ServerLevel world,School school,Vec3 pos,double bearing,boolean patrol){
        var breed=BreedRegistry.get(Drakebond.ID+":"+school.key,world.registryAccess());
        if(breed==null)return null;
        EndDrake d=Nest.DRAKE.get().create(world);
        if(d==null)return null;
        d.setBreed(breed);
        d.setAge(0);
        d.updateAgeProgress();
        d.refreshDimensions();
        float yaw=(float)Math.toDegrees(bearing)-90;
        d.moveTo(pos.x,pos.y,pos.z,yaw,0);
        d.setYHeadRot(yaw);
        d.setYBodyRot(yaw);
        roll(d,school);
        CompoundTag tag=new CompoundTag();
        tag.putBoolean("Patrol",patrol);
        d.makeWild(tag);
        if(patrol)d.wild.beginFlight(bearing);
        return d;
    }

    static void roll(EndDrake d,School school){
        var random=d.getRandom();
        int first=Art.spec(d,school.spell(0)).tiers().get(0).level();
        int level=first+random.nextInt(Rules.CAP-first+1);
        var stats=Drakebond.data(d);
        stats.putInt("Xp",Rules.threshold(level));
        int[] ranks=Rules.preset(random.nextInt(3),level);
        stats.putIntArray("Ranks",ranks);
        Drakebond.apply(d,ranks,false);
        d.setHealth(d.getMaxHealth());
        var skills=Sigils.get(d);
        int[] levels=new int[Art.N];
        List<Integer> pages=new ArrayList<>();
        for(int page=0;page<Art.CARGO;page++){
            int id=school.spell(page);
            // The fruit tree permanently edits terrain and requires its owner's permission.
            if(id==Art.TREE)continue;
            int available=0;
            for(var tier:Art.spec(d,id).tiers())if(tier.level()<=level)available++;
            if(available==0 || page>0 && random.nextInt(5)==0)continue;
            levels[page]=1+random.nextInt(available);
            pages.add(page);
        }
        // Keep one reliable offensive art, even when the remaining rolls are all support.
        int offense=0;
        if(pages.contains(1) && school!=School.GHOST && school!=School.NETHER && random.nextBoolean())offense=1;
        pages.remove(Integer.valueOf(offense));
        List<Integer> chosen=new ArrayList<>();
        chosen.add(offense);
        while(chosen.size()<Sigils.SLOTS && !pages.isEmpty())chosen.add(pages.remove(random.nextInt(pages.size())));
        skills.putIntArray("Levels",levels);
        for(int s=0;s<Sigils.SLOTS;s++)Sigils.slot(skills,s,chosen.isEmpty()?-1:chosen.remove(random.nextInt(chosen.size())));
    }

    static Vec3 perch(ServerLevel w,int x,int z){
        var chunk=w.getChunkSource().getChunkNow(x>>4,z>>4);
        if(chunk==null || Math.hypot(x-8,z-8)<13)return null;
        int y=chunk.getHeight(GROUND,x&15,z&15)+1;
        if(y<-56 || y>w.getMaxBuildHeight()-12)return null;
        // A broad dry footprint, a clear vertical approach and room to spread wings.
        Vec3 point=new Vec3(x+.5,y,z+.5);
        var area=new AABB(point,point).inflate(2,0,2).expandTowards(0,9,0);
        if(!loaded(w,area.inflate(2)) || !w.getWorldBorder().isWithinBounds(area))return null;
        for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++){
            BlockPos ground=new BlockPos(x+a,y-1,z+b);
            var state=w.getBlockState(ground);
            if(a!=0 && b!=0 && !state.isFaceSturdy(w,ground,net.minecraft.core.Direction.UP)){
                ground=ground.below();
                state=w.getBlockState(ground);
            }
            if(!state.isFaceSturdy(w,ground,net.minecraft.core.Direction.UP) || state.is(Blocks.MAGMA_BLOCK)
                    || !state.getFluidState().isEmpty() || state.is(Blocks.POINTED_DRIPSTONE))return null;
        }
        return w.noCollision(null,area) && !w.containsAnyLiquid(area)?point:null;
    }

    static boolean loaded(ServerLevel w,AABB box){
        for(int x=Mth.floor(box.minX)>>4;x<=Mth.floor(box.maxX)>>4;x++)
            for(int z=Mth.floor(box.minZ)>>4;z<=Mth.floor(box.maxZ)>>4;z++)
                if(w.getChunkSource().getChunkNow(x,z)==null)return false;
        return true;
    }

    // Sample the entire footprint around a waypoint, not just its centre ray.
    static int ceiling(ServerLevel w,int x,int z){
        int max=w.getMinBuildHeight();
        for(int i=x-6;i<=x+6;){
            int endX=Math.min(x+6,i|15);
            for(int j=z-6;j<=z+6;){
                int endZ=Math.min(z+6,j|15);
                var chunk=w.getChunkSource().getChunkNow(i>>4,j>>4);
                if(chunk==null)return SkyRoute.CLOSED;
                for(int a=i;a<=endX;a++)for(int b=j;b<=endZ;b++)
                    max=Math.max(max,chunk.getHeight(GROUND,a&15,b&15)+1);
                j=endZ+1;
            }
            i=endX+1;
        }
        return max+7>=w.getMaxBuildHeight()?SkyRoute.CLOSED:max+6;
    }
}
