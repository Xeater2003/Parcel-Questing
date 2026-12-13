package io.github.xeater2003.parcels_questing.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Container slots first, then the player's inventory; shift-click moves between the two. */
public abstract class BaseMenu extends AbstractContainerMenu {
    public static final int WIDTH = 176;
    protected int containerSlots;
    /** Shift-click never puts items into container slots before this one. */
    protected int firstInsertSlot;

    protected BaseMenu(MenuType<?> type, int id) {
        super(type, id);
    }

    protected void addPlayerSlots(Inventory inventory, int y, int locked) {
        containerSlots = slots.size();
        for (int i = 0; i < 36; i++) {
            int index = i < 27 ? i + 9 : i - 27;
            int row = i / 9;
            addSlot(new Slot(inventory, index, 8 + (i % 9) * 18, y + row * 18 + (row == 3 ? 4 : 0)) {
                @Override
                public boolean mayPickup(Player player) {
                    return index != locked;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return index != locked;
                }
            });
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean fromContainer = index < containerSlots;
        if (!moveItemStackTo(stack, fromContainer ? containerSlots : firstInsertSlot, fromContainer ? slots.size() : containerSlots,
                fromContainer)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }
}
