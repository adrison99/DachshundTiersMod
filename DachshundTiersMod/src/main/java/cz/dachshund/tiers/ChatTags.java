package cz.dachshund.tiers;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Prida tag k prvnimu znamemu nicku ve zprave a zachova barvy i klikani. */
public class ChatTags {
    private record Part(String text, Style style) {}

    public static Component decorate(Component message) {
        if (!Config.get().chat) return message;
        List<Part> parts = new ArrayList<>();
        StringBuilder full = new StringBuilder();
        message.<Object>visit((style, text) -> {
            parts.add(new Part(text, style));
            full.append(text);
            return Optional.empty();
        }, Style.EMPTY);

        // vlastni vypisy modu neupravujeme
        if (full.toString().startsWith("[DT]")) return message;

        int bestStart = Integer.MAX_VALUE;
        String bestName = null;
        for (TierData.PlayerTiers player : TierData.all()) {
            int start = find(full.toString(), player.name());
            if (start >= 0 && start < bestStart && Tags.tag(player.name()) != null) {
                bestStart = start;
                bestName = player.name();
            }
        }
        if (bestName == null) return message;

        boolean before = Config.get().before;
        int position = before ? bestStart : bestStart + bestName.length();
        Component separator = Component.literal(" | ").withColor(0x777777);
        Component insert = before
                ? Component.empty().append(Tags.tag(bestName)).append(separator)
                : Component.empty().append(separator).append(Tags.tag(bestName));

        MutableComponent result = Component.empty();
        int offset = 0;
        boolean inserted = false;
        for (Part part : parts) {
            int end = offset + part.text().length();
            boolean here = !inserted && (before ? position < end : position <= end);
            if (here) {
                int cut = position - offset;
                result.append(Component.literal(part.text().substring(0, cut)).setStyle(part.style()));
                result.append(insert);
                result.append(Component.literal(part.text().substring(cut)).setStyle(part.style()));
                inserted = true;
            } else {
                result.append(Component.literal(part.text()).setStyle(part.style()));
            }
            offset = end;
        }
        return result;
    }

    private static int find(String text, String name) {
        for (int i = 0; i <= text.length() - name.length(); i++) {
            if (!text.regionMatches(true, i, name, 0, name.length())) continue;
            boolean startOk = i == 0 || !isNameChar(text.charAt(i - 1))
                    || (i >= 2 && text.charAt(i - 2) == '\u00a7');
            int end = i + name.length();
            boolean endOk = end == text.length() || !isNameChar(text.charAt(end));
            if (startOk && endOk) return i;
        }
        return -1;
    }

    private static boolean isNameChar(char c) {
        return c == '_' || (c < 128 && Character.isLetterOrDigit(c));
    }
}
