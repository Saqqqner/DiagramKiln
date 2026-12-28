package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LabeledLayoutResult;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.layout.ElkLayout;
import io.github.saqqqner.diagramkiln.layout.LayoutEngine;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

class DocumentExportTest {
  private final DiagramData overview = Diagrams.diagram("Internal overview").node("api", "API")
      .node("db", "Storage").edge("api", "db", "Reads").build();
  private final DiagramData payments = Diagrams.diagram("Internal payment workflow")
      .node("api", "Payment API").node("bank", "Bank").edge("api", "bank", "Pays").build();
  private final DrawioDocument document = Diagrams.document().page("overview", "Overview", overview)
      .page("payments", "Payments", payments).build();

  @Test
  void independentTabs() throws Exception {
    var engine = new CountingEngine();
    var exporter = DrawioExporter.builder().layout(engine).build();
    var tabs = tabs(exporter.documentToXml(document));
    var ids = attributes(tabs, "id");
    assertEquals(List.of("overview", "payments"), ids);
    assertEquals(List.of("Overview", "Payments"), attributes(tabs, "name"));
    assertEquals(2, engine.calls);
    assertEquals(0, engine.labelCalls);
    assertLocalEdge(tabs.get(0), "API", "Storage", "Reads");
    assertLocalEdge(tabs.get(1), "Payment API", "Bank", "Pays");

    var reversed = Diagrams.document().page("payments", "支払い & <Payments>", payments)
        .page("overview", "New overview", overview).build();
    var reordered = tabs(exporter.documentToXml(reversed));
    var reorderedIds = attributes(reordered, "id");
    assertEquals(List.of("payments", "overview"), reorderedIds);
    assertEquals(List.of("支払い & <Payments>", "New overview"), attributes(reordered, "name"));
    assertEquals(4, engine.calls);
    assertThrows(IllegalArgumentException.class, () -> exporter.documentToXml(null));
  }

  @Test
  void legacyXmlAndEmptySectionName() throws Exception {
    var nodes = new ArrayList<DiagramNode>();
    nodes.add(new DefaultNode("api", "API"));
    var dto = new ApplicationDiagram("Section", nodes, List.of());
    var single = Diagrams.document().page("page-1", dto.sectionName(), dto).build();
    var exporter = DrawioExporter.builder().layout((diagram, options) -> new LayoutResult(
        List.of(new PositionedNode("api", 10, 20, 100, 50)), List.of())).build();

    String legacy = exporter.toXml(dto);
    nodes.clear();
    assertEquals(legacy, exporter.documentToXml(single));
    assertEquals(legacy, exporter.documentToXml(single));

    var unnamed = new ApplicationDiagram("", List.of(new DefaultNode("api", "API")), List.of());
    var tab = tabs(exporter.toXml(unnamed)).get(0);
    assertEquals("page-1", tab.getAttribute("id"));
    assertEquals("", tab.getAttribute("name"));
  }

  @Test
  void stopsOnInvalidSecondPageGeometry() {
    var withThird = Diagrams.document().page("overview", "Overview", overview)
        .page("failed", "Payments", payments).page("third", "Later", overview).build();
    var seen = new ArrayList<String>();
    var delegate = new ElkLayout();
    var exporter = DrawioExporter.builder().layout((diagram, options) -> {
      seen.add(diagram.sectionName());
      return seen.size() == 2 ? null : delegate.layout(diagram, options);
    }).build();

    var error = assertPageError(exporter, withThird, "failed", "Layout engine returned null");
    assertEquals("Layout engine returned null", error.getCause().getMessage());
    assertEquals(List.of("Internal overview", "Internal payment workflow"), seen);
  }

