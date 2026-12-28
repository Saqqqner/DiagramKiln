package io.github.saqqqner.diagramkiln;

import java.util.Objects;

/** Factories for built-in thread-safe line measurers. */
public final class TextMeasurers {
  private TextMeasurers() {
  }

  /**
   * Returns a deterministic measurer independent of installed fonts. Each extended grapheme is
   * estimated at 0.33 em for space, 0.30 em for narrow characters, 0.60 em for ordinary characters,
   * 0.90 em for wide characters or 1 em for CJK and emoji. Combining marks and joiners add no
   * separate advance. Bold multiplies width by 1.08 and line height is 1.25 em.
   *
   * @return the approximate measurer
   */
  public static TextMeasurer approximate() {
    return ApproximateMeasurer.INSTANCE;
  }

  /**
   * Returns a measurer using fractional sizes and the logical SansSerif font from Java AWT. It
   * supports headless use and results can vary with platform fonts. Measurement throws
   * {@link IllegalArgumentException} if the font size converts to zero or infinity as a
   * {@code float}.
   *
   * @return the AWT measurer
   * @throws IllegalStateException
   *           if Java AWT cannot be linked
   */
  public static TextMeasurer awt() {
    try {
      return AwtMeasurer.INSTANCE;
    }
    catch (LinkageError error) {
      throw new IllegalStateException("AWT text measurement requires a working java.desktop module",
          error);
    }
  }

  static void requireSingleLine(String line, TextStyle style) {
    Objects.requireNonNull(line, "line");
    Objects.requireNonNull(style, "style");
    if (line.indexOf('\r') >= 0 || line.indexOf('\n') >= 0) {
      throw new IllegalArgumentException("Text measurement requires a single line");
    }
  }
}
