package io.github.saqqqner.diagramkiln;

/**
 * Measures one logical line of plain text for automatic sizing. Implementations used by an exporter
 * shared across threads must support concurrent calls.
 */
@FunctionalInterface
public interface TextMeasurer {
  /**
   * Measures a line, including leading and trailing spaces.
   *
   * <p>
   * When a whole line exceeds the available width, the search for optimal wrap points assumes that
   * width does not decrease as graphemes are appended to a candidate row.
   *
   * @param line
   *          non-null text without CR or LF, possibly empty
   * @param style
   *          non-null font settings
   * @return non-null metrics in pixels, with zero width for an empty line
   */
  TextMetrics measure(String line, TextStyle style);
}
