package net.fectra.fectraCreators.listeners;

import net.fectra.fectraCreators.FectraCreators;
import net.fectra.fectraCreators.models.Supporter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerListener implements Listener {

    private final FectraCreators plugin;

    public PlayerListener(FectraCreators plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        // Starte Session wenn Spieler einen Code unterstützt
        plugin.getCodeManager().startSession(player.getUniqueId());

        // Prüfe auf abgelaufenen Code
        Supporter supporter = plugin.getCodeManager().getSupporter(player.getUniqueId());
        if (supporter != null && supporter.getSupportedCode() != null) {
            int daysUntilRenewal = plugin.getConfig().getInt("renewal.days-until-renewal", 3);
            int warningHours = plugin.getConfig().getInt("renewal.warning-hours-before", 24);

            if (supporter.needsRenewal(daysUntilRenewal)) {
                // Code ist abgelaufen
                player.sendMessage(getMessage("code-expired"));
            } else {
                // Warnung wenn bald abläuft
                long timeLeft = supporter.getTimeUntilRenewal(daysUntilRenewal);
                long hoursLeft = timeLeft / (60 * 60 * 1000);

                if (hoursLeft <= warningHours) {
                    player.sendMessage(getMessage("code-expiring-soon")
                            .replace("{hours}", String.valueOf(hoursLeft)));
                }
            }

            // Benachrichtige Creator
            var creatorCode = plugin.getCodeManager().getCode(supporter.getSupportedCode());
            if (creatorCode != null) {
                var creator = plugin.getServer().getPlayer(creatorCode.getOwnerUUID());
                if (creator != null && creator.isOnline()) {
                    creator.sendMessage(getMessage("supporter-joined")
                            .replace("{player}", player.getName()));
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();

        // Beende Session und speichere Online-Zeit
        plugin.getCodeManager().endSession(player.getUniqueId());
    }

    private String getMessage(String key) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String message = plugin.getConfig().getString("messages." + key, "Nachricht nicht gefunden: " + key);
        return (prefix + message).replace("&", "§");
    }
}

