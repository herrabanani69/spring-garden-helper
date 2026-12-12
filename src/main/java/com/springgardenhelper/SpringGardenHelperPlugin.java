package com.springgardenhelper;

import com.google.inject.Provides;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldArea;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameTick;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/**
 * Spring garden helper. The eight spring elementals walk fixed loops,
 * so it can show where each one walks over the next few ticks. The route goes through safe-spot tiles one
 * click at a time (the spots from the old Spring Garden plugin). For the first two moves, past the elemental
 * in the long entrance corridor, it counts down to the tick to click, by simulating the run like the winter
 * plugin. The later spots only show the next one to click until their paths have been measured.
 */
@PluginDescriptor(
    name = "Spring Garden Helper",
    description = "Tells you exactly when to click in the Spring Garden. Made for early-game ironmen training Herblore.",
    tags = {"sorceress", "garden", "spring", "herbs", "sqirk", "thieving"})
public class SpringGardenHelperPlugin extends Plugin {
  @Inject private Client client;
  @Inject private SpringGardenHelperConfig config;
  @Inject private OverlayManager overlayManager;
  @Inject private net.runelite.client.ui.overlay.infobox.InfoBoxManager infoBoxManager;
  @Inject private net.runelite.client.game.ItemManager itemManager;

  private static final int FIRST_ID = 2956;
  private static final WorldPoint CENTRE = new WorldPoint(2928, 5467, 0);
  private static final int SOUND_LOW = 3817;
  private static final int SOUND_HIGH = 3818;

  /** Patrols of elementals 2956 to 2963, one tile per tick. */
  static final int[][][] LOOPS = {
    {{2922, 5464}, {2922, 5463}, {2922, 5462}, {2922, 5461}, {2922, 5460}, {2922, 5459}, {2922, 5460}, {2922, 5461}, {2922, 5462}, {2922, 5463}, {2922, 5464}, {2922, 5465}, {2922, 5466}, {2922, 5467}, {2922, 5468}, {2922, 5469}, {2922, 5470}, {2922, 5471}, {2922, 5470}, {2922, 5469}, {2922, 5468}, {2922, 5467}, {2922, 5466}, {2922, 5465}},
    {{2924, 5461}, {2924, 5462}, {2924, 5463}, {2925, 5463}, {2926, 5463}, {2927, 5463}, {2928, 5463}, {2928, 5462}, {2928, 5461}, {2927, 5461}, {2926, 5461}, {2925, 5461}},
    {{2926, 5458}, {2925, 5458}, {2924, 5458}, {2924, 5459}, {2924, 5460}, {2924, 5461}, {2925, 5461}, {2926, 5461}, {2926, 5460}, {2926, 5459}},
    {{2929, 5458}, {2928, 5458}, {2928, 5459}, {2928, 5460}, {2929, 5460}, {2930, 5460}, {2931, 5460}, {2932, 5460}, {2933, 5460}, {2934, 5460}, {2934, 5459}, {2934, 5458}, {2933, 5458}, {2932, 5458}, {2931, 5458}, {2930, 5458}},
    {{2935, 5465}, {2935, 5464}, {2935, 5463}, {2935, 5462}, {2935, 5461}, {2935, 5462}, {2935, 5463}, {2935, 5464}, {2935, 5465}, {2935, 5466}, {2935, 5467}, {2935, 5468}, {2935, 5467}, {2935, 5466}},
    {{2930, 5469}, {2929, 5469}, {2928, 5469}, {2929, 5469}, {2930, 5469}, {2931, 5469}, {2932, 5469}, {2933, 5469}, {2934, 5469}, {2935, 5469}, {2934, 5469}, {2933, 5469}, {2932, 5469}, {2931, 5469}},
    {{2925, 5473}, {2925, 5472}, {2925, 5471}, {2925, 5470}, {2925, 5469}, {2925, 5468}, {2925, 5467}, {2925, 5466}, {2925, 5465}, {2925, 5464}, {2925, 5465}, {2925, 5466}, {2925, 5467}, {2925, 5468}, {2925, 5469}, {2925, 5470}, {2925, 5471}, {2925, 5472}, {2925, 5473}, {2925, 5474}, {2925, 5475}, {2925, 5474}},
    {{2931, 5476}, {2931, 5477}, {2931, 5476}, {2931, 5475}, {2931, 5474}, {2931, 5473}, {2931, 5472}, {2931, 5471}, {2931, 5470}, {2931, 5471}, {2931, 5472}, {2931, 5473}, {2931, 5474}, {2931, 5475}},
  };

