package ru.example.uhc.listeners;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import ru.example.uhc.managers.StatsManager;

public class DeathListener implements Listener {
   private final StatsManager statsManager;

   public DeathListener(StatsManager statsManager) {
      this.statsManager = statsManager;
   }

   @EventHandler
   public void onPlayerDeath(PlayerDeathEvent event) {
      Player victim = event.getEntity();
      this.statsManager.addDeath(victim);
      Player killer = victim.getKiller();
      if (killer != null && !killer.equals(victim)) {
         this.statsManager.addKill(killer);
      }

      victim.setGameMode(GameMode.SPECTATOR);
   }
}
