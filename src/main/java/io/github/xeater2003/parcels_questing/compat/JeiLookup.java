package io.github.xeater2003.parcels_questing.compat;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.world.item.ItemStack;

/** Opens JEI from our own screens. Only touched when JEI is loaded. */
public final class JeiLookup {
    static IJeiRuntime runtime;

    private JeiLookup() {
    }

    /** uses = false shows how to make it, true what it is used in. */
    public static boolean show(ItemStack stack, boolean uses) {
        if (runtime == null || stack.isEmpty()) return false;
        var focus = runtime.getJeiHelpers().getFocusFactory().createFocus(
                uses ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, stack);
        runtime.getRecipesGui().show(focus);
        return true;
    }
}