  /** Start tile just inside the gate, then the safe spots in order. */
  static final int[][] SPOTS = {
    {2921, 5473}, {2923, 5465}, {2923, 5459}, {2926, 5468}, {2928, 5470}, {2930, 5470}, {2932, 5465},
  };

  /**
   * Measured or estimated run paths for the moves we can time so far: from spot i to spot i+1, where you
   * are at the end of each tick and the tile passed through during it. After arriving you stand there.
   */
  static final int[][][] LEG_PATH = {
    {{2923, 5473}, {2923, 5471}, {2922, 5470}, {2922, 5468}, {2922, 5466}, {2923, 5465}},
    {{2922, 5464}, {2922, 5462}, {2922, 5460}, {2923, 5459}},
    {{2924, 5460}, {2924, 5462}, {2925, 5463}, {2925, 5465}, {2925, 5467}, {2926, 5468}},
    {{2925, 5469}, {2926, 5470}, {2928, 5470}},
    {{2929, 5469}, {2930, 5470}},
    {{2932, 5469}, {2933, 5468}, {2932, 5466}, {2932, 5465}},
  };
  static final int[][][] LEG_MID = {
    {{2922, 5473}, {2923, 5472}, {2922, 5470}, {2922, 5469}, {2922, 5467}, {2922, 5465}},
    {{2922, 5464}, {2922, 5463}, {2922, 5461}, {2923, 5459}},
    {{2924, 5460}, {2924, 5461}, {2925, 5463}, {2925, 5464}, {2925, 5466}, {2926, 5468}},
    {{2925, 5469}, {2926, 5470}, {2927, 5470}},
    {{2929, 5469}, {2930, 5470}},
    {{2931, 5469}, {2933, 5468}, {2932, 5467}, {2932, 5465}},
  };
  /**
   * One click from the start straight to spot 2: the path runs down the whole corridor (measured), so it only
   * works when the first elemental is just far enough ahead to turn beside spot 2 as you arrive.
   */
  static final int[][] START_TO_2 = {
    {2923, 5473}, {2923, 5471}, {2922, 5470}, {2922, 5468}, {2922, 5466}, {2922, 5464}, {2922, 5462}, {2922, 5460}, {2923, 5459},
  };
  static final int[][] START_TO_2_MID = {
    {2922, 5473}, {2923, 5472}, {2922, 5470}, {2922, 5469}, {2922, 5467}, {2922, 5465}, {2922, 5463}, {2922, 5461}, {2923, 5459},
  };

  /** Herbs route: the last move goes from spot 5 to the tile by the herb patch instead of the tree. */
  static final int[] HERB_TILE = {2934, 5474};
  static final int[][] HERB_PATH = {{2932, 5469}, {2933, 5470}, {2934, 5472}, {2934, 5474}};
  static final int[][] HERB_MID = {{2931, 5469}, {2933, 5470}, {2934, 5471}, {2934, 5473}};

  /** Set while planning the other route, so both final tiles can show their numbers. */
  private Boolean routeOverride;
  /** Planned tick to click the other route's final tile (-1 if none). */
  private int otherFinal = -1;

  private boolean herbs() {
    if (routeOverride != null) {
      return routeOverride;
    }
    return config.route() == SpringGardenHelperConfig.Route.HERBS;
  }

  /** Spot i on the chosen route (the last one is the tree or the herb tile). */
  private int[] spot(int i) {
    return i == SPOTS.length - 1 && herbs() ? HERB_TILE : SPOTS[i];
  }

  private int[][][] legs(boolean mid) {
    int[][][] base = mid ? LEG_MID : LEG_PATH;
    if (!herbs()) {
      return base;
    }
    int[][][] out = base.clone();
    out[out.length - 1] = mid ? HERB_MID : HERB_PATH;
    return out;
  }

  /** How long you stand on the spot after arriving, that also has to be safe. */
  private static final int STAND_TICKS = 12;

