package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.style.GroupStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyleOverrides;

/**
 * A group that selects individual style properties. Unselected properties inherit from the
 * exporter's theme. Capture reads the selection once and uses it as the group's appearance input.
 */
public interface GroupWithOverrides extends DiagramGroup {
  /** {@return the immutable selection of group style properties, never null} */
  GroupStyleOverrides groupOverrides();

  /**
   * Returns this group's selected properties applied to the library defaults.
   *
   * @return the complete group appearance for standalone use
   * @throws IllegalArgumentException
   *           if the selection is null
   */
  @Override
  default GroupStyle groupStyle() {
    var overrides = groupOverrides();
    if (overrides == null)
      throw new IllegalArgumentException("group overrides must not be null");
    return overrides.applyTo(GroupStyle.defaults());
  }
}
