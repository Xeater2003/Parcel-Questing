package io.github.xeater2003.parcels_questing.data;

import net.minecraft.resources.ResourceLocation;

/** A reward or shop item. components is SNBT or null. */
public record ItemSpec(ResourceLocation item, int amount, String components) {
}
