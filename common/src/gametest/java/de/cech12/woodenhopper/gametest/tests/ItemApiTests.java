package de.cech12.woodenhopper.gametest.tests;

import de.cech12.woodenhopper.blockentity.WoodenHopperBlockEntity;
import de.cech12.woodenhopper.gametest.GameTestPlatform;
import de.cech12.woodenhopper.gametest.IGameTestPlatform;
import de.cech12.woodenhopper.gametest.Platforms;
import de.cech12.woodenhopper.gametest.TestUtils;
import de.cech12.woodenhopper.gametest.WoodenHopperGameTests;
import de.cech12.woodenhopper.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Access to the hopper through the item API of the loader (Transfer API, item handler), like pipes of other mods do.
 */
public final class ItemApiTests {

    private static final IGameTestPlatform PLATFORM = GameTestPlatform.INSTANCE;

    private ItemApiTests() {}

    public static void register(WoodenHopperGameTests.TestCollector tests) {
        tests.add("item_api/inserts_and_extracts_from_every_side", ItemApiTests::insertsAndExtractsFromEverySide);
        tests.add("item_api/simulation_changes_nothing", ItemApiTests::simulationChangesNothing);
        tests.add("item_api/insertion_is_limited_by_space", ItemApiTests::insertionIsLimitedBySpace);
        tests.add("item_api/insertion_into_empty_hopper_starts_cooldown", ItemApiTests::insertionIntoEmptyHopperStartsCooldown);
    }

    /** Items can be inserted and extracted from every side. */
    public static void insertsAndExtractsFromEverySide(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(TestUtils.HOPPER_POS);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        for (Direction side : Direction.values()) {
            ItemStack rest = PLATFORM.insertItems(level, pos, side, new ItemStack(Items.APPLE, 5), false);
            helper.assertTrue(rest.isEmpty(), "not everything was inserted from " + side + ": " + rest);
            TestUtils.assertCount(helper, hopper, Items.APPLE, 5, "the hopper");
            ItemStack extracted = PLATFORM.extractItems(level, pos, side, 3, false);
            helper.assertTrue(extracted.is(Items.APPLE) && extracted.getCount() == 3, "extracted from " + side + ": " + extracted);
            TestUtils.assertCount(helper, hopper, Items.APPLE, 2, "the hopper");
            hopper.setItem(0, ItemStack.EMPTY);
        }
        helper.assertTrue(PLATFORM.extractItems(level, pos, Direction.DOWN, 1, false).isEmpty(), "something was extracted from an empty hopper");
        helper.succeed();
    }

    /** Simulated insertions and extractions (aborted transactions) change neither the items nor the cooldown. */
    public static void simulationChangesNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(TestUtils.HOPPER_POS);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setTransferCooldown(3);
        ItemStack rest = PLATFORM.insertItems(level, pos, Direction.UP, new ItemStack(Items.APPLE, 5), true);
        helper.assertTrue(rest.isEmpty(), "not everything can be inserted: " + rest);
        helper.assertTrue(hopper.isEmpty(), "a simulated insertion changed the hopper");
        helper.assertValueEqual(TestUtils.cooldown(hopper), 3, "cooldown after a simulated insertion");
        hopper.setItem(0, new ItemStack(Items.APPLE, 5));
        ItemStack extracted = PLATFORM.extractItems(level, pos, Direction.DOWN, 2, true);
        helper.assertTrue(extracted.is(Items.APPLE) && extracted.getCount() == 2, "simulated extraction: " + extracted);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 5, "the hopper after a simulated extraction");
        helper.assertValueEqual(TestUtils.cooldown(hopper), 3, "cooldown after a simulated extraction");
        helper.succeed();
    }

    /** Only matching items that still fit are inserted. */
    public static void insertionIsLimitedBySpace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(TestUtils.HOPPER_POS);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        TestUtils.fill(hopper, new ItemStack(Items.APPLE, 64));
        hopper.setItem(0, new ItemStack(Items.APPLE, 60));
        ItemStack rest = PLATFORM.insertItems(level, pos, Direction.UP, new ItemStack(Items.STICK, 5), false);
        helper.assertValueEqual(rest.getCount(), 5, "sticks that do not fit");
        rest = PLATFORM.insertItems(level, pos, Direction.UP, new ItemStack(Items.APPLE, 10), false);
        helper.assertValueEqual(rest.getCount(), 6, "apples that do not fit");
        TestUtils.assertCount(helper, hopper, Items.APPLE, 64 * TestUtils.SLOTS, "the hopper");
        helper.succeed();
    }

    /**
     * On Forge and NeoForge an insertion into an empty hopper starts the cooldown (like the vanilla hopper there), an
     * insertion into a filled hopper or during a longer cooldown does not change it. The Fabric Transfer API does not
     * touch the cooldown.
     */
    public static void insertionIntoEmptyHopperStartsCooldown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(TestUtils.HOPPER_POS);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setTransferCooldown(0);
        PLATFORM.insertItems(level, pos, Direction.UP, new ItemStack(Items.APPLE), false);
        helper.assertValueEqual(TestUtils.cooldown(hopper), Platforms.isFabric() ? 0 : Services.CONFIG.getCooldown(), "cooldown after an insertion into an empty hopper");
        hopper.setTransferCooldown(2);
        PLATFORM.insertItems(level, pos, Direction.UP, new ItemStack(Items.APPLE), false);
        helper.assertValueEqual(TestUtils.cooldown(hopper), 2, "cooldown after an insertion into a filled hopper");
        TestUtils.assertCount(helper, hopper, Items.APPLE, 2, "the hopper");
        helper.succeed();
    }

}
