package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.internal.style.EdgeFeatures;
import io.github.saqqqner.diagramkiln.internal.style.OverrideSnapshots;
import io.github.saqqqner.diagramkiln.style.Arrow;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.JumpStyle;

/**
 * Mutable connection configuration supplied to a fluent edge callback. Selected style properties
 * override the theme. Style values are validated when the callback returns. Later changes to these
 * options have no effect on a registered connection. Each endpoint defaults to automatic placement
 * and accepts at most one explicit selection, which must refer to a leaf.
 */
public final class EdgeOptions {
  private final EdgeStyle.Builder style = EdgeStyle.builder();
  private String label = "";
  private EdgeLabelSize labelSize;
  private Anchor sourceAnchor = Anchor.auto();
  private Anchor targetAnchor = Anchor.auto();

  EdgeOptions() {
  }

  /**
   * Sets outline color (#RRGGBB or none).
   *
   * @param value
   *          outline color (#RRGGBB or none)
   * @return these options
   */
  public EdgeOptions strokeColor(String value) {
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
  public EdgeOptions strokeWidth(double value) {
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
  public EdgeOptions dashed(boolean value) {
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
  public EdgeOptions fontColor(String value) {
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
  public EdgeOptions fontSize(double value) {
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
  public EdgeOptions bold(boolean value) {
    style.bold(value);
    return this;
  }

  /**
   * Sets source arrowhead.
   *
   * @param value
   *          source arrowhead
   * @return these options
   */
  public EdgeOptions startArrow(Arrow value) {
    style.startArrow(value);
    return this;
  }

  /**
   * Sets target arrowhead.
   *
   * @param value
   *          target arrowhead
   * @return these options
   */
  public EdgeOptions endArrow(Arrow value) {
    style.endArrow(value);
    return this;
  }

  /**
   * Sets how draw.io renders connection crossings. Jumps depend on connection drawing order.
   *
   * @param value
   *          non-null crossing style
   * @return these options
   */
  public EdgeOptions jumpStyle(JumpStyle value) {
    style.jumpStyle(value);
    return this;
  }

  /**
   * Sets the crossing bridge or gap size. draw.io interprets this size as whole pixels.
   *
   * @param value
   *          finite nonnegative size in pixels
   * @return these options
   */
  public EdgeOptions jumpSize(double value) {
    style.jumpSize(value);
    return this;
  }

  /**
   * Sets the target arrowhead size, ignored when endArrow is NONE.
   *
   * @param value
   *          finite nonnegative size in pixels
   * @return these options
   */
  public EdgeOptions endSize(double value) {
    style.endSize(value);
    return this;
  }

  /**
   * Sets whether draw.io rounds joins along the ELK route.
   *
   * @param value
   *          whether bends are rounded
   * @return these options
   */
  public EdgeOptions rounded(boolean value) {
    style.rounded(value);
    return this;
  }

  /**
   * Sets absolute bend rounding, used only when rounded is true.
   *
   * @param value
   *          finite nonnegative arc size in pixels
   * @return these options
   */
  public EdgeOptions arcSize(double value) {
    style.arcSize(value);
    return this;
  }

  /**
   * Sets the plain-text connection label. The default label is empty.
   *
   * @param value
   *          non-null plain-text label
   * @return these options
   * @throws IllegalArgumentException
   *           if the label is null
   */
  public EdgeOptions label(String value) {
    if (value == null)
      throw new IllegalArgumentException("edge label must not be null");
    label = value;
    return this;
  }

  /**
   * Sets reserved dimensions for the label. Placement requires enabling edge labels on the
   * exporter.
   *
   * @param width
   *          finite positive width in pixels
   * @param height
   *          finite positive height in pixels
   * @return these options
   * @throws IllegalArgumentException
   *           if either dimension is not finite and positive
   */
  public EdgeOptions labelSize(double width, double height) {
    labelSize = new EdgeLabelSize(width, height);
    return this;
  }

  /**
   * Selects the midpoint of a physical side of the source leaf.
   *
   * @param side
   *          physical side in page coordinates
   * @return these options
   * @throws IllegalArgumentException
   *           if the side is null or a source selection has already been made
   */
  public EdgeOptions from(Side side) {
    return selectSource(Anchor.on(side));
  }

  /**
   * Selects the midpoint of a physical side of the target leaf.
   *
   * @param side
   *          physical side in page coordinates
   * @return these options
   * @throws IllegalArgumentException
   *           if the side is null or a target selection has already been made
   */
  public EdgeOptions to(Side side) {
    return selectTarget(Anchor.on(side));
  }

  /**
   * Selects a source point on the edge of the final leaf bounding box. The point is projected onto
   * the visible outline.
   *
   * @param x
   *          horizontal fraction from the left, in [0, 1]
   * @param y
   *          vertical fraction from the top, in [0, 1]
   * @return these options
   * @throws IllegalArgumentException
   *           if the coordinates do not specify a point on the bounding-box boundary or a source
   *           selection has already been made
   * @see Anchor#at(double, double)
   */
  public EdgeOptions from(double x, double y) {
    return selectSource(Anchor.at(x, y));
  }

  /**
   * Selects a target point on the edge of the final leaf bounding box. The point is projected onto
   * the visible outline.
   *
   * @param x
   *          horizontal fraction from the left, in [0, 1]
   * @param y
   *          vertical fraction from the top, in [0, 1]
   * @return these options
   * @throws IllegalArgumentException
   *           if the coordinates do not specify a point on the bounding-box boundary or a target
   *           selection has already been made
   * @see Anchor#at(double, double)
   */
  public EdgeOptions to(double x, double y) {
    return selectTarget(Anchor.at(x, y));
  }

  /**
   * Selects a named port on the source leaf. The name is resolved when the diagram is built.
   *
   * @param name
   *          exact, case-sensitive name of a port on the source leaf
   * @return these options
   * @throws IllegalArgumentException
   *           if the name is null, blank or contains a character forbidden in XML 1.0, or a source
   *           selection has already been made
   */
  public EdgeOptions fromPort(String name) {
    return selectSource(Anchor.named(name));
  }

  /**
   * Selects a named port on the target leaf. The name is resolved when the diagram is built.
   *
   * @param name
   *          exact, case-sensitive name of a port on the target leaf
   * @return these options
   * @throws IllegalArgumentException
   *           if the name is null, blank or contains a character forbidden in XML 1.0, or a target
   *           selection has already been made
   */
  public EdgeOptions toPort(String name) {
    return selectTarget(Anchor.named(name));
  }

  private EdgeOptions selectSource(Anchor anchor) {
    if (sourceAnchor.kind() != Anchor.Kind.AUTO)
      throw new IllegalArgumentException("source anchor has already been selected");
    sourceAnchor = anchor;
    return this;
  }

  private EdgeOptions selectTarget(Anchor anchor) {
    if (targetAnchor.kind() != Anchor.Kind.AUTO)
      throw new IllegalArgumentException("target anchor has already been selected");
    targetAnchor = anchor;
    return this;
  }

  DiagramEdge freeze(String source, String target) {
    var edge = OverrideSnapshots.edge(source, target, label, style.buildOverrides(), labelSize);
    return sourceAnchor.kind() == Anchor.Kind.AUTO && targetAnchor.kind() == Anchor.Kind.AUTO
        ? edge
        : EdgeFeatures.attach(edge, sourceAnchor, targetAnchor);
  }
}
