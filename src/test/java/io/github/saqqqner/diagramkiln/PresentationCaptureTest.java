package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.LayerConstraint;
import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramIndex;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.layout.ElkLayout;
import io.github.saqqqner.diagramkiln.style.Icons;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyleOverrides;
import io.github.saqqqner.diagramkiln.style.Themes;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PresentationCaptureTest {
  @Test
  void nestedDtoReads() {
    var service = new MutableService();
    CountingGroup overriddenLabelGroup = new CountingGroup("inner",
        diagram("Hidden section", service)) {
      @Override
      public String label() {
        return "Explicit heading";
      }
    };
    var defaultLabelGroup = new CountingGroup("outer",
        diagram("Inherited heading", overriddenLabelGroup));
    var data = diagram("Shared diagram", defaultLabelGroup);
    var document = Diagrams.document().page("first", "Shared tab", data)
        .page("second", "Shared tab", data).build();

    service.label = "Changed";
    service.presentation = NodePresentation.builder().link("https://example.com/changed").build();
    service.size = new NodeSize(90, 30);
    service.layout = NodeLayout.defaults();
    service.selected = NodeStyle.builder().rounded(true).buildOverrides();
    overriddenLabelGroup.children = diagram("Empty");
    defaultLabelGroup.children = diagram("Also empty");

    var original = new DiagramIndex(document.pages().get(0).data()).node("api");
    assertFalse(assertInstanceOf(NodeWithOverrides.class, original).style().rounded());

    var recorded = new ArrayList<DiagramData>();
    var elk = new ElkLayout();
    var builder = DrawioExporter.builder().layout((input, options) -> {
      recorded.add(input);
      return elk.layout(input, options);
    }).autoSize(AutoSizeOptions.builder().nodes(target -> {
    }).measurer((text, style) -> {
      throw new AssertionError("Fixed leaf was measured");
    }).build());
    builder.theme(Themes.MODERN).build().documentToXml(document);
    builder.theme(Themes.DARK).build().documentToXml(document);

    assertEquals(2, service.presentationReads);
    assertEquals(2, service.idReads);
    assertEquals(2, service.labelReads);
    assertEquals(2, service.overrideReads);
    assertEquals(2, service.sizeReads);
    assertEquals(2, service.layoutReads);
    assertEquals(4, defaultLabelGroup.diagramReads);
    assertEquals(2, overriddenLabelGroup.diagramReads);

    assertEquals(4, recorded.size());
    for (var input : recorded) {
      var index = new DiagramIndex(DiagramValidator.snapshot(input));
      assertEquals("Inherited heading", index.node("outer").label());
      assertEquals("Explicit heading", index.node("inner").label());
      var leaf = index.node("api");
      assertEquals("API", leaf.label());
      var features = assertInstanceOf(NodeWithPresentation.class, leaf).presentation();
      assertEquals(Optional.of("https://example.com/api?view=full#reference"), features.link());
      assertEquals(Optional.of("Service α\n<b>API</b> & \"quotes\""), features.tooltip());
      assertEquals(Optional.of(Icons.SERVER), features.icon());
      assertEquals(new NodeSize(160, 60), assertInstanceOf(SizedDiagramNode.class, leaf).size());
      assertEquals(new NodeLayout(LayerConstraint.FIRST),
          assertInstanceOf(LayoutDiagramNode.class, leaf).layout());
      assertFalse(leaf instanceof NodeWithOverrides);
      assertFalse(leaf.style().rounded());
    }
    assertEquals(List.of("#EFF6FF", "#EFF6FF", "#1E293B", "#1E293B"), recorded.stream()
        .map(page -> new DiagramIndex(page).node("api").style().fillColor()).toList());
  }

  @Test
  void measuredLeavesRetainPresentationAfterLayoutRecapture() {
    var features = NodePresentation.builder().tooltip("Text only").build();
    var leaf = new ConfiguredLeaf("measured", "ABCDEFGH", features, NodeLayout.defaults());
    var legacy = new DefaultNode("legacy", "", NodeStyle.defaults());
    var group = new CountingGroup("group", diagram("Header", leaf, legacy));
    var elk = new ElkLayout();
    var sizing = AutoSizeOptions.builder()
        .nodes(target -> target.padding(0).minWidth(10).minHeight(1).maxWidth(40))
        .groupHeaders(target -> {
        }).measurer((text, style) -> new TextMetrics(10 * text.length(), 12)).build();
    DrawioExporter.builder().autoSize(sizing).layout((input, options) -> {
      var snapshot = DiagramValidator.snapshot(input);
      var index = new DiagramIndex(snapshot);
      assertInstanceOf(GroupHeaderLayout.class, index.node("group"));
      var measured = index.node("measured");
      assertEquals("ABCD\nEFGH", measured.label());
      assertEquals(Optional.of("Text only"),
          assertInstanceOf(NodeWithPresentation.class, measured).presentation().tooltip());
      assertEquals(new NodeSize(40, 24), assertInstanceOf(SizedDiagramNode.class, measured).size());
      assertEquals(NodeLayout.defaults(),
          assertInstanceOf(LayoutDiagramNode.class, measured).layout());
      assertFalse(measured instanceof NodeWithOverrides);
      assertEquals(legacy, index.node("legacy"));
      return elk.layout(snapshot, options);
    }).build().toXml(diagram("Page", group));
  }

  @Test
  void rejectsNullLeafPresentation() {
    var error = assertThrows(IllegalArgumentException.class,
        () -> DiagramValidator.snapshot(diagram("Page", new PresentedLeaf("leaf", "Leaf", null))));
    assertTrue(error.getMessage().contains("node leaf"), error::getMessage);
    assertTrue(error.getMessage().contains("presentation"), error::getMessage);
  }

  @Test
  void rejectsPresentationOnGroups() {
    var group = new PresentedGroup("group", diagram("Child"), NodePresentation.builder().build());
    var error = assertThrows(IllegalArgumentException.class,
        () -> DiagramValidator.snapshot(diagram("Page", group)));
    assertTrue(error.getMessage().contains("group group"), error::getMessage);
    assertTrue(error.getMessage().contains("presentation"), error::getMessage);
  }

  private static DefaultDiagram diagram(String name, DiagramNode... nodes) {
    return new DefaultDiagram(name, List.of(nodes), List.of());
  }

  private record PresentedLeaf(String id, String label,
      NodePresentation presentation) implements NodeWithPresentation {
  }

  private record ConfiguredLeaf(String id, String label, NodePresentation presentation,
      NodeLayout layout) implements NodeWithPresentation, LayoutDiagramNode {
  }

  private record PresentedGroup(String id, DiagramData diagram,
      NodePresentation presentation) implements DiagramGroup, NodeWithPresentation {
  }

  private static class CountingGroup implements DiagramGroup {
    private final String id;
    private DiagramData children;
    private int diagramReads;

    CountingGroup(String id, DiagramData children) {
      this.id = id;
      this.children = children;
    }

    @Override
    public String id() {
      return id;
    }

    @Override
    public DiagramData diagram() {
      diagramReads++;
      return children;
    }
  }

  private static final class MutableService
      implements
        NodeWithPresentation,
        NodeWithOverrides,
        SizedDiagramNode,
        LayoutDiagramNode {
    private String label = "API";
    private NodePresentation presentation = NodePresentation.builder()
        .link("https://example.com/api?view=full#reference")
        .tooltip("Service α\n<b>API</b> & \"quotes\"").icon(Icons.SERVER).build();
    private NodeStyleOverrides selected = NodeStyle.builder().rounded(false).buildOverrides();
    private NodeSize size = new NodeSize(160, 60);
    private NodeLayout layout = new NodeLayout(LayerConstraint.FIRST);
    private int idReads;
    private int labelReads;
    private int presentationReads;
    private int overrideReads;
    private int sizeReads;
    private int layoutReads;

    @Override
    public String id() {
      idReads++;
      return "api";
    }

    @Override
    public String label() {
      labelReads++;
      return label;
    }

    @Override
    public NodePresentation presentation() {
      presentationReads++;
      return presentation;
    }

    @Override
    public NodeStyleOverrides nodeOverrides() {
      overrideReads++;
      return selected;
    }

    @Override
    public NodeSize size() {
      sizeReads++;
      return size;
    }

    @Override
    public NodeLayout layout() {
      layoutReads++;
      return layout;
    }

    @Override
    public NodeStyle style() {
      throw new AssertionError("style() called instead of nodeOverrides()");
    }
  }
}
