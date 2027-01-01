package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.Direction;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.internal.sizing.DiagramSizer;
import io.github.saqqqner.diagramkiln.internal.sizing.PreparedDiagram;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramIndex;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.internal.validation.EdgeLabelGeometryValidator;
import io.github.saqqqner.diagramkiln.layout.ElkLayout;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AutoHeaderLayoutTest {
  private static final EdgeLabelSize FALLBACK = new EdgeLabelSize(120, 24);

  @ParameterizedTest
  @EnumSource(Direction.class)
  void wideInnerHeader(Direction direction) {
    var data = Diagrams.diagram("root")
        .group("parent", "P", p -> p.group("g", "Wide", inner -> inner.node("a", "A")))
        .node("outside", "Outside").edge("a", "outside", "crossing").build();
    var options = LayoutOptions.builder().direction(direction).nodeSize(40, 20).groupPadding(0)
        .build();
    var prepared = prepare(data, options);
    var header = (GroupHeaderLayout) new DiagramIndex(prepared.data()).node("g");
    double minimumWidth = header.minimumWidth();
    double headerHeight = header.groupStyle().headerHeight();
    assertEquals(480, minimumWidth);
    assertEquals(64, headerHeight);
    var result = new ElkLayout().layoutWithEdgeLabels(prepared.data(), options, FALLBACK);
    var g = node(result.geometry(), "g");
    var a = node(result.geometry(), "a");
    assertTrue(g.width() + 1e-5 >= minimumWidth);
    assertTrue(a.y() + 1e-5 >= g.y() + headerHeight);
    assertDoesNotThrow(() -> EdgeLabelGeometryValidator.validate(prepared.data(), result));
  }

  @Test
  void emptyGroupsKeepBaseDimensionsAndExpandForTheirHeaders() {
    var data = Diagrams.diagram("root").group("g", "Wide", g -> {
    }).group("s", "S", s -> {
    }).build();
    var options = LayoutOptions.builder().groupPadding(0).build();
    var result = new ElkLayout().layout(prepare(data, options).data(), options);
    assertEquals(480, node(result, "g").width());
    assertEquals(options.nodeHeight() + 64, node(result, "g").height());
    assertEquals(options.nodeWidth(), node(result, "s").width());
  }

  @ParameterizedTest
  @EnumSource(Direction.class)
  void widerContentStillDeterminesGroupWidth(Direction direction) {
    var data = Diagrams.diagram("root").group("g", "Wide", g -> g.node("a", "A")).build();
    var options = LayoutOptions.builder().direction(direction).nodeSize(600, 40).groupPadding(20)
        .build();
    var result = new ElkLayout().layout(prepare(data, options).data(), options);
    assertTrue(node(result, "g").width() >= 640);
  }

  private PreparedDiagram prepare(DiagramData data, LayoutOptions options) {
    var sizing = AutoSizeOptions.builder()
        .groupHeaders(g -> g.mode(SizeMode.FIT_CONTENT).padding(0))
        .measurer((line, style) -> new TextMetrics(120 * line.length(), 64)).build();
    return DiagramSizer.prepare(DiagramValidator.snapshot(data), options, sizing, FALLBACK,
        PreparedGroup::new);
  }

  private PositionedNode node(LayoutResult result, String id) {
    return result.nodes().stream().filter(n -> n.id().equals(id)).findFirst().orElseThrow();
  }
}
