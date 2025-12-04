package net.fectra.fectraCreators.commands;

import net.fectra.fectraCreators.FectraCreators;
import net.fectra.fectraCreators.manager.CodeManager;
import net.fectra.fectraCreators.models.CreatorCode;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public class CreatorAdminCommand implements CommandExecutor, TabCompleter {

    private final FectraCreators plugin;

    public CreatorAdminCommand(FectraCreators plugin) {
        this.plugin = plugin;
        plugin.getCommand("cradmin").setTabCompleter(this);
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
            case "create" -> handleCreate(sender, args);
            case "delete" -> handleDelete(sender, args);
            case "assign" -> handleAssign(sender, args);
            case "info" -> handleInfo(sender, args);
            case "list" -> handleList(sender);
            case "stats" -> handleStats(sender, args);
            case "reload" -> handleReload(sender);
            case "setstream" -> handleSetStream(sender, args);
            case "setlive" -> handleSetLive(sender, args);
            case "help" -> sendHelp(sender);
            default -> sendHelp(sender);
        }

        return true;
    }

    private void handleCreate(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage("§cVerwendung: /cradmin create <code> <spieler>");
            return;
        }

        String code = args[1];
        String playerName = args[2];

        // Validiere Code
        CodeManager.ValidationResult validation = plugin.getCodeManager().validateCode(code);
        if (!validation.isValid()) {
            sender.sendMessage(validation.getErrorMessage());
            return;
        }

        // Prüfe ob Code bereits existiert
        if (plugin.getCodeManager().codeExists(code)) {
            sender.sendMessage(getMessage("code-exists"));
            return;
        }

        // Finde Spieler
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            sender.sendMessage("§cDieser Spieler wurde nicht gefunden!");
            return;
        }

        // Erstelle Code
        if (plugin.getCodeManager().createCode(code, target.getUniqueId(), target.getName())) {
            sender.sendMessage(getMessage("code-created").replace("{code}", code));

            // Benachrichtige den Spieler wenn online
            if (target.isOnline()) {
                ((Player) target).sendMessage("§a§lDu hast einen Creator-Code erhalten: §e" + code);
            }
        }
    }

    private void handleDelete(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§cVerwendung: /cradmin delete <code>");
            return;
        }

        String code = args[1];

        if (!plugin.getCodeManager().codeExists(code)) {
            sender.sendMessage(getMessage("code-not-found"));
            return;
        }

        if (plugin.getCodeManager().deleteCode(code)) {
            sender.sendMessage(getMessage("code-deleted").replace("{code}", code));
        }
    }

    private void handleAssign(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage("§cVerwendung: /cradmin assign <code> <spieler>");
            return;
        }

        String code = args[1];
        String playerName = args[2];

        if (!plugin.getCodeManager().codeExists(code)) {
            sender.sendMessage(getMessage("code-not-found"));
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            sender.sendMessage("§cDieser Spieler wurde nicht gefunden!");
            return;
        }

        plugin.getCodeManager().assignCode(code, target.getUniqueId(), target.getName());
        sender.sendMessage("§aCode §e" + code + " §awurde §e" + target.getName() + " §azugewiesen!");
    }

    private void handleInfo(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§cVerwendung: /cradmin info <code>");
            return;
        }

        String code = args[1];
        CreatorCode creatorCode = plugin.getCodeManager().getCode(code);

        if (creatorCode == null) {
            sender.sendMessage(getMessage("code-not-found"));
            return;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm");

        sender.sendMessage("§6=== Creator-Code Info: §e" + code + " §6===");
        sender.sendMessage("§eInhaber: §f" + creatorCode.getOwnerName());
        sender.sendMessage("§eUUID: §7" + creatorCode.getOwnerUUID());
        sender.sendMessage("§eErstellt: §f" + sdf.format(new Date(creatorCode.getCreatedAt())));
        sender.sendMessage("§eEinnahmen: §f" + formatCents(creatorCode.getTotalEarnings()));
        sender.sendMessage("§eGesamte Supporter: §f" + creatorCode.getTotalSupporters());
        sender.sendMessage("§eAktuelle Supporter: §f" + plugin.getDatabaseManager().getSupporterCount(code));
        sender.sendMessage("§eStatus: " + (creatorCode.isActive() ? "§aAktiv" : "§cInaktiv"));

        // Streaming Info
        if (creatorCode.getTwitchUsername() != null) {
            sender.sendMessage("§eTwitch: §f" + creatorCode.getTwitchUsername());
        }
        if (creatorCode.getYoutubeChannelId() != null) {
            sender.sendMessage("§eYouTube: §f" + creatorCode.getYoutubeChannelId());
        }

        boolean isLive = plugin.getStreamingAPIManager().isCreatorLive(creatorCode);
        sender.sendMessage("§eLive Status: " + (isLive ? "§a● LIVE" : "§7○ Offline"));
    }

    private void handleList(CommandSender sender) {
        List<CreatorCode> codes = plugin.getCodeManager().getAllCodes();

        sender.sendMessage("§6=== Alle Creator-Codes (" + codes.size() + ") ===");

        if (codes.isEmpty()) {
            sender.sendMessage("§7Keine Creator-Codes vorhanden.");
            return;
        }

        for (CreatorCode code : codes) {
            String status = code.isActive() ? "§a●" : "§c●";
            boolean isLive = plugin.getStreamingAPIManager().isCreatorLive(code);
            String liveStatus = isLive ? " §a[LIVE]" : "";

            sender.sendMessage(status + " §e" + code.getCode() + " §7- §f" + code.getOwnerName() +
                    " §7(" + formatCents(code.getTotalEarnings()) + ")" + liveStatus);
        }
    }

    private void handleStats(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§cVerwendung: /cradmin stats <code>");
            return;
        }

        String code = args[1];
        CreatorCode creatorCode = plugin.getCodeManager().getCode(code);

        if (creatorCode == null) {
            sender.sendMessage(getMessage("code-not-found"));
            return;
        }

        sender.sendMessage("§6=== Statistiken: §e" + code + " §6===");
        sender.sendMessage("§eGesamteinnahmen: §f" + formatCents(creatorCode.getTotalEarnings()));
        sender.sendMessage("§eGesamte Supporter: §f" + creatorCode.getTotalSupporters());
        sender.sendMessage("§eAktuelle Supporter: §f" + plugin.getDatabaseManager().getSupporterCount(code));

        // Online Supporter
        var onlineSupporters = plugin.getCodeManager().getOnlineSupportersForCode(code);
        sender.sendMessage("§eOnline Supporter: §f" + onlineSupporters.size());

        if (!onlineSupporters.isEmpty()) {
            StringBuilder names = new StringBuilder();
            for (var supporter : onlineSupporters) {
                if (names.length() > 0) names.append(", ");
                names.append(supporter.getPlayerName());
            }
            sender.sendMessage("§7  " + names);
        }
    }

    private void handleReload(CommandSender sender) {
        plugin.reloadPluginConfig();
        sender.sendMessage(getMessage("reload-success"));
    }

    private void handleSetStream(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage("§cVerwendung: /cradmin setstream <code> <twitch|youtube> <username/id>");
            return;
        }

        String code = args[1];
        String platform = args[2].toLowerCase();
        String value = args[3];

        if (!plugin.getCodeManager().codeExists(code)) {
            sender.sendMessage(getMessage("code-not-found"));
            return;
        }

        CreatorCode creatorCode = plugin.getCodeManager().getCode(code);

        if (platform.equals("twitch")) {
            plugin.getCodeManager().setStreamingInfo(code, value, creatorCode.getYoutubeChannelId());
            sender.sendMessage("§aTwitch-Username für §e" + code + " §agesetzt: §f" + value);
        } else if (platform.equals("youtube")) {
            plugin.getCodeManager().setStreamingInfo(code, creatorCode.getTwitchUsername(), value);
            sender.sendMessage("§aYouTube-Channel-ID für §e" + code + " §agesetzt: §f" + value);
        } else {
            sender.sendMessage("§cUnbekannte Plattform! Verwende: twitch oder youtube");
        }
    }

    private void handleSetLive(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage("§cVerwendung: /cradmin setlive <code> <true|false>");
            return;
        }

        String code = args[1];
        boolean live = Boolean.parseBoolean(args[2]);

        if (!plugin.getCodeManager().codeExists(code)) {
            sender.sendMessage(getMessage("code-not-found"));
            return;
        }

        plugin.getStreamingAPIManager().setCreatorLive(code, live);
        sender.sendMessage("§aLive-Status für §e" + code + " §aauf §f" + live + " §agesetzt!");
    }

    private void sendHelp(CommandSender sender) {
        List<String> help = plugin.getConfig().getStringList("help.admin");
        for (String line : help) {
            sender.sendMessage(line.replace("&", "§"));
        }
        sender.sendMessage("§e/cradmin setstream <code> <twitch|youtube> <value> §7- Stream-Info setzen");
        sender.sendMessage("§e/cradmin setlive <code> <true|false> §7- Live-Status manuell setzen (Debug)");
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
            completions.addAll(List.of("create", "delete", "assign", "info", "list",
                    "stats", "reload", "setstream", "setlive", "help"));
        } else if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "delete", "info", "stats", "assign", "setstream", "setlive" -> {
                    for (CreatorCode code : plugin.getCodeManager().getAllCodes()) {
                        completions.add(code.getCode());
                    }
                }
                case "create" -> {
                    // Keine Vorschläge für neuen Code
                }
            }
        } else if (args.length == 3) {
            switch (args[0].toLowerCase()) {
                case "create", "assign" -> {
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        completions.add(p.getName());
                    }
                }
                case "setstream" -> {
                    completions.addAll(List.of("twitch", "youtube"));
                }
                case "setlive" -> {
                    completions.addAll(List.of("true", "false"));
                }
            }
        }

        return completions.stream()
                .filter(s -> s.toLowerCase().startsWith(args[args.length - 1].toLowerCase()))
                .toList();
    }
}

