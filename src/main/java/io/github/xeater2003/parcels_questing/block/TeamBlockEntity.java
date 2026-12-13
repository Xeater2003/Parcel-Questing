package io.github.xeater2003.parcels_questing.block;

import dev.ftb.mods.ftbteams.api.Team;
import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/** Remembers which team a mailbox or bulletin board belongs to. */
public class TeamBlockEntity extends BlockEntity {
    private UUID team;

    public TeamBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.TEAM_BLOCK_ENTITY.get(), pos, state);
    }

    protected TeamBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public UUID team() {
        return team;
    }

    public void claim(ServerPlayer player) {
        Teams.partyOf(player).ifPresent(t -> {
            team = t.getId();
            setChanged();
        });
    }

    /** The player's team if they may use this block, otherwise null after telling them why. */
    public Contracts use(ServerPlayer player) {
        Team party = Teams.partyOf(player).orElse(null);
        if (party == null) {
            player.sendSystemMessage(Component.literal("Not in a team, create or join one with /ftbteams party"));
            return null;
        }
        // Unclaimed (placed before joining a team) or left over from a disbanded one.
        if (team == null || Teams.byId(team).isEmpty()) claim(player);
        if (!party.getId().equals(team)) {
            player.sendSystemMessage(Component.literal("This belongs to another team"));
            return null;
        }
        return Contracts.of(player.getServer(), party);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (team != null) tag.putUUID("team", team);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        team = tag.hasUUID("team") ? tag.getUUID("team") : null;
    }
}