  @Test
  void addsContextToLabeledWriterValidation() {
    CountingEngine engine = new CountingEngine() {
      @Override
      public LabeledLayoutResult layoutWithEdgeLabels(DiagramData diagram, LayoutOptions options,
          EdgeLabelSize fallback) {
        return null;
      }
    };
    var exporter = DrawioExporter.builder().layout(engine).autoSize().build();
    assertPageError(exporter, document, "overview", "Layout engine returned null labeled result");
    assertEquals(0, engine.calls);
  }

  @Test
  void addsContextToPreparationAndMeasuredGeometryErrors() {
    var sentinel = new IllegalArgumentException("measurement failed");
    var sizing = AutoSizeOptions.builder().nodes(target -> target.padding(0))
        .measurer((text, style) -> {
          throw sentinel;
        }).build();
    var engine = new CountingEngine();
    var exporter = DrawioExporter.builder().layout(engine).autoSize(sizing).build();
    var failure = assertPageError(exporter, document, "overview", "Cannot size node api");
    assertSame(sentinel, failure.getCause().getCause());
    assertEquals(0, engine.calls);

    var wrongSize = DrawioExporter.builder()
        .layout((diagram,
            options) -> new LayoutResult(List.of(new PositionedNode("api", 0, 0, 1, 1)), List.of()))
        .autoSize(AutoSizeOptions.builder().nodes(target -> target.padding(0)).build()).build();
    var single = Diagrams.document()
        .page("measured", "Measured", Diagrams.diagram("Single").node("api", "API").build())
        .build();
    assertPageError(wrongSize, single, "measured", "Invalid dimensions for measured node api");
  }

  @Test
  void preservesEngineExceptionsAcrossBothLayoutOperations() {
    var ordinary = new IllegalArgumentException("ordinary layout failed");
    var labeled = new IllegalArgumentException("labeled layout failed");
    var engine = new CountingEngine() {
      @Override
      public LayoutResult layout(DiagramData diagram, LayoutOptions options) {
        throw ordinary;
      }

      @Override
      public LabeledLayoutResult layoutWithEdgeLabels(DiagramData diagram, LayoutOptions options,
          EdgeLabelSize fallback) {
        throw labeled;
      }
    };
    var builder = DrawioExporter.builder().layout(engine);
    var plain = builder.build();
    assertSame(ordinary,
        assertThrows(IllegalArgumentException.class, () -> plain.documentToXml(document)));
    var labelAware = builder.edgeLabels(new EdgeLabelSize(90, 28)).build();
    assertSame(labeled,
        assertThrows(IllegalArgumentException.class, () -> labelAware.documentToXml(document)));

    var unsupported = builder.layout((diagram, options) -> {
      throw new AssertionError("ordinary layout must not run when label placement is enabled");
    }).build();
    assertThrows(UnsupportedOperationException.class, () -> unsupported.documentToXml(document));
  }

  @Test
  void autoSizesNestedPagesWithLocalRoutesAndLabels() throws Exception {
    var nested = Diagrams.diagram("Internal nested graph")
        .group("outer", "Orders",
            group -> group.group("inner", "Processing",
                inner -> inner.node("api", "入 & <API>", 180, 70)))
        .group("storage", "Storage", group -> group.node("db", "Measured database node"))
        .edge("api", "db", "Cross-group link", EdgeStyle.defaults(), new EdgeLabelSize(94, 29))
        .build();
    var mixed = Diagrams.document().page("nested", "Nested", nested)
        .page("payments", "Payments", payments).build();
    var engine = new CountingEngine();
    var exporter = DrawioExporter.builder().layout(engine).autoSize().build();

    var tabs = tabs(exporter.documentToXml(mixed));
    assertEquals(0, engine.calls);
    assertEquals(2, engine.labelCalls);
    var first = tabs.get(0);
    assertEquals("node-0", cell(first, "node-1").getAttribute("parent"));
    var api = cell(first, "node-2");
    assertEquals("node-1", api.getAttribute("parent"));
    assertEquals("入 & <API>", api.getAttribute("value"));
    assertEquals("180.0", geometry(api).getAttribute("width"));
    assertEquals("70.0", geometry(api).getAttribute("height"));
    assertEquals("node-3", cell(first, "node-4").getAttribute("parent"));
    var cross = cell(first, "edge-0");
    assertEquals("1", cross.getAttribute("parent"));
    assertEquals("node-2", cross.getAttribute("source"));
    assertEquals("node-4", cross.getAttribute("target"));
    assertTrue(cross.getAttribute("style").contains("exitX="));
    assertTrue(cross.getAttribute("style").contains("entryX="));
    assertEquals("94.0", geometry(cross).getAttribute("width"));
    assertEquals("29.0", geometry(cross).getAttribute("height"));
    assertLabelGeometry(cross);

    var second = tabs.get(1);
    assertLocalEdge(second, "Payment API", "Bank", "Pays");
    assertLabelGeometry(cell(second, "edge-0"));
  }

