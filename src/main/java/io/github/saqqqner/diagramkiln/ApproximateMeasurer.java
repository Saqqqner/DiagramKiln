package io.github.saqqqner.diagramkiln;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ApproximateMeasurer implements TextMeasurer {
  static final ApproximateMeasurer INSTANCE = new ApproximateMeasurer();

  private static final Pattern GRAPHEME = Pattern.compile("\\X");
  private static final String NARROW = "ilI!.,:;|'`";
  private static final String WIDE = "MWmw@%&";

  private ApproximateMeasurer() {
  }

  @Override
  public TextMetrics measure(String line, TextStyle style) {
    TextMeasurers.requireSingleLine(line, style);

    Matcher graphemes = GRAPHEME.matcher(line);
    double widthEm = 0;
    while (graphemes.find()) {
      widthEm += graphemeAdvance(line, graphemes.start(), graphemes.end());
    }
    double boldMultiplier = style.bold() ? 1.08 : 1;
    return new TextMetrics(widthEm * boldMultiplier * style.fontSize(), 1.25 * style.fontSize());
  }

  private double graphemeAdvance(String line, int start, int end) {
    double advance = 0;
    boolean emojiSelector = false;
    for (int offset = start; offset < end;) {
      int codePoint = line.codePointAt(offset);
      offset += Character.charCount(codePoint);
      emojiSelector |= codePoint == 0xFE0F || codePoint == 0x20E3;
      advance = Math.max(advance, codePointAdvance(codePoint));
    }
    return emojiSelector && advance > 0 ? 1 : advance;
  }

  private double codePointAdvance(int codePoint) {
    return switch (Character.getType(codePoint)) {
      case Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK,
          Character.FORMAT ->
        0;
      default -> baseAdvance(codePoint);
    };
  }

  private double baseAdvance(int codePoint) {
    if (isCjkOrEmoji(codePoint)) {
      return 1;
    }
    if (Character.isSpaceChar(codePoint) || codePoint == '\t') {
      return 0.33;
    }
    if (NARROW.indexOf(codePoint) >= 0) {
      return 0.30;
    }
    if (WIDE.indexOf(codePoint) >= 0) {
      return 0.90;
    }
    return 0.60;
  }

  private boolean isCjkOrEmoji(int codePoint) {
    if ((codePoint >= 0x1F000 && codePoint <= 0x1FAFF)
        || (codePoint >= 0x2600 && codePoint <= 0x27BF)
        || (codePoint >= 0x3000 && codePoint <= 0x303F)
        || (codePoint >= 0xFF01 && codePoint <= 0xFF60)) {
      return true;
    }
    return switch (Character.UnicodeScript.of(codePoint)) {
      case HAN, HIRAGANA, KATAKANA, HANGUL, BOPOMOFO -> true;
      default -> false;
    };
  }
}
