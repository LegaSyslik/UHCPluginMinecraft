package ru.example.uhc.listeners;

import java.util.EnumSet;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import ru.example.uhc.managers.PotionRuleManager;

/**
 * Не даёт использовать зелья силы, пока запрет включён (/uhcpotion strenght on).
 * Ловит все виды зелий: обычные (выпить), взрывные и туманные (кинуть).
 */
public class PotionRestrictionListener implements Listener {
   private static final String MESSAGE = "§cЗелья силы запрещены в этой игре.";
   private static final Set<PotionType> STRENGTH_TYPES = EnumSet.of(
      PotionType.STRENGTH, PotionType.LONG_STRENGTH, PotionType.STRONG_STRENGTH
   );
   private static final Set<Material> POTION_MATERIALS = EnumSet.of(
      Material.POTION, Material.SPLASH_POTION, Material.LINGERING_POTION
   );
   private final PotionRuleManager potionRuleManager;

   public PotionRestrictionListener(PotionRuleManager potionRuleManager) {
      this.potionRuleManager = potionRuleManager;
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onDrink(PlayerItemConsumeEvent event) {
      if (this.potionRuleManager.isStrengthBlocked() && isStrengthPotion(event.getItem())) {
         event.setCancelled(true);
         event.getPlayer().sendMessage(MESSAGE);
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onThrow(ProjectileLaunchEvent event) {
      if (this.potionRuleManager.isStrengthBlocked()
         && event.getEntity() instanceof ThrownPotion thrownPotion
         && isStrengthPotion(thrownPotion.getItem())) {
         event.setCancelled(true);
         if (thrownPotion.getShooter() instanceof Player player) {
            player.sendMessage(MESSAGE);
         }
      }
   }

   private static boolean isStrengthPotion(ItemStack item) {
      if (item == null || !POTION_MATERIALS.contains(item.getType())) {
         return false;
      }

      if (!(item.getItemMeta() instanceof PotionMeta meta)) {
         return false;
      }

      PotionType baseType = meta.getBasePotionType();
      if (baseType != null && STRENGTH_TYPES.contains(baseType)) {
         return true;
      }

      // Зелья со своими эффектами (например сваренные с силой вручную)
      for (PotionEffect effect : meta.getCustomEffects()) {
         if (PotionEffectType.STRENGTH.equals(effect.getType())) {
            return true;
         }
      }

      return false;
   }
}
