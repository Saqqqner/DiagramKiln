package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.style.Icons;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NodePresentationTest {
  @Test
  void destinationKindsAndReuse() {
    String url = "https://example.com/a?q=a%20b#p";
    var builder = NodePresentation.builder().link(url);
    var first = builder.icon(Icons.SERVER).build();

    assertThrows(IllegalArgumentException.class, () -> builder.linkToPage("x"));
    assertThrows(IllegalArgumentException.class, () -> builder.link("https://example.com/%"));
    assertThrows(IllegalArgumentException.class, () -> builder.icon(null));
    var afterRejection = builder.build();
    assertEquals(Optional.of(url), afterRejection.link());
    assertEquals(first.icon(), afterRejection.icon());
    assertTrue(afterRejection.pageId().isEmpty());

    String replacement = "hTtPs://example.com/a?q=foo%2Fbar#p";
    assertSame(builder, builder.link(replacement));
    assertSame(builder, builder.icon(Icons.DATABASE));
    var second = builder.build();
    assertEquals(Optional.of(replacement), second.link());
    assertEquals(Optional.of(Icons.DATABASE), second.icon());
    assertEquals(Optional.of(url), first.link());
    assertEquals(Optional.of(Icons.SERVER), first.icon());
  }

  @Test
  void preservesExactPageIdAndPlainTextHint() {
    String pageId = "  page, #% 東京  ";
    String hint = "カタログ\n<b>API</b> & \"quotes\"";
    var builder = NodePresentation.builder();
    assertSame(builder, builder.linkToPage(pageId));
    assertSame(builder, builder.tooltip(hint));
    var first = builder.build();

    assertThrows(IllegalArgumentException.class, () -> builder.link("http://example.com"));
    assertThrows(IllegalArgumentException.class, () -> builder.linkToPage(" "));
    assertThrows(IllegalArgumentException.class, () -> builder.tooltip("bad\u0001"));
    var afterRejection = builder.build();
    assertTrue(afterRejection.link().isEmpty());
    assertEquals(Optional.of(pageId), afterRejection.pageId());
    assertEquals(Optional.of(hint), afterRejection.tooltip());

    var second = builder.linkToPage("next").tooltip("New hint").build();
    assertEquals(Optional.of("next"), second.pageId());
    assertEquals(Optional.of("New hint"), second.tooltip());
    assertEquals(Optional.of(pageId), first.pageId());
    assertEquals(Optional.of(hint), first.tooltip());
  }

  @Test
  void allowsHttpAndHintWithoutDestination() {
    assertEquals(Optional.of("http://example.com"),
        NodePresentation.builder().link("http://example.com").build().link());
    var hint = NodePresentation.builder().tooltip("Details").build();
    assertTrue(hint.link().isEmpty());
    assertTrue(hint.pageId().isEmpty());
    assertTrue(hint.icon().isEmpty());
    assertEquals(Optional.of("Details"), hint.tooltip());
    assertTrue(NodePresentation.builder().build().tooltip().isEmpty());
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings =
  {" ", "//example.com/path", "example.com/path", "data:page/id,a", "javascript:alert(1)",
      "ftp://example.com", "https:///path", "https:example.com", "https://user:pass@example.com",
      "https://@example.com", "https://example.com/%xy", "https://example.com/a b",
      "https://example.com/a\u00A0b", "https://example.com/a\u007Fb", "https://example.com/a\\b",
      "https://example.com/a\uFFFFb"
  })
  void rejectsInvalidExternalLinks(String invalid) {
    assertThrows(IllegalArgumentException.class, () -> NodePresentation.builder().link(invalid));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings =
  {" \t\n", "bad\u0001", "bad\uD800"
  })
  void rejectsInvalidPageIdsAndHints(String invalid) {
    var builder = NodePresentation.builder();
    assertThrows(IllegalArgumentException.class, () -> builder.linkToPage(invalid));
    assertThrows(IllegalArgumentException.class, () -> builder.tooltip(invalid));
  }
}
