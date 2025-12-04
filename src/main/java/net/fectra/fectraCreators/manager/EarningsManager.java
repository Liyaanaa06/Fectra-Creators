package net.fectra.fectraCreators.manager;

import net.fectra.fectraCreators.FectraCreators;
import net.fectra.fectraCreators.models.CreatorCode;
import net.fectra.fectraCreators.models.Supporter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.UUID;

public class EarningsManager {

    private final FectraCreators plugin;
    private BukkitTask earningsTask;

    private double centsPerHour;
    private int checkInterval;
    private int minOnlineTime;

    public EarningsManager(FectraCreators plugin) {
        this.plugin = plugin;
        reloadConfig();
    }

    public void reloadConfig() {
        centsPerHour = plugin.getConfig().getDouble("earnings.cents-per-hour", 0.5);
        checkInterval = plugin.getConfig().getInt("earnings.check-interval", 60);
        minOnlineTime = plugin.getConfig().getInt("earnings.min-online-time", 5);
    }

    public void startEarningsTask() {
        if (earningsTask != null) {
            earningsTask.cancel();
        }

        // Berechne Cent pro Intervall
        // centsPerHour / 60 * (checkInterval / 60) = cents pro Check
        double centsPerCheck = centsPerHour * (checkInterval / 3600.0);

        earningsTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            processEarnings(centsPerCheck);
        }, checkInterval * 20L, checkInterval * 20L);

        plugin.getLogger().info("Earnings Task gestartet (Intervall: " + checkInterval + "s)");
    }

    public void stopEarningsTask() {
        if (earningsTask != null) {
            earningsTask.cancel();
            earningsTask = null;
        }
    }

    private void processEarnings(double centsPerCheck) {
        for (CreatorCode code : plugin.getCodeManager().getAllCodes()) {
            if (!code.isActive()) continue;

            // Prüfe ob Creator live ist
            boolean isLive = plugin.getStreamingAPIManager().isCreatorLive(code);
            if (!isLive) continue;

            // Hole alle online Supporter
            List<Supporter> supporters = plugin.getCodeManager().getOnlineSupportersForCode(code.getCode());
            if (supporters.isEmpty()) continue;

            int validSupporters = 0;
            for (Supporter supporter : supporters) {
                // Prüfe Mindest-Online-Zeit
                long sessionTime = System.currentTimeMillis() - supporter.getSessionStartTime();
                if (sessionTime >= minOnlineTime * 60 * 1000L) {
                    validSupporters++;

                    // Debug Logging
                    if (plugin.getConfig().getBoolean("debug.log-earnings", false)) {
                        plugin.getLogger().info("Supporter " + supporter.getPlayerName() +
                                " ist online für Code " + code.getCode());
                    }
                }
            }

            if (validSupporters > 0) {
                // Berechne Einnahmen
                long totalCents = Math.round(centsPerCheck * validSupporters * 100) / 100;

                if (totalCents > 0) {
                    // Aktualisiere Einnahmen
                    code.addEarnings(totalCents);
                    plugin.getDatabaseManager().saveCreatorCode(code);

                    // Protokolliere Einnahmen
                    plugin.getDatabaseManager().logEarnings(
                            code.getCode(),
                            totalCents,
                            "ONLINE_SUPPORT",
                            null
                    );

                    // Benachrichtige Creator (auf dem Main Thread)
                    final int finalSupporterCount = validSupporters;
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        notifyCreator(code, totalCents, finalSupporterCount);
                    });
                }
            }
        }
    }

    private void notifyCreator(CreatorCode code, long cents, int supporterCount) {
        Player creator = Bukkit.getPlayer(code.getOwnerUUID());
        if (creator != null && creator.isOnline()) {
            String message = getMessage("earnings-notification")
                    .replace("{amount}", formatCents(cents))
                    .replace("{supporter}", String.valueOf(supporterCount) + " Supporter");
            creator.sendMessage(message);
        }
    }

    /**
     * Verarbeitet eine Rang-Provision
     */
    public void processRankReward(UUID buyerUUID, String buyerName, String rank) {
        if (!plugin.getConfig().getBoolean("rank-rewards.enabled", true)) {
            return;
        }

        // Hole Supporter-Info
        Supporter supporter = plugin.getCodeManager().getSupporter(buyerUUID);
        if (supporter == null || supporter.getSupportedCode() == null) {
            return; // Kein aktiver Support
        }

        // Hole Creator-Code
        CreatorCode code = plugin.getCodeManager().getCode(supporter.getSupportedCode());
        if (code == null || !code.isActive()) {
            return;
        }

        // Hole Preis und Prozentsatz
        int priceCents = plugin.getDatabaseManager().getRankPrice(rank);
        if (priceCents <= 0) {
            return; // Kein Preis konfiguriert
        }

        double percentage = plugin.getDatabaseManager().getRankPercentage(rank);
        long rewardCents = Math.round(priceCents * (percentage / 100.0));

        if (rewardCents > 0) {
            // Aktualisiere Einnahmen
            code.addEarnings(rewardCents);
            plugin.getDatabaseManager().saveCreatorCode(code);

            // Protokolliere
            plugin.getDatabaseManager().logEarnings(
                    code.getCode(),
                    rewardCents,
                    "RANK_PURCHASE:" + rank,
                    buyerUUID
            );

            // Benachrichtige Creator
            Player creator = Bukkit.getPlayer(code.getOwnerUUID());
            if (creator != null && creator.isOnline()) {
                String message = getMessage("rank-reward")
                        .replace("{amount}", formatCents(rewardCents))
                        .replace("{player}", buyerName)
                        .replace("{rank}", rank);
                creator.sendMessage(message);
            }

            if (plugin.getConfig().getBoolean("debug.log-earnings", false)) {
                plugin.getLogger().info("Rang-Provision: " + code.getCode() +
                        " erhält " + rewardCents + " Cent für " + rank + " Kauf von " + buyerName);
            }
        }
    }

    private String formatCents(long cents) {
        if (cents >= 100) {
            return String.format("%.2f€", cents / 100.0);
        }
        return cents + " Cent";
    }

    private String getMessage(String key) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String message = plugin.getConfig().getString("messages." + key, "Nachricht nicht gefunden: " + key);
        return (prefix + message).replace("&", "§");
    }
}

