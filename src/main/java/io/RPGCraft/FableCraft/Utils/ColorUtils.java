package io.RPGCraft.FableCraft.Utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.md_5.bungee.api.ChatColor;

import java.awt.*;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ColorUtils {
  static final boolean hexSupport;
  private static final LegacyComponentSerializer LEGACY_SERIALIZER = LegacyComponentSerializer.builder()
    .character('§')
    .hexColors()
    .build();
  private static final Pattern gradient = Pattern.compile("<(#[A-Fa-f0-9]{6})>(.*?)</(#[A-Fa-f0-9]{6})>");
  private static final Pattern legacyGradient = Pattern.compile("<(&[0-9A-Fa-f])>(.*?)</(&[0-9A-Fa-f])>", Pattern.CASE_INSENSITIVE);
  static Method COLOR_FROM_CHAT_COLOR;
  static Method CHAT_COLOR_FROM_COLOR;

  static {
    try {
      COLOR_FROM_CHAT_COLOR = ChatColor.class.getDeclaredMethod("getColor");
      CHAT_COLOR_FROM_COLOR = ChatColor.class.getDeclaredMethod("of", Color.class);
    } catch (NoSuchMethodException e) {
      COLOR_FROM_CHAT_COLOR = null;
      CHAT_COLOR_FROM_COLOR = null;
    }
    hexSupport = CHAT_COLOR_FROM_COLOR != null;
  }

  public static String colorize(String text, char colorSymbol) {
    return serializeLegacy(convertToComponent(text, colorSymbol));
  }

  public static String serializeLegacy(Component component) {
    return LEGACY_SERIALIZER.serialize(component);
  }


  public static String removeColors(String text) {
    return ChatColor.stripColor(text);
  }

  public static java.util.List<Character> charactersWithoutColors(String text) {
    text = removeColors(text);
    final List<Character> result = new ArrayList<>();
    for (char var : text.toCharArray()) {
      result.add(var);
    }
    return result;
  }

  public static List<String> charactersWithColors(String text) {
    return charactersWithColors(text, '§');
  }

  public static List<String> charactersWithColors(String text, char colorSymbol) {
    final List<String> result = new ArrayList<>();
    StringBuilder colors = new StringBuilder();
    boolean colorInput = false;
    boolean reading = false;
    for (char var : text.toCharArray()) {
      if (colorInput) {
        colors.append(var);
        colorInput = false;
      } else {
        if (var == colorSymbol) {
          if (!reading) {
            colors = new StringBuilder();
          }
          colorInput = true;
          reading = true;
          colors.append(var);
        } else {
          reading = false;
          result.add(colors.toString() + var);
        }
      }
    }
    return result;
  }

  private static String rgbGradient(String text, Color start, Color end, char colorSymbol) {
    final StringBuilder builder = new StringBuilder();
    text = ChatColor.translateAlternateColorCodes(colorSymbol, text);
    final List<String> characters = charactersWithColors(text);
    final double[] red = linear(start.getRed(), end.getRed(), characters.size());
    final double[] green = linear(start.getGreen(), end.getGreen(), characters.size());
    final double[] blue = linear(start.getBlue(), end.getBlue(), characters.size());
    if (text.length() == 1) {
      return fromColor(end) + text;
    }
    for (int i = 0; i < characters.size(); i++) {
      String currentText = characters.get(i);
      ChatColor current = fromColor(new Color((int) Math.round(red[i]), (int) Math.round(green[i]), (int) Math.round(blue[i])));
      builder.append(current).append(currentText.replace("§r", ""));
    }
    return builder.toString();
  }

  private static double[] linear(double from, double to, int max) {
    if (max <= 0) return new double[0];
    if (max == 1) return new double[]{from};
    final double[] res = new double[max];
    for (int i = 0; i < max; i++) {
      res[i] = from + i * ((to - from) / (max - 1));
    }
    return res;
  }

  private static Color fromChatColor(ChatColor color) {
    try {
      return (Color) COLOR_FROM_CHAT_COLOR.invoke(color);
    } catch (IllegalAccessException | InvocationTargetException e) {
      throw new RuntimeException(e);
    }
  }

  private static ChatColor fromColor(Color color) {
    try {
      return (ChatColor) CHAT_COLOR_FROM_COLOR.invoke(null, color);
    } catch (IllegalAccessException | InvocationTargetException e) {
      throw new RuntimeException(e);
    }
  }

  public static Component convertToComponent(String text) {
    return convertToComponent(text, '&');
  }

  private static Component convertToComponent(String text, char colorSymbol) {
    if (text == null) {
      return Component.empty();
    }

    // 1. Custom gradient format <#xxxxxx>text</#yyyyyy> -> MiniMessage gradient
    Matcher g = gradient.matcher(text);
    StringBuffer gradientBuffer = new StringBuffer();
    while (g.find()) {
      String start = g.group(1).substring(1);
      String content = g.group(2);
      String end = g.group(3).substring(1);
      String replacement = "<gradient:#" + start + ":#" + end + ">" + content + "</gradient>";
      g.appendReplacement(gradientBuffer, Matcher.quoteReplacement(replacement));
    }
    g.appendTail(gradientBuffer);
    text = gradientBuffer.toString();

    // 2. Legacy gradient format: <&a>text</&b> -> convert to hex-based gradient
    Matcher lg = legacyGradient.matcher(text);
    StringBuffer legacyBuffer = new StringBuffer();
    while (lg.find()) {
      String startChar = lg.group(1);
      String content = lg.group(2);
      String endChar = lg.group(3);
      Color startColor = fromChatColorChar(startChar.charAt(1));
      Color endColor = fromChatColorChar(endChar.charAt(1));
      String replacement = "<gradient:#" + toHex(startColor) + ":#" + toHex(endColor) + ">" + content + "</gradient>";
      lg.appendReplacement(legacyBuffer, Matcher.quoteReplacement(replacement));
    }
    lg.appendTail(legacyBuffer);
    text = legacyBuffer.toString();

    // 3. &{#XXXXXX} format → <color:#XXXXXX>
    String colorPrefix = Pattern.quote(String.valueOf(colorSymbol));
    text = Pattern.compile(colorPrefix + "\\{#?([A-Fa-f0-9]{6})}")
      .matcher(text)
      .replaceAll("<color:#$1>");

    // 4. Legacy hex: &#XXXXXX → <color:#XXXXXX>
    text = Pattern.compile(colorPrefix + "#([A-Fa-f0-9]{6})")
      .matcher(text)
      .replaceAll("<color:#$1>");

    // Accept strings previously colorized into the section-sign format too.
    Matcher sectionHex = Pattern.compile("(?i)§(?:#([0-9a-f]{6})|x((?:§[0-9a-f]){6}))").matcher(text);
    StringBuffer sectionHexBuffer = new StringBuffer();
    while (sectionHex.find()) {
      String hex = sectionHex.group(1) != null ? sectionHex.group(1) : sectionHex.group(2).replace("§", "");
      String replacement = "<color:#" + hex + ">";
      sectionHex.appendReplacement(sectionHexBuffer, Matcher.quoteReplacement(replacement));
    }
    sectionHex.appendTail(sectionHexBuffer);
    text = sectionHexBuffer.toString().replace('§', colorSymbol);

    // 5. Classic &a, &l, etc. → MiniMessage replacements
    Matcher legacyCodes = Pattern.compile(colorPrefix + "([0-9a-fk-or])", Pattern.CASE_INSENSITIVE).matcher(text);
    StringBuffer legacyCodeBuffer = new StringBuffer();
    while (legacyCodes.find()) {
      String replacement = "<" + getMiniTagForCode(legacyCodes.group(1).charAt(0)) + ">";
      legacyCodes.appendReplacement(legacyCodeBuffer, Matcher.quoteReplacement(replacement));
    }
    legacyCodes.appendTail(legacyCodeBuffer);
    text = legacyCodeBuffer.toString();

    // Finally, deserialize with MiniMessage
    return MiniMessage.miniMessage().deserialize(text);
  }

  private static Color fromChatColorChar(char code) {
    ChatColor chatColor = ChatColor.getByChar(code);
    if (chatColor == null) return Color.WHITE;
    try {
      return (Color) ChatColor.class.getDeclaredMethod("getColor").invoke(chatColor);
    } catch (Exception e) {
      return Color.WHITE;
    }
  }

  private static String toHex(Color color) {
    return String.format("%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue());
  }

  private static String getMiniTagForCode(char c) {
    switch (Character.toLowerCase(c)) {
      case '0':
        return "black";
      case '1':
        return "dark_blue";
      case '2':
        return "dark_green";
      case '3':
        return "dark_aqua";
      case '4':
        return "dark_red";
      case '5':
        return "dark_purple";
      case '6':
        return "gold";
      case '7':
        return "gray";
      case '8':
        return "dark_gray";
      case '9':
        return "blue";
      case 'a':
        return "green";
      case 'b':
        return "aqua";
      case 'c':
        return "red";
      case 'd':
        return "light_purple";
      case 'e':
        return "yellow";
      case 'f':
        return "white";
      case 'k':
        return "obfuscated";
      case 'l':
        return "bold";
      case 'm':
        return "strikethrough";
      case 'n':
        return "underlined";
      case 'o':
        return "italic";
      case 'r':
        return "reset";
      default:
        return "";
    }
  }
}
