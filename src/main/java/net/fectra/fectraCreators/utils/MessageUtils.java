package net.fectra.fectraCreators.utils;

import org.bukkit.ChatColor;

public class MessageUtils {

    /**
     * Färbt eine Nachricht mit Minecraft-Farbcodes
     */
    public static String colorize(String message) {
        if (message == null) return "";
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    /**
     * Formatiert Cent-Beträge zu lesbaren Werten
     */
    public static String formatCents(long cents) {
        if (cents >= 100) {
            return String.format("%.2f€", cents / 100.0);
        }
        return cents + " Cent";
    }

    /**
     * Formatiert Millisekunden zu lesbarer Zeit
     */
    public static String formatTime(long millis) {
        long seconds = millis / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;
        long days = hours / 24;

        if (days > 0) {
            return days + "d " + (hours % 24) + "h";
        } else if (hours > 0) {
            return hours + "h " + (minutes % 60) + "m";
        } else if (minutes > 0) {
            return minutes + "m " + (seconds % 60) + "s";
        } else {
            return seconds + "s";
        }
    }

    /**
     * Erstellt einen Fortschrittsbalken
     */
    public static String progressBar(int current, int max, int length) {
        int filled = (int) ((current / (double) max) * length);
        StringBuilder bar = new StringBuilder("§a");

        for (int i = 0; i < length; i++) {
            if (i < filled) {
                bar.append("█");
            } else if (i == filled) {
                bar.append("§7█");
            } else {
                bar.append("░");
            }
        }

        return bar.toString();
    }
}

