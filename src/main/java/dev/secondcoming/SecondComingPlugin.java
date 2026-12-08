package dev.secondcoming;

import dev.secondcoming.discovery.DiscoveryGenerator;
import dev.secondcoming.influence.InfluenceEngine;
import dev.secondcoming.manifestation.FalseGodManifestation;
import dev.secondcoming.storage.PlayerProfileStore;
import org.bukkit.plugin.java.JavaPlugin;

public final class SecondComingPlugin extends JavaPlugin {
    private PlayerProfileStore profileStore;
    private InfluenceEngine influenceEngine;
    private FalseGodManifestation falseGodManifestation;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        profileStore = new PlayerProfileStore(this);
        try {
            profileStore.load();
        } catch (IllegalStateException exception) {
            getLogger().severe(exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        influenceEngine = new InfluenceEngine(this, profileStore);
        influenceEngine.start();

        getServer().getPluginManager().registerEvents(new DiscoveryGenerator(this), this);

        falseGodManifestation = new FalseGodManifestation(this, profileStore);
        falseGodManifestation.start();

        long saveTicks = Math.max(1L, getConfig().getLong("storage.save-interval-minutes", 5L)) * 1200L;
        getServer().getScheduler().runTaskTimer(this, profileStore::save, saveTicks, saveTicks);
    }

    @Override
    public void onDisable() {
        if (falseGodManifestation != null) {
            falseGodManifestation.stop();
        }
        if (influenceEngine != null) {
            influenceEngine.stop();
        }
        if (profileStore != null) {
            profileStore.save();
            profileStore.close();
        }
    }
}
