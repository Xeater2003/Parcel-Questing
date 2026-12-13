package io.github.xeater2003.parcels_questing.logistics;

import net.minecraft.world.item.Item;

public class UpgradeItem extends Item {
    public final int tier;

    public UpgradeItem(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
    }
}
