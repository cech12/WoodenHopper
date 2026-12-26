package de.cech12.woodenhopper.gametest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.server.level.ServerLevel;

/**
 * Test environment that sets all config options for the tests of a batch and restores them afterward.
 * Tests are grouped into batches by environment and batches run one after another, so tests with different
 * config values never run at the same time.
 * <p>
 * Usage in a test_environment json: {@code {"type": "woodenhopper:config", "cooldown": 16,
 * "pull_items_from_world": true, "pull_items_from_inventories": true}}
 *
 * @param values raw config values that are set during the batch
 */
public record HopperConfigEnvironment(ConfigValues values) implements TestEnvironmentDefinition<ConfigValues> {

    /** codec of this environment type */
    public static final MapCodec<HopperConfigEnvironment> CODEC = RecordCodecBuilder.<ConfigValues>mapCodec(
            i -> i.group(
                    Codec.INT.fieldOf("cooldown").forGetter(ConfigValues::cooldown),
                    Codec.BOOL.fieldOf("pull_items_from_world").forGetter(ConfigValues::pullItemsFromWorld),
                    Codec.BOOL.fieldOf("pull_items_from_inventories").forGetter(ConfigValues::pullItemsFromInventories)
            ).apply(i, ConfigValues::new)
    ).xmap(HopperConfigEnvironment::new, HopperConfigEnvironment::values);

    @Override
    public ConfigValues setup(ServerLevel level) {
        return GameTestPlatform.INSTANCE.setConfig(this.values);
    }

    @Override
    public void teardown(ServerLevel level, ConfigValues previous) {
        GameTestPlatform.INSTANCE.setConfig(previous);
    }

    @Override
    public MapCodec<HopperConfigEnvironment> codec() {
        return CODEC;
    }

}
