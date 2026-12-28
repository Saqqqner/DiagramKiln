package io.github.saqqqner.diagramkiln.style;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Named.named;

class DiagramThemeTest {
  @Test
  void frozenPresets() {
    var builder = DiagramTheme.builder();
    var initial = builder.build();
    var first = builder.node(Themes.MODERN.node()).build();
    var last = builder.node(Themes.DARK.node()).group(Themes.DARK.group()).edge(Themes.DARK.edge())
        .build();

    assertEquals(Themes.DEFAULT, initial);
    assertEquals("#EFF6FF", first.node().fillColor());
    assertEquals(GroupStyle.defaults(), first.group());
    assertEquals(EdgeStyle.defaults(), first.edge());
    assertEquals(Themes.DARK, last);
    assertEquals(Themes.DEFAULT, builder.node(Themes.DEFAULT.node()).group(Themes.DEFAULT.group())
        .edge(Themes.DEFAULT.edge()).build());
    assertEquals(Themes.DEFAULT, DiagramTheme.builder().build());
  }

  @Test
  void rejectsNullCategories() {
    var node = NodeStyle.defaults();
    var group = GroupStyle.defaults();
    var edge = EdgeStyle.defaults();
    assertThrows(IllegalArgumentException.class, () -> new DiagramTheme(null, group, edge));
    assertThrows(IllegalArgumentException.class, () -> new DiagramTheme(node, null, edge));
    assertThrows(IllegalArgumentException.class, () -> new DiagramTheme(node, group, null));
    assertThrows(IllegalArgumentException.class, () -> DiagramTheme.builder().node(null).build());
    assertThrows(IllegalArgumentException.class, () -> DiagramTheme.builder().group(null).build());
    assertThrows(IllegalArgumentException.class, () -> DiagramTheme.builder().edge(null).build());
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("palettes")
  void matchesPresetPalette(DiagramTheme theme, String nodeFill, String nodeStroke,
      String groupFill, String groupStroke, String text, String edgeStroke, String edgeText,
      boolean rounded, boolean boldGroup) {
    assertEquals(NodeStyle.builder().fillColor(nodeFill).strokeColor(nodeStroke).fontColor(text)
        .rounded(rounded).build(), theme.node());
    assertEquals(GroupStyle.builder().fillColor(groupFill).strokeColor(groupStroke).fontColor(text)
        .bold(boldGroup).build(), theme.group());
    assertEquals(
        EdgeStyle.builder().strokeColor(edgeStroke).fontColor(edgeText).rounded(rounded).build(),
        theme.edge());
  }

  private static Stream<Arguments> palettes() {
    return Stream.of(
        Arguments.of(named("DEFAULT", Themes.DEFAULT), "#FFFFFF", "#000000", "#FFFFFF", "#000000",
            "#000000", "#000000", "#000000", false, false),
        Arguments.of(named("MINIMAL", Themes.MINIMAL), "#FFFFFF", "#94A3B8", "#F8FAFC", "#CBD5E1",
            "#334155", "#64748B", "#334155", false, false),
        Arguments.of(named("MODERN", Themes.MODERN), "#EFF6FF", "#2563EB", "#DBEAFE", "#1D4ED8",
            "#172554", "#2563EB", "#1E3A8A", true, true),
        Arguments.of(named("PASTEL", Themes.PASTEL), "#FCE7F3", "#BE5988", "#EDE9FE", "#8B75C0",
            "#44264D", "#80639D", "#56366E", true, false),
        Arguments.of(named("DARK", Themes.DARK), "#1E293B", "#64748B", "#0F172A", "#475569",
            "#F8FAFC", "#475569", "#334155", false, true),
        Arguments.of(named("MONOCHROME", Themes.MONOCHROME), "#F5F5F5", "#262626", "#E5E5E5",
            "#404040", "#171717", "#404040", "#262626", false, true));
  }
}
