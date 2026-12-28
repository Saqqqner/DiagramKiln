package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.LayerConstraint;
import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.style.Arrow;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.EdgeStyleOverrides;
import io.github.saqqqner.diagramkiln.style.GroupStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyleOverrides;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyleOverrides;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverrideCaptureTest {
  @Test
  void captureReadsSelectionOnce() {
    var service = new Service();
    var selected = service.selected;
    var first = DiagramValidator.snapshot(input(List.of(service)));
    service.id = "changed";
    service.label = "Changed";
    service.selected = NodeStyle.builder().rounded(true).buildOverrides();
    service.size = new NodeSize(100, 30);
    service.layout = NodeLayout.defaults();

    var leaf = DiagramValidator.snapshot(first).nodes().get(0);
    assertEquals(1, service.reads);
    assertEquals("api", leaf.id());
    assertEquals("API", leaf.label());
    assertEquals(selected, assertInstanceOf(NodeWithOverrides.class, leaf).nodeOverrides());
    assertEquals(new NodeSize(160, 60), assertInstanceOf(SizedDiagramNode.class, leaf).size());
    assertEquals(new NodeLayout(LayerConstraint.FIRST),
        assertInstanceOf(LayoutDiagramNode.class, leaf).layout());
    assertFalse(assertInstanceOf(NodeWithOverrides.class, leaf).nodeOverrides()
        .applyTo(NodeStyle.builder().rounded(true).build()).rounded());
  }

  @Test
  void captureRetainsOnlyThePresentLeafCapabilities() {
    var selected = NodeStyle.builder().shape(NodeShape.ELLIPSE).buildOverrides();
    var size = new NodeSize(100, 30);
    var layout = new NodeLayout(LayerConstraint.LAST);
    var data = input(List.of(new Leaf("plain", "Plain", selected),
        new SizedLeaf("sized", "Sized", selected, size),
        new LayoutLeaf("layout", "Layout", selected, layout)));
    var nodes = DiagramValidator.snapshot(DiagramValidator.snapshot(data)).nodes();

    assertEquals(List.of("plain", "sized", "layout"), nodes.stream().map(DiagramNode::id).toList());
    for (var node : nodes)
      assertEquals(selected, assertInstanceOf(NodeWithOverrides.class, node).nodeOverrides());
    assertFalse(nodes.get(0) instanceof SizedDiagramNode);
    assertFalse(nodes.get(0) instanceof LayoutDiagramNode);
    assertEquals(size, assertInstanceOf(SizedDiagramNode.class, nodes.get(1)).size());
    assertFalse(nodes.get(1) instanceof LayoutDiagramNode);
    assertFalse(nodes.get(2) instanceof SizedDiagramNode);
    assertEquals(layout, assertInstanceOf(LayoutDiagramNode.class, nodes.get(2)).layout());
  }

  @Test
  void captureRetainsNestedGroupsAndParallelEdgesAfterInputChanges() {
    var child = new Service();
    var group = new MutableGroup();
    var plain = new Link("box", "api", "plain", EdgeStyle.builder().dashed(true).buildOverrides());
    var sized = new SizedLink();
    var groupOverrides = group.selected;
    var edgeOverrides = sized.selected;
    var children = new ArrayList<DiagramNode>(List.of(child));
    var innerEdges = new ArrayList<DiagramEdge>(List.of(sized));
    group.children = new Input("Section", children, innerEdges);
    var outerNodes = new ArrayList<DiagramNode>(List.of(group));
    var outerEdges = new ArrayList<DiagramEdge>(List.of(plain));
    var first = DiagramValidator.snapshot(new Input("Page", outerNodes, outerEdges));

    group.children = input(List.of());
    group.selected = GroupStyle.builder().buildOverrides();
    child.label = "Changed child";
    sized.label = "Changed edge";
    sized.selected = EdgeStyle.builder().buildOverrides();
    sized.size = new EdgeLabelSize(100, 30);
    outerNodes.clear();
    outerEdges.clear();
    children.clear();
    innerEdges.clear();

    var second = DiagramValidator.snapshot(first);
    var container = assertInstanceOf(GroupWithOverrides.class, second.nodes().get(0));
    assertEquals("box", container.id());
    assertEquals("Section", container.label());
    assertEquals(groupOverrides, container.groupOverrides());
    assertFalse(container instanceof SizedDiagramNode);
    assertFalse(container instanceof LayoutDiagramNode);
    assertFalse(container instanceof NodeWithOverrides);
    assertEquals("API", container.diagram().nodes().get(0).label());
    var rootEdge = assertInstanceOf(EdgeWithOverrides.class, second.edges().get(0));
    var nestedEdge = assertInstanceOf(EdgeWithOverrides.class, container.diagram().edges().get(0));
    assertEquals("box", rootEdge.sourceId());
    assertEquals("api", rootEdge.targetId());
    assertEquals("plain", rootEdge.label());
    assertEquals(plain.edgeOverrides(), rootEdge.edgeOverrides());
    assertFalse(rootEdge instanceof SizedDiagramEdge);
    assertEquals(rootEdge.sourceId(), nestedEdge.sourceId());
    assertEquals(rootEdge.targetId(), nestedEdge.targetId());
    assertEquals("sized", nestedEdge.label());
    assertEquals(edgeOverrides, nestedEdge.edgeOverrides());
    assertEquals(new EdgeLabelSize(80, 20),
        assertInstanceOf(SizedDiagramEdge.class, nestedEdge).labelSize());
    assertEquals(1, group.reads);
    assertEquals(1, sized.reads);
    assertEquals(1, child.reads);
  }

  @Test
  void completeStyleAccessorsUseLibraryDefaultsAsBase() {
    var leaf = new Leaf("api", "API",
        NodeStyle.builder().shape(NodeShape.DIAMOND).buildOverrides());
    var group = new Group("box", input(List.of(leaf)),
        GroupStyle.builder().headerHeight(0).buildOverrides());
    var edge = new Link("box", "api", "Link",
        EdgeStyle.builder().endArrow(Arrow.NONE).buildOverrides());
    assertEquals(NodeStyle.builder().shape(NodeShape.DIAMOND).build(), leaf.style());
    assertEquals(GroupStyle.builder().headerHeight(0).build(), group.groupStyle());
    assertEquals(EdgeStyle.builder().endArrow(Arrow.NONE).build(), edge.style());
  }

  @Test
  void rejectsLeafCapabilitiesOnGroups() {
    var nested = input(List.of());
    var groupOverrides = GroupStyle.builder().buildOverrides();
    var leafOverrides = NodeStyle.builder().buildOverrides();
    assertInvalid(input(List.of(new LeafGroup("box", nested, groupOverrides, leafOverrides))),
        "group box", "leaf overrides");
    assertInvalid(input(List.of(new SizedGroup("box", nested, groupOverrides, new NodeSize(4, 4)))),
        "group box", "leaf size");
    assertInvalid(
        input(List.of(new LayoutGroup("box", nested, groupOverrides, NodeLayout.defaults()))),
        "group box", "leaf layout");
  }

  @Test
  void rejectsNullSelectionsWithElementContext() {
    var leaf = new Leaf("api", "API", null);
    var group = new Group("box", input(List.of()), null);
    var edge = new Link("box", "api", "Link", null);
    assertInvalid(input(List.of(leaf)), "node api", "overrides");
    assertInvalid(input(List.of(group)), "group box", "overrides");
    assertInvalid(new Input("Page", List.of(), List.of(edge)), "edge box -> api", "overrides");
    assertThrows(IllegalArgumentException.class, leaf::style);
    assertThrows(IllegalArgumentException.class, group::groupStyle);
    assertThrows(IllegalArgumentException.class, edge::style);
  }

  private static void assertInvalid(DiagramData data, String context, String problem) {
    var error = assertThrows(IllegalArgumentException.class, () -> DiagramValidator.snapshot(data));
    assertTrue(error.getMessage().contains(context), error::getMessage);
    assertTrue(error.getMessage().contains(problem), error::getMessage);
  }

  private static Input input(List<? extends DiagramNode> nodes) {
    return new Input("Page", nodes, List.of());
  }

  private record Input(String sectionName, List<? extends DiagramNode> nodes,
      List<? extends DiagramEdge> edges) implements DiagramData {
  }

  private record Leaf(String id, String label,
      NodeStyleOverrides nodeOverrides) implements NodeWithOverrides {
  }

  private record SizedLeaf(String id, String label, NodeStyleOverrides nodeOverrides,
      NodeSize size) implements NodeWithOverrides, SizedDiagramNode {
  }

  private record LayoutLeaf(String id, String label, NodeStyleOverrides nodeOverrides,
      NodeLayout layout) implements NodeWithOverrides, LayoutDiagramNode {
  }

  private record Group(String id, DiagramData diagram,
      GroupStyleOverrides groupOverrides) implements GroupWithOverrides {
  }

  private record LeafGroup(String id, DiagramData diagram, GroupStyleOverrides groupOverrides,
      NodeStyleOverrides nodeOverrides) implements GroupWithOverrides, NodeWithOverrides {
  }

  private record SizedGroup(String id, DiagramData diagram, GroupStyleOverrides groupOverrides,
      NodeSize size) implements GroupWithOverrides, SizedDiagramNode {
  }

  private record LayoutGroup(String id, DiagramData diagram, GroupStyleOverrides groupOverrides,
      NodeLayout layout) implements GroupWithOverrides, LayoutDiagramNode {
  }

  private record Link(String sourceId, String targetId, String label,
      EdgeStyleOverrides edgeOverrides) implements EdgeWithOverrides {
  }

  private static final class Service
      implements
        NodeWithOverrides,
        SizedDiagramNode,
        LayoutDiagramNode {
    private String id = "api";
    private String label = "API";
    private NodeStyleOverrides selected = NodeStyle.builder().rounded(false).buildOverrides();
    private NodeSize size = new NodeSize(160, 60);
    private NodeLayout layout = new NodeLayout(LayerConstraint.FIRST);
    private int reads;

    @Override
    public String id() {
      return id;
    }

    @Override
    public String label() {
      return label;
    }

    @Override
    public NodeSize size() {
      return size;
    }

    @Override
    public NodeLayout layout() {
      return layout;
    }

    @Override
    public NodeStyleOverrides nodeOverrides() {
      reads++;
      return selected;
    }

    @Override
    public NodeStyle style() {
      throw new AssertionError("style() called during capture");
    }
  }

  private static final class MutableGroup implements GroupWithOverrides {
    private DiagramData children;
    private GroupStyleOverrides selected = GroupStyle.builder().headerHeight(0).buildOverrides();
    private int reads;

    @Override
    public String id() {
      return "box";
    }

    @Override
    public DiagramData diagram() {
      return children;
    }

    @Override
    public GroupStyleOverrides groupOverrides() {
      reads++;
      return selected;
    }

    @Override
    public GroupStyle groupStyle() {
      throw new AssertionError("groupStyle() called during capture");
    }
  }

  private static final class SizedLink implements EdgeWithOverrides, SizedDiagramEdge {
    private String label = "sized";
    private EdgeStyleOverrides selected = EdgeStyle.builder().endArrow(Arrow.NONE).buildOverrides();
    private EdgeLabelSize size = new EdgeLabelSize(80, 20);
    private int reads;

    @Override
    public String sourceId() {
      return "box";
    }

    @Override
    public String targetId() {
      return "api";
    }

    @Override
    public String label() {
      return label;
    }

    @Override
    public EdgeLabelSize labelSize() {
      return size;
    }

    @Override
    public EdgeStyleOverrides edgeOverrides() {
      reads++;
      return selected;
    }

    @Override
    public EdgeStyle style() {
      throw new AssertionError("style() called during capture");
    }
  }
}
