package io.github.saqqqner.diagramkiln;

/**
 * Font settings for measuring one line of text.
 *
 * @param fontSize
 *          finite, positive font size in pixels
 * @param bold
 *          whether the font weight is bold
 */
public record TextStyle(double fontSize, boolean bold) {
  /**
   * Creates validated font settings.
   *
   * @param fontSize
   *          font size in pixels
   * @param bold
   *          whether the font weight is bold
   * @throws IllegalArgumentException
   *           if the size is nonfinite or nonpositive
   */
  public TextStyle {
    if (!Double.isFinite(fontSize) || fontSize <= 0) {
      throw new IllegalArgumentException("Font size must be finite and positive");
    }
  }
}
