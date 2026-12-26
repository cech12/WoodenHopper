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
 * <p>
 * In Minecraft 1.21.11 setup returns nothing, so the previous config is kept in this instance (one instance per
 * test_environment json, its batches never run at the same time).
 */
public final class HopperConfigEnvironment implements TestEnvironmentDefinition {

    /** codec of this environment type */
    public static final MapCodec<HopperConfigEnvironment> CODEC = RecordCodecBuilder.<ConfigValues>mapCodec(
            i -> i.group(
                    Codec.INT.fieldOf("cooldown").forGetter(ConfigValues::cooldown),
                    Codec.BOOL.fieldOf("pull_items_from_world").forGetter(ConfigValues::pullItemsFromWorld),
                    Codec.BOOL.fieldOf("pull_items_from_inventories").forGetter(ConfigValues::pullItemsFromInventories)
            ).apply(i, ConfigValues::new)
    ).xmap(HopperConfigEnvironment::new, HopperConfigEnvironment::values);

    private final ConfigValues values;
    private ConfigValues previous;

    /**
     * @param values raw config values that are set during the batch
     */
    public HopperConfigEnvironment(ConfigValues values) {
        this.values = values;
    }

    /** @return raw config values that are set during the batch */
    public ConfigValues values() {
        return this.values;
    }

    @Override
    public void setup(ServerLevel level) {
        this.previous = GameTestPlatform.INSTANCE.setConfig(this.values);
    }

    @Override
    public void teardown(ServerLevel level) {
        if (this.previous != null) {
            GameTestPlatform.INSTANCE.setConfig(this.previous);
            this.previous = null;
        }
    }

    @Override
    public MapCodec<HopperConfigEnvironment> codec() {
        return CODEC;
    }

}
