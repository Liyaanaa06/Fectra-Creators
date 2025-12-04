package net.fectra.fectraCreators;

import net.fectra.fectraCreators.commands.CreatorCommand;
import net.fectra.fectraCreators.commands.CreatorAdminCommand;
import net.fectra.fectraCreators.commands.CreatorPriceCommand;
import net.fectra.fectraCreators.commands.CreatorGUICommand;
import net.fectra.fectraCreators.database.DatabaseManager;
import net.fectra.fectraCreators.integration.LuckPermsIntegration;
import net.fectra.fectraCreators.listeners.PlayerListener;
import net.fectra.fectraCreators.manager.CodeManager;
import net.fectra.fectraCreators.manager.EarningsManager;
import net.fectra.fectraCreators.streaming.StreamingAPIManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class FectraCreators extends JavaPlugin {

    private static FectraCreators instance;
    private DatabaseManager databaseManager;
    private CodeManager codeManager;
    private EarningsManager earningsManager;
    private StreamingAPIManager streamingAPIManager;
    private LuckPermsIntegration luckPermsIntegration;

    @Override
    public void onEnable() {
        instance = this;

        // Konfiguration speichern
        saveDefaultConfig();

        // Datenbank initialisieren
        databaseManager = new DatabaseManager(this);
        databaseManager.initialize();

        // Manager initialisieren
        codeManager = new CodeManager(this);
        earningsManager = new EarningsManager(this);
        streamingAPIManager = new StreamingAPIManager(this);

        // LuckPerms Integration
        if (getServer().getPluginManager().getPlugin("LuckPerms") != null) {
            luckPermsIntegration = new LuckPermsIntegration(this);
            getLogger().info("LuckPerms Integration aktiviert!");
        } else {
            getLogger().warning("LuckPerms nicht gefunden! Rang-Provision wird nicht funktionieren.");
        }

        // Befehle registrieren
        registerCommands();

        // Listener registrieren
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);

        // Tasks starten
        earningsManager.startEarningsTask();
        streamingAPIManager.startLiveCheckTask();

        getLogger().info("Fectra-Creators wurde erfolgreich aktiviert!");
    }

    @Override
    public void onDisable() {
        if (earningsManager != null) {
            earningsManager.stopEarningsTask();
        }
        if (streamingAPIManager != null) {
            streamingAPIManager.stopLiveCheckTask();
        }
        if (databaseManager != null) {
            databaseManager.close();
        }
        getLogger().info("Fectra-Creators wurde deaktiviert!");
    }

    private void registerCommands() {
        getCommand("creator").setExecutor(new CreatorCommand(this));
        getCommand("cradmin").setExecutor(new CreatorAdminCommand(this));
        getCommand("crprice").setExecutor(new CreatorPriceCommand(this));
        getCommand("crgui").setExecutor(new CreatorGUICommand(this));
    }

    public void reloadPluginConfig() {
        reloadConfig();
        codeManager.reloadConfig();
        earningsManager.reloadConfig();
        streamingAPIManager.reloadConfig();
    }

    public static FectraCreators getInstance() {
        return instance;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public CodeManager getCodeManager() {
        return codeManager;
    }

    public EarningsManager getEarningsManager() {
        return earningsManager;
    }

    public StreamingAPIManager getStreamingAPIManager() {
        return streamingAPIManager;
    }

    public LuckPermsIntegration getLuckPermsIntegration() {
        return luckPermsIntegration;
    }
}

