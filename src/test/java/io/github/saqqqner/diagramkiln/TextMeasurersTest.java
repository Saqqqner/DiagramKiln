package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TextMeasurersTest {
  private static final TextStyle PLAIN = new TextStyle(12, false);

  @Test
  void metrics() {
    TextStyle plain = PLAIN;
    TextStyle bold = new TextStyle(12, true);
    TextMeasurer m = TextMeasurers.approximate();

    assertTrue(m.measure("WW", plain).width() > m.measure("ii", plain).width());
    assertTrue(m.measure("Я", bold).width() > m.measure("Я", plain).width());
    assertEquals(0, m.measure("", plain).width());
    assertTrue(TextMeasurers.awt().measure("", plain).lineHeight() > 0);
    assertThrows(IllegalArgumentException.class, () -> new TextMetrics(Double.NaN, 1));
  }

  @Test
  void approximateUsesGraphemeAdvances() {
    TextMeasurer measurer = TextMeasurers.approximate();

    assertEquals(7.2, measurer.measure("Я", PLAIN).width(), 1e-10);
    assertEquals(3.96, measurer.measure(" ", PLAIN).width(), 1e-10);
    assertEquals(3.6, measurer.measure("i", PLAIN).width(), 1e-10);
    assertEquals(10.8, measurer.measure("W", PLAIN).width(), 1e-10);
    assertEquals(12, measurer.measure("漢", PLAIN).width());
    assertEquals(12, measurer.measure("👩‍👩‍👧‍👦", PLAIN).width());
    assertEquals(12, measurer.measure("🇫🇷", PLAIN).width());
    assertEquals(12, measurer.measure("1️⃣", PLAIN).width());
    assertEquals(measurer.measure("e", PLAIN), measurer.measure("e\u0301", PLAIN));
    assertEquals(0, measurer.measure("\u0301\u200D", PLAIN).width());
    assertEquals(15, measurer.measure("", PLAIN).lineHeight());
    assertEquals(7.2 * 1.08, measurer.measure("Я", new TextStyle(12, true)).width(), 1e-10);
  }

  @Test
  void awtIncludesTrailingSpacesAtFractionalSizes() {
    TextMeasurer measurer = TextMeasurers.awt();
    TextStyle fractional = new TextStyle(12.5, false);

    assertTrue(
        measurer.measure("a ", fractional).width() > measurer.measure("a", fractional).width());
    assertTrue(measurer.measure(" ", fractional).width() > 0);
    assertTrue(measurer.measure("a", fractional).width() > measurer.measure("a", PLAIN).width());
    assertEquals(0, measurer.measure("", fractional).width());
  }

  @Test
  void builtInsRejectMultilineInput() {
    for (TextMeasurer measurer : new TextMeasurer[]
    {TextMeasurers.approximate(), TextMeasurers.awt()
    }) {
      for (String line : new String[]
      {"a\nb", "a\rb", "a\r\nb"
      }) {
        assertThrows(IllegalArgumentException.class, () -> measurer.measure(line, PLAIN));
      }
    }
  }

  @Test
  void recordsRejectInvalidDimensions() {
    for (double invalid : new double[]
    {0, -1, Double.NaN, Double.POSITIVE_INFINITY
    }) {
      assertThrows(IllegalArgumentException.class, () -> new TextStyle(invalid, false));
      assertThrows(IllegalArgumentException.class, () -> new TextMetrics(0, invalid));
    }
    assertThrows(IllegalArgumentException.class, () -> new TextMetrics(-1, 1));
    assertThrows(IllegalArgumentException.class,
        () -> new TextMetrics(Double.POSITIVE_INFINITY, 1));
  }
}
