package ru.example.uhc.commands;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class UHCTotemCommand implements CommandExecutor, TabCompleter {
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         if (args.length < 1) {
            player.sendMessage("§cИспользование: /uhctotem <количество>");
            return true;
         } else {
            int targetAmount;
            try {
               targetAmount = Integer.parseInt(args[0]);
            } catch (NumberFormatException var12) {
               player.sendMessage("§cКоличество должно быть числом.");
               return true;
            }

            if (targetAmount < 1) {
               player.sendMessage("§cКоличество должно быть больше 0.");
               return true;
            } else {
               int current = this.countTotems(player);
               if (current >= targetAmount) {
                  player.sendMessage("§eУ вас уже есть " + current + " тотем(ов), требуется " + targetAmount + ". Выдача не требуется.");
                  return true;
               } else {
                  int needed = targetAmount - current;
                  ItemStack stack = new ItemStack(Material.TOTEM_OF_UNDYING, needed);
                  HashMap<Integer, ItemStack> leftOver = player.getInventory().addItem(new ItemStack[]{stack});
                  if (!leftOver.isEmpty()) {
                     int notAdded = leftOver.values().stream().mapToInt(ItemStack::getAmount).sum();
                     player.sendMessage("§aВыдано " + (needed - notAdded) + " тотем(ов). §cВ инвентаре не хватило места для " + notAdded + " шт.");
                  } else {
                     player.sendMessage("§aВыдано " + needed + " тотем(ов). Теперь у вас " + targetAmount + " шт.");
                  }

                  return true;
               }
            }
         }
      } else {
         sender.sendMessage("§cКоманда доступна только игрокам.");
         return true;
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length != 1) {
         return Collections.emptyList();
      }

      String prefix = args[0];
      List<String> result = new ArrayList<>();

      for (int i = 1; i <= 8; i++) {
         String value = String.valueOf(i);
         if (value.startsWith(prefix)) {
            result.add(value);
         }
      }

      return result;
   }

   private int countTotems(Player player) {
      int total = 0;

      for (ItemStack item : player.getInventory().getContents()) {
         if (item != null && item.getType() == Material.TOTEM_OF_UNDYING) {
            total += item.getAmount();
         }
      }

      return total;
   }
}
