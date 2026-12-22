package de.cech12.woodenhopper.gametest;

import com.mojang.authlib.GameProfile;
import de.cech12.woodenhopper.Constants;
import de.cech12.woodenhopper.blockentity.WoodenHopperBlockEntity;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.OptionalInt;
import java.util.UUID;

/**
 * Small helpers shared by all game tests. Only uses vanilla API, so it works on every loader.
 */
public final class TestUtils {

    /** Id of the hopper block, its item and its block entity type. */
    public static final String HOPPER = Constants.BLOCK_ITEM_NAME;
    /** English name of the hopper. */
    public static final String HOPPER_NAME = "Wooden Hopper";
    /** Number of slots of the hopper. */
    public static final int SLOTS = 1;
    /** Documented default cooldown (README, config description and config tooltip), also set by the environment "default". */
    public static final int DEFAULT_COOLDOWN = 16;
    /** Position of the tested hopper: middle of the "woodenhopper:platform" structure with one free block below and above. */
    public static final BlockPos HOPPER_POS = new BlockPos(2, 2, 2);

    private TestUtils() {}

    /** @return the registered hopper block */
    public static Block hopperBlock() {
        return BuiltInRegistries.BLOCK.getValue(Constants.id(HOPPER));
    }

    /** @return the registered hopper item */
    public static Item hopperItem() {
        return BuiltInRegistries.ITEM.getValue(Constants.id(HOPPER));
    }

    /** @return block state of a hopper with the given (absolute) facing */
    public static BlockState hopperState(Direction facing) {
        return hopperBlock().defaultBlockState().setValue(HopperBlock.FACING, facing);
    }

    /** Places a hopper that faces down at {@link #HOPPER_POS}. */
    public static WoodenHopperBlockEntity placeHopper(GameTestHelper helper) {
        return placeHopper(helper, HOPPER_POS, Direction.DOWN);
    }

    /** Places a hopper with the given facing. */
    public static WoodenHopperBlockEntity placeHopper(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, hopperState(facing));
        return helper.getBlockEntity(pos, WoodenHopperBlockEntity.class);
    }

    /** Places a block and returns its block entity as container. */
    public static Container placeContainer(GameTestHelper helper, BlockPos pos, Block block) {
        return placeContainer(helper, pos, block.defaultBlockState());
    }

    /** Places a block and returns its block entity as container. */
    public static Container placeContainer(GameTestHelper helper, BlockPos pos, BlockState state) {
        helper.setBlock(pos, state);
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof Container, "test setup broken: " + state + " is no container");
        return (Container) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    /**
     * Runs one hopper operation right now: like the block entity tick of a hopper whose cooldown just ended. So tests
     * can check one operation without waiting and without interference of other ticks.
     */
    public static void operate(WoodenHopperBlockEntity hopper) {
        hopper.setTransferCooldown(0);
        WoodenHopperBlockEntity.tick(hopper.getLevel(), hopper);
    }

    /** @return current transfer cooldown of the hopper (read from its saved data) */
    public static int cooldown(WoodenHopperBlockEntity hopper) {
        return hopper.saveCustomOnly(hopper.getLevel().registryAccess()).getIntOr("TransferCooldown", Integer.MIN_VALUE);
    }

    /** Puts a copy of the stack into every slot of the container. */
    public static void fill(Container container, ItemStack stack) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            container.setItem(slot, stack.copy());
        }
    }

    /** Empties the container at the given position and removes the block without drops. */
    public static void clear(GameTestHelper helper, BlockPos pos) {
        if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof Container container) {
            fill(container, ItemStack.EMPTY);
        }
        helper.setBlock(pos, Blocks.AIR);
    }

    /** @return number of items of the given kind in the container */
    public static int count(Container container, Item item) {
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** Asserts the number of items of the given kind in the container. */
    public static void assertCount(GameTestHelper helper, Container container, Item item, int expected, String containerName) {
        helper.assertValueEqual(count(container, item), expected, "number of " + item + " in " + containerName);
    }

    /** Spawns a resting item entity directly above the given block. */
    public static ItemEntity spawnItemAbove(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        Vec3 position = helper.absoluteVec(Vec3.atBottomCenterOf(pos.above()));
        ItemEntity entity = new ItemEntity(helper.getLevel(), position.x, position.y, position.z, stack, 0, 0, 0);
        helper.getLevel().addFreshEntity(entity);
        return entity;
    }

    /** @return number of dropped items of the given kind in the test area */
    public static int countDropped(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).stream()
                .filter(ItemEntity::isAlive).map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /**
     * Creates a server player (not added to the level) with a network connection that discards all packets, so menus
     * can be opened like in a real game. It holds the given stack in its main hand and stands next to the hopper.
     */
    public static TestPlayer player(GameTestHelper helper, GameType gameType, ItemStack mainHand) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "test-mock-player");
        TestPlayer player = new TestPlayer(helper, profile, gameType);
        gameType.updatePlayerAbilities(player.getAbilities());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        new ServerGamePacketListenerImpl(helper.getLevel().getServer(), connection, player, CommonListenerCookie.createInitial(profile, false));
        Vec3 pos = helper.absoluteVec(Vec3.atBottomCenterOf(HOPPER_POS.below().north()));
        player.snapTo(pos.x, pos.y, pos.z, 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, mainHand);
        return player;
    }

    /** Player with a fixed game mode that remembers the title of the last opened menu (sent to the client only). */
    public static final class TestPlayer extends ServerPlayer {

        private final GameType gameType;
        private Component menuTitle;

        private TestPlayer(GameTestHelper helper, GameProfile profile, GameType gameType) {
            super(helper.getLevel().getServer(), helper.getLevel(), profile, ClientInformation.createDefault());
            this.gameType = gameType;
        }

        @Override
        public GameType gameMode() {
            return this.gameType;
        }

        @Override
        public boolean isClientAuthoritative() {
            return false;
        }

        @Override
        public OptionalInt openMenu(MenuProvider provider) {
            this.menuTitle = provider == null ? null : provider.getDisplayName();
            return super.openMenu(provider);
        }

        /** @return title of the last opened menu, null if none was opened */
        public Component menuTitle() {
            return this.menuTitle;
        }
    }

    /**
     * Runs code under test and turns an exception into a failed assertion (with the exception in the message), so that
     * a crash caused by a bug of the mod is reported as failed test and can be marked with {@link KnownIssues}.
     */
    public static void noException(GameTestHelper helper, String action, Runnable code) {
        try {
            code.run();
        } catch (RuntimeException e) {
            helper.fail(action + " throws " + e);
        }
    }

}
