package de.cech12.woodenhopper.gametest.tests;

import de.cech12.woodenhopper.blockentity.WoodenHopperBlockEntity;
import de.cech12.woodenhopper.gametest.GameTestPlatform;
import de.cech12.woodenhopper.gametest.KnownIssues;
import de.cech12.woodenhopper.gametest.Platforms;
import de.cech12.woodenhopper.gametest.TestUtils;
import de.cech12.woodenhopper.gametest.WoodenHopperGameTests;
import de.cech12.woodenhopper.inventory.WoodenHopperContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * Opening the hopper and moving items in its menu.
 */
public final class MenuTests {

    private static final BlockPos HOPPER = TestUtils.HOPPER_POS;
    /** Slots of the player inventory without armor and offhand. */
    private static final int PLAYER_SLOTS = 36;
    /** Menu slot of the first hotbar slot (inventory slot 0). */
    private static final int HOTBAR = TestUtils.SLOTS + 27;

    private MenuTests() {}

    public static void register(WoodenHopperGameTests.TestCollector tests) {
        tests.add("menu/opens_on_right_click", MenuTests::opensOnRightClick);
        tests.add("menu/spectator_can_look_inside", MenuTests::spectatorCanLookInside);
        tests.add("menu/does_not_open_without_block_entity", MenuTests::doesNotOpenWithoutBlockEntity);
        tests.add("menu/locked_hopper_does_not_open", MenuTests::lockedHopperDoesNotOpen);
        tests.add("menu/closes_when_too_far_away", MenuTests::closesWhenTooFarAway);
        tests.add("menu/client_menu_has_the_same_slots", MenuTests::clientMenuHasTheSameSlots);
        tests.add("menu/shift_click_into_hopper", MenuTests::shiftClickIntoHopper);
        tests.add("menu/shift_click_into_hopper_with_same_item", MenuTests::shiftClickIntoHopperWithSameItem);
        tests.add("menu/shift_click_into_hopper_partly", MenuTests::shiftClickIntoHopperPartly);
        tests.add("menu/shift_click_into_full_hopper", MenuTests::shiftClickIntoFullHopper);
        tests.add("menu/shift_click_out_of_hopper", MenuTests::shiftClickOutOfHopper);
        tests.add("menu/shift_click_out_of_hopper_partly", MenuTests::shiftClickOutOfHopperPartly);
        tests.add("menu/shift_click_out_of_hopper_with_full_inventory", MenuTests::shiftClickOutOfHopperWithFullInventory);
        tests.add("menu/clicks_move_items", MenuTests::clicksMoveItems);
    }

    private static InteractionResult rightClick(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos absolute = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.NORTH, absolute, false);
        return player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    /** Opens the hopper like a player does. */
    private static WoodenHopperContainer open(GameTestHelper helper, ServerPlayer player) {
        rightClick(helper, player, HOPPER);
        helper.assertTrue(player.containerMenu instanceof WoodenHopperContainer, "the hopper menu was not opened");
        return (WoodenHopperContainer) player.containerMenu;
    }

    private static TestUtils.TestPlayer player(GameTestHelper helper) {
        return TestUtils.player(helper, GameType.SURVIVAL, ItemStack.EMPTY);
    }

    private static void shiftClick(ServerPlayer player, int menuSlot) {
        player.containerMenu.clicked(menuSlot, 0, ContainerInput.QUICK_MOVE, player);
    }

    private static void assertTotal(GameTestHelper helper, WoodenHopperBlockEntity hopper, ServerPlayer player, Item item, int expected) {
        int total = TestUtils.count(hopper, item) + TestUtils.count(player.getInventory(), item) + countIf(player.containerMenu.getCarried(), item);
        helper.assertValueEqual(total, expected, "total number of " + item + " in hopper and player inventory");
    }

    private static int countIf(ItemStack stack, Item item) {
        return stack.is(item) ? stack.getCount() : 0;
    }

