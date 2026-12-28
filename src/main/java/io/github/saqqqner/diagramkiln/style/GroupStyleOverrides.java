package io.github.saqqqner.diagramkiln.style;

import java.util.EnumSet;
import java.util.Set;

/**
 * Immutable selection of group style properties. Explicit values take precedence over the
 * corresponding properties of a base style, even when they equal the library defaults.
 */
public final class GroupStyleOverrides {
  enum Field {
    FILL_COLOR, STROKE_COLOR, STROKE_WIDTH, DASHED, FONT_COLOR, FONT_SIZE, BOLD, HEADER_HEIGHT
  }

  private final GroupStyle values;
  private final Set<Field> selectedFields;

  GroupStyleOverrides(GroupStyle values, EnumSet<Field> selectedFields) {
    this.values = values;
    this.selectedFields = Set.copyOf(selectedFields);
  }

  /**
   * Selects every property of a complete group style.
   *
   * @param style
   *          complete group style to use
   * @return overrides for every group style property
   * @throws IllegalArgumentException
   *           if the style is null
   */
  public static GroupStyleOverrides all(GroupStyle style) {
    if (style == null)
      throw new IllegalArgumentException("group style must not be null");
    return new GroupStyleOverrides(style, EnumSet.allOf(Field.class));
  }

  /**
   * Applies the selected properties to a base group style.
   *
   * @param base
   *          complete group style to inherit from
   * @return the complete group style with the selected properties applied
   * @throws IllegalArgumentException
   *           if the base style is null
   */
  public GroupStyle applyTo(GroupStyle base) {
    if (base == null)
      throw new IllegalArgumentException("base style must not be null");
    if (selectedFields.isEmpty())
      return base;
    return new GroupStyle(
        selectedFields.contains(Field.FILL_COLOR) ? values.fillColor() : base.fillColor(),
        selectedFields.contains(Field.STROKE_COLOR) ? values.strokeColor() : base.strokeColor(),
        selectedFields.contains(Field.STROKE_WIDTH) ? values.strokeWidth() : base.strokeWidth(),
        selectedFields.contains(Field.DASHED) ? values.dashed() : base.dashed(),
        selectedFields.contains(Field.FONT_COLOR) ? values.fontColor() : base.fontColor(),
        selectedFields.contains(Field.FONT_SIZE) ? values.fontSize() : base.fontSize(),
        selectedFields.contains(Field.BOLD) ? values.bold() : base.bold(),
        selectedFields.contains(Field.HEADER_HEIGHT) ? values.headerHeight() : base.headerHeight());
  }

  @Override
  public boolean equals(Object object) {
    return object instanceof GroupStyleOverrides other && values.equals(other.values)
        && selectedFields.equals(other.selectedFields);
  }

  @Override
  public int hashCode() {
    return 31 * values.hashCode() + selectedFields.hashCode();
  }
}
