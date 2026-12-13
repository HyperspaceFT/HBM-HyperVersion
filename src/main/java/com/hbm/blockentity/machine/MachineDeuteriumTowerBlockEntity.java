package com.hbm.blockentity.machine;

import com.hbm.blockentity.NtmBlockEntityTypes;
import com.hbm.blocks.DummyableBlock;
import com.hbm.util.fauxpointtwelve.DirPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Original TileEntityDeuteriumTower: the extractor with 50,000 / 5,000 mB tanks (:15-19), a 100,000 HE battery (:62-65) and eight
 * connection points on the four bottom cells (:21-35).
 * <p>
 * The original merges the eight points into one pass-through node per tank (TileEntityLoadedBase.java:63-66) and joins the two sides of each
 * bottom cell into one power node (:54-60); NEO subscribes at each point on its own, so cables and ducts are not connected through the machine.
 */
public class MachineDeuteriumTowerBlockEntity extends MachineDeuteriumExtractorBlockEntity {

    /** :62-65. */
    public static final long TOWER_MAX_POWER = 100_000L;

    private AABB renderBox;

    public MachineDeuteriumTowerBlockEntity(BlockPos pos, BlockState state) {
        super(NtmBlockEntityTypes.MACHINE_DEUTERIUM_TOWER.get(), pos, state, 50_000, 5_000);
    }

    @Override
    public long getMaxPower() {
        return TOWER_MAX_POWER;
    }

    /**
     * The four bottom cells, each paired with one of the two sides its port faces, in the order of the original getPorts (:21-35);
     * rot is the original's getRotation(DOWN). MachineDeuteriumTowerBlock places its proxies from this list, so the proxies and the
     * connections cannot drift apart.
     */
    public static DirPos[] getPortProxies(BlockPos core, Direction dir) {
        Direction rot = dir.getCounterClockWise();
        Direction back = dir.getOpposite();

        return new DirPos[] {
                new DirPos(core.relative(back), back),
                new DirPos(core.relative(back), rot.getOpposite()),
                new DirPos(core.relative(back).relative(rot), back),
                new DirPos(core.relative(back).relative(rot), rot),
                new DirPos(core, rot.getOpposite()),
                new DirPos(core, dir),
                new DirPos(core.relative(rot), dir),
                new DirPos(core.relative(rot), rot)
        };
    }

    /** One block outside each port cell in the direction its port faces (original PortDef.make). */
    @Override
    public DirPos[] getConPos() {
        DirPos[] ports = getPortProxies(this.worldPosition, this.getBlockState().getValue(DummyableBlock.FACING));
        DirPos[] conPos = new DirPos[ports.length];

        for(int i = 0; i < ports.length; i++) {
            Direction side = ports[i].getDir();
            conPos[i] = new DirPos(ports[i].makeCompat().relative(side), side);
        }

        return conPos;
    }

    /** :37-50: the 2x2 footprint in every facing with a margin, ten blocks up. */
    public AABB getRenderBoundingBox() {
        if(this.renderBox == null) {
            BlockPos pos = this.worldPosition;
            this.renderBox = new AABB(pos.getX() - 1, pos.getY(), pos.getZ() - 1, pos.getX() + 2, pos.getY() + 10, pos.getZ() + 2);
        }
        return this.renderBox;
    }
}
