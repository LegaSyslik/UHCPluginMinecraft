package ru.example.uhc.managers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.scoreboard.Team.Option;
import org.bukkit.scoreboard.Team.OptionStatus;

public class TeamManager {
   private final JavaPlugin plugin;
   private final Random random = new Random();
   private final Map<String, Team> teams = new LinkedHashMap<>();
   private final Map<UUID, String> playerTeam = new HashMap<>();
   private final Map<String, Integer> maxPlayersPerTeam = new HashMap<>();
   private boolean gameRunning = false;

   public TeamManager(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   public boolean isGameRunning() {
      return this.gameRunning;
   }

   public void setGameRunning(boolean running) {
      this.gameRunning = running;
   }

   public void createTeams(int teamCount, int playersPerTeam) {
      this.teams.clear();
      this.playerTeam.clear();
      this.maxPlayersPerTeam.clear();
      NamedTextColor[] colors = new NamedTextColor[]{
         NamedTextColor.RED,
         NamedTextColor.BLUE,
         NamedTextColor.GREEN,
         NamedTextColor.YELLOW,
         NamedTextColor.AQUA,
         NamedTextColor.LIGHT_PURPLE,
         NamedTextColor.WHITE,
         NamedTextColor.BLACK,
         NamedTextColor.GOLD,
         NamedTextColor.DARK_PURPLE
      };
      String[] colorNames = new String[]{"Красные", "Синие", "Зелёные", "Жёлтые", "Голубые", "Розовые", "Белые", "Чёрные", "Золотые", "Фиолетовые"};
      Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();

      for (int i = 0; i < teamCount && i < colors.length; i++) {
         String teamName = colorNames[i];
         Team team = board.getTeam(teamName);
         if (team == null) {
            team = board.registerNewTeam(teamName);
         }

         team.color(colors[i]);
         team.setOption(Option.NAME_TAG_VISIBILITY, OptionStatus.NEVER);
         team.setAllowFriendlyFire(false);
         this.teams.put(teamName, team);
         this.maxPlayersPerTeam.put(teamName, playersPerTeam);
      }

      this.gameRunning = false;
      this.plugin.getLogger().info("Создано команд: " + this.teams.size() + ", лимит по " + playersPerTeam + " чел.");
   }

   /**
    * Случайно раскладывает игроков по уже созданным командам.
    * Возвращает тех, кому места не хватило.
    */
   public List<Player> distributeRandomly(Collection<Player> players) {
      this.clearAssignments();

      List<Player> pool = new ArrayList<>(players);
      Collections.shuffle(pool, this.random);

      List<Team> list = new ArrayList<>(this.teams.values());
      List<Player> leftovers = new ArrayList<>();
      if (list.isEmpty()) {
         leftovers.addAll(pool);
         return leftovers;
      }

      // Раскладываем по кругу, поэтому команды получаются максимально ровными.
      int cursor = 0;
      for (Player player : pool) {
         boolean placed = false;
         for (int step = 0; step < list.size(); step++) {
            Team team = list.get((cursor + step) % list.size());
            if (this.place(player, team)) {
               cursor = (cursor + step + 1) % list.size();
               placed = true;
               break;
            }
         }

         if (!placed) {
            leftovers.add(player);
         }
      }

      return leftovers;
   }

   /** Снимает всех игроков с команд, сами команды оставляет. */
   public void clearAssignments() {
      for (Team team : this.teams.values()) {
         for (String entry : new ArrayList<>(team.getEntries())) {
            team.removeEntry(entry);
         }
      }

      this.playerTeam.clear();
   }

   /**
    * Убирает игрока из скорборд-команды, но запоминает, что он в ней состоял:
    * так он не сможет перейти в другую команду, а после переподключения
    * вернётся на своё место (если ещё жив).
    */
   public void hideFromTeam(Player player) {
      String teamName = this.playerTeam.get(player.getUniqueId());
      if (teamName == null) {
         return;
      }

      Team team = this.teams.get(teamName);
      if (team != null) {
         team.removeEntry(player.getName());
      }
   }

   /** Возвращает запись игрока в его команду (переподключение). */
   public void showInTeam(Player player) {
      if (player.getGameMode() == org.bukkit.GameMode.SPECTATOR) {
         return;
      }

      String teamName = this.playerTeam.get(player.getUniqueId());
      if (teamName == null) {
         return;
      }

      Team team = this.teams.get(teamName);
      if (team != null && !team.hasEntry(player.getName())) {
         team.addEntry(player.getName());
      }
   }

   private boolean place(Player player, Team team) {
      int max = this.maxPlayersPerTeam.getOrDefault(team.getName(), 0);
      if (max > 0 && team.getSize() >= max) {
         return false;
      }

      team.addEntry(player.getName());
      this.playerTeam.put(player.getUniqueId(), team.getName());
      return true;
   }

   public int getMaxPlayersPerTeam(String teamName) {
      return this.maxPlayersPerTeam.getOrDefault(teamName, 0);
   }

   public String joinTeam(Player player, String teamName) {
      if (!this.gameRunning) {
         return "Игра ещё не начата. Дождитесь /uhcstart.";
      } else {
         Team team = this.teams.get(teamName);
         if (team == null) {
            return "Команда '" + teamName + "' не найдена.";
         } else if (this.playerTeam.containsKey(player.getUniqueId())) {
            String current = this.playerTeam.get(player.getUniqueId());
            return "Вы уже в команде '" + current + "'. Смена команды запрещена до /uhcend.";
         } else {
            int max = this.maxPlayersPerTeam.getOrDefault(teamName, 0);
            if (team.getSize() >= max) {
               return "Команда '" + teamName + "' заполнена (макс. " + max + ").";
            } else {
               team.addEntry(player.getName());
               this.playerTeam.put(player.getUniqueId(), teamName);
               player.sendMessage(Component.text("Вы присоединились к команде " + teamName));
               return null;
            }
         }
      }
   }

   public Team getTeam(String name) {
      return this.teams.get(name);
   }

   public Collection<Team> getAllTeams() {
      return this.teams.values();
   }

   public String getPlayerTeamName(Player player) {
      return this.playerTeam.get(player.getUniqueId());
   }

   public void reset() {
      for (Team team : this.teams.values()) {
         team.unregister();
      }

      this.teams.clear();
      this.playerTeam.clear();
      this.maxPlayersPerTeam.clear();
      this.gameRunning = false;
   }
}
