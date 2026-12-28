package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.LayerConstraint;
import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramIndex;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.EdgeStyleOverrides;
import io.github.saqqqner.diagramkiln.style.GroupStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyleOverrides;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyleOverrides;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ThemeDslTest {
  @Test
  void distinguishesIntent() {
    var square = NodeStyle.builder().rounded(false).buildOverrides();
    var colored = NodeStyle.builder().fillColor("#123456").build();
    var data = Diagrams.diagram("Order").node("bare", "Bare")
        .node("pinned", "Pinned", NodeStyle.builder().build())
        .nodeWithOverrides("partial", "Partial", square).node("colored", "Colored", colored)
        .build();

    assertFalse(data.nodes().get(0) instanceof NodeWithOverrides);
    assertEquals(NodeStyleOverrides.all(NodeStyle.defaults()),
        assertInstanceOf(NodeWithOverrides.class, data.nodes().get(1)).nodeOverrides());
    assertEquals(square,
        assertInstanceOf(NodeWithOverrides.class, data.nodes().get(2)).nodeOverrides());
    assertFalse(data.nodes().get(3) instanceof NodeWithOverrides);
    assertEquals(colored, data.nodes().get(3).style());
  }

  @Test
  void preservesExplicitSizesAndConstraintsAlongsideStyleIntent() {
    var selection = NodeStyle.builder().rounded(false).buildOverrides();
    var pinned = NodeStyleOverrides.all(NodeStyle.defaults());
    var layout = new NodeLayout(LayerConstraint.FIRST);
    var data = Diagrams.diagram("Mixed").node("bareSized", "Bare sized", 120, 45)
        .node("pinnedSized", "Pinned sized", NodeStyle.defaults(), 121, 46)
        .node("pinnedLayout", "Pinned layout", NodeStyle.defaults(), layout)
        .node("pinnedBoth", "Pinned both", NodeStyle.defaults(), 122, 47, layout)
        .nodeWithOverrides("partialSized", "Partial sized", selection, 123, 48)
        .nodeWithOverrides("partialLayout", "Partial layout", selection, layout)
        .nodeWithOverrides("partialBoth", "Partial both", selection, 124, 49, layout).build();
    var nodes = data.nodes();

    assertEquals(new NodeSize(120, 45),
        assertInstanceOf(SizedDiagramNode.class, nodes.get(0)).size());
    assertFalse(nodes.get(0) instanceof NodeWithOverrides);
    assertLeaf(nodes.get(1), pinned, new NodeSize(121, 46), null);
    assertLeaf(nodes.get(2), pinned, null, layout);
    assertLeaf(nodes.get(3), pinned, new NodeSize(122, 47), layout);
    assertLeaf(nodes.get(4), selection, new NodeSize(123, 48), null);
    assertLeaf(nodes.get(5), selection, null, layout);
    assertLeaf(nodes.get(6), selection, new NodeSize(124, 49), layout);
  }

  @Test
  void preservesOmittedCompleteAndPartialEdgeStylesWithOrWithoutLabelSize() {
    var dashed = EdgeStyle.builder().dashed(true).buildOverrides();
    var sized = new EdgeLabelSize(50, 20);
    var pinned = EdgeStyleOverrides.all(EdgeStyle.defaults());
    var colored = EdgeStyle.builder().strokeColor("#123456").build();
    var data = Diagrams.diagram("Retry").node("a", "A").node("b", "B").edge("a", "b", "bare")
        .edge("a", "b", "pinned", EdgeStyle.builder().build())
        .edge("a", "b", "pinned sized", EdgeStyle.defaults(), sized)
        .edgeWithOverrides("a", "b", "partial", dashed)
        .edgeWithOverrides("a", "b", "partial sized", dashed, sized)
        .edge("a", "b", "colored", colored).build();
    var edges = data.edges();

    assertFalse(edges.get(0) instanceof EdgeWithOverrides);
    assertEdge(edges.get(1), pinned, null);
    assertEdge(edges.get(2), pinned, sized);
    assertEdge(edges.get(3), dashed, null);
    assertEdge(edges.get(4), dashed, sized);
    assertFalse(edges.get(5) instanceof EdgeWithOverrides);
    assertEquals(colored, edges.get(5).style());
  }

  @Test
  void preservesGroupStyleIntentAcrossImmediateAndDocumentCapture() {
    var before = new AtomicReference<>("Before");
    DiagramNode mutable = new DiagramNode() {
      @Override
      public String id() {
        return "external";
      }

      @Override
      public String label() {
        return before.get();
      }
    };
    var source = new DefaultDiagram("Supplied", List.of(mutable), List.of());
    var nested = new AtomicReference<Diagrams.Builder>();
    var partial = GroupStyle.builder().headerHeight(36).buildOverrides();
    var pinned = GroupStyleOverrides.all(GroupStyle.defaults());
    var dashed = EdgeStyle.builder().dashed(true).buildOverrides();
    var colored = GroupStyle.builder().fillColor("#123456").build();
    var empty = Diagrams.diagram("Empty").build();
    var root = Diagrams.diagram("Root").group("bare", empty).group("bareCallback", "Bare", g -> {
    }).group("pinned", empty, GroupStyle.builder().build())
        .group("pinnedCallback", "Pinned", GroupStyle.defaults(), g -> {
        }).groupWithOverrides("supplied", source, partial)
        .groupWithOverrides("callback", "Callback", partial, g -> {
          nested.set(g);
          g.node("styleOmitted", "Style omitted")
              .node("stylePinned", "Style pinned", NodeStyle.defaults())
              .edgeWithOverrides("stylePinned", "external", "Cross-group", dashed);
        }).group("colored", empty, colored).edge("supplied", "callback", "Root");
    before.set("After");
    nested.get().node("later", "Later");
    var page = Diagrams.document().page("page", "Tab", root.build()).build().pages().get(0);
    var index = new DiagramIndex(page.data());

    assertFalse(index.node("bare") instanceof GroupWithOverrides);
    assertFalse(index.node("bareCallback") instanceof GroupWithOverrides);
    assertEquals(pinned,
        assertInstanceOf(GroupWithOverrides.class, index.node("pinned")).groupOverrides());
    assertEquals(pinned,
        assertInstanceOf(GroupWithOverrides.class, index.node("pinnedCallback")).groupOverrides());
    var supplied = assertInstanceOf(GroupWithOverrides.class, index.node("supplied"));
    var callback = assertInstanceOf(GroupWithOverrides.class, index.node("callback"));
    assertEquals(partial, supplied.groupOverrides());
    assertEquals("Supplied", supplied.label());
    assertEquals("Before", supplied.diagram().nodes().get(0).label());
    assertEquals(partial, callback.groupOverrides());
    assertEquals("Callback", callback.label());
    assertEquals(List.of("styleOmitted", "stylePinned"),
        callback.diagram().nodes().stream().map(DiagramNode::id).toList());
    assertFalse(index.node("styleOmitted") instanceof NodeWithOverrides);
    assertEquals(NodeStyleOverrides.all(NodeStyle.defaults()),
        assertInstanceOf(NodeWithOverrides.class, index.node("stylePinned")).nodeOverrides());
    assertFalse(index.node("colored") instanceof GroupWithOverrides);
    assertEquals(colored, assertInstanceOf(DiagramGroup.class, index.node("colored")).groupStyle());
    assertEquals(List.of("Root", "Cross-group"),
        index.edges().stream().map(DiagramEdge::label).toList());
    assertEdge(index.edges().get(1), dashed, null);
  }

  @Test
  void rejectsMissingSelectionsAndRequiredMetadata() {
    var node = NodeStyle.builder().buildOverrides();
    var edge = EdgeStyle.builder().buildOverrides();
    var group = GroupStyle.builder().buildOverrides();
    var empty = Diagrams.diagram("Empty").build();
    var builder = Diagrams.diagram("Invalid");

    assertThrows(IllegalArgumentException.class, () -> builder.nodeWithOverrides("n", "N", null));
    assertThrows(IllegalArgumentException.class,
        () -> builder.nodeWithOverrides("n", "N", node, null));
    assertThrows(IllegalArgumentException.class,
        () -> builder.nodeWithOverrides("n", "N", node, 120, 40, null));
    assertThrows(IllegalArgumentException.class,
        () -> builder.nodeWithOverrides("n", "N", node, 0, 40));
    assertThrows(IllegalArgumentException.class,
        () -> builder.edgeWithOverrides("a", "b", "Edge", null));
    assertThrows(IllegalArgumentException.class,
        () -> builder.edgeWithOverrides("a", "b", "Edge", edge, null));
    assertThrows(IllegalArgumentException.class,
        () -> builder.groupWithOverrides("g", empty, null));
    assertThrows(IllegalArgumentException.class,
        () -> builder.groupWithOverrides("g", null, group));
    assertThrows(IllegalArgumentException.class,
        () -> builder.groupWithOverrides("g", "G", null, g -> {
        }));
    assertThrows(IllegalArgumentException.class,
        () -> builder.groupWithOverrides("g", "G", group, null));
    assertEquals(List.of(), builder.build().nodes());
  }

  @Test
  void keepsLegacyNullCallsUnambiguousAndDefersInvalidStyleAndText() {
    var empty = Diagrams.diagram("Empty").build();
    var node = Diagrams.diagram("Node").node("a", "A", null);
    var edge = Diagrams.diagram("Edge").node("a", "A").edge("a", "a", "", null);
    var group = Diagrams.diagram("Group").group("g", empty, null);
    var callback = Diagrams.diagram("Callback").group("g", "G", null, g -> {
    });
    var pinnedNode = Diagrams.diagram("Node").node("a", null, NodeStyle.defaults());
    var pinnedEdge = Diagrams.diagram("Edge").edge(null, "a", "", EdgeStyle.defaults());
    var pinnedGroup = Diagrams.diagram("Group").group(null, empty, GroupStyle.defaults());

    for (var builder : List.of(node, edge, group, callback, pinnedNode, pinnedEdge, pinnedGroup))
      assertThrows(IllegalArgumentException.class, builder::build);
  }

  private void assertLeaf(DiagramNode node, NodeStyleOverrides selection, NodeSize size,
      NodeLayout layout) {
    assertEquals(selection, assertInstanceOf(NodeWithOverrides.class, node).nodeOverrides());
    if (size == null)
      assertFalse(node instanceof SizedDiagramNode);
    else
      assertEquals(size, assertInstanceOf(SizedDiagramNode.class, node).size());
    if (layout == null)
      assertFalse(node instanceof LayoutDiagramNode);
    else
      assertEquals(layout, assertInstanceOf(LayoutDiagramNode.class, node).layout());
  }

  private void assertEdge(DiagramEdge edge, EdgeStyleOverrides selection, EdgeLabelSize size) {
    assertEquals(selection, assertInstanceOf(EdgeWithOverrides.class, edge).edgeOverrides());
    if (size == null)
      assertFalse(edge instanceof SizedDiagramEdge);
    else
      assertEquals(size, assertInstanceOf(SizedDiagramEdge.class, edge).labelSize());
  }
}
