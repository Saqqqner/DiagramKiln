package io.github.saqqqner.diagramkiln.internal.xml;

import io.github.saqqqner.diagramkiln.DiagramData;
import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.NodeWithPresentation;
import io.github.saqqqner.diagramkiln.dto.LabeledLayoutResult;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedEdgeLabel;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.dto.RoutedEdge;
import io.github.saqqqner.diagramkiln.internal.geometry.EdgeLabelGeometry;
import io.github.saqqqner.diagramkiln.internal.sizing.IconContent;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramIndex;
import io.github.saqqqner.diagramkiln.internal.validation.EdgeLabelGeometryValidator;
import io.github.saqqqner.diagramkiln.internal.validation.GeometryValidator;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Internal serializer: callers supply a validated input snapshot and page-coordinate geometry.
 */
public final class DrawioXmlWriter {
  /**
   * Writes a URI-safe #R fragment containing the complete generated mxfile document. The XML is
   * URI-encoded, raw-DEFLATE compressed and Base64 encoded before URI escaping.
   *
   * @param data
   *          validated input snapshot
   * @param layout
   *          page-coordinate geometry, validated before serialization
   * @return a fragment suitable for appending to a draw.io editor URL
   */
  public String writeFragment(DiagramData data, LayoutResult layout) {
    return writeFragment(write(data, layout));
  }

  /**
   * Encodes previously serialized XML without capturing input or running layout again.
   *
   * @param xml
   *          non-null serialized XML
   * @return a URI-safe #R fragment
   */
  public String writeFragment(String xml) {
    if (xml == null)
      throw new IllegalArgumentException("XML must not be null");
    return DrawioCompression.fragment(xml);
  }

  public String write(DiagramData data, LayoutResult layout) {
    var writer = newDocument();
    writer.appendPage("page-1", data.sectionName(), data, layout);
    return writer.finish();
  }

  public String write(DiagramData data, LabeledLayoutResult result) {
    var writer = newDocument();
    writer.appendPage("page-1", data.sectionName(), data, result);
    return writer.finish();
  }

  /**
   * {@return a fresh writer for one draw.io document}
   */
  public static DocumentWriter newDocument() {
    return new DocumentWriter();
  }

  /**
   * Internal, mutable writer for a single export. Each page supplies its own snapshot and layout.
   */
  public static final class DocumentWriter {
    private final Document document;
    private final Element file;

    private DocumentWriter() {
      try {
        document = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
      }
      catch (ParserConfigurationException exception) {
        throw new IllegalStateException("Could not generate draw.io XML", exception);
      }
      file = append(document, "mxfile");
      file.setAttribute("compressed", "false");
    }

    /**
     * Validates the geometry and appends one page.
     *
     * @param id
     *          assigned page ID
     * @param name
     *          tab title
     * @param data
     *          validated input snapshot
     * @param layout
     *          page-coordinate geometry
     * @throws IllegalArgumentException
     *           if the layout geometry is invalid
     */
    public void appendPage(String id, String name, DiagramData data, LayoutResult layout) {
      appendPage(id, name, data, layout, Map.of());
    }

    /**
     * Validates the geometry and appends a page using the supplied measured icon and label bounds.
     */
    public void appendPage(String id, String name, DiagramData data, LayoutResult layout,
        Map<String, IconContent> iconContents) {
      GeometryValidator.validate(data, layout);
      appendValidated(id, name, data, layout, null, iconContents);
    }

    /**
     * Validates the geometry and label placement and appends one page.
     *
     * @param id
     *          assigned page ID
     * @param name
     *          tab title
     * @param data
     *          validated input snapshot
     * @param result
     *          page-coordinate geometry and label bounds
     * @throws IllegalArgumentException
     *           if the layout geometry or label placement is invalid
     */
    public void appendPage(String id, String name, DiagramData data, LabeledLayoutResult result) {
      appendPage(id, name, data, result, Map.of());
    }

