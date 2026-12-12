package ru.example.uhc.commands;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Team;
import ru.example.uhc.managers.TeamManager;

/**
 * /uhcshuffle — случайное распределение игроков по командам.
 * <p>
 * Если команды ещё не созданы, их создаёт по аргументам: /uhcshuffle 4 3.
 * Если созданы (/uhcstart уже отработал) — просто перемешивает онлайн по ним.
 */
public class UHCShuffleCommand implements CommandExecutor, TabCompleter {
   private final TeamManager teamManager;

   public UHCShuffleCommand(TeamManager teamManager) {
      this.teamManager = teamManager;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("uhc.admin")) {
         sender.sendMessage("§cНедостаточно прав.");
         return true;
      }

      List<Player> pool = new ArrayList<>();
      for (Player player : Bukkit.getOnlinePlayers()) {
         if (player.getGameMode() != GameMode.SPECTATOR) {
            pool.add(player);
         }
      }

      if (pool.isEmpty()) {
         sender.sendMessage("§cНа сервере нет игроков для распределения.");
         return true;
      }

      if (this.teamManager.getAllTeams().isEmpty()) {
         if (args.length < 2) {
            sender.sendMessage("§cИспользование: /uhcshuffle <количество команд> <человек в команде>");
            return true;
         }

         int teamCount;
         int playersPerTeam;
         try {
            teamCount = Integer.parseInt(args[0]);
            playersPerTeam = Integer.parseInt(args[1]);
         } catch (NumberFormatException e) {
            sender.sendMessage("§cАргументы должны быть числами.");
            return true;
         }

         if (teamCount < 1 || teamCount > 10) {
            sender.sendMessage("§cКоличество команд: от 1 до 10.");
            return true;
         }

         if (playersPerTeam < 1) {
            sender.sendMessage("§cЧеловек в команде должно быть > 0.");
            return true;
         }

         this.teamManager.createTeams(teamCount, playersPerTeam);
      }

      List<Player> leftovers = this.teamManager.distributeRandomly(pool);

      sender.sendMessage("§6Команды перемешаны:");
      for (Team team : this.teamManager.getAllTeams()) {
         List<String> names = new ArrayList<>(team.getEntries());
         Collections.sort(names);
         String max = String.valueOf(this.teamManager.getMaxPlayersPerTeam(team.getName()));
         Component line = Component.text(" " + names.size() + "/" + max + " ", NamedTextColor.GRAY)
            .append(Component.text(team.getName(), team.color()))
            .append(Component.text(" — " + (names.isEmpty() ? "пусто" : String.join(", ", names)), NamedTextColor.WHITE));
         sender.sendMessage(line);
      }

      if (!leftovers.isEmpty()) {
         StringBuilder names = new StringBuilder();
         for (Player player : leftovers) {
            if (names.length() > 0) {
               names.append(", ");
            }
            names.append(player.getName());
         }

         sender.sendMessage(Component.text("Не поместились (нет мест): " + names, NamedTextColor.RED));
      }

      Bukkit.broadcast(Component.text("§6[UHC] Игроки распределены по командам случайно.", NamedTextColor.GOLD));
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length < 1 || args.length > 2) {
         return Collections.emptyList();
      }

      int limit = args.length == 1 ? 10 : 20;
      String prefix = args[args.length - 1];
      List<String> result = new ArrayList<>();

      for (int i = 1; i <= limit; i++) {
         String value = String.valueOf(i);
         if (value.startsWith(prefix)) {
            result.add(value);
         }
      }

      return result;
   }
}
