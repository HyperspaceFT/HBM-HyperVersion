package com.hbm.world.feature;

import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.generic.DeadPlantBlock;
import com.hbm.blocks.generic.DeadPlantBlock.DeadPlantType;
import com.hbm.blocks.generic.TallPlantBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.TallGrassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

public class OilSpot {

    // ChunkPyramid's FEATURES step has blockStateWriteRadius(1); WorldGenRegion.ensureCanWrite refuses
    // (and logs) writes further from the centre chunk, while the gaussian spread has no bound.
    private static final int FEATURE_WRITE_RADIUS = 1;

    public static void generateOilSpot(LevelAccessor level, int x, int z, int width, int count, boolean addWillows) {
        generateOilSpot(level, x, z, width, count, addWillows, false);
    }

    /**
     * @param addDeadPlants the bedrock oil deposit's 1/20 random dead plant on the topmost converted grass or dirt (MapGenBedrockOil.java:82-85);
     *                      the original fracking tower never places one
     */
    public static void generateOilSpot(LevelAccessor level, int x, int z, int width, int count, boolean addWillows, boolean addDeadPlants) {
        RandomSource random = level.getRandom();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for(int i = 0; i < count; i++) {
            int rX = x + (int) (random.nextGaussian() * width);
            int rZ = z + (int) (random.nextGaussian() * width);
            Heightmap.Types surface = Heightmap.Types.WORLD_SURFACE;
            if(level instanceof WorldGenRegion region) {
                ChunkPos center = region.getCenter();
                if(Math.abs(SectionPos.blockToSectionCoord(rX) - center.x) > FEATURE_WRITE_RADIUS
                        || Math.abs(SectionPos.blockToSectionCoord(rZ) - center.z) > FEATURE_WRITE_RADIUS) continue;
                surface = Heightmap.Types.WORLD_SURFACE_WG;
            }
            // the _WG heightmaps exist only while a chunk generates; loaded chunks (fracking tower at runtime) carry WORLD_SURFACE
            int rY = level.getHeight(surface, rX, rZ);

            for(int y = rY; y > rY - 4 && y > level.getMinBuildHeight(); y--) {
                BlockPos belowPos = new BlockPos(rX, y - 1, rZ);
                BlockState belowState = level.getBlockState(belowPos);

                pos.set(rX, y, rZ);
                BlockState groundState = level.getBlockState(pos);

                if(groundState.is(BlockTags.LEAVES)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    break;
                }

                // don't affect mustard willows (original OilSpot.java:34-36), either half
                if(groundState.is(NtmBlocks.PLANT_MUSTARD_WILLOW.get())) continue;

                if(!belowState.isFaceSturdy(level, belowPos, Direction.UP)) continue;

                // The plants wither in place (original OilSpot.java:38-57) and the loop goes on to the soil below. The heightmaps differ
                // from 1.7.10's, so every probed cell is checked rather than the original's y. Cells holding a fluid (seagrass, waterlogged
                // plants) stay, or the dead plant would take the water's place.
                if(!groundState.is(NtmBlocks.PLANT_DEAD.get()) && groundState.getFluidState().isEmpty()) {
                    witherPlant(level, pos, groundState, random);
                }

                if(groundState.is(Blocks.GRASS_BLOCK) || groundState.is(Blocks.DIRT)) {
                    BlockPos above = pos.above();
                    // The original's oy == 0 (MapGenBedrockOil.java:82): the converted soil is the surface, nothing solid stands on it.
                    // Unlike the original, a submerged soil gets no dead plant, as in the withering above, so it never takes the water's place.
                    BlockState aboveState = addDeadPlants ? level.getBlockState(above) : null;
                    boolean top = aboveState != null && aboveState.canBeReplaced() && aboveState.getFluidState().isEmpty();
                    level.setBlock(pos, random.nextInt(10) == 0 ? NtmBlocks.DIRT_OILY.get().defaultBlockState() : NtmBlocks.DIRT_DEAD.get().defaultBlockState(), 3);
                    if(addWillows && random.nextInt(50) == 0) {
                        if(level.getBlockState(above).canBeReplaced()) {
                            level.setBlock(above, NtmBlocks.PLANT_MUSTARD_WILLOW.get().defaultBlockState(), 3);
                        }
                    }
                    // After the willow, so it may replace one as in the original
                    if(top && random.nextInt(20) == 0) {
                        level.setBlock(above, DeadPlantBlock.stateOf(random.nextInt(DeadPlantType.values().length)), 3);
                    }
                    break;
                }
                if(groundState.is(Blocks.SAND) || groundState.is(Blocks.RED_SAND) || groundState.is(NtmBlocks.ORE_OIL_SAND.get())) {
                    level.setBlock(pos, groundState.is(Blocks.RED_SAND) ? NtmBlocks.SAND_RED_OILY.get().defaultBlockState() : NtmBlocks.SAND_OILY.get().defaultBlockState(), 3);
                    break;
                }
                if(groundState.is(Blocks.STONE)) {
                    level.setBlock(pos, NtmBlocks.STONE_CRACKED.get().defaultBlockState(), 3);
                    break;
                }
            }
        }
    }

    /**
     * Original OilSpot.java:39-57. Short grass and ferns become a dead grass one time in ten and vanish otherwise; the original's fern
     * branch reads the block above's metadata and is practically never taken, so no FERN here. Double plants and plant_tall lose their
     * upper half first: no neighbour update removes it during world generation, and at runtime it would drop. NEO-only, plants that are
     * not a BushBlock (sugar cane, cactus and the like) stay.
     */
    private static void witherPlant(LevelAccessor level, BlockPos pos, BlockState state, RandomSource random) {
        Block block = state.getBlock();

        if(block instanceof TallGrassBlock) {
            level.setBlock(pos, random.nextInt(10) == 0 ? DeadPlantBlock.stateOf(DeadPlantType.GRASS) : Blocks.AIR.defaultBlockState(), 3);
        } else if(block instanceof FlowerBlock) {
            level.setBlock(pos, DeadPlantBlock.stateOf(DeadPlantType.FLOWER), 3);
        } else if(block instanceof DoublePlantBlock || block instanceof TallPlantBlock) {
            if(state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER) {
                BlockPos above = pos.above();
                if(level.getBlockState(above).is(block)) level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            level.setBlock(pos, DeadPlantBlock.stateOf(DeadPlantType.BIGFLOWER), 3);
        } else if(block instanceof BushBlock) {
            level.setBlock(pos, DeadPlantBlock.stateOf(DeadPlantType.GENERIC), 3);
        }
    }
}
