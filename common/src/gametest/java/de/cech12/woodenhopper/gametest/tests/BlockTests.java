package de.cech12.woodenhopper.gametest.tests;

import de.cech12.woodenhopper.Constants;
import de.cech12.woodenhopper.blockentity.WoodenHopperBlockEntity;
import de.cech12.woodenhopper.gametest.KnownIssues;
import de.cech12.woodenhopper.gametest.Platforms;
import de.cech12.woodenhopper.gametest.TestUtils;
import de.cech12.woodenhopper.gametest.WoodenHopperGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Block properties, placing and breaking the hopper and its comparator signal.
 */
public final class BlockTests {

    private static final BlockPos HOPPER = TestUtils.HOPPER_POS;

    private BlockTests() {}

    public static void register(WoodenHopperGameTests.TestCollector tests) {
        tests.add("block/is_registered", BlockTests::isRegistered);
        tests.add("block/has_wooden_properties", BlockTests::hasWoodenProperties);
        tests.add("block/has_the_shape_of_a_vanilla_hopper", BlockTests::hasTheShapeOfAVanillaHopper);
        tests.add("block/is_placed_like_a_vanilla_hopper", BlockTests::isPlacedLikeAVanillaHopper);
        tests.add("block/drops_itself_and_its_content", BlockTests::dropsItselfAndItsContent);
        tests.add("block/drops_with_custom_name", BlockTests::dropsWithCustomName);
        tests.add("block/drop_can_be_destroyed_by_explosions", BlockTests::dropCanBeDestroyedByExplosions);
        tests.add("block/comparator_signal", BlockTests::comparatorSignal);
        tests.add("block/hopper_position", BlockTests::hopperPosition);
    }

