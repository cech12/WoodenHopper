package de.cech12.woodenhopper.gametest;

import de.cech12.woodenhopper.platform.Services;

/**
 * Raw values of all config options of the mod.
 *
 * @param cooldown time (ticks) between two hopper operations
 * @param pullItemsFromWorld whether the hopper picks up item entities
 * @param pullItemsFromInventories whether the hopper pulls items from inventories above it
 */
public record ConfigValues(int cooldown, boolean pullItemsFromWorld, boolean pullItemsFromInventories) {

    /** @return the values that the config service of the mod returns right now */
    public static ConfigValues current() {
        return new ConfigValues(Services.CONFIG.getCooldown(), Services.CONFIG.isPullItemsFromWorldEnabled(), Services.CONFIG.isPullItemsFromInventoriesEnabled());
    }

}