  private final int[] offset = new int[8];
  private final boolean[] known = new boolean[8];
  private final WorldPoint[] prev = new WorldPoint[8];
  /** Elementals trapped off their loop (e.g. behind a wall, still chasing you): where they stand. */
  private final boolean[] stuck = new boolean[8];
  private final int[][] stuckAt = new int[8][];
  private final int[] stillTicks = new int[8];
  private boolean near;
  private int spotIndex = -1;
  private int countdown = -1;
  /** The spot to click next (usually the next one; later if skipping is just as quick). */
  private int targetSpot = -1;
  /** True while you are a tick away from the spot the instructions are for. */
  private boolean early;
  /** The game tick the current plan and countdown were worked out on. */
  private int lastTick;
  /** Planned tick to click each spot (-1 if it is not part of the plan, e.g. skipped). */
  private final int[] plan = new int[SPOTS.length];
  /** From which spots skipping is offered: the spots after them lie on the way to the later ones. */
  private static final int FIRST_SKIP_SPOT = 3;
  private final java.util.Map<Long, Boolean> sight = new java.util.HashMap<>();
  private final Overlay overlay = new SpringOverlay();

  @Provides
  SpringGardenHelperConfig provideConfig(ConfigManager configManager) {
    return configManager.getConfig(SpringGardenHelperConfig.class);
  }

  @Inject private ConfigManager configManager;

  @Override
  protected void startUp() {
    overlayManager.add(overlay);
  }

  /** ::spring herbs or ::spring tree switches the route without opening the settings. */
  @Subscribe
  public void onCommandExecuted(net.runelite.api.events.CommandExecuted event) {
    if (!"spring".equalsIgnoreCase(event.getCommand()) || event.getArguments().length == 0) {
      return;
    }
    String a = event.getArguments()[0].toLowerCase();
    SpringGardenHelperConfig.Route r = a.startsWith("herb") ? SpringGardenHelperConfig.Route.HERBS
        : a.startsWith("tree") || a.startsWith("sq") ? SpringGardenHelperConfig.Route.SQIRK : null;
    if (r == null) {
      return;
    }
    configManager.setConfiguration("springGardenHelper", "route", r);
    client.addChatMessage(net.runelite.api.ChatMessageType.GAMEMESSAGE, "", "Spring Garden Helper: route set to " + r + ".", null);
  }

  @Override
  protected void shutDown() {
    if (qualityBox != null) {
      infoBoxManager.removeInfoBox(qualityBox);
      qualityBox = null;
    }
    tables = null;
    overlayManager.remove(overlay);
    for (int i = 0; i < 8; i++) {
      known[i] = false;
      prev[i] = null;
      stuck[i] = false;
      stillTicks[i] = 0;
    }
    near = false;
    sight.clear();
  }