    /**
     * Validates the geometry and edge label placement and appends a page using the supplied
     * measured icon and label bounds.
     */
    public void appendPage(String id, String name, DiagramData data, LabeledLayoutResult result,
        Map<String, IconContent> iconContents) {
      EdgeLabelGeometryValidator.validate(data, result);
      var labels = new PositionedEdgeLabel[result.geometry().edges().size()];
      result.labels().forEach(label -> labels[label.edgeIndex()] = label);
      appendValidated(id, name, data, result.geometry(), labels, iconContents);
    }

    /**
     * {@return one UTF-8 XML document containing all appended pages}
     */
    public String finish() {
      try {
        return serialize();
      }
      catch (TransformerException exception) {
        throw new IllegalStateException("Could not generate draw.io XML", exception);
      }
    }

    private void appendValidated(String id, String name, DiagramData data, LayoutResult layout,
        PositionedEdgeLabel[] labels, Map<String, IconContent> iconContents) {
      var index = new DiagramIndex(data);
      var page = document.createElement("diagram");
      page.setAttribute("id", id);
      page.setAttribute("name", name);
      var model = append(page, "mxGraphModel");
      var root = append(model, "root");
      append(root, "mxCell").setAttribute("id", "0");
      var layer = append(root, "mxCell");
      layer.setAttribute("id", "1");
      layer.setAttribute("parent", "0");

      var nodes = new HashMap<String, PositionedNode>();
      layout.nodes().forEach(node -> nodes.put(node.id(), node));
      var xmlIds = new HashMap<String, String>();
      for (int i = 0; i < index.nodes().size(); i++) {
        var input = index.nodes().get(i);
        var node = nodes.get(input.id());
        String cellId = "node-" + i;
        xmlIds.put(input.id(), cellId);
        var cell = vertexCell(root, cellId, input);
        String parentId = index.parentId(input.id());
        var parent = nodes.get(parentId);
        cell.setAttribute("parent", parentId == null ? "1" : xmlIds.get(parentId));
        cell.setAttribute("vertex", "1");
        String style = StyleWriter.node(input);
        if (input instanceof NodeWithPresentation decorated) {
          var presentation = decorated.presentation();
          var icon = presentation.icon();
          if (icon.isPresent()) {
            var measured = Optional.ofNullable(iconContents.get(input.id()));
            var placement = IconWriter.place(input, node, measured);
            if (!input.label().isEmpty()) {
              style += StyleWriter.iconLabel(placement, node.width(), measured.isPresent());
            }
            if (presentation.tooltip().isPresent()) {
              // Draw.io also looks up hints on ancestors when it resolves a child geometrically.
              style += "tooltipCell=1;";
            }
            IconWriter.append(root, "icon-" + i, cellId, icon.orElseThrow(),
                input.style().fontColor(), placement);
          }
        }
        cell.setAttribute("style", style);
        var geometry = append(cell, "mxGeometry");
        geometry.setAttribute("as", "geometry");
        number(geometry, "x", node.x() - (parent == null ? 0 : parent.x()));
        number(geometry, "y", node.y() - (parent == null ? 0 : parent.y()));
        number(geometry, "width", node.width());
        number(geometry, "height", node.height());
      }
      var routes = new RoutedEdge[index.edges().size()];
      layout.edges().forEach(route -> routes[route.edgeIndex()] = route);
      for (int i = 0; i < index.edges().size(); i++) {
        var input = index.edges().get(i);
        var points = routes[i].points();
        var start = points.get(0);
        var end = points.get(points.size() - 1);
        var source = nodes.get(input.sourceId());
        var target = nodes.get(input.targetId());
        var cell = cell(root, "edge-" + i, input.label());
        String parentId = index.edgeParentId(input);
        var parent = nodes.get(parentId);
        cell.setAttribute("parent", parentId == null ? "1" : xmlIds.get(parentId));
        cell.setAttribute("edge", "1");
        cell.setAttribute("source", xmlIds.get(input.sourceId()));
        cell.setAttribute("target", xmlIds.get(input.targetId()));
        cell.setAttribute("style", StyleWriter.edge(input.style()) + anchors("exit", start, source)
            + anchors("entry", end, target));
        var geometry = append(cell, "mxGeometry");
        geometry.setAttribute("as", "geometry");
        geometry.setAttribute("relative", "1");
        if (labels != null && labels[i] != null)
          labelGeometry(geometry, labels[i], points);
        if (points.size() > 2) {
          var array = append(geometry, "Array");
          array.setAttribute("as", "points");
          for (int p = 1; p < points.size() - 1; p++) {
            var point = append(array, "mxPoint");
            number(point, "x", points.get(p).x() - (parent == null ? 0 : parent.x()));
            number(point, "y", points.get(p).y() - (parent == null ? 0 : parent.y()));
          }
        }
      }
      file.appendChild(page);
    }

