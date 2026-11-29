package com.hbm.acceptance.mixin;

import com.hbm.blockentity.machine.rbmk.RBMKAutoloaderBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The piston value the client last received from the server (deserialize), for the dump step's client fields. */
@Mixin(RBMKAutoloaderBlockEntity.class)
public interface RBMKAutoloaderAccessor {
    @Accessor("syncPiston")
    double hbmaccept$syncPiston();
}
