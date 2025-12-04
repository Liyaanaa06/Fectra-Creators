package net.fectra.fectraCreators.commands;

import net.fectra.fectraCreators.FectraCreators;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CreatorPriceCommand implements CommandExecutor, TabCompleter {

    private final FectraCreators plugin;

    public CreatorPriceCommand(FectraCreators plugin) {
        this.plugin = plugin;
        plugin.getCommand("crprice").setTabCompleter(this);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                            @NotNull String label, @NotNull String[] args) {

        if (!sender.hasPermission("fectracreators.admin")) {
            sender.sendMessage(getMessage("no-permission"));
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "set" -> handleSet(sender, args);
            case "remove" -> handleRemove(sender, args);
            case "list" -> handleList(sender);
            case "help" -> sendHelp(sender);
            default -> sendHelp(sender);
        }

        return true;
    }

    /**
     * /crprice set <rang> <preis> [prozentsatz]
     * Setzt den Preis (in Cent) und optional den Prozentsatz für einen Rang
     */
    private void handleSet(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage("§cVerwendung: /crprice set <rang> <preis> [prozentsatz]");
            sender.sendMessage("§7Beispiel: /crprice set vip 500");
            sender.sendMessage("§7Beispiel: /crprice set mvp 2000 7.5");
            return;
        }

        String rank = args[1].toLowerCase();

        // Parse Preis
        int priceCents;
        try {
            priceCents = Integer.parseInt(args[2]);
            if (priceCents < 0) {
                sender.sendMessage(getMessage("price-invalid"));
                return;
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(getMessage("price-invalid"));
            return;
        }

        // Parse optionalen Prozentsatz
        Double percentage = null;
        if (args.length >= 4) {
            try {
                percentage = Double.parseDouble(args[3]);
                if (percentage < 0 || percentage > 100) {
                    sender.sendMessage("§cProzentsatz muss zwischen 0 und 100 liegen!");
                    return;
                }
            } catch (NumberFormatException e) {
                sender.sendMessage("§cUngültiger Prozentsatz!");
                return;
            }
        }

        // Speichere in der Datenbank
        plugin.getDatabaseManager().setRankPrice(rank, priceCents, percentage);

        String message = getMessage("price-set")
                .replace("{rank}", rank)
                .replace("{price}", String.valueOf(priceCents));
        sender.sendMessage(message);

        if (percentage != null) {
            sender.sendMessage("§eProzentsatz: §f" + percentage + "%");
        } else {
            double defaultPercentage = plugin.getConfig().getDouble("rank-rewards.default-percentage", 5.0);
            sender.sendMessage("§eVerwendeter Prozentsatz: §f" + defaultPercentage + "% §7(Standard)");
        }

        // Zeige Vorschau der Provision
        double actualPercentage = percentage != null ? percentage :
                plugin.getConfig().getDouble("rank-rewards.default-percentage", 5.0);
        long provision = Math.round(priceCents * (actualPercentage / 100.0));
        sender.sendMessage("§eProvision pro Kauf: §f" + formatCents(provision));
    }

    /**
     * /crprice remove <rang>
     * Entfernt einen Rang-Preis
     */
    private void handleRemove(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§cVerwendung: /crprice remove <rang>");
            return;
        }

        String rank = args[1].toLowerCase();
        plugin.getDatabaseManager().removeRankPrice(rank);

        sender.sendMessage(getMessage("price-removed").replace("{rank}", rank));
    }

    /**
     * /crprice list
     * Zeigt alle konfigurierten Preise
     */
    private void handleList(CommandSender sender) {
        sender.sendMessage(getMessage("price-list-header"));

        // Hole alle Preise aus der Datenbank
        Map<String, int[]> dbPrices = plugin.getDatabaseManager().getAllRankPrices();

        // Hole alle Preise aus der Config
        var configSection = plugin.getConfig().getConfigurationSection("rank-rewards.prices");
        double defaultPercentage = plugin.getConfig().getDouble("rank-rewards.default-percentage", 5.0);

        if (dbPrices.isEmpty() && (configSection == null || configSection.getKeys(false).isEmpty())) {
            sender.sendMessage("§7Keine Rang-Preise konfiguriert.");
            sender.sendMessage("§eVerwende §f/crprice set <rang> <preis> §eum einen Preis festzulegen.");
            return;
        }

        // Zeige Datenbank-Preise
        for (Map.Entry<String, int[]> entry : dbPrices.entrySet()) {
            String rank = entry.getKey();
            int price = entry.getValue()[0];
            double percentage = entry.getValue()[1] / 100.0;
            if (percentage <= 0) {
                percentage = plugin.getConfig().getDouble("rank-rewards.percentages." + rank, defaultPercentage);
            }

            long provision = Math.round(price * (percentage / 100.0));

            String message = getMessage("price-list-entry")
                    .replace("{rank}", rank)
                    .replace("{price}", String.valueOf(price))
                    .replace("{percentage}", String.valueOf(percentage));
            sender.sendMessage(message + " §7→ §aProvision: " + formatCents(provision));
        }

        // Zeige Config-Preise die nicht in der DB sind
        if (configSection != null) {
            for (String rank : configSection.getKeys(false)) {
                if (!dbPrices.containsKey(rank.toLowerCase())) {
                    int price = configSection.getInt(rank);
                    double percentage = plugin.getConfig().getDouble("rank-rewards.percentages." + rank, defaultPercentage);
                    long provision = Math.round(price * (percentage / 100.0));

                    String message = getMessage("price-list-entry")
                            .replace("{rank}", rank)
                            .replace("{price}", String.valueOf(price))
                            .replace("{percentage}", String.valueOf(percentage));
                    sender.sendMessage(message + " §7→ §aProvision: " + formatCents(provision) + " §7(Config)");
                }
            }
        }

        sender.sendMessage("§7");
        sender.sendMessage("§eStandard-Prozentsatz: §f" + defaultPercentage + "%");
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§6=== Rang-Preis Befehle ===");
        sender.sendMessage("§e/crprice set <rang> <preis> [prozent] §7- Preis setzen");
        sender.sendMessage("§e/crprice remove <rang> §7- Preis entfernen");
        sender.sendMessage("§e/crprice list §7- Alle Preise anzeigen");
        sender.sendMessage("§7");
        sender.sendMessage("§7Preise werden in Cent angegeben.");
        sender.sendMessage("§7Beispiel: 500 = 5.00€");
    }

    private String getMessage(String key) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String message = plugin.getConfig().getString("messages." + key, "Nachricht nicht gefunden: " + key);
        return (prefix + message).replace("&", "§");
    }

    private String formatCents(long cents) {
        if (cents >= 100) {
            return String.format("%.2f€", cents / 100.0);
        }
        return cents + " Cent";
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                       @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();

        if (!sender.hasPermission("fectracreators.admin")) {
            return completions;
        }

        if (args.length == 1) {
            completions.addAll(List.of("set", "remove", "list", "help"));
        } else if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "set", "remove" -> {
                    // Zeige bekannte Ränge aus der Config
                    var configSection = plugin.getConfig().getConfigurationSection("rank-rewards.prices");
                    if (configSection != null) {
                        completions.addAll(configSection.getKeys(false));
                    }
                    // Füge typische Ränge hinzu
                    completions.addAll(List.of("vip", "vip_plus", "mvp", "mvp_plus",
                            "legend", "titan", "supreme", "default", "member", "premium"));
                }
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("set")) {
            // Beispielpreise
            completions.addAll(List.of("100", "250", "500", "1000", "2000", "5000", "10000"));
        } else if (args.length == 4 && args[0].equalsIgnoreCase("set")) {
            // Beispiel-Prozentsätze
            completions.addAll(List.of("5.0", "7.5", "10.0", "12.5", "15.0", "20.0"));
        }

        return completions.stream()
                .filter(s -> s.toLowerCase().startsWith(args[args.length - 1].toLowerCase()))
                .distinct()
                .toList();
    }
}

