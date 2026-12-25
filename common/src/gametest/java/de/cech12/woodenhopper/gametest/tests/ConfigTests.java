package de.cech12.woodenhopper.gametest.tests;

import de.cech12.woodenhopper.blockentity.WoodenHopperBlockEntity;
import de.cech12.woodenhopper.gametest.ConfigValues;
import de.cech12.woodenhopper.gametest.GameTestPlatform;
import de.cech12.woodenhopper.gametest.TestUtils;
import de.cech12.woodenhopper.gametest.WoodenHopperGameTests;
import de.cech12.woodenhopper.platform.Services;
import de.cech12.woodenhopper.platform.services.IConfigHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * Config options. Every test runs in a test environment that sets the config values for its batch (see test_environment
 * jsons and HopperConfigEnvironment).
 */
public final class ConfigTests {

    private static final String TOOLTIP_NO_WORLD = "Cannot pull item entities lying above it.";
    private static final String TOOLTIP_NO_INVENTORIES = "Cannot pull items from inventories above it.";
    private static final BlockPos HOPPER = TestUtils.HOPPER_POS;

    private ConfigTests() {}

    public static void register(WoodenHopperGameTests.TestCollector tests) {
        tests.add("config/default_values", ConfigTests::defaultValues);
        tests.add("config/default_values_while_not_loaded", ConfigTests::defaultValuesWhileNotLoaded);
        tests.add("config/cooldown_custom", helper -> cooldown(helper, 5));
        tests.add("config/cooldown_minimum", helper -> cooldown(helper, 1));
        tests.add("config/cooldown_below_minimum_is_limited", helper -> cooldown(helper, 1));
        tests.add("config/cooldown_maximum", helper -> cooldown(helper, 1000));
        tests.add("config/cooldown_above_maximum_is_limited", helper -> cooldown(helper, 1000));
        tests.add("config/pulling_from_world_disabled", helper -> pulling(helper, false, true, List.of(TOOLTIP_NO_WORLD)));
        tests.add("config/pulling_from_inventories_disabled", helper -> pulling(helper, true, false, List.of(TOOLTIP_NO_INVENTORIES)));
        tests.add("config/pulling_disabled", helper -> pulling(helper, false, false, List.of(TOOLTIP_NO_WORLD, TOOLTIP_NO_INVENTORIES)));
        tests.add("config/pulling_enabled", helper -> pulling(helper, true, true, List.of()));
        tests.add("config/changes_apply_to_existing_hoppers", ConfigTests::changesApplyToExistingHoppers);
    }

    /** The defaults of the config definition are the documented ones (half as fast as a vanilla hopper, pulls everything). */
    public static void defaultValues(GameTestHelper helper) {
        ConfigValues documented = new ConfigValues(TestUtils.DEFAULT_COOLDOWN, true, true);
        helper.assertValueEqual(GameTestPlatform.INSTANCE.defaultConfig(), documented, "defaults of the config definition");
        helper.assertValueEqual(new ConfigValues(IConfigHelper.COOLDOWN_DEFAULT, IConfigHelper.PULL_ITEMS_FROM_WORLD_ENABLED_DEFAULT,
                IConfigHelper.PULL_ITEMS_FROM_INVENTORIES_ENABLED_DEFAULT), documented, "default constants");
        helper.assertValueEqual(ConfigValues.current(), documented, "config values of the environment \"default\"");
        helper.succeed();
    }

    /** While no config is loaded, the defaults are used instead of crashing (Forge, NeoForge). */
    public static void defaultValuesWhileNotLoaded(GameTestHelper helper) {
        ConfigValues before = ConfigValues.current();
        GameTestPlatform.INSTANCE.configWhileNotLoaded().ifPresent(values ->
                helper.assertValueEqual(values, GameTestPlatform.INSTANCE.defaultConfig(), "config values without loaded config"));
        helper.assertValueEqual(ConfigValues.current(), before, "test setup broken: config values after loading the config again");
        helper.succeed();
    }

