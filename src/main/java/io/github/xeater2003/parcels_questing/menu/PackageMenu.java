package io.github.xeater2003.parcels_questing.menu;

import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.item.PackageItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Filling an envelope or parcel held in the hand, with a button to seal it. */
public class PackageMenu extends BaseMenu {
    public static final int SEAL_BUTTON = 0;
    private final SimpleContainer contents;
    private final ItemStack stack;
    private final InteractionHand hand;

    public PackageMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, null, null, buf.readVarInt(), buf.readVarInt());
    }

    public PackageMenu(int id, Inventory inventory, ItemStack stack, InteractionHand hand, int size, int locked) {
        super(ModRegistry.PACKAGE_MENU.get(), id);
        this.stack = stack;
        this.hand = hand;
        contents = new SimpleContainer(size);
        if (stack != null) {
            List<ItemStack> items = PackageItem.contents(stack);
            for (int i = 0; i < Math.min(size, items.size()); i++) contents.setItem(i, items.get(i));
            contents.addListener(c -> {
                PackageItem.setContents(stack, contents.getItems());
                stack.set(DataComponents.MAX_STACK_SIZE, 1);
            });
        }
        for (int i = 0; i < size; i++) {
            addSlot(new Slot(contents, i, 8 + (9 - size) * 9 + i * 18, 22) {
                @Override
                public boolean mayPlace(ItemStack item) {
                    // No packages inside packages.
                    return !(item.getItem() instanceof PackageItem) && io.github.xeater2003.parcels_questing.logistics.BoxBlockEntity.fits(item)
                            && !item.has(DataComponents.CONTAINER);
                }
            });
        }
        addPlayerSlots(inventory, 72, locked);
    }

    public boolean canSeal() {
        return slots.subList(0, containerSlots).stream().anyMatch(Slot::hasItem);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != SEAL_BUTTON || stack == null || !canSeal()) return false;
        boolean envelope = stack.is(ModRegistry.ENVELOPE.get());
        ItemStack sealed = PackageItem.sealed(envelope, PackageItem.contents(stack), player.getGameProfile().getName());
        player.setItemInHand(hand, sealed);
        player.closeContainer();
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // An empty one may stack again.
        if (stack != null && !stack.isEmpty()) PackageItem.setContents(stack, contents.getItems());
    }

    @Override
    public boolean stillValid(Player player) {
        return stack == null || player.getItemInHand(hand) == stack;
    }
}
