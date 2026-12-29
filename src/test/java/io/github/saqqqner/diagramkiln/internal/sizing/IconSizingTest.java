package io.github.saqqqner.diagramkiln.internal.sizing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.DiagramData;
import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.NodeWithPresentation;
import io.github.saqqqner.diagramkiln.SizedDiagramNode;
import io.github.saqqqner.diagramkiln.TextMeasurer;
import io.github.saqqqner.diagramkiln.TextMetrics;
import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.config.TargetSizeOptions;
import io.github.saqqqner.diagramkiln.config.TextWrapMode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramIndex;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.layout.ElkLayout;
import io.github.saqqqner.diagramkiln.style.Icons;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class IconSizingTest {
  private static final TextMeasurer METRICS = (line, font) -> new TextMetrics(10 * line.length(),
      14);
  private static final TextMeasurer UNUSED = (line, font) -> {
    throw new AssertionError("Unexpected text measurement for '" + line + "'");
  };
  private static final NodeSize BASE = new NodeSize(160, 60);
  private static final LayoutOptions TINY = LayoutOptions.builder().nodeSize(3, 4).build();
  private final NodeSizer sizer = new NodeSizer(new TextWrapper(METRICS));

  @Test
  void centeredMultiline() {
    var target = target(SizeMode.FIT_CONTENT, TextWrapMode.EXPLICIT, 100, 1);
    var fit = sizer.sizeWithIcon("ABCD\nA", NodeStyle.defaults(), target, BASE);
    var iconOnly = sizer.sizeWithIcon("", NodeStyle.defaults(), target, BASE);
    assertEquals(66.0, fit.content().width());
    assertEquals(28.0, fit.content().height());
    assertEquals(new Box("ABCD\nA", 70, 32), fit.box());
    assertEquals(20.0, iconOnly.content().width());
    assertEquals(20.0, iconOnly.content().height());
    assertEquals(new Box("", 24, 24), iconOnly.box());
  }

  @Test
  void fitsPaddedIconAndLabelAsOneRectangleInsideEveryShape() {
    for (var shape : NodeShape.values()) {
      var style = NodeStyle.builder().shape(shape).rounded(true).arcSize(35).build();
      for (var mode : TextWrapMode.values()) {
        var target = target(SizeMode.FIT_CONTENT, mode, 120, 1);
        var fit = sizer.sizeWithIcon("ABCD\nA", style, target, BASE);
        assertEquals(new IconContent(40, 28, true), fit.content());
        assertPaddedCorner(shape, fit.box(), 35, 16);
      }
    }
  }

  @Test
  void reservesIconWidthBeforeWrappingAndKeepsTheWinningLabelMetrics() {
    for (var mode : TextWrapMode.values()) {
      var target = target(SizeMode.WRAP, mode, 70, 1);
      String value = mode == TextWrapMode.EXPLICIT ? "ABCD\nEFGH" : "ABCDEFGH";
      var fit = sizer.sizeWithIcon("ABCDEFGH", NodeStyle.defaults(), target, BASE);
      assertEquals(new Box(value, 70, 32), fit.box());
      assertEquals(new IconContent(40, 28, true), fit.content());
    }
  }

  @Test
  void keepsTheSameWrappedShapeGeometryInBothWrapModes() {
    for (var shape : List.of(NodeShape.DIAMOND, NodeShape.ELLIPSE)) {
      var style = NodeStyle.builder().shape(shape).build();
      var explicit = sizer.sizeWithIcon("ABCDEFGH", style,
          target(SizeMode.WRAP, TextWrapMode.EXPLICIT, 82, 1), BASE);
      var editor = sizer.sizeWithIcon("ABCDEFGH", style,
          target(SizeMode.WRAP, TextWrapMode.DRAWIO, 82, 1), BASE);
      assertTrue(explicit.box().value().contains("\n"));
      assertEquals(new Box("ABCDEFGH", explicit.box().width(), explicit.box().height()),
          editor.box());
      assertEquals(explicit.content(), editor.content());
      assertTrue(editor.box().width() <= 82);
      assertPaddedCorner(shape, editor.box(), editor.content().width() / 2 + 2,
          editor.content().height() / 2 + 2);
    }
  }

  @Test
  void relaxesTooNarrowCapsForAnIndivisibleClusterAndTheIcon() {
    for (var mode : TextWrapMode.values()) {
      var target = target(SizeMode.WRAP, mode, 10, 1);
      var fit = sizer.sizeWithIcon("A", NodeStyle.defaults(), target, BASE);
      assertEquals(new Box("A", 40, 24), fit.box());
      var diamond = NodeStyle.builder().shape(NodeShape.DIAMOND).build();
      var shaped = sizer.sizeWithIcon("A", diamond, target, BASE);
      assertEquals(41, shaped.box().width());
      assertPaddedCorner(NodeShape.DIAMOND, shaped.box(), 20, 12);
    }
  }

  @Test
  void keepsExtraWidthOutsideTheContentUnderGrowOnlyAndMinimums() {
    for (var wrap : TextWrapMode.values()) {
      for (var mode : SizeMode.values()) {
        var target = target(mode, wrap, 100.8, 100.1);
        var fit = sizer.sizeWithIcon("ABCD\nA", NodeStyle.defaults(), target, BASE);
        var expected = mode == SizeMode.GROW_ONLY
            ? new Box("ABCD\nA", 160, 60)
            : new Box("ABCD\nA", 101, 32);
        assertEquals(expected, fit.box());
        assertEquals(new IconContent(40, 28, true), fit.content());
      }
    }
  }

  @Test
  void measuresNestedIconOnlyLeafWithoutProbingText() {
    var data = Diagrams.fluent("root")
        .group("g", "", child -> child.node("icon", "", n -> n.icon(Icons.SERVER)))
        .node("control", "").edge("icon", "control").build();
    for (var mode : SizeMode.values()) {
      var sizing = AutoSizeOptions.builder()
          .nodes(n -> n.mode(mode).minWidth(1).minHeight(1).padding(2).maxWidth(10))
          .measurer(UNUSED).build();
      var prepared = prepare(data, sizing);
      assertEquals(Set.of("icon"), prepared.leafIds());
      assertEquals(Map.of("icon", new IconContent(0, 0, false)), prepared.iconContents());
      var index = new DiagramIndex(prepared.data());
      var measured = assertInstanceOf(SizedDiagramNode.class, index.node("icon"));
      assertEquals(new NodeSize(24, 24), measured.size());
      assertEquals(Icons.SERVER, assertInstanceOf(NodeWithPresentation.class, measured)
          .presentation().icon().orElseThrow());
      assertFalse(index.node("control") instanceof SizedDiagramNode);
      var geometry = new ElkLayout().layout(prepared.data(), TINY);
      PreparedGeometryValidator.validate(prepared, geometry, List.of());
      var control = geometry.nodes().stream().filter(n -> n.id().equals("control")).findFirst()
          .orElseThrow();
      assertEquals(3, control.width());
      assertEquals(4, control.height());
      assertEquals(1, geometry.edges().size());
    }
  }

  @Test
  void fitsIconOnlyShapesWithoutTextMeasurement() {
    var iconSizer = new NodeSizer(new TextWrapper(UNUSED));
    var target = target(SizeMode.WRAP, TextWrapMode.EXPLICIT, 60, 1);
    for (var shape : NodeShape.values()) {
      var style = NodeStyle.builder().shape(shape).rounded(true).arcSize(35).build();
      var fit = iconSizer.sizeWithIcon("", style, target, BASE);
      assertEquals(new IconContent(0, 0, false), fit.content());
      assertTrue(fit.box().width() <= 60);
      assertPaddedCorner(shape, fit.box(), 12, 12);
    }
  }

  @Test
  void skipsExplicitSizesAndDisabledNodeSizing() {
    var fixed = Diagrams.fluent("page")
        .node("fixed", "caption", n -> n.icon(Icons.DATABASE).size(2, 3)).build();
    var enabled = AutoSizeOptions.builder().nodes(n -> n.padding(0)).measurer(UNUSED).build();
    var explicit = prepare(fixed, enabled);
    assertEquals(Map.of(), explicit.iconContents());
    assertEquals(Set.of(), explicit.leafIds());
    var fixedNode = assertInstanceOf(SizedDiagramNode.class, explicit.data().nodes().get(0));
    assertEquals(new NodeSize(2, 3), fixedNode.size());
    assertEquals("caption", fixedNode.label());

    var disabled = AutoSizeOptions.builder().edgeLabels(e -> e.padding(0)).measurer(UNUSED).build();
    var unmeasured = prepare(page("caption"), disabled);
    assertEquals(Map.of(), unmeasured.iconContents());
    assertEquals(Set.of(), unmeasured.leafIds());
    assertFalse(unmeasured.data().nodes().get(0) instanceof SizedDiagramNode);
  }

  @Test
  void keepsImmutableMetricsForEachPageEvenWhenNodeIdsRepeat() {
    var sizing = AutoSizeOptions.builder().nodes(n -> n.mode(SizeMode.FIT_CONTENT))
        .measurer(METRICS).build();
    var overview = prepare(page("ABCD\nA"), sizing);
    var detail = prepare(page("ABCDEF\nA"), sizing);
    assertEquals(66, overview.iconContents().get("same").width());
    assertEquals(86, detail.iconContents().get("same").width());
    assertThrows(UnsupportedOperationException.class, () -> overview.iconContents().clear());

    var metrics = new HashMap<>(detail.iconContents());
    var prepared = new PreparedDiagram(detail.data(), detail.leafIds(), detail.edgeIndices(),
        detail.headerWidths(), metrics);
    metrics.clear();
    assertEquals(86, prepared.iconContents().get("same").width());
  }

  private void assertPaddedCorner(NodeShape shape, Box box, double x, double y) {
    double u = x / (box.width() / 2);
    double v = y / (box.height() / 2);
    assertTrue(u <= 1 && v <= 1, box::toString);
    switch (shape) {
      case DIAMOND -> assertTrue(u + v <= 1, box::toString);
      case ELLIPSE -> assertTrue(u * u + v * v <= 1, box::toString);
      case RECTANGLE -> {
        double radius = Math.min(box.width(), box.height()) * 0.35;
        double dx = Math.max(0, x - box.width() / 2 + radius);
        double dy = Math.max(0, y - box.height() / 2 + radius);
        assertTrue(Math.hypot(dx, dy) <= radius, box::toString);
      }
    }
  }

  private TargetSizeOptions target(SizeMode mode, TextWrapMode wrap, double cap, double minWidth) {
    return AutoSizeOptions.builder().nodes(
        n -> n.mode(mode).wrapMode(wrap).padding(2).minWidth(minWidth).minHeight(1).maxWidth(cap))
        .build().nodes().orElseThrow();
  }

  private DiagramData page(String label) {
    return Diagrams.fluent("page").node("same", label, n -> n.icon(Icons.SERVER)).build();
  }

  private PreparedDiagram prepare(DiagramData data, AutoSizeOptions sizing) {
    return DiagramSizer.prepare(DiagramValidator.snapshot(data), TINY, sizing,
        new EdgeLabelSize(120, 24), (id, label, children, style, width) -> {
          throw new AssertionError("Unexpected group-header sizing for " + id);
        });
  }
}
