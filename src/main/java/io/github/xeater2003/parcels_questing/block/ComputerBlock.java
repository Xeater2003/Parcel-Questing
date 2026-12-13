package io.github.xeater2003.parcels_questing.block;

import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.ServerConfig;
import io.github.xeater2003.parcels_questing.net.ComputerState;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public class ComputerBlock extends TeamBlock {
    public static final BooleanProperty ON = BooleanProperty.create("on");

    public ComputerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ON, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ON);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ComputerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModRegistry.COMPUTER_BLOCK_ENTITY.get()) return null;
        return (l, pos, s, entity) -> ((ComputerBlockEntity) entity).serverTick();
    }

    /** The player's team if the computer is theirs, powered and usable, otherwise null after saying why. */
    public static Contracts use(ComputerBlockEntity computer, ServerPlayer player) {
        Contracts team = computer.use(player);
        if (team == null) return null;
        int needed = ServerConfig.COMPUTER_LEVEL.get();
        String problem = team.progress.level() < needed ? "You need to be level " + needed + " to use the computer"
                : !computer.powered() ? "This computer has no power" : null;
        if (problem == null) return team;
        player.sendSystemMessage(Component.literal(problem));
        return null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof ComputerBlockEntity computer) {
            Contracts team = use(computer, serverPlayer);
            if (team != null) ComputerState.send(serverPlayer, team, pos, "");
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
