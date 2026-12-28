package io.github.saqqqner.diagramkiln.internal.sizing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.TextMeasurers;
import io.github.saqqqner.diagramkiln.TextMetrics;
import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.config.TargetSizeOptions;
import io.github.saqqqner.diagramkiln.config.TextWrapMode;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.DefaultEdge;
import io.github.saqqqner.diagramkiln.dto.DefaultGroup;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class NodeSizerTest {
  private static final Pattern GRAPHEME = Pattern.compile("\\X");
  private static final NodeSize BASE = new NodeSize(160, 60);
  private final NodeSizer sizer = new NodeSizer(new TextWrapper(
      (line, style) -> new TextMetrics(10 * GRAPHEME.matcher(line).results().count(), 12)));

  @Test
  void preservesWordsInReleaseWorkflowShapes() {
    checkWords("Ready to publish?", NodeStyle.builder().shape(NodeShape.DIAMOND).build());
    checkWords("Announce release 🚀",
        NodeStyle.builder().shape(NodeShape.ELLIPSE).bold(true).build());
  }

  private void checkWords(String text, NodeStyle style) {
    var approximate = new NodeSizer(new TextWrapper(TextMeasurers.approximate()));
    var explicit = approximate.size(text, style, workflowTarget(TextWrapMode.EXPLICIT), BASE);
    var drawio = approximate.size(text, style, workflowTarget(TextWrapMode.DRAWIO), BASE);
    assertEquals(text, explicit.value().replace(" \n", " "));
    assertTrue(explicit.width() <= 200);
    assertEquals(new Box(text, explicit.width(), explicit.height()), drawio);
  }

  private TargetSizeOptions workflowTarget(TextWrapMode mode) {
    return AutoSizeOptions.builder().nodes(n -> n.maxWidth(200).wrapMode(mode)).build().nodes()
        .orElseThrow();
  }

  @Test
  void splitsWordsWhenKeepingThemWouldProduceExcessiveHeight() {
    var approximate = new NodeSizer(new TextWrapper(TextMeasurers.approximate()));
    String text = "aaaaaaaaaa";
    for (var shape : List.of(NodeShape.DIAMOND, NodeShape.ELLIPSE)) {
      var style = NodeStyle.builder().shape(shape).fontSize(12).build();
      for (int cap : List.of(96, 97)) {
        var target = AutoSizeOptions.builder().nodes(n -> n.maxWidth(cap)).build();
        var explicit = approximate.size(text, style, target.nodes().orElseThrow(), BASE);
        assertTrue(explicit.width() <= cap && explicit.height() < 200, explicit::toString);
        assertTrue(explicit.value().contains("\n"));
        assertEquals(text, explicit.value().replace("\n", ""));
        var editor = AutoSizeOptions.builder()
            .nodes(n -> n.maxWidth(cap).wrapMode(TextWrapMode.DRAWIO)).build();
        assertEquals(new Box(text, explicit.width(), explicit.height()),
            approximate.size(text, style, editor.nodes().orElseThrow(), BASE));
      }
    }
  }

  @Test
  void leavesWholePixelClearanceForAnIndivisibleCluster() {
    var fractional = new NodeSizer(
        new TextWrapper((line, style) -> new TextMetrics(Math.nextDown(20.0), 12)));
    String cluster = "e\u0301";
    for (var shape : List.of(NodeShape.DIAMOND, NodeShape.ELLIPSE)) {
      var style = NodeStyle.builder().shape(shape).build();
      for (var mode : TextWrapMode.values()) {
        var options = AutoSizeOptions.builder()
            .nodes(n -> n.minWidth(1).padding(2).maxWidth(24).wrapMode(mode)).build();
        var box = fractional.size(cluster, style, options.nodes().orElseThrow(), BASE);
        assertEquals(cluster, box.value());
        assertEquals(25, box.width());
        assertTrue(box.height() <= 401);
        checkCorner(shape, box, 12, 8);
      }
    }
  }

  @Test
  void usesTheRoundedMinimumForEveryRectangularTarget() {
    var wrapper = new TextWrapper((line, style) -> new TextMetrics(10.25 * line.length(), 12));
    var target = AutoSizeOptions.builder()
        .nodes(n -> n.padding(2).minHeight(1).minWidth(24.1).maxWidth(24.8)).build().nodes()
        .orElseThrow();
    var edge = new DefaultEdge("a", "b", "AB");
    var group = new DefaultGroup("g", new DefaultDiagram("AB", List.of(), List.of()));
    var expected = new Box("AB", 25, 16);
    assertEquals(expected, new NodeSizer(wrapper).size("AB", NodeStyle.defaults(), target, BASE));
    assertEquals(expected, new EdgeLabelSizer(wrapper).size(edge, target, new EdgeLabelSize(1, 1)));
    assertEquals(new Box("AB", 25, Math.max(16, group.groupStyle().headerHeight())),
        new GroupHeaderSizer(wrapper).size(group, target));
  }

  @Test
  void rectangle() {
    var fit = target(SizeMode.FIT_CONTENT, 24);
    var grow = target(SizeMode.GROW_ONLY, 24);
    var wrap24 = target(SizeMode.WRAP, 24);
    assertEquals(new Box("AB", 24, 16), size("AB", fit));
    assertEquals(new Box("AB", 160, 60), size("AB", grow));
    assertEquals(new Box("AB\nCD", 24, 28), size("ABCD", wrap24));
  }

  @Test
  void checksPaddedCornersOfUnequalRows() {
    var variable = new NodeSizer(new TextWrapper(
        (line, style) -> new TextMetrics(10.25 * line.length(), line.length() == 1 ? 9.5 : 14.25)));
    for (var shape : NodeShape.values()) {
      var style = NodeStyle.builder().shape(shape).rounded(true).arcSize(35).build();
      var box = variable.size("A\nBCD", style, target(SizeMode.FIT_CONTENT, 24), BASE);
      assertEquals("A\nBCD", box.value());
      assertEquals(Math.ceil(box.width()), box.width());
      assertEquals(Math.ceil(box.height()), box.height());
      double halfHeight = (9.5 + 14.25) / 2;
      checkCorner(shape, box, 10.25 / 2 + 2, halfHeight + 2);
      checkCorner(shape, box, 30.75 / 2 + 2, halfHeight + 2);
      checkCorner(shape, box, 30.75 / 2 + 2, halfHeight - 9.5 + 2);
    }
  }

  private void checkCorner(NodeShape shape, Box box, double x, double y) {
    double u = x / (box.width() / 2);
    double v = y / (box.height() / 2);
    assertTrue(u <= 1 && v <= 1);
    switch (shape) {
      case DIAMOND -> assertTrue(u + v <= 1);
      case ELLIPSE -> assertTrue(u * u + v * v <= 1);
      case RECTANGLE -> {
        double radius = Math.min(box.width(), box.height()) * 0.35;
        double dx = Math.max(0, x - box.width() / 2 + radius);
        double dy = Math.max(0, y - box.height() / 2 + radius);
        assertTrue(dx * dx + dy * dy <= radius * radius);
      }
    }
  }

  @Test
  void floorsFractionalCapsAndRelaxesOnlyForIndivisibleContentOrMinimums() {
    var target = target(SizeMode.WRAP, 24.9);
    var fractional = new NodeSizer(
        new TextWrapper((line, style) -> new TextMetrics(10.25 * line.length(), 12)));
    assertEquals(new Box("A\nB", 15, 28),
        fractional.size("AB", NodeStyle.defaults(), target, BASE));
    var diamond = NodeStyle.builder().shape(NodeShape.DIAMOND).build();
    var wrapped = sizer.size("AB", diamond, target, BASE);
    assertEquals("A\nB", wrapped.value());
    assertTrue(wrapped.width() <= 24);
    String emoji = "\uD83D\uDC69\u200D\uD83D\uDCBB";
    var single = sizer.size(emoji, diamond, target(SizeMode.WRAP, 14.9), BASE);
    assertEquals(emoji, single.value());
    assertEquals(15, single.width());
    var forced = AutoSizeOptions.builder().nodes(n -> n.padding(2).minWidth(24.1).maxWidth(24.8))
        .build().nodes().orElseThrow();
    assertEquals(25, size("A", forced).width());
  }

  @Test
  void choosesFewerRowsBeforeNarrowerWidthForEqualArea() {
    var tiny = new NodeSizer(new TextWrapper((line, style) -> new TextMetrics(line.length(), 1)));
    var ellipse = NodeStyle.builder().shape(NodeShape.ELLIPSE).build();
    var target = AutoSizeOptions.builder()
        .nodes(n -> n.padding(0).minWidth(1).minHeight(1).maxWidth(3)).build().nodes()
        .orElseThrow();
    assertEquals(new Box("AB", 3, 2), tiny.size("AB", ellipse, target, BASE));
  }

  @Test
  void retriesWithTheWidestClusterWithoutBreakingEveryNarrowCluster() {
    var mixed = new NodeSizer(new TextWrapper(
        (line, style) -> new TextMetrics(line.replace("W", "aa").length() * 10, 12)));
    var ellipse = NodeStyle.builder().shape(NodeShape.ELLIPSE).build();
    var result = mixed.size("Wab", ellipse, target(SizeMode.WRAP, 14), BASE);
    assertEquals("W\nab", result.value());
    assertEquals(25, result.width());
  }

  @Test
  void choosesNarrowerEllipseForEqualArea() {
    var tiny = new NodeSizer(new TextWrapper((line, style) -> new TextMetrics(1, 1)));
    var ellipse = NodeStyle.builder().shape(NodeShape.ELLIPSE).build();
    assertEquals(new Box("A", 7, 8), tiny.size("A", ellipse, target(SizeMode.WRAP, 20), BASE));
  }

  @Test
  void handlesLargeRepresentableDimensionsAndRejectsOverflow() {
    var fit = target(SizeMode.FIT_CONTENT, 24);
    var diamond = NodeStyle.builder().shape(NodeShape.DIAMOND).build();
    var huge = new NodeSizer(new TextWrapper((line, style) -> new TextMetrics(12, 1e100)));
    var result = huge.size("A", diamond, fit, BASE);
    assertTrue(Double.isFinite(result.height()));
    assertTrue(16 / result.width() + 1e100 / result.height() <= 1);
    var overflow = new NodeSizer(
        new TextWrapper((line, style) -> new TextMetrics(Double.MAX_VALUE, Double.MAX_VALUE)));
    assertThrows(IllegalArgumentException.class, () -> overflow.size("A", diamond, fit, BASE));
    assertThrows(IllegalArgumentException.class,
        () -> overflow.size("A\nB", NodeStyle.defaults(), fit, BASE));
  }

  private Box size(String text, TargetSizeOptions target) {
    return sizer.size(text, NodeStyle.defaults(), target, BASE);
  }

  private TargetSizeOptions target(SizeMode mode, double cap) {
    return AutoSizeOptions.builder()
        .nodes(n -> n.mode(mode).minWidth(1).minHeight(1).padding(2).maxWidth(cap)).build().nodes()
        .orElseThrow();
  }
}
