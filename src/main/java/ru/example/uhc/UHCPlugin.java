package ru.example.uhc;

import org.bukkit.plugin.java.JavaPlugin;
import ru.example.uhc.commands.UHCEndCommand;
import ru.example.uhc.commands.UHCJoinCommand;
import ru.example.uhc.commands.UHCPotionCommand;
import ru.example.uhc.commands.UHCStartCommand;
import ru.example.uhc.commands.UHCTotemCommand;
import ru.example.uhc.listeners.DeathListener;
import ru.example.uhc.listeners.PotionRestrictionListener;
import ru.example.uhc.managers.PhaseManager;
import ru.example.uhc.managers.PotionRuleManager;
import ru.example.uhc.managers.StatsManager;
import ru.example.uhc.managers.TeamManager;

public final class UHCPlugin extends JavaPlugin {
   private TeamManager teamManager;
   private StatsManager statsManager;
   private PhaseManager phaseManager;
   private PotionRuleManager potionRuleManager;

   public void onEnable() {
      this.saveDefaultConfig();
      this.teamManager = new TeamManager(this);
      this.statsManager = new StatsManager(this);
      this.phaseManager = new PhaseManager(this);
      this.potionRuleManager = new PotionRuleManager(this);
      UHCStartCommand startCommand = new UHCStartCommand(this, this.teamManager, this.phaseManager);
      UHCJoinCommand joinCommand = new UHCJoinCommand(this.teamManager);
      UHCPotionCommand potionCommand = new UHCPotionCommand(this.potionRuleManager);
      UHCTotemCommand totemCommand = new UHCTotemCommand();
      this.getCommand("uhcstart").setExecutor(startCommand);
      this.getCommand("uhcstart").setTabCompleter(startCommand);
      this.getCommand("uhcjoin").setExecutor(joinCommand);
      this.getCommand("uhcjoin").setTabCompleter(joinCommand);
      this.getCommand("uhcend").setExecutor(new UHCEndCommand(this, this.teamManager, this.statsManager, this.phaseManager));
      this.getCommand("uhctotem").setExecutor(totemCommand);
      this.getCommand("uhctotem").setTabCompleter(totemCommand);
      this.getCommand("uhcpotion").setExecutor(potionCommand);
      this.getCommand("uhcpotion").setTabCompleter(potionCommand);
      this.getServer().getPluginManager().registerEvents(new DeathListener(this.statsManager), this);
      this.getServer().getPluginManager().registerEvents(new PotionRestrictionListener(this.potionRuleManager), this);
      this.getServer().getScheduler().runTaskTimer(this, () -> {
         if (this.teamManager.isGameRunning()) {
            this.statsManager.broadcastStats(this.teamManager);
         }
      }, 0L, 100L);
      this.getLogger().info("UHCPlugin v" + this.getPluginMeta().getVersion() + " включён. Режим командного UHC готов.");
      this.getLogger().info("Запрет зелий силы: " + (this.potionRuleManager.isStrengthBlocked() ? "включён" : "выключен"));
   }

   public void onDisable() {
      if (this.phaseManager != null) {
         this.phaseManager.stop();
      }

      this.getLogger().info("UHCPlugin выключен.");
   }
}
