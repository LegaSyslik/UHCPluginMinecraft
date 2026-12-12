package ru.example.uhc.managers;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public class PhaseManager {
   private final JavaPlugin plugin;
   private BukkitTask task;
   private World world;
   private WorldBorder border;
   private List<PhaseManager.Phase> phases;
   private int currentPhaseIndex;
   private int timeLeft;
   private boolean warningSent;

   public PhaseManager(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   public void start(World world) {
      this.stop();
      this.world = world;
      this.border = world.getWorldBorder();
      this.phases = new ArrayList<>();
      this.phases.add(new PhaseManager.Phase("Начальная фаза", PhaseManager.PhaseType.EXPAND, 180, 5000.0));
      this.phases.add(new PhaseManager.Phase("Ожидание Фазы 1", PhaseManager.PhaseType.WAIT, 1500, 0.0));
      this.phases.add(new PhaseManager.Phase("Фаза 1", PhaseManager.PhaseType.SHRINK, 480, 4000.0));
      this.phases.add(new PhaseManager.Phase("Ожидание Фазы 2", PhaseManager.PhaseType.WAIT, 300, 0.0));
      this.phases.add(new PhaseManager.Phase("Фаза 2", PhaseManager.PhaseType.SHRINK, 600, 2500.0));
      this.phases.add(new PhaseManager.Phase("Ожидание Фазы 3", PhaseManager.PhaseType.WAIT, 300, 0.0));
      this.phases.add(new PhaseManager.Phase("Фаза 3", PhaseManager.PhaseType.SHRINK, 720, 500.0));
      this.phases.add(new PhaseManager.Phase("Ожидание Финала", PhaseManager.PhaseType.WAIT, 480, 0.0));
      this.phases.add(new PhaseManager.Phase("ФИНАЛ", PhaseManager.PhaseType.SHRINK, 600, 75.0));
      this.currentPhaseIndex = 0;
      this.warningSent = false;
      this.beginPhase();
      this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 20L, 20L);
   }

   private void beginPhase() {
      if (this.currentPhaseIndex >= this.phases.size()) {
         this.stop();
      } else {
         PhaseManager.Phase phase = this.phases.get(this.currentPhaseIndex);
         this.timeLeft = phase.durationSeconds;
         this.warningSent = false;
         if (phase.type == PhaseManager.PhaseType.EXPAND || phase.type == PhaseManager.PhaseType.SHRINK) {
            this.border.changeSize(phase.targetSize, (long)phase.durationSeconds * 20L);
         }

         if (this.currentPhaseIndex > 0) {
            Bukkit.broadcast(Component.text("§6[UHC] Начинается " + phase.name + "!", NamedTextColor.GOLD));
         }
      }
   }

   private void tick() {
      if (this.currentPhaseIndex < this.phases.size()) {
         PhaseManager.Phase phase = this.phases.get(this.currentPhaseIndex);
         this.timeLeft--;
         if (phase.type == PhaseManager.PhaseType.SHRINK && this.timeLeft == 60 && !this.warningSent) {
            this.warningSent = true;
            Bukkit.broadcast(Component.text("§c[UHC] Внимание! Сужение границы начнётся через 1 минуту!", NamedTextColor.RED));
         }

         // Таймер больше не уходит в action bar: его показывает SidebarManager
         // в скорборде, вместе с командами и статистикой.
         if (this.timeLeft <= 0) {
            if (phase.type == PhaseManager.PhaseType.SHRINK) {
               if (this.currentPhaseIndex + 2 < this.phases.size()) {
                  PhaseManager.Phase nextShrink = this.phases.get(this.currentPhaseIndex + 2);
                  Bukkit.broadcast(
                     Component.text(
                        "§e[UHC] Следующее сужение ("
                           + nextShrink.name
                           + ") начнётся через "
                           + this.formatTime(this.phases.get(this.currentPhaseIndex + 1).durationSeconds)
                           + ".",
                        NamedTextColor.YELLOW
                     )
                  );
               } else if (phase.name.equals("ФИНАЛ")) {
                  Bukkit.broadcast(Component.text("§4[UHC] Победит сильнейший!", NamedTextColor.DARK_RED));
               }
            }

            this.currentPhaseIndex++;
            this.beginPhase();
         }
      }
   }

   private String formatTime(int totalSeconds) {
      int minutes = totalSeconds / 60;
      int seconds = totalSeconds % 60;
      return String.format("%d:%02d", minutes, seconds);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   /** Идёт ли сейчас отсчёт фаз. */
   public boolean isRunning() {
      return this.task != null;
   }

   /** Название текущей фазы для скорборда; пустая строка, если игра не идёт. */
   public String getCurrentPhaseName() {
      if (this.phases == null || this.currentPhaseIndex >= this.phases.size()) {
         return "";
      }

      return this.phases.get(this.currentPhaseIndex).name;
   }

   /** Остаток времени текущей фазы в формате m:ss. */
   public String getTimeLeftText() {
      return this.formatTime(this.timeLeft);
   }

   /** Сейчас граница сужается — таймер в скорборде красим в красный. */
   public boolean isShrinking() {
      if (this.phases == null || this.currentPhaseIndex >= this.phases.size()) {
         return false;
      }

      return this.phases.get(this.currentPhaseIndex).type == PhaseManager.PhaseType.SHRINK;
   }

   /** Сейчас граница расширяется. */
   public boolean isExpanding() {
      if (this.phases == null || this.currentPhaseIndex >= this.phases.size()) {
         return false;
      }

      return this.phases.get(this.currentPhaseIndex).type == PhaseManager.PhaseType.EXPAND;
   }

   private static class Phase {
      String name;
      PhaseManager.PhaseType type;
      int durationSeconds;
      double targetSize;

      Phase(String name, PhaseManager.PhaseType type, int durationSeconds, double targetSize) {
         this.name = name;
         this.type = type;
         this.durationSeconds = durationSeconds;
         this.targetSize = targetSize;
      }
   }

   private static enum PhaseType {
      EXPAND,
      SHRINK,
      WAIT;
   }
}
