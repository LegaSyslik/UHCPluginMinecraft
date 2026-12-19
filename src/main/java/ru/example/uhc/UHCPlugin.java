package ru.example.uhc;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Team;
import ru.example.uhc.commands.UHCEndCommand;
import ru.example.uhc.commands.UHCJoinCommand;
import ru.example.uhc.commands.UHCPhaseCommand;
import ru.example.uhc.commands.UHCPotionCommand;
import ru.example.uhc.commands.UHCShuffleCommand;
import ru.example.uhc.commands.UHCStartCommand;
import ru.example.uhc.commands.UHCTotemCommand;
import ru.example.uhc.listeners.DeathListener;
import ru.example.uhc.listeners.PlayerConnectionListener;
import ru.example.uhc.listeners.PotionRestrictionListener;
import ru.example.uhc.managers.LootManager;
import ru.example.uhc.managers.PhaseManager;
import ru.example.uhc.managers.PotionRuleManager;
import ru.example.uhc.managers.SidebarManager;
import ru.example.uhc.managers.StatsManager;
import ru.example.uhc.managers.TeamManager;

public final class UHCPlugin extends JavaPlugin {
   private TeamManager teamManager;
   private StatsManager statsManager;
   private PhaseManager phaseManager;
   private PotionRuleManager potionRuleManager;
   private LootManager lootManager;
   private SidebarManager sidebarManager;

   public void onEnable() {
      this.saveDefaultConfig();
      this.teamManager = new TeamManager(this);
      this.statsManager = new StatsManager(this);
      this.phaseManager = new PhaseManager(this);
      this.potionRuleManager = new PotionRuleManager(this);
      this.lootManager = new LootManager(this);
      this.sidebarManager = new SidebarManager();
      UHCStartCommand startCommand = new UHCStartCommand(this, this.teamManager, this.phaseManager, this.statsManager);
      UHCJoinCommand joinCommand = new UHCJoinCommand(this.teamManager);
      UHCPotionCommand potionCommand = new UHCPotionCommand(this.potionRuleManager);
      UHCTotemCommand totemCommand = new UHCTotemCommand();
      UHCShuffleCommand shuffleCommand = new UHCShuffleCommand(this.teamManager);
      UHCPhaseCommand phaseCommand = new UHCPhaseCommand(this.phaseManager);
      this.getCommand("uhcstart").setExecutor(startCommand);
      this.getCommand("uhcstart").setTabCompleter(startCommand);
      this.getCommand("uhcjoin").setExecutor(joinCommand);
      this.getCommand("uhcjoin").setTabCompleter(joinCommand);
      this.getCommand("uhcend").setExecutor(new UHCEndCommand(this, this.teamManager, this.statsManager, this.phaseManager));
      this.getCommand("uhctotem").setExecutor(totemCommand);
      this.getCommand("uhctotem").setTabCompleter(totemCommand);
      this.getCommand("uhcpotion").setExecutor(potionCommand);
      this.getCommand("uhcpotion").setTabCompleter(potionCommand);
      this.getCommand("uhcshuffle").setExecutor(shuffleCommand);
      this.getCommand("uhcshuffle").setTabCompleter(shuffleCommand);
      this.getCommand("uhcphase").setExecutor(phaseCommand);
      this.getCommand("uhcphase").setTabCompleter(phaseCommand);
      this.getServer().getPluginManager().registerEvents(new DeathListener(this.statsManager, this.teamManager), this);
      this.getServer().getPluginManager().registerEvents(new PlayerConnectionListener(this.teamManager, this.phaseManager), this);
      this.getServer().getPluginManager().registerEvents(new PotionRestrictionListener(this.potionRuleManager), this);
      this.getServer().getPluginManager().registerEvents(this.lootManager, this);

      // Скорборд обновляем раз в секунду: таймер фазы тикает с той же частотой,
      // чаще перерисовывать незачем.
      this.getServer().getScheduler().runTaskTimer(this, this::updateSidebar, 0L, 20L);

      this.getLogger().info("UHCPlugin v" + this.getPluginMeta().getVersion() + " включён. Режим командного UHC готов.");
      this.getLogger().info("Запрет зелий силы: " + (this.potionRuleManager.isStrengthBlocked() ? "включён" : "выключен"));
   }

