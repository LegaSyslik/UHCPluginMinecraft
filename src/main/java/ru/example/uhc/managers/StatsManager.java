package ru.example.uhc.managers;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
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

   /** Сумма убийств всех игроков. */
   public int getTotalKills() {
      return this.kills.values().stream().mapToInt(Integer::intValue).sum();
   }

   /** Сколько уже погибало (игрок с >= 1 смертью считается один раз). */
   public int getDeadCount() {
      return (int)this.deaths.values().stream().filter(d -> d > 0).count();
   }

   /** Убийства одной команды по её участникам. */
   public int getTeamKills(Team team) {
      int total = 0;
      for (String entry : team.getEntries()) {
         Player p = Bukkit.getPlayerExact(entry);
         if (p != null) {
            total += this.getKills(p);
         }
      }

      return total;
   }

   /** Команда с наибольшим числом убийств или null, если убийств ещё нет. */
   public Team getTopTeam(TeamManager teamManager) {
      Team topTeam = null;
      int topKills = 0;

      for (Team team : teamManager.getAllTeams()) {
         int teamKills = this.getTeamKills(team);
         if (teamKills > topKills) {
            topKills = teamKills;
            topTeam = team;
         }
      }

      return topTeam;
   }

   /** Убийства лидирующей команды (0, если лидера нет). */
   public int getTopTeamKills(TeamManager teamManager) {
      Team top = this.getTopTeam(teamManager);
      return top == null ? 0 : this.getTeamKills(top);
   }

   public void reset() {
      this.kills.clear();
      this.deaths.clear();
   }
}
