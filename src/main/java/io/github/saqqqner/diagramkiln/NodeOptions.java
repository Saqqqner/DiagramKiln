package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.config.Port;
import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.internal.style.LeafFeatures;
import io.github.saqqqner.diagramkiln.internal.style.OverrideSnapshots;
import io.github.saqqqner.diagramkiln.style.Icons;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mutable leaf configuration supplied to a fluent node callback. Selected style properties override
 * the theme. Style values are validated when the callback returns. Later changes to these options
 * have no effect on a registered node.
 */
public final class NodeOptions {
  private final NodeStyle.Builder style = NodeStyle.builder();
  private final NodePresentation.Builder presentation = NodePresentation.builder();
  private final Map<String, Port> ports = new LinkedHashMap<>();
  private NodeSize size;
  private NodeLayout layout;

  NodeOptions() {
  }

  /**
   * Sets visible node shape.
   *
   * @param value
   *          visible node shape
   * @return these options
   */
  public NodeOptions shape(NodeShape value) {
    style.shape(value);
    return this;
  }

  /**
   * Sets whether rectangle corners are rounded.
   *
   * @param value
   *          whether rectangle corners are rounded
   * @return these options
   */
  public NodeOptions rounded(boolean value) {
    style.rounded(value);
    return this;
  }

  /**
   * Sets relative rectangle rounding, effective only for rounded rectangles.
   *
   * @param value
   *          percentage from 0 to 100, capped at half the smaller dimension when rendered
   * @return these options
   */
  public NodeOptions arcSize(double value) {
    style.arcSize(value);
    return this;
  }

  /**
   * Sets fill color (#RRGGBB or none).
   *
   * @param value
   *          fill color (#RRGGBB or none)
   * @return these options
   */
  public NodeOptions fillColor(String value) {
    style.fillColor(value);
    return this;
  }

  /**
   * Sets outline color (#RRGGBB or none).
   *
   * @param value
   *          outline color (#RRGGBB or none)
   * @return these options
   */
  public NodeOptions strokeColor(String value) {
    style.strokeColor(value);
    return this;
  }

  /**
   * Sets outline width in pixels.
   *
   * @param value
   *          outline width in pixels
   * @return these options
   */
  public NodeOptions strokeWidth(double value) {
    style.strokeWidth(value);
    return this;
  }

  /**
   * Sets whether the outline is dashed.
   *
   * @param value
   *          whether the outline is dashed
   * @return these options
   */
  public NodeOptions dashed(boolean value) {
    style.dashed(value);
    return this;
  }

  /**
   * Sets text color (#RRGGBB).
   *
   * @param value
   *          text color (#RRGGBB)
   * @return these options
   */
  public NodeOptions fontColor(String value) {
    style.fontColor(value);
    return this;
  }

  /**
   * Sets text size in pixels.
   *
   * @param value
   *          text size in pixels
   * @return these options
   */
  public NodeOptions fontSize(double value) {
    style.fontSize(value);
    return this;
  }

  /**
   * Sets whether text is bold.
   *
   * @param value
   *          whether text is bold
   * @return these options
   */
  public NodeOptions bold(boolean value) {
    style.bold(value);
    return this;
  }

  /**
   * Sets explicit leaf dimensions. The bundled layout engine preserves this size.
   *
   * @param width
   *          finite positive width in pixels
   * @param height
   *          finite positive height in pixels
   * @return these options
   * @throws IllegalArgumentException
   *           if either dimension is not finite and positive
   */
  public NodeOptions size(double width, double height) {
    size = new NodeSize(width, height);
    return this;
  }

  /**
   * Sets per-node layout metadata.
   *
   * @param value
   *          non-null immutable layout metadata
   * @return these options
   * @throws IllegalArgumentException
   *           if the metadata is null
   */
  public NodeOptions layout(NodeLayout value) {
    if (value == null)
      throw new IllegalArgumentException("node layout must not be null");
    layout = value;
    return this;
  }

  /**
   * Sets an external navigation destination.
   *
   * @param uri
   *          absolute HTTP or HTTPS URI with a host, free of credentials, raw whitespace, control
   *          characters and backslashes
   * @return these options
   * @throws IllegalArgumentException
   *           if the URI is invalid or a page destination has already been selected
   */
  public NodeOptions link(String uri) {
    presentation.link(uri);
    return this;
  }

  /**
   * Sets a document page destination, resolved by exact ID when the document is built.
   *
   * @param id
   *          nonblank XML 1.0 text identifying the target page
   * @return these options
   * @throws IllegalArgumentException
   *           if the ID is invalid or an external destination has already been selected
   */
  public NodeOptions linkToPage(String id) {
    presentation.linkToPage(id);
    return this;
  }

  /**
   * Sets a plain-text tooltip, preserving line breaks and literal markup characters.
   *
   * @param text
   *          nonblank XML 1.0 text
   * @return these options
   * @throws IllegalArgumentException
   *           if the text is null, blank or contains a character forbidden in XML 1.0
   */
  public NodeOptions tooltip(String text) {
    presentation.tooltip(text);
    return this;
  }

  /**
   * Sets the built-in icon.
   *
   * @param value
   *          icon to display
   * @return these options
   * @throws IllegalArgumentException
   *           if the icon is null
   */
  public NodeOptions icon(Icons value) {
    presentation.icon(value);
    return this;
  }

  /**
   * Declares a reusable attachment point on a physical side. Side-only declarations are spaced
   * evenly on that side in declaration order, including unused declarations.
   *
   * @param name
   *          exact, case-sensitive name unique to this node
   * @param side
   *          physical side in page coordinates
   * @return these options
   * @throws IllegalArgumentException
   *           if the side is null or the name is null, blank, forbidden in XML 1.0, or already
   *           declared on this node
   * @see Port#on(String, Side)
   */
  public NodeOptions port(String name, Side side) {
    return declarePort(Port.on(name, side));
  }

  /**
   * Declares a reusable attachment point on the edge of the final node bounding box. The point is
   * projected onto the visible outline.
   *
   * @param name
   *          exact, case-sensitive name unique to this node
   * @param x
   *          horizontal fraction from the left, in [0, 1]
   * @param y
   *          vertical fraction from the top, in [0, 1]
   * @return these options
   * @throws IllegalArgumentException
   *           if the coordinates do not specify a point on the bounding-box boundary or the name is
   *           null, blank, forbidden in XML 1.0, or already declared on this node
   * @see Port#at(String, double, double)
   */
  public NodeOptions port(String name, double x, double y) {
    return declarePort(Port.at(name, x, y));
  }

  private NodeOptions declarePort(Port port) {
    if (ports.putIfAbsent(port.name(), port) != null)
      throw new IllegalArgumentException("duplicate port name: " + port.name());
    return this;
  }

  DiagramNode freeze(String id, String label) {
    var node = OverrideSnapshots.node(id, label, style.buildOverrides(), size, layout);
    var value = presentation.build();
    if (value.link().isPresent() || value.pageId().isPresent() || value.tooltip().isPresent()
        || value.icon().isPresent())
      node = LeafFeatures.attach(node, value);
    return ports.isEmpty() ? node : LeafFeatures.withPorts(node, List.copyOf(ports.values()));
  }
}
