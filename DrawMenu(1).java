package com.aidrawcreate;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class DrawMenu implements Listener {
    private static final int[] CANVAS = {10,11,12,13,14,15,19,20,21,22,23,24,28,29,30,31,32,33,37,38,39,40,41,42};
    private static final int[] PALETTE_SLOTS = {45,46,47,48,49,50,51,52};
    private static final Material[] PALETTE = {Material.WHITE_WOOL,Material.BLACK_WOOL,Material.RED_WOOL,Material.ORANGE_WOOL,Material.YELLOW_WOOL,Material.LIME_WOOL,Material.BLUE_WOOL,Material.PURPLE_WOOL};
    private final JavaPlugin plugin;
    private final OpenAiVision ai;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();
    private final Set<UUID> awaitingDescription = ConcurrentHashMap.newKeySet();

    private static final class Session {
        final int[] pixels = new int[24]; int selected = 2;
        Session() { Arrays.fill(pixels, 0); }
    }

    public DrawMenu(JavaPlugin plugin, OpenAiVision ai) { this.plugin = plugin; this.ai = ai; }

    public void open(Player player) {
        Session session = sessions.computeIfAbsent(player.getUniqueId(), id -> new Session());
        Inventory inv = Bukkit.createInventory(null, 54, ChatColor.DARK_PURPLE + "AI Çizim Atölyesi");
        render(inv, session); player.openInventory(inv);
    }

    private void render(Inventory inv, Session session) {
        for (int i = 0; i < CANVAS.length; i++) inv.setItem(CANVAS[i], pane(PALETTE[session.pixels[i]], " "));
        for (int i = 0; i < PALETTE.length; i++) inv.setItem(PALETTE_SLOTS[i], named(PALETTE[i], (session.selected == i ? ChatColor.GREEN : ChatColor.WHITE) + "Renk " + (i + 1)));
        inv.setItem(4, named(Material.BOOK, ChatColor.GOLD + "Önce çiz, sonra oluştur", ChatColor.GRAY + "Karelere tıklayarak çizim yap.", ChatColor.GRAY + "Renk seçmek için alttaki yünlere tıkla."));
        inv.setItem(53, named(Material.EMERALD, ChatColor.GREEN + "Yapay zekâya gönder", ChatColor.GRAY + "Tıklayınca açıklama isteyecek."));
        inv.setItem(0, named(Material.BARRIER, ChatColor.RED + "Temizle"));
    }

    @EventHandler public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!ChatColor.stripColor(event.getView().getTitle()).equals("AI Çizim Atölyesi")) return;
        event.setCancelled(true);
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) return;
        int slot = event.getRawSlot(); Session session = sessions.computeIfAbsent(player.getUniqueId(), id -> new Session());
        if (slot == 0) { Arrays.fill(session.pixels, 0); render(event.getView().getTopInventory(), session); return; }
        for (int i = 0; i < PALETTE_SLOTS.length; i++) if (slot == PALETTE_SLOTS[i]) { session.selected = i; render(event.getView().getTopInventory(), session); return; }
        for (int i = 0; i < CANVAS.length; i++) if (slot == CANVAS[i]) { session.pixels[i] = session.selected; render(event.getView().getTopInventory(), session); return; }
        if (slot == 53) {
            if (!ai.isConfigured()) { player.sendMessage(ChatColor.RED + "Önce plugins/AIDrawCreate/config.yml içine Groq API anahtarını yaz."); return; }
            awaitingDescription.add(player.getUniqueId()); player.closeInventory();
            player.sendMessage(ChatColor.LIGHT_PURPLE + "Ne oluşturulacağını sohbete yaz. İptal için iptal yaz.");
            player.sendMessage(ChatColor.GRAY + "Örnek: Elim uzansın ve baktığım oyuncuyu kendime çeksin.");
        }
    }

    @EventHandler public void onDrag(InventoryDragEvent event) {
        if (ChatColor.stripColor(event.getView().getTitle()).equals("AI Çizim Atölyesi")) event.setCancelled(true);
    }

    @EventHandler public void onChat(AsyncPlayerChatEvent event) {
        UUID id = event.getPlayer().getUniqueId(); if (!awaitingDescription.remove(id)) return;
        event.setCancelled(true); String description = event.getMessage().trim(); Player player = event.getPlayer();
        if (description.equalsIgnoreCase("iptal")) { Bukkit.getScheduler().runTask(plugin, () -> player.sendMessage(ChatColor.YELLOW + "İşlem iptal edildi.")); return; }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            Session session = sessions.computeIfAbsent(id, key -> new Session()); byte[] image;
            try { image = makePng(session); } catch (Exception ex) { player.sendMessage(ChatColor.RED + "Çizim resmi hazırlanamadı."); return; }
            player.sendMessage(ChatColor.LIGHT_PURPLE + "Çizimin ve açıklaman yapay zekâ tarafından inceleniyor...");
            ai.analyze(image, description).whenComplete((result, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                if (error != null) { plugin.getLogger().warning("AI request failed: " + error.getMessage()); player.sendMessage(ChatColor.RED + "Yapay zekâ isteği başarısız: " + rootMessage(error)); return; }
                ItemStack created = GeneratedItemListener.createItem(plugin, result);
                Map<Integer, ItemStack> leftovers = player.getInventory().addItem(created);
                leftovers.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
                player.sendMessage(ChatColor.GREEN + "Oluşturuldu: " + ChatColor.WHITE + result.name() + ChatColor.GRAY + " | Tür: " + result.mode() + " | Sağ tıkla kullan.");
            }));
        });
    }

    private byte[] makePng(Session session) throws Exception {
        BufferedImage image = new BufferedImage(96, 64, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < session.pixels.length; i++) {
            java.awt.Color color = colorOf(session.pixels[i]); int x = (i % 6) * 16, y = (i / 6) * 16;
            for (int dx = 0; dx < 16; dx++) for (int dy = 0; dy < 16; dy++) image.setRGB(x + dx, y + dy, color.getRGB());
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(); ImageIO.write(image, "png", out); return out.toByteArray();
    }
    private java.awt.Color colorOf(int index) {
        return switch (index) { case 1 -> new java.awt.Color(25,25,25); case 2 -> new java.awt.Color(190,45,45); case 3 -> new java.awt.Color(240,130,35); case 4 -> new java.awt.Color(245,220,45); case 5 -> new java.awt.Color(80,190,60); case 6 -> new java.awt.Color(55,100,220); case 7 -> new java.awt.Color(145,65,190); default -> java.awt.Color.WHITE; };
    }
    private ItemStack pane(Material material, String name) { return named(material, name); }
    private ItemStack named(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material); ItemMeta meta = item.getItemMeta();
        if (meta != null) { meta.setDisplayName(name); if (lore.length > 0) meta.setLore(Arrays.asList(lore)); item.setItemMeta(meta); }
        return item;
    }
    private String rootMessage(Throwable t) { while (t.getCause() != null) t = t.getCause(); return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage(); }
}
