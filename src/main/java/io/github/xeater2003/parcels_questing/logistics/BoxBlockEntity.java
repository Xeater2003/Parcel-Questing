package io.github.xeater2003.parcels_questing.logistics;

import io.github.xeater2003.parcels_questing.item.PackageItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

public class BoxBlockEntity extends BlockEntity {
    public final ItemStackHandler items;

    public BoxBlockEntity(BlockPos pos, BlockState state) {
        super(Logistics.BOX_ENTITY.get(), pos, state);
        int size = Logistics.BOX_STACKS[((BoxBlock) state.getBlock()).tier - 1];
        items = new ItemStackHandler(size) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return fits(stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
    }

    /** No packages inside packages. */
    public static boolean fits(ItemStack stack) {
        return !(stack.getItem() instanceof PackageItem) && !(stack.getItem() instanceof StorageItem);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        CompoundTag saved = tag.getCompound("items");
        // The size comes from the block, not from the save.
        saved.putInt("Size", items.getSlots());
        items.deserializeNBT(registries, saved);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        NonNullList<ItemStack> list = NonNullList.create();
        for (int i = 0; i < items.getSlots(); i++) list.add(items.getStackInSlot(i));
        if (list.stream().anyMatch(s -> !s.isEmpty())) {
            components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(list));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        NonNullList<ItemStack> list = NonNullList.withSize(items.getSlots(), ItemStack.EMPTY);
        input.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(list);
        for (int i = 0; i < list.size(); i++) items.setStackInSlot(i, list.get(i));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("items");
    }
}
