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
            for (String root : List.of("dachshundtiers", "dt")) {
                dispatcher.register(literal(root)
                        .executes(ctx -> open(0, ""))
                        .then(literal("help").executes(ctx -> help(ctx.getSource())))
                        .then(literal("gui").executes(ctx -> open(0, ""))
                                .then(player("ign").executes(ctx -> open(2, StringArgumentType.getString(ctx, "ign")))))
                        .then(literal("top").executes(ctx -> top(ctx.getSource(), "best"))
                                .then(argument("mode", StringArgumentType.greedyString())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(modes(), builder))
                                        .executes(ctx -> top(ctx.getSource(), mode(StringArgumentType.getString(ctx, "mode"))))))
                        .then(literal("stats").executes(ctx -> stats(ctx.getSource())))
                        .then(literal("online").executes(ctx -> online(ctx.getSource())))
                        .then(literal("me").executes(ctx -> {
                            show(ctx.getSource(), ctx.getSource().getPlayer().getGameProfile().name());
                            return 1;
                        }))
                        .then(literal("compare").then(player("first").then(player("second").executes(ctx -> compare(
                                ctx.getSource(), StringArgumentType.getString(ctx, "first"),
                                StringArgumentType.getString(ctx, "second"))))))
                        .then(player("ign").executes(ctx -> {
                            show(ctx.getSource(), StringArgumentType.getString(ctx, "ign"));
                            return 1;
                        })));
            }

            dispatcher.register(literal("dachshundtierssettings")
                    .executes(ctx -> open(0, ""))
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
        int rank = TierData.ranking("best").indexOf(player) + 1;
        say(source, "━━━ " + player.name() + " ━━━");
        say(source, "#" + rank + " z " + TierData.all().size() + " • " + player.total() + " bodů • "
                + player.tiers().size() + " kitů • " + player.tests() + " testů");
        player.tiers().entrySet().stream()
                .sorted((a, b) -> TierData.points(b.getValue()) - TierData.points(a.getValue()))
                .forEach(e -> source.sendFeedback(Component.literal("[DT]  ").withColor(0xF5B52E)
                        .append(Tags.tier(e.getKey(), e.getValue()))
                        .append(Component.literal("  " + TierData.display(e.getKey()) + " • "
                                + TierData.points(e.getValue()) + " b.").withColor(0xAAAAAA))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<FabricClientCommandSource, String> player(String name) {
        return argument(name, StringArgumentType.word()).suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                TierData.all().stream().map(TierData.PlayerTiers::name), builder));
    }

    private static int open(int tab, String name) {
        DachshundTiersClient.pending = new DtScreen(tab, name);
        return 1;
    }

    private static String mode(String input) {
        String key = TierData.key(input);
        return key.equals("nethsword") ? "netheritesword" : key;
    }

    private static int help(FabricClientCommandSource source) {
        for (String line : new String[]{"/dt - otevře menu", "/dt <nick> - tiery hráče", "/dt gui <nick> - profil v menu",
                "/dt me - tvoje tiery", "/dt top [kit] - nejlepší hráči", "/dt compare <a> <b> - souboj",
                "/dt stats - statistiky", "/dt online - hráči s tierem na serveru"}) {
            say(source, line);
        }
        return 1;
    }

    private static int top(FabricClientCommandSource source, String mode) {
        var list = TierData.ranking(mode);
        if (list.isEmpty()) say(source, "Pro tenhle výběr nejsou žádní hráči.");
        for (int i = 0; i < Math.min(10, list.size()); i++) {
            var p = list.get(i);
            var best = p.pick(mode);
            source.sendFeedback(Component.literal("[DT] #" + (i + 1) + " ").withColor(0xF5B52E)
                    .append(Component.literal(p.name() + "  ").withColor(0xFFFFFF))
                    .append(Tags.tier(best.getKey(), best.getValue()))
                    .append(Component.literal(mode.equals("best") ? "  " + p.total() + " b." : "").withColor(0xAAAAAA)));
        }
        return 1;
    }

    private static int stats(FabricClientCommandSource source) {
        var all = TierData.all();
        say(source, "Hráčů: " + all.size() + " • tierů: " + all.stream().mapToInt(p -> p.tiers().size()).sum()
                + " • testů: " + all.stream().mapToInt(TierData.PlayerTiers::tests).sum());
        say(source, "Bodů v průměru: " + Math.round(all.stream().mapToInt(TierData.PlayerTiers::total).average().orElse(0)));
        for (String name : modes()) {
            if (name.equals("best")) continue;
            var list = TierData.ranking(mode(name));
            if (list.isEmpty()) continue;
            var best = list.get(0).pick(mode(name));
            source.sendFeedback(Component.literal("[DT] ").withColor(0xF5B52E)
                    .append(Tags.icon(best.getKey()))
                    .append(Component.literal(" " + name + ": " + list.size() + " hráčů, nejlepší "
                            + list.get(0).name() + " (" + best.getValue() + ")").withColor(0xFFFFFF)));
        }
        return 1;
    }

    private static int online(FabricClientCommandSource source) {
        var connection = source.getClient().getConnection();
        int found = 0;
        for (var info : connection.getOnlinePlayers()) {
            var p = TierData.get(info.getProfile().name());
            if (p == null) continue;
            var best = p.pick("best");
            source.sendFeedback(Component.literal("[DT] ").withColor(0xF5B52E)
                    .append(Component.literal(p.name() + "  ").withColor(0xFFFFFF))
                    .append(Tags.tier(best.getKey(), best.getValue())));
            found++;
        }
        say(source, "Na serveru s tierem: " + found);
        return 1;
    }

    private static int compare(FabricClientCommandSource source, String first, String second) {
        var a = TierData.get(first);
        var b = TierData.get(second);
        if (a == null || b == null) {
            say(source, "Jeden z hráčů nemá žádný tier.");
            return 0;
        }
        say(source, a.name() + " (" + a.total() + " b.) vs " + b.name() + " (" + b.total() + " b.)");
        for (String name : modes()) {
            var x = name.equals("best") ? null : a.pick(mode(name));
            var y = name.equals("best") ? null : b.pick(mode(name));
            if (x == null && y == null) continue;
            var kit = x != null ? x.getKey() : y.getKey();
            source.sendFeedback(Component.literal("[DT] ").withColor(0xF5B52E)
                    .append(x == null ? Component.literal("—") : Component.literal(x.getValue()).withColor(Tags.color(x.getValue())))
                    .append(Component.literal("  ")).append(Tags.icon(kit)).append(Component.literal("  "))
                    .append(y == null ? Component.literal("—") : Component.literal(y.getValue()).withColor(Tags.color(y.getValue()))));
        }
        return 1;
    }

    private static void say(FabricClientCommandSource source, String text) {
        source.sendFeedback(Component.literal("[DT] ").withColor(0xF5B52E)
                .append(Component.literal(text).withColor(0xFFFFFF)));
    }
}
