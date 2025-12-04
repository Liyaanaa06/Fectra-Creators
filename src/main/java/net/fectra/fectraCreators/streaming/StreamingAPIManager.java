package net.fectra.fectraCreators.streaming;

import net.fectra.fectraCreators.FectraCreators;
import net.fectra.fectraCreators.models.CreatorCode;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class StreamingAPIManager {

    private final FectraCreators plugin;
    private BukkitTask liveCheckTask;

    private final Map<String, Boolean> liveStatusCache;
    private final Map<String, Long> lastLiveCheck;

    private boolean twitchEnabled;
    private String twitchClientId;
    private String twitchClientSecret;
    private String twitchAccessToken;
    private long twitchTokenExpiry;

    private boolean youtubeEnabled;
    private String youtubeApiKey;

    private int liveCheckInterval;

    public StreamingAPIManager(FectraCreators plugin) {
        this.plugin = plugin;
        this.liveStatusCache = new ConcurrentHashMap<>();
        this.lastLiveCheck = new ConcurrentHashMap<>();
        reloadConfig();
    }

    public void reloadConfig() {
        twitchEnabled = plugin.getConfig().getBoolean("streaming.twitch.enabled", true);
        twitchClientId = plugin.getConfig().getString("streaming.twitch.client-id", "");
        twitchClientSecret = plugin.getConfig().getString("streaming.twitch.client-secret", "");

        youtubeEnabled = plugin.getConfig().getBoolean("streaming.youtube.enabled", true);
        youtubeApiKey = plugin.getConfig().getString("streaming.youtube.api-key", "");

        liveCheckInterval = plugin.getConfig().getInt("streaming.live-check-interval", 120);
    }

    public void startLiveCheckTask() {
        if (liveCheckTask != null) {
            liveCheckTask.cancel();
        }

        liveCheckTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            checkAllCreatorsLiveStatus();
        }, 100L, liveCheckInterval * 20L);

        plugin.getLogger().info("Live-Check Task gestartet (Intervall: " + liveCheckInterval + "s)");
    }

    public void stopLiveCheckTask() {
        if (liveCheckTask != null) {
            liveCheckTask.cancel();
            liveCheckTask = null;
        }
    }

    private void checkAllCreatorsLiveStatus() {
        for (CreatorCode code : plugin.getCodeManager().getAllCodes()) {
            if (!code.isActive()) continue;

            String cacheKey = code.getCode().toLowerCase();
            boolean wasLive = liveStatusCache.getOrDefault(cacheKey, false);
            boolean isLive = checkLiveStatus(code);

            liveStatusCache.put(cacheKey, isLive);
            lastLiveCheck.put(cacheKey, System.currentTimeMillis());

            // Benachrichtigung bei Status-Änderung
            if (isLive && !wasLive) {
                notifyLiveStatus(code, true);
            } else if (!isLive && wasLive) {
                notifyLiveStatus(code, false);
            }

            if (plugin.getConfig().getBoolean("debug.log-live-checks", false)) {
                plugin.getLogger().info("Live-Check: " + code.getCode() + " = " + isLive);
            }
        }
    }

    private boolean checkLiveStatus(CreatorCode code) {
        boolean twitchLive = false;
        boolean youtubeLive = false;

        // Twitch Check
        if (twitchEnabled && code.getTwitchUsername() != null && !code.getTwitchUsername().isEmpty()) {
            twitchLive = checkTwitchLive(code.getTwitchUsername());
        }

        // YouTube Check
        if (youtubeEnabled && code.getYoutubeChannelId() != null && !code.getYoutubeChannelId().isEmpty()) {
            youtubeLive = checkYoutubeLive(code.getYoutubeChannelId());
        }

        return twitchLive || youtubeLive;
    }

    public boolean isCreatorLive(CreatorCode code) {
        String cacheKey = code.getCode().toLowerCase();
        return liveStatusCache.getOrDefault(cacheKey, false);
    }

    private void notifyLiveStatus(CreatorCode code, boolean live) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            String platform = "Stream";
            if (code.getTwitchUsername() != null) platform = "Twitch";
            else if (code.getYoutubeChannelId() != null) platform = "YouTube";

            String messageKey = live ? "creator-live" : "creator-offline";
            String message = getMessage(messageKey)
                    .replace("{creator}", code.getOwnerName())
                    .replace("{platform}", platform);

            // Benachrichtige alle Supporter
            for (var supporter : plugin.getCodeManager().getOnlineSupportersForCode(code.getCode())) {
                var player = Bukkit.getPlayer(supporter.getPlayerUUID());
                if (player != null) {
                    player.sendMessage(message);
                }
            }
        });
    }

    // ========================================
    //    Twitch API
    // ========================================

    private boolean checkTwitchLive(String username) {
        if (twitchClientId.isEmpty() || twitchClientId.startsWith("YOUR_")) {
            return false;
        }

        try {
            ensureTwitchToken();

            if (twitchAccessToken == null) {
                return false;
            }

            URL url = new URL("https://api.twitch.tv/helix/streams?user_login=" + username);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Client-ID", twitchClientId);
            conn.setRequestProperty("Authorization", "Bearer " + twitchAccessToken);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);

            if (conn.getResponseCode() == 200) {
                String response = readResponse(conn);
                JSONObject json = new JSONObject(response);
                JSONArray data = json.getJSONArray("data");
                return data.length() > 0;
            }

        } catch (Exception e) {
            if (plugin.getConfig().getBoolean("debug.enabled", false)) {
                plugin.getLogger().warning("Twitch API Fehler für " + username + ": " + e.getMessage());
            }
        }

        return false;
    }

    private void ensureTwitchToken() {
        if (twitchAccessToken != null && System.currentTimeMillis() < twitchTokenExpiry) {
            return;
        }

        try {
            URL url = new URL("https://id.twitch.tv/oauth2/token");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);

            String params = "client_id=" + twitchClientId +
                           "&client_secret=" + twitchClientSecret +
                           "&grant_type=client_credentials";

            try (OutputStream os = conn.getOutputStream()) {
                os.write(params.getBytes(StandardCharsets.UTF_8));
            }

            if (conn.getResponseCode() == 200) {
                String response = readResponse(conn);
                JSONObject json = new JSONObject(response);
                twitchAccessToken = json.getString("access_token");
                int expiresIn = json.getInt("expires_in");
                twitchTokenExpiry = System.currentTimeMillis() + (expiresIn * 1000L) - 60000; // 1 Minute Buffer
            }

        } catch (Exception e) {
            plugin.getLogger().warning("Twitch Token Fehler: " + e.getMessage());
        }
    }

    // ========================================
    //    YouTube API
    // ========================================

    private boolean checkYoutubeLive(String channelId) {
        if (youtubeApiKey.isEmpty() || youtubeApiKey.startsWith("YOUR_")) {
            return false;
        }

        try {
            String apiUrl = "https://www.googleapis.com/youtube/v3/search" +
                    "?part=snippet" +
                    "&channelId=" + channelId +
                    "&eventType=live" +
                    "&type=video" +
                    "&key=" + youtubeApiKey;

            URL url = new URL(apiUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);

            if (conn.getResponseCode() == 200) {
                String response = readResponse(conn);
                JSONObject json = new JSONObject(response);
                JSONArray items = json.getJSONArray("items");
                return items.length() > 0;
            }

        } catch (Exception e) {
            if (plugin.getConfig().getBoolean("debug.enabled", false)) {
                plugin.getLogger().warning("YouTube API Fehler für " + channelId + ": " + e.getMessage());
            }
        }

        return false;
    }

    private String readResponse(HttpURLConnection conn) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            response.append(line);
        }
        reader.close();
        return response.toString();
    }

    private String getMessage(String key) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String message = plugin.getConfig().getString("messages." + key, "Nachricht nicht gefunden: " + key);
        return (prefix + message).replace("&", "§");
    }

    /**
     * Manuell einen Creator als Live setzen (für Tests)
     */
    public void setCreatorLive(String code, boolean live) {
        liveStatusCache.put(code.toLowerCase(), live);
    }
}

