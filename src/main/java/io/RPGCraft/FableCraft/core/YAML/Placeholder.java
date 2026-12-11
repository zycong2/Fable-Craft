package io.RPGCraft.FableCraft.core.YAML;

import io.RPGCraft.FableCraft.Utils.NumberUtils;
import org.jetbrains.annotations.NotNull;

import static io.RPGCraft.FableCraft.Utils.Placeholders.PlaceholdersRegistry.parse;

public class Placeholder {
  @SafeVarargs
  public static @NotNull <T> String setPlaceholders(String s, boolean round, T... context){
    String parsed = "";
    for(T c : context) {
      parsed = parse(s, c, round);
    }
    if(NumberUtils.isNumber(parsed)) {
      if (round) {
        return NumberUtils.formatForDisplay(parsed);
      }
    }
    return parsed;
  }

}
