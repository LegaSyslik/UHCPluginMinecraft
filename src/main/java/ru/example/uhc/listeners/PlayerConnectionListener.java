package ru.example.uhc.listeners;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import ru.example.uhc.managers.PhaseManager;
import ru.example.uhc.managers.TeamManager;

/**
 * Держит состав команд в скорборде в соответствии с тем, кто реально в игре,
 * и переставляет игроку видимую границу при входе, возрождении и смене мира.
 */
public class PlayerConnectionListener implements Listener {
   private final TeamManager teamManager;
   private final PhaseManager phaseManager;

   public PlayerConnectionListener(TeamManager teamManager, PhaseManager phaseManager) {
      this.teamManager = teamManager;
      this.phaseManager = phaseManager;
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      this.teamManager.hideFromTeam(event.getPlayer());
      this.phaseManager.handleQuit(event.getPlayer());
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      this.teamManager.showInTeam(event.getPlayer());
      this.phaseManager.handleJoin(event.getPlayer());
   }

   @EventHandler
   public void onWorldChange(PlayerChangedWorldEvent event) {
      this.phaseManager.handleWorldChange(event.getPlayer());
   }

   @EventHandler
   public void onRespawn(PlayerPostRespawnEvent event) {
      this.phaseManager.handleRespawn(event.getPlayer());
   }
}
