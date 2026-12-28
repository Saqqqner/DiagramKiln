import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.NodeWithOverrides;
import io.github.saqqqner.diagramkiln.SizedDiagramNode;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.style.DiagramTheme;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyle;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyleOverrides;
import io.github.saqqqner.diagramkiln.style.Themes;
import java.io.StringReader;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

class ThemeConsumerTest {
  @Test
  void exportsDslAndApplicationDtoWithCustomTheme() throws Exception {
    var square = NodeStyle.builder().rounded(false).buildOverrides();
    var api = new Service("api", "API", square, new NodeSize(160, 60));
    var overview = new DefaultDiagram("Internal overview", List.of(api), List.of());
    var decision = NodeStyle.builder().shape(NodeShape.DIAMOND).bold(true).buildOverrides();
    var header = GroupStyle.builder().headerHeight(46).buildOverrides();
    var retry = EdgeStyle.builder().dashed(true).buildOverrides();
    var orders = Diagrams.diagram("Orders")
        .groupWithOverrides("payments", "Payments", header, group -> group.node("api", "Pay"))
        .nodeWithOverrides("check", "Paid?", decision)
        .edgeWithOverrides("check", "api", "Retry", retry).build();
    var document = Diagrams.document().page("overview", "Overview", overview)
        .page("orders", "Orders", orders).build();
    var theme = DiagramTheme.builder()
        .node(NodeStyle.builder().fontSize(16).buildOverrides().applyTo(Themes.MODERN.node()))
        .group(Themes.MODERN.group()).edge(Themes.MODERN.edge()).build();
    var result = DrawioExporter.builder().autoSize().theme(theme).build().exportDocument(document);

    var parsed = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(result.xml())));
    var pages = parsed.getElementsByTagName("diagram");
    assertEquals(2, pages.getLength());
    var overviewPage = (Element) pages.item(0);
    var ordersPage = (Element) pages.item(1);
    var service = cell(overviewPage, "API");
    assertStyle(service, "rounded=0;", "fontSize=16.0;", "fillColor=#EFF6FF;");
    var geometry = (Element) service.getElementsByTagName("mxGeometry").item(0);
    assertEquals("160.0", geometry.getAttribute("width"));
    assertEquals("60.0", geometry.getAttribute("height"));
    assertStyle(cell(ordersPage, "Pay"), "rounded=1;", "fillColor=#EFF6FF;");
    assertStyle(cell(ordersPage, "Paid?"), "shape=rhombus;", "fontStyle=1;");
    assertStyle(cell(ordersPage, "Payments"), "startSize=46.0;", "fillColor=#DBEAFE;");
    assertStyle(cell(ordersPage, "Retry"), "dashed=1;", "strokeColor=#2563EB;");
    assertTrue(result.drawioFragment().startsWith("#R"));
  }

  @Test
  void keepsLegacyNullStyleCallsUnambiguous() {
    var empty = Diagrams.diagram("Empty").build();
    var node = Diagrams.diagram("Node").node("a", "A", null);
    var edge = Diagrams.diagram("Edge").node("a", "A").edge("a", "a", "", null);
    var group = Diagrams.diagram("Group").group("g", empty, null);
    var callback = Diagrams.diagram("Callback").group("g", "G", null, g -> {
    });
    for (var builder : List.of(node, edge, group, callback)) {
      assertThrows(IllegalArgumentException.class, builder::build);
    }
  }

  private static Element cell(Element page, String label) {
    var cells = page.getElementsByTagName("mxCell");
    for (int i = 0; i < cells.getLength(); i++) {
      var cell = (Element) cells.item(i);
      if (label.equals(cell.getAttribute("value")))
        return cell;
    }
    throw new AssertionError("Missing cell with label " + label);
  }

  private static void assertStyle(Element cell, String... properties) {
    var style = cell.getAttribute("style");
    for (String property : properties) {
      assertTrue(style.contains(property), style);
    }
  }

  private record Service(String id, String label, NodeStyleOverrides nodeOverrides,
      NodeSize size) implements NodeWithOverrides, SizedDiagramNode {
  }
}
