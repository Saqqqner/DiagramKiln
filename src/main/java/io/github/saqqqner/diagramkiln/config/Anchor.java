package io.github.saqqqner.diagramkiln.config;

import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Immutable selection for one connection endpoint. Explicit selections apply to leaf nodes.
 */
public final class Anchor {
  /**
   * The selection mode for an endpoint.
   */
  public enum Kind {
    /**
     * The layout engine selects the attachment point.
     */
    AUTO,
    /**
     * The selection specifies a physical side.
     */
    SIDE,
    /**
     * The selection specifies a normalized bounding-box point.
     */
    POINT,
    /**
     * The selection refers to a declaration on the incident leaf by name.
     */
    NAMED
  }

  private static final Anchor AUTOMATIC = new Anchor(Kind.AUTO, null, 0, 0, null);

  private final Kind kind;
  private final Side side;
  private final double x;
  private final double y;
  private final String name;

  private Anchor(Kind kind, Side side, double x, double y, String name) {
    this.kind = kind;
    this.side = side;
    this.x = x;
    this.y = y;
    this.name = name;
  }

  /**
   * {@return a selection that lets the layout engine choose the attachment point}
   */
  public static Anchor auto() {
    return AUTOMATIC;
  }

  /**
   * Selects the midpoint of a physical side for an inline connection endpoint.
   *
   * @param side
   *          the physical side
   * @return the side selection
   * @throws IllegalArgumentException
   *           if the side is null
   */
  public static Anchor on(Side side) {
    if (side == null)
      throw new IllegalArgumentException("side must not be null");
    return new Anchor(Kind.SIDE, side, 0, 0, null);
  }

  /**
   * Selects a point on the edge of the final leaf bounding box. The origin is the top-left corner.
   * At corners the horizontal coordinate selects the left or right side. The selected point is
   * projected onto the visible outline along the normal of its side.
   *
   * @param x
   *          horizontal fraction from the left, in [0, 1]
   * @param y
   *          vertical fraction from the top, in [0, 1]
   * @return the point selection
   * @throws IllegalArgumentException
   *           if a coordinate is nonfinite or outside [0, 1], or neither coordinate is exactly 0 or
   *           1
   */
  public static Anchor at(double x, double y) {
    if (!isFraction(x) || !isFraction(y))
      throw new IllegalArgumentException("anchor coordinates must be finite and in [0, 1]");
    if (x != 0 && x != 1 && y != 0 && y != 1)
      throw new IllegalArgumentException(
          "anchor coordinates must lie on the bounding-box boundary");
    return new Anchor(Kind.POINT, null, x == 0 ? 0 : x, y == 0 ? 0 : y, null);
  }

  private static boolean isFraction(double value) {
    return value >= 0 && value <= 1;
  }

  /**
   * Selects a named port on the incident leaf. Lookup matches the supplied name exactly, including
   * case and whitespace.
   *
   * @param name
   *          the declared port name
   * @return the named selection
   * @throws IllegalArgumentException
   *           if the name is null, blank or contains a character forbidden in XML 1.0
   */
  public static Anchor named(String name) {
    return new Anchor(Kind.NAMED, null, 0, 0, DiagramValidator.id(name, "port name"));
  }

  /**
   * {@return the selection mode}
   */
  public Kind kind() {
    return kind;
  }

  /**
   * {@return the selected physical side if the kind is {@link Kind#SIDE}, or an empty optional}
   */
  public Optional<Side> side() {
    return Optional.ofNullable(side);
  }

  /**
   * {@return the normalized horizontal coordinate if the kind is {@link Kind#POINT}, or an empty
   * optional}
   */
  public OptionalDouble x() {
    return kind == Kind.POINT ? OptionalDouble.of(x) : OptionalDouble.empty();
  }

  /**
   * {@return the normalized vertical coordinate if the kind is {@link Kind#POINT}, or an empty
   * optional}
   */
  public OptionalDouble y() {
    return kind == Kind.POINT ? OptionalDouble.of(y) : OptionalDouble.empty();
  }

  /**
   * {@return the exact port name if the kind is {@link Kind#NAMED}, or an empty optional}
   */
  public Optional<String> name() {
    return Optional.ofNullable(name);
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Anchor anchor && kind == anchor.kind && side == anchor.side
        && x == anchor.x && y == anchor.y && Objects.equals(name, anchor.name);
  }

  @Override
  public int hashCode() {
    return Objects.hash(kind, side, x, y, name);
  }

  @Override
  public String toString() {
    return switch (kind) {
      case AUTO -> "Anchor.auto()";
      case SIDE -> "Anchor.on(" + side + ")";
      case POINT -> "Anchor.at(" + x + ", " + y + ")";
      case NAMED -> "Anchor.named(" + name + ")";
    };
  }
}
