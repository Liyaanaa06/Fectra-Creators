package net.fectra.fectraCreators.integration;

import net.fectra.fectraCreators.FectraCreators;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.event.node.NodeAddEvent;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class LuckPermsIntegration {

    private final FectraCreators plugin;
    private final LuckPerms luckPerms;

    public LuckPermsIntegration(FectraCreators plugin) {
        this.plugin = plugin;
        this.luckPerms = LuckPermsProvider.get();

        registerEvents();
    }

    private void registerEvents() {
        luckPerms.getEventBus().subscribe(plugin, NodeAddEvent.class, this::onNodeAdd);
    }

    private void onNodeAdd(NodeAddEvent event) {
        if (!event.isUser()) return;

        Node node = event.getNode();

        // Prüfe ob es ein Gruppen-Node ist (InheritanceNode)
        if (node instanceof InheritanceNode inheritanceNode) {
            String groupName = inheritanceNode.getGroupName();

            User user = (User) event.getTarget();

            // Auf dem Main Thread ausführen
            Bukkit.getScheduler().runTask(plugin, () -> {
                Player player = Bukkit.getPlayer(user.getUniqueId());
                if (player != null) {
                    handleRankChange(player, groupName);
                }
            });
        }
    }

    private void handleRankChange(Player player, String rank) {
        if (!plugin.getConfig().getBoolean("rank-rewards.enabled", true)) {
            return;
        }

        // Prüfe ob ein Preis für diesen Rang konfiguriert ist
        int price = plugin.getDatabaseManager().getRankPrice(rank);
        if (price <= 0) {
            return;
        }

        // Verarbeite die Rang-Provision
        plugin.getEarningsManager().processRankReward(
                player.getUniqueId(),
                player.getName(),
                rank
        );

        if (plugin.getConfig().getBoolean("debug.enabled", false)) {
            plugin.getLogger().info("Rang-Änderung erkannt: " + player.getName() + " -> " + rank);
        }
    }

    public LuckPerms getLuckPerms() {
        return luckPerms;
    }
}

