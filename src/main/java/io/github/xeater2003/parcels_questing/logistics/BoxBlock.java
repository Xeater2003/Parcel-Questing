package io.github.xeater2003.parcels_questing.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BoxBlock extends Block implements EntityBlock {
    public final int tier;
    private final VoxelShape shape;

    public BoxBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        // Bigger tiers are visibly bigger boxes.
        int inset = 6 - tier;
        shape = Block.box(inset, 0, inset, 16 - inset, 16 - 2 * inset, 16 - inset);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BoxBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof BoxBlockEntity box) {
            MachineMenu.open(serverPlayer, box);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
