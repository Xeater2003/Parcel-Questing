package io.github.xeater2003.parcels_questing.compat;

import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import io.github.xeater2003.parcels_questing.data.DataLoader;
import io.github.xeater2003.parcels_questing.logistics.Logistics;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

@JeiPlugin
public class ParcelsJeiPlugin implements IModPlugin {
    private record ShopEntry(ItemStack item, long price, int level) {
    }

    private record Liquifying(boolean reverse) {
    }

    private static final RecipeType<ShopEntry> SHOP = RecipeType.create(ParcelsQuesting.MOD_ID, "shop", ShopEntry.class);
    private static final RecipeType<Liquifying> LIQUIFYING =
            RecipeType.create(ParcelsQuesting.MOD_ID, "liquifying", Liquifying.class);

    private abstract static class Category<T> implements IRecipeCategory<T> {
        private final RecipeType<T> type;
        private final String title;
        private final IDrawable icon;

        Category(IGuiHelper gui, RecipeType<T> type, String title, ItemStack icon) {
            this.type = type;
            this.title = title;
            this.icon = gui.createDrawableItemStack(icon);
        }

        @Override
        public RecipeType<T> getRecipeType() {
            return type;
        }

        @Override
        public Component getTitle() {
            return Component.literal(title);
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public int getWidth() {
            return 130;
        }

        @Override
        public int getHeight() {
            return 30;
        }

        static void text(GuiGraphics g, String text, int x, int y) {
            g.drawString(Minecraft.getInstance().font, text, x, y, 0xFF404040, false);
        }
    }

    private static ItemStack computer() {
        return io.github.xeater2003.parcels_questing.ModRegistry.COMPUTER_ITEM.get().getDefaultInstance();
    }

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(ParcelsQuesting.MOD_ID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new Category<ShopEntry>(gui, SHOP, "Computer Shop", computer()) {
            @Override
            public void setRecipe(IRecipeLayoutBuilder builder, ShopEntry entry, IFocusGroup focuses) {
                builder.addSlot(RecipeIngredientRole.OUTPUT, 6, 7).addItemStack(entry.item());
            }

            @Override
            public void draw(ShopEntry entry, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
                text(g, "$" + entry.price(), 30, 6);
                text(g, "Requires level " + entry.level(), 30, 17);
            }
        }, new Category<Liquifying>(gui, LIQUIFYING, "Liquifying",
                Logistics.LIQUIFIER.get().asItem().getDefaultInstance()) {
            @Override
            public void setRecipe(IRecipeLayoutBuilder builder, Liquifying recipe, IFocusGroup focuses) {
                builder.addSlot(recipe.reverse() ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT,
                                recipe.reverse() ? 6 : 108, 7)
                        .addIngredient(NeoForgeTypes.FLUID_STACK, new FluidStack(Logistics.ENERGY.get(), 1000));
            }

            @Override
            public void draw(Liquifying recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
                text(g, recipe.reverse() ? "->  1000 FE" : "1000 FE  ->", recipe.reverse() ? 34 : 40, 11);
            }
        });
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        // Offers come from the pack's config, which clients have too.
        registration.addRecipes(SHOP, DataLoader.localOffers().stream()
                .map(o -> new ShopEntry(o.item(), o.price(), o.level())).toList());
        registration.addRecipes(LIQUIFYING, List.of(new Liquifying(false), new Liquifying(true)));
        for (int i = 0; i < Logistics.TIERS; i++) {
            registration.addIngredientInfo(Logistics.BOX_ITEMS.get(i).get(), Component.literal("Holds "
                    + Logistics.BOX_STACKS[i] + " stacks and keeps them when broken. Handing it in hands in what is inside."));
            registration.addIngredientInfo(Logistics.BARREL_ITEMS.get(i).get(), Component.literal("Holds "
                    + Logistics.BARREL_MB[i] + " mB of one fluid and keeps it when broken. Handing it in hands in the fluid."));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(computer(), SHOP);
        registration.addRecipeCatalyst(Logistics.LIQUIFIER.get().asItem().getDefaultInstance(), LIQUIFYING);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        JeiLookup.runtime = runtime;
    }
}
