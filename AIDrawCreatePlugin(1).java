package com.aidrawcreate;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class AIDrawCreatePlugin extends JavaPlugin {
    private DrawMenu drawMenu;

    @Override public void onEnable() {
        saveDefaultConfig();
        OpenAiVision ai = new OpenAiVision(this);
        drawMenu = new DrawMenu(this, ai);
        getServer().getPluginManager().registerEvents(drawMenu, this);
        getServer().getPluginManager().registerEvents(new GeneratedItemListener(this), this);
        getLogger().info("AI Draw & Create 2.0.0 enabled. Use /ciz");
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Bu komut sadece oyunda kullanılabilir.");
            return true;
        }
        if (!player.hasPermission("aidrawcreate.use")) {
            player.sendMessage(ChatColor.RED + "Bu komutu kullanma iznin yok.");
            return true;
        }
        drawMenu.open(player);
        return true;
    }
}
