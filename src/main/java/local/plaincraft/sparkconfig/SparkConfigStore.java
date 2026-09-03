package local.plaincraft.sparkconfig;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SparkConfigStore {
    private static final Logger LOGGER = LoggerFactory.getLogger("plaincraft_spark_config_menu");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Object LOCK = new Object();
    private static final String BACKGROUND_PROFILER = "backgroundProfiler";
    private static final String HEADER = "_header";
    private static final String HEADER_TEXT = "spark configuration file - https://spark.lucko.me/docs/Configuration";
    private static final DateTimeFormatter BACKUP_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private SparkConfigStore() {
    }

    public static void forceDisabledForStartup() {
        synchronized (LOCK) {
            Path path = configPath();
            try {
                LoadedConfig loaded = readOrCreate(path);
                JsonObject root = loaded.root();
                boolean needsWrite = loaded.needsWrite();
                JsonElement current = root.get(BACKGROUND_PROFILER);
                boolean wasEnabled = current != null && current.isJsonPrimitive()
                    && current.getAsJsonPrimitive().isBoolean() && current.getAsBoolean();
                if (wasEnabled || current == null || !current.isJsonPrimitive()
                    || !current.getAsJsonPrimitive().isBoolean()) {
                    root.addProperty(BACKGROUND_PROFILER, false);
                    needsWrite = true;
                }
                if (needsWrite) {
                    write(path, root);
                }
                LOGGER.info("Spark background profiler forced disabled for this startup: {}", path);
            } catch (IOException | RuntimeException exception) {
                LOGGER.error("Unable to force-disable Spark background profiler at startup: {}", path, exception);
            }
        }
    }

    public static boolean loadBackgroundProfiler() {
        synchronized (LOCK) {
            Path path = configPath();
            try {
                LoadedConfig loaded = readOrCreate(path);
                JsonObject root = loaded.root();
                JsonElement value = root.get(BACKGROUND_PROFILER);
                boolean needsWrite = loaded.needsWrite();
                if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
                    root.addProperty(BACKGROUND_PROFILER, false);
                    value = root.get(BACKGROUND_PROFILER);
                    needsWrite = true;
                }
                if (needsWrite) {
                    write(path, root);
                }
                return value.getAsBoolean();
            } catch (IOException | RuntimeException exception) {
                LOGGER.error("Unable to read Spark configuration at {}; using the safe disabled value", path, exception);
                return false;
            }
        }
    }

    public static boolean saveBackgroundProfiler(boolean enabled) {
        synchronized (LOCK) {
            Path path = configPath();
            try {
                JsonObject root = readOrCreate(path).root();
                root.addProperty(BACKGROUND_PROFILER, enabled);
                write(path, root);
                LOGGER.info("Spark background profiler saved as {} for the current session", enabled);
                return true;
            } catch (IOException | RuntimeException exception) {
                LOGGER.error("Unable to save Spark configuration at {}", path, exception);
                return false;
            }
        }
    }

    static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("spark").resolve("config.json");
    }

    private static LoadedConfig readOrCreate(Path path) throws IOException {
        if (!Files.isRegularFile(path)) {
            return new LoadedConfig(newConfig(), true);
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            if (parsed.isJsonObject()) {
                JsonObject root = parsed.getAsJsonObject();
                boolean needsWrite = false;
                if (!root.has(HEADER)) {
                    root.addProperty(HEADER, HEADER_TEXT);
                    needsWrite = true;
                }
                return new LoadedConfig(root, needsWrite);
            }
        } catch (RuntimeException exception) {
            backupMalformed(path);
            LOGGER.warn("Malformed Spark configuration was backed up and replaced: {}", path, exception);
            return new LoadedConfig(newConfig(), true);
        }
        backupMalformed(path);
        LOGGER.warn("Spark configuration root was not a JSON object and was replaced: {}", path);
        return new LoadedConfig(newConfig(), true);
    }

    private static JsonObject newConfig() {
        JsonObject root = new JsonObject();
        root.addProperty(HEADER, HEADER_TEXT);
        root.addProperty(BACKGROUND_PROFILER, false);
        return root;
    }

    private static void backupMalformed(Path path) throws IOException {
        String timestamp = BACKUP_TIME.format(LocalDateTime.now());
        Path backup = path.resolveSibling("config.plaincraft-broken-" + timestamp + ".json");
        Files.copy(path, backup, StandardCopyOption.COPY_ATTRIBUTES);
    }

    private static void write(Path path, JsonObject root) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = path.resolveSibling(path.getFileName() + ".plaincraft.tmp");
        try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
            GSON.toJson(root, writer);
        }
        try {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private record LoadedConfig(JsonObject root, boolean needsWrite) {
    }
}
