package cz.dachshund.tiers;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
    public static final Logger LOG = LoggerFactory.getLogger("dachshundtiers");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("dachshundtiers.json");

    public String gamemode = "best";
    public boolean tab = true;
    public boolean nametag = true;
    public boolean chat = true;
    public boolean before = true;
    public String url = "";

    private static Config instance = new Config();

    public static Config get() {
        return instance;
    }

    public static void load() {
        if (!Files.exists(FILE)) return;
        try {
            Config loaded = GSON.fromJson(Files.readString(FILE), Config.class);
            if (loaded != null) instance = loaded;
        } catch (Exception e) {
            LOG.warn("Nepodarilo se nacist config", e);
        }
    }

    public static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(instance));
        } catch (Exception e) {
            LOG.warn("Nepodarilo se ulozit config", e);
        }
    }
}
