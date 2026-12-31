package cz.dachshund.tiers;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Map;

public class Tags {
    public static int color(String tier) {
        return switch (tier.replace("R", "")) {
            case "HT1" -> 0xFF5555; case "LT1" -> 0xFF8888;
            case "HT2" -> 0xFFAA00; case "LT2" -> 0xFFCC55;
            case "HT3" -> 0xFFFF55; case "LT3" -> 0xDDDD88;
            case "HT4" -> 0x55FF55; case "LT4" -> 0x99DD99;
            case "HT5" -> 0x55FFFF; default -> 0xAAAAAA;
        };
    }

    public static MutableComponent tier(String mode, String tier) {
        return Component.literal(tier + " ").withColor(color(tier))
                .append(icon(mode));
    }

    /** Ikona kitu z pisma; neznamy kit se vypise slovy. */
    public static MutableComponent icon(String mode) {
        String glyph = switch (TierData.key(mode)) {
            case "netheritesword" -> "\ue701";
            case "crossbow" -> "\ue702";
            case "ironuhc" -> "\ue703";
            case "dtappvp" -> "\ue704";
            case "poorspearmace" -> "\ue705";
            default -> TierData.display(mode);
        };
        return Component.literal(glyph).withColor(0xFFFFFF);
    }

    /** Tag podle nastaveni, nebo null kdyz hrac zadny nema. */
    public static MutableComponent tag(String playerName) {
        TierData.PlayerTiers player = TierData.get(playerName);
        if (player == null) return null;
        String wanted = Config.get().gamemode;
        Map.Entry<String, String> picked = null;
        for (var entry : player.tiers().entrySet()) {
            if (!wanted.equals("best") && !TierData.key(entry.getKey()).equals(wanted)) continue;
            if (picked == null || TierData.points(entry.getValue()) > TierData.points(picked.getValue())) {
                picked = entry;
            }
        }
        return picked == null ? null : tier(picked.getKey(), picked.getValue());
    }

    public static Component decorate(String playerName, Component original) {
        MutableComponent tag = tag(playerName);
        if (tag == null) return original;
        Component separator = Component.literal(" | ").withColor(0x777777);
        return Config.get().before
                ? Component.empty().append(tag).append(separator).append(original)
                : Component.empty().append(original).append(separator).append(tag);
    }
}
