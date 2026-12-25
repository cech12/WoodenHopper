# Testing

Wooden Hopper has two automated test levels. Both run in CI for every loader (Fabric, Forge, NeoForge) on every pull
request and on pushes to version branches and release tags, and turn the build red on failure. Pushes to branches
with a `/` in their name (e.g. `feature/...`) do not start the CI themselves (the branch filter `*` does not match
`/`), only their pull request does. Pushes and pull requests that only change Markdown files (`**/*.md`) do not start
the CI.

| Level | What it checks | Where it runs |
|---|---|---|
| **GameTests** | Every feature of the mod (see table below) in a real game test server | Gradle (`runGameTestServer`), development environment |
| **Server start test** | The built release jar starts cleanly on a real dedicated server, with and without the optional integrations, with the build and the minimum versions of loader and dependencies (and weekly with the newest versions) | Docker image [itzg/minecraft-server](https://github.com/itzg/docker-minecraft-server) |

In CI (`.github/workflows/cicd-workflow.yml`) the game tests run in the build job right after `./gradlew build`, so
they reuse the Minecraft setup and the compiled classes of the build. The server start test runs after the build (it
needs the release jars), and publishing on a tag only starts when build, game tests and server start test succeeded.
Once a week (`.github/workflows/server-starttest-newest.yml`, also startable manually) the server start test runs with
the newest loader and dependency versions. It does not block releases, but shows when a new loader or dependency
release breaks the mod. GitHub runs scheduled workflows only on the default branch (`26.x`), so the older version
branches (`26.2`, `26.1`, `1.21`, ...) never get the weekly run; start it manually (`workflow_dispatch`) on such a
branch if needed. GitHub deactivates scheduled workflows of public repositories after 60 days without activity in the
repository, and mails about failed scheduled runs only go to the user who last changed the cron line. If the weekly
run is deactivated, enable it again in the Actions tab of the repository.

The CI depends on external services: the shared workflows and the server start script are used from `@main` of
[cech12/MinecraftModActions](https://github.com/cech12/MinecraftModActions), the server start test needs Docker Hub
(image `itzg/minecraft-server`) and the Modrinth API (to resolve the dependency versions). If one of them is not
available, the server start test fails and a release on a tag is not published until the run is repeated.

## Running the tests locally

GameTests (Java 25 toolchain is provisioned by Gradle):

```bash
./gradlew runGameTestServer              # all loaders
./gradlew :fabric:runGameTestServer      # one loader
./gradlew :forge:runGameTestServer
./gradlew :neoforge:runGameTestServer
```

The task fails if a test fails or if no test was found. A JUnit report is written to
`<loader>/build/gametest-report.xml`, logs are in `<loader>/runs/gametest/logs/`.

Server start test (needs bash, Docker, curl and Python 3.11+; on Windows use WSL or Git Bash with Docker Desktop). The script is
shared by all mods and lives in [cech12/MinecraftModActions](https://github.com/cech12/MinecraftModActions)
(`scripts/server-starttest.sh`):

```bash
./gradlew build
S=https://raw.githubusercontent.com/cech12/MinecraftModActions/main/scripts/server-starttest.sh
curl -fsSL $S | bash -s -- fabric                        # mod + required mods, build versions
curl -fsSL $S | bash -s -- fabric --with-integrations    # + optional integrations
curl -fsSL $S | bash -s -- fabric --versions minimum     # oldest allowed versions (also: newest)
curl -fsSL $S | bash -s -- forge
curl -fsSL $S | bash -s -- neoforge
```

The server runs with the Minecraft version of `gradle.properties`. `--versions` chooses the loader and dependency
versions, always within the version ranges of the mod metadata (lower and upper bounds): `build` (default) uses the
versions of `gradle.properties`, `minimum` the oldest versions the mod allows (skipped if they equal the build
versions), `newest` the newest versions. The dependencies are read from the metadata of the jar (`fabric.mod.json`,
`mods.toml`, `neoforge.mods.toml`): required dependencies are always installed, optional ones (on Fabric
`recommends`/`suggests`, e.g. ModMenu) only with `--with-integrations`. Mod ids with another name on Modrinth are mapped
centrally in `scripts/server-starttest-mods.txt` of MinecraftModActions. The test fails if the server does not log
"Done" within 10 minutes, stops again right after the start, writes a crash report, logs exceptions, mixin errors or
errors mentioning the mod id, or if the mod or one of its dependencies is not in the mod list of the loader. Known
harmless log lines can be excluded in `scripts/server-starttest.allowlist` (one regex per line, in addition to the
built-in ones of the script). Logs and a summary are written to `.server-starttest/<loader>-<versions>-<mode>/`.
`--with-integrations` is skipped (exit 0) for loaders without optional dependencies (currently Forge and NeoForge).
To reproduce a failure with another loader version, set `STARTTEST_LOADER_VERSION`.

## How the GameTests are organized

```
common/src/gametest/java/.../gametest/          test logic, only vanilla API (shared by all loaders)
  WoodenHopperGameTests                         central list of all test classes
  tests/*Tests                                  the tests, grouped by feature
  TestUtils                                     helpers and facts about the hopper (ids, slot count, default cooldown)
  TestContainers                                blocks and entities of "other mods" that only use vanilla containers
  HopperConfigEnvironment                       test environment that sets the config per batch
  KnownIssues                                   marks tests that are known to fail on some loaders ("deactivated")
common/src/gametest/resources/data/woodenhopper/
  test_instance/**.json                         one json per test (structure, environment, max ticks)
  test_environment/*.json                       config values used by the tests
  structure/platform.nbt                        5x4x5 test area with a stone floor
  loot_table/gametest/*.json                    loot table used by the persistence tests
<loader>/src/gametest/                          thin adapter: registers the test functions, changes the config,
                                                inserts and extracts items with the item API of the loader
```

Since Minecraft 1.21.5 test functions are a registry and test instances are data pack entries. The adapters only
register the functions; everything else is plain data. On Fabric and Forge the gametest source set is a separate test
mod (`woodenhopper_gametest`), on NeoForge it is part of the main mod. It is never part of the release jars.

Most tests do not wait for the cooldown: `TestUtils.operate(hopper)` runs exactly one hopper operation immediately.
The tests with "in real time" in their description use the normal block entity ticks.

### Writing a new test

1. Add a method `public static void myTest(GameTestHelper helper)` to the matching class in `tests/` and register it
   in its `register` method: `tests.add("group/my_test", Class::myTest);`. Call `helper.succeed()` (or use
   `helper.succeedWhen(...)` for tests that need ticks).
2. Add `common/src/gametest/resources/data/woodenhopper/test_instance/group/my_test.json` (copy an existing one).
   The meta test `meta/every_test_function_has_an_instance` fails if you forget it or if its `function` names another test.
3. Tests that need other config values use another `environment` (`test_environment/*.json`). Tests of one environment
   run together, different environments never run at the same time.
4. Run `./gradlew runGameTestServer` and make sure the test fails if the feature is broken.
5. Add the test to the feature table below.

Pitfalls: the test area is only 4 blocks high and closed by a barrier ceiling, `GameTestHelper#relativePos` returns
wrong positions for tests without rotation (vanilla bug), `placeAt` uses the item in the hand of the player, and
removing a filled container drops its items, which the hopper picks up (use `TestUtils.clear`).

If a test reveals a bug that cannot be fixed in the same change, wrap the assertion in
`KnownIssues.run(helper, "KI-<n>: <description>", Set.of(Platforms.FORGE), () -> ...)`, add it to "Known issues" and
open an issue. On the listed loaders the test passes (with a warning in the log) while the bug exists and fails as soon
as it is fixed, so the marker is not forgotten. Every failed assertion inside the lambda counts as "the bug is still
there", so only put the assertion of the bug itself into the lambda. Setup and plausibility checks belong before it.

## Features and tests

All test names are relative to `woodenhopper:`. Every test runs on Fabric, Forge and NeoForge. Tests marked with KI-n
are affected by a known issue (see below).

### Block and item

| Feature | Test(s) |
|---|---|
| Block, item, block entity and menu are registered with their ids, the hopper has one slot | `block/is_registered` |
| Wood like properties: hardness, sound, map color, mined fastest with an axe (regression 1.18), needs no tool | `block/has_wooden_properties` |
| Same outline and collision shape as the vanilla hopper in every direction | `block/has_the_shape_of_a_vanilla_hopper` |
| Placed like a vanilla hopper: points to the clicked block or down | `block/is_placed_like_a_vanilla_hopper` |
| Breaking drops the hopper and its content (regression 1.16), in creative mode only the content | `block/drops_itself_and_its_content` |
| A custom name is kept when the hopper is placed and broken again | `block/drops_with_custom_name` (KI-1) |
| The drop can be destroyed by explosions | `block/drop_can_be_destroyed_by_explosions` (KI-2) |
| Comparator signal follows the fill level | `block/comparator_signal` |
| Position of the hopper for the pickup area and other mods (`Hopper` interface) | `block/hopper_position` |
| Listed once in the creative tab "Redstone Blocks" | `item/is_in_redstone_tab` |
| Item components equal the vanilla hopper, except name, model and the empty default container | `item/has_the_components_of_a_vanilla_hopper` |

### Moving items between containers

| Feature | Test(s) |
|---|---|
| Pushes one item per operation in all five directions | `transfer/pushes_items_in_facing_direction` |
| Pulls one item per operation from the container above, from the first slot that is not empty | `transfer/pulls_items_from_container_above` |
| An occupied hopper only pulls matching items and fills up partial stacks (regression 1.19.3-1.3.3.0) | `transfer/pulls_only_matching_items_when_occupied`, `transfer/fills_up_partial_stack` |
| A full hopper pulls nothing | `transfer/does_not_pull_when_full` |
| Pushes and pulls in the same operation, no cooldown without work | `transfer/pushes_and_pulls_in_one_operation`, `transfer/does_nothing_without_work` |
| No items are lost if the destination is full or does not accept them | `transfer/keeps_items_when_destination_is_full`, `transfer/keeps_items_when_destination_does_not_accept_them` |
| Items that stack to 1 or 16 | `transfer/handles_items_with_small_stack_size` |
| Double chests (both halves), furnace (ingredient, fuel, result, empty bucket), composter (regression 1.16), shulker box, chiseled bookshelf (1.20.1-1.5.1.0), jukebox | `transfer/double_chest`, `transfer/furnace`, `transfer/composter`, `transfer/shulker_box`, `transfer/chiseled_bookshelf_and_jukebox` |
| Works together with vanilla hoppers above and below | `transfer/vanilla_hopper` |
| Block entities without inventory do not crash ([#24](https://github.com/cech12/WoodenHopper/issues/24)) | `transfer/ignores_block_entities_without_inventory` |
| Blocks of other mods that only implement the vanilla container interfaces (1.20.4-2.2.1.0) | `transfer/vanilla_container_blocks_of_other_mods`, `transfer/sided_vanilla_container_blocks_of_other_mods` |
| Minecarts with chest or hopper, chest boats and rafts (1.19-1.3.0.0) | `transfer/container_entities` |
| Entities of other mods that only implement the vanilla container interfaces (1.20.6-2.3.0.0) | `transfer/container_entities_of_other_mods`, `transfer/sided_container_entities_of_other_mods` (both KI-6) |
| Entities without inventory and dying entities are ignored | `transfer/ignores_other_entities` |
| A redstone signal stops the hopper | `transfer/redstone_signal_stops_hopper` |
| A hopper placed next to an active signal is stopped from the beginning | `transfer/hopper_placed_next_to_signal_is_stopped` (KI-9) |
| A hopper without level does nothing | `transfer/hopper_without_level_does_nothing` |
| Waits for the configured cooldown between two operations, also in real time | `transfer/waits_for_cooldown`, `transfer/moves_items_in_real_time` |
| Chained hoppers pass items on with constant speed and lose nothing (in real time) | `transfer/chained_hoppers_share_the_cooldown`, `transfer/hopper_chain_loses_no_items` |
| A running cooldown that is longer than the configured one is not shortened | `transfer/longer_cooldown_is_kept` (KI-10) |

### Picking up items from the world

| Feature | Test(s) |
|---|---|
| A whole stack above the hopper is picked up at once, or only the part that fits | `pickup/picks_up_whole_stack`, `pickup/picks_up_only_what_fits` |
| A comparator notices a partly picked up stack | `pickup/partly_picked_up_stack_updates_comparator` (KI-5) |
| Items without space stay in the world | `pickup/ignores_items_without_space` |
| Not through full blocks, except blocks of the tag `minecraft:does_not_block_hoppers` (beehives) | `pickup/not_through_full_blocks`, `pickup/through_blocks_that_do_not_block_hoppers` |
| A container above has priority | `pickup/not_with_container_above` |
| Items that fall into the bowl are picked up on touch, other entities and items outside are ignored | `pickup/items_falling_into_the_hopper`, `pickup/touching_entities` |
| A dropped item ends up in the hopper (in real time) | `pickup/dropped_items_in_real_time` |

### Item API of the loaders (pipes of other mods)

| Feature | Test(s) |
|---|---|
| Items can be inserted and extracted from every side | `item_api/inserts_and_extracts_from_every_side` |
| Simulations and aborted transactions change nothing | `item_api/simulation_changes_nothing` |
| Only matching items that fit are inserted | `item_api/insertion_is_limited_by_space` |
| Inserting into an empty hopper starts the cooldown on Forge and NeoForge. The Fabric Transfer API does not touch the cooldown (loader difference) | `item_api/insertion_into_empty_hopper_starts_cooldown` |

### Menu

| Feature | Test(s) |
|---|---|
| Opens on right-click with the (custom) name and counts the statistic, does not crash without block entity | `menu/opens_on_right_click`, `menu/does_not_open_without_block_entity` |
| Spectators can look inside | `menu/spectator_can_look_inside` (KI-11) |
| Spectators cannot open a hopper with an unopened loot table | `menu/locked_hopper_does_not_open` |
| Closes when the player is too far away or the hopper is gone | `menu/closes_when_too_far_away` |
| The menu that the client creates with the registered menu type has the same slots | `menu/client_menu_has_the_same_slots` |
| Shift-click into the hopper: empty, same item, partly, full ([#50](https://github.com/cech12/WoodenHopper/issues/50)) | `menu/shift_click_into_hopper`, `menu/shift_click_into_hopper_with_same_item`, `menu/shift_click_into_hopper_partly`, `menu/shift_click_into_full_hopper` |
| Shift-click out of the hopper: everything, partly, full inventory | `menu/shift_click_out_of_hopper`, `menu/shift_click_out_of_hopper_partly` (KI-8), `menu/shift_click_out_of_hopper_with_full_inventory` |
| Normal clicks: take, split, place, add, swap, hotbar key, double-click | `menu/clicks_move_items` |

### Saving and container methods

| Feature | Test(s) |
|---|---|
| Content, name and cooldown are saved and loaded, a new hopper has no cooldown | `persistence/content_name_and_cooldown_are_saved`, `persistence/new_hopper_has_no_cooldown` |
| Loot tables are saved and unpacked by access or by the first operation | `persistence/loot_table_is_saved_and_unpacked`, `persistence/loot_table_is_unpacked_by_operation` |
| Container methods for other mods (set, remove, too big stacks) | `persistence/container_methods` (KI-7) |
| The content can be cleared (used by `/clone ... move`, `/setblock`, structures) | `persistence/content_can_be_cleared` (KI-3) |
| The content is stored in the item components and restored when such an item is placed | `persistence/content_is_stored_in_item`, `persistence/content_is_restored_from_item` (KI-4) |

### Config options

The test environment `default` sets the documented defaults, so tests do not depend on a local config file.

| Feature | Test(s) |
|---|---|
| Defaults of the config definition: cooldown 16, pulling from world and inventories enabled | `config/default_values` |
| The defaults are used while the config is not loaded (Forge, NeoForge) | `config/default_values_while_not_loaded` |
| Cooldown: custom value, minimum 1, maximum 1000, values outside are limited | `config/cooldown_custom`, `config/cooldown_minimum`, `config/cooldown_maximum`, `config/cooldown_below_minimum_is_limited`, `config/cooldown_above_maximum_is_limited` |
| Pulling from world and/or inventories can be disabled, the item tooltip shows it | `config/pulling_enabled`, `config/pulling_disabled`, `config/pulling_from_world_disabled`, `config/pulling_from_inventories_disabled` |
| Changes apply to placed hoppers | `config/changes_apply_to_existing_hoppers` |

On Forge and NeoForge the config system corrects values outside the range when it loads the file. The adapters apply the
same correction, so there the tests check the range of the config definition, not the loading of a file.

### Recipe, resources and test setup

| Feature | Test(s) |
|---|---|
| Crafted from all planks and all wooden chests (regressions 1.20.4-2.2.0.1, 1.21.1-3.2.0.0), not from other items | `recipe/crafted_from_planks_and_wooden_chest`, `recipe/not_crafted_from_other_items` |
| Redstone category of the recipe book, unlocked by having a wooden chest | `recipe/is_in_redstone_category`, `recipe/unlocked_by_having_a_wooden_chest` |
| All shipped languages translate the names and tooltips | `resources/names_are_translated` |
| Block states, models, textures and the menu background exist and reference each other | `resources/models_and_textures_exist` |
| The config screen tooltips (Fabric) show the real defaults and range in every language | `resources/config_tooltip_shows_defaults_and_range` |
| Every test function has a test instance that runs exactly this function | `meta/every_test_function_has_an_instance` |
| Platform name, loaded mods, environment, missing services | `meta/platform_name_matches_the_loader`, `meta/platform_helper`, `meta/missing_service_fails` |
| The release jar starts on a dedicated server, with and without ModMenu (Fabric) | server start test |

## Known issues

These bugs were found by the tests and are not fixed yet. Their tests are marked with `KnownIssues`.

| Id | Loader | Bug | Cause |
|---|---|---|---|
| KI-1 | all | A renamed hopper loses its name when it is broken | `loot_table/blocks/wooden_hopper.json` uses the old keys `functions`/`function`, which Minecraft 26.3 ignores (vanilla: `modifier`/`type`, `copy_components`) |
| KI-2 | all | The hopper item always survives explosions | Same file: old key `conditions` (vanilla: `condition`/`type`) |
| KI-3 | Forge, NeoForge | `clearContent` does nothing. Vanilla calls it e.g. for `/clone`, `/setblock` and structures before the block is replaced (effect there not tested) | `getItems()` returns a new list, changes of the list are lost |
| KI-4 | Forge, NeoForge | The content of a hopper item (component `minecraft:container`) is lost when it is placed | Same as KI-3 (`applyImplicitComponents` fills this list) |
| KI-5 | Forge, NeoForge | After picking up a part of a stack comparators are not updated and the chunk is not marked as changed | `captureItem` does not call `setChanged` for partial pickups; the Fabric inventory does it itself |
| KI-6 | Fabric | The game crashes if an entity of another mod that is a `Container`, but no `ContainerEntity`, is above or in front of the hopper | Cast to `ContainerEntity` in `FabricWoodenHopperBlockEntity#getItemHandler` |
| KI-7 | Fabric, Forge | `setItem` does not limit too big stacks to the stack size of the item (only with commands or other mods) | Fabric only limits to `getMaxStackSize()` (99), Forge not at all |
| KI-8 | NeoForge | Shift-click out of the hopper duplicates items if only a part fits into the player inventory | `getItem` returns a copy, so the reduced stack is not written back (related to [#50](https://github.com/cech12/WoodenHopper/issues/50)) |
| KI-9 | all | A hopper placed next to an active redstone signal keeps working until its block state changes or the chunk is reloaded | `updateHopper` uses the cached block state of the block entity, which is outdated after placing; vanilla uses the state of the level |
| KI-10 | NeoForge | A running cooldown longer than the configured one is shortened when the empty hopper gets an item | `onTransfer` does not check `mayNotTransfer()` |
| KI-11 | Fabric | The right-click of a spectator on the hopper throws an exception and does not open it | Vanilla opens the block entity itself for spectators, but the extended menu type of the mod needs an `ExtendedMenuProvider` |

## Code coverage

Every `runGameTestServer` run measures the coverage of the mod classes with JaCoCo and prints it. The html report is in
`<loader>/build/reports/jacoco/gametest/html/index.html`. State of 26.3-4.2.1.0:

| Loader | Lines | Instructions | Branches |
|---|---|---|---|
| Fabric | 95.9% | 97.1% | 86.8% |
| Forge | 98.2% | 98.5% | 89.2% |
| NeoForge | 98.6% | 98.3% | 86.2% |

Not measured: the client classes (`client`, `compat`) and the mixin (its code runs inside a Minecraft class; the
shift-click tests check its behavior). The rest cannot be reached in a game test:

- client side branches (`level.isClientSide()`, screen registration on Forge)
- `setItems` and, on Fabric, `WoodenHopperBlock#useWithoutItem` (overridden) are never called
- branches for more than one slot, and defensive checks that are always true or false (e.g. `canPlaceItem`, a block
  entity that is missing although the block has one)
- on Fabric the fallback for vanilla containers without `ItemStorage` (the Fabric API already handles all of them)

## Not tested automatically

| Feature | Why | Manual check |
|---|---|---|
| Block and item rendering, menu screen | Client rendering | Start `runClient`, place a hopper, look at block, item and menu |
| Item name and tooltips in the game | Client language loading (the files are tested) | Switch the language once, check name and tooltip |
| Config screen via ModMenu (Fabric) | Client GUI | Mods > Wooden Hopper > config, change values, reopen |
| Creating and loading the config file | The tests change the config at runtime | Start a server, change `cooldown` in the file, restart, check the speed |
