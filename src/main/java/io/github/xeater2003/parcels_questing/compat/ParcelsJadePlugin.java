package io.github.xeater2003.parcels_questing.compat;

import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import io.github.xeater2003.parcels_questing.block.TeamBlock;
import io.github.xeater2003.parcels_questing.block.TeamBlockEntity;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** Shows which team owns a block. Jade already shows energy and fluid from the machines themselves. */
@WailaPlugin
public class ParcelsJadePlugin implements IWailaPlugin {
    private static final ResourceLocation OWNER =
            ResourceLocation.fromNamespaceAndPath(ParcelsQuesting.MOD_ID, "team_owner");

    private static final class Data implements IServerDataProvider<BlockAccessor> {
        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof TeamBlockEntity entity && entity.team() != null) {
                Teams.byId(entity.team()).ifPresent(team -> data.putString("parcelsTeam", team.getName().getString()));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return OWNER;
        }
    }

    private static final class Line implements IBlockComponentProvider {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            String team = accessor.getServerData().getString("parcelsTeam");
            if (!team.isEmpty()) tooltip.add(Component.literal("Team: " + team));
        }

        @Override
        public ResourceLocation getUid() {
            return OWNER;
        }
    }

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new Data(), TeamBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new Line(), TeamBlock.class);
    }
}
