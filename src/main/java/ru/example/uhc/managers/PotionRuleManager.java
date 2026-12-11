package ru.example.uhc.managers;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Хранит правила по зельям для текущей игры и сохраняет их в config.yml,
 * чтобы после рестарта сервера настройка осталась прежней.
 */
public class PotionRuleManager {
   private static final String STRENGTH_PATH = "potions.strength-blocked";
   private final JavaPlugin plugin;
   private boolean strengthBlocked;

   public PotionRuleManager(JavaPlugin plugin) {
      this.plugin = plugin;
      this.strengthBlocked = plugin.getConfig().getBoolean(STRENGTH_PATH, false);
   }

   public boolean isStrengthBlocked() {
      return this.strengthBlocked;
   }

   public void setStrengthBlocked(boolean blocked) {
      this.strengthBlocked = blocked;
      this.plugin.getConfig().set(STRENGTH_PATH, Boolean.valueOf(blocked));
      this.plugin.saveConfig();
   }
}
