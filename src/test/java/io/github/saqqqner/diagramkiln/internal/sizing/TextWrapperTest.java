package io.github.saqqqner.diagramkiln.internal.sizing;

import static io.github.saqqqner.diagramkiln.config.TextWrapMode.DRAWIO;
import static io.github.saqqqner.diagramkiln.config.TextWrapMode.EXPLICIT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.TextMetrics;
import io.github.saqqqner.diagramkiln.TextStyle;
import io.github.saqqqner.diagramkiln.config.TextWrapMode;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class TextWrapperTest {
  private static final Pattern GRAPHEME = Pattern.compile("\\X");
  private static final TextStyle PLAIN = new TextStyle(12, false);

  @Test
  void breaks() {
    var wrapper = new TextWrapper((line, style) -> metrics(line));
    var result = wrapper.wrap("ABCD\r\n\n", PLAIN, 20, EXPLICIT);
    assertEquals("AB\nCD\r\n\n", result.value());
    assertEquals(4, result.rows().size());
    assertEquals("\uD83D\uDC69\u200D\uD83D\uDCBB\nA",
        wrapper.wrap("\uD83D\uDC69\u200D\uD83D\uDCBBA", PLAIN, 1, EXPLICIT).value());
    assertEquals("ABCD", wrapper.wrap("ABCD", PLAIN, 20, DRAWIO).value());
  }

  @Test
  void preservesCharactersAndMeasuresTheSameRowsInBothModes() {
    var wrapper = new TextWrapper((line, style) -> metrics(line));
    String input = "Cafe\u0301  https://example.com/long/path   tail\r ";
    var explicit = wrapper.wrap(input, PLAIN, 60, EXPLICIT);
    var drawio = wrapper.wrap(input, PLAIN, 60, DRAWIO);

    assertEquals(input, drawio.value());
    assertEquals(drawio.rows(), explicit.rows());
    assertEquals(input, explicit.value().replace("\n", ""));
    assertTrue(explicit.value().startsWith("Cafe\u0301  \n"));
    assertTrue(explicit.rows().stream().allMatch(row -> row.width() <= 60));
    assertThrows(UnsupportedOperationException.class, () -> explicit.rows().clear());
    assertEquals("Cafe\u0301", wrapper.wrap("Cafe\u0301", PLAIN, 40, EXPLICIT).value());
  }

  @Test
  void keepsOnlyHardBreaksAtInfiniteWidth() {
    var wrapper = new TextWrapper((line, style) -> metrics(line));
    String input = "\rA\r\n\nB\r";
    for (var mode : TextWrapMode.values()) {
      var result = wrapper.wrap(input, PLAIN, Double.POSITIVE_INFINITY, mode);
      assertEquals(input, result.value());
      assertEquals(List.of(metrics(""), metrics("A"), metrics(""), metrics("B"), metrics("")),
          result.rows());
    }
  }

  @Test
  void boundsProbingForALongUnbrokenIdentifier() {
    var calls = new AtomicInteger();
    var measuredCharacters = new AtomicInteger();
    var wrapper = new TextWrapper((line, style) -> {
      calls.incrementAndGet();
      measuredCharacters.addAndGet(line.length());
      return metrics(line);
    });
    String identifier = "a".repeat(10_000);
    var result = wrapper.wrap(identifier, PLAIN, 30, EXPLICIT);

    assertEquals(identifier, result.value().replace("\n", ""));
    assertEquals(3334, result.rows().size());
    assertTrue(calls.get() < 50_000);
    assertTrue(measuredCharacters.get() < 50_000);
  }

  @Test
  void measuresCompleteRowsAndCachesByStyleAndLine() {
    var calls = new AtomicInteger();
    var wrapper = new TextWrapper((line, style) -> {
      calls.incrementAndGet();
      return line.equals("AB") ? new TextMetrics(15, 12) : metrics(line);
    });

    assertEquals("AB\nC", wrapper.wrap("ABC", PLAIN, 15, EXPLICIT).value());
    int afterFirstWrap = calls.get();
    wrapper.wrap("ABC", PLAIN, 15, DRAWIO);
    assertEquals(afterFirstWrap, calls.get());
    wrapper.wrap("AB", new TextStyle(12, true), Double.POSITIVE_INFINITY, EXPLICIT);
    assertEquals(afterFirstWrap + 1, calls.get());
  }

  @Test
  void boundsTheNumberAndLengthOfCachedLines() {
    var calls = new AtomicInteger();
    var wrapper = new TextWrapper((line, style) -> {
      calls.incrementAndGet();
      return metrics(line);
    });
    for (int i = 0; i <= 512; i++) {
      wrapper.wrap(Integer.toString(i), PLAIN, Double.POSITIVE_INFINITY, DRAWIO);
    }
    wrapper.wrap("0", PLAIN, Double.POSITIVE_INFINITY, DRAWIO);
    assertEquals(514, calls.get());

    String cached = "a".repeat(1024);
    String uncached = cached + "a";
    wrapper.wrap(cached, PLAIN, Double.POSITIVE_INFINITY, DRAWIO);
    wrapper.wrap(cached, PLAIN, Double.POSITIVE_INFINITY, DRAWIO);
    wrapper.wrap(uncached, PLAIN, Double.POSITIVE_INFINITY, DRAWIO);
    wrapper.wrap(uncached, PLAIN, Double.POSITIVE_INFINITY, DRAWIO);
    assertEquals(517, calls.get());
  }

  @Test
  void keepsTheWholeLineWhenItsWidthFitsDespiteAWiderPrefix() {
    var wrapper = new TextWrapper(
        (line, style) -> line.equals("AB") ? new TextMetrics(9, 12) : new TextMetrics(12, 12));

    var result = wrapper.wrap("AB", PLAIN, 10, EXPLICIT);
    assertEquals("AB", result.value());
    assertEquals(List.of(new TextMetrics(9, 12)), result.rows());
  }

  @Test
  void verifiesWidthAtThePreferredBreak() {
    var wrapper = new TextWrapper(
        (line, style) -> line.equals("AB ") ? new TextMetrics(50, 12) : metrics(line));
    assertEquals("AB C\nDEF", wrapper.wrap("AB CDEF", PLAIN, 40, EXPLICIT).value());
  }

  @Test
  void rejectsNullMetrics() {
    var wrapper = new TextWrapper((line, style) -> null);
    assertThrows(IllegalArgumentException.class, () -> wrapper.wrap("A", PLAIN, 10, DRAWIO));
  }

  private static TextMetrics metrics(String line) {
    return new TextMetrics(10 * GRAPHEME.matcher(line).results().count(), 12);
  }
}
