package io.RPGCraft.FableCraft.Utils;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ColorUtilsTest {
  private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
  private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

  @Test
  void parsesMiniMessageFormatting() {
    String legacy = ColorUtils.colorize("<red><bold>Hero</bold></red>", '&');
    var component = ColorUtils.convertToComponent(legacy);

    assertEquals("Hero", PLAIN.serialize(component));
    assertTrue(legacy.contains("§c"));
    assertTrue(legacy.contains("§l"));
  }

  @Test
  void preservesLegacyCodesAndLiteralAmpersands() {
    String componentText = PLAIN.serialize(ColorUtils.convertToComponent("&aGreen &lBold"));
    String legacy = ColorUtils.colorize("&aGreen &lBold", '&');

    assertEquals("Green Bold", componentText);
    assertTrue(legacy.contains("§a"));
    assertTrue(legacy.contains("§l"));
    assertEquals("Research & Development", PLAIN.serialize(ColorUtils.convertToComponent("Research & Development")));
  }

  @Test
  void parsesGradientsAndHexColorCodes() {
    String gradient = ColorUtils.colorize("<gradient:#ff0000:#ffaa00>Blade</gradient>", '&');
    String hex = ColorUtils.colorize("&#12ABEFHex", '&');
    String legacyGradient = ColorUtils.colorize("<#ff0000>Old style</#ffaa00>", '&');

    assertEquals("Blade", PLAIN.serialize(ColorUtils.convertToComponent(gradient)), gradient);
    assertEquals("Hex", PLAIN.serialize(ColorUtils.convertToComponent(hex)));
    assertEquals("Old style", PLAIN.serialize(ColorUtils.convertToComponent(legacyGradient)));
    assertTrue(gradient.contains("§#"), "Unexpected gradient output: " + gradient);
    assertTrue(hex.contains("§#"), "Unexpected hex output: " + hex);
  }
}