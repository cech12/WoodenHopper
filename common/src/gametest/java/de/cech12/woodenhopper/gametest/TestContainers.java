package de.cech12.woodenhopper.gametest;

import de.cech12.woodenhopper.Constants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.function.BiConsumer;

/**
 * Containers of "other mods" that only implement the vanilla container interfaces and do not support the item API of
 * the loader. Vanilla has no such containers on every loader. The loader adapters register the blocks (while the
 * registries are open). They are only part of the test mod.
 */
public final class TestContainers {

    /** id of a block (and its block entity type) with a plain vanilla {@link Container} */
    public static final Identifier CONTAINER = Constants.id("gametest_container");
    /** id of a block (and its block entity type) with a sided vanilla {@link WorldlyContainer} */
    public static final Identifier WORLDLY_CONTAINER = Constants.id("gametest_worldly_container");
    /** Number of slots of all test containers. */
    public static final int SIZE = 2;
    /** The only slot of worldly test containers that accepts items (from every side except the bottom). */
    public static final int INPUT_SLOT = 0;
    /** The only slot of worldly test containers that gives items (only to the bottom). */
    public static final int OUTPUT_SLOT = 1;

    private TestContainers() {}

    /** Registers the blocks. Must be called while the block registry is writable. */
    public static void registerBlocks(BiConsumer<Identifier, Block> registrar) {
        registrar.accept(CONTAINER, new ContainerBlock(properties(CONTAINER)));
        registrar.accept(WORLDLY_CONTAINER, new WorldlyContainerBlock(properties(WORLDLY_CONTAINER)));
    }

    /** Registers the block entity types. Must be called after the blocks, while the registry is writable. */
    public static void registerBlockEntityTypes(BiConsumer<Identifier, BlockEntityType<?>> registrar) {
        registrar.accept(CONTAINER, GameTestPlatform.INSTANCE.createBlockEntityType(ContainerBlockEntity::new, block(CONTAINER)));
        registrar.accept(WORLDLY_CONTAINER, GameTestPlatform.INSTANCE.createBlockEntityType(WorldlyContainerBlockEntity::new, block(WORLDLY_CONTAINER)));
    }

    /** @return the registered test block with the given id */
    public static Block block(Identifier id) {
        return BuiltInRegistries.BLOCK.getValue(id);
    }

    private static BlockBehaviour.Properties properties(Identifier id) {
        return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id));
    }

    /** Vanilla container that stores its items in a {@link SimpleContainer}. */
    public interface DelegatingContainer extends Container {

        /** @return the container that stores the items */
        SimpleContainer items();

        @Override
        default int getContainerSize() {
            return this.items().getContainerSize();
        }

        @Override
        default boolean isEmpty() {
            return this.items().isEmpty();
        }

        @Override
        default ItemStack getItem(int slot) {
            return this.items().getItem(slot);
        }

        @Override
        default ItemStack removeItem(int slot, int count) {
            return this.items().removeItem(slot, count);
        }

        @Override
        default ItemStack removeItemNoUpdate(int slot) {
            return this.items().removeItemNoUpdate(slot);
        }

        @Override
        default void setItem(int slot, ItemStack stack) {
            this.items().setItem(slot, stack);
        }

        @Override
        default boolean stillValid(Player player) {
            return true;
        }

        @Override
        default void clearContent() {
            this.items().clearContent();
        }
    }

    /** Sided container: the input slot can be filled from every side except the bottom, the output slot is emptied from the bottom. */
    public interface DelegatingWorldlyContainer extends DelegatingContainer, WorldlyContainer {

        @Override
        default int[] getSlotsForFace(Direction side) {
            return new int[] {side == Direction.DOWN ? OUTPUT_SLOT : INPUT_SLOT};
        }

        @Override
        default boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
            return slot == INPUT_SLOT && side != Direction.DOWN;
        }

        @Override
        default boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
            return slot == OUTPUT_SLOT && side == Direction.DOWN;
        }
    }

    /** Block with a {@link ContainerBlockEntity}. */
    public static final class ContainerBlock extends Block implements EntityBlock {

        /** @param properties block properties */
        public ContainerBlock(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new ContainerBlockEntity(pos, state);
        }
    }

    /** Block with a {@link WorldlyContainerBlockEntity}. */
    public static final class WorldlyContainerBlock extends Block implements EntityBlock {

        /** @param properties block properties */
        public WorldlyContainerBlock(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new WorldlyContainerBlockEntity(pos, state);
        }
    }

    /** Block entity with a plain container. */
    public static final class ContainerBlockEntity extends BlockEntity implements DelegatingContainer {
        private final SimpleContainer items = new SimpleContainer(SIZE);

        /** Block entity constructor. */
        public ContainerBlockEntity(BlockPos pos, BlockState state) {
            super(BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(CONTAINER), pos, state);
        }

        @Override
        public SimpleContainer items() {
            return this.items;
        }
    }

    /** Block entity with a sided container. */
    public static final class WorldlyContainerBlockEntity extends BlockEntity implements DelegatingWorldlyContainer {
        private final SimpleContainer items = new SimpleContainer(SIZE);

        /** Block entity constructor. */
        public WorldlyContainerBlockEntity(BlockPos pos, BlockState state) {
            super(BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(WORLDLY_CONTAINER), pos, state);
        }

        @Override
        public SimpleContainer items() {
            return this.items;
        }
    }

    /** Entity with a plain container (no {@code ContainerEntity} and without item API support, like entities of other mods). */
    public static final class ContainerMarker extends Marker implements DelegatingContainer {
        private final SimpleContainer items = new SimpleContainer(SIZE);

        /** @param level level of the entity */
        public ContainerMarker(Level level) {
            super(EntityType.MARKER, level);
        }

        @Override
        public SimpleContainer items() {
            return this.items;
        }

        @Override
        public void setChanged() {
            this.items.setChanged();
        }
    }

    /** Entity with a sided container. */
    public static final class WorldlyContainerMarker extends Marker implements DelegatingWorldlyContainer {
        private final SimpleContainer items = new SimpleContainer(SIZE);

        /** @param level level of the entity */
        public WorldlyContainerMarker(Level level) {
            super(EntityType.MARKER, level);
        }

        @Override
        public SimpleContainer items() {
            return this.items;
        }

        @Override
        public void setChanged() {
            this.items.setChanged();
        }
    }

}
