package net.fectra.fectraCreators.models;

import java.util.UUID;

public class Supporter {

    private final UUID playerUUID;
    private String playerName;
    private String supportedCode;
    private long activatedAt;
    private long lastRenewal;
    private long totalOnlineTime; // in Millisekunden
    private long sessionStartTime;

    public Supporter(UUID playerUUID, String playerName) {
        this.playerUUID = playerUUID;
        this.playerName = playerName;
        this.activatedAt = System.currentTimeMillis();
        this.lastRenewal = System.currentTimeMillis();
        this.totalOnlineTime = 0;
    }

    public UUID getPlayerUUID() {
        return playerUUID;
    }

    public String getPlayerName() {
        return playerName;
    }

    public void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    public String getSupportedCode() {
        return supportedCode;
    }

    public void setSupportedCode(String supportedCode) {
        this.supportedCode = supportedCode;
    }

    public long getActivatedAt() {
        return activatedAt;
    }

    public void setActivatedAt(long activatedAt) {
        this.activatedAt = activatedAt;
    }

    public long getLastRenewal() {
        return lastRenewal;
    }

    public void setLastRenewal(long lastRenewal) {
        this.lastRenewal = lastRenewal;
    }

    public long getTotalOnlineTime() {
        return totalOnlineTime;
    }

    public void setTotalOnlineTime(long totalOnlineTime) {
        this.totalOnlineTime = totalOnlineTime;
    }

    public void addOnlineTime(long time) {
        this.totalOnlineTime += time;
    }

    public long getSessionStartTime() {
        return sessionStartTime;
    }

    public void setSessionStartTime(long sessionStartTime) {
        this.sessionStartTime = sessionStartTime;
    }

    public void startSession() {
        this.sessionStartTime = System.currentTimeMillis();
    }

    public long endSession() {
        if (sessionStartTime > 0) {
            long sessionTime = System.currentTimeMillis() - sessionStartTime;
            this.totalOnlineTime += sessionTime;
            this.sessionStartTime = 0;
            return sessionTime;
        }
        return 0;
    }

    public boolean needsRenewal(int daysUntilRenewal) {
        long renewalTime = daysUntilRenewal * 24 * 60 * 60 * 1000L;
        return System.currentTimeMillis() - lastRenewal > renewalTime;
    }

    public long getTimeUntilRenewal(int daysUntilRenewal) {
        long renewalTime = daysUntilRenewal * 24 * 60 * 60 * 1000L;
        long elapsed = System.currentTimeMillis() - lastRenewal;
        return renewalTime - elapsed;
    }
}
