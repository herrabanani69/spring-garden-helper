package com.springgardenhelper;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup("springGardenHelper")
public interface SpringGardenHelperConfig extends Config {
  enum CatchTarget {
    T62(62, "62 ticks"),
    T60(60, "60 ticks"),
    T58(58, "58 ticks"),
    BEST(0, "As good as catches get");

    final int ticks;
    private final String label;

    CatchTarget(int ticks, String label) {
      this.ticks = ticks;
      this.label = label;
    }

    @Override
    public String toString() {
      return label;
    }
  }

  enum Route {
    SQIRK,
    HERBS;

    @Override
    public String toString() {
      return this == SQIRK ? "Sq'irk tree" : "Herbs";
    }
  }

  @ConfigItem(
      keyName = "route",
      name = "Route",
      description = "Go for the sq'irk tree or the herb patch.",
      position = 0)
  default Route route() {
    return Route.SQIRK;
  }

  @ConfigItem(
      keyName = "trailLength",
      name = "Elemental path length",
      description = "How many of each elemental's next steps to show (0 = off).",
      position = 1)
  default int trailLength() {
    return 4;
  }

  @ConfigItem(
      keyName = "worldQuality",
      name = "World quality",
      description = "Show an infobox with the expected ticks per loop on this world (green good, yellow ok, red bad).",
      position = 5)
  default boolean worldQuality() {
    return true;
  }

  @ConfigItem(
      keyName = "sounds",
      name = "Countdown sounds",
      description = "Beep at 3, 2, 1 and a higher beep when it is time to click the next spot.",
      position = 2)
  default boolean sounds() {
    return true;
  }

  @ConfigItem(
      keyName = "catchToImprove",
      name = "Get caught to improve the world",
      description = "Lead you to get caught by the elemental that speeds up the loop most, until the world reaches the target below. Stops when no catch is expected to help.",
      position = 8)
  default boolean catchToImprove() {
    return true;
  }

  @ConfigItem(
      keyName = "catchTarget",
      name = "Catch target",
      description = "Keep getting caught until the world loops this fast (ticks per loop). 60 is reached on about 4 in 5 worlds, usually in 1-2 catches; 58 on about 2 in 5.",
      position = 9)
  default CatchTarget catchTarget() {
    return CatchTarget.T60;
  }

  @ConfigItem(
      keyName = "tutorial",
      name = "Tutorial",
      description = "A short guided start: how to click the numbered tiles, then how catching on purpose works. Turns itself off after 6 picks.",
      position = 11)
  default boolean tutorial() {
    return true;
  }

  @ConfigItem(
      keyName = "restartTutorial",
      name = "Restart tutorial",
      description = "Tick to start the tutorial again from the beginning (it unticks itself). You can also type ::spring tutorial.",
      position = 12)
  default boolean restartTutorial() {
    return false;
  }

  @ConfigItem(keyName = "tutorialHarvests", name = "", description = "", hidden = true)
  default int tutorialHarvests() {
    return 0;
  }

  @ConfigItem(
      keyName = "debugLog",
      name = "Debug log",
      description = "Write one line per tick to .runelite/spring-garden-helper (for reporting timing problems).",
      position = 10)
  default boolean debugLog() {
    return false;
  }
}