  @Subscribe
  public void onGameTick(GameTick event) {
    Player me = client.getLocalPlayer();
    if (me == null) {
      return;
    }
    WorldPoint here = me.getWorldLocation();
    near = here.getPlane() == 0 && here.distanceTo2D(CENTRE) <= 20;
    if (!near) {
      return;
    }
    int tick = client.getTickCount();
    lastTick = tick;
    for (NPC npc : client.getTopLevelWorldView().npcs()) {
      if (npc == null) {
        continue;
      }
      int e = npc.getId() - FIRST_ID;
      if (e >= 0 && e < 8) {
        sync(e, npc.getWorldLocation(), tick);
      }
    }
    spotIndex = -1;
    early = false;
    for (int i = 0; i < SPOTS.length; i++) {
      if (same(spot(i), here)) {
        spotIndex = i;
      }
    }
    // On the way to a spot? Then already work out the move after it, counted from now.
    int base = tick;
    int arrive = 0;
    if (spotIndex < 0) {
      LocalPoint dest = client.getLocalDestinationLocation();
      if (dest != null) {
        WorldPoint d = WorldPoint.fromLocal(client, dest);
        for (int i = 1; i < SPOTS.length; i++) {
          if (same(spot(i), d)) {
            int a = ticksToArrive(i, here);
            if (a > 0 && a <= 20) {
              spotIndex = i;
              early = true;
              arrive = a;
              base = tick + a;
            }
          }
        }
      }
    }
    countdown = -1;
    targetSpot = -1;
    java.util.Arrays.fill(plan, -1);
    otherFinal = -1;
    if (spotIndex >= 0 && spotIndex < legCount() && knownCount() == 8) {
      int[] d = planRoute(spotIndex, base, plan);
      if (d != null) {
        countdown = d[0];
        targetSpot = d[1];
      }
      if (spotIndex < SPOTS.length - 1) {
        // The other route too, for its final tile only.
        int[] other = new int[SPOTS.length];
        routeOverride = !herbs();
        try {
          planRoute(spotIndex, base, other);
        } finally {
          routeOverride = null;
        }
        otherFinal = other[SPOTS.length - 1];
      }
      if (early && countdown >= 0) {
        countdown += arrive; // counted from now; never 0 before you have landed
      }
    }
    // The text above your head follows whichever you went for last.
    if (same(HERB_TILE, here) && config.route() != SpringGardenHelperConfig.Route.HERBS) {
      configManager.setConfiguration("springGardenHelper", "route", SpringGardenHelperConfig.Route.HERBS);
    } else if (same(SPOTS[SPOTS.length - 1], here) && config.route() != SpringGardenHelperConfig.Route.SQIRK) {
      configManager.setConfiguration("springGardenHelper", "route", SpringGardenHelperConfig.Route.SQIRK);
    }
    updateQuality(tick);
    if (config.sounds() && countdown >= 0 && countdown <= 3) {
      client.playSoundEffect(countdown == 0 ? SOUND_HIGH : SOUND_LOW);
    }
  }

  /** Timed moves on the chosen route: to the tree, or (herbs) only as far as spot 5 until that last move is measured. */
  private int legCount() {
    return LEG_PATH.length;
  }

  private int knownCount() {
    int n = 0;
    for (int e = 0; e < 8; e++) {
      if (known[e] || stuck[e]) {
        n++;
      }
    }
    return n;
  }

  private void sync(int e, WorldPoint now, int tick) {
    int[][] loop = LOOPS[e];
    int p = loop.length;
    if (known[e]) {
      if (same(loop[mod(tick - offset[e], p)], now)) {
        prev[e] = now;
        return;
      }
      if (now.equals(prev[e]) && same(loop[mod(tick - 1 - offset[e], p)], now)) {
        offset[e]++;
        prev[e] = now;
        return;
      }
    }
    int found = -1;
    int count = 0;
    for (int i = 0; i < p; i++) {
      if (same(loop[i], now) && (prev[e] == null || same(loop[mod(i - 1, p)], prev[e]))) {
        found = i;
        count++;
      }
    }
    if (count != 1) {
      found = -1;
      count = 0;
      for (int i = 0; i < p; i++) {
        if (same(loop[i], now)) {
          found = i;
          count++;
        }
      }
    }
    if (count == 1) {
      offset[e] = tick - found;
      known[e] = true;
      stuck[e] = false;
      stillTicks[e] = 0;
    } else if (count == 0) {
      known[e] = false;
      stillTicks[e] = now.equals(prev[e]) ? stillTicks[e] + 1 : 0;
      if (stillTicks[e] >= 3) {
        stuck[e] = true;
        stuckAt[e] = new int[] {now.getX(), now.getY()};
      } else {
        stuck[e] = false;
      }
    }
    prev[e] = now;
  }

  private int[] at(int e, int t) {
    if (stuck[e]) {
      return stuckAt[e];
    }
    int[][] loop = LOOPS[e];
    return loop[mod(t - offset[e], loop.length)];
  }

  /** Plans the route from spot s0 (standing there at tick base): fills out[] with click ticks, returns the first move. */
  private int[] planRoute(int s0, int base, int[] out) {
    java.util.Arrays.fill(out, -1);
    int[] d = decide(s0, base);
    int b = base;
    int[] step = d;
    for (int guard = 0; step != null && guard < SPOTS.length; guard++) {
      int click = b + step[0];
      out[step[1]] = click;
      b = click + step[2];
      int s = step[1];
      step = s < legCount() ? decide(s, b) : null;
    }
    return d;
  }

