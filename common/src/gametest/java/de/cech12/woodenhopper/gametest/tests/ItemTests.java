package de.cech12.woodenhopper.gametest.tests;

import de.cech12.woodenhopper.gametest.TestUtils;
import de.cech12.woodenhopper.gametest.WoodenHopperGameTests;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Objects;
import java.util.Set;

/**
 * The hopper item.
 */
public final class ItemTests {

    private ItemTests() {}

    public static void register(WoodenHopperGameTests.TestCollector tests) {
        tests.add("item/is_in_redstone_tab", ItemTests::isInRedstoneTab);
        tests.add("item/has_the_components_of_a_vanilla_hopper", ItemTests::hasTheComponentsOfAVanillaHopper);
    }

    /** The hopper is listed exactly once in the creative tab "Redstone Blocks". */
    public static void isInRedstoneTab(GameTestHelper helper) {
        var level = helper.getLevel();
        CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), true, level.registryAccess());
        // own key: the constant is private in vanilla (only the loaders widen it)
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(
                ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("redstone_blocks")));
        long entries = tab.getDisplayItems().stream().filter(stack -> stack.is(TestUtils.hopperItem())).count();
        helper.assertValueEqual(entries, 1L, "entries in the redstone creative tab");
        helper.succeed();
    }

    /**
     * All default components (stack size 64, rarity, ...) equal the vanilla hopper, except name and model. The vanilla
     * hopper also has an empty minecraft:container by default, which is the same as no content.
     */
    public static void hasTheComponentsOfAVanillaHopper(GameTestHelper helper) {
        ItemStack stack = new ItemStack(TestUtils.hopperItem());
        ItemStack vanilla = new ItemStack(Items.HOPPER);
        Set<DataComponentType<?>> own = Set.of(DataComponents.ITEM_NAME, DataComponents.ITEM_MODEL, DataComponents.CONTAINER);
        for (DataComponentType<?> type : BuiltInRegistries.DATA_COMPONENT_TYPE) {
            if (!own.contains(type)) {
                helper.assertTrue(Objects.equals(stack.get(type), vanilla.get(type)),
                        "component " + type + " is " + stack.get(type) + " instead of " + vanilla.get(type));
            }
        }
        helper.assertValueEqual(stack.getMaxStackSize(), 64, "stack size");
        helper.succeed();
    }

}
