package io.github.xeater2003.parcels_questing.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The rest of a garage or launch pad. Both cover 3 x 3 blocks; the station block itself is the middle of the front
 * edge and every other position holds one of these, which passes clicks, pipes and breaking on to it.
 */
public class StationPart extends Block {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** 0 to 2 from left to right seen from the back, away from the front, and up. */
    public static final IntegerProperty SIDE = IntegerProperty.create("side", 0, 2);
    public static final IntegerProperty DEPTH = IntegerProperty.create("depth", 0, 2);
    public static final IntegerProperty HEIGHT = IntegerProperty.create("height", 0, 2);

    private final MachineKind kind;

    public StationPart(Properties properties, MachineKind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SIDE, DEPTH, HEIGHT);
    }

    /** How many blocks tall the structure is. */
    public static int height(MachineKind kind) {
        return kind == MachineKind.VAN_GARAGE ? 3 : 1;
    }

    private static BlockPos at(BlockPos station, Direction facing, int side, int depth, int height) {
        Direction back = facing.getOpposite();
        return station.relative(back, depth).relative(back.getClockWise(), side - 1).above(height);
    }

    public static BlockPos station(BlockPos part, BlockState state) {
        Direction back = state.getValue(FACING).getOpposite();
        return part.relative(back, -state.getValue(DEPTH))
                .relative(back.getClockWise(), 1 - state.getValue(SIDE)).below(state.getValue(HEIGHT));
    }

    /** Where the vehicle stands: the middle of the structure. */
    public static BlockPos middle(BlockPos station, Direction facing) {
        return station.relative(facing.getOpposite());
    }

    public static boolean fits(LevelReader level, BlockPos station, Direction facing, MachineKind kind) {
        for (int side = 0; side < 3; side++) {
            for (int depth = 0; depth < 3; depth++) {
                for (int up = 0; up < height(kind); up++) {
                    BlockPos pos = at(station, facing, side, depth, up);
                    if (!pos.equals(station) && !level.getBlockState(pos).canBeReplaced()) return false;
                }
            }
        }
        return true;
    }

    public void assemble(Level level, BlockPos station, Direction facing) {
        for (int side = 0; side < 3; side++) {
            for (int depth = 0; depth < 3; depth++) {
                for (int up = 0; up < height(kind); up++) {
                    BlockPos pos = at(station, facing, side, depth, up);
                    if (pos.equals(station)) continue;
                    level.setBlockAndUpdate(pos, defaultBlockState().setValue(FACING, facing)
                            .setValue(SIDE, side).setValue(DEPTH, depth).setValue(HEIGHT, up));
                }
            }
        }
    }

    /** Takes down the parts of a station that has just been removed. */
    public void dismantle(Level level, BlockPos station, Direction facing) {
        for (int side = 0; side < 3; side++) {
            for (int depth = 0; depth < 3; depth++) {
                for (int up = 0; up < height(kind); up++) {
                    BlockPos pos = at(station, facing, side, depth, up);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(this) && station(pos, state).equals(station)) {
                        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
    }

    private static boolean standing(Level level, BlockPos station) {
        return level.getBlockState(station).getBlock() instanceof MachineBlock;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos station = station(pos, state);
        if (!standing(level, station)) return InteractionResult.PASS;
        return level.getBlockState(station).useWithoutItem(level, player, hit.withPosition(station));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos station = station(pos, state);
        if (!level.isClientSide && player.isCreative() && standing(level, station)) level.destroyBlock(station, false);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        super.onRemove(state, level, pos, next, moved);
        // Breaking any part breaks the station, which drops itself and clears the rest.
        BlockPos station = station(pos, state);
        if (!level.isClientSide && !state.is(next.getBlock()) && standing(level, station)) {
            level.destroyBlock(station, true);
        }
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack((kind == MachineKind.VAN_GARAGE ? Logistics.VAN_GARAGE : Logistics.LAUNCH_PAD).get());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int up = state.getValue(HEIGHT);
        Direction facing = state.getValue(FACING);
        if (kind == MachineKind.LAUNCH_PAD) return Block.box(0, 0, 0, 16, 3, 16);
        if (up == 2) return Block.box(0, 8, 0, 16, 11, 16);
        VoxelShape shape = up == 0 ? Block.box(0, 0, 0, 16, 2, 16) : Shapes.empty();
        Direction back = facing.getOpposite();
        if (state.getValue(DEPTH) == 2) shape = Shapes.or(shape, wall(back));
        if (state.getValue(SIDE) != 1) {
            shape = Shapes.or(shape, wall(state.getValue(SIDE) == 2 ? back.getClockWise() : back.getCounterClockWise()));
        }
        return shape;
    }

    /** A 3 pixel wall along one edge of the block. */
    private static VoxelShape wall(Direction edge) {
        return switch (edge) {
            case NORTH -> Block.box(0, 0, 0, 16, 16, 3);
            case SOUTH -> Block.box(0, 0, 13, 16, 16, 16);
            case WEST -> Block.box(0, 0, 0, 3, 16, 16);
            default -> Block.box(13, 0, 0, 16, 16, 16);
        };
    }
}