  /**
   * The best next move from spot s when you stand there at tick base: {ticks to wait, spot to click,
   * ticks the run takes}, or null if nothing is safe within 300 ticks.
   */
  private int[] decide(int s, int base) {
    int k = firstSafe(s, 1, base, 300);
    int target = s + 1;
    int len = legs(false)[s].length;
    if (config.skips() && s == 0) {
      int limit = k < 0 ? 300 : k;
      for (int j = 0; j <= limit; j++) {
        if (legSafe(START_TO_2, START_TO_2_MID, base + 1 + j)) {
          k = j;
          target = 2;
          len = START_TO_2.length;
          break;
        }
      }
    }
    if (config.skips() && s >= FIRST_SKIP_SPOT) {
      int limit = k < 0 ? 300 : k;
      for (int n = legCount() - s; n >= 2; n--) {
        int j = firstSafe(s, n, base, limit);
        if (j >= 0) {
          k = j;
          target = s + n;
          len = joined(legs(false), s, n).length;
          break;
        }
      }
    }
    return k < 0 ? null : new int[] {k, target, len};
  }

  /**
   * Ticks until you reach spot `to` from where you are: found along the measured paths into that spot,
   * otherwise estimated from the distance (running covers 2 tiles a tick).
   */
  private int ticksToArrive(int to, WorldPoint here) {
    for (int from = 0; from < to; from++) {
      int[][] path = joined(legs(false), from, to - from);
      for (int j = 0; j < path.length; j++) {
        if (same(path[j], here)) {
          return path.length - 1 - j;
        }
      }
    }
    if (to == 2) {
      for (int j = 0; j < START_TO_2.length; j++) {
        if (same(START_TO_2[j], here)) {
          return START_TO_2.length - 1 - j;
        }
      }
    }
    int[] p = spot(to);
    int d = Math.max(Math.abs(p[0] - here.getX()), Math.abs(p[1] - here.getY()));
    return (d + 1) / 2;
  }

  /** Ticks to wait before a move over `count` legs from spot `from` is safe, up to `limit`, or -1. */
  private int firstSafe(int from, int count, int tick, int limit) {
    int[][] path = joined(legs(false), from, count);
    int[][] mid = joined(legs(true), from, count);
    for (int k = 0; k <= limit; k++) {
      if (legSafe(path, mid, tick + 1 + k)) {
        return k;
      }
    }
    return -1;
  }

  /** Legs from..from+count-1 run one after another without stopping (one click to the last spot). */
  // ---------- world quality ----------

  /** Walking back from the pick, teleport and walk to the start tile (measured): ticks added per loop. */
  private static final int LOOP_EXTRA = 18;
  private static final int CLIENT_IRIT = 259;
  /** For each possible move, for each elemental, for each point in its loop when you set off: would it see you? */
  private java.util.Map<String, boolean[][]> tables;
  private java.util.Map<String, Integer> tableLen;
  private boolean tablesHerbs;
  private int[] qualityOffsets;
  private int qualityAt = -1000;
  private double quality = -1;
  private int catchElemental = -1;
  private double catchQuality = -1;
  private net.runelite.client.ui.overlay.infobox.InfoBox qualityBox;

  private void buildTables() {
    tables = new java.util.HashMap<>();
    tableLen = new java.util.HashMap<>();
    tablesHerbs = herbs();
    int n = legCount();
    for (int a = 0; a < n; a++) {
      for (int b = a + 1; b <= n; b++) {
        if (b == a + 1 || a >= FIRST_SKIP_SPOT) {
          addTable(a + "-" + b, joined(legs(false), a, b - a), joined(legs(true), a, b - a));
        }
      }
    }
    addTable("d", START_TO_2, START_TO_2_MID);
  }

  private void addTable(String key, int[][] path, int[][] mid) {
    boolean[][] t = new boolean[8][];
    for (int e = 0; e < 8; e++) {
      int p = LOOPS[e].length;
      t[e] = new boolean[p];
      for (int r = 0; r < p; r++) {
        outer:
        for (int i = 0; i < path.length + STAND_TICKS; i++) {
          int[] tile = i < path.length ? path[i] : path[path.length - 1];
          int[] pass = i < path.length ? mid[i] : tile;
          int[] pos = LOOPS[e][mod(r + i, p)];
          int[] before = LOOPS[e][mod(r + i - 1, p)];
          if (spots(pos, before, tile) || spots(pos, before, pass)) {
            t[e][r] = true;
            break outer;
          }
        }
      }
    }
    tables.put(key, t);
    tableLen.put(key, path.length);
  }

