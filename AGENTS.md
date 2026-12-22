# AGENTS.md

Instructions for AI coding agents working on this repository.

## About the mod

Wooden Hopper adds a hopper made of planks and a wooden chest. It works like the vanilla hopper, but has only one slot
and is half as fast by default. Config options: `cooldown` (default 16, range 1 - 1000), pulling items from the world and
from inventories (both enabled by default).
The complete feature catalog, the matching tests and the known issues are in [TESTING.md](TESTING.md).
The sister mod Brick Hopper shares most of the code; a bug found here usually exists there, too.

## Project structure

- `common/` - all game logic, resources and data (recipes, tags, lang, textures).
  `common/src/gametest/` contains all game tests (vanilla API only).
- `fabric/`, `forge/`, `neoforge/` - loader specific code only: registration, config implementation, loader mixins.
  `<loader>/src/gametest/` is a thin adapter that registers the common tests. Never put test logic there.
- `buildSrc/` - shared Gradle logic (`multiloader-common.gradle`, `multiloader-loader.gradle`, incl. the gametest
  source set wiring).
- `scripts/` - harmless log lines of the server start test (`server-starttest.allowlist`). The script is shared and
  lives in cech12/MinecraftModActions; it reads the dependencies from the mod metadata and tests with the build and
  the minimum versions (weekly also with the newest versions, `server-starttest-newest.yml`; scheduled runs only
  happen on the default branch `26.x`, on older version branches start it manually).
- Integrations: Cloth Config (required) and ModMenu (optional) on Fabric only.

## Build and test

```bash
./gradlew build                              # all loaders, release jars in <loader>/build/libs
./gradlew runGameTestServer                  # game tests of all loaders
./gradlew :fabric:runGameTestServer          # game tests of one loader (also :forge:, :neoforge:)
curl -fsSL https://raw.githubusercontent.com/cech12/MinecraftModActions/main/scripts/server-starttest.sh \
    | bash -s -- <fabric|forge|neoforge> [--versions <build|minimum|newest>] [--with-integrations]   # needs Docker, curl, Python 3.11+
```

The game test task fails if a test fails or no test was found. CI (`.github/workflows/cicd-workflow.yml`) runs build
and game tests in one job, then the server start test, for every loader on every pull request.

## Conventions

- All versions live in `gradle.properties`. Every new field must also be added to the `expandProps` map in
  `buildSrc/src/main/groovy/multiloader-common.gradle`.
- One branch per Minecraft version, the default branch is `26.x`.
- `CHANGELOG.md` follows Keep a Changelog, version scheme `<MC version>-<mod version>` (e.g. `26.3-4.2.1.0`).
  Bugfix entries look like "... (thanks to X for the report) #N".
- Every new feature or bugfix gets a game test (bugfixes as regression test that names the issue), and the feature
  table in `TESTING.md` is updated. Check that the new test fails when the feature is broken.
- Each test needs a test instance json in `common/src/gametest/resources/data/woodenhopper/test_instance/`.

## Do not

- Push directly to version branches (`26.x`, `1.21.1`, ...) or `main`. Use a feature branch and a pull request.
- Create tags or releases, touch the publish jobs of the CI or any secrets. Change `mod_version` only in a bugfix pull
  request, together with its CHANGELOG entry (4th digit for bugfixes); the maintainer tags and releases.
- Change mod behavior in a test-only PR. If a test reveals a bug that is not fixed in the same pull request, mark it
  with `KnownIssues` and open an issue.

## Mod specific notes

- `WoodenHopperBlockEntity` (common) contains the hopper logic, the loader subclasses the inventory and the item API
  (Fabric Transfer API, Forge `IItemHandler`, NeoForge `ResourceHandler`).
- On Forge and NeoForge `getItems()` returns a new list, on NeoForge `getItem` also returns a copy. Changes of returned
  stacks must be written back (`AbstractContainerMenuMixin` does it for shift-clicks into the hopper).
- Test blocks and entities of "other mods" are in `TestContainers` of the game tests.
