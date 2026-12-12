package ru.example.uhc.managers;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

/**
 * Боковая панель справа: таймер фазы, состав команд и статистика.
 * <p>
 * Раньше эти данные уходили в action bar (полоска над хотбаром) и затирали друг
 * друга — таймер каждую секунду, статистика раз в 5 секунд. Теперь они живут
 * в обычном скорборде, где каждый пункт на своей строке.
 * <p>
 * Используется главный скорборд сервера: на нём же лежат команды (цветные ники),
 * поэтому игрокам ничего переключать не нужно.
 */
public class SidebarManager {
   /** Имя objective ограничено 16 символами. */
   public static final String OBJECTIVE_NAME = "uhc";

   /** В ванильном скорборде помещается 15 строк. */
   public static final int MAX_LINES = 15;

   private Objective objective;

   /** Создаёт (или пересоздаёт) панель и включает её показ справа. */
   public void show() {
      if (this.objective != null) {
         return;
      }

      Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
      Objective existing = board.getObjective(OBJECTIVE_NAME);
      if (existing != null) {
         existing.unregister();
      }

      this.objective = board.registerNewObjective(
         OBJECTIVE_NAME,
         Criteria.DUMMY,
         Component.text("UHC").color(NamedTextColor.GOLD).decorate(TextDecoration.BOLD)
      );
      this.objective.setDisplaySlot(DisplaySlot.SIDEBAR);
   }

   /** Убирает панель с экрана. */
   public void hide() {
      if (this.objective == null) {
         return;
      }

      try {
         this.objective.unregister();
      } catch (IllegalStateException ignored) {
         // Панель уже удалена — ничего страшного.
      }

      this.objective = null;
   }

   /**
    * Перерисовывает строки. Список идёт сверху вниз, лишние строки обрезаются
    * по {@link #MAX_LINES}, чтобы сервер не ругался на переполнение.
    */
   public void render(List<Component> lines) {
      Objective obj = this.objective;
      if (obj == null) {
         return;
      }

      int count = Math.min(lines.size(), MAX_LINES);

      try {
         for (int i = 0; i < MAX_LINES; i++) {
            Score score = obj.getScore(entry(i));
            if (i < count) {
               score.customName(lines.get(i));
               score.numberFormat(NumberFormat.blank());
               score.setScore(count - i);
            } else if (score.isScoreSet()) {
               score.resetScore();
            }
         }
      } catch (IllegalStateException e) {
         // Панель снесли снаружи (например, /reload) — пересоздадим при следующем тике.
         this.objective = null;
      }
   }

   private static String entry(int index) {
      // Невидимая уникальная строка: цветовой код + сброс. Игрок её не видит,
      // а сервер считает разные строки разными записями скорборда.
      return "\u00A7" + Integer.toHexString(index % 16) + "\u00A7r";
   }
}
