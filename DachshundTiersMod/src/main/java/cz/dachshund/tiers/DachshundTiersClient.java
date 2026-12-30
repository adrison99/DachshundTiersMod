package cz.dachshund.tiers;

import net.fabricmc.api.ClientModInitializer;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class DachshundTiersClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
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
