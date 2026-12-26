package de.cech12.woodenhopper.gametest.tests;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.cech12.woodenhopper.Constants;
import de.cech12.woodenhopper.gametest.TestUtils;
import de.cech12.woodenhopper.gametest.WoodenHopperGameTests;
import de.cech12.woodenhopper.platform.Services;
import de.cech12.woodenhopper.platform.services.IConfigHelper;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HopperBlock;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystemAlreadyExistsException;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Client resources (translations, item model, texture). A dedicated server does not load them, so the tests read them
 * directly from the mod resources. How they look in game must be checked manually (see TESTING.md).
 */
public final class ResourceTests {

    private static final String LANG_DIR = "assets/woodenhopper/lang/";
    /** Languages that must always be found, so that a broken directory listing does not check nothing. */
    private static final List<String> REQUIRED_LANGUAGES = List.of("en_us", "de_de");

    private ResourceTests() {}

    public static void register(WoodenHopperGameTests.TestCollector tests) {
        tests.add("resources/names_are_translated", ResourceTests::namesAreTranslated);
        tests.add("resources/models_and_textures_exist", ResourceTests::modelsAndTexturesExist);
        tests.add("resources/config_tooltip_shows_defaults_and_range", ResourceTests::configTooltipShowsDefaultsAndRange);
    }

    private static InputStream open(String path) {
        return Services.class.getClassLoader().getResourceAsStream(path);
    }

    private static JsonObject readJson(GameTestHelper helper, String path) {
        try (InputStream stream = open(path)) {
            helper.assertTrue(stream != null, "resource " + path + " is missing");
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            helper.fail("resource " + path + " cannot be read: " + e.getMessage());
            return null;
        }
    }

    /** All shipped languages: the json files next to en_us.json (in a directory or a jar). */
    private static List<String> shippedLanguages(GameTestHelper helper) {
        URL english = Services.class.getClassLoader().getResource(LANG_DIR + "en_us.json");
        helper.assertTrue(english != null, "resource " + LANG_DIR + "en_us.json is missing");
        try {
            URI uri = english.toURI();
            try {
                return listLanguages(Path.of(uri).getParent());
            } catch (FileSystemNotFoundException e) {
                // resources in a jar that is not opened as file system yet
                FileSystem jar;
                try {
                    jar = FileSystems.newFileSystem(uri, Map.of());
                } catch (FileSystemAlreadyExistsException opened) {
                    // opened by someone else in the meantime: use it, but do not close it
                    return listLanguages(FileSystems.getFileSystem(uri).provider().getPath(uri).getParent());
                }
                try (jar) {
                    return listLanguages(jar.provider().getPath(uri).getParent());
                }
            }
        } catch (URISyntaxException | IOException | RuntimeException e) {
            helper.fail("cannot list the language files in " + english + ": " + e);
            return List.of();
        }
    }

