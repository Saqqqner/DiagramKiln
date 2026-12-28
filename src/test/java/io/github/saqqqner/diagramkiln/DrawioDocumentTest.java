package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.LayerConstraint;
import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.dto.DefaultEdge;
import io.github.saqqqner.diagramkiln.dto.DefaultGroup;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DrawioDocumentTest {
  @Test
  void capturesOnBuild() {
    var data = new MutableDiagram();
    var empty = Diagrams.diagram("").build();
    var builder = Diagrams.document().page("a", "Repeated", data).page("A", "Repeated", data);
    assertThrows(IllegalArgumentException.class, () -> builder.page("a", "Duplicate ID", empty));
    assertEquals(0, data.sectionReads);

    data.section = "before";
    data.nodes.add(new DefaultNode("only-first", "First"));
    var first = builder.build();
    assertEquals(2, data.sectionReads);
    data.section = "after";
    data.nodes.clear();
    builder.page(" a ", "  図 & <ページ>  ", empty);
    var second = builder.build();
    assertEquals(4, data.sectionReads);

    assertEquals(List.of("a", "A"), first.pages().stream().map(p -> p.id()).toList());
    assertEquals(List.of("Repeated", "Repeated"),
        first.pages().stream().map(p -> p.name()).toList());
    assertEquals("before", first.pages().get(0).data().sectionName());
    assertEquals("before", first.pages().get(1).data().sectionName());
    assertEquals("only-first", first.pages().get(0).data().nodes().get(0).id());
    assertThrows(UnsupportedOperationException.class, () -> first.pages().clear());
    assertEquals(List.of("a", "A", " a "), second.pages().stream().map(p -> p.id()).toList());
    assertEquals("  図 & <ページ>  ", second.pages().get(2).name());
    assertEquals("after", second.pages().get(0).data().sectionName());
    assertTrue(second.pages().get(0).data().nodes().isEmpty());
    assertEquals("", second.pages().get(2).data().sectionName());
    assertTrue(second.pages().get(2).data().nodes().isEmpty());
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings =
  {" \t\n", "bad\u0001", "bad\uD800"
  })
  void rejectsInvalidMetadataBeforeRegistering(String invalid) {
    var builder = Diagrams.document();
    var diagram = Diagrams.diagram("Contents").build();
    assertThrows(IllegalArgumentException.class, () -> builder.page(invalid, "Title", diagram));
    assertThrows(IllegalArgumentException.class, () -> builder.page("page", invalid, diagram));
    assertEquals(1, builder.page("page", "Title", diagram).build().pages().size());
  }

  @Test
  void rejectsNullDiagramBeforeRegistering() {
    var builder = Diagrams.document();
    assertThrows(IllegalArgumentException.class, () -> builder.page("page", "Title", null));
    var diagram = Diagrams.diagram("Contents").build();
    assertEquals(1, builder.page("page", "Title", diagram).build().pages().size());
  }

  @Test
  void rejectsEmptyDocument() {
    assertThrows(IllegalArgumentException.class, () -> Diagrams.document().build());
  }

  @Test
  void rejectsCyclicGraphsWithThePageIdAndOriginalCause() {
    var data = new MutableDiagram();
    data.nodes.add(new DefaultGroup("cycle", "Cycle", data, GroupStyle.defaults()));
    var builder = Diagrams.document().page("cyclic-page", "Title", data);

    var error = assertThrows(IllegalArgumentException.class, builder::build);
    assertTrue(error.getMessage().contains("cyclic-page"));
    var cause = assertInstanceOf(IllegalArgumentException.class, error.getCause());
    assertTrue(cause.getMessage().contains("Cyclic diagram ownership"));

    data.nodes.clear();
    assertTrue(builder.build().pages().get(0).data().nodes().isEmpty());
  }

  @Test
  void resolvesEdgeEndpointsOnlyInsideTheCurrentPage() {
    var first = Diagrams.diagram("First").node("only-here", "First").build();
    var second = new MutableDiagram();
    second.nodes.add(new DefaultNode("local", "Second"));
    second.edges.add(new DefaultEdge("local", "only-here", "Connection"));
    var third = new MutableDiagram();
    var builder = Diagrams.document().page("first", "Title", first).page("second", "Title", second)
        .page("third", "Title", third);

    var error = assertThrows(IllegalArgumentException.class, builder::build);
    assertTrue(error.getMessage().contains("second"));
    var cause = assertInstanceOf(IllegalArgumentException.class, error.getCause());
    assertTrue(cause.getMessage().contains("only-here"));
    assertEquals(0, third.sectionReads);

    second.nodes.add(new DefaultNode("only-here", "Now local"));
    assertEquals(3, builder.build().pages().size());
  }

  @Test
  void preservesNestedGraphSizingAndLayoutInputsWithoutPreparingThem() {
    var layout = new NodeLayout(LayerConstraint.FIRST);
    var style = NodeStyle.builder().bold(true).build();
    var reserve = new EdgeLabelSize(40, 20);
    var data = Diagrams.diagram("Graph")
        .group("group", "Group", nested -> nested.node("inside", "Nested", style, 80, 40, layout))
        .node("outside", "Long label that should stay verbatim")
        .edge("inside", "outside", "Existing reservation", EdgeStyle.defaults(), reserve)
        .edge("outside", "group", "Plain connection").build();
    var captured = Diagrams.document().page("graph", "Title", data).build().pages().get(0).data();

    var group = assertInstanceOf(DiagramGroup.class, captured.nodes().get(0));
    var inside = group.diagram().nodes().get(0);
    assertEquals("Group", group.diagram().sectionName());
    assertEquals(style, inside.style());
    assertEquals(layout, assertInstanceOf(LayoutDiagramNode.class, inside).layout());
    assertEquals(new NodeSize(80, 40), assertInstanceOf(SizedDiagramNode.class, inside).size());
    var outside = captured.nodes().get(1);
    assertFalse(outside instanceof SizedDiagramNode);
    assertEquals("Long label that should stay verbatim", outside.label());
    assertEquals(List.of("Existing reservation", "Plain connection"),
        captured.edges().stream().map(DiagramEdge::label).toList());
    assertEquals(reserve,
        assertInstanceOf(SizedDiagramEdge.class, captured.edges().get(0)).labelSize());
    assertFalse(captured.edges().get(1) instanceof SizedDiagramEdge);
  }

  private static final class MutableDiagram implements DiagramData {
    private String section = "initial";
    private int sectionReads;
    private final List<DiagramNode> nodes = new ArrayList<>();
    private final List<DiagramEdge> edges = new ArrayList<>();

    @Override
    public String sectionName() {
      sectionReads++;
      return section;
    }

    @Override
    public List<DiagramNode> nodes() {
      return nodes;
    }

    @Override
    public List<DiagramEdge> edges() {
      return edges;
    }
  }
}
