package io.github.xeater2003.parcels_questing.item;

import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.client.ClientScreens;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class LetterItem extends Item {
    public LetterItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var letter = stack.get(ModRegistry.LETTER_DATA.get());
        if (letter != null) lines.add(Component.literal("From " + letter.trader()).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        var letter = stack.get(ModRegistry.LETTER_DATA.get());
        // ClientScreens is only touched on the client, so servers never load it.
        if (level.isClientSide && letter != null) ClientScreens.letter(letter);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
