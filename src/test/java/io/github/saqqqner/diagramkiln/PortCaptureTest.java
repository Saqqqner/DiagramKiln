package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.config.Port;
import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.DefaultEdge;
import io.github.saqqqner.diagramkiln.dto.DefaultGroup;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LabeledLayoutResult;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedEdgeLabel;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.dto.RoutedEdge;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramIndex;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.layout.LayoutEngine;
import io.github.saqqqner.diagramkiln.layout.PortResolver;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.EdgeStyleOverrides;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyleOverrides;
import io.github.saqqqner.diagramkiln.style.Themes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PortCaptureTest {
  @Test
  void mutableNestedPorts() {
    var portReads = new AtomicInteger();
    var sourceReads = new AtomicInteger();
    var targetReads = new AtomicInteger();
    var first = new MutableLeaf(Side.RIGHT, portReads);
    var second = new MutableLeaf(Side.TOP, portReads);
    var firstLink = new MutableLink(Anchor.on(Side.LEFT), sourceReads, targetReads);
    var secondLink = new MutableLink(Anchor.at(0.25, 1), sourceReads, targetReads);
    var document = Diagrams.document().page("first", "Repeated title", nested(first, firstLink))
        .page("second", "Repeated title", nested(second, secondLink)).build();

    first.declarations.clear();
    second.declarations.add(Port.on("grpc", Side.LEFT));
    firstLink.source = Anchor.named("missing");
    secondLink.target = Anchor.auto();

    var engine = new RecordingLayout();
    var sizing = AutoSizeOptions.builder()
        .nodes(target -> target.padding(0).minWidth(1).minHeight(1))
        .edgeLabels(target -> target.padding(0).minWidth(1).minHeight(1))
        .measurer((text, style) -> new TextMetrics(10 * text.length(), 12)).build();
    var exporter = DrawioExporter.builder().layout(engine).autoSize(sizing);
    exporter.theme(Themes.MODERN).build().documentToXml(document);
    exporter.theme(Themes.DARK).build().documentToXml(document);

    assertEquals(2, portReads.get());
    assertEquals(2, sourceReads.get());
    assertEquals(2, targetReads.get());
    var captured = new DiagramIndex(document.pages().get(0).data()).node("api");
    assertEquals("grpc", assertInstanceOf(NodeWithPorts.class, captured).ports().get(0).name());
    assertInstanceOf(NodeWithOverrides.class, captured);
    var capturedLink = new DiagramIndex(document.pages().get(0).data()).edges().get(2);
    assertInstanceOf(EdgeWithOverrides.class, capturedLink);
    assertEquals(new EdgeLabelSize(80, 20),
        assertInstanceOf(SizedDiagramEdge.class, capturedLink).labelSize());

    assertEquals(4, engine.inputs.size());
    for (int page = 0; page < engine.inputs.size(); page++) {
      var index = new DiagramIndex(engine.inputs.get(page));
      var leaf = index.node("api");
      var ports = assertInstanceOf(NodeWithPorts.class, leaf).ports();
      assertEquals(
          List.of(Port.on("grpc", page % 2 == 0 ? Side.RIGHT : Side.TOP), Port.at("GRPC", 0, 0.1)),
          ports);
      assertThrows(UnsupportedOperationException.class,
          () -> ports.add(Port.on("extra", Side.TOP)));
      assertEquals("API help", assertInstanceOf(NodeWithPresentation.class, leaf).presentation()
          .tooltip().orElseThrow());
      assertEquals(NodeLayout.defaults(), assertInstanceOf(LayoutDiagramNode.class, leaf).layout());
      assertEquals(new NodeSize(30, 12), assertInstanceOf(SizedDiagramNode.class, leaf).size());
      assertFalse(leaf instanceof NodeWithOverrides);
      assertFalse(leaf.style().rounded());
      assertEquals(page < 2 ? "#EFF6FF" : "#1E293B", leaf.style().fillColor());
      assertFalse(index.node("db") instanceof NodeWithPorts);

      var measured = assertInstanceOf(EdgeWithPorts.class, index.edges().get(0));
      assertEquals("db", measured.sourceId());
      assertEquals("api", measured.targetId());
      assertEquals(Anchor.auto(), measured.sourceAnchor());
      assertEquals(Anchor.named("GRPC"), measured.targetAnchor());
      assertEquals(new EdgeLabelSize(60, 12),
          assertInstanceOf(SizedDiagramEdge.class, measured).labelSize());
      var fromGroup = assertInstanceOf(EdgeWithPorts.class, index.edges().get(1));
      assertEquals("west", fromGroup.sourceId());
      assertEquals(Anchor.auto(), fromGroup.sourceAnchor());
      assertEquals(Anchor.on(Side.BOTTOM), fromGroup.targetAnchor());
      assertFalse(fromGroup instanceof SizedDiagramEdge);
      assertFalse(index.edges().get(3) instanceof EdgeWithPorts);

      var forward = assertInstanceOf(EdgeWithPorts.class, index.edges().get(2));
      assertEquals("api", forward.sourceId());
      assertEquals("db", forward.targetId());
      assertEquals("Forward", forward.label());
      assertEquals(Anchor.named("grpc"), forward.sourceAnchor());
      assertEquals(page % 2 == 0 ? Anchor.on(Side.LEFT) : Anchor.at(0.25, 1),
          forward.targetAnchor());
      assertEquals(new EdgeLabelSize(80, 20),
          assertInstanceOf(SizedDiagramEdge.class, forward).labelSize());
      assertFalse(forward instanceof EdgeWithOverrides);
      assertTrue(forward.style().dashed());
    }
  }

  @Test
  void rejectsMalformedDeclarationsAtCapture() {
    var grpc = Port.on("grpc", Side.RIGHT);
    assertInvalid(diagram(new PortLeaf("api", null)), "node api", "ports", "null");
    assertInvalid(diagram(new PortLeaf("api", Collections.singletonList(null))), "node api", "port",
        "null");
    assertInvalid(diagram(new PortLeaf("api", List.of(grpc, grpc))), "node api", "grpc");
    assertInvalid(diagram(new PortGroup("west", diagram(), List.of(grpc))), "group west", "ports");
  }

  @Test
  void rejectsNullSelectorsWithTraversalContext() {
    var api = new PortLeaf("api", List.of());
    var first = new DefaultEdge("api", "api", "", EdgeStyle.defaults());
    var child = page(List.of(api), new Link("api", "api", "", null, Anchor.auto()));
    var sourceMissing = page(List.of(new DefaultGroup("west", child)), first);
    var targetMissing = page(List.of(api), first, new Link("api", "api", "", Anchor.auto(), null));
    assertInvalid(sourceMissing, "edge 1", "source", "api", "null");
    assertInvalid(targetMissing, "edge 1", "target", "api", "null");
  }

  @Test
  void validatesAllEndpointIdsBeforeResolvingPortNames() {
    var api = new PortLeaf("api", List.of());
    var data = page(List.of(api), new Link("api", "api", "", Anchor.named("bad"), Anchor.auto()),
        new Link("api", "missing", "", Anchor.auto(), Anchor.named("input")));
    assertInvalid(data, "edge 1", "target", "missing", "input");
  }

  @Test
  void reportsMissingPinnedSourceWithDocumentPageAndTraversalIndex() {
    var api = new PortLeaf("api", List.of());
    var existing = new DefaultEdge("api", "api", "", EdgeStyle.defaults());
    var child = page(List.of(api),
        new Link("missing", "api", "", Anchor.named("output"), Anchor.auto()));
    var invalid = page(List.of(new DefaultGroup("west", child)), existing);
    var builder = Diagrams.document().page("first", "First", diagram(api)).page("second", "Second",
        invalid);
    var error = assertThrows(IllegalArgumentException.class, builder::build);
    assertMessage(error, "Page 'second'", "edge 1", "source", "missing", "output");
  }

  @Test
  void preservesMissingAutomaticEndpointMessages() {
    var api = new PortLeaf("api", List.of());
    var missingSource = page(List.of(api),
        new DefaultEdge("missing", "api", "", EdgeStyle.defaults()));
    var missingTarget = page(List.of(api),
        new Link("api", "missing", "", Anchor.on(Side.RIGHT), Anchor.auto()));
    assertEquals("Unknown source node: missing",
        assertThrows(IllegalArgumentException.class, () -> DiagramValidator.snapshot(missingSource))
            .getMessage());
    assertEquals("Unknown target node: missing",
        assertThrows(IllegalArgumentException.class, () -> DiagramValidator.snapshot(missingTarget))
            .getMessage());
  }

  @Test
  void retainsExplicitEmptyDeclarationsAndAutomaticSelectors() {
    var auto = new Link("api", "api", "", Anchor.auto(), Anchor.auto());
    var data = page(List.of(new PortLeaf("api", List.of())), auto);
    var snapshot = DiagramValidator.snapshot(DiagramValidator.snapshot(data));
    var api = assertInstanceOf(NodeWithPorts.class, snapshot.nodes().get(0));
    assertEquals(List.of(), api.ports());
    assertFalse(api instanceof NodeWithPresentation);
    assertFalse(api instanceof SizedDiagramNode);
    assertFalse(api instanceof LayoutDiagramNode);
    assertFalse(api instanceof NodeWithOverrides);
    var edge = assertInstanceOf(EdgeWithPorts.class, snapshot.edges().get(0));
    assertEquals(Anchor.auto(), edge.sourceAnchor());
    assertEquals(Anchor.auto(), edge.targetAnchor());
    assertFalse(edge instanceof SizedDiagramEdge);
    assertFalse(edge instanceof EdgeWithOverrides);
  }

  @Test
  void rejectsExplicitGroupEndpoints() {
    var api = new PortLeaf("api", List.of());
    var west = new DefaultGroup("west", diagram(api));
    assertInvalid(
        page(List.of(west), new Link("west", "api", "", Anchor.named("grpc"), Anchor.auto())),
        "edge 0", "source", "west", "group", "grpc");
    assertInvalid(
        page(List.of(west), new Link("api", "west", "", Anchor.auto(), Anchor.on(Side.TOP))),
        "edge 0", "target", "west", "group");
  }

  @Test
  void resolvesNamesOnlyOnTheIncidentLeafAndPage() {
    var api = new PortLeaf("api", List.of(Port.on("grpc", Side.RIGHT)));
    var db = new PortLeaf("db", List.of(Port.on("GRPC", Side.LEFT)));
    var first = page(List.of(api, db),
        new Link("api", "db", "", Anchor.named("grpc"), Anchor.auto()));
    var second = page(List.of(new PortLeaf("api", List.of()), db),
        new Link("db", "api", "", Anchor.auto(), Anchor.named("grpc")));
    assertInvalid(
        page(List.of(api, db), new Link("api", "db", "", Anchor.auto(), Anchor.named("grpc"))),
        "edge 0", "target", "db", "grpc");
    var builder = Diagrams.document().page("first", "First", first).page("second", "Second",
        second);
    var error = assertThrows(IllegalArgumentException.class, builder::build);
    assertMessage(error, "Page 'second'", "edge 0", "target", "api", "grpc");
  }

  private DefaultDiagram nested(MutableLeaf api, MutableLink forward) {
    var west = new DefaultGroup("west", page(List.of(api), forward));
    var east = new DefaultGroup("east",
        page(List.of(new DefaultNode("db", "", NodeStyle.defaults())),
            new DefaultEdge("db", "west", "", EdgeStyle.defaults())));
    return page(List.of(west, east),
        new Link("db", "api", "Return", Anchor.auto(), Anchor.named("GRPC")),
        new Link("west", "db", "", Anchor.auto(), Anchor.on(Side.BOTTOM)));
  }

  private DefaultDiagram diagram(DiagramNode... nodes) {
    return page(List.of(nodes));
  }

  private DefaultDiagram page(List<DiagramNode> nodes, DiagramEdge... edges) {
    return new DefaultDiagram("Page", nodes, List.of(edges));
  }

  private void assertInvalid(DiagramData data, String... fragments) {
    var error = assertThrows(IllegalArgumentException.class, () -> DiagramValidator.snapshot(data));
    assertMessage(error, fragments);
  }

  private void assertMessage(IllegalArgumentException error, String... fragments) {
    for (String fragment : fragments)
      assertTrue(error.getMessage().contains(fragment), error::getMessage);
  }

  private record PortLeaf(String id, List<Port> ports) implements NodeWithPorts {
    @Override
    public String label() {
      return id;
    }
  }

  private record PortGroup(String id, DiagramData diagram,
      List<Port> ports) implements DiagramGroup, NodeWithPorts {
  }

  private record Link(String sourceId, String targetId, String label, Anchor sourceAnchor,
      Anchor targetAnchor) implements EdgeWithPorts {
  }

  private static final class MutableLeaf
      implements
        NodeWithPorts,
        NodeWithOverrides,
        NodeWithPresentation,
        LayoutDiagramNode {
    private final List<Port> declarations;
    private final AtomicInteger reads;

    MutableLeaf(Side side, AtomicInteger reads) {
      declarations = new ArrayList<>(List.of(Port.on("grpc", side), Port.at("GRPC", 0, 0.1)));
      this.reads = reads;
    }

    @Override
    public List<Port> ports() {
      reads.incrementAndGet();
      return declarations;
    }

    @Override
    public String id() {
      return "api";
    }

    @Override
    public String label() {
      return "API";
    }

    @Override
    public NodeLayout layout() {
      return NodeLayout.defaults();
    }

    @Override
    public NodeStyleOverrides nodeOverrides() {
      return NodeStyle.builder().rounded(false).buildOverrides();
    }

    @Override
    public NodePresentation presentation() {
      return NodePresentation.builder().tooltip("API help").build();
    }
  }

  private static final class MutableLink
      implements
        EdgeWithPorts,
        EdgeWithOverrides,
        SizedDiagramEdge {
    private final AtomicInteger sourceReads;
    private final AtomicInteger targetReads;
    private Anchor source = Anchor.named("grpc");
    private Anchor target;

    MutableLink(Anchor target, AtomicInteger sourceReads, AtomicInteger targetReads) {
      this.target = target;
      this.sourceReads = sourceReads;
      this.targetReads = targetReads;
    }

    @Override
    public Anchor sourceAnchor() {
      sourceReads.incrementAndGet();
      return source;
    }

    @Override
    public Anchor targetAnchor() {
      targetReads.incrementAndGet();
      return target;
    }

    @Override
    public String sourceId() {
      return "api";
    }

    @Override
    public String targetId() {
      return "db";
    }

    @Override
    public String label() {
      return "Forward";
    }

    @Override
    public EdgeStyleOverrides edgeOverrides() {
      return EdgeStyle.builder().dashed(true).buildOverrides();
    }

    @Override
    public EdgeLabelSize labelSize() {
      return new EdgeLabelSize(80, 20);
    }
  }

  private static final class RecordingLayout implements LayoutEngine {
    private final List<DiagramData> inputs = new ArrayList<>();

    @Override
    public LayoutResult layout(DiagramData input, LayoutOptions options) {
      throw new AssertionError("Expected label-aware layout for automatic edge sizing");
    }

    @Override
    public LabeledLayoutResult layoutWithEdgeLabels(DiagramData input, LayoutOptions options,
        EdgeLabelSize fallback) {
      inputs.add(input);
      var index = new DiagramIndex(input);
      var apiSize = ((SizedDiagramNode) index.node("api")).size();
      var positions = Map.of("west", new PositionedNode("west", 10, 10, 400, 250), "east",
          new PositionedNode("east", 510, 10, 400, 250), "api",
          new PositionedNode("api", 50, 60, apiSize.width(), apiSize.height()), "db",
          new PositionedNode("db", 550, 60, options.nodeWidth(), options.nodeHeight()));
      var routes = new ArrayList<RoutedEdge>();
      var labels = new ArrayList<PositionedEdgeLabel>();
      for (var edge : index.edges()) {
        int edgeIndex = routes.size();
        var source = edge instanceof EdgeWithPorts anchored
            ? anchored.sourceAnchor()
            : Anchor.auto();
        var target = edge instanceof EdgeWithPorts anchored
            ? anchored.targetAnchor()
            : Anchor.auto();
        var start = endpoint(positions.get(edge.sourceId()), index.node(edge.sourceId()), source);
        var end = endpoint(positions.get(edge.targetId()), index.node(edge.targetId()), target);
        routes.add(new RoutedEdge(edgeIndex, List.of(start, end)));
        if (!edge.label().isEmpty()) {
          var size = ((SizedDiagramEdge) edge).labelSize();
          labels.add(new PositionedEdgeLabel(edgeIndex, 440, 60 + 30 * edgeIndex, size.width(),
              size.height()));
        }
      }
      return new LabeledLayoutResult(new LayoutResult(List.copyOf(positions.values()), routes),
          labels);
    }

    private Point endpoint(PositionedNode bounds, DiagramNode node, Anchor anchor) {
      return anchor.kind() == Anchor.Kind.AUTO
          ? new Point(bounds.x() + bounds.width(), bounds.y() + bounds.height() / 2)
          : PortResolver.resolve(bounds, node, anchor);
    }
  }
}
