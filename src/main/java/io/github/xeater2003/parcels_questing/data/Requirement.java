package io.github.xeater2003.parcels_questing.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * One thing a trader wants: an amount of any of the listed options.
 * A plain item/tag/fluid requirement has one option; "any of" has several.
 */
public record Requirement(List<Option> options, long amount) {

    public enum Kind { ITEM, ITEM_TAG, FLUID, FLUID_TAG }

    /** components is SNBT in the standard data-component format, or null. */
    public record Option(Kind kind, ResourceLocation id, String components) {

        public boolean isFluid() {
            return kind == Kind.FLUID || kind == Kind.FLUID_TAG;
        }

        public boolean matches(ItemStack stack, HolderLookup.Provider registries) {
            if (stack.isEmpty() || isFluid()) return false;
            boolean same = kind == Kind.ITEM
                    ? BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id)
                    : stack.is(TagKey.create(Registries.ITEM, id));
            return same && componentsMatch(stack, registries);
        }

        public boolean matches(FluidStack stack, HolderLookup.Provider registries) {
            if (stack.isEmpty() || !isFluid()) return false;
            boolean same = kind == Kind.FLUID
                    ? BuiltInRegistries.FLUID.getKey(stack.getFluid()).equals(id)
                    : stack.is(TagKey.create(Registries.FLUID, id));
            return same && componentsMatch(stack, registries);
        }

        /** Every listed component must be on the stack with the same value; extra ones are fine. */
        private boolean componentsMatch(DataComponentHolder stack, HolderLookup.Provider registries) {
            if (components == null) return true;
            DataComponentPatch patch = parseComponents(components, registries);
            return patch != null && patch.entrySet().stream()
                    .allMatch(e -> Objects.equals(stack.get(e.getKey()), e.getValue().orElse(null)));
        }

        public String label() {
            String name = switch (kind) {
                case ITEM -> BuiltInRegistries.ITEM.getOptional(id).map(i -> i.getDescription().getString()).orElse(id.toString());
                case ITEM_TAG -> "#" + id;
                case FLUID -> BuiltInRegistries.FLUID.getOptional(id).map(f -> f.getFluidType().getDescription().getString()).orElse(id.toString());
                case FLUID_TAG -> "#" + id + " (fluid)";
            };
            return components == null ? name : name + " (special)";
        }
    }

    /** Returns null if the SNBT can't be read as data components. */
    public static DataComponentPatch parseComponents(String snbt, HolderLookup.Provider registries) {
        try {
            return DataComponentPatch.CODEC
                    .parse(registries.createSerializationContext(NbtOps.INSTANCE), TagParser.parseTag(snbt))
                    .result().orElse(null);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            return null;
        }
    }

    public boolean isFluid() {
        return options.getFirst().isFluid();
    }

    public String label() {
        return options.stream().map(Option::label).collect(Collectors.joining(" or "));
    }

    public String describe(long have, long need) {
        return label() + ": " + have + "/" + need + (isFluid() ? " mB" : "");
    }
}