  private boolean tSafe(String key, int c, int[] off) {
    boolean[][] t = tables.get(key);
    for (int e = 0; e < 8; e++) {
      if (t[e][mod(c - off[e], LOOPS[e].length)]) {
        return false;
      }
    }
    return true;
  }

  private int tFirst(String key, int base, int[] off, int limit) {
    for (int k = 0; k <= limit; k++) {
      if (tSafe(key, base + 1 + k, off)) {
        return k;
      }
    }
    return -1;
  }

  /** Same choices as the countdown (skips included), from the tables: {wait, target, run length}. */
  private int[] tDecide(int s, int base, int[] off) {
    String key = s + "-" + (s + 1);
    int k = tFirst(key, base, off, 300);
    int target = s + 1;
    int len = tableLen.get(key);
    if (config.skips() && s == 0) {
      int j = tFirst("d", base, off, k < 0 ? 300 : k);
      if (j >= 0) {
        k = j;
        target = 2;
        len = tableLen.get("d");
      }
    }
    if (config.skips() && s >= FIRST_SKIP_SPOT) {
      int limit = k < 0 ? 300 : k;
      for (int n = legCount() - s; n >= 2; n--) {
        String kk = s + "-" + (s + n);
        int j = tFirst(kk, base, off, limit);
        if (j >= 0) {
          k = j;
          target = s + n;
          len = tableLen.get(kk);
          break;
        }
      }
    }
    return new int[] {k < 0 ? 300 : k, target, len};
  }

  /** Average ticks per loop on a world with these timings, over a spread of arrival moments. */
  private double simulate(int[] off) {
    long total = 0;
    int loops = 0;
    for (int start = 0; start < 14; start++) {
      int t = start * 7;
      for (int l = 0; l < 12; l++) {
        int begin = t;
        int s = 0;
        while (s < legCount()) {
          int[] d = tDecide(s, t, off);
          t += d[0] + d[2];
          s = d[1];
        }
        t += LOOP_EXTRA + (l % 3); // a little slack, like a real walk back
        if (l >= 2) {
          total += t - begin;
          loops++;
        }
      }
    }
    return (double) total / loops;
  }

  private void updateQuality(int tick) {
    if (knownCount() < 8 || !config.worldQuality()) {
      return;
    }
    for (int e = 0; e < 8; e++) {
      if (stuck[e]) {
        return;
      }
    }
    if (tables == null || tablesHerbs != herbs()) {
      buildTables();
    }
    int[] off = new int[8];
    for (int e = 0; e < 8; e++) {
      off[e] = mod(offset[e], LOOPS[e].length);
    }
    if (qualityOffsets != null && java.util.Arrays.equals(qualityOffsets, off) && tick - qualityAt < 200) {
      return;
    }
    qualityOffsets = off;
    qualityAt = tick;
    quality = simulate(off);
    catchElemental = -1;
    catchQuality = -1;
    if (quality > config.badWorld()) {
      // Which elemental's catch helps most, averaged over the 1-5 tick hold a catch gives?
      double best = quality - 4;
      for (int e = 0; e < 8; e++) {
        double sum = 0;
        for (int d = 1; d <= 5; d++) {
          int[] o = off.clone();
          o[e] += d;
          sum += simulate(o);
        }
        double avg = sum / 5;
        if (avg < best) {
          best = avg;
          catchElemental = e;
          catchQuality = avg;
        }
      }
    }
    if (qualityBox == null) {
      qualityBox = new net.runelite.client.ui.overlay.infobox.InfoBox(itemManager.getImage(CLIENT_IRIT), this) {
        @Override
        public boolean render() {
          return near && config.worldQuality();
        }

        @Override
        public String getText() {
          return quality < 0 ? "?" : String.valueOf(Math.round(quality));
        }

        @Override
        public Color getTextColor() {
          return quality <= config.goodWorld() ? Color.GREEN : quality <= config.badWorld() ? Color.YELLOW : Color.RED;
        }

        @Override
        public String getTooltip() {
          String q = "World quality: about " + Math.round(quality) + " ticks per loop";
          if (quality <= config.goodWorld()) {
            return q + " (good)";
          }
          if (quality <= config.badWorld()) {
            return q + " (ok)";
          }
          if (catchElemental >= 0) {
            return q + " (bad). Getting caught by the outlined elemental " + (FIRST_ID + catchElemental)
                + " should bring it to about " + Math.round(catchQuality) + ". Otherwise hop.";
          }
          return q + " (bad). No single catch fixes it: hop worlds.";
        }
      };
      infoBoxManager.addInfoBox(qualityBox);
    }
  }

