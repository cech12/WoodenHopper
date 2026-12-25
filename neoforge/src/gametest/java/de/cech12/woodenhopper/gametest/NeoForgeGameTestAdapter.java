package de.cech12.woodenhopper.gametest;

import de.cech12.woodenhopper.Constants;
import de.cech12.woodenhopper.platform.NeoForgeConfigHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.lang.reflect.Field;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Thin NeoForge adapter for the common game tests. Only part of the gametest source set.
 */
@EventBusSubscriber(modid = Constants.MOD_ID)
public final class NeoForgeGameTestAdapter implements IGameTestPlatform {

    /**
     * Registers the test containers and all test functions.
     * @param event register event
     */
    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> TestContainers.registerBlocks(helper::register));
        event.register(Registries.BLOCK_ENTITY_TYPE, helper -> TestContainers.registerBlockEntityTypes(helper::register));
        event.register(Registries.TEST_FUNCTION, helper -> WoodenHopperGameTests.registerTestFunctions(helper::register));
        event.register(Registries.TEST_ENVIRONMENT_DEFINITION_TYPE, helper -> WoodenHopperGameTests.registerEnvironmentTypes(helper::register));
    }

    @Override
    public ConfigValues setConfig(ConfigValues values) {
        ModConfigSpec.IntValue cooldown = cooldown();
        ConfigValues previous = new ConfigValues(cooldown.get(), NeoForgeConfigHelper.PULL_ITEMS_FROM_WORLD_ENABLED.get(), NeoForgeConfigHelper.PULL_ITEMS_FROM_INVENTORIES_ENABLED.get());
        // like loading a config file: NeoForge corrects values outside the range (the mod itself does not clamp here)
        cooldown.set((Integer) cooldown.getSpec().correct(values.cooldown()));
        NeoForgeConfigHelper.PULL_ITEMS_FROM_WORLD_ENABLED.set(values.pullItemsFromWorld());
        NeoForgeConfigHelper.PULL_ITEMS_FROM_INVENTORIES_ENABLED.set(values.pullItemsFromInventories());
        return previous;
    }

    @Override
    public ConfigValues defaultConfig() {
        return new ConfigValues(cooldown().getDefault(), NeoForgeConfigHelper.PULL_ITEMS_FROM_WORLD_ENABLED.getDefault(), NeoForgeConfigHelper.PULL_ITEMS_FROM_INVENTORIES_ENABLED.getDefault());
    }

    @Override
    public Optional<ConfigValues> configWhileNotLoaded() {
        ModConfigSpec spec = (ModConfigSpec) field(NeoForgeConfigHelper.class, "SERVER_CONFIG", null);
        IConfigSpec.ILoadedConfig loaded = (IConfigSpec.ILoadedConfig) field(ModConfigSpec.class, "loadedConfig", spec);
        spec.acceptConfig(null);
        try {
            return Optional.of(ConfigValues.current());
        } finally {
            spec.acceptConfig(loaded);
        }
    }

    private static ResourceHandler<ItemResource> itemHandler(ServerLevel level, BlockPos pos, Direction side) {
        return Objects.requireNonNull(level.getCapability(Capabilities.Item.BLOCK, pos, side), "no item handler at " + pos);
    }

    @Override
    public ItemStack insertItems(ServerLevel level, BlockPos pos, Direction side, ItemStack stack, boolean simulate) {
        try (Transaction transaction = Transaction.openRoot()) {
            int inserted = itemHandler(level, pos, side).insert(ItemResource.of(stack), stack.getCount(), transaction);
            if (!simulate) {
                transaction.commit();
            }
            return stack.copyWithCount(stack.getCount() - inserted);
        }
    }

    @Override
    public ItemStack extractItems(ServerLevel level, BlockPos pos, Direction side, int amount, boolean simulate) {
        ResourceHandler<ItemResource> handler = itemHandler(level, pos, side);
        try (Transaction transaction = Transaction.openRoot()) {
            for (int slot = 0; slot < handler.size(); slot++) {
                ItemResource resource = handler.getResource(slot);
                int extracted = resource.isEmpty() ? 0 : handler.extract(slot, resource, amount, transaction);
                if (extracted > 0) {
                    if (!simulate) {
                        transaction.commit();
                    }
                    return resource.toStack(extracted);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static ModConfigSpec.IntValue cooldown() {
        return (ModConfigSpec.IntValue) field(NeoForgeConfigHelper.class, "COOLDOWN", null);
    }

    private static Object field(Class<?> owner, String name, Object instance) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(instance);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot access the config", e);
        }
    }

    @Override
    public <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block block) {
        return new BlockEntityType<>(factory::apply, Set.of(block));
    }

}
