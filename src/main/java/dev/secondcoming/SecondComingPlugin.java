package dev.secondcoming;

import dev.secondcoming.discovery.DiscoveryGenerator;
import dev.secondcoming.forgotten.ForgottenLandDataStore;
import dev.secondcoming.forgotten.ForgottenLandDeathProtection;
import dev.secondcoming.forgotten.ForgottenLandEntityRules;
import dev.secondcoming.forgotten.ForgottenLandGatewayGenerator;
import dev.secondcoming.forgotten.ForgottenLandGenerationProtection;
import dev.secondcoming.forgotten.ForgottenLandGatewayListener;
import dev.secondcoming.forgotten.ForgottenLandLandmarkGenerator;
import dev.secondcoming.forgotten.ForgottenLandService;
import dev.secondcoming.forgotten.ForgottenLandStructureGenerator;
import dev.secondcoming.forgotten.ForgottenLandUndergroundGenerator;
import dev.secondcoming.forgotten.TrueGodManifestation;
import dev.secondcoming.influence.InfluenceEngine;
import dev.secondcoming.manifestation.FalseGodManifestation;
import dev.secondcoming.manifestation.StalkingManifestation;
import dev.secondcoming.storage.PlayerProfileStore;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

public final class SecondComingPlugin extends JavaPlugin {
    private PlayerProfileStore profileStore;
    private ForgottenLandDataStore forgottenLandDataStore;
    private ForgottenLandService forgottenLand;
    private TrueGodManifestation trueGodManifestation;
    private InfluenceEngine influenceEngine;
    private FalseGodManifestation falseGodManifestation;
    private StalkingManifestation stalkingManifestation;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        profileStore = new PlayerProfileStore(this);
        try {
            profileStore.load();
            forgottenLandDataStore = new ForgottenLandDataStore(
                new File(getDataFolder(), "secondcoming.db"),
                getLogger()
            );
            forgottenLandDataStore.load();
        } catch (Exception exception) {
            getLogger().severe("Could not initialize persistent plugin storage: " + exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        forgottenLand = new ForgottenLandService(this);
        try {
            forgottenLand.load();
        } catch (IllegalStateException exception) {
            getLogger().severe(exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        ForgottenLandGenerationProtection generationProtection = new ForgottenLandGenerationProtection(this);
        getServer().getPluginManager().registerEvents(generationProtection, this);
        getServer().getPluginManager().registerEvents(new ForgottenLandDeathProtection(
            this, forgottenLandDataStore, ForgottenLandService.WORLD_NAME
        ), this);
        ForgottenLandEntityRules entityRules = new ForgottenLandEntityRules(this, forgottenLand);
        getServer().getPluginManager().registerEvents(entityRules, this);
        entityRules.enforceLoadedChunks();
        getServer().getPluginManager().registerEvents(new ForgottenLandStructureGenerator(this, forgottenLand, generationProtection), this);
        getServer().getPluginManager().registerEvents(new ForgottenLandLandmarkGenerator(this, forgottenLand, generationProtection), this);
        getServer().getPluginManager().registerEvents(new ForgottenLandUndergroundGenerator(this, forgottenLand, generationProtection), this);
        getServer().getPluginManager().registerEvents(new ForgottenLandGatewayGenerator(
            this, forgottenLand, forgottenLandDataStore, generationProtection
        ), this);
        getServer().getPluginManager().registerEvents(new ForgottenLandGatewayListener(
            this, forgottenLand, forgottenLandDataStore
        ), this);
        trueGodManifestation = new TrueGodManifestation(this, forgottenLand, forgottenLandDataStore);
        trueGodManifestation.start();

        influenceEngine = new InfluenceEngine(this, profileStore);
        influenceEngine.start();

        getServer().getPluginManager().registerEvents(new DiscoveryGenerator(this, generationProtection), this);

        falseGodManifestation = new FalseGodManifestation(this, profileStore, influenceEngine);
        falseGodManifestation.start();

        stalkingManifestation = new StalkingManifestation(this, profileStore, influenceEngine);
        stalkingManifestation.start();

        long saveTicks = Math.max(1L, getConfig().getLong("storage.save-interval-minutes", 5L)) * 1200L;
        getServer().getScheduler().runTaskTimer(this, profileStore::save, saveTicks, saveTicks);
    }

    @Override
    public void onDisable() {
        if (stalkingManifestation != null) {
            stalkingManifestation.stop();
        }
        if (falseGodManifestation != null) {
            falseGodManifestation.stop();
        }
        if (influenceEngine != null) {
            influenceEngine.stop();
        }
        if (trueGodManifestation != null) {
            trueGodManifestation.stop();
        }
        if (profileStore != null) {
            profileStore.save();
            profileStore.close();
        }
        if (forgottenLandDataStore != null) {
            forgottenLandDataStore.close();
        }
        if (forgottenLand != null && forgottenLand.world() != null) {
            forgottenLand.world().save();
        }
    }
}
