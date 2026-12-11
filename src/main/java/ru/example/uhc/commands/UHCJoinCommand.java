package ru.example.uhc.commands;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Team;
import ru.example.uhc.managers.TeamManager;

public class UHCJoinCommand implements CommandExecutor, TabCompleter {
   private final TeamManager teamManager;

   public UHCJoinCommand(TeamManager teamManager) {
      this.teamManager = teamManager;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         if (args.length < 1) {
            player.sendMessage("§cИспользование: /uhcjoin <название команды>");
            return true;
         } else {
            String error = this.teamManager.joinTeam(player, args[0]);
            if (error != null) {
               player.sendMessage("§c" + error);
            }

            return true;
         }
      } else {
         sender.sendMessage("§cТолько для игроков.");
         return true;
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length != 1) {
         return Collections.emptyList();
      }

      String prefix = args[0].toLowerCase(Locale.ROOT);
      List<String> result = new ArrayList<>();

      for (Team team : this.teamManager.getAllTeams()) {
         if (team.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
            result.add(team.getName());
         }
      }

      return result;
   }
}
