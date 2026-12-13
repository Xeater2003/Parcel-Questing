package io.github.xeater2003.parcels_questing.logistics;

import io.github.xeater2003.parcels_questing.item.PackageItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** A box or barrel as an item. It counts as a package: handing it in hands in what is inside. */
public class StorageItem extends BlockItem {
    public final int tier;

    public StorageItem(Block block, Properties properties, int tier) {
        super(block, properties);
        this.tier = tier;
    }

    public boolean isBarrel() {
        return getBlock() instanceof BarrelBlock;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        String text;
        if (isBarrel()) {
            var fluid = stack.getOrDefault(Logistics.FLUID_CONTENT, net.neoforged.neoforge.fluids.SimpleFluidContent.EMPTY).copy();
            int capacity = Logistics.BARREL_MB[tier - 1];
            text = fluid.isEmpty() ? "Empty, holds " + capacity + " mB"
                    : fluid.getAmount() + "/" + capacity + " mB of " + fluid.getHoverName().getString();
        } else {
            var contents = PackageItem.contents(stack);
            text = contents.size() + "/" + Logistics.BOX_STACKS[tier - 1] + " stacks, "
                    + contents.stream().mapToInt(ItemStack::getCount).sum() + " items";
        }
        lines.add(Component.literal(text).withStyle(ChatFormatting.GRAY));
    }
}
