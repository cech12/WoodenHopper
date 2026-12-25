package de.cech12.woodenhopper.gametest.tests;

import de.cech12.woodenhopper.Constants;
import de.cech12.woodenhopper.gametest.TestUtils;
import de.cech12.woodenhopper.gametest.WoodenHopperGameTests;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.criterion.InventoryChangeTrigger;
import net.minecraft.advancements.criterion.RecipeUnlockedTrigger;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.List;

/**
 * Crafting recipe of the hopper and its recipe advancement.
 */
public final class RecipeTests {

    private static final ResourceKey<Recipe<?>> RECIPE = ResourceKey.create(Registries.RECIPE, Constants.id(TestUtils.HOPPER));

    private RecipeTests() {}

    public static void register(WoodenHopperGameTests.TestCollector tests) {
        tests.add("recipe/crafted_from_planks_and_wooden_chest", RecipeTests::craftedFromPlanksAndWoodenChest);
        tests.add("recipe/not_crafted_from_other_items", RecipeTests::notCraftedFromOtherItems);
        tests.add("recipe/is_in_redstone_category", RecipeTests::isInRedstoneCategory);
        tests.add("recipe/unlocked_by_having_a_wooden_chest", RecipeTests::unlockedByHavingAWoodenChest);
    }

    /** The pattern of the vanilla hopper with the given ingredients. */
    private static CraftingInput pattern(Item side, Item middle) {
        ItemStack s = new ItemStack(side);
        ItemStack e = ItemStack.EMPTY;
        return CraftingInput.of(3, 3, List.of(s, e, s, s, new ItemStack(middle), s, e, s, e));
    }

    private static ItemStack craft(GameTestHelper helper, CraftingInput input) {
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
    }

    /** Regression 1.20.4-2.2.0.1, 1.21.1-3.2.0.0: every kind of planks and every wooden chest work on every loader. */
    public static void craftedFromPlanksAndWoodenChest(GameTestHelper helper) {
        int planks = 0;
        for (Holder<Item> plank : BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.PLANKS)) {
            planks++;
            for (Item chest : List.of(Items.CHEST, Items.TRAPPED_CHEST)) {
                ItemStack result = craft(helper, pattern(plank.value(), chest));
                helper.assertTrue(result.is(TestUtils.hopperItem()) && result.getCount() == 1, plank.value() + " and " + chest + " craft " + result);
            }
        }
        helper.assertTrue(planks > 0, "test setup broken: no planks found");
        helper.succeed();
    }

    /** The recipe does not accept other items, and the vanilla hopper recipe still works. */
    public static void notCraftedFromOtherItems(GameTestHelper helper) {
        for (CraftingInput input : List.of(pattern(Items.OAK_PLANKS, Items.ENDER_CHEST), pattern(Items.OAK_PLANKS, Items.BARREL),
                pattern(Items.OAK_LOG, Items.CHEST), pattern(Items.IRON_INGOT, Items.CHEST))) {
            ItemStack result = craft(helper, input);
            helper.assertFalse(result.is(TestUtils.hopperItem()), "a hopper is crafted from " + input.items());
        }
        helper.assertTrue(craft(helper, pattern(Items.IRON_INGOT, Items.CHEST)).is(Items.HOPPER), "the vanilla hopper cannot be crafted");
        helper.succeed();
    }

    /** The recipe is listed in the redstone category of the recipe book. */
    public static void isInRedstoneCategory(GameTestHelper helper) {
        var recipe = helper.getLevel().recipeAccess().byKey(RECIPE);
        helper.assertTrue(recipe.isPresent() && recipe.get().value() instanceof CraftingRecipe, "the recipe is missing");
        helper.assertValueEqual(((CraftingRecipe) recipe.orElseThrow().value()).category(), CraftingBookCategory.REDSTONE, "recipe category");
        helper.succeed();
    }

    /** The recipe is unlocked by having a wooden chest or by knowing the recipe already. */
    public static void unlockedByHavingAWoodenChest(GameTestHelper helper) {
        AdvancementHolder advancement = helper.getLevel().getServer().getAdvancements().get(Constants.id("recipes/redstone/" + TestUtils.HOPPER));
        helper.assertTrue(advancement != null, "the recipe advancement is missing");
        helper.assertTrue(advancement.value().rewards().recipes().contains(RECIPE), "the advancement does not unlock the recipe");
        var hasChest = advancement.value().criteria().get("has_chest");
        helper.assertTrue(hasChest != null && hasChest.triggerInstance() instanceof InventoryChangeTrigger.TriggerInstance, "no has_chest criterion");
        var items = ((InventoryChangeTrigger.TriggerInstance) hasChest.triggerInstance()).items();
        helper.assertTrue(items.size() == 1 && items.getFirst().test(new ItemStack(Items.CHEST)) && items.getFirst().test(new ItemStack(Items.TRAPPED_CHEST))
                && !items.getFirst().test(new ItemStack(Items.ENDER_CHEST)), "has_chest does not check for wooden chests");
        var hasTheRecipe = advancement.value().criteria().get("has_the_recipe");
        var recipe = helper.getLevel().recipeAccess().byKey(RECIPE);
        helper.assertTrue(recipe.isPresent(), "the recipe is missing");
        helper.assertTrue(hasTheRecipe != null && hasTheRecipe.triggerInstance() instanceof RecipeUnlockedTrigger.TriggerInstance unlocked
                && unlocked.matches(recipe.get()), "has_the_recipe does not check for the recipe");
        var requirements = advancement.value().requirements();
        helper.assertTrue(requirements.test("has_chest"::equals), "not completed by has_chest alone: " + requirements);
        helper.assertTrue(requirements.test("has_the_recipe"::equals), "not completed by has_the_recipe alone: " + requirements);
        helper.assertFalse(requirements.test(criterion -> false), "completed without any criterion: " + requirements);
        helper.succeed();
    }

}