  private static int[][] joined(int[][][] legs, int from, int count) {
    int n = 0;
    for (int i = from; i < from + count; i++) {
      n += legs[i].length;
    }
    int[][] out = new int[n][];
    int j = 0;
    for (int i = from; i < from + count; i++) {
      for (int[] p : legs[i]) {
        out[j++] = p;
      }
    }
    return out;
  }

  /** Whether running this path, with the first step on tick c, then standing at its end, is safe. */
  private boolean legSafe(int[][] path, int[][] mid, int c) {
    int total = path.length + STAND_TICKS;
    for (int i = 0; i < total; i++) {
      int[] tile = i < path.length ? path[i] : path[path.length - 1];
      int[] pass = i < path.length ? mid[i] : tile;
      int t = c + i;
      for (int e = 0; e < 8; e++) {
        int[] pos = at(e, t);
        if (stuck[e]) {
          // it is still after you: assume it sees you anywhere it has a clear view within 10 tiles
          if (watching(pos, tile) || watching(pos, pass)) {
            return false;
          }
          continue;
        }
        int[] before = at(e, t - 1);
        if (spots(pos, before, tile) || spots(pos, before, pass)) {
          return false;
        }
      }
    }
    return true;
  }

  /**
   * Sight rule measured in the winter garden: on its tile, or up to 3 tiles straight ahead of where it is
   * walking with nothing blocking the view. Standing beside it, as in the safe spots, is fine.
   */
  private boolean spots(int[] el, int[] elBefore, int[] me) {
    if (el[0] == me[0] && el[1] == me[1]) {
      return true;
    }
    int dx = el[0] - elBefore[0];
    int dy = el[1] - elBefore[1];
    if (dx == 0 && dy == 0) {
      return false;
    }
    for (int s = 1; s <= 3; s++) {
      if (me[0] == el[0] + dx * s && me[1] == el[1] + dy * s) {
        return canSee(el, me);
      }
    }
    return false;
  }

  private boolean watching(int[] el, int[] me) {
    return Math.max(Math.abs(el[0] - me[0]), Math.abs(el[1] - me[1])) <= 10 && canSee(el, me);
  }

  private boolean canSee(int[] from, int[] to) {
    long key = ((long) from[0] << 48) | ((long) from[1] << 32) | ((long) to[0] << 16) | to[1];
    Boolean k = sight.get(key);
    if (k != null) {
      return k;
    }
    boolean result;
    try {
      result = new WorldArea(new WorldPoint(from[0], from[1], 0), 1, 1)
          .hasLineOfSightTo(client.getTopLevelWorldView(), new WorldPoint(to[0], to[1], 0));
    } catch (RuntimeException ex) {
      return true;
    }
    sight.put(key, result);
    return result;
  }

  private static boolean same(int[] a, WorldPoint b) {
    return a[0] == b.getX() && a[1] == b.getY();
  }

  private static int mod(int a, int m) {
    return ((a % m) + m) % m;
  }

  private class SpringOverlay extends Overlay {
    SpringOverlay() {
      setPosition(OverlayPosition.DYNAMIC);
      setLayer(OverlayLayer.ABOVE_SCENE);
    }

