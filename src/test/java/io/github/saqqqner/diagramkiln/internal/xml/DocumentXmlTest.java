package io.github.saqqqner.diagramkiln.internal.xml;

import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.dto.LabeledLayoutResult;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedEdgeLabel;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.dto.RoutedEdge;
import java.io.StringReader;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentXmlTest {
  @Test
  void isolatesModels() throws Exception {
    var first = Diagrams.diagram("First section")
        .group("g", "Group", g -> g.node("a", "第一 & <A>").node("b", "B").edge("a", "b", "Local"))
        .node("c", "C").edge("a", "c", "Across").build();
    var firstLayout = new LayoutResult(
        List.of(new PositionedNode("g", 100, 200, 400, 400),
            new PositionedNode("a", 140, 260, 100, 40), new PositionedNode("b", 340, 360, 100, 40),
            new PositionedNode("c", 600, 260, 100, 40)),
        List.of(new RoutedEdge(0, List.of(new Point(240, 280), new Point(600, 280))),
            new RoutedEdge(1, List.of(new Point(240, 280), new Point(290, 280), new Point(290, 380),
                new Point(340, 380)))));
    var labels = List.of(new PositionedEdgeLabel(1, 260, 300, 40, 20),
        new PositionedEdgeLabel(0, 400, 300, 40, 20));
    var second = Diagrams.diagram("Second section").node("b", "Second B").node("a", "Second A")
        .edge("b", "a", "Return").build();
    var secondLayout = new LayoutResult(
        List.of(new PositionedNode("a", 10, 30, 100, 40),
            new PositionedNode("b", 200, 40, 100, 40)),
        List.of(new RoutedEdge(0, List.of(new Point(200, 60), new Point(110, 60)))));

    var writer = DrawioXmlWriter.newDocument();
    writer.appendPage("p&1", "A & B", first, new LabeledLayoutResult(firstLayout, labels));
    writer.appendPage("p2", "支付 \"日誌\" <β>", second, secondLayout);
    String xml = writer.finish();

    assertEquals(1, xml.lines().filter(line -> line.startsWith("<?xml ")).count());
    var file = parse(xml).getDocumentElement();
    assertEquals("mxfile", file.getTagName());
    assertEquals("false", file.getAttribute("compressed"));
    var tabs = file.getElementsByTagName("diagram");
    var roots = file.getElementsByTagName("root");
    assertEquals(2, tabs.getLength());
    assertEquals(2, roots.getLength());
    var firstTab = (Element) tabs.item(0);
    var secondTab = (Element) tabs.item(1);
    assertEquals("p&1", firstTab.getAttribute("id"));
    assertEquals("A & B", firstTab.getAttribute("name"));
    assertEquals("p2", secondTab.getAttribute("id"));
    assertEquals("支付 \"日誌\" <β>", secondTab.getAttribute("name"));

    var firstRoot = child(child(firstTab, "mxGraphModel"), "root");
    assertLayer(firstRoot);
    assertEquals("Group", cell(firstRoot, "node-0").getAttribute("value"));
    assertEquals("第一 & <A>", cell(firstRoot, "node-1").getAttribute("value"));
    assertEquals("node-0", cell(firstRoot, "node-1").getAttribute("parent"));
    var cross = cell(firstRoot, "edge-0");
    assertEdge(cross, "Across", "1", "node-1", "node-3");
    var local = cell(firstRoot, "edge-1");
    assertEdge(local, "Local", "node-0", "node-1", "node-2");
    var localGeometry = child(local, "mxGeometry");
    assertEquals("0", localGeometry.getAttribute("relative"));
    var offset = child(localGeometry, "mxPoint");
    assertEquals("offset", offset.getAttribute("as"));
    assertEquals("-10.0", offset.getAttribute("x"));
    assertEquals("-20.0", offset.getAttribute("y"));
    var bend = child(child(localGeometry, "Array"), "mxPoint");
    assertEquals("190.0", bend.getAttribute("x"));
    assertEquals("80.0", bend.getAttribute("y"));

    var secondRoot = child(child(secondTab, "mxGraphModel"), "root");
    assertLayer(secondRoot);
    assertEquals("Second B", cell(secondRoot, "node-0").getAttribute("value"));
    assertEquals("Second A", cell(secondRoot, "node-1").getAttribute("value"));
    assertEquals("1", cell(secondRoot, "node-1").getAttribute("parent"));
    var returned = cell(secondRoot, "edge-0");
    assertEdge(returned, "Return", "1", "node-0", "node-1");
    var returnedGeometry = child(returned, "mxGeometry");
    assertEquals("1", returnedGeometry.getAttribute("relative"));
    assertEquals(0, returnedGeometry.getElementsByTagName("mxPoint").getLength());
  }

  @Test
  void preservesLegacySinglePageXmlWithEmptySectionName() {
    var data = Diagrams.diagram("").node("a", "入口 & <Start>").build();
    var layout = new LayoutResult(List.of(new PositionedNode("a", 10, 20, 100, 50)), List.of());
    String legacy = """
        <?xml version="1.0" encoding="UTF-8" standalone="no"?>
        <mxfile compressed="false">
            <diagram id="page-1" name="">
                <mxGraphModel>
                    <root>
                        <mxCell id="0"/>
                        <mxCell id="1" parent="0"/>
                        <mxCell id="node-0" parent="1" style="shape=rectangle;rounded=0;arcSize=15.0;\
        absoluteArcSize=0;fillColor=#FFFFFF;whiteSpace=wrap;html=0;strokeColor=#000000;\
        strokeWidth=1.0;dashed=0;fontColor=#000000;fontSize=12.0;fontStyle=0;" \
        value="入口 &amp; &lt;Start&gt;" vertex="1">
                            <mxGeometry as="geometry" height="50.0" width="100.0" x="10.0" y="20.0"/>
                        </mxCell>
                    </root>
                </mxGraphModel>
            </diagram>
        </mxfile>
        """
        .replace("\n", System.lineSeparator());
    assertEquals(legacy, new DrawioXmlWriter().write(data, layout));
    var writer = DrawioXmlWriter.newDocument();
    writer.appendPage("page-1", "", data, layout);
    assertEquals(legacy, writer.finish());
  }

  @Test
  void rejectsMalformedLabeledGeometryDuringAppend() throws Exception {
    var data = Diagrams.diagram("Section").node("a", "A").node("b", "B").edge("a", "b", "Label")
        .build();
    var layout = new LayoutResult(
        List.of(new PositionedNode("a", 0, 0, 100, 40), new PositionedNode("b", 200, 0, 100, 40)),
        List.of(new RoutedEdge(0, List.of(new Point(100, 20), new Point(200, 20)))));
    var invalid = new LabeledLayoutResult(layout,
        List.of(new PositionedEdgeLabel(1, 120, 40, 60, 20)));
    var writer = DrawioXmlWriter.newDocument();
    writer.appendPage("good", "Valid", data, layout);
    var error = assertThrows(IllegalArgumentException.class,
        () -> writer.appendPage("bad", "Invalid", data, invalid));
    assertTrue(error.getMessage().contains("Unknown label edge index: 1"));
    assertEquals(1, parse(writer.finish()).getElementsByTagName("diagram").getLength());
  }

  private void assertLayer(Element root) {
    assertEquals("", cell(root, "0").getAttribute("parent"));
    assertEquals("0", cell(root, "1").getAttribute("parent"));
  }

  private void assertEdge(Element edge, String label, String parent, String source, String target) {
    assertEquals(label, edge.getAttribute("value"));
    assertEquals(parent, edge.getAttribute("parent"));
    assertEquals(source, edge.getAttribute("source"));
    assertEquals(target, edge.getAttribute("target"));
  }

  private Element cell(Element root, String id) {
    var cells = root.getElementsByTagName("mxCell");
    for (int i = 0; i < cells.getLength(); i++) {
      var cell = (Element) cells.item(i);
      if (id.equals(cell.getAttribute("id")))
        return cell;
    }
    throw new AssertionError("Missing cell " + id);
  }

  private Element child(Element parent, String name) {
    return (Element) parent.getElementsByTagName(name).item(0);
  }

  private Document parse(String xml) throws Exception {
    return DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(xml)));
  }
}
