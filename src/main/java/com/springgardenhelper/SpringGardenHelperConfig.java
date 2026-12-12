package com.springgardenhelper;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup("springGardenHelper")
public interface SpringGardenHelperConfig extends Config {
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
      keyName = "skips",
      name = "Suggest skipping spots",
      description = "Tell you to click a later spot directly when that is just as quick and safe (from the start, and from spot 3 on).",
      position = 3)
  default boolean skips() {
    return true;
  }

  @ConfigItem(
      keyName = "planNumbers",
      name = "Ticks on every spot",
      description = "Plan the whole route ahead and show on each spot how many ticks until you should click it.",
      position = 4)
  default boolean planNumbers() {
    return true;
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
      keyName = "goodWorld",
      name = "Good world (ticks)",
      description = "Loops this fast or faster count as a good world.",
      position = 6)
  default int goodWorld() {
    return 64;
  }

  @ConfigItem(
      keyName = "badWorld",
      name = "Bad world (ticks)",
      description = "Loops slower than this count as a bad world: it suggests a catch or a hop.",
      position = 7)
  default int badWorld() {
    return 70;
  }

  @ConfigItem(
      keyName = "sounds",
      name = "Countdown sounds",
      description = "Beep at 3, 2, 1 and a higher beep when it is time to click the next spot.",
      position = 2)
  default boolean sounds() {
    return true;
  }
}
