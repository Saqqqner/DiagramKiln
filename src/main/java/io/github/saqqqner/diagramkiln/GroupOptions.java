package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.style.GroupStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyleOverrides;

/**
 * Mutable container configuration supplied to a fluent group callback. Selected style properties
 * override the theme. Style values are validated when the callback returns. Later changes to these
 * options have no effect on a registered group.
 */
public final class GroupOptions {
  private final GroupStyle.Builder style = GroupStyle.builder();

  GroupOptions() {
  }

  /**
   * Sets header fill color (#RRGGBB or none).
   *
   * @param value
   *          header fill color (#RRGGBB or none)
   * @return these options
   */
  public GroupOptions fillColor(String value) {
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
  public GroupOptions strokeColor(String value) {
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
  public GroupOptions strokeWidth(double value) {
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
  public GroupOptions dashed(boolean value) {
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
  public GroupOptions fontColor(String value) {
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
  public GroupOptions fontSize(double value) {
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
  public GroupOptions bold(boolean value) {
    style.bold(value);
    return this;
  }

  /**
   * Sets horizontal header height in pixels; zero hides it.
   *
   * @param value
   *          horizontal header height in pixels; zero hides it
   * @return these options
   */
  public GroupOptions headerHeight(double value) {
    style.headerHeight(value);
    return this;
  }

  GroupStyleOverrides freeze() {
    return style.buildOverrides();
  }
}
