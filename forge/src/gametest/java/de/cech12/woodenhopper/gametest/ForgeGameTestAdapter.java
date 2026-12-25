package de.cech12.woodenhopper.gametest;

import com.electronwill.nightconfig.core.CommentedConfig;
import de.cech12.woodenhopper.platform.ForgeConfigHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.RegisterEvent;

import java.lang.reflect.Field;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Thin Forge adapter for the common game tests. Only part of the gametest source set, which is loaded as separate
 * test mod (ForgeGradle does not merge it into the main mod).
 */
@Mod(ForgeGameTestAdapter.MOD_ID)
public final class ForgeGameTestAdapter implements IGameTestPlatform {

    /** mod id of the test mod */
    public static final String MOD_ID = "woodenhopper_gametest";

    /** Only used by the ServiceLoader. */
    public ForgeGameTestAdapter() {}

    /**
     * Constructor of the test mod.
     * @param context mod loading context
     */
    public ForgeGameTestAdapter(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(ForgeGameTestAdapter::register);
    }

    private static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> TestContainers.registerBlocks(helper::register));
        event.register(Registries.BLOCK_ENTITY_TYPE, helper -> TestContainers.registerBlockEntityTypes(helper::register));
        event.register(Registries.TEST_FUNCTION, helper -> WoodenHopperGameTests.registerTestFunctions(helper::register));
        event.register(Registries.TEST_ENVIRONMENT_DEFINITION_TYPE, helper -> WoodenHopperGameTests.registerEnvironmentTypes(helper::register));
    }

    @Override
    public ConfigValues setConfig(ConfigValues values) {
        ForgeConfigSpec.IntValue cooldown = cooldown();
        ConfigValues previous = new ConfigValues(cooldown.get(), ForgeConfigHelper.PULL_ITEMS_FROM_WORLD_ENABLED.get(), ForgeConfigHelper.PULL_ITEMS_FROM_INVENTORIES_ENABLED.get());
        // like loading a config file: Forge corrects values outside the range (the mod itself does not clamp here).
        // set() also saves the config file of the test run (runs/gametest), because the spec uses autosave.
        ForgeConfigSpec.ValueSpec cooldownSpec = spec().getSpec().get(cooldown.getPath());
        cooldown.set((Integer) cooldownSpec.correct(values.cooldown()));
        ForgeConfigHelper.PULL_ITEMS_FROM_WORLD_ENABLED.set(values.pullItemsFromWorld());
        ForgeConfigHelper.PULL_ITEMS_FROM_INVENTORIES_ENABLED.set(values.pullItemsFromInventories());
        return previous;
    }

    @Override
    public ConfigValues defaultConfig() {
        return new ConfigValues(cooldown().getDefault(), ForgeConfigHelper.PULL_ITEMS_FROM_WORLD_ENABLED.getDefault(), ForgeConfigHelper.PULL_ITEMS_FROM_INVENTORIES_ENABLED.getDefault());
    }

    @Override
    public Optional<ConfigValues> configWhileNotLoaded() {
        ForgeConfigSpec spec = spec();
        CommentedConfig loaded = (CommentedConfig) field(ForgeConfigSpec.class, "childConfig", spec);
        spec.setConfig(null);
        try {
            return Optional.of(ConfigValues.current());
        } finally {
            spec.setConfig(loaded);
        }
    }

    private static IItemHandler itemHandler(ServerLevel level, BlockPos pos, Direction side) {
        BlockEntity blockEntity = Objects.requireNonNull(level.getBlockEntity(pos), "no block entity at " + pos);
        return blockEntity.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElseThrow(() -> new IllegalStateException("no item handler at " + pos));
    }

    @Override
    public ItemStack insertItems(ServerLevel level, BlockPos pos, Direction side, ItemStack stack, boolean simulate) {
        return ItemHandlerHelper.insertItem(itemHandler(level, pos, side), stack.copy(), simulate);
    }

    @Override
    public ItemStack extractItems(ServerLevel level, BlockPos pos, Direction side, int amount, boolean simulate) {
        IItemHandler handler = itemHandler(level, pos, side);
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack extracted = handler.extractItem(slot, amount, simulate);
            if (!extracted.isEmpty()) {
                return extracted;
            }
        }
        return ItemStack.EMPTY;
    }

    private static ForgeConfigSpec spec() {
        return (ForgeConfigSpec) field(ForgeConfigHelper.class, "SERVER_CONFIG", null);
    }

    private static ForgeConfigSpec.IntValue cooldown() {
        return (ForgeConfigSpec.IntValue) field(ForgeConfigHelper.class, "COOLDOWN", null);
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
