package net.fectra.fectraCreators.manager;

import net.fectra.fectraCreators.FectraCreators;
import net.fectra.fectraCreators.models.CreatorCode;
import net.fectra.fectraCreators.models.Supporter;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

public class CodeManager {

    private final FectraCreators plugin;
    private final Map<UUID, Supporter> supporterCache;
    private final Map<String, CreatorCode> codeCache;

    private int minLength;
    private int maxLength;
    private Pattern allowedCharsPattern;

    public CodeManager(FectraCreators plugin) {
        this.plugin = plugin;
        this.supporterCache = new HashMap<>();
        this.codeCache = new HashMap<>();
        reloadConfig();
        loadFromDatabase();
    }

    public void reloadConfig() {
        minLength = plugin.getConfig().getInt("creator-codes.min-length", 3);
        maxLength = plugin.getConfig().getInt("creator-codes.max-length", 16);
        String pattern = plugin.getConfig().getString("creator-codes.allowed-characters", "^[a-zA-Z0-9_-]+$");
        allowedCharsPattern = Pattern.compile(pattern);
    }

    private void loadFromDatabase() {
        // Lade alle Codes
        for (CreatorCode code : plugin.getDatabaseManager().getAllCreatorCodes()) {
            codeCache.put(code.getCode().toLowerCase(), code);
        }
        plugin.getLogger().info("Geladen: " + codeCache.size() + " Creator-Codes");
    }

    // ========================================
    //    Code Validierung
    // ========================================

    public ValidationResult validateCode(String code) {
        if (code == null || code.isEmpty()) {
            return new ValidationResult(false, getMessage("code-invalid"));
        }

        if (code.length() < minLength) {
            return new ValidationResult(false, getMessage("code-too-short")
                    .replace("{min}", String.valueOf(minLength)));
        }

        if (code.length() > maxLength) {
            return new ValidationResult(false, getMessage("code-too-long")
                    .replace("{max}", String.valueOf(maxLength)));
        }

        if (!allowedCharsPattern.matcher(code).matches()) {
            return new ValidationResult(false, getMessage("code-invalid"));
        }

        return new ValidationResult(true, null);
    }

    // ========================================
    //    Creator Code Verwaltung
    // ========================================

    public boolean createCode(String code, UUID ownerUUID, String ownerName) {
        if (codeExists(code)) {
            return false;
        }

        CreatorCode creatorCode = new CreatorCode(code, ownerUUID, ownerName);
        codeCache.put(code.toLowerCase(), creatorCode);
        plugin.getDatabaseManager().saveCreatorCode(creatorCode);
        return true;
    }

    public boolean deleteCode(String code) {
        if (!codeExists(code)) {
            return false;
        }

        codeCache.remove(code.toLowerCase());
        return plugin.getDatabaseManager().deleteCreatorCode(code);
    }

    public boolean codeExists(String code) {
        return codeCache.containsKey(code.toLowerCase());
    }

    public CreatorCode getCode(String code) {
        return codeCache.get(code.toLowerCase());
    }

    public CreatorCode getCodeByOwner(UUID ownerUUID) {
        return codeCache.values().stream()
                .filter(c -> c.getOwnerUUID().equals(ownerUUID))
                .findFirst()
                .orElse(null);
    }

    public List<CreatorCode> getAllCodes() {
        return List.copyOf(codeCache.values());
    }

    public void assignCode(String code, UUID newOwnerUUID, String newOwnerName) {
        CreatorCode creatorCode = getCode(code);
        if (creatorCode != null) {
            creatorCode.setOwnerUUID(newOwnerUUID);
            creatorCode.setOwnerName(newOwnerName);
            plugin.getDatabaseManager().saveCreatorCode(creatorCode);
        }
    }

    public void setStreamingInfo(String code, String twitchUsername, String youtubeChannelId) {
        CreatorCode creatorCode = getCode(code);
        if (creatorCode != null) {
            creatorCode.setTwitchUsername(twitchUsername);
            creatorCode.setYoutubeChannelId(youtubeChannelId);
            plugin.getDatabaseManager().saveCreatorCode(creatorCode);
        }
    }

    // ========================================
    //    Supporter Verwaltung
    // ========================================

    public boolean activateSupport(Player player, String code) {
        if (!codeExists(code)) {
            return false;
        }

        UUID playerUUID = player.getUniqueId();
        Supporter supporter = getSupporter(playerUUID);

        if (supporter != null && supporter.getSupportedCode() != null) {
            // Spieler unterstützt bereits jemanden
            return false;
        }

        if (supporter == null) {
            supporter = new Supporter(playerUUID, player.getName());
        }

        supporter.setSupportedCode(code);
        supporter.setActivatedAt(System.currentTimeMillis());
        supporter.setLastRenewal(System.currentTimeMillis());
        supporter.startSession();

        supporterCache.put(playerUUID, supporter);
        plugin.getDatabaseManager().saveSupporter(supporter);

        // Erhöhe Supporter-Zähler
        CreatorCode creatorCode = getCode(code);
        if (creatorCode != null) {
            creatorCode.incrementSupporters();
            plugin.getDatabaseManager().saveCreatorCode(creatorCode);
        }

        return true;
    }

    public void deactivateSupport(Player player) {
        UUID playerUUID = player.getUniqueId();
        Supporter supporter = getSupporter(playerUUID);

        if (supporter != null) {
            supporter.endSession();
            supporter.setSupportedCode(null);
            plugin.getDatabaseManager().saveSupporter(supporter);
        }
    }

    public boolean renewSupport(Player player) {
        Supporter supporter = getSupporter(player.getUniqueId());
        if (supporter == null || supporter.getSupportedCode() == null) {
            return false;
        }

        supporter.setLastRenewal(System.currentTimeMillis());
        plugin.getDatabaseManager().saveSupporter(supporter);
        return true;
    }

    public Supporter getSupporter(UUID playerUUID) {
        if (supporterCache.containsKey(playerUUID)) {
            return supporterCache.get(playerUUID);
        }

        Supporter supporter = plugin.getDatabaseManager().getSupporter(playerUUID);
        if (supporter != null) {
            supporterCache.put(playerUUID, supporter);
        }
        return supporter;
    }

    public void startSession(UUID playerUUID) {
        Supporter supporter = getSupporter(playerUUID);
        if (supporter != null && supporter.getSupportedCode() != null) {
            supporter.startSession();
        }
    }

    public void endSession(UUID playerUUID) {
        Supporter supporter = getSupporter(playerUUID);
        if (supporter != null) {
            supporter.endSession();
            plugin.getDatabaseManager().saveSupporter(supporter);
        }
    }

    public List<Supporter> getOnlineSupportersForCode(String code) {
        return plugin.getServer().getOnlinePlayers().stream()
                .map(p -> getSupporter(p.getUniqueId()))
                .filter(s -> s != null && code.equalsIgnoreCase(s.getSupportedCode()))
                .toList();
    }

    // ========================================
    //    Hilfsmethoden
    // ========================================

    private String getMessage(String key) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String message = plugin.getConfig().getString("messages." + key, "Nachricht nicht gefunden: " + key);
        return (prefix + message).replace("&", "§");
    }

    public static class ValidationResult {
        private final boolean valid;
        private final String errorMessage;

        public ValidationResult(boolean valid, String errorMessage) {
            this.valid = valid;
            this.errorMessage = errorMessage;
        }

        public boolean isValid() {
            return valid;
        }

        public String getErrorMessage() {
            return errorMessage;
        }
    }
}

