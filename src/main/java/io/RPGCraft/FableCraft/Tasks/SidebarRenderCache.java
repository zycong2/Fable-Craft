package io.RPGCraft.FableCraft.Tasks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

final class SidebarRenderCache {
  private final Map<UUID, RenderedSidebar> rendered = new HashMap<>();

  RenderedText prepareRenderedText(
    UUID playerId,
    String title,
    List<String> lines,
    Function<String, String> resolver,
    Function<String, String> colorizer
  ) {
    RenderedSidebar previous = rendered.get(playerId);
    String resolvedTitle = resolver.apply(title);
    String renderedTitle = previous != null && previous.resolvedTitle().equals(resolvedTitle)
      ? previous.title()
      : colorizer.apply(resolvedTitle);
    List<String> resolvedLines = new ArrayList<>(lines.size());
    List<String> renderedLines = new ArrayList<>(lines.size());
    for (int i = 0; i < lines.size(); i++) {
      String resolvedLine = resolver.apply(lines.get(i));
      resolvedLines.add(resolvedLine);
      String line = previous != null
          && i < previous.resolvedLines().size()
          && previous.resolvedLines().get(i).equals(resolvedLine)
        ? previous.lines().get(i)
        : colorizer.apply(resolvedLine);
      renderedLines.add(line);
    }
    return new RenderedText(
      resolvedTitle,
      List.copyOf(resolvedLines),
      renderedTitle,
      List.copyOf(renderedLines)
    );
  }

  boolean matches(UUID playerId, RenderedText renderedText, Object scoreboard) {
    RenderedSidebar previous = rendered.get(playerId);
    return previous != null
      && previous.scoreboard() == scoreboard
      && previous.resolvedTitle().equals(renderedText.resolvedTitle())
      && previous.resolvedLines().equals(renderedText.resolvedLines());
  }

  void store(UUID playerId, RenderedText renderedText, Object scoreboard) {
    rendered.put(playerId, new RenderedSidebar(
      renderedText.resolvedTitle(),
      renderedText.resolvedLines(),
      renderedText.title(),
      renderedText.lines(),
      scoreboard
    ));
  }

  void remove(UUID playerId) {
    rendered.remove(playerId);
  }

  record RenderedText(
    String resolvedTitle,
    List<String> resolvedLines,
    String title,
    List<String> lines
  ) {}

  private record RenderedSidebar(
    String resolvedTitle,
    List<String> resolvedLines,
    String title,
    List<String> lines,
    Object scoreboard
  ) {}
}