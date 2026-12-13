package io.github.xeater2003.parcels_questing.item;

import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.menu.PackageMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** Envelope and parcel, open (filled through a GUI) or sealed (right-click to open). */
public class PackageItem extends Item {
    public final int slots;
    public final boolean sealed;

    public PackageItem(Properties properties, int slots, boolean sealed) {
        super(properties);
        this.slots = slots;
        this.sealed = sealed;
    }

    public static List<ItemStack> contents(ItemStack stack) {
        List<ItemStack> list = new ArrayList<>();
        stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItems()
                .forEach(s -> list.add(s.copy()));
        return list;
    }

    /** Writes the contents. A filled package doesn't stack, so contents can't be shared between several. */
    public static void setContents(ItemStack stack, List<ItemStack> items) {
        boolean empty = items.stream().allMatch(ItemStack::isEmpty);
        if (empty) stack.remove(DataComponents.CONTAINER);
        else stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        if (stack.getItem() instanceof PackageItem item && !item.sealed) {
            stack.set(DataComponents.MAX_STACK_SIZE, empty ? 16 : 1);
        }
    }

    public static ItemStack sealed(boolean envelope, List<ItemStack> items, String sender) {
        ItemStack stack = new ItemStack(envelope ? ModRegistry.SEALED_ENVELOPE.get() : ModRegistry.SEALED_PARCEL.get());
        setContents(stack, items);
        stack.set(ModRegistry.SENDER.get(), sender);
        return stack;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.success(stack);
        if (sealed) {
            List<ItemStack> items = contents(stack);
            stack.shrink(1);
            items.forEach(item -> player.getInventory().placeItemBackInInventory(item));
            return InteractionResultHolder.consume(player.getItemInHand(hand));
        }
        // While it is being filled it must not stack, or the contents would be copied onto every package.
        ItemStack rest = stack.split(stack.getCount() - 1);
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        if (!rest.isEmpty()) player.getInventory().placeItemBackInInventory(rest);
        int locked = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : -1;
        serverPlayer.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new PackageMenu(id, inv, stack, hand, slots, locked), stack.getHoverName()),
                buf -> {
                    buf.writeVarInt(slots);
                    buf.writeVarInt(locked);
                });
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        String sender = stack.get(ModRegistry.SENDER.get());
        if (sender != null) lines.add(Component.literal("From " + sender).withStyle(ChatFormatting.GRAY));
        if (sealed) {
            lines.add(Component.literal("Click to open").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            contents(stack).forEach(s -> lines.add(Component.literal(s.getCount() + "x ").append(s.getHoverName())
                    .withStyle(ChatFormatting.DARK_GRAY)));
        }
    }
}
