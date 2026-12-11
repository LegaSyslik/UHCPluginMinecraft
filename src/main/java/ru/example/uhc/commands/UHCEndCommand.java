package ru.example.uhc.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.FireworkEffect.Type;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import ru.example.uhc.managers.PhaseManager;
import ru.example.uhc.managers.StatsManager;
import ru.example.uhc.managers.TeamManager;

public class UHCEndCommand implements CommandExecutor {
   private final ru.example.uhc.UHCPlugin plugin;
   private final TeamManager teamManager;
   private final StatsManager statsManager;
   private final PhaseManager phaseManager;

   public UHCEndCommand(ru.example.uhc.UHCPlugin plugin, TeamManager teamManager, StatsManager statsManager, PhaseManager phaseManager) {
      this.plugin = plugin;
      this.teamManager = teamManager;
      this.statsManager = statsManager;
      this.phaseManager = phaseManager;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("uhc.admin")) {
         sender.sendMessage("§cНедостаточно прав.");
         return true;
      } else if (!this.teamManager.isGameRunning()) {
         sender.sendMessage("§cИгра сейчас не запущена.");
         return true;
      } else {
         this.phaseManager.stop();
         this.teamManager.setGameRunning(false);

         for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(Title.title(Component.text("§6§lИГРА ОКОНЧЕНА!", NamedTextColor.GOLD), Component.text("§7Спасибо за игру!", NamedTextColor.GRAY)));
            this.launchFireworks(p.getLocation(), 3);
         }

         Bukkit.broadcast(Component.text("§6UHC игра завершена администратором.", NamedTextColor.GOLD));
         return true;
      }
   }

   private void launchFireworks(Location loc, int count) {
      for (int i = 0; i < count; i++) {
         Firework fw = (Firework)loc.getWorld().spawn(loc, Firework.class);
         FireworkMeta meta = fw.getFireworkMeta();
         meta.addEffect(
            FireworkEffect.builder()
               .withColor(new Color[]{Color.RED, Color.YELLOW, Color.BLUE})
               .withFade(Color.WHITE)
               .with(Type.BALL_LARGE)
               .trail(true)
               .flicker(true)
               .build()
         );
         meta.setPower(1);
         fw.setFireworkMeta(meta);
      }
   }
}
