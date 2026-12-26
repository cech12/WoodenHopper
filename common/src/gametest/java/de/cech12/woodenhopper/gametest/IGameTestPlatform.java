package de.cech12.woodenhopper.gametest;

import de.cech12.woodenhopper.Constants;
import de.cech12.woodenhopper.inventory.WoodenHopperContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;
import java.util.function.BiFunction;

/**
 * Loader specific operations that the game tests need, but that cannot be done with vanilla code alone.
 * Each loader provides an implementation in its gametest source set (see META-INF/services).
 */
public interface IGameTestPlatform {

    /**
     * Changes all config values of the mod at runtime, as if a server admin changed the config file.
     * Loaders with a validating config system (Forge, NeoForge) must apply their range correction here.
     *
     * @param values raw config values
     * @return previous stored config values, to restore them exactly
     */
    ConfigValues setConfig(ConfigValues values);

    /**
     * Reads the defaults of all options from the config definition of the loader (Forge/NeoForge: the config spec,
     * Fabric: the initial values of the config class), not from the current config values.
     *
     * @return default values of the config definition
     */
    ConfigValues defaultConfig();

    /**
     * Reads the values of the config service while no config is loaded (e.g. in the main menu or during startup).
     *
     * @return values of the config service without a loaded config, empty if the config of the loader is always loaded
     */
    Optional<ConfigValues> configWhileNotLoaded();

    /**
     * Inserts items into a block through the item API of the loader (Fabric: Transfer API storage, Forge: item
     * handler capability, NeoForge: resource handler capability), like pipes of other mods do.
     *
     * @param level level
     * @param pos absolute position of the block
     * @param side side of the block that is accessed
     * @param stack items to insert (not changed)
     * @param simulate true to only simulate the insertion (transaction APIs: the transaction is aborted)
     * @return items that were not inserted
     */
    ItemStack insertItems(ServerLevel level, BlockPos pos, Direction side, ItemStack stack, boolean simulate);

    /**
     * Extracts items of any kind from a block through the item API of the loader.
     *
     * @param level level
     * @param pos absolute position of the block
     * @param side side of the block that is accessed
     * @param amount maximum number of items
     * @param simulate true to only simulate the extraction (transaction APIs: the transaction is aborted)
     * @return extracted items
     */
    ItemStack extractItems(ServerLevel level, BlockPos pos, Direction side, int amount, boolean simulate);

    /**
     * Creates the menu with the registered menu type, like the client does when the server opens it.
     *
     * @param containerId menu id
     * @param inventory inventory of the player
     * @return client side menu
     */
    default WoodenHopperContainer createClientMenu(int containerId, Inventory inventory) {
        return Constants.WOODEN_HOPPER_MENU_TYPE.get().create(containerId, inventory);
    }

    /**
     * Creates a block entity type for a test container. The vanilla constructor is private before Minecraft 26.2.
     *
     * @param factory constructor of the block entity
     * @param block block of the block entity
     * @return block entity type
     */
    <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block block);

}
