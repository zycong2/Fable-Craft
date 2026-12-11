package io.RPGCraft.FableCraft.Utils;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NumberUtils {
  //I think I added too many class XD
  private static final Pattern DECIMAL_NUMBER = Pattern.compile(
    "(?:(?<![\\p{Alnum}_#])|(?<=[&§][0-9a-fA-F]))[-+]?(?:\\d+\\.\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?(?![\\p{Alnum}_])"
  );

  public static String formatDecimal(double number) {
    return String.format(Locale.ROOT, "%.1f", number);
  }

  public static String formatForDisplay(Object value) {
    if (value == null) return "null";
    if (value instanceof Double || value instanceof Float) {
      return formatDecimal(((Number) value).doubleValue());
    }

    String text = value.toString();
    return formatNumbersInText(text);
  }

  public static String formatNumbersInText(String text) {
    Matcher matcher = DECIMAL_NUMBER.matcher(text);
    StringBuffer formatted = new StringBuffer();
    while (matcher.find()) {
      double number = Double.parseDouble(matcher.group());
      matcher.appendReplacement(formatted, Matcher.quoteReplacement(formatDecimal(number)));
    }
    matcher.appendTail(formatted);
    return formatted.toString();
  }

  public static String formatNumber(double number) {
    String[] suffixes = {"", "K", "M", "B", "T", "Qa", "Qi"};
    int index = 0;

    while (number >= 1000 && index < suffixes.length - 1) {
      number /= 1000;
      index++;
    }

    if (index == 0) {
      return formatDecimal(number);
    } else if (index < suffixes.length) {
      return formatDecimal(number) + suffixes[index];
    } else {
      return "Too large!";
    }
  }

  public static boolean isNumber(String input) {
    return isValidInteger(input) || isValidFloatOrDouble(input);
  }

  public static boolean isValidInteger(String input) {
    String integerPattern = "^-?\\d+$";  // Matches integer only
    return Pattern.matches(integerPattern, input);
  }

  // Check if the entire string is a valid float or double
  public static boolean isValidFloatOrDouble(String input) {
    String floatPattern = "^-?\\d*\\.\\d+$|^-?\\d+\\.\\d*([eE][-+]?\\d+)?$";
    return Pattern.matches(floatPattern, input);
  }
}