    /** The configured cooldown (limited to 1 - 1000) is used after an operation. */
    private static void cooldown(GameTestHelper helper, int expected) {
        helper.assertValueEqual(Services.CONFIG.getCooldown(), expected, "configured cooldown");
        Container destination = TestUtils.placeContainer(helper, HOPPER.below(), Blocks.BARREL);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE, 2));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, destination, Items.APPLE, 1, "the destination");
        helper.assertValueEqual(TestUtils.cooldown(hopper), expected, "cooldown after an operation");
        for (int tick = 1; tick < expected; tick++) {
            WoodenHopperBlockEntity.tick(helper.getLevel(), hopper);
        }
        TestUtils.assertCount(helper, destination, Items.APPLE, 1, "the destination before the end of the cooldown");
        WoodenHopperBlockEntity.tick(helper.getLevel(), hopper);
        TestUtils.assertCount(helper, destination, Items.APPLE, 2, "the destination after the cooldown");
        helper.succeed();
    }

    /**
     * The options for pulling from the world and from inventories: pulling works or not, pushing always works and the
     * item tooltip names what does not work.
     */
    private static void pulling(GameTestHelper helper, boolean fromWorld, boolean fromInventories, List<String> expectedTooltip) {
        // item above the hopper
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        ItemEntity item = TestUtils.spawnItemAbove(helper, HOPPER, new ItemStack(Items.APPLE));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.APPLE, fromWorld ? 1 : 0, "the hopper below an item entity");
        helper.assertValueEqual(item.isAlive(), !fromWorld, "item entity exists");
        // item touching the hopper
        hopper.setItem(0, ItemStack.EMPTY);
        hopper.setTransferCooldown(0);
        item.discard();
        item = TestUtils.spawnItemAbove(helper, HOPPER, new ItemStack(Items.APPLE));
        TestUtils.hopperState(Direction.DOWN).entityInside(helper.getLevel(), helper.absolutePos(HOPPER), item, InsideBlockEffectApplier.NOOP, true);
        TestUtils.assertCount(helper, hopper, Items.APPLE, fromWorld ? 1 : 0, "the hopper that is touched by an item entity");
        item.discard();
        // container above the hopper
        hopper.setItem(0, ItemStack.EMPTY);
        Container source = TestUtils.placeContainer(helper, HOPPER.above(), Blocks.CHEST);
        source.setItem(0, new ItemStack(Items.APPLE));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.APPLE, fromInventories ? 1 : 0, "the hopper below a chest");
        TestUtils.assertCount(helper, source, Items.APPLE, fromInventories ? 0 : 1, "the chest");
        // pushing does not depend on the options
        Container destination = TestUtils.placeContainer(helper, HOPPER.below(), Blocks.BARREL);
        hopper.setItem(0, new ItemStack(Items.STICK));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, destination, Items.STICK, 1, "the destination");
        // tooltip
        List<String> tooltip = new ItemStack(TestUtils.hopperItem())
                .getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL).stream()
                .skip(1) // name
                .map(ResourceTests::translateEnglish).toList();
        helper.assertValueEqual(tooltip, expectedTooltip, "tooltip");
        helper.succeed();
    }

    /** Changed config values are used by hoppers that are already placed. */
    public static void changesApplyToExistingHoppers(GameTestHelper helper) {
        TestUtils.placeContainer(helper, HOPPER.below(), Blocks.BARREL);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE, 2));
        ConfigValues previous = GameTestPlatform.INSTANCE.setConfig(new ConfigValues(40, true, true));
        try {
            TestUtils.operate(hopper);
            helper.assertValueEqual(TestUtils.cooldown(hopper), 40, "cooldown after changing the config");
        } finally {
            GameTestPlatform.INSTANCE.setConfig(previous);
        }
        TestUtils.operate(hopper);
        helper.assertValueEqual(TestUtils.cooldown(hopper), previous.cooldown(), "cooldown after restoring the config");
        helper.succeed();
    }

}
