package io.github.xeater2003.parcels_questing.mail;

import io.github.xeater2003.parcels_questing.item.PackageItem;
import io.github.xeater2003.parcels_questing.logistics.Logistics;
import io.github.xeater2003.parcels_questing.logistics.StorageItem;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import java.util.List;

/** Handing things in, by mailbox or drone. Packages, boxes and barrels hand in what is inside. */
public final class Shipping {
    private Shipping() {
    }

    /** Takes what the contracts need out of the stack; what is left of it stays with the sender. */
    public static void ship(Contracts team, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (stack.getItem() instanceof StorageItem storage && storage.isBarrel()) {
            FluidStack fluid = stack.getOrDefault(Logistics.FLUID_CONTENT.get(), SimpleFluidContent.EMPTY).copy();
            if (fluid.isEmpty()) return;
            team.accept(fluid);
            // An emptied barrel is used up, like an emptied package.
            if (fluid.isEmpty()) stack.setCount(0);
            else stack.set(Logistics.FLUID_CONTENT.get(), SimpleFluidContent.copyOf(fluid));
        } else if (stack.getItem() instanceof PackageItem || stack.getItem() instanceof StorageItem) {
            List<ItemStack> contents = PackageItem.contents(stack);
            if (contents.isEmpty()) {
                // An empty box can itself be what a trader wants.
                team.accept(stack);
                return;
            }
            contents.forEach(team::accept);
            if (contents.stream().allMatch(ItemStack::isEmpty)) stack.setCount(0);
            else PackageItem.setContents(stack, contents);
        } else {
            team.accept(stack);
        }
    }
}
