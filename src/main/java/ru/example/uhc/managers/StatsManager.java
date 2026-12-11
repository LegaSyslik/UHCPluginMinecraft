package ru.example.uhc.managers;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Team;

public class StatsManager {
   private final JavaPlugin plugin;
   private final Map<UUID, Integer> kills = new HashMap<>();
   private final Map<UUID, Integer> deaths = new HashMap<>();

   public StatsManager(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   public void addKill(Player killer) {
      this.kills.merge(killer.getUniqueId(), 1, Integer::sum);
   }

   public void addDeath(Player victim) {
      this.deaths.merge(victim.getUniqueId(), 1, Integer::sum);
   }

   public int getKills(Player player) {
      return this.kills.getOrDefault(player.getUniqueId(), 0);
   }

   public void broadcastStats(TeamManager teamManager) {
      if (teamManager.isGameRunning()) {
         Component msg = Component.text("UHC | ", NamedTextColor.GOLD);
         msg = msg.append(Component.text("В командах: ", NamedTextColor.WHITE));
         boolean first = true;

         for (Team team : teamManager.getAllTeams()) {
            if (!first) {
               msg = msg.append(Component.text(", ", NamedTextColor.GRAY));
            }

            first = false;
            msg = msg.append(Component.text(team.getName(), team.color())).append(Component.text("(" + team.getSize() + ")", NamedTextColor.GRAY));
         }

         int totalOnline = Bukkit.getOnlinePlayers().size();
         msg = msg.append(Component.text(" | Всего: ", NamedTextColor.WHITE)).append(Component.text(totalOnline, NamedTextColor.YELLOW));
         long deadCount = this.deaths.values().stream().filter(d -> d > 0).count();
         msg = msg.append(Component.text(" | Погибших: ", NamedTextColor.WHITE)).append(Component.text(deadCount, NamedTextColor.RED));
         Team topTeam = null;
         int topKills = -1;

         for (Team team : teamManager.getAllTeams()) {
            int teamKills = 0;

            for (String entry : team.getEntries()) {
               Player p = Bukkit.getPlayerExact(entry);
               if (p != null) {
                  teamKills += this.getKills(p);
               }
            }

            if (teamKills > topKills) {
               topKills = teamKills;
               topTeam = team;
            }
         }

         if (topTeam != null && topKills > 0) {
            msg = msg.append(Component.text(" | Топ: ", NamedTextColor.WHITE))
               .append(Component.text(topTeam.getName(), topTeam.color()))
               .append(Component.text("(" + topKills + ")", NamedTextColor.GRAY));
         }

         for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendActionBar(msg);
         }
      }
   }

   public void reset() {
      this.kills.clear();
      this.deaths.clear();
   }
}
