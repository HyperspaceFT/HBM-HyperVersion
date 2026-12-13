package com.hbm.entity.effect;

import com.hbm.entity.NtmEntityTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

// Original EntityEMPBlast: the expanding ring of the one-shot EMP blast, purely visual.
public class EMPBlast extends Entity {

    private static final EntityDataAccessor<Integer> MAX_AGE = SynchedEntityData.defineId(EMPBlast.class, EntityDataSerializers.INT);

    public int age;
    public float scale;

    public EMPBlast(EntityType<? extends EMPBlast> entityType, Level level) {
        super(entityType, level);

        this.noCulling = true;
    }

    public EMPBlast(Level level, int maxAge) {
        this(NtmEntityTypes.EMP_BLAST.get(), level);
        this.setMaxAge(maxAge);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(MAX_AGE, 0);
    }

    @Override
    public void tick() {
        this.age++;

        // The original removes the ring on both sides; here the client only stops and waits for the server's removal.
        if(this.age >= this.getMaxAge()) {
            if(!this.level().isClientSide) this.discard();
            return;
        }

        this.scale++;
    }

    // maxAge is not saved, as in the original, so a reloaded ring has maxAge 0 and disappears on its first tick.
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.age = tag.getShort("age");
        this.scale = tag.getShort("scale");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putShort("age", (short) this.age);
        tag.putShort("scale", (short) this.scale);
    }

    public void setMaxAge(int maxAge) {
        this.entityData.set(MAX_AGE, maxAge);
    }

    public int getMaxAge() {
        return this.entityData.get(MAX_AGE);
    }
}
