import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import java.io.StringReader;
import java.util.HashMap;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

class DocumentConsumerTest {
  @Test
  void opensTwoTabs() throws Exception {
    var overview = Diagrams.diagram("Internal overview").node("api", "API").node("db", "Storage")
        .edge("api", "db", "Reads").build();
    var payments = Diagrams.diagram("Internal payment workflow").node("api", "Payment API")
        .node("bank", "Bank").edge("api", "bank", "Pays").build();
    var document = Diagrams.document().page("overview", "Overview", overview)
        .page("payments", "Payments", payments).build();

    var pair = DrawioExporter.create().exportDocument(document);
    var parsed = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(pair.xml())));
    assertEquals("mxfile", parsed.getDocumentElement().getTagName());
    var pages = parsed.getElementsByTagName("diagram");
    assertEquals(2, pages.getLength());
    assertTab((Element) pages.item(0), "overview", "Overview", "API", "Storage");
    assertTab((Element) pages.item(1), "payments", "Payments", "Payment API", "Bank");
    assertTrue(pair.drawioFragment().startsWith("#R"));
  }

  private static void assertTab(Element page, String id, String title, String source,
      String target) {
    assertEquals(id, page.getAttribute("id"));
    assertEquals(title, page.getAttribute("name"));
    assertEquals(1, page.getElementsByTagName("mxGraphModel").getLength());
    var cells = page.getElementsByTagName("mxCell");
    var valuesById = new HashMap<String, String>();
    for (int i = 0; i < cells.getLength(); i++) {
      var cell = (Element) cells.item(i);
      valuesById.put(cell.getAttribute("id"), cell.getAttribute("value"));
    }

    int edgeCount = 0;
    for (int i = 0; i < cells.getLength(); i++) {
      var cell = (Element) cells.item(i);
      if ("1".equals(cell.getAttribute("edge"))) {
        assertEquals(source, valuesById.get(cell.getAttribute("source")));
        assertEquals(target, valuesById.get(cell.getAttribute("target")));
        edgeCount++;
      }
    }
    assertEquals(1, edgeCount);
  }
}
