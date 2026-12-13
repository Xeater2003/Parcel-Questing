package io.github.xeater2003.parcels_questing.item;

import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.data.Job;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.net.Network;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Read it by right-clicking; accept it by right-clicking a bulletin board. */
public class ContractItem extends Item {
    public ContractItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(Job job) {
        ItemStack stack = new ItemStack(ModRegistry.CONTRACT.get());
        stack.set(ModRegistry.CONTRACT_REF.get(),
                new ModRegistry.ContractRef(job.id(), job.title(), job.trader().name()));
        return stack;
    }

    @Override
    public Component getName(ItemStack stack) {
        var ref = stack.get(ModRegistry.CONTRACT_REF.get());
        return ref == null ? super.getName(stack) : Component.literal("Contract: " + ref.name());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var ref = stack.get(ModRegistry.CONTRACT_REF.get());
        if (ref != null) lines.add(Component.literal("From " + ref.trader()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Click on a Bulletin Board to accept").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        var ref = stack.get(ModRegistry.CONTRACT_REF.get());
        if (player instanceof ServerPlayer serverPlayer && ref != null) {
            Job job = QuestData.get().job(ref.id());
            if (job == null) player.sendSystemMessage(Component.literal("This contract no longer exists"));
            else Network.openContracts(serverPlayer, List.of(job));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
