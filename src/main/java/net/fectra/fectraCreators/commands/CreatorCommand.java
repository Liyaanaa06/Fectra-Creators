package net.fectra.fectraCreators.commands;

import net.fectra.fectraCreators.FectraCreators;
import net.fectra.fectraCreators.manager.CodeManager;
import net.fectra.fectraCreators.models.CreatorCode;
import net.fectra.fectraCreators.models.Supporter;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class CreatorCommand implements CommandExecutor, TabCompleter {

    private final FectraCreators plugin;

    public CreatorCommand(FectraCreators plugin) {
        this.plugin = plugin;
        plugin.getCommand("creator").setTabCompleter(this);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                            @NotNull String label, @NotNull String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage(getMessage("player-only"));
            return true;
        }

        if (args.length == 0) {
            sendHelp(player);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "use" -> handleUse(player, args);
            case "stop" -> handleStop(player);
            case "renew" -> handleRenew(player);
            case "info" -> handleInfo(player);
            case "list" -> handleList(player);
            case "help" -> sendHelp(player);
            default -> sendHelp(player);
        }

        return true;
    }

    private void handleUse(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(getMessage("code-invalid"));
            return;
        }

        String code = args[1];
        CodeManager codeManager = plugin.getCodeManager();

        // Validiere Code
        CodeManager.ValidationResult validation = codeManager.validateCode(code);
        if (!validation.isValid()) {
            player.sendMessage(validation.getErrorMessage());
            return;
        }

        // Prüfe ob Code existiert
        if (!codeManager.codeExists(code)) {
            player.sendMessage(getMessage("code-not-found"));
            return;
        }

        // Prüfe ob Spieler bereits jemanden unterstützt
        Supporter supporter = codeManager.getSupporter(player.getUniqueId());
        if (supporter != null && supporter.getSupportedCode() != null) {
            player.sendMessage(getMessage("already-supporting"));
            return;
        }

        // Aktiviere Support
        if (codeManager.activateSupport(player, code)) {
            CreatorCode creatorCode = codeManager.getCode(code);
            String message = getMessage("code-activated")
                    .replace("{code}", code)
                    .replace("{creator}", creatorCode.getOwnerName());
            player.sendMessage(message);

            // Benachrichtige Creator
            var creator = plugin.getServer().getPlayer(creatorCode.getOwnerUUID());
            if (creator != null) {
                creator.sendMessage(getMessage("supporter-joined")
                        .replace("{player}", player.getName()));
            }
        }
    }

    private void handleStop(Player player) {
        Supporter supporter = plugin.getCodeManager().getSupporter(player.getUniqueId());
        if (supporter == null || supporter.getSupportedCode() == null) {
            player.sendMessage(getMessage("code-not-found"));
            return;
        }

        plugin.getCodeManager().deactivateSupport(player);
        player.sendMessage(getMessage("code-deactivated"));
    }

    private void handleRenew(Player player) {
        Supporter supporter = plugin.getCodeManager().getSupporter(player.getUniqueId());
        if (supporter == null || supporter.getSupportedCode() == null) {
            player.sendMessage(getMessage("code-not-found"));
            return;
        }

        int daysUntilRenewal = plugin.getConfig().getInt("renewal.days-until-renewal", 3);

        // Prüfe ob Erneuerung benötigt wird
        if (!supporter.needsRenewal(daysUntilRenewal)) {
            long timeLeft = supporter.getTimeUntilRenewal(daysUntilRenewal);
            long hoursLeft = timeLeft / (60 * 60 * 1000);
            player.sendMessage("§eDein Code muss noch nicht erneuert werden. " +
                    "Verbleibende Zeit: " + hoursLeft + " Stunden");
            return;
        }

        if (plugin.getCodeManager().renewSupport(player)) {
            // Belohnung geben
            if (plugin.getConfig().getBoolean("renewal.reward.enabled", true)) {
                String itemName = plugin.getConfig().getString("renewal.reward.item", "DIAMOND");
                int amount = plugin.getConfig().getInt("renewal.reward.amount", 1);

                try {
                    Material material = Material.valueOf(itemName.toUpperCase());
                    ItemStack reward = new ItemStack(material, amount);
                    player.getInventory().addItem(reward);

                    String rewardMessage = plugin.getConfig().getString("renewal.reward.message",
                            "&a✓ Code erneuert und Belohnung erhalten!");
                    player.sendMessage(rewardMessage.replace("&", "§"));
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Ungültiges Belohnungs-Item: " + itemName);
                }
            }

            String message = getMessage("code-renewed")
                    .replace("{days}", String.valueOf(daysUntilRenewal));
            player.sendMessage(message);
        }
    }

    private void handleInfo(Player player) {
        Supporter supporter = plugin.getCodeManager().getSupporter(player.getUniqueId());

        player.sendMessage("§6=== Deine Creator-Code Info ===");

        if (supporter == null || supporter.getSupportedCode() == null) {
            player.sendMessage("§7Du unterstützt aktuell keinen Creator.");
            player.sendMessage("§eNutze §f/creator use <code> §eum einen Creator zu unterstützen!");
            return;
        }

        CreatorCode code = plugin.getCodeManager().getCode(supporter.getSupportedCode());
        if (code != null) {
            player.sendMessage("§eAktiver Code: §f" + code.getCode());
            player.sendMessage("§eCreator: §f" + code.getOwnerName());

            int daysUntilRenewal = plugin.getConfig().getInt("renewal.days-until-renewal", 3);
            long timeLeft = supporter.getTimeUntilRenewal(daysUntilRenewal);
            long hoursLeft = timeLeft / (60 * 60 * 1000);

            if (hoursLeft > 0) {
                player.sendMessage("§eErneuerung in: §f" + hoursLeft + " Stunden");
            } else {
                player.sendMessage("§c⚠ Erneuerung erforderlich! Nutze /creator renew");
            }

            // Live Status
            boolean isLive = plugin.getStreamingAPIManager().isCreatorLive(code);
            player.sendMessage("§eCreator Status: " + (isLive ? "§a● LIVE" : "§7○ Offline"));
        }
    }

    private void handleList(Player player) {
        List<CreatorCode> codes = plugin.getCodeManager().getAllCodes();

        player.sendMessage("§6=== Alle Creator-Codes ===");

        if (codes.isEmpty()) {
            player.sendMessage("§7Es gibt noch keine Creator-Codes.");
            return;
        }

        for (CreatorCode code : codes) {
            if (!code.isActive()) continue;

            boolean isLive = plugin.getStreamingAPIManager().isCreatorLive(code);
            int supporters = plugin.getDatabaseManager().getSupporterCount(code.getCode());

            String status = isLive ? "§a● LIVE" : "§7○";
            player.sendMessage(status + " §e" + code.getCode() + " §7(" + code.getOwnerName() +
                    ") - §f" + supporters + " Supporter");
        }
    }

    private void sendHelp(Player player) {
        List<String> help = plugin.getConfig().getStringList("help.user");
        for (String line : help) {
            player.sendMessage(line.replace("&", "§"));
        }
    }

    private String getMessage(String key) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String message = plugin.getConfig().getString("messages." + key, "Nachricht nicht gefunden: " + key);
        return (prefix + message).replace("&", "§");
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                       @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            completions.add("use");
            completions.add("stop");
            completions.add("renew");
            completions.add("info");
            completions.add("list");
            completions.add("help");
        } else if (args.length == 2 && args[0].equalsIgnoreCase("use")) {
            // Zeige alle verfügbaren Codes
            for (CreatorCode code : plugin.getCodeManager().getAllCodes()) {
                if (code.isActive()) {
                    completions.add(code.getCode());
                }
            }
        }

        return completions.stream()
                .filter(s -> s.toLowerCase().startsWith(args[args.length - 1].toLowerCase()))
                .toList();
    }
}

