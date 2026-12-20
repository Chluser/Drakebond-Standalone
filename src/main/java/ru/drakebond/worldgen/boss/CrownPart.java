package ru.drakebond.worldgen.boss;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;

import java.util.ArrayList;
import java.util.function.Function;

/** Forge tracks these with the parent on both sides. They never spawn or save independently. */
final class CrownPart extends PartEntity<CrownMotherEntity> {
    private final EntityDimensions size;
    private final Function<CrownPose,Vec3> center;
    private final float multiplier;

    private CrownPart(CrownMotherEntity parent, float width, float height, float multiplier,
                      Function<CrownPose,Vec3> center) {
        super(parent);
        this.size=EntityDimensions.fixed(width,height);
        this.center=center;
        this.multiplier=multiplier;
        refreshDimensions();
    }

    static CrownPart[] create(CrownMotherEntity mother) {
        var parts=new ArrayList<CrownPart>();
        parts.add(new CrownPart(mother,1.64f,1.64f,1.15f,p -> p.world(p.head.point())));
        parts.add(new CrownPart(mother,1.45f,1.24f,1.15f,p ->
                p.world(p.head.point()).lerp(p.mouth(),.68)));
        for (int i=0;i<7;i+=2) {
            int joint=i;
            float width=1.48f-.067f*i;
            parts.add(new CrownPart(mother,width,width,1,p -> p.world(p.neck[joint].point())));
        }
        // The parent retains its central movement and damage box.
        for (int z : new int[]{0,48})
            parts.add(new CrownPart(mother,2.25f,2.25f,1,p -> p.world(new Vec3(0,16,z))));
        for (int i=0;i<12;i++) {
            int joint=i;
            float width=1.48f-i*.099f;
            parts.add(new CrownPart(mother,width,width,.65f,p -> p.world(p.tail[joint].point())));
        }
        for (int side : new int[]{-1,1}) {
            for (int distance : new int[]{7,20,33,46,59,72})
                parts.add(new CrownPart(mother,1.38f,1.36f,.65f,p -> p.wing(side,distance)));
        }
        return parts.toArray(CrownPart[]::new);
    }

    void follow(CrownPose pose) {
        Vec3 at=center.apply(pose);
        setOldPosAndRot();
        setPos(at.x,at.y-size.height*.5,at.z);
        if (getParent().tickCount<=1) setOldPosAndRot();
    }

    @Override public EntityDimensions getDimensions(Pose pose) { return size; }
    @Override public boolean isPickable() { return getParent().isAlive(); }
    @Override public boolean is(Entity other) { return other==this || other==getParent(); }
    @Override public boolean hurt(DamageSource source,float amount) {
        return !isInvulnerableTo(source) && getParent().hurt(source,amount*multiplier);
    }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
