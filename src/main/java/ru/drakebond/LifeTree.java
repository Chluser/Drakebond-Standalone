package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.*;

import static ru.drakebond.Art.TREE;
import static ru.drakebond.GroveBlocks.*;

/** Real, permanent blocks. The dimension only retains the growth/harvest schedule
 * and the exact positions of this cast's own leaves until the canopy has rotted. */
final class LifeTree extends SavedData {
    private static final String KEY="drakebond_groves";
    private record Piece(BlockPos offset,int stage,Direction.Axis log,boolean fruit){}
    private static final List<Piece> PLAN=plan();
    private static List<Piece> plan(){
        var shape=new LinkedHashMap<BlockPos,Piece>();
        // Wood grows from the root, in forks of different lengths and heights.
        for(int h=1;h<=7;h++)wood(shape,0,h,0,h*4,Direction.Axis.Y);
        for(int[] b:new int[][]{{1,0,2},{0,-1,3},{-1,0,3},{0,1,4}}){
            int x=b[0],z=b[1],h=b[2];Direction.Axis axis=x==0?Direction.Axis.Z:Direction.Axis.X;
            wood(shape,x,h,z,4*h+3,axis);
            wood(shape,x,h+1,z,4*h+6,Direction.Axis.Y);
            wood(shape,x*2,h+1,z*2,4*h+9,axis);
            wood(shape,x*2,h+2,z*2,4*h+11,Direction.Axis.Y);
            wood(shape,x*2-z,h+2,z*2+x,4*h+14,x==0?Direction.Axis.X:Direction.Axis.Z);
        }
        // Split lobes around four boughs and a high crown. Pre-sort leaf waves by
        // distance from supporting wood so a clipped branch cannot grow floating leaves.
        Set<BlockPos> green=new LinkedHashSet<>();
        for(int[] center:new int[][]{{3,4,0},{0,5,-3},{-3,5,0},{0,6,3},{0,7,0}}){
            for(int y=-1;y<=2;y++)for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
                int edge=y==2?1:y==1?4:y==-1?2:5;
                if(x*x+z*z>edge)continue;
                BlockPos leaf=new BlockPos(center[0]+x,center[1]+y,center[2]+z);
                if(!shape.containsKey(leaf))green.add(leaf);
            }
        }
        int wave=0;
        while(!green.isEmpty()){
            List<BlockPos> next=new ArrayList<>();
            for(BlockPos pos:green)for(Direction side:Direction.values())if(shape.containsKey(pos.relative(side))){
                next.add(pos);break;
            }
            if(next.isEmpty())throw new IllegalStateException("Disconnected canopy");
            for(BlockPos pos:next){
                int salt=pos.getX()*17+pos.getY()*47+pos.getZ()*29;
                boolean fruit=!green.contains(pos.below())&&!shape.containsKey(pos.below())&&Math.floorMod(salt,3)!=0;
                shape.put(pos,new Piece(pos,31+wave*7+Math.floorMod(salt,6),null,fruit));
            }
            green.removeAll(next);wave++;
        }
        return shape.values().stream().sorted(Comparator.comparingInt(Piece::stage)).toList();
    }
    private static void wood(Map<BlockPos,Piece> shape,int x,int y,int z,int stage,Direction.Axis log) {
        BlockPos at=new BlockPos(x,y,z);
        shape.put(at,new Piece(at,stage,log,false));
    }
    private static LifeTree of(ServerLevel w){
        return w.getDataStorage().computeIfAbsent(LifeTree::load,LifeTree::new,KEY);
    }
    private final Map<BlockPos,Growth> growing=new HashMap<>();

    private static boolean room(ServerLevel w,ServerPlayer owner,BlockPos pos){
        return w.isInWorldBounds(pos) && w.hasChunkAt(pos) && w.getWorldBorder().isWithinBounds(pos)
                && w.isEmptyBlock(pos) && w.mayInteract(owner,pos)
                && w.getEntitiesOfClass(LivingEntity.class,new AABB(pos)).isEmpty();
    }
    private static boolean place(ServerLevel w,ServerPlayer owner,BlockPos pos,BlockState next){
        if(!room(w,owner,pos))return false;
        BlockSnapshot snapshot=BlockSnapshot.create(w.dimension(),w,pos);
        if(!w.setBlock(pos,next,Block.UPDATE_CLIENTS))return false;
        if(ForgeEventFactory.onBlockPlace(owner,snapshot,Direction.UP)){
            if(w.getBlockState(pos)==next)snapshot.restore(true,false);
            return false;
        }
        w.updateNeighborsAt(pos,next.getBlock());
        return w.getBlockState(pos)==next;
    }
    static Vec3 site(EndDrake d,Vec3 aim){
        if(!(d.level() instanceof ServerLevel w)||!(d.getOwner() instanceof ServerPlayer player))return null;
        if(!d.isVehicle()&&!ForgeEventFactory.getMobGriefingEvent(w,d))return null;
        for(int k=0;k<17;k++){
            double angle=k*Math.PI/4, reach=k==0?0:k<=8?2.35:3.85;
            Vec3 from=aim.add(Math.cos(angle)*reach,1.3,Math.sin(angle)*reach);
            if(!w.hasChunkAt(BlockPos.containing(from)))continue;
            var floor=Targeting.clip(d,from,from.add(0,-3.3,0));
            if(floor.getType()!=HitResult.Type.BLOCK)continue;
            BlockPos foot=BlockPos.containing(floor.getLocation().add(0,.04,0));
            if(!w.getBlockState(foot.below()).isFaceSturdy(w,foot.below(),Direction.UP)
                    ||of(w).growing.containsKey(foot)||!Targeting.clear(d,d.getEyePosition(),Vec3.atCenterOf(foot)))continue;
            boolean ok=true;
            for(int h=0;h<=9;h++)if(!room(w,player,foot.above(h))){ok=false;break;}
            if(ok)return Vec3.atBottomCenterOf(foot);
        }
        return null;
    }
    static boolean plant(EndDrake d,Vec3 pos,int rank){
        Vec3 center=site(d,pos);
        if(center==null || !(d.getOwner() instanceof ServerPlayer p))return false;
        ServerLevel w=(ServerLevel)d.level();
        LifeTree store=of(w);
        BlockPos root=BlockPos.containing(center);
        if(!place(w,p,root,HEART.get().defaultBlockState()))return false;
        Growth tree=new Growth(root,d.getUUID(),p.getUUID(),rank,w.getGameTime());
        store.growing.put(root,tree);
        store.setDirty();
        Sigils.fx(d,TREE,rank,Elements.BURST,center,Vec3.ZERO);
        Sigils.fx(d,TREE,rank,Elements.SPROUT,center,Vec3.ZERO);
        tree.pulse(w,d,0);
        return true;
    }
    static void tick(ServerLevel w){
        var store=of(w);
        if(store.growing.isEmpty())return;
        for(var it=store.growing.values().iterator();it.hasNext();){
            var tree=it.next();
            if(tree.tick(w,store)) {it.remove();store.setDirty();}
        }
    }

    private static final class Growth {
        final BlockPos root;
        final UUID dragon,owner;
        final int rank;
        final long planted;
        final List<BlockPos> leaves=new ArrayList<>();
        final Set<BlockPos> built=new HashSet<>();
        long expires;
        int next,fruits;
        boolean spent;

        Growth(BlockPos root,UUID dragon,UUID owner,int rank,long time){
            this.root=root;this.dragon=dragon;this.owner=owner;this.rank=rank;this.planted=time;
            expires=time+ElementRules.duration(TREE,rank);
            built.add(root);
        }
        boolean tick(ServerLevel w,LifeTree store){
            long now=w.getGameTime(),age=now-planted;
            boolean loaded=w.hasChunkAt(root);
            if(!spent&&loaded&&!w.getBlockState(root).is(HEART.get())){
                expires=Math.min(expires,now);
                spent=true;store.setDirty();
            }
            if(now>=expires)return rot(w,store,now,loaded);
            if(!loaded)return false;
            EndDrake d=w.getEntity(dragon) instanceof EndDrake pet && Drakebond.pet(pet)
                    && owner.equals(pet.getOwnerUUID()) ? pet:null;
            if(next<PLAN.size() && w.getEntity(owner) instanceof ServerPlayer p){
                int budget=14;
                while(next<PLAN.size() && PLAN.get(next).stage<=age && budget-->0){
                    sprout(w,p,PLAN.get(next++));store.setDirty();
                }
            }
            if(d!=null && age>=40 && (age%20==0 || age%100==50))pulse(w,d,age);
            if(age>=100+fruits*180L){
                drop(w);
                fruits=(int)((age-100)/180)+1;
                store.setDirty();
            }
            return false;
        }

        void sprout(ServerLevel w,ServerPlayer player,Piece part){
            BlockPos pos=root.offset(part.offset);
            boolean supported=false;
            for(Direction dir:Direction.values()){
                BlockPos neighbor=pos.relative(dir);
                if(built.contains(neighbor)&&w.hasChunkAt(neighbor)&&!w.isEmptyBlock(neighbor)){
                    supported=true;break;
                }
            }
            if(!supported)return;
            BlockState state=part.log!=null?Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,part.log)
                    :(part.fruit?FRUIT:GREEN).get().defaultBlockState();
            if(!place(w,player,pos,state))return;
            built.add(pos);
            if(part.log==null)leaves.add(pos);
            if(part.log!=null || part.fruit || next%7==0){
                w.sendParticles(ParticleTypes.HAPPY_VILLAGER,pos.getX()+.5,pos.getY()+.8,pos.getZ()+.5,4,.56,.52,.56,.02);
                if(part.log==null)w.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR,pos.getX()+.5,pos.getY(),pos.getZ()+.5,3,.6,.4,.6,.02);
            }
            if(next%19==1||next<6)w.playSound(null,pos,part.log!=null?SoundEvents.WOOD_PLACE:SoundEvents.AZALEA_LEAVES_PLACE,
                    SoundSource.BLOCKS,.66f,.66f+Math.min(.62f,next*.003f));
        }

        void drop(ServerLevel w){
            for(BlockPos leaf:leaves){
                if(!w.hasChunkAt(leaf)||!w.getBlockState(leaf).is(FRUIT.get())||!w.isEmptyBlock(leaf.below()))continue;
                Vec3 pos=Vec3.atBottomCenterOf(leaf).add(0,-.52,0);
                ItemEntity fruit=new ItemEntity(w,pos.x,pos.y,pos.z,new ItemStack(GroveEntity.FRUIT.get()));
                fruit.setDeltaMovement(pos.subtract(Vec3.atCenterOf(root)).multiply(1,0,1).normalize().scale(.09));
                fruit.setDefaultPickUpDelay();
                if(w.addFreshEntity(fruit)){
                    w.setBlockAndUpdate(leaf,GREEN.get().defaultBlockState());
                    w.sendParticles(ParticleTypes.END_ROD,pos.x,pos.y,pos.z,6,.22,.07,.22,.018);
                    w.playSound(null,leaf,SoundEvents.AZALEA_LEAVES_BREAK,SoundSource.BLOCKS,.8f,1.12f);
                }
                return;
            }
        }

        void pulse(ServerLevel w,EndDrake d,long age){
            Vec3 center=Vec3.atBottomCenterOf(root).add(0,1.35,0);
            double radius=ElementRules.radius(TREE,rank,false);
            int roots=0;
            for(var v:w.getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(radius))){
                // Start on the side of the trunk facing this creature.
                Vec3 toward=v.position().subtract(center);
                double extent=Math.max(Math.abs(toward.x),Math.abs(toward.z));
                Vec3 face=center.add(toward.multiply(1,0,1).scale(.57/Math.max(.001,extent)));
                if(!Elements.inRange(d,v,face,radius))continue;
                if(Elements.friend(d,v)){
                    if(age!=0 && age%20==0) {
                        SpellEngine.effect(v,MobEffects.DAMAGE_RESISTANCE,2,1,d);
                        if(age%60==0 && v.getHealth()<v.getMaxHealth()){
                            v.heal(rank==3?3:2);Elements.bindFx(d,Art.GRACE,rank,v,14);
                        }
                    }
                } else if(Elements.enemy(d,v)) {
                    if(age==0)Elements.hit(d,v,face,Art.IMPACT);
                    else if(age%100==50 && roots<4 && Elements.hardControl(v) && v.getY()<=root.getY()+2) {
                        Elements.snare(d,v,Art.ROOTS,1,30);
                        roots++;
                    }
                }
            }
            if(age%100==50 || age==0)
                Sigils.fx(d,TREE,rank,Elements.FIELD,Vec3.atBottomCenterOf(root).add(0,.1,0),new Vec3(radius,24,0));
        }

        boolean rot(ServerLevel w,LifeTree store,long now,boolean loaded){
            if(!spent&&loaded){
                spent=true;store.setDirty();
                if(w.getBlockState(root).is(HEART.get()))w.setBlockAndUpdate(root,Blocks.OAK_LOG.defaultBlockState());
                ElementSounds.play(w,"decay",Vec3.atCenterOf(root),.79f,1);
            }
            if((now-expires)%3!=0)return false;
            for(Iterator<BlockPos> it=leaves.iterator();it.hasNext();){
                BlockPos leaf=it.next();
                if(!w.hasChunkAt(leaf))continue;
                var state=w.getBlockState(leaf);
                if(!state.is(GREEN.get())&&!state.is(FRUIT.get())&&!state.is(AMBER.get())){
                    it.remove();store.setDirty();continue;
                }
                long age=now-expires;
                int turn=Math.floorMod(leaf.getX()*13+leaf.getZ()*7,18)+Math.max(0,9-leaf.getY()+root.getY())*6;
                if(age<turn)continue;
                boolean dead=age>=turn+26;
                if(!dead && state.is(AMBER.get()))continue;
                if(!w.setBlockAndUpdate(leaf,(dead?ROT:AMBER).get().defaultBlockState()))continue;
                if(w.random.nextInt(5)==0){
                    w.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM,leaf.getX()+.5,leaf.getY(),leaf.getZ()+.5,3,.48,.12,.48,.025);
                    if(w.random.nextInt(6)==0)w.playSound(null,leaf,SoundEvents.GRASS_BREAK,SoundSource.BLOCKS,.38f,.67f);
                }
                if(dead){it.remove();store.setDirty();}
            }
            return spent&&leaves.isEmpty();
        }
    }

    private static long[] positions(Collection<BlockPos> blocks){
        return blocks.stream().mapToLong(BlockPos::asLong).toArray();
    }
    @Override public CompoundTag save(CompoundTag out){
        ListTag trees=new ListTag();
        for(Growth g:growing.values()){
            CompoundTag t=new CompoundTag();
            t.putLong("Root",g.root.asLong());t.putUUID("Dragon",g.dragon);t.putUUID("Owner",g.owner);
            t.putInt("Rank",g.rank);t.putLong("Start",g.planted);t.putLong("End",g.expires);
            t.putInt("Next",g.next);t.putInt("Harvests",g.fruits);t.putBoolean("Spent",g.spent);
            if(g.next<PLAN.size())t.putLongArray("Built",positions(g.built));
            t.putLongArray("Leaves",positions(g.leaves));
            trees.add(t);
        }
        out.put("Trees",trees);
        return out;
    }
    static LifeTree load(CompoundTag in){
        LifeTree store=new LifeTree();
        for(Tag item:in.getList("Trees",Tag.TAG_COMPOUND)){
            CompoundTag t=(CompoundTag)item;
            if(!t.hasUUID("Dragon")||!t.hasUUID("Owner"))continue;
            Growth g=new Growth(BlockPos.of(t.getLong("Root")),t.getUUID("Dragon"),t.getUUID("Owner"),
                    t.getInt("Rank"),t.getLong("Start"));
            g.expires=t.getLong("End");
            g.next=Math.min(PLAN.size(),Math.max(0,t.getInt("Next")));
            g.fruits=t.getInt("Harvests");g.spent=t.getBoolean("Spent");
            for(long pos:t.getLongArray("Built"))g.built.add(BlockPos.of(pos));
            for(long pos:t.getLongArray("Leaves"))g.leaves.add(BlockPos.of(pos));
            store.growing.put(g.root,g);
        }
        return store;
    }
}
