package io.github.saqqqner.diagramkiln.config;

import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;

import java.util.Objects;

/**
 * An immutable named attachment point declared on a leaf. A port can be used by multiple
 * connections.
 */
public final class Port {
  private final String name;
  private final Anchor anchor;

  private Port(String name, Anchor anchor) {
    this.name = name;
    this.anchor = anchor;
  }

  /**
   * Declares a port on a physical side. Among the {@code k} side-only declarations on that side,
   * the port at one-based declaration position {@code i} is placed at fraction {@code i / (k + 1)}.
   * Slots run from top to bottom or left to right and include unused side-only declarations.
   *
   * @param name
   *          the exact, case-sensitive name, unique within the leaf
   * @param side
   *          the physical side
   * @return the port declaration
   * @throws IllegalArgumentException
   *           if the side is null, or the name is null, blank or contains a character forbidden in
   *           XML 1.0
   */
  public static Port on(String name, Side side) {
    return new Port(DiagramValidator.id(name, "port name"), Anchor.on(side));
  }

  /**
   * Declares a port at an exact normalized point on the final leaf bounding-box boundary. See
   * {@link Anchor#at(double, double)} for the coordinate convention and outline projection.
   *
   * @param name
   *          the exact, case-sensitive name, unique within the leaf
   * @param x
   *          horizontal fraction from the left, in [0, 1]
   * @param y
   *          vertical fraction from the top, in [0, 1]
   * @return the port declaration
   * @throws IllegalArgumentException
   *           if the name is null, blank or contains a character forbidden in XML 1.0, or the
   *           coordinates do not specify a point on the normalized bounding-box boundary
   */
  public static Port at(String name, double x, double y) {
    return new Port(DiagramValidator.id(name, "port name"), Anchor.at(x, y));
  }

  /**
   * {@return the exact port name}
   */
  public String name() {
    return name;
  }

  /**
   * {@return the side or point selection describing the placement of this port}
   */
  public Anchor anchor() {
    return anchor;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Port port && name.equals(port.name) && anchor.equals(port.anchor);
  }

  @Override
  public int hashCode() {
    return Objects.hash(name, anchor);
  }

  @Override
  public String toString() {
    return "Port[name=" + name + ", anchor=" + anchor + "]";
  }
}
