package io.github.xeater2003.parcels_questing.block;

import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.data.Job;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.net.Network;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Objects;

/** Accepts contracts, and shows the active ones. */
public class BulletinBoardBlock extends TeamBlock {
    public BulletinBoardBlock(Properties properties) {
        super(properties);
    }

    /** A panel against the side away from whoever placed it. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> Block.box(0, 1, 0, 16, 15, 2);
            case WEST -> Block.box(14, 1, 0, 16, 15, 16);
            case EAST -> Block.box(0, 1, 0, 2, 15, 16);
            default -> Block.box(0, 1, 14, 16, 15, 16);
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        var ref = stack.get(ModRegistry.CONTRACT_REF.get());
        if (ref == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof TeamBlockEntity entity) {
            Contracts team = entity.use(serverPlayer);
            if (team != null) accept(team, serverPlayer, stack, ref);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void accept(Contracts team, ServerPlayer player, ItemStack stack, ModRegistry.ContractRef ref) {
        Job job = QuestData.get().job(ref.id());
        String message;
        if (job == null) message = "This contract no longer exists";
        else if (team.progress.active.containsKey(job.id())) message = "You already accepted this contract";
        else if (team.progress.completed.containsKey(job.id())) message = "Your team already completed this contract";
        else {
            team.give(job);
            stack.shrink(1);
            message = "Contract accepted: " + job.title();
        }
        player.sendSystemMessage(Component.literal(message));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof TeamBlockEntity entity) {
            Contracts team = entity.use(serverPlayer);
            if (team != null) {
                Network.openContracts(serverPlayer, team.progress.active.keySet().stream()
                        .map(QuestData.get()::job).filter(Objects::nonNull).toList());
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
