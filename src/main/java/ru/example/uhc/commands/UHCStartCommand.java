package ru.example.uhc.commands;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import ru.example.uhc.managers.PhaseManager;
import ru.example.uhc.managers.StatsManager;
import ru.example.uhc.managers.TeamManager;

public class UHCStartCommand implements CommandExecutor, TabCompleter {
   private final ru.example.uhc.UHCPlugin plugin;
   private final TeamManager teamManager;
   private final PhaseManager phaseManager;
   private final StatsManager statsManager;

   public UHCStartCommand(ru.example.uhc.UHCPlugin plugin, TeamManager teamManager, PhaseManager phaseManager, StatsManager statsManager) {
      this.plugin = plugin;
      this.teamManager = teamManager;
      this.phaseManager = phaseManager;
      this.statsManager = statsManager;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("uhc.admin")) {
         sender.sendMessage("§cНедостаточно прав.");
         return true;
      } else if (args.length < 2) {
         sender.sendMessage("§cИспользование: /uhcstart <количество команд> <человек в команде> [random]");
         return true;
      } else {
         int teamCount;
         int playersPerTeam;
         try {
            teamCount = Integer.parseInt(args[0]);
            playersPerTeam = Integer.parseInt(args[1]);
         } catch (NumberFormatException var11) {
            sender.sendMessage("§cАргументы должны быть числами.");
            return true;
         }

         if (teamCount < 1 || teamCount > 10) {
            sender.sendMessage("§cКоличество команд: от 1 до 10.");
            return true;
         } else if (playersPerTeam < 1) {
            sender.sendMessage("§cЧеловек в команде должно быть > 0.");
            return true;
         } else {
            this.teamManager.reset();
            // Новая игра — новая статистика: иначе «Убийств/Смертей» переезжает
            // из прошлого матча и в скорборде выглядит как застывшие цифры.
            this.statsManager.reset();
            this.teamManager.createTeams(teamCount, playersPerTeam);
            this.teamManager.setGameRunning(true);
            World world = (World)Bukkit.getWorlds().get(0);
            Location spawn = world.getSpawnLocation();
            boolean random = args.length >= 3 && args[2].equalsIgnoreCase("random");

            for (Player p : Bukkit.getOnlinePlayers()) {
               // Вчерашние выбывшие ходят в спектаторах: новая игра должна
               // начинаться для них заново, иначе в «Живых» их не будет.
               if (p.getGameMode() == GameMode.SPECTATOR) {
                  p.setGameMode(GameMode.SURVIVAL);
               }

               p.teleport(spawn);
            }

            // Границы всех миров ставит PhaseManager.start: у Ада свои координаты
            // (1:8), поэтому центр и размер там пересчитываются отдельно.
            this.phaseManager.start(world);

            if (random) {
               List<Player> pool = new ArrayList<>();
               for (Player p : Bukkit.getOnlinePlayers()) {
                  if (p.getGameMode() != org.bukkit.GameMode.SPECTATOR) {
                     pool.add(p);
                  }
               }

               List<Player> leftovers = this.teamManager.distributeRandomly(pool);
               sender.sendMessage("§6Игроки распределены случайно.");
               if (!leftovers.isEmpty()) {
                  List<String> names = new ArrayList<>();
                  for (Player p : leftovers) {
                     names.add(p.getName());
                  }

                  sender.sendMessage("§cНе поместились (нет мест): " + String.join(", ", names));
               }
            }

            sender.sendMessage("§aUHC игра запущена! Команд: " + teamCount + ", по " + playersPerTeam + " чел.");
            return true;
         }
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length < 1 || args.length > 3) {
         return Collections.emptyList();
      }

      String prefix = args[args.length - 1];

      if (args.length == 3) {
         return "random".startsWith(prefix.toLowerCase(java.util.Locale.ROOT)) ? List.of("random") : Collections.emptyList();
      }

      int limit = args.length == 1 ? 10 : 20;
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
