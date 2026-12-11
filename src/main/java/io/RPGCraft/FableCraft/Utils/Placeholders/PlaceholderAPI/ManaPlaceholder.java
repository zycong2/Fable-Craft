package io.RPGCraft.FableCraft.Utils.Placeholders.PlaceholderAPI;

import io.RPGCraft.FableCraft.Utils.NumberUtils;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import static io.RPGCraft.FableCraft.core.Helpers.PDCHelper.getPlayerPDC;

public class ManaPlaceholder extends PlaceholderExpansion {
  @Override
  public @NotNull String getIdentifier() {
    return "mana";
  }

  @Override
  public @NotNull String getAuthor() {
    return "Tonnam_101";
  }

  @Override
  public @NotNull String getVersion() {
    return "1.0";
  }

  @Override
  public String onRequest(OfflinePlayer player, @NotNull String params) {
    if(player.isOnline()){
      Player p = (Player) player;
      if (params.equalsIgnoreCase("current")) {
        return NumberUtils.formatDecimal(p.getMetadata("currentMana").getFirst().asDouble());
      }else if (params.equalsIgnoreCase("max")) {
        return NumberUtils.formatForDisplay(getPlayerPDC("Mana", p));
      }else{
        return NumberUtils.formatForDisplay(getPlayerPDC("Mana", p));
      }
    }
    return "Player is not online";
  }
}
