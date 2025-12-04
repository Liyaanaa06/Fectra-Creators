package net.fectra.fectraCreators.models;

import java.util.UUID;

public class CreatorCode {

    private final String code;
    private UUID ownerUUID;
    private String ownerName;
    private String twitchUsername;
    private String youtubeChannelId;
    private long createdAt;
    private long totalEarnings; // in Cents
    private int totalSupporters;
    private boolean active;

    public CreatorCode(String code, UUID ownerUUID, String ownerName) {
        this.code = code;
        this.ownerUUID = ownerUUID;
        this.ownerName = ownerName;
        this.createdAt = System.currentTimeMillis();
        this.totalEarnings = 0;
        this.totalSupporters = 0;
        this.active = true;
    }

    public String getCode() {
        return code;
    }

    public UUID getOwnerUUID() {
        return ownerUUID;
    }

    public void setOwnerUUID(UUID ownerUUID) {
        this.ownerUUID = ownerUUID;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public String getTwitchUsername() {
        return twitchUsername;
    }

    public void setTwitchUsername(String twitchUsername) {
        this.twitchUsername = twitchUsername;
    }

    public String getYoutubeChannelId() {
        return youtubeChannelId;
    }

    public void setYoutubeChannelId(String youtubeChannelId) {
        this.youtubeChannelId = youtubeChannelId;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getTotalEarnings() {
        return totalEarnings;
    }

    public void setTotalEarnings(long totalEarnings) {
        this.totalEarnings = totalEarnings;
    }

    public void addEarnings(long amount) {
        this.totalEarnings += amount;
    }

    public int getTotalSupporters() {
        return totalSupporters;
    }

    public void setTotalSupporters(int totalSupporters) {
        this.totalSupporters = totalSupporters;
    }

    public void incrementSupporters() {
        this.totalSupporters++;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
