package net.fectra.fectraCreators.commands;

import net.fectra.fectraCreators.FectraCreators;
import net.fectra.fectraCreators.gui.AdminGUI;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class CreatorGUICommand implements CommandExecutor {

    private final FectraCreators plugin;

    public CreatorGUICommand(FectraCreators plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                            @NotNull String label, @NotNull String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage(getMessage("player-only"));
            return true;
        }

        if (!player.hasPermission("fectracreators.admin")) {
            player.sendMessage(getMessage("no-permission"));
            return true;
        }

        new AdminGUI(plugin, player).open();
        return true;
    }

    private String getMessage(String key) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String message = plugin.getConfig().getString("messages." + key, "Nachricht nicht gefunden: " + key);
        return (prefix + message).replace("&", "§");
    }
}

