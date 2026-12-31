package cz.dachshund.tiers;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Menu modu: nastaveni, zebricek a profil hrace. */
public class DtScreen extends Screen {
    private static final String[] TABS = {"Nastavení", "Žebříček", "Profil"};
    private static final String[] MODES = {"best", "netheritesword", "crossbow", "ironuhc", "dtappvp", "poorspearmace"};
    private static final int GOLD = 0xFFF5B52E, WHITE = 0xFFFFFFFF, GRAY = 0xFFAAAAAA;

    private int tab;
    private String query;
    private String filter = "best";
    private long opened = System.currentTimeMillis();
    private int left, top;

    public DtScreen(int tab, String query) {
        super(Component.literal("DachshundTiers"));
        this.tab = tab;
        this.query = query;
    }

    @Override
    protected void init() {
        left = width / 2 - 150;
        top = Math.max(4, height / 2 - 112);
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            button(Component.literal((tab == i ? "§6§l" : "§7") + TABS[i]), left + 6 + i * 97, top + 24, 94, () -> {
                tab = index;
                opened = System.currentTimeMillis();
                rebuildWidgets();
            });
        }
        if (tab == 0) settings();
        if (tab == 1) {
            for (int i = 0; i < MODES.length; i++) {
                String mode = MODES[i];
                button(label(mode, mode.equals(filter)), left + 6 + i * 48, top + 48, 46, () -> {
                    filter = mode;
                    opened = System.currentTimeMillis();
                    rebuildWidgets();
                });
            }
        }
        if (tab == 2) {
            EditBox box = new EditBox(font, left + 50, top + 49, 200, 18, Component.literal("Nick"));
            box.setMaxLength(16);
            box.setValue(query);
            box.setResponder(value -> query = value);
            addRenderableWidget(box);
            setInitialFocus(box);
        }
        button(Component.literal("Hotovo"), left + 100, top + 200, 100, this::onClose);
    }

    private void settings() {
        Config c = Config.get();
        toggle("Tag v tabu", c.tab, 48, () -> c.tab = !c.tab);
        toggle("Tag nad hlavou", c.nametag, 70, () -> c.nametag = !c.nametag);
        toggle("Tag v chatu", c.chat, 92, () -> c.chat = !c.chat);
        button(Component.literal("Pozice: " + (c.before ? "před nickem" : "za nickem")), left + 50, top + 114, 200, () -> {
            c.before = !c.before;
            saveAndRebuild();
        });
        for (int i = 0; i < MODES.length; i++) {
            String mode = MODES[i];
            button(label(mode, mode.equals(c.gamemode)), left + 6 + i * 48, top + 150, 46, () -> {
                c.gamemode = mode;
                saveAndRebuild();
            });
        }
        button(Component.literal("Obnovit data"), left + 100, top + 176, 100, TierData::refresh);
    }

    private void toggle(String name, boolean on, int y, Runnable change) {
        button(Component.literal(name + ": " + (on ? "§aZAP" : "§cVYP")), left + 50, top + y, 200, () -> {
            change.run();
            saveAndRebuild();
        });
    }

    private void saveAndRebuild() {
        Config.save();
        rebuildWidgets();
    }

    private Component label(String mode, boolean active) {
        Component base = mode.equals("best") ? Component.literal("Vše") : Tags.icon(mode);
        return active ? Component.literal("§6» ").append(base).append(Component.literal("§6 «")) : base;
    }

    private void button(Component text, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(text, b -> action.run()).bounds(x, y, w, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fillGradient(left, top, left + 300, top + 224, 0xF0121008, 0xF0050505);
        g.fill(left, top, left + 300, top + 2, GOLD);
        g.fill(left, top + 222, left + 300, top + 224, GOLD);
        // zlaty zablesk po horni hrane
        int shine = (int) ((System.currentTimeMillis() / 8) % 260);
        g.fill(left + shine, top, left + shine + 40, top + 2, WHITE);
        g.drawCenteredString(font, "§lDACHSHUNDTIERS", width / 2, top + 9, GOLD);
        if (tab == 0) g.drawCenteredString(font, "Který kit ukazovat u nicku", width / 2, top + 139, GRAY);
        if (tab == 1) ranking(g);
        if (tab == 2) profile(g);
        super.render(g, mouseX, mouseY, delta);
    }

    /** Radky postupne priletaji zleva. */
    private int slide(int row) {
        float t = Math.min(1f, Math.max(0f, (System.currentTimeMillis() - opened - row * 45L) / 260f));
        return (int) (-24 * (1 - t) * (1 - t));
    }

    private void ranking(GuiGraphics g) {
        var list = TierData.ranking(filter);
        if (list.isEmpty()) g.drawCenteredString(font, "Zatím nikdo", width / 2, top + 100, GRAY);
        for (int i = 0; i < Math.min(9, list.size()); i++) {
            var p = list.get(i);
            var best = p.pick(filter);
            int x = left + 14 + slide(i), y = top + 76 + i * 13;
            g.fill(x - 6, y - 2, x + 278, y + 10, i == 0 ? 0x40F5B52E : 0x20FFFFFF);
            g.drawString(font, "#" + (i + 1), x, y, i < 3 ? GOLD : GRAY);
            g.drawString(font, p.name(), x + 26, y, WHITE);
            g.drawString(font, Tags.tier(best.getKey(), best.getValue()), x + 170, y, WHITE);
            g.drawString(font, p.total() + " b.", x + 236, y, GRAY);
        }
    }

    private void profile(GuiGraphics g) {
        var p = TierData.get(query);
        if (p == null) {
            g.drawCenteredString(font, "Napiš celý nick hráče", width / 2, top + 100, GRAY);
            return;
        }
        int rank = TierData.ranking("best").indexOf(p) + 1;
        g.drawCenteredString(font, "§l" + p.name() + "  §6#" + rank, width / 2, top + 76, WHITE);
        g.drawCenteredString(font, p.total() + " bodů • " + p.tiers().size() + " kitů • " + p.tests() + " testů",
                width / 2, top + 89, GRAY);
        int i = 0;
        for (var e : p.tiers().entrySet()) {
            if (i == 6) break;
            int x = left + 20 + slide(i), y = top + 106 + i * 15;
            g.drawString(font, Tags.tier(e.getKey(), e.getValue()), x, y, WHITE);
            g.drawString(font, TierData.display(e.getKey()), x + 50, y, WHITE);
            // pruh sily tieru (HT1 = 60 bodu)
            g.fill(x + 140, y + 1, x + 260, y + 7, 0x30FFFFFF);
            g.fill(x + 140, y + 1, x + 140 + Math.max(3, TierData.points(e.getValue()) * 2), y + 7, GOLD);
            i++;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
