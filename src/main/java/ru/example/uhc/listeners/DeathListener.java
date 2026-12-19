package ru.example.uhc.listeners;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import ru.example.uhc.managers.StatsManager;
import ru.example.uhc.managers.TeamManager;

public class DeathListener implements Listener {
   private final StatsManager statsManager;
   private final TeamManager teamManager;

   public DeathListener(StatsManager statsManager, TeamManager teamManager) {
      this.statsManager = statsManager;
      this.teamManager = teamManager;
   }

   @EventHandler
   public void onPlayerDeath(PlayerDeathEvent event) {
      Player victim = event.getEntity();
      this.statsManager.addDeath(victim);
      Player killer = victim.getKiller();
      if (killer != null && !killer.equals(victim)) {
         this.statsManager.addKill(killer);
      }

      // Выбывший больше не числится в команде: иначе в скорборде висит «4/4»,
      // хотя половина команды уже в спектаторах.
      this.teamManager.hideFromTeam(victim);
      victim.setGameMode(GameMode.SPECTATOR);
   }
}
