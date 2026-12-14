package io.github.xeater2003.parcels_questing.logistics;

import io.github.xeater2003.parcels_questing.block.TeamBlock;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class MachineBlock extends TeamBlock {
    private static final VoxelShape PAD = Block.box(0, 0, 0, 16, 4, 16);
    private static final VoxelShape LAUNCH = Block.box(0, 0, 0, 16, 3, 16);
    private static final VoxelShape FLOOR = Block.box(0, 0, 0, 16, 2, 16);
    public final MachineKind kind;

    public MachineBlock(Properties properties, MachineKind kind) {
        super(properties);
        this.kind = kind;
    }

    private static VoxelShape console(Direction facing) {
        return switch (facing) {
            case NORTH -> Block.box(4, 3, 1, 12, 10, 5);
            case SOUTH -> Block.box(4, 3, 11, 12, 10, 15);
            case WEST -> Block.box(1, 3, 4, 5, 10, 12);
            default -> Block.box(11, 3, 4, 15, 10, 12);
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (kind) {
            case DRONE_PAD -> PAD;
            case LAUNCH_PAD -> Shapes.or(LAUNCH, console(state.getValue(FACING)));
            case VAN_GARAGE -> FLOOR;
            default -> super.getShape(state, level, pos, context);
        };
    }

    /** The part blocks around this one, for the two big stations. */
    private StationPart part() {
        return switch (kind) {
            case VAN_GARAGE -> Logistics.GARAGE_PART.get();
            case LAUNCH_PAD -> Logistics.PAD_PART.get();
            default -> null;
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (part() != null && !StationPart.fits(context.getLevel(), context.getClickedPos(), state.getValue(FACING), kind)) {
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(Component.literal("It needs a clear 3 x 3 space"
                        + (kind == MachineKind.VAN_GARAGE ? ", 3 blocks high" : "")), true);
            }
            return null;
        }
        return state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && part() != null) part().assemble(level, pos, state.getValue(FACING));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MachineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != Logistics.MACHINE_ENTITY.get()) return null;
        return (l, pos, s, entity) -> ((MachineBlockEntity) entity).serverTick();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            if (kind.station()) {
                // Only vehicle stations belong to a team.
                Contracts team = machine.use(serverPlayer);
                if (team == null) return InteractionResult.CONSUME;
                String problem = machine.problem();
                if (problem != null) {
                    player.sendSystemMessage(Component.literal(problem));
                    // A garage without a road stays shut, unless something is inside to take back out.
                    if (kind == MachineKind.VAN_GARAGE && machine.isEmpty()) return InteractionResult.CONSUME;
                }
            }
            MachineMenu.open(serverPlayer, machine);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            for (int i = 0; i < machine.items.getSlots(); i++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), machine.items.getStackInSlot(i));
            }
        }
        super.onRemove(state, level, pos, next, moved);
        if (!state.is(next.getBlock()) && part() != null) part().dismantle(level, pos, state.getValue(FACING));
    }
}
