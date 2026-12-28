package io.github.saqqqner.diagramkiln;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;

final class AwtMeasurer implements TextMeasurer {
  static final AwtMeasurer INSTANCE = new AwtMeasurer();

  private final Font plainFont = new Font(Font.SANS_SERIF, Font.PLAIN, 1);
  private final Font boldFont = new Font(Font.SANS_SERIF, Font.BOLD, 1);
  private final FontRenderContext context = new FontRenderContext(null, true, true);

  private AwtMeasurer() {
  }

  @Override
  public TextMetrics measure(String line, TextStyle style) {
    TextMeasurers.requireSingleLine(line, style);
    float fontSize = (float) style.fontSize();
    if (!Float.isFinite(fontSize) || fontSize <= 0) {
      throw new IllegalArgumentException("Font size is outside the range supported by AWT");
    }
    Font font = (style.bold() ? boldFont : plainFont).deriveFont(fontSize);
    double width = line.isEmpty() ? 0 : new TextLayout(line, font, context).getAdvance();
    return new TextMetrics(width, font.getLineMetrics(line, context).getHeight());
  }
}