    /** A right-click opens the menu with the (custom) name of the hopper and counts the vanilla statistic. */
    public static void opensOnRightClick(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE, 3));
        TestUtils.TestPlayer player = player(helper);
        InteractionResult result = rightClick(helper, player, HOPPER);
        helper.assertTrue(result.consumesAction(), "the right-click was not consumed: " + result);
        helper.assertTrue(player.containerMenu instanceof WoodenHopperContainer, "the hopper menu was not opened");
        helper.assertValueEqual(player.containerMenu.getSlot(0).getItem().getCount(), 3, "apples in the menu");
        helper.assertValueEqual(player.getStats().getValue(Stats.CUSTOM.get(Stats.INSPECT_HOPPER)), 1, "statistic \"hoppers searched\"");
        player.doCloseContainer();
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "the menu was not closed");
        helper.assertValueEqual(player.menuTitle(), Component.translatable("block.woodenhopper.wooden_hopper"), "title of the menu");
        Component name = Component.literal("My Hopper");
        ItemStack named = new ItemStack(TestUtils.hopperItem());
        named.set(DataComponents.CUSTOM_NAME, name);
        hopper.applyComponentsFromItemStack(named);
        rightClick(helper, player, HOPPER);
        helper.assertValueEqual(player.menuTitle(), name, "title of the menu of a renamed hopper");
        helper.succeed();
    }

    /** Spectators can look into a hopper (without loot table) like into every vanilla container. */
    public static void spectatorCanLookInside(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE, 3));
        ServerPlayer spectator = TestUtils.player(helper, GameType.SPECTATOR, ItemStack.EMPTY);
        spectator.setGameMode(GameType.SPECTATOR); // useItemOn reads the stored game mode
        KnownIssues.check(helper, "KI-11: the right-click of a spectator throws an exception", Set.of(Platforms.FABRIC), () ->
                TestUtils.noException(helper, "right-click of a spectator", () -> rightClick(helper, spectator, HOPPER)));
        if (Platforms.isFabric()) { // remove together with KI-11
            helper.succeed();
            return;
        }
        helper.assertTrue(spectator.containerMenu instanceof WoodenHopperContainer, "the hopper menu was not opened");
        helper.assertValueEqual(spectator.containerMenu.getSlot(0).getItem().getCount(), 3, "apples in the menu");
        helper.succeed();
    }

    /** A hopper block without block entity (broken world) does not crash. */
    public static void doesNotOpenWithoutBlockEntity(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos absolute = helper.absolutePos(HOPPER);
        InteractionResult result = TestUtils.hopperState(Direction.DOWN).useWithoutItem(helper.getLevel(), player,
                new BlockHitResult(Vec3.atCenterOf(absolute), Direction.NORTH, absolute, false));
        helper.assertTrue(result.consumesAction(), "the right-click was not consumed: " + result);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "a menu was opened");
        helper.succeed();
    }

    /** Spectators cannot open a hopper with a loot table (it would create the loot), players can. */
    public static void lockedHopperDoesNotOpen(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("woodenhopper", "gametest/apples")));
        ServerPlayer spectator = TestUtils.player(helper, GameType.SPECTATOR, ItemStack.EMPTY);
        helper.assertTrue(hopper.createMenu(1, spectator.getInventory(), spectator) == null, "a spectator opened a hopper with loot table");
        helper.assertTrue(hopper.getLootTable() != null, "a spectator unpacked the loot table");
        ServerPlayer player = player(helper);
        open(helper, player);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 1, "the opened hopper");
        helper.succeed();
    }

    /** The menu is only valid near the hopper and as long as the hopper exists. */
    public static void closesWhenTooFarAway(GameTestHelper helper) {
        TestUtils.placeHopper(helper);
        ServerPlayer player = player(helper);
        AbstractContainerMenu menu = open(helper, player);
        helper.assertTrue(menu.stillValid(player), "the menu is not valid next to the hopper");
        player.setPos(player.getX() + 30, player.getY(), player.getZ());
        helper.assertFalse(menu.stillValid(player), "the menu is valid far away from the hopper");
        player.setPos(player.getX() - 30, player.getY(), player.getZ());
        helper.setBlock(HOPPER, Blocks.AIR);
        helper.assertFalse(menu.stillValid(player), "the menu is valid without hopper");
        helper.succeed();
    }

    /** The menu that the client creates with the registered menu type has the same slots as the one of the server: hopper slots, inventory, hotbar. */
    public static void clientMenuHasTheSameSlots(GameTestHelper helper) {
        TestUtils.placeHopper(helper);
        ServerPlayer player = player(helper);
        AbstractContainerMenu server = open(helper, player);
        AbstractContainerMenu client = GameTestPlatform.INSTANCE.createClientMenu(1, player.getInventory());
        helper.assertTrue(client.getType() == server.getType(), "different menu types");
        helper.assertValueEqual(server.slots.size(), TestUtils.SLOTS + PLAYER_SLOTS, "number of slots");
        helper.assertValueEqual(client.slots.size(), server.slots.size(), "number of client slots");
        for (int i = 0; i < server.slots.size(); i++) {
            Slot serverSlot = server.getSlot(i);
            Slot clientSlot = client.getSlot(i);
            helper.assertTrue(serverSlot.x == clientSlot.x && serverSlot.y == clientSlot.y, "different position of slot " + i);
            helper.assertValueEqual(serverSlot.container instanceof Inventory, i >= TestUtils.SLOTS, "slot " + i + " is a slot of the player");
        }
        helper.assertTrue(client.getSlot(HOTBAR).container == player.getInventory() && client.getSlot(HOTBAR).getContainerSlot() == 0, "slot " + HOTBAR + " is not the first hotbar slot");
        helper.succeed();
    }

    /** Shift-click moves a stack into an empty hopper, a click on an empty slot does nothing. */
    public static void shiftClickIntoHopper(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        ServerPlayer player = player(helper);
        open(helper, player);
        shiftClick(player, HOTBAR);
        shiftClick(player, 0);
        helper.assertTrue(hopper.isEmpty(), "shift-click on an empty slot moved something");
        player.getInventory().setItem(0, new ItemStack(Items.APPLE, 64));
        shiftClick(player, HOTBAR);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 64, "the hopper");
        assertTotal(helper, hopper, player, Items.APPLE, 64);
        helper.succeed();
    }

    /** Regression <a href="https://github.com/cech12/WoodenHopper/issues/50">#50</a>: shift-click into a hopper with the same item adds the items. */
    public static void shiftClickIntoHopperWithSameItem(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE, 10));
        ServerPlayer player = player(helper);
        open(helper, player);
        player.getInventory().setItem(0, new ItemStack(Items.APPLE, 20));
        shiftClick(player, HOTBAR);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 30, "the hopper");
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "the moved items are still in the player inventory");
        helper.succeed();
    }

    /** Regression <a href="https://github.com/cech12/WoodenHopper/issues/50">#50</a>: items that do not fit stay in the player inventory. */
    public static void shiftClickIntoHopperPartly(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        TestUtils.fill(hopper, new ItemStack(Items.APPLE, 64));
        hopper.setItem(0, new ItemStack(Items.APPLE, 60));
        ServerPlayer player = player(helper);
        open(helper, player);
        player.getInventory().setItem(0, new ItemStack(Items.APPLE, 20));
        shiftClick(player, HOTBAR);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 64 * TestUtils.SLOTS, "the hopper");
        TestUtils.assertCount(helper, player.getInventory(), Items.APPLE, 16, "the player inventory");
        helper.succeed();
    }

    /** Shift-click into a hopper that is full or contains other items changes nothing. */
    public static void shiftClickIntoFullHopper(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        ServerPlayer player = player(helper);
        open(helper, player);
        player.getInventory().setItem(0, new ItemStack(Items.APPLE, 20));
        for (ItemStack content : java.util.List.of(new ItemStack(Items.APPLE, 64), new ItemStack(Items.STICK, 1))) {
            TestUtils.fill(hopper, content);
            shiftClick(player, HOTBAR);
            TestUtils.assertCount(helper, hopper, content.getItem(), content.getCount() * TestUtils.SLOTS, "the hopper");
            TestUtils.assertCount(helper, player.getInventory(), Items.APPLE, 20, "the player inventory");
        }
        helper.succeed();
    }

    /** Shift-click moves the content of the hopper into the player inventory. */
    public static void shiftClickOutOfHopper(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE, 40));
        ServerPlayer player = player(helper);
        open(helper, player);
        player.getInventory().setItem(3, new ItemStack(Items.APPLE, 30));
        shiftClick(player, 0);
        helper.assertTrue(hopper.isEmpty(), "the hopper is not empty");
        TestUtils.assertCount(helper, player.getInventory(), Items.APPLE, 70, "the player inventory");
        helper.succeed();
    }

    private static void fillPlayerInventory(ServerPlayer player) {
        for (int slot = 0; slot < PLAYER_SLOTS; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
    }

    /** If only a part fits into the player inventory, the rest stays in the hopper and nothing is duplicated. */
    public static void shiftClickOutOfHopperPartly(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE, 40));
        ServerPlayer player = player(helper);
        open(helper, player);
        fillPlayerInventory(player);
        player.getInventory().setItem(0, new ItemStack(Items.APPLE, 54));
        shiftClick(player, 0);
        TestUtils.assertCount(helper, player.getInventory(), Items.APPLE, 64, "the player inventory");
        KnownIssues.run(helper, "KI-8: shift-click out of the hopper duplicates items if only a part fits", Set.of(Platforms.NEOFORGE), () ->
                TestUtils.assertCount(helper, hopper, Items.APPLE, 30, "the hopper"));
    }

    /** With a full player inventory the content stays in the hopper. */
    public static void shiftClickOutOfHopperWithFullInventory(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE, 40));
        ServerPlayer player = player(helper);
        open(helper, player);
        fillPlayerInventory(player);
        shiftClick(player, 0);
        TestUtils.assertCount(helper, hopper, Items.APPLE, 40, "the hopper");
        TestUtils.assertCount(helper, player.getInventory(), Items.APPLE, 0, "the player inventory");
        helper.succeed();
    }

    /** Normal clicks in the hopper slot: take, split, place, add, swap, hotbar key, collect with double-click. */
    public static void clicksMoveItems(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE, 10));
        ServerPlayer player = player(helper);
        AbstractContainerMenu menu = open(helper, player);
        menu.clicked(0, 1, ContainerInput.PICKUP, player); // right-click takes half
        step(helper, hopper, menu, 5, 5, "taking half");
        menu.clicked(0, 1, ContainerInput.PICKUP, player); // right-click with items places one
        step(helper, hopper, menu, 6, 4, "placing one item");
        menu.clicked(0, 0, ContainerInput.PICKUP, player); // left-click places all
        step(helper, hopper, menu, 10, 0, "placing all items");
        menu.clicked(0, 0, ContainerInput.PICKUP, player); // left-click takes all
        step(helper, hopper, menu, 0, 10, "taking all items");
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        step(helper, hopper, menu, 10, 0, "placing all items into an empty slot");
        menu.setCarried(new ItemStack(Items.STICK, 3));
        menu.clicked(0, 0, ContainerInput.PICKUP, player); // swap with the carried items
        TestUtils.assertCount(helper, hopper, Items.STICK, 3, "the hopper after swapping");
        step(helper, hopper, menu, 0, 10, "swapping");
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        menu.setCarried(ItemStack.EMPTY);
        step(helper, hopper, menu, 10, 0, "swapping back");
        menu.clicked(0, 4, ContainerInput.SWAP, player); // hotbar key 5
        TestUtils.assertCount(helper, player.getInventory(), Items.APPLE, 10, "the hotbar");
        step(helper, hopper, menu, 0, 0, "moving to the hotbar");
        menu.clicked(0, 4, ContainerInput.SWAP, player);
        step(helper, hopper, menu, 10, 0, "moving back from the hotbar");
        menu.setCarried(new ItemStack(Items.APPLE, 1));
        menu.clicked(HOTBAR + 8, 0, ContainerInput.PICKUP_ALL, player); // double-click collects from all slots
        step(helper, hopper, menu, 0, 11, "collecting with a double-click");
        helper.succeed();
    }

    private static void step(GameTestHelper helper, WoodenHopperBlockEntity hopper, AbstractContainerMenu menu, int inHopper, int carried, String action) {
        TestUtils.assertCount(helper, hopper, Items.APPLE, inHopper, "the hopper after " + action);
        helper.assertValueEqual(countIf(menu.getCarried(), Items.APPLE), carried, "carried apples after " + action);
    }

}