    private void labelGeometry(Element geometry, PositionedEdgeLabel label, List<Point> points) {
      try {
        // Relative geometry rounds route distances in draw.io, moving fractional label boxes.
        // Absolute edge geometry remains editable and anchors at the endpoint midpoint.
        geometry.setAttribute("relative", "0");
        var midpoint = EdgeLabelGeometry.midpoint(points);
        double centerX = label.x() + label.width() / 2;
        double centerY = label.y() + label.height() / 2;
        double offsetX = centerX - midpoint.x();
        double offsetY = centerY - midpoint.y();
        if (!Double.isFinite(centerX) || !Double.isFinite(centerY) || !Double.isFinite(offsetX)
            || !Double.isFinite(offsetY))
          throw new IllegalArgumentException("Label offset arithmetic is not finite");
        number(geometry, "x", 0);
        number(geometry, "y", 0);
        number(geometry, "width", label.width());
        number(geometry, "height", label.height());
        var offset = append(geometry, "mxPoint");
        offset.setAttribute("as", "offset");
        number(offset, "x", offsetX);
        number(offset, "y", offsetY);
      }
      catch (IllegalArgumentException exception) {
        throw new IllegalArgumentException(
            "Invalid label placement for edge " + label.edgeIndex() + ": " + exception.getMessage(),
            exception);
      }
    }

    private Element vertexCell(Element root, String id, DiagramNode node) {
      if (node instanceof NodeWithPresentation decorated) {
        var presentation = decorated.presentation();
        String link = presentation.pageId().map(page -> "data:page/id," + page)
            .orElseGet(() -> presentation.link().orElse(null));
        String tooltip = presentation.tooltip().orElse(null);
        if (link != null || tooltip != null) {
          var object = append(root, "object");
          object.setAttribute("id", id);
          object.setAttribute("label", node.label());
          if (link != null)
            object.setAttribute("link", link);
          if (tooltip != null)
            object.setAttribute("tooltip", tooltipHtml(tooltip));
          return append(object, "mxCell");
        }
      }
      return cell(root, id, node.label());
    }

    private String tooltipHtml(String text) {
      // The tooltip reader interprets HTML. DOM serialization then escapes the XML attribute.
      return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
          .replace("\"", "&quot;").replace("'", "&#39;").replace("\r\n", "\n").replace('\r', '\n')
          .replace("\n", "<br>");
    }

    private Element cell(Element root, String id, String label) {
      var cell = append(root, "mxCell");
      cell.setAttribute("id", id);
      cell.setAttribute("parent", "1");
      cell.setAttribute("value", label);
      return cell;
    }

    private String anchors(String prefix, Point point, PositionedNode node) {
      double x = Math.max(0, Math.min(1, (point.x() - node.x()) / node.width()));
      double y = Math.max(0, Math.min(1, (point.y() - node.y()) / node.height()));
      return prefix + "X=" + x + ";" + prefix + "Y=" + y + ";";
    }

    private Element append(Node parent, String name) {
      var child = document.createElement(name);
      parent.appendChild(child);
      return child;
    }

    private void number(Element element, String name, double value) {
      element.setAttribute(name, Double.toString(value));
    }

    private String serialize() throws TransformerException {
      var factory = TransformerFactory.newInstance();
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      var transformer = factory.newTransformer();
      transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
      transformer.setOutputProperty(OutputKeys.INDENT, "yes");
      var output = new StringWriter();
      transformer.transform(new DOMSource(document), new StreamResult(output));
      return output.toString();
    }
  }
}
