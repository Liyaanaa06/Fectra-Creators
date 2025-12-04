package net.fectra.fectraCreators.gui;

import net.fectra.fectraCreators.FectraCreators;
import net.fectra.fectraCreators.models.CreatorCode;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.text.SimpleDateFormat;
import java.util.*;

public class AdminGUI implements Listener {

    private final FectraCreators plugin;
    private final Player player;
    private final Inventory inventory;
    private final List<CreatorCode> codes;
    private int currentPage = 0;
    private static final int ITEMS_PER_PAGE = 45;

    private static final Set<UUID> openGUIs = new HashSet<>();

    public AdminGUI(FectraCreators plugin, Player player) {
        this.plugin = plugin;
        this.player = player;
        this.codes = plugin.getCodeManager().getAllCodes();

        String title = plugin.getConfig().getString("gui.admin-title", "&6&lCreator-Code Verwaltung")
                .replace("&", "§");
        this.inventory = Bukkit.createInventory(null, 54, title);

        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void open() {
        openGUIs.add(player.getUniqueId());
        updateInventory();
        player.openInventory(inventory);
    }

    private void updateInventory() {
        inventory.clear();

        int start = currentPage * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, codes.size());

        for (int i = start; i < end; i++) {
            CreatorCode code = codes.get(i);
            ItemStack item = createCodeItem(code);
            inventory.setItem(i - start, item);
        }

        // Navigation
        if (currentPage > 0) {
            inventory.setItem(45, createNavigationItem(Material.ARROW, "§e« Vorherige Seite"));
        }

        // Info Item in der Mitte
        inventory.setItem(49, createInfoItem());

        if ((currentPage + 1) * ITEMS_PER_PAGE < codes.size()) {
            inventory.setItem(53, createNavigationItem(Material.ARROW, "§eNächste Seite »"));
        }

        // Schließen Button
        inventory.setItem(46, createNavigationItem(Material.BARRIER, "§cSchließen"));

        // Neuer Code Button
        inventory.setItem(52, createNavigationItem(Material.EMERALD, "§a+ Neuen Code erstellen"));
    }

    private ItemStack createCodeItem(CreatorCode code) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();

        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(code.getOwnerUUID()));

            boolean isLive = plugin.getStreamingAPIManager().isCreatorLive(code);
            String liveStatus = isLive ? "§a● LIVE" : "§7○ Offline";

            meta.setDisplayName("§e" + code.getCode() + " " + liveStatus);

            List<String> lore = new ArrayList<>();
            lore.add("§7Inhaber: §f" + code.getOwnerName());
            lore.add("§7Einnahmen: §f" + formatCents(code.getTotalEarnings()));
            lore.add("§7Supporter: §f" + plugin.getDatabaseManager().getSupporterCount(code.getCode()));
            lore.add("§7Status: " + (code.isActive() ? "§aAktiv" : "§cInaktiv"));
            lore.add("");
            lore.add("§eLinksklick: §7Info anzeigen");
            lore.add("§eRechtsklick: §7Code löschen");

            meta.setLore(lore);
            item.setItemMeta(meta);
        }

        return item;
    }

    private ItemStack createInfoItem() {
        ItemStack item = new ItemStack(Material.BOOK);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName("§6Übersicht");

            List<String> lore = new ArrayList<>();
            lore.add("§7Gesamte Codes: §f" + codes.size());
            lore.add("§7Aktive Codes: §f" + codes.stream().filter(CreatorCode::isActive).count());

            long totalEarnings = codes.stream().mapToLong(CreatorCode::getTotalEarnings).sum();
            lore.add("§7Gesamteinnahmen: §f" + formatCents(totalEarnings));

            lore.add("");
            lore.add("§7Seite: §f" + (currentPage + 1) + "/" + Math.max(1, (int) Math.ceil(codes.size() / (double) ITEMS_PER_PAGE)));

            meta.setLore(lore);
            item.setItemMeta(meta);
        }

        return item;
    }

    private ItemStack createNavigationItem(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName(name);
            item.setItemMeta(meta);
        }

        return item;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player clickedPlayer)) return;
        if (!openGUIs.contains(clickedPlayer.getUniqueId())) return;
        if (!event.getInventory().equals(inventory)) return;

        event.setCancelled(true);

        int slot = event.getRawSlot();

        // Navigation
        if (slot == 45 && currentPage > 0) {
            currentPage--;
            updateInventory();
            return;
        }

        if (slot == 53 && (currentPage + 1) * ITEMS_PER_PAGE < codes.size()) {
            currentPage++;
            updateInventory();
            return;
        }

        if (slot == 46) {
            clickedPlayer.closeInventory();
            return;
        }

        if (slot == 52) {
            clickedPlayer.closeInventory();
            clickedPlayer.sendMessage("§eVerwende: §f/cradmin create <code> <spieler>");
            return;
        }

        // Code-Items
        if (slot >= 0 && slot < ITEMS_PER_PAGE) {
            int index = currentPage * ITEMS_PER_PAGE + slot;
            if (index < codes.size()) {
                CreatorCode code = codes.get(index);

                if (event.isLeftClick()) {
                    // Info anzeigen
                    clickedPlayer.closeInventory();
                    clickedPlayer.performCommand("cradmin info " + code.getCode());
                } else if (event.isRightClick()) {
                    // Bestätigung für Löschen
                    clickedPlayer.closeInventory();
                    clickedPlayer.sendMessage("§c⚠ Bist du sicher? Verwende §f/cradmin delete " + code.getCode() + " §cum zu bestätigen.");
                }
            }
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player closedPlayer) {
            openGUIs.remove(closedPlayer.getUniqueId());
        }
    }

    private String formatCents(long cents) {
        if (cents >= 100) {
            return String.format("%.2f€", cents / 100.0);
        }
        return cents + " Cent";
    }
}