  private IllegalArgumentException assertPageError(DrawioExporter exporter, DrawioDocument input,
      String id, String diagnostic) {
    var error = assertThrows(IllegalArgumentException.class, () -> exporter.documentToXml(input));
    assertTrue(error.getMessage().contains("Page '" + id + "'"), error.getMessage());
    var cause = assertInstanceOf(IllegalArgumentException.class, error.getCause());
    assertTrue(cause.getMessage().contains(diagnostic), cause.getMessage());
    return error;
  }

  private void assertLabelGeometry(Element edge) {
    var geometry = geometry(edge);
    assertEquals("0", geometry.getAttribute("relative"));
    var offset = (Element) geometry.getElementsByTagName("mxPoint").item(0);
    assertEquals("offset", offset.getAttribute("as"));
  }

  private void assertLocalEdge(Element tab, String source, String target, String label) {
    assertEquals("0", cell(tab, "1").getAttribute("parent"));
    assertEquals(source, cell(tab, "node-0").getAttribute("value"));
    assertEquals(target, cell(tab, "node-1").getAttribute("value"));
    var edge = cell(tab, "edge-0");
    assertEquals("node-0", edge.getAttribute("source"));
    assertEquals("node-1", edge.getAttribute("target"));
    assertEquals(label, edge.getAttribute("value"));
  }

  private Element cell(Element tab, String id) {
    var cells = tab.getElementsByTagName("mxCell");
    for (int i = 0; i < cells.getLength(); i++) {
      var cell = (Element) cells.item(i);
      if (id.equals(cell.getAttribute("id"))) {
        return cell;
      }
    }
    throw new AssertionError("Missing cell " + id);
  }

  private Element geometry(Element cell) {
    return (Element) cell.getElementsByTagName("mxGeometry").item(0);
  }

  private List<Element> tabs(String xml) throws Exception {
    var parsed = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(xml)));
    var diagrams = parsed.getElementsByTagName("diagram");
    var tabs = new ArrayList<Element>();
    for (int i = 0; i < diagrams.getLength(); i++) {
      tabs.add((Element) diagrams.item(i));
    }
    return tabs;
  }

  private List<String> attributes(List<Element> tabs, String name) {
    return tabs.stream().map(tab -> tab.getAttribute(name)).toList();
  }

  private record ApplicationDiagram(String sectionName, List<DiagramNode> nodes,
      List<DiagramEdge> edges) implements DiagramData {
  }

  private static class CountingEngine implements LayoutEngine {
    private final ElkLayout delegate = new ElkLayout();
    private int calls;
    private int labelCalls;

    @Override
    public LayoutResult layout(DiagramData diagram, LayoutOptions options) {
      calls++;
      return delegate.layout(diagram, options);
    }

    @Override
    public LabeledLayoutResult layoutWithEdgeLabels(DiagramData diagram, LayoutOptions options,
        EdgeLabelSize fallback) {
      labelCalls++;
      return delegate.layoutWithEdgeLabels(diagram, options, fallback);
    }
  }
}
