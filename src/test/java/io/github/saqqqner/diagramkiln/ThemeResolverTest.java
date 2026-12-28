package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.LayerConstraint;
import io.github.saqqqner.diagramkiln.config.NodeLayout;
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
import io.github.saqqqner.diagramkiln.internal.style.ThemeResolver;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramIndex;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.style.Arrow;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.EdgeStyleOverrides;
import io.github.saqqqner.diagramkiln.style.GroupStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyleOverrides;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyleOverrides;
import io.github.saqqqner.diagramkiln.style.Themes;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ThemeResolverTest {
  @Test
  void precedenceMatrixForNodes() {
    var custom = NodeStyle.builder().strokeColor("#123456").build();
    var data = Diagrams.diagram("Nodes").node("omitted", "Omitted")
        .node("complete", "Complete", NodeStyle.defaults())
        .nodeWithOverrides("partial", "Partial",
            NodeStyle.builder().rounded(false).buildOverrides())
        .nodes(
            List.of(new DefaultNode("legacyImplicit", "Legacy implicit"),
                new DefaultNode("legacyDefault", "Legacy default", NodeStyle.defaults()),
                new DefaultNode("legacyCustom", "Legacy custom", custom), new PinnedNode(
                    "pinnedDto", "Pinned DTO", NodeStyleOverrides.all(NodeStyle.defaults()))))
        .build();
    var resolved = ThemeResolver.resolve(DiagramValidator.snapshot(data), Themes.MODERN);
    var partial = NodeStyle.builder().fillColor("#EFF6FF").strokeColor("#2563EB")
        .fontColor("#172554").build();

    assertEquals(
        List.of(Themes.MODERN.node(), NodeStyle.defaults(), partial, Themes.MODERN.node(),
            Themes.MODERN.node(), custom, NodeStyle.defaults()),
        resolved.nodes().stream().map(DiagramNode::style).toList());
    resolved.nodes().forEach(node -> assertInstanceOf(DefaultNode.class, node));
  }

  @Test
  void precedenceMatrixForGroups() {
    var children = Diagrams.diagram("Content").build();
    var custom = GroupStyle.builder().strokeColor("#123456").build();
    var data = Diagrams.diagram("Groups").group("omitted", children)
        .group("complete", children, GroupStyle.defaults())
        .groupWithOverrides("partial", children,
            GroupStyle.builder().bold(false).headerHeight(0).buildOverrides())
        .nodes(List.of(new DefaultGroup("legacyImplicit", children),
            new DefaultGroup("legacyDefault", "Legacy default", children, GroupStyle.defaults()),
            new DefaultGroup("legacyCustom", "Legacy custom", children, custom),
            new PinnedGroup("pinnedDto", children, GroupStyleOverrides.all(GroupStyle.defaults()))))
        .build();
    var resolved = ThemeResolver.resolve(DiagramValidator.snapshot(data), Themes.MODERN);
    var partial = GroupStyle.builder().fillColor("#DBEAFE").strokeColor("#1D4ED8")
        .fontColor("#172554").headerHeight(0).build();

    assertEquals(
        List.of(Themes.MODERN.group(), GroupStyle.defaults(), partial, Themes.MODERN.group(),
            Themes.MODERN.group(), custom, GroupStyle.defaults()),
        resolved.nodes().stream()
            .map(node -> assertInstanceOf(DefaultGroup.class, node).groupStyle()).toList());
  }

  @Test
  void precedenceMatrixForEdges() {
    var custom = EdgeStyle.builder().strokeColor("#123456").build();
    var data = Diagrams.diagram("Edges").node("a", "A").node("b", "B").edge("a", "b", "Omitted")
        .edge("a", "b", "Complete", EdgeStyle.defaults())
        .edgeWithOverrides("a", "b", "Partial",
            EdgeStyle.builder().endArrow(Arrow.NONE).rounded(false).buildOverrides())
        .edges(List.of(new DefaultEdge("a", "b", "Legacy implicit"),
            new DefaultEdge("a", "b", "Legacy default", EdgeStyle.defaults()),
            new DefaultEdge("a", "b", "Legacy custom", custom),
            new PinnedEdge("a", "b", "Pinned DTO", EdgeStyleOverrides.all(EdgeStyle.defaults()))))
        .build();
    var resolved = ThemeResolver.resolve(DiagramValidator.snapshot(data), Themes.MODERN);
    var partial = EdgeStyle.builder().strokeColor("#2563EB").fontColor("#1E3A8A")
        .endArrow(Arrow.NONE).build();

    assertEquals(
        List.of(Themes.MODERN.edge(), EdgeStyle.defaults(), partial, Themes.MODERN.edge(),
            Themes.MODERN.edge(), custom, EdgeStyle.defaults()),
        resolved.edges().stream().map(DiagramEdge::style).toList());
    resolved.edges().forEach(edge -> assertInstanceOf(DefaultEdge.class, edge));
  }

  @Test
  void resolvesNestedStylesIndependentlyAndPreservesGeometryMetadataAndEdgeOrder() {
    var layout = new NodeLayout(LayerConstraint.FIRST);
    var labelSize = new EdgeLabelSize(90, 30);
    var square = NodeStyle.builder().rounded(false).buildOverrides();
    var root = Diagrams.diagram("Page").groupWithOverrides("left", "Left",
        GroupStyle.builder().fillColor("#123456").buildOverrides(),
        left -> left.nodeWithOverrides("both", "Both", square, 180, 60, layout)
            .nodeWithOverrides("sized", "Sized", square, 100, 40)
            .nodeWithOverrides("layout", "Layout", square, layout).edgeWithOverrides("both",
                "right", "Nested", EdgeStyle.builder().dashed(true).buildOverrides(), labelSize))
        .group("right", "Right", right -> right.node("child", "Child"))
        .edge("left", "child", "Root").build();
    var neutral = DiagramValidator.snapshot(root);
    var defaults = ThemeResolver.resolve(neutral, Themes.DEFAULT);
    var pastel = ThemeResolver.resolve(neutral, Themes.PASTEL);
    var index = new DiagramIndex(pastel);
    var left = assertInstanceOf(DefaultGroup.class, index.node("left"));
    var right = assertInstanceOf(DefaultGroup.class, index.node("right"));
    var both = assertInstanceOf(SizedLayoutNode.class, index.node("both"));
    var sized = assertInstanceOf(SizedNode.class, index.node("sized"));
    var constrained = assertInstanceOf(LayoutNode.class, index.node("layout"));
    var rootEdge = assertInstanceOf(DefaultEdge.class, pastel.edges().get(0));
    var nestedEdge = assertInstanceOf(SizedEdge.class, left.diagram().edges().get(0));

    assertNotSame(neutral, pastel);
    assertEquals("Page", pastel.sectionName());
    assertEquals(List.of("left", "both", "sized", "layout", "right", "child"),
        index.nodes().stream().map(DiagramNode::id).toList());
    assertEquals("Left", left.label());
    assertEquals("Left", assertInstanceOf(DefaultDiagram.class, left.diagram()).sectionName());
    assertEquals("Right", right.diagram().sectionName());
    assertEquals("#123456", left.groupStyle().fillColor());
    assertEquals("#8B75C0", left.groupStyle().strokeColor());
    assertEquals(Themes.PASTEL.group(), right.groupStyle());
    assertEquals(Themes.PASTEL.node(), index.node("child").style());
    assertEquals("left", index.parentId("both"));
    assertEquals("right", index.parentId("child"));
    assertEquals("Both", both.label());
    assertEquals("#FCE7F3", both.style().fillColor());
    assertEquals(new NodeSize(180, 60), both.size());
    assertEquals(layout, both.layout());
    assertEquals(new NodeSize(100, 40), sized.size());
    assertEquals(layout, constrained.layout());
    assertEquals(List.of(rootEdge, nestedEdge), index.edges());
    assertEquals(new DefaultEdge("left", "child", "Root", Themes.PASTEL.edge()), rootEdge);
    assertEquals(new SizedEdge("both", "right", "Nested", EdgeStyle.builder().strokeColor("#80639D")
        .fontColor("#56366E").rounded(true).dashed(true).build(), labelSize), nestedEdge);
    assertEquals(NodeStyle.defaults(), new DiagramIndex(defaults).node("both").style());
    var original = assertInstanceOf(NodeWithOverrides.class,
        new DiagramIndex(neutral).node("both"));
    assertEquals(square, original.nodeOverrides());
    assertEquals(NodeStyle.defaults(), original.style());
    assertEquals(defaults, ThemeResolver.resolve(neutral, Themes.DEFAULT));
    assertEquals(pastel, DiagramValidator.snapshot(pastel));
  }

  @Test
  void rejectsNullTheme() {
    var empty = new DefaultDiagram("Empty", List.of(), List.of());
    assertThrows(IllegalArgumentException.class, () -> ThemeResolver.resolve(empty, null));
  }

  private record PinnedNode(String id, String label,
      NodeStyleOverrides nodeOverrides) implements NodeWithOverrides {
  }

  private record PinnedGroup(String id, DiagramData diagram,
      GroupStyleOverrides groupOverrides) implements GroupWithOverrides {
  }

  private record PinnedEdge(String sourceId, String targetId, String label,
      EdgeStyleOverrides edgeOverrides) implements EdgeWithOverrides {
  }
}
