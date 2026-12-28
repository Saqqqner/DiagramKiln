package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.LayerConstraint;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.DefaultEdge;
import io.github.saqqqner.diagramkiln.dto.DefaultGroup;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LayoutNode;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.dto.SizedEdge;
import io.github.saqqqner.diagramkiln.dto.SizedLayoutNode;
import io.github.saqqqner.diagramkiln.dto.SizedNode;
import io.github.saqqqner.diagramkiln.internal.sizing.DiagramSizer;
import io.github.saqqqner.diagramkiln.internal.sizing.PreparedDiagram;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramIndex;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DiagramSizerTest {
  private static final EdgeLabelSize FALLBACK = new EdgeLabelSize(120, 24);

  @Test
  void preservesRootFirstIndicesAndSnapshotMetadata() {
    var original = tree();
    var originalGroup = (DiagramGroup) original.nodes().get(0);
    var result = prepare(original,
        AutoSizeOptions.builder().nodes(n -> n.padding(0)).edgeLabels(e -> e.padding(0))
            .groupHeaders(g -> g.padding(0).maxWidth(20))
            .measurer((line, style) -> new TextMetrics(10 * line.length(), 12)).build());

    assertEquals(Set.of("a"), result.leafIds());
    assertEquals(Set.of(1), result.edgeIndices());
    var index = new DiagramIndex(result.data());
    var leaf = assertInstanceOf(SizedLayoutNode.class, index.node("a"));
    assertEquals(LayerConstraint.FIRST, leaf.layout().layerConstraint());
    assertEquals(originalGroup.diagram().nodes().get(1), index.node("b"));
    assertEquals(original.nodes().get(1), index.node("x"));
    assertEquals(original.edges().get(0), index.edges().get(0));
    var edge = assertInstanceOf(SizedEdge.class, index.edges().get(1));
    assertEquals(" a", edge.label());
    assertEquals(new EdgeLabelSize(20, 12), edge.labelSize());
    var captured = DiagramValidator.snapshot(result.data());
    var group = assertInstanceOf(GroupHeaderLayout.class, new DiagramIndex(captured).node("g"));
    assertEquals("ABCD", originalGroup.label());
    assertEquals("AB\nCD", group.label());
    assertEquals("inner", group.diagram().sectionName());
    assertEquals(20, group.minimumWidth());
    assertEquals(Map.of("g", 20.0), result.headerWidths());
    assertEquals(GroupStyle.builder().dashed(true).headerHeight(24).build(), group.groupStyle());
    assertEquals(0, originalGroup.groupStyle().headerHeight());
    assertEquals(captured, DiagramValidator.snapshot(captured));
    assertThrows(UnsupportedOperationException.class, () -> result.edgeIndices().clear());
    assertThrows(UnsupportedOperationException.class, () -> result.leafIds().clear());
    assertThrows(UnsupportedOperationException.class, () -> result.headerWidths().clear());
  }

  @Test
  void leavesEmptyTitlesAloneAndFloorsNonemptyHeadersInEveryMode() {
    var child = new DefaultDiagram("section", List.of(), List.of());
    var style = GroupStyle.builder().bold(true).fontSize(17).headerHeight(60).build();
    var empty = new DefaultGroup("empty", "", child, style);
    var title = new DefaultGroup("title", " ", child, style);
    var data = new DefaultDiagram("root", List.of(empty, title), List.of());
    for (var mode : SizeMode.values()) {
      var result = prepare(data, AutoSizeOptions.builder()
          .groupHeaders(g -> g.mode(mode).padding(0)).measurer((text, font) -> {
            assertEquals(" ", text);
            assertEquals(new TextStyle(17, true), font);
            return new TextMetrics(5, 10);
          }).build());
      assertEquals(Map.of("title", 5.0), result.headerWidths());
      assertEquals(empty, result.data().nodes().get(0));
      var group = assertInstanceOf(GroupHeaderLayout.class, result.data().nodes().get(1));
      assertEquals(style, group.groupStyle());
    }
  }

  @Test
  void countsEmptyEdgesBetweenMeasuredEdgesAndAppliesGrowOnlyFloors() {
    var style = EdgeStyle.builder().bold(true).fontSize(14).build();
    var root = tree();
    var data = new DefaultDiagram("root", root.nodes(),
        List.of(new DefaultEdge("a", "x", " ", style), new DefaultEdge("a", "x", "", style),
            root.edges().get(0)));
    var result = prepare(data, AutoSizeOptions.builder().edgeLabels(e -> e.mode(SizeMode.GROW_ONLY))
        .measurer((line, font) -> {
          if (line.equals(" ")) {
            assertEquals(new TextStyle(14, true), font);
          }
          return new TextMetrics(5, 10);
        }).build());
    assertEquals(Set.of(0, 3), result.edgeIndices());
    var index = new DiagramIndex(result.data());
    assertEquals(new SizedEdge("a", "x", " ", style, FALLBACK), index.edges().get(0));
    assertEquals(data.edges().get(1), index.edges().get(1));
    assertInstanceOf(DefaultGroup.class, index.node("g"));
    assertInstanceOf(LayoutNode.class, index.node("a"));
  }

  @Test
  void recapturingPreparedGroupsNeverReadsTheApplicationNodeAgain() {
    var source = new StringBuilder("before");
    var node = new DiagramNode() {
      public String id() {
        return "dynamic";
      }

      public String label() {
        return source.toString();
      }
    };
    var group = new DefaultGroup("g", new DefaultDiagram("name", List.of(node), List.of()));
    var data = new DefaultDiagram("root", List.of(group), List.of());
    var options = AutoSizeOptions.builder().groupHeaders(g -> g.padding(1)).build();
    var first = prepare(data, options);
    source.replace(0, source.length(), "after");
    var second = prepare(data, options);
    assertEquals("before",
        new DiagramIndex(DiagramValidator.snapshot(first.data())).node("dynamic").label());
    assertEquals("after", new DiagramIndex(second.data()).node("dynamic").label());
  }

  @Test
  void identifiesInvalidMeasurements() {
    var nodes = AutoSizeOptions.builder().nodes(n -> n.padding(0)).measurer((line, style) -> null)
        .build();
    var edges = AutoSizeOptions.builder()
        .edgeLabels(e -> e.mode(SizeMode.FIT_CONTENT).padding(Double.MAX_VALUE)).build();
    var groups = AutoSizeOptions.builder().groupHeaders(g -> g.padding(0))
        .measurer((line, style) -> null).build();
    assertTrue(assertThrows(IllegalArgumentException.class, () -> prepare(tree(), nodes))
        .getMessage().contains("node a"));
    assertTrue(assertThrows(IllegalArgumentException.class, () -> prepare(tree(), edges))
        .getMessage().contains("edge 1"));
    assertTrue(assertThrows(IllegalArgumentException.class, () -> prepare(tree(), groups))
        .getMessage().contains("group g"));
  }

  private DefaultDiagram tree() {
    var a = new LayoutNode("a", "A", NodeStyle.defaults(), new NodeLayout(LayerConstraint.FIRST));
    var b = new SizedNode("b", "fixed", NodeStyle.defaults(), new NodeSize(2, 3));
    var nested = new DefaultDiagram("inner", List.of(a, b),
        List.of(new DefaultEdge("a", "b", " a", EdgeStyle.defaults())));
    var g = new DefaultGroup("g", "ABCD", nested,
        GroupStyle.builder().dashed(true).headerHeight(0).build());
    var x = new DefaultNode("x", "", NodeStyle.defaults());
    return new DefaultDiagram("root", List.of(g, x),
        List.of(new SizedEdge("x", "a", "fixed", EdgeStyle.defaults(), FALLBACK)));
  }

  private PreparedDiagram prepare(DiagramData data, AutoSizeOptions sizing) {
    return DiagramSizer.prepare(DiagramValidator.snapshot(data), LayoutOptions.builder().build(),
        sizing, FALLBACK, PreparedGroup::new);
  }
}
