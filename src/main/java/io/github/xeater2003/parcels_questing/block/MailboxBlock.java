package io.github.xeater2003.parcels_questing.block;

import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.menu.MailboxMenu;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import io.github.xeater2003.parcels_questing.progress.ProgressData;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Sits on a mailbox post. The inbox and outbox belong to the team, not the block. */
public class MailboxBlock extends TeamBlock {
    public static final BooleanProperty HAS_MAIL = BooleanProperty.create("has_mail");
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 11, 14);

    public MailboxBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HAS_MAIL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HAS_MAIL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(ModRegistry.MAILBOX_POST.get());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        return side == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!level.isClientSide) level.scheduleTick(pos, this, 20);
    }

    /** Keeps the flag up to date while mail is waiting. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, 20);
        if (!(level.getBlockEntity(pos) instanceof TeamBlockEntity entity) || entity.team() == null) return;
        TeamProgress progress = ProgressData.get(level.getServer()).teams().get(entity.team());
        boolean mail = progress != null && !progress.inbox.isEmpty();
        if (mail != state.getValue(HAS_MAIL)) level.setBlockAndUpdate(pos, state.setValue(HAS_MAIL, mail));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof TeamBlockEntity entity) {
            Contracts team = entity.use(serverPlayer);
            if (team != null) {
                serverPlayer.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new MailboxMenu(id, inv, team.progress, serverPlayer.serverLevel(), pos),
                        Component.literal("Mailbox")));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
