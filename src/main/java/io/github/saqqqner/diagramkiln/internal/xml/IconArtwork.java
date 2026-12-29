package io.github.saqqqner.diagramkiln.internal.xml;

import io.github.saqqqner.diagramkiln.style.Icons;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

final class IconArtwork {
  private IconArtwork() {
  }

  static String image(Icons icon, String fontColor) {
    String path = switch (icon) {
      case SERVER -> "M4 3H16Q17 3 17 4V8Q17 9 16 9H4Q3 9 3 8V4Q3 3 4 3Z "
          + "M4 11H16Q17 11 17 12V16Q17 17 16 17H4Q3 17 3 16V12Q3 11 4 11Z "
          + "M6 6H7M6 14H7M11 6H14M11 14H14";
      case DATABASE ->
        "M3 5C3 1 17 1 17 5S3 9 3 5Z M3 5V15C3 19 17 19 17 15V5 " + "M3 10C3 14 17 14 17 10";
      case CREDIT_CARD ->
        "M4 4H16Q18 4 18 6V14Q18 16 16 16H4Q2 16 2 14V6Q2 4 4 4Z " + "M2 8H18M5 12H8M10 12H12";
    };
    String svg = """
        <svg xmlns="http://www.w3.org/2000/svg" width="20" height="20" viewBox="0 0 20 20">
          <path fill="none" stroke="%s" stroke-width="1.5" stroke-linecap="round"
              stroke-linejoin="round" d="%s"/>
        </svg>
        """.formatted(fontColor, path);
    // draw.io restores the base64 marker after parsing the semicolon-delimited cell style.
    return "data:image/svg+xml,"
        + Base64.getEncoder().encodeToString(svg.getBytes(StandardCharsets.UTF_8));
  }
}
