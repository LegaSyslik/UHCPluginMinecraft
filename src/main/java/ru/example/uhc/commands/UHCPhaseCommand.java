package ru.example.uhc.commands;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import ru.example.uhc.managers.PhaseManager;

/**
 * Ручное управление фазами UHC: позволяет перейти к любой фазе, не дожидаясь
 * конца предыдущих. Прыжок ставит границу мгновенно в конечный размер
 * выбранной фазы.
 */
public class UHCPhaseCommand implements CommandExecutor, TabCompleter {
   private final PhaseManager phaseManager;

   public UHCPhaseCommand(PhaseManager phaseManager) {
      this.phaseManager = phaseManager;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("uhc.admin")) {
         sender.sendMessage("§cНедостаточно прав.");
         return true;
      } else if (!this.phaseManager.isRunning()) {
         sender.sendMessage("§cUHC игра не запущена.");
         return true;
      } else if (args.length != 1) {
         sender.sendMessage("§cИспользование: /uhcphase <номер|название|next|list>");
         return true;
      } else {
         List<String> names = this.phaseManager.getPhaseNames();
         String arg = args[0].toLowerCase(Locale.ROOT);

         if (arg.equals("list")) {
            for (int i = 0; i < names.size(); i++) {
               String current = i == this.phaseManager.getCurrentPhaseIndex() ? " §a← сейчас" : "";
               sender.sendMessage("§e" + (i + 1) + ") §f" + names.get(i) + current);
            }

            return true;
         }

         int index = -1;
         if (arg.equals("next")) {
            index = this.phaseManager.getCurrentPhaseIndex() + 1;
         } else {
            for (int i = 0; i < names.size(); i++) {
               if (names.get(i).toLowerCase(Locale.ROOT).equals(arg)) {
                  index = i;
                  break;
               }
            }

            if (index < 0) {
               for (int i = 0; i < names.size(); i++) {
                  if (names.get(i).toLowerCase(Locale.ROOT).startsWith(arg)) {
                     index = i;
                     break;
                  }
               }
            }

            if (index < 0) {
               try {
                  // Номера в команде — с единицы, как в /uhcphase list.
                  index = Integer.parseInt(arg) - 1;
               } catch (NumberFormatException ignored) {
                  index = -1;
               }
            }
         }

         if (index < 0 || index >= names.size()) {
            sender.sendMessage("§cНет такой фазы. /uhcphase list — список, номер с 1 до " + names.size() + ".");
            return true;
         }

         this.phaseManager.jumpToPhase(index);
         sender.sendMessage("§aПрыжок в фазу: §f" + names.get(index) + " §7(граница выставлена мгновенно).");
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
      if ("list".startsWith(prefix)) {
         result.add("list");
      }

      if ("next".startsWith(prefix)) {
         result.add("next");
      }

      List<String> names = this.phaseManager.getPhaseNames();
      for (int i = 0; i < names.size(); i++) {
         String number = String.valueOf(i + 1);
         if (number.startsWith(prefix)) {
            result.add(number);
         }

         if (names.get(i).toLowerCase(Locale.ROOT).startsWith(prefix)) {
            result.add(names.get(i));
         }
      }

      return result;
   }
}
