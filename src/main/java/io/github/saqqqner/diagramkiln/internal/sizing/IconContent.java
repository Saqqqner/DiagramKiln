package io.github.saqqqner.diagramkiln.internal.sizing;

/** Unpadded bounds of a centered icon and its measured label, in logical pixels. */
public record IconContent(double textWidth, double textHeight, boolean hasText) {
  public static final double ICON_SIZE = 20;
  public static final double TEXT_INSET = ICON_SIZE + 6;

  /** {@return the width of the glyph and any label and gap} */
  public double width() {
    return hasText ? TEXT_INSET + textWidth : ICON_SIZE;
  }

  /** {@return the height of the taller of the glyph and the measured label} */
  public double height() {
    return hasText ? Math.max(ICON_SIZE, textHeight) : ICON_SIZE;
  }
}
