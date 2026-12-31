package cz.dachshund.tiers;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.screens.Screen;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class DachshundTiersClient implements ClientModInitializer {
    static Screen pending;

    @Override
    public void onInitializeClient() {
        // Menu se otevira az v dalsim ticku, jinak by ho zavrel chat
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (pending != null) {
                client.setScreen(pending);
                pending = null;
            }
        });
        Config.load();
        var timer = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "dachshundtiers-refresh");
            thread.setDaemon(true);
            return thread;
        });
        // Kazde 2 minuty stahne nova data
        timer.scheduleWithFixedDelay(TierData::refresh, 0, 120, TimeUnit.SECONDS);
        Commands.register();
    }
}
