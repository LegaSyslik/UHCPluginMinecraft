package ru.example.uhc.commands;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import ru.example.uhc.managers.PotionRuleManager;

/**
 * /uhcpotion strenght on|off — включает или выключает запрет зелий силы.
 * Пока запрет включён, зелья силы (обычные, взрывные, туманные) нельзя использовать.
 */
public class UHCPotionCommand implements CommandExecutor, TabCompleter {
   private static final String USAGE = "§cИспользование: /uhcpotion strenght on|off";
   private final PotionRuleManager potionRuleManager;

   public UHCPotionCommand(PotionRuleManager potionRuleManager) {
      this.potionRuleManager = potionRuleManager;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("uhc.potion")) {
         sender.sendMessage("§cНедостаточно прав.");
         return true;
      }

      if (args.length == 0) {
         sender.sendMessage(USAGE);
         sender.sendMessage(this.describeState());
         return true;
      }

      if (!isStrengthRule(args[0])) {
         sender.sendMessage("§cНеизвестное правило '" + args[0] + "'. Сейчас есть только зелья силы (strenght).");
         sender.sendMessage(USAGE);
         return true;
      }

      if (args.length < 2) {
         sender.sendMessage(USAGE);
         sender.sendMessage(this.describeState());
         return true;
      }

      Boolean enabled = parseState(args[1]);
      if (enabled == null) {
         sender.sendMessage("§cВторой аргумент: on или off.");
         sender.sendMessage(USAGE);
         return true;
      }

      this.potionRuleManager.setStrengthBlocked(enabled);

      if (enabled) {
         sender.sendMessage("§aЗапрет зелий силы включён.");
         broadcast("§6[UHC] §cЗелья силы запрещены! Их больше нельзя выпить или кинуть.");
      } else {
         sender.sendMessage("§aЗапрет зелий силы выключен. Зелья силы снова разрешены.");
         broadcast("§6[UHC] §aЗелья силы снова разрешены.");
      }

      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         // Подсказываем только "strenght" — как в описании команды.
         // "strength" и "сила" парсер всё равно примет, если ввести вручную, но в списке не мешают.
         return filter(Collections.singletonList("strenght"), args[0]);
      }

      if (args.length == 2) {
         return filter(Arrays.asList("on", "off"), args[1]);
      }

      return Collections.emptyList();
   }

   private static List<String> filter(List<String> options, String prefix) {
      String p = prefix.toLowerCase(Locale.ROOT);
      List<String> result = new ArrayList<>();

      for (String option : options) {
         if (option.toLowerCase(Locale.ROOT).startsWith(p)) {
            result.add(option);
         }
      }

      return result;
   }

   private String describeState() {
      if (this.potionRuleManager.isStrengthBlocked()) {
         return "§eЗапрет зелий силы сейчас: §cвключён";
      }

      return "§eЗапрет зелий силы сейчас: §aвыключен";
   }

   private static void broadcast(String message) {
      for (Player player : Bukkit.getOnlinePlayers()) {
         player.sendMessage(message);
      }

      Bukkit.getConsoleSender().sendMessage(message);
   }

   private static boolean isStrengthRule(String raw) {
      String rule = raw.toLowerCase(Locale.ROOT);
      return rule.equals("strenght") || rule.equals("strength") || rule.equals("сила");
   }

   private static Boolean parseState(String raw) {
      switch (raw.toLowerCase(Locale.ROOT)) {
         case "on":
         case "enable":
         case "true":
         case "вкл":
            return Boolean.TRUE;
         case "off":
         case "disable":
         case "false":
         case "выкл":
            return Boolean.FALSE;
         default:
            return null;
      }
   }
}
