package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.LayerConstraint;
import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramIndex;
import io.github.saqqqner.diagramkiln.style.Arrow;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyle;
import io.github.saqqqner.diagramkiln.style.Icons;
import io.github.saqqqner.diagramkiln.style.JumpStyle;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.Themes;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FluentDiagramTest {
  @Test
  void isolationAndForwardReferences() {
    var child = new AtomicReference<FluentDiagramBuilder>();
    var group = new AtomicReference<GroupOptions>();
    var node = new AtomicReference<NodeOptions>();
    var edge = new AtomicReference<EdgeOptions>();
    var calls = new AtomicInteger();
    var layout = new NodeLayout(LayerConstraint.FIRST);
    String tooltip = "API\n<b>Escaped</b> & café";
    var builder = Diagrams.fluent("Overview").edge("api", "db", e -> {
      calls.incrementAndGet();
      edge.set(e);
      e.label("SQL").dashed(true).labelSize(45, 16);
    }).group("g", "Storage", g -> {
      calls.incrementAndGet();
      group.set(g);
      g.bold(true);
    }, contents -> {
      calls.incrementAndGet();
      child.set(contents);
      group.get().bold(false);
      contents.group("inner", "Data", nested -> nested.node("db", "DB").edge("db", "api"));
    }).node("api", "API", n -> {
      calls.incrementAndGet();
      node.set(n);
      n.rounded(true).rounded(false).size(130, 45).layout(layout).tooltip(tooltip)
          .icon(Icons.SERVER).linkToPage("detail");
    });

    node.get().rounded(true).size(150, 60).layout(NodeLayout.defaults()).tooltip("Changed")
        .icon(Icons.DATABASE).linkToPage("other");
    edge.get().label("Changed").dashed(false).labelSize(50, 20);
    child.get().node("later", "Later");
    assertEquals(4, calls.get());

    var first = builder.build();
    assertSame(builder, builder.node("extra", "Extra"));
    var second = builder.build();
    assertEquals(4, calls.get());
    assertEquals(List.of("g", "api"), first.nodes().stream().map(DiagramNode::id).toList());
    assertEquals(List.of("g", "api", "extra"),
        second.nodes().stream().map(DiagramNode::id).toList());

    var index = new DiagramIndex(first);
    assertEquals(List.of("g", "inner", "db", "api"),
        index.nodes().stream().map(DiagramNode::id).toList());
    assertEquals(List.of("SQL", ""), index.edges().stream().map(DiagramEdge::label).toList());
    var configuredGroup = assertInstanceOf(GroupWithOverrides.class, index.node("g"));
    assertEquals(GroupStyle.builder().bold(true).buildOverrides(),
        configuredGroup.groupOverrides());
    var api = index.node("api");
    assertEquals(NodeStyle.builder().rounded(false).buildOverrides(),
        assertInstanceOf(NodeWithOverrides.class, api).nodeOverrides());
    assertEquals(new NodeSize(130, 45), assertInstanceOf(SizedDiagramNode.class, api).size());
    assertEquals(layout, assertInstanceOf(LayoutDiagramNode.class, api).layout());
    var presentation = assertInstanceOf(NodeWithPresentation.class, api).presentation();
    assertEquals(tooltip, presentation.tooltip().orElseThrow());
    assertEquals(Icons.SERVER, presentation.icon().orElseThrow());
    assertEquals("detail", presentation.pageId().orElseThrow());
    var sql = first.edges().get(0);
    assertEquals(EdgeStyle.builder().dashed(true).buildOverrides(),
        assertInstanceOf(EdgeWithOverrides.class, sql).edgeOverrides());
    assertEquals(new EdgeLabelSize(45, 16),
        assertInstanceOf(SizedDiagramEdge.class, sql).labelSize());
  }

  @Test
  void failedCallbacksDoNotRegisterPartialElements() {
    var builder = Diagrams.fluent("Root").node("a", "A");
    var failure = new IllegalStateException("callback failed");
    assertSame(failure,
        assertThrows(IllegalStateException.class, () -> builder.node("bad", "Bad", n -> {
          n.bold(true);
          throw failure;
        })));
    assertSame(failure,
        assertThrows(IllegalStateException.class, () -> builder.edge("a", "a", e -> {
          e.label("Bad");
          throw failure;
        })));
    assertSame(failure,
        assertThrows(IllegalStateException.class, () -> builder.group("bad", "Bad", g -> {
          g.headerHeight(40);
          throw failure;
        }, child -> child.node("ignored", "Ignored"))));
    assertSame(failure, assertThrows(IllegalStateException.class,
        () -> builder.group("bad", "Bad", g -> g.headerHeight(40), child -> {
          child.node("ignored", "Ignored");
          throw failure;
        })));
    var data = builder.build();
    assertEquals(List.of("a"), data.nodes().stream().map(DiagramNode::id).toList());
    assertEquals(List.of(), data.edges());
  }

  @Test
  void validatesNestedGraphsAndRejectsInvalidOptions() {
    var builder = Diagrams.fluent("Root").node("a", "A");
    assertThrows(IllegalArgumentException.class,
        () -> builder.node("size", "Bad", n -> n.size(0, 40)));
    assertThrows(IllegalArgumentException.class,
        () -> builder.edge("a", "a", e -> e.labelSize(50, Double.NaN)));
    assertThrows(IllegalArgumentException.class,
        () -> builder.node("layout", "Bad", n -> n.layout(null)));
    assertThrows(IllegalArgumentException.class,
        () -> builder.node("style", "Bad", n -> n.fillColor("invalid")));
    assertThrows(IllegalArgumentException.class, () -> builder.node("callback", "Bad", null));
    assertThrows(IllegalArgumentException.class, () -> builder.edge("a", "a", null));
    assertThrows(IllegalArgumentException.class, () -> builder.group("callback", "Bad", null));
    assertThrows(IllegalArgumentException.class,
        () -> builder.group("callback", "Bad", null, child -> child.node("b", "B")));
    assertThrows(IllegalArgumentException.class,
        () -> builder.group("callback", "Bad", g -> g.bold(true), null));
    assertEquals(1, builder.build().nodes().size());

    var duplicate = Diagrams.fluent("Root").group("g", "Group", child -> child.node("a", "A"))
        .node("a", "Duplicate");
    assertThrows(IllegalArgumentException.class, duplicate::build);
    var unresolved = Diagrams.fluent("Root").group("g", "Group",
        child -> child.node("a", "A").edge("a", "missing"));
    assertThrows(IllegalArgumentException.class, unresolved::build);
    var invalidText = Diagrams.fluent("Root").group("g", "Group",
        child -> child.node("a", "Bad\u0000", n -> n.bold(true)));
    assertThrows(IllegalArgumentException.class, invalidText::build);
  }

  @Test
  void selectedDefaultsOverrideThemeWithoutReplacingUntouchedProperties() {
    String defaultFill = NodeStyle.defaults().fillColor();
    var data = Diagrams.fluent("Order")
        .node("api", "API", n -> n.rounded(false).fillColor(defaultFill))
        .group("g", "Storage", g -> g.headerHeight(0), child -> child.node("db", "DB"))
        .edge("api", "db", e -> e.endArrow(Arrow.NONE)).build();
    var theme = Themes.MODERN;
    var node = assertInstanceOf(NodeWithOverrides.class, data.nodes().get(0));
    var group = assertInstanceOf(GroupWithOverrides.class, data.nodes().get(1));
    var edge = assertInstanceOf(EdgeWithOverrides.class, data.edges().get(0));
    var nodeStyle = node.nodeOverrides().applyTo(theme.node());
    var groupStyle = group.groupOverrides().applyTo(theme.group());
    var edgeStyle = edge.edgeOverrides().applyTo(theme.edge());

    assertFalse(nodeStyle.rounded());
    assertEquals(defaultFill, nodeStyle.fillColor());
    assertEquals(theme.node().strokeColor(), nodeStyle.strokeColor());
    assertEquals(0, groupStyle.headerHeight());
    assertEquals(theme.group().bold(), groupStyle.bold());
    assertEquals(Arrow.NONE, edgeStyle.endArrow());
    assertEquals(theme.edge().rounded(), edgeStyle.rounded());
    assertEquals("", edge.label());
  }

  @Test
  void matchesEquivalentLegacyXmlIncludingSelectedDefaults() {
    String defaultFill = NodeStyle.defaults().fillColor();
    var theme = Themes.DARK;
    var nodeStyle = NodeStyle.builder().shape(NodeShape.RECTANGLE).rounded(false).arcSize(0)
        .fillColor(defaultFill).strokeColor("#123456").strokeWidth(2).dashed(false)
        .fontColor("#333333").fontSize(13).bold(false).buildOverrides();
    var edgeStyle = EdgeStyle.builder().strokeColor("#123456").strokeWidth(2).dashed(false)
        .fontColor("#333333").fontSize(13).bold(false).startArrow(Arrow.NONE).endArrow(Arrow.NONE)
        .jumpStyle(JumpStyle.NONE).jumpSize(0).endSize(0).rounded(false).arcSize(0)
        .buildOverrides();
    var groupStyle = GroupStyle.builder().fillColor("#FFFFFF").strokeColor("#123456").strokeWidth(2)
        .dashed(false).fontColor("#333333").fontSize(13).bold(false).headerHeight(33)
        .buildOverrides();
    var legacy = Diagrams.diagram("Order").nodeWithOverrides("api", "API", nodeStyle)
        .groupWithOverrides("g", "Storage", groupStyle, child -> child.node("db", "DB"))
        .edgeWithOverrides("api", "db", "SQL", edgeStyle).build();
    var fluent = Diagrams.fluent("Order")
        .node("api", "API",
            n -> n.shape(NodeShape.RECTANGLE).rounded(false).arcSize(0).fillColor(defaultFill)
                .strokeColor("#123456").strokeWidth(2).dashed(false).fontColor("#333333")
                .fontSize(13).bold(false))
        .group("g", "Storage",
            g -> g.fillColor("#FFFFFF").strokeColor("#123456").strokeWidth(2).dashed(false)
                .fontColor("#333333").fontSize(13).bold(false).headerHeight(33),
            child -> child.node("db", "DB"))
        .edge("api", "db",
            e -> e.label("SQL").strokeColor("#123456").strokeWidth(2).dashed(false)
                .fontColor("#333333").fontSize(13).bold(false).startArrow(Arrow.NONE)
                .endArrow(Arrow.NONE).jumpStyle(JumpStyle.NONE).jumpSize(0).endSize(0)
                .rounded(false).arcSize(0))
        .build();

    var exporter = DrawioExporter.builder().theme(theme).build();
    assertEquals(exporter.toXml(legacy), exporter.toXml(fluent));
  }
}
