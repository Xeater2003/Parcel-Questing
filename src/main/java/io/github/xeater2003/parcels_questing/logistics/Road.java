package io.github.xeater2003.parcels_questing.logistics;

import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** The way a van drives: it follows road blocks away from the front of its garage. */
public final class Road {
    /** Which blocks count as road; pack makers can add to it with a datapack or KubeJS. */
    public static final TagKey<Block> TAG = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ParcelsQuesting.MOD_ID, "road"));
    public static final int SHORTEST = 8;
    public static final int LONGEST = 32;

    private Road() {
    }

    /** The road blocks in driving order; straight on where possible, one block up or down at most. */
    public static List<BlockPos> from(Level level, BlockPos garage, Direction facing) {
        List<BlockPos> road = new ArrayList<>();
        BlockPos at = garage.relative(facing).below();
        if (!drivable(level, at)) return road;
        road.add(at);
        Direction heading = facing;
        next:
        while (road.size() < LONGEST) {
            for (Direction turn : new Direction[]{heading, heading.getClockWise(), heading.getCounterClockWise()}) {
                for (int step : new int[]{0, 1, -1}) {
                    BlockPos to = at.relative(turn).above(step);
                    if (!road.contains(to) && drivable(level, to)) {
                        road.add(to);
                        at = to;
                        heading = turn;
                        continue next;
                    }
                }
            }
            break;
        }
        return road;
    }

    private static boolean drivable(Level level, BlockPos pos) {
        if (!level.isLoaded(pos) || !level.getBlockState(pos).is(TAG)) return false;
        BlockPos above = pos.above();
        VoxelShape shape = level.getBlockState(above).getCollisionShape(level, above);
        // Snow layers, carpets and the like are fine to drive over.
        return shape.isEmpty() || shape.max(Direction.Axis.Y) <= 0.2;
    }
}
