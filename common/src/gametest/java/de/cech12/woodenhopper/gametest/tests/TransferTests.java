package de.cech12.woodenhopper.gametest.tests;

import de.cech12.woodenhopper.blockentity.WoodenHopperBlockEntity;
import de.cech12.woodenhopper.gametest.GameTestPlatform;
import de.cech12.woodenhopper.gametest.KnownIssues;
import de.cech12.woodenhopper.gametest.Platforms;
import de.cech12.woodenhopper.gametest.TestContainers;
import de.cech12.woodenhopper.gametest.TestUtils;
import de.cech12.woodenhopper.gametest.WoodenHopperGameTests;
import de.cech12.woodenhopper.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Moving items between the hopper and other containers (blocks and entities) and the cooldown between two operations.
 */
public final class TransferTests {

    private static final BlockPos HOPPER = TestUtils.HOPPER_POS;
    private static final BlockPos ABOVE = HOPPER.above();
    private static final BlockPos BELOW = HOPPER.below();

    private TransferTests() {}

    public static void register(WoodenHopperGameTests.TestCollector tests) {
        tests.add("transfer/pushes_items_in_facing_direction", TransferTests::pushesItemsInFacingDirection);
        tests.add("transfer/pulls_items_from_container_above", TransferTests::pullsItemsFromContainerAbove);
        tests.add("transfer/pulls_only_matching_items_when_occupied", TransferTests::pullsOnlyMatchingItemsWhenOccupied);
        tests.add("transfer/fills_up_partial_stack", TransferTests::fillsUpPartialStack);
        tests.add("transfer/does_not_pull_when_full", TransferTests::doesNotPullWhenFull);
        tests.add("transfer/pushes_and_pulls_in_one_operation", TransferTests::pushesAndPullsInOneOperation);
        tests.add("transfer/does_nothing_without_work", TransferTests::doesNothingWithoutWork);
        tests.add("transfer/keeps_items_when_destination_is_full", TransferTests::keepsItemsWhenDestinationIsFull);
        tests.add("transfer/keeps_items_when_destination_does_not_accept_them", TransferTests::keepsItemsWhenDestinationDoesNotAcceptThem);
        tests.add("transfer/handles_items_with_small_stack_size", TransferTests::handlesItemsWithSmallStackSize);
        tests.add("transfer/double_chest", TransferTests::doubleChest);
        tests.add("transfer/furnace", TransferTests::furnace);
        tests.add("transfer/composter", TransferTests::composter);
        tests.add("transfer/shulker_box", TransferTests::shulkerBox);
        tests.add("transfer/chiseled_bookshelf_and_jukebox", TransferTests::chiseledBookshelfAndJukebox);
        tests.add("transfer/vanilla_hopper", TransferTests::vanillaHopper);
        tests.add("transfer/ignores_block_entities_without_inventory", TransferTests::ignoresBlockEntitiesWithoutInventory);
        tests.add("transfer/vanilla_container_blocks_of_other_mods", TransferTests::vanillaContainerBlocksOfOtherMods);
        tests.add("transfer/sided_vanilla_container_blocks_of_other_mods", TransferTests::sidedVanillaContainerBlocksOfOtherMods);
        tests.add("transfer/container_entities", TransferTests::containerEntities);
        tests.add("transfer/container_entities_of_other_mods", TransferTests::containerEntitiesOfOtherMods);
        tests.add("transfer/sided_container_entities_of_other_mods", TransferTests::sidedContainerEntitiesOfOtherMods);
        tests.add("transfer/ignores_other_entities", TransferTests::ignoresOtherEntities);
        tests.add("transfer/redstone_signal_stops_hopper", TransferTests::redstoneSignalStopsHopper);
        tests.add("transfer/hopper_placed_next_to_signal_is_stopped", TransferTests::hopperPlacedNextToSignalIsStopped);
        tests.add("transfer/hopper_without_level_does_nothing", TransferTests::hopperWithoutLevelDoesNothing);
        tests.add("transfer/waits_for_cooldown", TransferTests::waitsForCooldown);
        tests.add("transfer/chained_hoppers_share_the_cooldown", TransferTests::chainedHoppersShareTheCooldown);
        tests.add("transfer/longer_cooldown_is_kept", TransferTests::longerCooldownIsKept);
        tests.add("transfer/moves_items_in_real_time", TransferTests::movesItemsInRealTime);
        tests.add("transfer/hopper_chain_loses_no_items", TransferTests::hopperChainLosesNoItems);
    }

