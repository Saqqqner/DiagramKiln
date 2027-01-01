package io.github.saqqqner.diagramkiln.style;

import java.util.EnumSet;
import java.util.Set;

/**
 * Immutable selection of edge style properties. Explicit values take precedence over the
 * corresponding properties of a base style, even when they equal the library defaults.
 */
public final class EdgeStyleOverrides {
  enum Field {
    STROKE_COLOR, STROKE_WIDTH, DASHED, FONT_COLOR, FONT_SIZE, BOLD, START_ARROW, END_ARROW,
    // These rendering options do not change the layout engine's route.
    JUMP_STYLE, JUMP_SIZE, END_SIZE, ROUNDED, ARC_SIZE
  }

  private final EdgeStyle values;
  private final Set<Field> selectedFields;

  EdgeStyleOverrides(EdgeStyle values, EnumSet<Field> selectedFields) {
    this.values = values;
    this.selectedFields = Set.copyOf(selectedFields);
  }

  /**
   * Selects every property of a complete edge style.
   *
   * @param style
   *          complete edge style to use
   * @return overrides for every edge style property
   * @throws IllegalArgumentException
   *           if the style is null
   */
  public static EdgeStyleOverrides all(EdgeStyle style) {
    if (style == null)
      throw new IllegalArgumentException("edge style must not be null");
    return new EdgeStyleOverrides(style, EnumSet.allOf(Field.class));
  }

  /**
   * Applies the selected properties to a base edge style.
   *
   * @param base
   *          complete edge style to inherit from
   * @return the complete edge style with the selected properties applied
   * @throws IllegalArgumentException
   *           if the base style is null
   */
  public EdgeStyle applyTo(EdgeStyle base) {
    if (base == null)
      throw new IllegalArgumentException("base style must not be null");
    if (selectedFields.isEmpty())
      return base;
    return new EdgeStyle(
        selectedFields.contains(Field.STROKE_COLOR) ? values.strokeColor() : base.strokeColor(),
        selectedFields.contains(Field.STROKE_WIDTH) ? values.strokeWidth() : base.strokeWidth(),
        selectedFields.contains(Field.DASHED) ? values.dashed() : base.dashed(),
        selectedFields.contains(Field.FONT_COLOR) ? values.fontColor() : base.fontColor(),
        selectedFields.contains(Field.FONT_SIZE) ? values.fontSize() : base.fontSize(),
        selectedFields.contains(Field.BOLD) ? values.bold() : base.bold(),
        selectedFields.contains(Field.START_ARROW) ? values.startArrow() : base.startArrow(),
        selectedFields.contains(Field.END_ARROW) ? values.endArrow() : base.endArrow(),
        selectedFields.contains(Field.JUMP_STYLE) ? values.jumpStyle() : base.jumpStyle(),
        selectedFields.contains(Field.JUMP_SIZE) ? values.jumpSize() : base.jumpSize(),
        selectedFields.contains(Field.END_SIZE) ? values.endSize() : base.endSize(),
        selectedFields.contains(Field.ROUNDED) ? values.rounded() : base.rounded(),
        selectedFields.contains(Field.ARC_SIZE) ? values.arcSize() : base.arcSize());
  }

  @Override
  public boolean equals(Object object) {
    return object instanceof EdgeStyleOverrides other && values.equals(other.values)
        && selectedFields.equals(other.selectedFields);
  }

  @Override
  public int hashCode() {
    return 31 * values.hashCode() + selectedFields.hashCode();
  }
}
