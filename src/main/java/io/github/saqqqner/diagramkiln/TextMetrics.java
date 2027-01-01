package io.github.saqqqner.diagramkiln;

/**
 * Measurements of one logical line.
 *
 * @param width
 *          finite, nonnegative horizontal advance in pixels, including spaces
 * @param lineHeight
 *          finite, positive height in pixels, even for an empty line
 */
public record TextMetrics(double width, double lineHeight) {
  /**
   * Creates validated line metrics.
   *
   * @param width
   *          horizontal advance in pixels
   * @param lineHeight
   *          line height in pixels
   * @throws IllegalArgumentException
   *           if the width or height is outside its permitted range
   */
  public TextMetrics {
    if (!Double.isFinite(width) || width < 0) {
      throw new IllegalArgumentException("Text width must be finite and nonnegative");
    }
    if (!Double.isFinite(lineHeight) || lineHeight <= 0) {
      throw new IllegalArgumentException("Line height must be finite and positive");
    }
  }
}