    private static List<String> listLanguages(Path dir) throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(file -> file.getFileName().toString())
                    .filter(name -> name.endsWith(".json"))
                    .map(name -> name.substring(0, name.length() - ".json".length()))
                    .sorted().toList();
        }
    }

    /** @return English text of a translatable component (a dedicated server does not load the language files of mods on every loader) */
    static String translateEnglish(Component component) {
        String key = component.getContents() instanceof TranslatableContents contents ? contents.getKey() : component.getString();
        try (InputStream stream = open(LANG_DIR + "en_us.json")) {
            JsonObject english = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            return english.has(key) ? english.get(key).getAsString() : key;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Every shipped language translates the names that the game really uses (item name and default name of the menu) and
     * the two tooltips.
     */
    public static void namesAreTranslated(GameTestHelper helper) {
        List<String> languages = shippedLanguages(helper);
        helper.assertTrue(languages.containsAll(REQUIRED_LANGUAGES), "language files " + REQUIRED_LANGUAGES + " not found, found only " + languages);
        Component itemName = new ItemStack(TestUtils.hopperItem()).getItemName();
        Component blockName = TestUtils.hopperBlock().getName();
        Component menuName = TestUtils.placeHopper(helper).getDisplayName();
        String block = "block.woodenhopper." + TestUtils.HOPPER;
        for (String key : List.of(key(itemName), key(blockName), key(menuName), block + ".desc.cannotAbsorbItemsFromWorld", block + ".desc.cannotAbsorbItemsFromInventories")) {
            for (String language : languages) {
                JsonObject lang = readJson(helper, LANG_DIR + language + ".json");
                helper.assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(), language + " does not translate " + key);
            }
        }
        for (Component name : List.of(itemName, blockName, menuName)) {
            helper.assertValueEqual(translateEnglish(name), TestUtils.HOPPER_NAME, "English name");
        }
        Constants.LOG.info("Checked the translations of {} languages: {}", languages.size(), languages);
        helper.succeed();
    }

    private static String key(Component component) {
        return component.getContents() instanceof TranslatableContents contents ? contents.getKey() : "(not translatable) " + component.getString();
    }

    /** Block states, item definition, models, textures and the menu background exist and reference each other. */
    public static void modelsAndTexturesExist(GameTestHelper helper) {
        JsonObject variants = readJson(helper, "assets/woodenhopper/blockstates/" + TestUtils.HOPPER + ".json").getAsJsonObject("variants");
        for (Direction facing : HopperBlock.FACING.getPossibleValues()) {
            String variant = "facing=" + facing.getSerializedName();
            helper.assertTrue(variants.has(variant), "no block state variant " + variant);
            assertModel(helper, variants.getAsJsonObject(variant).get("model").getAsString());
        }
        JsonObject definition = readJson(helper, "assets/woodenhopper/items/" + TestUtils.HOPPER + ".json");
        assertModel(helper, definition.getAsJsonObject("model").get("model").getAsString());
        assertTexture(helper, "woodenhopper:gui/container/" + TestUtils.HOPPER);
        helper.succeed();
    }

    private static void assertModel(GameTestHelper helper, String model) {
        Identifier id = Identifier.parse(model);
        JsonObject json = readJson(helper, "assets/" + id.getNamespace() + "/models/" + id.getPath() + ".json");
        JsonObject textures = json.getAsJsonObject("textures");
        helper.assertTrue(textures != null && !textures.isEmpty(), "model " + model + " has no textures");
        for (var texture : textures.entrySet()) {
            assertTexture(helper, texture.getValue().getAsString());
        }
    }

    private static void assertTexture(GameTestHelper helper, String texture) {
        Identifier id = Identifier.parse(texture);
        try (InputStream stream = open("assets/" + id.getNamespace() + "/textures/" + id.getPath() + ".png")) {
            helper.assertTrue(stream != null && stream.read() != -1, "texture " + texture + " is missing or empty");
        } catch (IOException e) {
            helper.fail("texture " + texture + " cannot be read: " + e.getMessage());
        }
    }

    /**
     * The tooltips in the config screen (Cloth Config, Fabric) show the real defaults and the range of the cooldown in
     * every language that translates them.
     */
    public static void configTooltipShowsDefaultsAndRange(GameTestHelper helper) {
        String option = "text.autoconfig.woodenhopper.option.";
        String cooldown = option + "COOLDOWN.@Tooltip";
        int checked = 0;
        for (String language : shippedLanguages(helper)) {
            JsonObject lang = readJson(helper, LANG_DIR + language + ".json");
            if (lang.has(cooldown + "[2]")) {
                String range = lang.get(cooldown + "[2]").getAsString();
                helper.assertTrue(containsNumber(range, IConfigHelper.COOLDOWN_MIN) && containsNumber(range, IConfigHelper.COOLDOWN_MAX), language + ": wrong range tooltip \"" + range + "\"");
                String defaultValue = lang.get(cooldown + "[3]").getAsString();
                helper.assertTrue(containsNumber(defaultValue, IConfigHelper.COOLDOWN_DEFAULT), language + ": wrong default tooltip \"" + defaultValue + "\"");
                checked++;
            }
        }
        helper.assertTrue(checked > 0, "no language translates the config tooltip");
        JsonObject english = readJson(helper, LANG_DIR + "en_us.json");
        for (String flag : List.of("PULL_ITEMS_FROM_WORLD_ENABLED", "PULL_ITEMS_FROM_INVENTORIES_ENABLED")) {
            helper.assertTrue(english.get(option + flag + ".@Tooltip[2]").getAsString().endsWith("Default: true"), "wrong default tooltip of " + flag);
        }
        helper.succeed();
    }

    /** @return true if the text contains the number as a whole number (not only as part of another number) */
    private static boolean containsNumber(String text, int number) {
        return Pattern.compile("(?<!\\d)" + number + "(?!\\d)").matcher(text).find();
    }

}