    /** A hopper pushes exactly one item per operation into the container it points to (down and all four sides). */
    public static void pushesItemsInFacingDirection(GameTestHelper helper) {
        for (Direction facing : HopperBlock.FACING.getPossibleValues()) {
            BlockPos destinationPos = HOPPER.relative(facing);
            Container destination = TestUtils.placeContainer(helper, destinationPos, Blocks.BARREL);
            WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper, HOPPER, facing);
            hopper.setItem(0, new ItemStack(Items.APPLE, 3));
            TestUtils.operate(hopper);
            TestUtils.assertCount(helper, destination, Items.APPLE, 1, "the container " + facing);
            TestUtils.assertCount(helper, hopper, Items.APPLE, 2, "the hopper facing " + facing);
            TestUtils.operate(hopper);
            TestUtils.operate(hopper);
            TestUtils.assertCount(helper, destination, Items.APPLE, 3, "the container " + facing);
            helper.assertTrue(hopper.isEmpty(), "the hopper facing " + facing + " is not empty after pushing everything");
            helper.setBlock(HOPPER, Blocks.AIR);
            helper.setBlock(destinationPos, Blocks.AIR);
        }
        helper.succeed();
    }

    /** A hopper pulls one item per operation from the container above, from the first slot that is not empty. */
    public static void pullsItemsFromContainerAbove(GameTestHelper helper) {
        Container source = TestUtils.placeContainer(helper, ABOVE, Blocks.CHEST);
        source.setItem(5, new ItemStack(Items.APPLE, 2));
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 1, "the hopper");
        TestUtils.assertCount(helper, source, Items.APPLE, 1, "the chest");
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 2, "the hopper");
        helper.assertTrue(source.isEmpty(), "the chest is not empty");
        helper.succeed();
    }

    /** If all slots contain other items, only the matching item is pulled, even if it is not the first of the container. */
    public static void pullsOnlyMatchingItemsWhenOccupied(GameTestHelper helper) {
        Container source = TestUtils.placeContainer(helper, ABOVE, Blocks.CHEST);
        source.setItem(0, new ItemStack(Items.STICK, 4));
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        TestUtils.fill(hopper, new ItemStack(Items.APPLE));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, source, Items.STICK, 4, "the chest");
        TestUtils.assertCount(helper, hopper, Items.APPLE, TestUtils.SLOTS, "the hopper");
        source.setItem(1, new ItemStack(Items.APPLE));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, source, Items.STICK, 4, "the chest");
        TestUtils.assertCount(helper, source, Items.APPLE, 0, "the chest");
        TestUtils.assertCount(helper, hopper, Items.APPLE, TestUtils.SLOTS + 1, "the hopper");
        helper.succeed();
    }

    /** Regression 1.19.3-1.3.3.0: the hopper fills up with the item it already contains as long as there is space. */
    public static void fillsUpPartialStack(GameTestHelper helper) {
        Container source = TestUtils.placeContainer(helper, ABOVE, Blocks.CHEST);
        source.setItem(0, new ItemStack(Items.APPLE, 10));
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        TestUtils.fill(hopper, new ItemStack(Items.APPLE, 64));
        hopper.setItem(0, new ItemStack(Items.APPLE, 62));
        for (int i = 0; i < 4; i++) {
            TestUtils.operate(hopper);
        }
        TestUtils.assertCount(helper, hopper, Items.APPLE, 64 * TestUtils.SLOTS, "the hopper");
        TestUtils.assertCount(helper, source, Items.APPLE, 8, "the chest");
        helper.succeed();
    }

    /** A full hopper pulls nothing and does not start a cooldown. */
    public static void doesNotPullWhenFull(GameTestHelper helper) {
        Container source = TestUtils.placeContainer(helper, ABOVE, Blocks.CHEST);
        source.setItem(0, new ItemStack(Items.APPLE, 10));
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        TestUtils.fill(hopper, new ItemStack(Items.APPLE, 64));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 64 * TestUtils.SLOTS, "the hopper");
        TestUtils.assertCount(helper, source, Items.APPLE, 10, "the chest");
        helper.assertValueEqual(TestUtils.cooldown(hopper), 0, "cooldown after an operation without effect");
        helper.succeed();
    }

    /** One operation pushes one item and pulls one item, like the vanilla hopper. */
    public static void pushesAndPullsInOneOperation(GameTestHelper helper) {
        Container source = TestUtils.placeContainer(helper, ABOVE, Blocks.BARREL);
        Container destination = TestUtils.placeContainer(helper, BELOW, Blocks.BARREL);
        source.setItem(0, new ItemStack(Items.APPLE, 2));
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, source, Items.APPLE, 1, "the source");
        TestUtils.assertCount(helper, hopper, Items.APPLE, 1, "the hopper");
        TestUtils.assertCount(helper, destination, Items.APPLE, 1, "the destination");
        helper.assertValueEqual(TestUtils.cooldown(hopper), Services.CONFIG.getCooldown(), "cooldown after an operation");
        helper.succeed();
    }

    /** Without container, items or with empty containers nothing happens and no cooldown is started. */
    public static void doesNothingWithoutWork(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        TestUtils.operate(hopper);
        helper.assertValueEqual(TestUtils.cooldown(hopper), 0, "cooldown of a hopper without containers");
        hopper.setItem(0, new ItemStack(Items.APPLE, 3));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 3, "a hopper without destination");
        helper.assertValueEqual(TestUtils.cooldown(hopper), 0, "cooldown of a hopper without destination");
        TestUtils.placeContainer(helper, ABOVE, Blocks.CHEST);
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 3, "a hopper below an empty chest");
        helper.assertValueEqual(TestUtils.cooldown(hopper), 0, "cooldown of a hopper below an empty chest");
        helper.succeed();
    }

    /** Nothing is lost when the destination is full (with the same or with other items). */
    public static void keepsItemsWhenDestinationIsFull(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        Container destination = TestUtils.placeContainer(helper, BELOW, Blocks.DROPPER);
        hopper.setItem(0, new ItemStack(Items.APPLE, 3));
        TestUtils.fill(destination, new ItemStack(Items.APPLE, 64));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 3, "the hopper above a full dropper");
        TestUtils.assertCount(helper, destination, Items.APPLE, 64 * destination.getContainerSize(), "the full dropper");
        // not full, but no slot for this item: the hopper takes the item out and must put it back
        TestUtils.fill(destination, new ItemStack(Items.STICK, 1));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 3, "the hopper above a dropper with other items");
        TestUtils.assertCount(helper, destination, Items.APPLE, 0, "the dropper with other items");
        helper.assertValueEqual(TestUtils.cooldown(hopper), 0, "cooldown after an operation without effect");
        helper.succeed();
    }

    /** An item the destination does not accept from this side stays in the hopper (stone is no furnace fuel). */
    public static void keepsItemsWhenDestinationDoesNotAcceptThem(GameTestHelper helper) {
        Direction facing = Direction.NORTH;
        BlockPos furnacePos = HOPPER.relative(facing);
        Container furnace = TestUtils.placeContainer(helper, furnacePos, Blocks.FURNACE);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper, HOPPER, facing);
        hopper.setItem(0, new ItemStack(Items.STONE));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.STONE, 1, "the hopper");
        helper.assertTrue(furnace.isEmpty(), "the furnace accepted stone as fuel");
        helper.succeed();
    }

    /** Items that stack to 1 or 16 are not stacked higher than allowed and are not lost. */
    public static void handlesItemsWithSmallStackSize(GameTestHelper helper) {
        for (var item : List.of(Items.IRON_SWORD, Items.ENDER_PEARL)) {
            int max = new ItemStack(item).getMaxStackSize();
            Container source = TestUtils.placeContainer(helper, ABOVE, Blocks.BARREL);
            WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
            TestUtils.fill(source, new ItemStack(item, max));
            int total = TestUtils.count(source, item);
            for (int i = 0; i < max * TestUtils.SLOTS + 2; i++) {
                TestUtils.operate(hopper);
            }
            TestUtils.assertCount(helper, hopper, item, max * TestUtils.SLOTS, "the full hopper");
            TestUtils.assertCount(helper, source, item, total - max * TestUtils.SLOTS, "the source");
            Container destination = TestUtils.placeContainer(helper, BELOW, Blocks.DROPPER);
            TestUtils.fill(destination, new ItemStack(item, max));
            TestUtils.operate(hopper);
            TestUtils.assertCount(helper, hopper, item, max * TestUtils.SLOTS, "the hopper above a full dropper");
            TestUtils.assertCount(helper, destination, item, max * destination.getContainerSize(), "the full dropper");
            helper.setBlock(HOPPER, Blocks.AIR);
            helper.setBlock(ABOVE, Blocks.AIR);
            helper.setBlock(BELOW, Blocks.AIR);
        }
        helper.succeed();
    }

    /** Both halves of a double chest are emptied and filled, no matter which half touches the hopper. */
    public static void doubleChest(GameTestHelper helper) {
        for (ChestType type : List.of(ChestType.LEFT, ChestType.RIGHT)) {
            BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, type);
            Direction other = ChestBlock.getConnectedDirection(chest);
            BlockState otherChest = chest.setValue(ChestBlock.TYPE, type.getOpposite());
            helper.setBlock(ABOVE, chest);
            Container otherSource = TestUtils.placeContainer(helper, ABOVE.relative(other), otherChest);
            otherSource.setItem(26, new ItemStack(Items.APPLE));
            WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
            TestUtils.operate(hopper);
            TestUtils.assertCount(helper, hopper, Items.APPLE, 1, "the hopper below the " + type + " half of a double chest");
            helper.assertTrue(otherSource.isEmpty(), "the other half of the double chest is not empty");

            Container destination = TestUtils.placeContainer(helper, BELOW, chest);
            Container otherDestination = TestUtils.placeContainer(helper, BELOW.relative(other), otherChest);
            TestUtils.fill(destination, new ItemStack(Items.STICK, 64));
            TestUtils.operate(hopper);
            TestUtils.assertCount(helper, otherDestination, Items.APPLE, 1, "the other half of a double chest below the hopper");
            helper.assertTrue(hopper.isEmpty(), "the hopper is not empty");
            for (BlockPos pos : List.of(HOPPER, ABOVE, ABOVE.relative(other), BELOW, BELOW.relative(other))) {
                TestUtils.clear(helper, pos);
            }
        }
        helper.succeed();
    }

    /**
     * Furnaces are filled like with a vanilla hopper: ingredients from above, fuel from the side. From below only
     * results and empty buckets are pulled.
     */
    public static void furnace(GameTestHelper helper) {
        // from above: ingredient slot
        Container furnace = TestUtils.placeContainer(helper, BELOW, Blocks.FURNACE);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.COAL));
        TestUtils.operate(hopper);
        helper.assertTrue(furnace.getItem(0).is(Items.COAL), "a hopper above does not fill the ingredient slot");
        // from the side: fuel slot
        Direction facing = Direction.NORTH;
        BlockPos sidePos = HOPPER.relative(facing);
        furnace = TestUtils.placeContainer(helper, sidePos, Blocks.FURNACE);
        hopper = TestUtils.placeHopper(helper, HOPPER, facing);
        hopper.setItem(0, new ItemStack(Items.COAL));
        TestUtils.operate(hopper);
        helper.assertTrue(furnace.getItem(1).is(Items.COAL), "a hopper at the side does not fill the fuel slot");
        // from below: result slot and empty buckets, but neither ingredients nor fuel
        helper.setBlock(sidePos, Blocks.AIR);
        furnace = TestUtils.placeContainer(helper, ABOVE, Blocks.FURNACE);
        furnace.setItem(0, new ItemStack(Items.RAW_IRON));
        furnace.setItem(1, new ItemStack(Items.COAL));
        TestUtils.operate(hopper);
        helper.assertTrue(hopper.isEmpty(), "ingredients or fuel were pulled out of the furnace");
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.IRON_INGOT, 1, "the hopper below the furnace");
        hopper.setItem(0, ItemStack.EMPTY);
        furnace.setItem(1, new ItemStack(Items.BUCKET));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.BUCKET, 1, "the hopper below the furnace");
        helper.succeed();
    }

    /** Regression 1.16: the composter (no block entity) is filled from above and bone meal is pulled out from below. */
    public static void composter(GameTestHelper helper) {
        helper.setBlock(BELOW, Blocks.COMPOSTER);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.STONE));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.STONE, 1, "the hopper above a composter");
        hopper.setItem(0, new ItemStack(Items.PUMPKIN_PIE, 2)); // composts with 100%
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.PUMPKIN_PIE, 1, "the hopper above a composter");
        helper.assertBlockProperty(BELOW, ComposterBlock.LEVEL, 1);

        hopper.setItem(0, ItemStack.EMPTY);
        helper.setBlock(ABOVE, Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL, 7));
        TestUtils.operate(hopper);
        helper.assertTrue(hopper.isEmpty(), "something was pulled out of a composter that is not ready");
        helper.setBlock(ABOVE, Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL, 8));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.BONE_MEAL, 1, "the hopper below a ready composter");
        helper.assertBlockProperty(ABOVE, ComposterBlock.LEVEL, 0);
        helper.succeed();
    }

    /** Shulker boxes are filled and emptied, but do not accept other shulker boxes. */
    public static void shulkerBox(GameTestHelper helper) {
        Block box = Blocks.SHULKER_BOX;
        Container destination = TestUtils.placeContainer(helper, BELOW, box);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(box));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, box.asItem(), 1, "the hopper");
        helper.assertTrue(destination.isEmpty(), "a shulker box was put into a shulker box");
        hopper.setItem(0, new ItemStack(Items.APPLE));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, destination, Items.APPLE, 1, "the shulker box below");
        Container source = TestUtils.placeContainer(helper, ABOVE, box);
        source.setItem(3, new ItemStack(Items.STICK));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.STICK, 1, "the hopper below the shulker box");
        helper.succeed();
    }

    /** Chiseled bookshelves (1.20.1-1.5.1.0) and jukeboxes only accept their own items. */
    public static void chiseledBookshelfAndJukebox(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        for (var entry : List.of(new ItemStack(Items.BOOK), new ItemStack(Items.MUSIC_DISC_CAT))) {
            Block block = entry.is(Items.BOOK) ? Blocks.CHISELED_BOOKSHELF : Blocks.JUKEBOX;
            Container destination = TestUtils.placeContainer(helper, BELOW, block);
            hopper.setItem(0, new ItemStack(Items.STONE));
            TestUtils.operate(hopper);
            TestUtils.assertCount(helper, hopper, Items.STONE, 1, "the hopper above " + block);
            hopper.setItem(0, entry.copy());
            TestUtils.operate(hopper);
            TestUtils.assertCount(helper, destination, entry.getItem(), 1, block.toString());
            helper.assertTrue(hopper.isEmpty(), "the hopper above " + block + " is not empty");
        }
        TestUtils.clear(helper, BELOW); // the redstone signal of the playing jukebox would stop the hopper
        Container bookshelf = TestUtils.placeContainer(helper, ABOVE, Blocks.CHISELED_BOOKSHELF);
        bookshelf.setItem(2, new ItemStack(Items.BOOK));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.BOOK, 1, "the hopper below a chiseled bookshelf");
        helper.succeed();
    }

    /** Vanilla hoppers are filled and emptied, and a vanilla hopper fills and empties the hopper of this mod. */
    public static void vanillaHopper(GameTestHelper helper) {
        Container vanillaAbove = TestUtils.placeContainer(helper, ABOVE, Blocks.HOPPER);
        Container vanillaBelow = TestUtils.placeContainer(helper, BELOW, Blocks.HOPPER);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE));
        vanillaAbove.setItem(0, new ItemStack(Items.APPLE));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, vanillaBelow, Items.APPLE, 1, "the vanilla hopper below");
        TestUtils.assertCount(helper, hopper, Items.APPLE, 1, "the hopper");
        helper.assertTrue(vanillaAbove.isEmpty(), "the vanilla hopper above is not empty");
        // now the real ticks of the vanilla hoppers: the upper one pushes into this hopper, the lower one pulls out of it
        hopper.setItem(0, ItemStack.EMPTY);
        vanillaBelow.setItem(0, ItemStack.EMPTY);
        vanillaAbove.setItem(0, new ItemStack(Items.STICK, 2));
        helper.succeedWhen(() -> {
            TestUtils.assertCount(helper, vanillaBelow, Items.STICK, 2, "the vanilla hopper below");
            helper.assertTrue(hopper.isEmpty() && vanillaAbove.isEmpty(), "sticks were duplicated");
        });
    }

    /**
     * Regression <a href="https://github.com/cech12/WoodenHopper/issues/24">#24</a>: block entities without inventory
     * above or below the hopper do not crash the game. Items lying on them are picked up.
     */
    public static void ignoresBlockEntitiesWithoutInventory(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        for (Block block : List.of(Blocks.SKELETON_SKULL, Blocks.BELL, Blocks.ENCHANTING_TABLE, Blocks.DAYLIGHT_DETECTOR)) {
            hopper.setItem(0, new ItemStack(Items.APPLE, 2));
            helper.setBlock(ABOVE, block);
            helper.setBlock(BELOW, block);
            helper.assertTrue(helper.getBlockState(ABOVE).hasBlockEntity(), "test setup broken: " + block + " has no block entity");
            TestUtils.operate(hopper);
            TestUtils.assertCount(helper, hopper, Items.APPLE, 2, "the hopper between two " + block);
            helper.assertValueEqual(TestUtils.cooldown(hopper), 0, "cooldown between two " + block);
        }
        helper.succeed();
    }

    /** 1.20.4-2.2.1.0: blocks of other mods that only implement the vanilla container interface are supported. */
    public static void vanillaContainerBlocksOfOtherMods(GameTestHelper helper) {
        Block block = TestContainers.block(TestContainers.CONTAINER);
        Container source = TestUtils.placeContainer(helper, ABOVE, block);
        Container destination = TestUtils.placeContainer(helper, BELOW, block);
        pushAndPull(helper, source, destination, 0);
        helper.succeed();
    }

    /** 1.20.4-2.2.1.0: sided containers of other mods are filled from above and emptied from below. */
    public static void sidedVanillaContainerBlocksOfOtherMods(GameTestHelper helper) {
        Block block = TestContainers.block(TestContainers.WORLDLY_CONTAINER);
        Container source = TestUtils.placeContainer(helper, ABOVE, block);
        Container destination = TestUtils.placeContainer(helper, BELOW, block);
        source.setItem(TestContainers.INPUT_SLOT, new ItemStack(Items.STICK)); // must not be pulled
        pushAndPull(helper, source, destination, TestContainers.OUTPUT_SLOT);
        TestUtils.assertCount(helper, source, Items.STICK, 1, "the input slot of the sided container");
        helper.assertTrue(destination.getItem(TestContainers.INPUT_SLOT).is(Items.APPLE), "the wrong slot was filled");
        helper.succeed();
    }

    /** Puts an apple in hopper and source slot, runs one operation and checks that both apples moved down. */
    private static void pushAndPull(GameTestHelper helper, Container source, Container destination, int sourceSlot) {
        source.setItem(sourceSlot, new ItemStack(Items.APPLE));
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, destination, Items.APPLE, 1, "the destination");
        TestUtils.assertCount(helper, hopper, Items.APPLE, 1, "the hopper");
        TestUtils.assertCount(helper, source, Items.APPLE, 0, "the source");
    }

    /** 1.19-1.3.0.0: minecarts with chests or hoppers and chest boats are filled and emptied. */
    public static void containerEntities(GameTestHelper helper) {
        for (EntityType<?> type : List.of(EntityTypes.CHEST_MINECART, EntityTypes.HOPPER_MINECART, EntityTypes.OAK_CHEST_BOAT, EntityTypes.BAMBOO_CHEST_RAFT)) {
            Entity source = helper.spawn(type, Vec3.atBottomCenterOf(ABOVE));
            Entity destination = helper.spawn(type, Vec3.atBottomCenterOf(BELOW));
            pushAndPull(helper, (Container) source, (Container) destination, 1);
            helper.setBlock(HOPPER, Blocks.AIR);
            ((Container) destination).clearContent();
            source.discard();
            destination.discard();
        }
        helper.succeed();
    }

    /**
     * 1.20.6-2.3.0.0: entities of other mods that only implement the vanilla container interface are supported like by
     * the vanilla hopper.
     */
    public static void containerEntitiesOfOtherMods(GameTestHelper helper) {
        var source = new TestContainers.ContainerMarker(helper.getLevel());
        var destination = new TestContainers.ContainerMarker(helper.getLevel());
        moddedEntities(helper, source, destination, 0);
    }

    /** 1.20.6-2.3.0.0: like {@link #containerEntitiesOfOtherMods}, but with entities that have a sided container. */
    public static void sidedContainerEntitiesOfOtherMods(GameTestHelper helper) {
        var source = new TestContainers.WorldlyContainerMarker(helper.getLevel());
        var destination = new TestContainers.WorldlyContainerMarker(helper.getLevel());
        moddedEntities(helper, source, destination, TestContainers.OUTPUT_SLOT);
    }

    private static <T extends Entity & Container> void moddedEntities(GameTestHelper helper, T source, T destination, int sourceSlot) {
        source.setPos(helper.absoluteVec(Vec3.atCenterOf(ABOVE)));
        destination.setPos(helper.absoluteVec(Vec3.atCenterOf(BELOW)));
        helper.getLevel().addFreshEntity(source);
        helper.getLevel().addFreshEntity(destination);
        try {
            KnownIssues.run(helper, "KI-6: container entities of other mods crash the game", Set.of(Platforms.FABRIC), () ->
                    TestUtils.noException(helper, "hopper next to a container entity", () -> pushAndPull(helper, source, destination, sourceSlot)));
        } finally {
            // the hopper must not tick next to these entities: the crash would stop the whole test server
            helper.setBlock(HOPPER, Blocks.AIR);
            source.discard();
            destination.discard();
        }
    }

    /** Entities without inventory above or below the hopper are ignored. */
    public static void ignoresOtherEntities(GameTestHelper helper) {
        Entity above = helper.spawn(EntityTypes.ARMOR_STAND, Vec3.atBottomCenterOf(ABOVE));
        Entity below = helper.spawn(EntityTypes.MINECART, Vec3.atBottomCenterOf(BELOW));
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE));
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 1, "the hopper");
        above.discard();
        below.discard();
        // a dying entity (still in the world during its death animation) is ignored, too
        LivingEntity dying = (LivingEntity) helper.spawn(EntityTypes.PIG, Vec3.atBottomCenterOf(BELOW));
        dying.setHealth(0);
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 1, "the hopper above a dying entity");
        dying.discard();
        helper.succeed();
    }

    /** A redstone signal stops the hopper, without the signal it works again. */
    public static void redstoneSignalStopsHopper(GameTestHelper helper) {
        BlockPos redstone = HOPPER.north();
        Container destination = TestUtils.placeContainer(helper, BELOW, Blocks.BARREL);
        Container source = TestUtils.placeContainer(helper, ABOVE, Blocks.BARREL);
        source.setItem(0, new ItemStack(Items.APPLE));
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        helper.setBlock(redstone, Blocks.REDSTONE_BLOCK);
        helper.assertBlockProperty(HOPPER, HopperBlock.ENABLED, false);
        hopper.setItem(0, new ItemStack(Items.APPLE));
        TestUtils.operate(hopper);
        helper.assertTrue(destination.isEmpty(), "a powered hopper pushes items");
        TestUtils.assertCount(helper, source, Items.APPLE, 1, "the source above a powered hopper");
        helper.setBlock(redstone, Blocks.AIR);
        helper.assertBlockProperty(HOPPER, HopperBlock.ENABLED, true);
        TestUtils.operate(hopper);
        TestUtils.assertCount(helper, destination, Items.APPLE, 1, "the destination");
        helper.assertTrue(source.isEmpty(), "the source is not empty");
        helper.succeed();
    }

    /** A hopper that is placed next to an active redstone signal is stopped from the beginning, like the vanilla hopper. */
    public static void hopperPlacedNextToSignalIsStopped(GameTestHelper helper) {
        helper.setBlock(HOPPER.north(), Blocks.REDSTONE_BLOCK);
        Container destination = TestUtils.placeContainer(helper, BELOW, Blocks.BARREL);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        helper.assertBlockProperty(HOPPER, HopperBlock.ENABLED, false);
        hopper.setItem(0, new ItemStack(Items.APPLE));
        TestUtils.operate(hopper);
        KnownIssues.run(helper, "KI-9: hoppers placed next to a redstone signal are not stopped", Platforms.ALL, () ->
                helper.assertTrue(destination.isEmpty(), "a hopper placed next to a redstone signal pushes items"));
    }

    /** A hopper that is not (yet) part of a level does nothing instead of crashing. */
    public static void hopperWithoutLevelDoesNothing(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(HOPPER);
        WoodenHopperBlockEntity hopper = (WoodenHopperBlockEntity) Services.REGISTRY.getNewBlockEntity(pos, TestUtils.hopperState(Direction.DOWN));
        ItemEntity item = new ItemEntity(helper.getLevel(), pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.APPLE));
        WoodenHopperBlockEntity.tick(null, hopper);
        hopper.onItemEntityIsCaptured(item);
        helper.assertTrue(hopper.isEmpty(), "a hopper without level picked up an item");
        helper.assertValueEqual(item.getItem().getCount(), 1, "items in the world");
        helper.succeed();
    }

    /** After an operation nothing happens until the configured number of ticks has passed. */
    public static void waitsForCooldown(GameTestHelper helper) {
        Container destination = TestUtils.placeContainer(helper, BELOW, Blocks.BARREL);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE, 10));
        TestUtils.operate(hopper);
        int cooldown = Services.CONFIG.getCooldown();
        for (int operation = 1; operation <= 3; operation++) {
            TestUtils.assertCount(helper, destination, Items.APPLE, operation, "the destination after operation " + operation);
            for (int tick = 1; tick < cooldown; tick++) {
                WoodenHopperBlockEntity.tick(helper.getLevel(), hopper);
                TestUtils.assertCount(helper, destination, Items.APPLE, operation, "the destination " + tick + " ticks after operation " + operation);
            }
            WoodenHopperBlockEntity.tick(helper.getLevel(), hopper);
        }
        helper.succeed();
    }

    /**
     * An empty hopper that gets an item from another hopper waits for the cooldown before it passes the item on. If it
     * already ticked in this game tick, it waits one tick less (like vanilla), so chains have a constant speed.
     */
    public static void chainedHoppersShareTheCooldown(GameTestHelper helper) {
        int cooldown = Services.CONFIG.getCooldown();
        WoodenHopperBlockEntity lower = TestUtils.placeHopper(helper, BELOW, Direction.DOWN);
        WoodenHopperBlockEntity upper = TestUtils.placeHopper(helper);
        upper.setItem(0, new ItemStack(Items.APPLE, 3));
        TestUtils.operate(upper);
        TestUtils.assertCount(helper, lower, Items.APPLE, 1, "the lower hopper");
        helper.assertValueEqual(TestUtils.cooldown(upper), cooldown, "cooldown of the upper hopper");
        helper.assertValueEqual(TestUtils.cooldown(lower), cooldown, "cooldown of a hopper that did not tick yet");
        // not empty any more: the cooldown of the lower hopper stays unchanged
        lower.setTransferCooldown(3);
        TestUtils.operate(upper);
        TestUtils.assertCount(helper, lower, Items.APPLE, 2, "the lower hopper");
        helper.assertValueEqual(TestUtils.cooldown(lower), 3, "cooldown of a hopper that was not empty");
        // the lower hopper ticks before the upper one
        lower.setItem(0, ItemStack.EMPTY);
        TestUtils.clear(helper, HOPPER); // nothing to pull
        TestUtils.operate(lower);
        upper = TestUtils.placeHopper(helper);
        upper.setItem(0, new ItemStack(Items.APPLE));
        TestUtils.operate(upper);
        TestUtils.assertCount(helper, lower, Items.APPLE, 1, "the lower hopper");
        helper.assertValueEqual(TestUtils.cooldown(lower), cooldown - 1, "cooldown of a hopper that already ticked");
        helper.succeed();
    }

    /**
     * A running cooldown that is longer than the configured one (set by commands or other mods) is not shortened when
     * an empty hopper gets an item, neither by another hopper nor by the item API of the loader (like vanilla).
     */
    public static void longerCooldownIsKept(GameTestHelper helper) {
        int longCooldown = Services.CONFIG.getCooldown() + 10;
        WoodenHopperBlockEntity lower = TestUtils.placeHopper(helper, BELOW, Direction.DOWN);
        WoodenHopperBlockEntity upper = TestUtils.placeHopper(helper);
        upper.setItem(0, new ItemStack(Items.APPLE));
        lower.setTransferCooldown(longCooldown);
        TestUtils.operate(upper);
        TestUtils.assertCount(helper, lower, Items.APPLE, 1, "the lower hopper");
        int afterHopper = TestUtils.cooldown(lower);
        lower.setItem(0, ItemStack.EMPTY);
        lower.setTransferCooldown(longCooldown);
        GameTestPlatform.INSTANCE.insertItems(helper.getLevel(), helper.absolutePos(BELOW), Direction.NORTH, new ItemStack(Items.APPLE), false);
        TestUtils.assertCount(helper, lower, Items.APPLE, 1, "the lower hopper");
        int afterItemApi = TestUtils.cooldown(lower);
        KnownIssues.run(helper, "KI-10: a longer cooldown is shortened when an empty hopper gets an item", Set.of(Platforms.NEOFORGE), () -> {
            helper.assertValueEqual(afterHopper, longCooldown, "cooldown after an item of another hopper");
            helper.assertValueEqual(afterItemApi, longCooldown, "cooldown after an item of the item API");
        });
    }

    /** Placed hoppers tick on their own and move one item every {@link TestUtils#DEFAULT_COOLDOWN} ticks. */
    public static void movesItemsInRealTime(GameTestHelper helper) {
        Container destination = TestUtils.placeContainer(helper, BELOW, Blocks.BARREL);
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE, 10));
        List<Long> times = new ArrayList<>();
        helper.onEachTick(() -> {
            int moved = TestUtils.count(destination, Items.APPLE);
            if (moved > times.size()) {
                helper.assertValueEqual(moved, times.size() + 1, "items moved at once");
                times.add(helper.getLevel().getGameTime());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(times.size() >= 4, "only " + times.size() + " items were moved");
            for (int i = 1; i < times.size(); i++) {
                helper.assertValueEqual((int) (times.get(i) - times.get(i - 1)), TestUtils.DEFAULT_COOLDOWN, "ticks between two operations");
            }
        });
    }

    /** Items that move through a chain chest, hopper, hopper, chest all arrive (nothing is lost or duplicated). */
    public static void hopperChainLosesNoItems(GameTestHelper helper) {
        Container source = TestUtils.placeContainer(helper, ABOVE, Blocks.CHEST);
        source.setItem(0, new ItemStack(Items.APPLE, 3));
        source.setItem(1, new ItemStack(Items.STICK, 2));
        Direction side = Direction.EAST;
        TestUtils.placeHopper(helper);
        TestUtils.placeHopper(helper, BELOW, side);
        BlockPos destinationPos = BELOW.relative(side);
        Container destination = TestUtils.placeContainer(helper, destinationPos, Blocks.BARREL);
        helper.succeedWhen(() -> {
            TestUtils.assertCount(helper, destination, Items.APPLE, 3, "the destination");
            TestUtils.assertCount(helper, destination, Items.STICK, 2, "the destination");
        });
    }

}
