package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

/** One prepaid throw. The outcome is decided once and saved with the flight. */
final class CrownSignal extends Entity implements ItemSupplier, IEntityAdditionalSpawnData {
    private Vec3 from=Vec3.ZERO,end=Vec3.ZERO;
    private ItemStack item=new ItemStack(CrownLocator.ITEM.get());
    private boolean recover;
    private int age;

    CrownSignal(EntityType<? extends CrownSignal> type,Level world){
        super(type,world);
        noPhysics=true;
    }

    void launch(Vec3 origin,BlockPos entrance,ItemStack held,boolean creative){
        from=origin;
        end=LocatorPath.end(from,entrance);
        setPos(origin);
        item=held.copyWithCount(1);
        recover=!creative && LocatorPath.returns(random.nextInt(4));
    }

    @Override public ItemStack getItem(){return item;}
    // The usual culling distance for a .25 block entity is shorter than the arc.
    @Override public boolean shouldRenderAtSqrDistance(double distance){return distance<96*96;}
    @Override protected void defineSynchedData(){}
    @Override public boolean canChangeDimensions(){return false;}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override public void tick(){
        super.tick();
        if(isRemoved())return;
        Vec3 point=LocatorPath.at(from,end,++age);
        setPos(point);
        if(level().isClientSide){
            if(age<=LocatorPath.FLY || age%4==0){
                level().addParticle(ParticleTypes.SMALL_FLAME,point.x,point.y,point.z,0,.012,0);
                if(age%2==0)level().addParticle(ParticleTypes.SMOKE,point.x,point.y,point.z,0,.014,0);
            }
        }else if(age>=LocatorPath.FLY+LocatorPath.HOVER){
            finish((ServerLevel)level());
            discard();
        }
    }

    private void finish(ServerLevel level){
        if(recover){
            // A signal passes through terrain. Let the item fall from the last clear spot.
            Vec3 drop=end;
            for(int t=LocatorPath.FLY;t>=0;t--){
                Vec3 p=LocatorPath.at(from,end,t);
                if(level.noCollision(EntityType.ITEM.getDimensions().makeBoundingBox(p))){
                    drop=p;
                    break;
                }
            }
            ItemEntity result=new ItemEntity(level,drop.x,drop.y,drop.z,item.copyWithCount(1),0,.05,0);
            result.setDefaultPickUpDelay();
            level.addFreshEntity(result);
            level.playSound(null,blockPosition(),SoundEvents.ENDER_EYE_DEATH,SoundSource.PLAYERS,.65f,1.3f);
        }else{
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM,item),getX(),getY(),getZ(),14,.11,.11,.11,.105);
            level.sendParticles(ParticleTypes.SMALL_FLAME,getX(),getY(),getZ(),7,.12,.12,.12,.04);
            level.playSound(null,blockPosition(),SoundEvents.COPPER_BREAK,SoundSource.PLAYERS,.9f,1.35f);
        }
    }

    @Override public void writeSpawnData(FriendlyByteBuf buf){
        buf.writeDouble(from.x).writeDouble(from.y).writeDouble(from.z);
        buf.writeDouble(end.x).writeDouble(end.y).writeDouble(end.z);
        buf.writeVarInt(age);
    }
    @Override public void readSpawnData(FriendlyByteBuf buf){
        from=new Vec3(buf.readDouble(),buf.readDouble(),buf.readDouble());
        end=new Vec3(buf.readDouble(),buf.readDouble(),buf.readDouble());
        age=buf.readVarInt();
    }

    @Override protected void addAdditionalSaveData(CompoundTag n){
        n.putDouble("SourceX",from.x);n.putDouble("SourceY",from.y);n.putDouble("SourceZ",from.z);
        n.putDouble("EndX",end.x);n.putDouble("EndY",end.y);n.putDouble("EndZ",end.z);
        n.putInt("FlightTicks",age);
        n.putBoolean("Recover",recover);
        n.put("Item",item.save(new CompoundTag()));
    }
    @Override protected void readAdditionalSaveData(CompoundTag n){
        from=new Vec3(n.getDouble("SourceX"),n.getDouble("SourceY"),n.getDouble("SourceZ"));
        end=new Vec3(n.getDouble("EndX"),n.getDouble("EndY"),n.getDouble("EndZ"));
        age=n.getInt("FlightTicks");
        ItemStack stored=ItemStack.of(n.getCompound("Item"));
        recover=n.getBoolean("Recover") && stored.is(CrownLocator.ITEM.get());
        if(recover)item=stored.copyWithCount(1);
    }
}
