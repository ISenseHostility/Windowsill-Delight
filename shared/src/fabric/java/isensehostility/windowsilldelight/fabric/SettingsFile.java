package isensehostility.windowsilldelight.fabric;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import isensehostility.windowsilldelight.Settings;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Fabric has no config system of its own, so there the settings live in a small JSON file. */
final class SettingsFile {
    private static final Logger LOGGER = LoggerFactory.getLogger("Windowsill Delight");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private SettingsFile() {
    }

    /** Reads the settings, and creates the file if there is none. A file that makes no sense is left alone. */
    static Settings load(Path file) {
        if (Files.notExists(file)) {
            save(file, Settings.DEFAULT);
            return Settings.DEFAULT;
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            Settings defaults = Settings.DEFAULT;
            return new Settings(
                    json.has("coolingSeconds") ? json.get("coolingSeconds").getAsInt() : defaults.coolingSeconds(),
                    json.has("cooledEffectMultiplier") ? json.get("cooledEffectMultiplier").getAsDouble() : defaults.cooledEffectMultiplier(),
                    json.has("foxesStealPies") ? json.get("foxesStealPies").getAsBoolean() : defaults.foxesStealPies(),
                    json.has("smellRadius") ? json.get("smellRadius").getAsInt() : defaults.smellRadius()).clamped();
        } catch (IOException | JsonParseException | IllegalStateException | UnsupportedOperationException | NumberFormatException e) {
            LOGGER.error("Could not read {}, using the default settings", file, e);
            return Settings.DEFAULT;
        }
    }

    private static void save(Path file, Settings settings) {
        JsonObject json = new JsonObject();
        json.addProperty("coolingSeconds", settings.coolingSeconds());
        json.addProperty("cooledEffectMultiplier", settings.cooledEffectMultiplier());
        json.addProperty("foxesStealPies", settings.foxesStealPies());
        json.addProperty("smellRadius", settings.smellRadius());
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(json) + System.lineSeparator());
        } catch (IOException e) {
            LOGGER.error("Could not write {}", file, e);
        }
    }
}
