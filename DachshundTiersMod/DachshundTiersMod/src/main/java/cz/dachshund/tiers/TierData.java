package cz.dachshund.tiers;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class TierData {
    public record PlayerTiers(String name, Map<String, String> tiers, int tests) {
        public int total() {
            return tiers.values().stream().mapToInt(TierData::points).sum();
        }

        /** Nejlepsi tier v danem kitu, "best" = libovolny kit; null kdyz zadny. */
        public Map.Entry<String, String> pick(String mode) {
            return tiers.entrySet().stream()
                    .filter(e -> mode.equals("best") || key(e.getKey()).equals(mode))
                    .max(java.util.Comparator.comparingInt(e -> points(e.getValue())))
                    .orElse(null);
        }
    }

    /** Hraci serazeni podle bodu (v kitu nebo celkem). */
    public static java.util.List<PlayerTiers> ranking(String mode) {
        java.util.function.ToIntFunction<PlayerTiers> score =
                p -> mode.equals("best") ? p.total() : points(p.pick(mode).getValue());
        return all().stream()
                .filter(p -> p.pick(mode) != null)
                .sorted((a, b) -> score.applyAsInt(b) - score.applyAsInt(a))
                .toList();
    }

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    // klic = nick malymi pismeny
    private static volatile Map<String, PlayerTiers> players = Map.of();

    public static PlayerTiers get(String name) {
        return players.get(name.toLowerCase(Locale.ROOT));
    }

    public static Collection<PlayerTiers> all() {
        return players.values();
    }

    /** "Poor spearmace" i "Poor SpearMace" -> "poorspearmace" */
    public static String key(String mode) {
        return mode.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    public static String display(String mode) {
        return switch (key(mode)) {
            case "netheritesword" -> "NethSword";
            case "crossbow" -> "Crossbow";
            case "ironuhc" -> "Iron UHC";
            case "dtappvp" -> "D-Tap PvP";
            case "poorspearmace" -> "Poor SpearMace";
            default -> mode;
        };
    }

    /** Stejne body jako na webu. */
    public static int points(String tier) {
        return switch (tier) {
            case "HT1" -> 60; case "RHT1" -> 54; case "LT1" -> 48; case "RLT1" -> 44;
            case "HT2" -> 32; case "RHT2" -> 29; case "LT2" -> 24; case "RLT2" -> 22;
            case "HT3" -> 16; case "RHT3" -> 14; case "LT3" -> 10; case "RLT3" -> 8;
            case "HT4" -> 5; case "RHT4" -> 4; case "LT4" -> 3; case "RLT4" -> 2;
            case "HT5" -> 2; case "LT5", "RHT5", "RLT5" -> 1;
            default -> 0;
        };
    }

    private static String url() {
        String custom = Config.get().url;
        if (custom != null && !custom.isBlank()) return custom;
        try (InputStream in = TierData.class.getResourceAsStream("/dachshundtiers-url.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (Exception e) {
            throw new IllegalStateException("Chybi adresa players.json", e);
        }
    }

    public static CompletableFuture<Boolean> refresh() {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url()))
                    .timeout(Duration.ofSeconds(20)).build();
            return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                    .thenApply(response -> {
                        if (response.statusCode() != 200) {
                            Config.LOG.warn("players.json: HTTP {}", response.statusCode());
                            return false;
                        }
                        players = parse(response.body());
                        return true;
                    })
                    .exceptionally(e -> {
                        Config.LOG.warn("Nepodarilo se stahnout players.json", e);
                        return false;
                    });
        } catch (Exception e) {
            Config.LOG.warn("Spatna adresa players.json", e);
            return CompletableFuture.completedFuture(false);
        }
    }

    private static Map<String, PlayerTiers> parse(String json) {
        Map<String, PlayerTiers> result = new LinkedHashMap<>();
        for (JsonElement element : JsonParser.parseString(json).getAsJsonArray()) {
            JsonObject player = element.getAsJsonObject();
            if (!player.has("username") || !player.has("modes")) continue;
            String name = player.get("username").getAsString();
            Map<String, String> tiers = new LinkedHashMap<>();
            for (var mode : player.getAsJsonObject("modes").entrySet()) {
                tiers.put(mode.getKey(), mode.getValue().getAsString().toUpperCase(Locale.ROOT));
            }
            if (!name.isBlank() && !tiers.isEmpty()) {
                int tests = 0;
                if (player.has("history") && player.get("history").isJsonObject()) {
                    for (var entry : player.getAsJsonObject("history").entrySet()) {
                        if (entry.getValue().isJsonArray()) tests += entry.getValue().getAsJsonArray().size();
                    }
                }
                result.put(name.toLowerCase(Locale.ROOT), new PlayerTiers(name, tiers, tests));
            }
        }
        return Map.copyOf(result);
    }
}
