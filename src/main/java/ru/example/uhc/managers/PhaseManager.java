package ru.example.uhc.managers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Фазы UHC и граница мира.
 *
 * <p>Настоящие границы миров двигаются штатной анимацией
 * {@link WorldBorder#changeSize(double, long)} и отвечают за коллизию, урон и
 * загрузку чанков. Анимация серверной границы идёт в серверных тиках и поэтому
 * автоматически подстраивается под /tick rate.
 *
 * <p>Клиент же всегда анимирует границу в своих тиках — 20 в секунду. Если
 * показывать ему серверную анимацию, то на ускоренном сервере стена отстаёт от
 * настоящей (и в неё можно «войти»). Поэтому каждому игроку выдаётся отдельная
 * видимая граница Paper ({@code Player#setWorldBorder}). Она на сервере ничего
 * не ограничивает, а её размер ведёт плагин: раз в проверку (не чаще 20 мс)
 * клиенту отправляется очередной отрезок линейной анимации к цели фазы. В
 * обычном режиме это один отрезок на фазу; перезапуск происходит, только если
 * тайминг разошёлся с настоящей границей (например, после смены /tick rate).
 */
public class PhaseManager {
   /** Стартовый размер границы в обычном мире; в остальных мирах масштабируется. */
   private static final double INITIAL_BORDER = 50.0;
   /** Предупреждение и буфер урона ванильной границы (в блоках обычного мира). */
   private static final int DEFAULT_WARNING_DISTANCE = 5;
   private static final double DEFAULT_DAMAGE_BUFFER = 5.0;
   /** Один тик клиента: именно в этих тиках клиент анимирует границу. */
   private static final long CLIENT_TICK_NANOS = 50_000_000L;
   /** Средняя задержка от прихода пакета до следующего тика клиента. */
   private static final long CLIENT_TICK_HALF_NANOS = CLIENT_TICK_NANOS / 2L;
   /** Допустимое расхождение тайминга видимой и настоящей границы. */
   private static final long DRIFT_LIMIT_NANOS = 100_000_000L;
   /**
    * Допустимое относительное расхождение тайминга: на ускоренных тиках
    * оставшееся время маленькое, и абсолютный порог вызывал бы лишние
    * перезапуски анимации (рывки стены).
    */
   private static final double DRIFT_FRACTION = 0.15;
   /** Чаще этого проверять видимую границу смысла нет. */
   private static final long VIEW_CHECK_INTERVAL_NANOS = 20_000_000L;
   /** Окно измерения частоты тиков: считаем тики за реальное время, а не среднее интервалов. */
   private static final long TPS_WINDOW_NANOS = 1_000_000_000L;
   /** Сколько тиков ждём после старта, чтобы измерить реальную частоту тиков. */
   private static final int TICKS_BEFORE_ATTACH = 5;
   private static final double MIN_TPS = 1.0;

   private final JavaPlugin plugin;
   /** Таймер фаз: срабатывает раз в 20 игровых тиков (игровая секунда). */
   private BukkitTask phaseTask;
   /** Обновляет видимые границы и измеряет частоту серверных тиков. */
   private BukkitTask borderTask;
   private World world;
   /** Настоящие границы всех миров (обычный, Ад, Энд). */
   private List<BorderRef> borders;
   private List<Phase> phases = new ArrayList<>();
   private int currentPhaseIndex;
   private int timeLeft;
   private boolean warningSent;
   /** Идёт ли сейчас анимация настоящей границы. */
   private boolean borderAnimating;
   /** Конечный размер текущей/последней фазы в координатах обычного мира. */
   private double borderTarget = INITIAL_BORDER;
   /** Размер, с которого началась текущая анимация настоящей границы. */
   private double borderStartSize = INITIAL_BORDER;
   private long borderStartGameTime;
   private long borderDurationTicks;
   /** Видимые игрокам границы. */
   private final Map<UUID, PlayerBorder> playerBorders = new HashMap<>();
   private long firstTickNanos;
   private long tpsWindowStartNanos;
   private int tpsWindowTicks;
   private int ticksSeen;
   private double measuredTps = 20.0;
   private long lastViewCheckNanos;
   /** После старта сначала измеряем частоту тиков, а потом уже вешаем видимые границы. */
   private boolean pendingAttach;

   public PhaseManager(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   public void start(World world) {
      this.stop();
      this.world = world;
      this.resetTickRate();
      Location spawn = world.getSpawnLocation();
      this.borders = new ArrayList<>();
      this.borderTarget = INITIAL_BORDER;
      this.borderStartSize = INITIAL_BORDER;
      this.borderAnimating = false;

      for (World current : Bukkit.getWorlds()) {
         double scale = scaleFor(current);
         WorldBorder border = current.getWorldBorder();
         // В Аду координаты в 8 раз мельче: тот же участок карты — это спавн/8
         // и размер/8. В тех же единицах масштабируем предупреждение и буфер
         // урона: иначе в Аду урон начинается далеко за границей, а красная
         // рамка предупреждения горит постоянно (граница там меньше 5 блоков).
         border.setCenter(spawn.getX() * scale, spawn.getZ() * scale);
         border.setSize(INITIAL_BORDER * scale);
         border.setWarningDistance(Math.max(1, (int)Math.round(DEFAULT_WARNING_DISTANCE * scale)));
         border.setDamageBuffer(Math.max(0.5, DEFAULT_DAMAGE_BUFFER * scale));
         this.borders.add(new BorderRef(border, scale));
      }

      this.phases = new ArrayList<>();
      this.phases.add(new Phase("Начальная фаза", PhaseManager.PhaseType.EXPAND, 180, 5000.0));
      this.phases.add(new Phase("Ожидание Фазы 1", PhaseManager.PhaseType.WAIT, 1500, 0.0));
      this.phases.add(new Phase("Фаза 1", PhaseManager.PhaseType.SHRINK, 480, 4000.0));
      this.phases.add(new Phase("Ожидание Фазы 2", PhaseManager.PhaseType.WAIT, 300, 0.0));
      this.phases.add(new Phase("Фаза 2", PhaseManager.PhaseType.SHRINK, 600, 2500.0));
      this.phases.add(new Phase("Ожидание Фазы 3", PhaseManager.PhaseType.WAIT, 300, 0.0));
      this.phases.add(new Phase("Фаза 3", PhaseManager.PhaseType.SHRINK, 720, 500.0));
      this.phases.add(new Phase("Ожидание Финала", PhaseManager.PhaseType.WAIT, 480, 0.0));
      this.phases.add(new Phase("ФИНАЛ", PhaseManager.PhaseType.SHRINK, 600, 75.0));
      this.currentPhaseIndex = 0;
      this.warningSent = false;

      this.beginPhase();
      this.pendingAttach = true;
      this.phaseTask = Bukkit.getScheduler().runTaskTimer(this.plugin, this::phaseTick, 20L, 20L);
      this.borderTask = Bukkit.getScheduler().runTaskTimer(this.plugin, this::borderTick, 1L, 1L);
   }

   private void beginPhase() {
      if (this.phases == null || this.currentPhaseIndex >= this.phases.size()) {
         this.stop();
         return;
      }

      Phase phase = this.phases.get(this.currentPhaseIndex);
      this.timeLeft = phase.durationSeconds;
      this.warningSent = false;

      if (phase.type == PhaseType.WAIT) {
         // У фаз ожидания своей цели нет: граница остаётся такой, какой её
         // сделала последняя фаза сужения/расширения.
         this.borderAnimating = false;
      } else {
         long durationTicks = (long)phase.durationSeconds * 20L;
         this.borderTarget = phase.targetSize;
         this.borderStartSize = this.realOverworldSize();
         this.borderStartGameTime = this.world.getGameTime();
         this.borderDurationTicks = durationTicks;
         this.borderAnimating = true;
         this.animateRealSize(phase.targetSize, durationTicks);
      }

      if (this.currentPhaseIndex > 0) {
         Bukkit.broadcast(Component.text("§6[UHC] Начинается " + phase.name + "!", NamedTextColor.GOLD));
      }

      this.refreshViews();
   }

   /**
    * Мгновенный переход в фазу (0 — «Начальная фаза»).
    *
    * <p>Граница сразу ставится в конечный размер выбранной фазы: это
    * административный переход, а не часть обычной анимации.
    */
   public boolean jumpToPhase(int index) {
      if (!this.isRunning() || this.phases == null || index < 0 || index >= this.phases.size()) {
         return false;
      }

      this.currentPhaseIndex = index;
      Phase phase = this.phases.get(index);
      this.timeLeft = phase.durationSeconds;
      this.warningSent = false;

      double size = this.sizeForPhase(index);
      this.borderTarget = size;
      this.borderAnimating = false;
      this.setRealSize(size);
      this.snapViews();

      Bukkit.broadcast(Component.text("§7[UHC] Фаза переключена: " + phase.name, NamedTextColor.GRAY));
      return true;
   }

   /** Размер (в координатах обычного мира), к которому пришла бы фаза с этим индексом. */
   private double sizeForPhase(int index) {
      for (int i = index; i >= 0; i--) {
         double target = this.phases.get(i).targetSize;
         if (target >= 1.0) {
            return target;
         }
      }

      return INITIAL_BORDER;
   }

   /** Названия всех фаз по порядку — для /uhcphase list и автодополнения. */
   public List<String> getPhaseNames() {
      List<String> names = new ArrayList<>();
      if (this.phases != null) {
         for (Phase phase : this.phases) {
            names.add(phase.name);
         }
      }

      return names;
   }

   /** Индекс текущей фазы (0-based). */
   public int getCurrentPhaseIndex() {
      return this.currentPhaseIndex;
   }

   /** Таймер фаз: раз в игровую секунду. */
   private void phaseTick() {
      if (this.phases == null || this.currentPhaseIndex >= this.phases.size()) {
         return;
      }

      Phase phase = this.phases.get(this.currentPhaseIndex);
      this.timeLeft--;
      if (phase.type == PhaseType.SHRINK && this.timeLeft == 60 && !this.warningSent) {
         this.warningSent = true;
         Bukkit.broadcast(Component.text("§c[UHC] Внимание! Сужение границы начнётся через 1 минуту!", NamedTextColor.RED));
      }

      if (this.timeLeft <= 0) {
         if (phase.type == PhaseType.SHRINK) {
            if (this.currentPhaseIndex + 2 < this.phases.size()) {
               Phase nextShrink = this.phases.get(this.currentPhaseIndex + 2);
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

         if (phase.type != PhaseType.WAIT && this.borderAnimating) {
            // Гарантируем конечный размер: анимация могла не попасть ровно в
            // последний тик, а следующая фаза должна стартовать от точной цели.
            // Если границу забрали себе командой /worldborder, не возвращаем её.
            this.setRealSize(phase.targetSize);
            this.borderAnimating = false;
         }

         this.currentPhaseIndex++;
         this.beginPhase();
      }
   }

   /**
    * Проверяет и при необходимости подправляет видимые игрокам границы.
    *
    * <p>Заодно измеряет реальную частоту серверных тиков: она нужна, чтобы
    * переводить оставшиеся тики фазы в реальные секунды, в которых живёт
    * клиентская анимация.
    */
   private void borderTick() {
      long now = System.nanoTime();
      this.recordTickTime(now);
      if (this.world == null) {
         return;
      }

      this.checkRealBorders();

      if (this.pendingAttach) {
         if (this.ticksSeen < TICKS_BEFORE_ATTACH) {
            return;
         }

         this.pendingAttach = false;
         for (Player player : Bukkit.getOnlinePlayers()) {
            this.attachBorder(player);
         }
         this.lastViewCheckNanos = 0L;
      }

      if (now - this.lastViewCheckNanos < VIEW_CHECK_INTERVAL_NANOS) {
         return;
      }

      this.lastViewCheckNanos = now;
      this.updateViews(now);
   }

   /**
    * Сверяет настоящие границы с тем, что ожидает плагин.
    *
    * <p>Если размер границы в каком-то мире не совпадает с ожидаемым (например,
    * администратор выполнил /worldborder set), плагин перестаёт вести анимацию
    * и принимает настоящее значение как новую цель: видимая граница должна
    * показывать то, что реально ограничивает игрока.
    */
   private void checkRealBorders() {
      if (this.borders == null || !this.isRunning()) {
         return;
      }

      for (BorderRef ref : this.borders) {
         double expected = this.expectedRealSize(ref.scale);
         double actual = ref.border.getSize();
         if (Math.abs(actual - expected) > this.realTolerance(ref.scale)) {
            this.adoptRealBorder(actual, ref.scale);
            return;
         }
      }
   }

   /** Размер настоящей границы в этом мире, если бы её никто не трогал извне. */
   private double expectedRealSize(double scale) {
      double overworld;
      if (this.borderAnimating && this.borderDurationTicks > 0L) {
         long elapsed = this.world.getGameTime() - this.borderStartGameTime;
         double progress = (double)elapsed / (double)this.borderDurationTicks;
         progress = Math.max(0.0, Math.min(1.0, progress));
         overworld = this.borderStartSize + (this.borderTarget - this.borderStartSize) * progress;
      } else {
         overworld = this.borderTarget;
      }

      return Math.max(1.0, overworld * scale);
   }

   /** Насколько настоящее значение может разойтись с ожидаемым без вмешательства извне. */
   private double realTolerance(double scale) {
      double tolerance = 0.01;
      if (this.borderAnimating && this.borderDurationTicks > 0L) {
         double step = Math.abs(this.borderTarget - this.borderStartSize) / (double)this.borderDurationTicks;
         // Два тика — запас на то, что граница и таймер фаз тикают в разном порядке.
         tolerance += 2.0 * step * scale;
      }

      return tolerance;
   }

   /** Границу изменили в обход плагина: принимаем её размер и показываем игрокам. */
   private void adoptRealBorder(double actualLocal, double scale) {
      double overworld = Math.max(1.0, actualLocal / scale);
      this.borderTarget = overworld;
      this.borderAnimating = false;
      this.setRealSize(overworld);
      this.snapViews();
   }

   private void updateViews(long now) {
      double tps = this.effectiveTps();
      for (PlayerBorder view : new ArrayList<>(this.playerBorders.values())) {
         this.updateView(view, now, tps);
      }
   }

   private void refreshViews() {
      if (this.playerBorders.isEmpty()) {
         return;
      }

      this.updateViews(System.nanoTime());
   }

   private void updateView(PlayerBorder view, long now, double tps) {
      Player player = view.player;
      if (player == null || !player.isOnline()) {
         return;
      }

      World playerWorld = player.getWorld();
      if (!playerWorld.getName().equals(view.worldName)) {
         // Игрок сменил мир, а событие мы почему-то не получили — пересобираем
         // границу для нового мира.
         this.attachBorder(player);
         return;
      }

      double target = this.visibleTarget(playerWorld);
      long remainingTicks = this.remainingBorderTicks();
      boolean moving = this.borderAnimating && remainingTicks > 0L;
      long oneWayNanos = oneWayNanos(player);
      long receiptNanos = now + oneWayNanos;

      if (moving) {
         double current = view.valueAt(receiptNanos);

         if (!view.animated || Math.abs(view.to - target) > 1.0E-6) {
            if (Math.abs(current - target) <= 1.0E-6) {
               this.stopView(view, target, now);
            } else {
               this.rearmBorder(view, player, target, true, remainingTicks, receiptNanos, now, tps);
            }

            return;
         }

         if (Math.abs(current - target) <= 1.0E-6) {
            return;
         }

         long clientRemaining = view.endNanos() - now;
         long realRemaining = (long)((double)remainingTicks / tps * 1.0E9);
         long limit = Math.max(DRIFT_LIMIT_NANOS, (long)(realRemaining * DRIFT_FRACTION));
         if (Math.abs(clientRemaining - realRemaining) > limit) {
            this.rearmBorder(view, player, target, true, remainingTicks, receiptNanos, now, tps);
         }

         return;
      }

      // Настоящая граница уже стоит на месте — показываем ровно её размер.
      double real = Math.max(1.0, playerWorld.getWorldBorder().getSize());
      if (view.animated) {
         if (Math.abs(view.to - real) > 1.0E-6) {
            this.rearmBorder(view, player, real, false, 0L, receiptNanos, now, tps);
            return;
         }

         long clientRemaining = view.endNanos() - now;
         if (clientRemaining <= 0L) {
            // Клиентская анимация по нашей же модели уже закончилась.
            view.setStatic(real, now);
            return;
         }

         if (clientRemaining > DRIFT_LIMIT_NANOS && Math.abs(view.valueAt(receiptNanos) - real) > 1.0E-6) {
            this.rearmBorder(view, player, real, false, 0L, receiptNanos, now, tps);
         }

         return;
      }

      if (Math.abs(view.from - real) > 1.0E-6) {
         // Размер поменялся рывком (например, /worldborder) — показываем как есть.
         this.stopView(view, real, now);
      }
   }

   /**
    * Запускает новый отрезок клиентской анимации.
    *
    * <p>Сначала на видимую границу ставится текущее значение (оно совпадает с
    * тем, что игрок уже видит), затем — линейная анимация до цели. Длительность
    * считается в клиентских тиках; задержка сети и полтика до следующего тика
    * клиента вычитаются, чтобы финиш совпал с настоящей границей.
    */
   private void rearmBorder(
      PlayerBorder view,
      Player player,
      double target,
      boolean moving,
      long remainingTicks,
      long receiptNanos,
      long now,
      double tps
   ) {
      double current = Math.max(1.0, view.valueAt(receiptNanos));
      long clientTicks;

      if (moving) {
         double realRemaining = remainingTicks / tps * 1.0E9;
         double available = realRemaining - (receiptNanos - now) - CLIENT_TICK_HALF_NANOS;
         clientTicks = Math.max(1L, Math.round(available / CLIENT_TICK_NANOS));
      } else {
         // Настоящая граница уже на цели; догоняем за один клиентский тик.
         clientTicks = 1L;
      }

      if (Math.abs(current - target) <= 1.0E-6) {
         this.stopView(view, target, now);
         return;
      }

      view.border.setSize(current);
      view.border.changeSize(target, clientTicks);
      view.setAnimated(current, target, receiptNanos + CLIENT_TICK_HALF_NANOS, clientTicks);
   }

   private void stopView(PlayerBorder view, double target, long now) {
      view.border.setSize(target);
      view.setStatic(target, now);
   }

   /**
    * Показывает игроку границу его текущего мира.
    *
    * <p>Берёт размер и центр настоящей границы этого мира, поэтому Ад сразу
    * получает свои масштабированные координаты. Виртуальная граница не умеет
    * масштабироваться сама, да и не должна: она только для картинки.
    */
   private void attachBorder(Player player) {
      if (!player.isOnline()) {
         return;
      }

      World playerWorld = player.getWorld();
      WorldBorder real = playerWorld.getWorldBorder();
      PlayerBorder view = this.playerBorders.get(player.getUniqueId());
      if (view == null) {
         WorldBorder border = Bukkit.getServer().createWorldBorder();
         view = new PlayerBorder(player, border);
         this.playerBorders.put(player.getUniqueId(), view);
      } else {
         view.player = player;
      }

      view.worldName = playerWorld.getName();
      view.border.setCenter(real.getCenter().getX(), real.getCenter().getZ());
      view.border.setWarningTimeTicks(real.getWarningTimeTicks());
      view.border.setWarningDistance(real.getWarningDistance());
      double size = Math.max(1.0, real.getSize());
      view.border.setSize(size);
      view.setStatic(size, System.nanoTime());
      player.setWorldBorder(view.border);
   }

   /** Мгновенно ставит видимые границы в их текущий настоящий размер. */
   private void snapViews() {
      if (this.playerBorders.isEmpty()) {
         return;
      }

      long now = System.nanoTime();
      for (PlayerBorder view : this.playerBorders.values()) {
         Player player = view.player;
         if (player != null && player.isOnline()) {
            WorldBorder real = player.getWorld().getWorldBorder();
            this.stopView(view, Math.max(1.0, real.getSize()), now);
         }
      }
   }

   /** Игрок зашёл / возродился / сменил мир: заново показываем ему видимую границу. */
   public void refreshPlayer(Player player) {
      if (!this.isRunning()) {
         return;
      }

      this.attachBorder(player);
      PlayerBorder view = this.playerBorders.get(player.getUniqueId());
      if (view != null) {
         this.updateView(view, System.nanoTime(), this.effectiveTps());
      }
   }

   public void handleJoin(Player player) {
      if (!this.isRunning() || this.pendingAttach) {
         return;
      }

      this.refreshPlayer(player);
   }

   public void handleQuit(Player player) {
      this.playerBorders.remove(player.getUniqueId());
   }

   /** Игрок появился в новом мире: клиент уже получил границу этого мира, вернём видимую. */
   public void handleWorldChange(Player player) {
      this.refreshPlayer(player);
   }

   /** Возрождение: клиент получает границу мира заново, поэтому видимую тоже переставляем. */
   public void handleRespawn(Player player) {
      this.refreshPlayer(player);
   }

   private void animateRealSize(double overworldSize, long durationTicks) {
      for (BorderRef ref : this.borders) {
         double local = Math.max(1.0, overworldSize * ref.scale);
         ref.border.changeSize(local, durationTicks);
      }
   }

   /** Текущий размер настоящей границы обычного мира. */
   private double realOverworldSize() {
      if (this.borders != null) {
         for (BorderRef ref : this.borders) {
            if (ref.scale == 1.0) {
               return Math.max(1.0, ref.border.getSize());
            }
         }
      }

      return this.borderTarget;
   }

   private void setRealSize(double overworldSize) {
      for (BorderRef ref : this.borders) {
         double local = Math.max(1.0, overworldSize * ref.scale);
         if (Math.abs(ref.border.getSize() - local) > 1.0E-6) {
            ref.border.setSize(local);
         }
      }
   }

   /** Размер, который должна показывать видимая граница в этом мире. */
   private double visibleTarget(World playerWorld) {
      return Math.max(1.0, this.borderTarget * scaleFor(playerWorld));
   }

   private long remainingBorderTicks() {
      if (!this.borderAnimating) {
         return 0L;
      }

      long elapsed = this.world.getGameTime() - this.borderStartGameTime;
      return Math.max(0L, this.borderDurationTicks - elapsed);
   }

   private long oneWayNanos(Player player) {
      return Math.max(0, player.getPing()) * 1_000_000L / 2L;
   }

   private double effectiveTps() {
      double tps = this.measuredTps;
      float target = Bukkit.getServerTickManager().getTickRate();
      if (target > 0.0F && target < tps) {
         tps = target;
      }

      return Math.max(MIN_TPS, tps);
   }

   /**
    * Запоминает момент тика и обновляет оценку частоты серверных тиков.
    *
    * <p>Частота считается как число тиков за реальное окно времени, а не как
    * среднее интервалов между тиками: на /tick rate 9999 сервер выдаёт тики
    * неровными пачками (то густо, то с паузой), и среднее интервалов давало
    * скачущую оценку. Из-за неё «оставшееся время» прыгало, плагин постоянно
    * перезапускал анимацию видимой границы, и стена дёргалась.
    */
   private void recordTickTime(long now) {
      this.ticksSeen++;
      if (this.firstTickNanos == 0L) {
         this.firstTickNanos = now;
         this.tpsWindowStartNanos = now;
         this.tpsWindowTicks = 0;
         return;
      }

      this.tpsWindowTicks++;
      long elapsed = now - this.tpsWindowStartNanos;
      if (elapsed >= TPS_WINDOW_NANOS) {
         this.measuredTps = this.tpsWindowTicks * 1.0E9 / (double)elapsed;
         this.tpsWindowStartNanos = now;
         this.tpsWindowTicks = 0;
      } else if (this.ticksSeen <= TICKS_BEFORE_ATTACH + 1) {
         // Грубая оценка по первым тикам, чтобы повесить границу, не дожидаясь окна.
         long span = now - this.firstTickNanos;
         if (span > 0L) {
            this.measuredTps = (this.ticksSeen - 1) * 1.0E9 / (double)span;
         }
      }
   }

   private void resetTickRate() {
      this.firstTickNanos = 0L;
      this.tpsWindowStartNanos = 0L;
      this.tpsWindowTicks = 0;
      this.ticksSeen = 0;
      this.measuredTps = 20.0;
      this.lastViewCheckNanos = 0L;
   }

   private String formatTime(int totalSeconds) {
      int minutes = totalSeconds / 60;
      int seconds = totalSeconds % 60;
      return String.format("%d:%02d", minutes, seconds);
   }

   public void stop() {
      if (this.phaseTask != null) {
         this.phaseTask.cancel();
         this.phaseTask = null;
      }

      if (this.borderTask != null) {
         this.borderTask.cancel();
         this.borderTask = null;
      }

      if (this.borderAnimating && this.borders != null) {
         // Останавливаем настоящую границу там, где она сейчас, и снимаем
         // видимые: после конца игры игроки должны видеть обычную границу мира.
         for (BorderRef ref : this.borders) {
            ref.border.setSize(ref.border.getSize());
         }
      }

      this.borderAnimating = false;
      this.pendingAttach = false;

      if (!this.playerBorders.isEmpty()) {
         for (PlayerBorder view : this.playerBorders.values()) {
            Player player = view.player;
            if (player != null && player.isOnline() && player.getWorldBorder() == view.border) {
               player.setWorldBorder(null);
            }
         }

         this.playerBorders.clear();
      }
   }

   /** Идёт ли сейчас отсчёт фаз. */
   public boolean isRunning() {
      return this.phaseTask != null;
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

      return this.phases.get(this.currentPhaseIndex).type == PhaseType.SHRINK;
   }

   /** Сейчас граница расширяется. */
   public boolean isExpanding() {
      if (this.phases == null || this.currentPhaseIndex >= this.phases.size()) {
         return false;
      }

      return this.phases.get(this.currentPhaseIndex).type == PhaseType.EXPAND;
   }

   /**
    * Во сколько раз координаты мира мельче координат обычного мира.
    * Ваниль масштабирует Ад 1:8 (1 блок Ада = 8 блоков обычного мира),
    * Энд и остальные миры живут в тех же координатах.
    */
   private static double scaleFor(World world) {
      return world.getEnvironment() == World.Environment.NETHER ? 0.125 : 1.0;
   }

   /** Настоящая граница мира вместе с её масштабом относительно обычного мира. */
   private static final class BorderRef {
      final WorldBorder border;
      final double scale;

      BorderRef(WorldBorder border, double scale) {
         this.border = border;
         this.scale = scale;
      }
   }

   /**
    * Видимая игроку граница и модель её текущей клиентской анимации.
    *
    * <p>Клиент анимирует размер линейно между тиками; {@code from}/{@code to} и
    * {@code startNanos}/{@code durationTicks} описывают именно эту линию.
    * {@code startNanos} — момент, когда анимация реально начинается на клиенте
    * (после задержки сети и до следующего клиентского тика).
    * {@code durationTicks} — длительность в клиентских тиках (20 Гц): клиент
    * уменьшает счётчик ровно на 1 за тик, поэтому время окончания считается
    * как {@code startNanos + durationTicks * CLIENT_TICK_NANOS}.
    */
   private static final class PlayerBorder {
      final WorldBorder border;
      Player player;
      String worldName;
      double from;
      double to;
      long startNanos;
      long durationTicks;
      boolean animated;

      PlayerBorder(Player player, WorldBorder border) {
         this.player = player;
         this.border = border;
      }

      void setStatic(double size, long now) {
         this.from = size;
         this.to = size;
         this.startNanos = now;
         this.durationTicks = 0L;
         this.animated = false;
      }

      void setAnimated(double from, double to, long startNanos, long durationTicks) {
         this.from = from;
         this.to = to;
         this.startNanos = startNanos;
         this.durationTicks = durationTicks;
         this.animated = durationTicks > 0L;
      }

      /** Момент, когда клиентская анимация должна закончиться (по клиентским тикам). */
      long endNanos() {
         return this.startNanos + this.durationTicks * CLIENT_TICK_NANOS;
      }

      double valueAt(long timeNanos) {
         if (!this.animated || timeNanos <= this.startNanos) {
            return this.from;
         }

         long end = endNanos();
         if (timeNanos >= end) {
            return this.to;
         }

         double progress = (double)(timeNanos - this.startNanos) / (double)(this.durationTicks * CLIENT_TICK_NANOS);
         return this.from + (this.to - this.from) * progress;
      }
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
