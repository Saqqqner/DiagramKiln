package io.github.saqqqner.diagramkiln.style;

import java.util.EnumSet;
import java.util.Set;

/**
 * Immutable selection of node style properties. Explicit values take precedence over the
 * corresponding properties of a base style, even when they equal the library defaults.
 */
public final class NodeStyleOverrides {
  enum Field {
    SHAPE, ROUNDED, FILL_COLOR, STROKE_COLOR, STROKE_WIDTH, DASHED, FONT_COLOR, FONT_SIZE, BOLD,
    // The corner size may inherit independently of the rounded flag.
    ARC_SIZE
  }

  private final NodeStyle values;
  private final Set<Field> selectedFields;

  NodeStyleOverrides(NodeStyle values, EnumSet<Field> selectedFields) {
    this.values = values;
    this.selectedFields = Set.copyOf(selectedFields);
  }

  /**
   * Selects every property of a complete node style.
   *
   * @param style
   *          complete node style to use
   * @return overrides for every node style property
   * @throws IllegalArgumentException
   *           if the style is null
   */
  public static NodeStyleOverrides all(NodeStyle style) {
    if (style == null)
      throw new IllegalArgumentException("node style must not be null");
    return new NodeStyleOverrides(style, EnumSet.allOf(Field.class));
  }

  /**
   * Applies the selected properties to a base node style.
   *
   * @param base
   *          complete node style to inherit from
   * @return the complete node style with the selected properties applied
   * @throws IllegalArgumentException
   *           if the base style is null
   */
  public NodeStyle applyTo(NodeStyle base) {
    if (base == null)
      throw new IllegalArgumentException("base style must not be null");
    if (selectedFields.isEmpty())
      return base;
    return new NodeStyle(selectedFields.contains(Field.SHAPE) ? values.shape() : base.shape(),
        selectedFields.contains(Field.ROUNDED) ? values.rounded() : base.rounded(),
        selectedFields.contains(Field.FILL_COLOR) ? values.fillColor() : base.fillColor(),
        selectedFields.contains(Field.STROKE_COLOR) ? values.strokeColor() : base.strokeColor(),
        selectedFields.contains(Field.STROKE_WIDTH) ? values.strokeWidth() : base.strokeWidth(),
        selectedFields.contains(Field.DASHED) ? values.dashed() : base.dashed(),
        selectedFields.contains(Field.FONT_COLOR) ? values.fontColor() : base.fontColor(),
        selectedFields.contains(Field.FONT_SIZE) ? values.fontSize() : base.fontSize(),
        selectedFields.contains(Field.BOLD) ? values.bold() : base.bold(),
        selectedFields.contains(Field.ARC_SIZE) ? values.arcSize() : base.arcSize());
  }

  @Override
  public boolean equals(Object object) {
    return object instanceof NodeStyleOverrides other && values.equals(other.values)
        && selectedFields.equals(other.selectedFields);
  }

  @Override
  public int hashCode() {
    return 31 * values.hashCode() + selectedFields.hashCode();
  }
}
