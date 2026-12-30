package cz.dachshund.tiers;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class Commands {
    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> {
            dispatcher.register(literal("dachshundtiers")
                    .then(argument("ign", StringArgumentType.word())
                            .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                    TierData.all().stream().map(TierData.PlayerTiers::name), builder))
                            .executes(ctx -> {
                                show(ctx.getSource(), StringArgumentType.getString(ctx, "ign"));
                                return 1;
                            })));

            dispatcher.register(literal("dachshundtierssettings")
                    .executes(ctx -> status(ctx.getSource()))
                    .then(literal("gamemode")
                            .then(argument("mode", StringArgumentType.greedyString())
                                    .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(modes(), builder))
                                    .executes(ctx -> gamemode(ctx.getSource(),
                                            StringArgumentType.getString(ctx, "mode")))))
                    .then(toggle("tab", (config, on) -> config.tab = on))
                    .then(toggle("nametag", (config, on) -> config.nametag = on))
                    .then(toggle("chat", (config, on) -> config.chat = on))
                    .then(literal("position")
                            .then(literal("before").executes(ctx -> change(ctx.getSource(), c -> c.before = true)))
                            .then(literal("after").executes(ctx -> change(ctx.getSource(), c -> c.before = false))))
                    .then(literal("url")
                            .then(argument("url", StringArgumentType.greedyString()).executes(ctx -> {
                                String url = StringArgumentType.getString(ctx, "url");
                                change(ctx.getSource(), c -> c.url = url.equals("default") ? "" : url);
                                return reload(ctx.getSource());
                            })))
                    .then(literal("reload").executes(ctx -> reload(ctx.getSource()))));
        });
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> toggle(String name, BiConsumer<Config, Boolean> setter) {
        return literal(name)
                .then(literal("on").executes(ctx -> change(ctx.getSource(), c -> setter.accept(c, true))))
                .then(literal("off").executes(ctx -> change(ctx.getSource(), c -> setter.accept(c, false))));
    }

    private static List<String> modes() {
        List<String> modes = new ArrayList<>(List.of("best", "NethSword", "Crossbow", "Iron UHC", "D-Tap PvP", "Poor SpearMace"));
        for (var player : TierData.all()) {
            for (String mode : player.tiers().keySet()) {
                if (modes.stream().noneMatch(m -> TierData.key(m).equals(TierData.key(TierData.display(mode))))) {
                    modes.add(TierData.display(mode));
                }
            }
        }
        return modes;
    }

    private static int gamemode(FabricClientCommandSource source, String input) {
        String wanted = TierData.key(input);
        // "NethSword" je jen zkratka pro NetheriteSword
        if (wanted.equals("nethsword")) wanted = "netheritesword";
        boolean known = wanted.equals("best") || modes().stream()
                .anyMatch(m -> TierData.key(m).equals(TierData.key(input)))
                || wanted.equals("netheritesword");
        if (!known) {
            say(source, "Neznámý gamemode: " + input);
            return 0;
        }
        String result = wanted;
        return change(source, c -> c.gamemode = result);
    }

    private static int change(FabricClientCommandSource source, java.util.function.Consumer<Config> edit) {
        edit.accept(Config.get());
        Config.save();
        return status(source);
    }

    private static int status(FabricClientCommandSource source) {
        Config c = Config.get();
        say(source, "gamemode: " + c.gamemode + ", tab: " + onOff(c.tab) + ", nametag: " + onOff(c.nametag)
                + ", chat: " + onOff(c.chat) + ", pozice: " + (c.before ? "before" : "after"));
        return 1;
    }

    private static String onOff(boolean value) {
        return value ? "on" : "off";
    }

    private static int reload(FabricClientCommandSource source) {
        TierData.refresh().thenAccept(ok -> source.getClient().execute(() ->
                say(source, ok ? "Data načtena, hráčů: " + TierData.all().size() : "Data se nepodařilo načíst.")));
        return 1;
    }

    private static void show(FabricClientCommandSource source, String name) {
        TierData.PlayerTiers player = TierData.get(name);
        if (player == null) {
            say(source, TierData.all().isEmpty()
                    ? "Data nejsou načtená, zkus /dachshundtierssettings reload"
                    : "Hráč " + name + " nemá žádný tier.");
            return;
        }
        int total = player.tiers().values().stream().mapToInt(TierData::points).sum();
        say(source, player.name() + " (" + total + " bodů):");
        player.tiers().entrySet().stream()
                .sorted((a, b) -> TierData.points(b.getValue()) - TierData.points(a.getValue()))
                .forEach(e -> source.sendFeedback(Component.literal("[DT]  ").withColor(0xD97706)
                        .append(Tags.tier(e.getKey(), e.getValue()))));
    }

    private static void say(FabricClientCommandSource source, String text) {
        source.sendFeedback(Component.literal("[DT] ").withColor(0xD97706)
                .append(Component.literal(text).withColor(0xFFFFFF)));
    }
}