   public void onDisable() {
      if (this.phaseManager != null) {
         this.phaseManager.stop();
      }

      if (this.sidebarManager != null) {
         this.sidebarManager.hide();
      }

      this.getLogger().info("UHCPlugin выключен.");
   }

   /** Перерисовка боковой панели: таймер, команды, статистика. */
   private void updateSidebar() {
      if (this.teamManager == null || !this.teamManager.isGameRunning()) {
         this.sidebarManager.hide();
         return;
      }

      this.sidebarManager.show();
      this.sidebarManager.render(this.buildSidebarLines());
   }

   private List<Component> buildSidebarLines() {
      List<Component> lines = new ArrayList<>();

      // Таймер фазы (раньше он жил в action bar и затирался статистикой).
      if (this.phaseManager.isRunning()) {
         NamedTextColor timerColor;
         String caption;
         if (this.phaseManager.isShrinking()) {
            timerColor = NamedTextColor.RED;
            caption = "Сужение границы";
         } else if (this.phaseManager.isExpanding()) {
            timerColor = NamedTextColor.GREEN;
            caption = "Расширение границы";
         } else {
            timerColor = NamedTextColor.YELLOW;
            caption = "До " + this.phaseManager.getCurrentPhaseName();
         }

         lines.add(Component.text(caption, timerColor));
         lines.add(
            Component.text(this.phaseManager.getCurrentPhaseName() + " · ", NamedTextColor.GRAY)
               .append(Component.text(this.phaseManager.getTimeLeftText(), NamedTextColor.WHITE))
         );
      } else {
         lines.add(Component.text("Ожидание старта", NamedTextColor.GRAY));
      }

      lines.add(Component.empty());
      lines.add(Component.text("Команды", NamedTextColor.GRAY).decorate(TextDecoration.BOLD));

      // Четыре строки сверху (таймер, пустая, заголовок) и три снизу (пустая,
      // две строки статистики) — на команды остаётся 8 строк из 15.
      List<Team> teams = new ArrayList<>(this.teamManager.getAllTeams());
      int budget = SidebarManager.MAX_LINES - 7;
      int shown = Math.min(teams.size(), budget);
      if (shown < teams.size()) {
         shown = Math.max(0, budget - 1);
      }

      for (int i = 0; i < shown; i++) {
         Team team = teams.get(i);
         int max = this.teamManager.getMaxPlayersPerTeam(team.getName());
         lines.add(
            Component.text(team.getName(), team.color())
               .append(Component.text(" " + team.getSize() + "/" + max, NamedTextColor.DARK_GRAY))
         );
      }

      if (shown < teams.size()) {
         lines.add(Component.text("… ещё " + (teams.size() - shown), NamedTextColor.DARK_GRAY));
      }

      lines.add(Component.empty());

      int alive = 0;
      for (Player player : Bukkit.getOnlinePlayers()) {
         if (player.getGameMode() != GameMode.SPECTATOR) {
            alive++;
         }
      }

      lines.add(Component.text("Живых: ", NamedTextColor.GRAY).append(Component.text(alive, NamedTextColor.WHITE)));
      lines.add(
         Component.text("Убийств: ", NamedTextColor.GRAY)
            .append(Component.text(this.statsManager.getTotalKills(), NamedTextColor.WHITE))
            .append(Component.text("  Смертей: ", NamedTextColor.GRAY))
            .append(Component.text(this.statsManager.getDeadCount(), NamedTextColor.WHITE))
      );
      return lines;
   }
}
