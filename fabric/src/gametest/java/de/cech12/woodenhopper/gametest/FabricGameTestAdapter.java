package de.cech12.woodenhopper.gametest;

import de.cech12.woodenhopper.Constants;
import de.cech12.woodenhopper.FabricWoodenHopperMod;
import de.cech12.woodenhopper.inventory.WoodenHopperContainer;
import de.cech12.woodenhopper.platform.FabricConfigHelper;
import me.shedaniel.autoconfig.AutoConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * Thin Fabric adapter for the common game tests. Only part of the gametest source set (separate test mod).
 */
public final class FabricGameTestAdapter implements ModInitializer, IGameTestPlatform {

    @Override
    public void onInitialize() {
        TestContainers.registerBlocks((id, block) -> Registry.register(BuiltInRegistries.BLOCK, id, block));
        TestContainers.registerBlockEntityTypes((id, type) -> Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, type));
        WoodenHopperGameTests.registerTestFunctions((id, test) -> Registry.register(BuiltInRegistries.TEST_FUNCTION, id, test));
        WoodenHopperGameTests.registerEnvironmentTypes((id, codec) -> Registry.register(BuiltInRegistries.TEST_ENVIRONMENT_DEFINITION_TYPE, id, codec));
    }

    private static ConfigValues values(FabricConfigHelper config) {
        return new ConfigValues(config.COOLDOWN, config.PULL_ITEMS_FROM_WORLD_ENABLED, config.PULL_ITEMS_FROM_INVENTORIES_ENABLED);
    }

    @Override
    public ConfigValues setConfig(ConfigValues values) {
        FabricConfigHelper config = AutoConfig.getConfigHolder(FabricConfigHelper.class).getConfig();
        ConfigValues previous = values(config);
        config.COOLDOWN = values.cooldown();
        config.PULL_ITEMS_FROM_WORLD_ENABLED = values.pullItemsFromWorld();
        config.PULL_ITEMS_FROM_INVENTORIES_ENABLED = values.pullItemsFromInventories();
        return previous;
    }

    @Override
    public ConfigValues defaultConfig() {
        return values(new FabricConfigHelper());
    }

    @Override
    public Optional<ConfigValues> configWhileNotLoaded() {
        return Optional.empty(); // the config is loaded by the mod initializer and never unloaded
    }

    private static Storage<ItemVariant> storage(ServerLevel level, BlockPos pos, Direction side) {
        return Objects.requireNonNull(ItemStorage.SIDED.find(level, pos, side), "no item storage at " + pos);
    }

    @Override
    public ItemStack insertItems(ServerLevel level, BlockPos pos, Direction side, ItemStack stack, boolean simulate) {
        try (Transaction transaction = Transaction.openOuter()) {
            long inserted = storage(level, pos, side).insert(ItemVariant.of(stack), stack.getCount(), transaction);
            if (!simulate) {
                transaction.commit();
            }
            return stack.copyWithCount(stack.getCount() - (int) inserted);
        }
    }

    @Override
    public ItemStack extractItems(ServerLevel level, BlockPos pos, Direction side, int amount, boolean simulate) {
        try (Transaction transaction = Transaction.openOuter()) {
            for (StorageView<ItemVariant> view : storage(level, pos, side).nonEmptyViews()) {
                ItemVariant variant = view.getResource();
                long extracted = view.extract(variant, amount, transaction);
                if (extracted > 0) {
                    if (!simulate) {
                        transaction.commit();
                    }
                    return variant.toStack((int) extracted);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    @SuppressWarnings("unchecked")
    public WoodenHopperContainer createClientMenu(int containerId, Inventory inventory) {
        MenuType<WoodenHopperContainer> type = Constants.WOODEN_HOPPER_MENU_TYPE.get();
        // the menu type of Fabric needs the opening data that the server sends
        return ((ExtendedScreenHandlerType<WoodenHopperContainer, FabricWoodenHopperMod.HopperData>) type)
                .create(containerId, inventory, new FabricWoodenHopperMod.HopperData(false));
    }

    @Override
    public <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block block) {
        return FabricBlockEntityTypeBuilder.create(factory::apply, block).build();
    }

}