    /** Block, item, block entity type and menu type are registered with their ids (they are saved in worlds). */
    public static void isRegistered(GameTestHelper helper) {
        var id = Constants.id(TestUtils.HOPPER);
        helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(id), "block is not registered");
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(id), "item is not registered");
        helper.assertTrue(BuiltInRegistries.BLOCK_ENTITY_TYPE.containsKey(id), "block entity type is not registered");
        helper.assertTrue(BuiltInRegistries.MENU.containsKey(Constants.id("woodenhopper")), "menu type is not registered");
        helper.assertTrue(Constants.WOODEN_HOPPER_BLOCK.get() == TestUtils.hopperBlock(), "wrong block constant");
        helper.assertTrue(Constants.WOODEN_HOPPER_ITEM.get() == TestUtils.hopperItem(), "wrong item constant");
        helper.assertTrue(TestUtils.hopperBlock().asItem() == TestUtils.hopperItem(), "the block has another item");
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        helper.assertTrue(hopper.getType() == BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(id), "wrong block entity type " + hopper.getType());
        helper.assertValueEqual(hopper.getContainerSize(), TestUtils.SLOTS, "number of slots");
        helper.succeed();
    }

    /** Wood like properties: mined fastest with an axe (regression 1.18), but every tool gets the drop. */
    public static void hasWoodenProperties(GameTestHelper helper) {
        TestUtils.placeHopper(helper);
        BlockState state = helper.getBlockState(HOPPER);
        helper.assertValueEqual(state.getDestroySpeed(helper.getLevel(), helper.absolutePos(HOPPER)), 2.5F, "hardness");
        helper.assertTrue(state.getSoundType() == SoundType.WOOD, "no wooden sound");
        helper.assertTrue(state.getMapColor(helper.getLevel(), helper.absolutePos(HOPPER)) == MapColor.WOOD, "no wooden map color");
        helper.assertTrue(state.is(BlockTags.MINEABLE_WITH_AXE), "not mineable with an axe");
        helper.assertFalse(state.is(BlockTags.MINEABLE_WITH_PICKAXE), "mineable with a pickaxe");
        helper.assertFalse(state.requiresCorrectToolForDrops(), "requires a tool for drops");
        helper.assertTrue(new ItemStack(Items.IRON_AXE).getDestroySpeed(state) > 1, "an axe is not faster than the hand");
        helper.assertFalse(state.canOcclude(), "hides neighbor blocks");
        helper.succeed();
    }

    /** Same outline and collision shape as the vanilla hopper for every direction. */
    public static void hasTheShapeOfAVanillaHopper(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(HOPPER);
        for (Direction facing : HopperBlock.FACING.getPossibleValues()) {
            BlockState state = TestUtils.hopperState(facing);
            BlockState vanilla = Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing);
            helper.assertValueEqual(state.getShape(helper.getLevel(), pos).toAabbs(), vanilla.getShape(helper.getLevel(), pos).toAabbs(), "outline " + facing);
            helper.assertValueEqual(state.getCollisionShape(helper.getLevel(), pos).toAabbs(), vanilla.getCollisionShape(helper.getLevel(), pos).toAabbs(), "collision shape " + facing);
        }
        helper.succeed();
    }

    /** The item places a hopper that points to the clicked block, on top of a block or below it: down. */
    public static void isPlacedLikeAVanillaHopper(GameTestHelper helper) {
        helper.setBlock(HOPPER, Blocks.STONE);
        for (Direction face : Direction.values()) {
            BlockPos placed = HOPPER.relative(face);
            ServerPlayer player = TestUtils.player(helper, GameType.SURVIVAL, ItemStack.EMPTY);
            player.snapTo(player.getX(), player.getY() + 20, player.getZ()); // does not block the position
            BlockState[] states = new BlockState[2];
            for (int i = 0; i < 2; i++) {
                Block block = i == 0 ? TestUtils.hopperBlock() : Blocks.HOPPER;
                ItemStack stack = new ItemStack(block);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack); // placeAt uses the held item
                helper.placeAt(player, stack, HOPPER, face);
                states[i] = helper.getBlockState(placed);
                helper.assertTrue(states[i].is(block), block + " was not placed at " + face);
                helper.assertTrue(stack.isEmpty(), "the item was not used up");
                helper.setBlock(placed, Blocks.AIR);
            }
            helper.assertValueEqual(states[0].getValue(HopperBlock.FACING), states[1].getValue(HopperBlock.FACING), "direction of a hopper placed at " + face);
            Direction expected = face.getAxis() == Direction.Axis.Y ? Direction.DOWN : face.getOpposite();
            helper.assertValueEqual(states[0].getValue(HopperBlock.FACING), expected, "direction of a hopper placed at " + face);
        }
        helper.succeed();
    }

    /** Regression 1.16: a broken hopper drops itself (with and without axe) and everything inside. In creative only the content. */
    public static void dropsItselfAndItsContent(GameTestHelper helper) {
        for (ItemStack tool : List.of(ItemStack.EMPTY, new ItemStack(Items.IRON_AXE))) {
            WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
            hopper.setItem(0, new ItemStack(Items.APPLE, 12));
            ServerPlayer player = TestUtils.player(helper, GameType.SURVIVAL, tool.copy());
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(HOPPER)), "the hopper cannot be broken");
            helper.assertBlockPresent(Blocks.AIR, HOPPER);
            helper.assertValueEqual(TestUtils.countDropped(helper, TestUtils.hopperItem()), 1, "dropped hoppers with tool " + tool);
            helper.assertValueEqual(TestUtils.countDropped(helper, Items.APPLE), 12, "dropped content with tool " + tool);
            helper.killAllEntitiesOfClass(ItemEntity.class);
        }
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        hopper.setItem(0, new ItemStack(Items.APPLE, 12));
        TestUtils.player(helper, GameType.CREATIVE, ItemStack.EMPTY).gameMode.destroyBlock(helper.absolutePos(HOPPER));
        helper.assertValueEqual(TestUtils.countDropped(helper, Items.APPLE), 12, "dropped content in creative mode");
        helper.killAllEntitiesOfClass(ItemEntity.class);
        helper.succeed();
    }

    /** The name of a renamed hopper is kept when it is placed and broken again, like the vanilla hopper. */
    public static void dropsWithCustomName(GameTestHelper helper) {
        Component name = Component.literal("My Hopper");
        ItemStack stack = new ItemStack(TestUtils.hopperItem());
        stack.set(DataComponents.CUSTOM_NAME, name);
        helper.placeAt(TestUtils.player(helper, GameType.SURVIVAL, stack), stack, HOPPER.below(2), Direction.UP);
        BlockPos pos = HOPPER.below();
        WoodenHopperBlockEntity hopper = helper.getBlockEntity(pos, WoodenHopperBlockEntity.class);
        helper.assertValueEqual(hopper.getDisplayName(), name, "name of the placed hopper");
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(pos), helper.getLevel(), helper.absolutePos(pos), hopper);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(TestUtils.hopperItem()), "drops: " + drops);
        KnownIssues.run(helper, "KI-1: broken hoppers lose their custom name", Platforms.ALL, () ->
                helper.assertTrue(name.equals(drops.getFirst().get(DataComponents.CUSTOM_NAME)), "the dropped hopper is named " + drops.getFirst().getHoverName().getString()));
    }

    /**
     * The drop of a hopper that is destroyed by an explosion can be destroyed, too (condition survives_explosion), like
     * the vanilla hopper. With an explosion radius of 1000000 it practically never survives.
     */
    public static void dropCanBeDestroyedByExplosions(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        helper.assertValueEqual(explosionDrops(helper, Blocks.HOPPER.defaultBlockState(), null), 0, "test setup broken: drops of an exploded vanilla hopper");
        KnownIssues.run(helper, "KI-2: hoppers always survive explosions as item", Platforms.ALL, () ->
                helper.assertValueEqual(explosionDrops(helper, TestUtils.hopperState(Direction.DOWN), hopper), 0, "drops of an exploded hopper"));
    }

    private static int explosionDrops(GameTestHelper helper, BlockState state, WoodenHopperBlockEntity blockEntity) {
        var params = new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(HOPPER)))
                .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                .withOptionalParameter(LootContextParams.BLOCK_ENTITY, blockEntity)
                .withParameter(LootContextParams.EXPLOSION_RADIUS, 1000000F);
        return state.getDrops(params).size();
    }

    /** The comparator signal follows the fill level like for every container. */
    public static void comparatorSignal(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        BlockState state = helper.getBlockState(HOPPER);
        helper.assertTrue(state.hasAnalogOutputSignal(), "no comparator signal");
        record Case(ItemStack content, int signal) {}
        for (Case c : List.of(new Case(ItemStack.EMPTY, 0), new Case(new ItemStack(Items.APPLE, 1), 1), new Case(new ItemStack(Items.APPLE, 32), 8),
                new Case(new ItemStack(Items.APPLE, 64), 15), new Case(new ItemStack(Items.IRON_SWORD), 15), new Case(new ItemStack(Items.ENDER_PEARL, 8), 8))) {
            TestUtils.fill(hopper, c.content());
            helper.assertValueEqual(state.getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(HOPPER), Direction.NORTH), c.signal(), "comparator signal with " + c.content());
        }
        helper.succeed();
    }

    /** Position used for the pickup area and other mods (interface Hopper): the center of the block. */
    public static void hopperPosition(GameTestHelper helper) {
        WoodenHopperBlockEntity hopper = TestUtils.placeHopper(helper);
        Vec3 center = Vec3.atCenterOf(helper.absolutePos(HOPPER));
        helper.assertValueEqual(new Vec3(hopper.getLevelX(), hopper.getLevelY(), hopper.getLevelZ()), center, "position");
        helper.assertTrue(hopper.isGridAligned(), "not grid aligned");
        helper.succeed();
    }

}
