package ru.example.uhc.managers;

import java.util.Random;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Усиленный лут для UHC: золотые яблоки в сундуках бастионов и яблоки с листвы.
 * <p>
 * Всё настраивается в config.yml, секция loot. Значения читаются один раз при
 * включении плагина: чтобы применить правку, нужен рестарт сервера.
 */
public class LootManager implements Listener {
   private final JavaPlugin plugin;
   private final Random random = new Random();

   private boolean bastionEnabled;
   private int bastionExtraMin;
   private int bastionExtraMax;

   private boolean leavesEnabled;
   private double leavesChance;

   public LootManager(JavaPlugin plugin) {
      this.plugin = plugin;
      this.reload();
   }

   /** Перечитывает настройки из config.yml. */
   public void reload() {
      this.bastionEnabled = this.plugin.getConfig().getBoolean("loot.bastion-golden-apples.enabled", true);
      this.bastionExtraMin = Math.max(0, this.plugin.getConfig().getInt("loot.bastion-golden-apples.extra-min", 1));
      this.bastionExtraMax = Math.max(
         this.bastionExtraMin, this.plugin.getConfig().getInt("loot.bastion-golden-apples.extra-max", 3)
      );
      this.leavesEnabled = this.plugin.getConfig().getBoolean("loot.leaf-apples.enabled", true);
      this.leavesChance = Math.max(0.0, Math.min(1.0, this.plugin.getConfig().getDouble("loot.leaf-apples.chance", 0.15)));
   }

   /**
    * Сундук сгенерировал лут. Если это таблица бастиона — докладываем золотые яблоки
    * сверх обычных. Ключи таблиц: chests/bastion_treasure, bastion_other, bastion_bridge,
    * bastion_hoglin_stable — поэтому проверяем вхождение "bastion" в путь.
    */
   @EventHandler(ignoreCancelled = true)
   public void onLootGenerate(LootGenerateEvent event) {
      if (!this.bastionEnabled || this.bastionExtraMax <= 0) {
         return;
      }

      String path = event.getLootTable().getKey().getKey();
      if (!path.contains("bastion")) {
         return;
      }

      int extra = this.bastionExtraMin;
      if (this.bastionExtraMax > this.bastionExtraMin) {
         extra += this.random.nextInt(this.bastionExtraMax - this.bastionExtraMin + 1);
      }

      if (extra <= 0) {
         return;
      }

      event.getLoot().add(new ItemStack(Material.GOLDEN_APPLE, extra));
   }

   /** Игрок сломал листву: с шансом выпадает дополнительное яблоко. */
   @EventHandler(ignoreCancelled = true)
   public void onBlockDrop(BlockDropItemEvent event) {
      if (!this.leavesEnabled || this.leavesChance <= 0.0) {
         return;
      }

      if (!Tag.LEAVES.isTagged(event.getBlockState().getType())) {
         return;
      }

      this.dropAppleChance(event.getBlock());
   }

   /** Листва сгнила сама: тот же шанс, но без участия игрока. */
   @EventHandler(ignoreCancelled = true)
   public void onLeavesDecay(LeavesDecayEvent event) {
      if (!this.leavesEnabled || this.leavesChance <= 0.0) {
         return;
      }

      this.dropAppleChance(event.getBlock());
   }

   private void dropAppleChance(Block block) {
      if (this.random.nextDouble() >= this.leavesChance) {
         return;
      }

      block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), new ItemStack(Material.APPLE, 1));
   }
}
