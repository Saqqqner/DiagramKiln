package io.github.saqqqner.diagramkiln.internal.sizing;

import io.github.saqqqner.diagramkiln.TextMeasurer;
import io.github.saqqqner.diagramkiln.TextMetrics;
import io.github.saqqqner.diagramkiln.TextStyle;
import io.github.saqqqner.diagramkiln.config.TextWrapMode;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

final class TextWrapper {
  private static final Pattern HARD_BREAK = Pattern.compile("\\r\\n|[\\r\\n]");
  private static final Pattern GRAPHEME = Pattern.compile("\\X");
  private static final int CACHE_CAPACITY = 512;
  private static final int MAX_CACHED_LENGTH = 1024;

  private final TextMeasurer measurer;
  private final LinkedHashMap<MeasurementKey, TextMetrics> cache = new LinkedHashMap<>();

  TextWrapper(TextMeasurer measurer) {
    this.measurer = Objects.requireNonNull(measurer);
  }

  Lines wrap(String text, TextStyle style, double contentWidth, TextWrapMode mode) {
    StringBuilder output = mode == TextWrapMode.EXPLICIT ? new StringBuilder(text.length()) : null;
    List<TextMetrics> rows = new ArrayList<>();
    var breaks = HARD_BREAK.matcher(text);
    boolean forcedBreak = false;
    int start = 0;
    while (breaks.find()) {
      forcedBreak |= wrapLine(text.substring(start, breaks.start()), style, contentWidth, output,
          rows);
      if (output != null) {
        output.append(text, breaks.start(), breaks.end());
      }
      start = breaks.end();
    }
    forcedBreak |= wrapLine(text.substring(start), style, contentWidth, output, rows);
    return new Lines(output == null ? text : output.toString(), rows, forcedBreak);
  }

  private boolean wrapLine(String line, TextStyle style, double contentWidth, StringBuilder output,
      List<TextMetrics> rows) {
    TextMetrics fullLine = measure(line, style);
    if (line.isEmpty() || fullLine.width() <= contentWidth) {
      rows.add(fullLine);
      if (output != null) {
        output.append(line);
      }
      return false;
    }

    var iterator = BreakIterator.getLineInstance(Locale.ROOT);
    iterator.setText(line);
    List<Integer> ends = new ArrayList<>();
    ends.add(0);
    List<Integer> lineBreaks = new ArrayList<>();
    int boundary = iterator.next();
    var graphemes = GRAPHEME.matcher(line);
    while (graphemes.find()) {
      int end = graphemes.end();
      ends.add(end);
      while (boundary != BreakIterator.DONE && boundary < end) {
        boundary = iterator.next();
      }
      if (boundary == end) {
        lineBreaks.add(ends.size() - 1);
        boundary = iterator.next();
      }
    }

    int start = 0;
    int nextBreak = 0;
    boolean forcedBreak = false;
    while (start < ends.size() - 1) {
      int end = fittingEnd(line, style, contentWidth, ends, start);
      int preferred = start;
      while (nextBreak < lineBreaks.size() && lineBreaks.get(nextBreak) <= end) {
        preferred = lineBreaks.get(nextBreak++);
      }
      int from = ends.get(start);
      int chosen = preferred > start ? preferred : end;
      TextMetrics metrics = start == 0 && chosen == ends.size() - 1
          ? fullLine
          : measure(line.substring(from, ends.get(chosen)), style);
      if (chosen != end && metrics.width() > contentWidth) {
        chosen = end;
        metrics = measure(line.substring(from, ends.get(chosen)), style);
      }
      forcedBreak |= chosen != preferred && chosen < ends.size() - 1;
      rows.add(metrics);
      if (output != null) {
        if (start > 0) {
          output.append('\n');
        }
        output.append(line, from, ends.get(chosen));
      }
      start = chosen;
    }
    return forcedBreak;
  }

  private int fittingEnd(String line, TextStyle style, double contentWidth, List<Integer> ends,
      int start) {
    int last = ends.size() - 1;
    int from = ends.get(start);
    int fitting = start;
    int probe = start + 1;
    // Probe nearby grapheme ends first so oversized runs never require measuring their full suffix.
    while ((start != 0 || probe < last)
        && measure(line.substring(from, ends.get(probe)), style).width() <= contentWidth) {
      fitting = probe;
      if (fitting == last) {
        return last;
      }
      probe = fitting + Math.min(fitting - start, last - fitting);
    }
    while (probe - fitting > 1) {
      int middle = fitting + (probe - fitting) / 2;
      if (measure(line.substring(from, ends.get(middle)), style).width() <= contentWidth) {
        fitting = middle;
      }
      else {
        probe = middle;
      }
    }
    return Math.max(start + 1, fitting);
  }

  private TextMetrics measure(String line, TextStyle style) {
    if (line.length() > MAX_CACHED_LENGTH) {
      return measureUncached(line, style);
    }
    var key = new MeasurementKey(style, line);
    TextMetrics metrics = cache.get(key);
    if (metrics == null) {
      metrics = measureUncached(line, style);
      if (cache.size() == CACHE_CAPACITY) {
        cache.remove(cache.keySet().iterator().next());
      }
      cache.put(key, metrics);
    }
    return metrics;
  }

  private TextMetrics measureUncached(String line, TextStyle style) {
    TextMetrics metrics = measurer.measure(line, style);
    if (metrics == null) {
      throw new IllegalArgumentException("Text measurer returned null metrics");
    }
    return metrics;
  }

  private record MeasurementKey(TextStyle style, String line) {
  }
}