    @Override
    public Dimension render(Graphics2D g) {
      if (!near) {
        return null;
      }
      int tick = lastTick; // the tick the plan was made on; the game counter moves on before the plan is updated
      if (catchElemental >= 0 && quality > config.badWorld()) {
        for (NPC npc : client.getTopLevelWorldView().npcs()) {
          if (npc != null && npc.getId() == FIRST_ID + catchElemental) {
            var hull = npc.getConvexHull();
            if (hull != null) {
              OverlayUtil.renderPolygon(g, hull, Color.MAGENTA);
            }
          }
        }
      }
      // where each elemental walks over the next few ticks
      int steps = config.trailLength();
      if (steps > 0) {
        for (int e = 0; e < 8; e++) {
          if (stuck[e]) {
            tile(g, stuckAt[e], new Color(200, 0, 255, 200), "stuck");
            continue;
          }
          if (!known[e]) {
            continue;
          }
          for (int s = 1; s <= steps; s++) {
            int[] p = at(e, tick + s);
            int alpha = Math.max(40, 200 - s * (160 / Math.max(1, steps)));
            tile(g, p, new Color(255, 80, 80, alpha), null);
          }
        }
      }
      // the safe spots, numbered; the next one to click stands out
      int next = targetSpot >= 0 ? targetSpot : spotIndex >= 0 ? spotIndex + 1 : -1;
      boolean herbs = herbs();
      Player me0 = client.getLocalPlayer();
      if (me0 == null) {
        return null;
      }
      for (int i = 0; i < SPOTS.length; i++) {
        Color c = i == next ? (countdown == 0 ? Color.GREEN : Color.YELLOW) : new Color(0, 200, 255, 120);
        boolean standingHere = same(spot(i), me0.getWorldLocation());
        String name = i == 0 ? "start" : i == SPOTS.length - 1 ? (herbs ? "herbs" : "tree") : String.valueOf(i);
        String label = standingHere ? null : name;
        if (!standingHere && config.planNumbers() && plan[i] >= 0) {
          int left = i == targetSpot && countdown >= 0 ? countdown : plan[i] - tick;
          label = name + ": " + Math.max(0, left);
          if (left <= 0) {
            c = Color.GREEN;
          }
        }
        tile(g, spot(i), c, label);
      }
      {
        // the other route's final tile, with its own number
        int[] other = herbs ? SPOTS[SPOTS.length - 1] : HERB_TILE;
        String name = herbs ? "tree" : "herbs";
        Color c = new Color(0, 200, 255, 120);
        String label = name;
        if (config.planNumbers() && otherFinal >= 0) {
          int left = otherFinal - tick;
          label = name + ": " + Math.max(0, left);
          if (left <= 0) {
            c = Color.GREEN;
          }
        }
        tile(g, other, c, same(other, me0.getWorldLocation()) ? null : label);
      }
      Player me = client.getLocalPlayer();
      if (me == null) {
        return null;
      }
      String text = null;
      if (knownCount() < 8) {
        text = "Learning elementals " + knownCount() + "/8";
      } else if (spotIndex >= 0 && spotIndex < legCount()) {
        int goal = targetSpot >= 0 ? targetSpot : spotIndex + 1;
        String target = goal == SPOTS.length - 1 ? (herbs ? "THE HERBS" : "THE TREE") : "SPOT " + goal;
        if (countdown == -2) {
          text = null; // a tick early and not clickable on arrival: show nothing yet
        } else {
          text = countdown < 0 ? "Wait" : countdown == 0 ? "CLICK " + target : target.toLowerCase() + " in " + countdown;
        }
      }
      if (text != null) {
        Point pt = me.getCanvasTextLocation(g, text, 220);
        if (pt != null) {
          OverlayUtil.renderTextLocation(g, pt, text, countdown == 0 ? Color.GREEN : Color.WHITE);
        }
      }
      return null;
    }

    private void tile(Graphics2D g, int[] p, Color c, String label) {
      LocalPoint lp = LocalPoint.fromWorld(client, new WorldPoint(p[0], p[1], 0));
      if (lp == null) {
        return;
      }
      var poly = Perspective.getCanvasTilePoly(client, lp);
      if (poly != null) {
        OverlayUtil.renderPolygon(g, poly, c);
      }
      if (label != null) {
        Point pt = Perspective.getCanvasTextLocation(client, g, lp, label, 0);
        if (pt != null) {
          OverlayUtil.renderTextLocation(g, pt, label, Color.WHITE);
        }
      }
    }
  }
}
