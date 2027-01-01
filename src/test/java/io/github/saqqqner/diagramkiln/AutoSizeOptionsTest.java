package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.config.TargetSizeOptions;
import io.github.saqqqner.diagramkiln.config.TextWrapMode;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class AutoSizeOptionsTest {

  @Test
  void defaults() {
    var b = AutoSizeOptions.builder();
    assertThrows(IllegalArgumentException.class, b::build);
    var saved = b.nodes(n -> {
    }).build();
    b.nodes(n -> n.maxWidth(400));
    assertEquals(320, saved.nodes().orElseThrow().maxWidth());
    assertTrue(saved.edgeLabels().isEmpty());
    assertThrows(IllegalArgumentException.class, () -> b.nodes(n -> n.padding(160)).build());
  }

  @Test
  void usesIndependentDefaults() {
    var options = AutoSizeOptions.builder().nodes(n -> {
    }).edgeLabels(e -> {
    }).groupHeaders(g -> {
    }).build();
    assertTarget(options.nodes().orElseThrow(), 80, 40, 320, 12);
    assertTarget(options.edgeLabels().orElseThrow(), 1, 1, 200, 4);
    assertTarget(options.groupHeaders().orElseThrow(), 1, 1, 360, 8);
    assertEquals(TextMeasurers.approximate().measure("test", new TextStyle(12, false)),
        options.measurer().measure("test", new TextStyle(12, false)));
  }

  @Test
  void freezesCallbackSettingsAndReplacesWithFreshDefaults() {
    var captured = new AtomicReference<TargetSizeOptions.Builder>();
    var builder = AutoSizeOptions.builder().nodes(n -> {
      captured.set(n);
      n.maxWidth(400).minHeight(60).wrapMode(TextWrapMode.DRAWIO);
    });
    captured.get().maxWidth(450).minHeight(80);
    var saved = builder.build().nodes().orElseThrow();
    builder.nodes(n -> n.padding(0));
    var replacement = builder.build().nodes().orElseThrow();
    assertEquals(400, saved.maxWidth());
    assertEquals(60, saved.minHeight());
    assertEquals(TextWrapMode.DRAWIO, saved.wrapMode());
    assertTarget(replacement, 80, 40, 320, 0);
  }

  @Test
  void usesOnePixelDefaultMinimaInBothNonWrappingModes() {
    for (var mode : new SizeMode[]
    {SizeMode.FIT_CONTENT, SizeMode.GROW_ONLY
    }) {
      var defaults = AutoSizeOptions.builder().nodes(n -> n.mode(mode)).build().nodes()
          .orElseThrow();
      assertEquals(1, defaults.minWidth());
      assertEquals(1, defaults.minHeight());
      assertEquals(12, defaults.padding());

      var explicit = AutoSizeOptions.builder()
          .nodes(n -> n.minWidth(30).minHeight(20).maxWidth(1).mode(mode)).build().nodes()
          .orElseThrow();
      assertEquals(mode, explicit.mode());
      assertEquals(30, explicit.minWidth());
      assertEquals(20, explicit.minHeight());
      assertEquals(1, explicit.maxWidth());
    }
  }

  @Test
  void validatesInputs() {
    var builder = AutoSizeOptions.builder();
    assertThrows(NullPointerException.class, () -> builder.nodes(null));
    assertThrows(NullPointerException.class, () -> builder.edgeLabels(null));
    assertThrows(NullPointerException.class, () -> builder.groupHeaders(null));
    assertThrows(NullPointerException.class, () -> builder.measurer(null));
    assertThrows(NullPointerException.class, () -> builder.nodes(n -> n.mode(null)));
    assertThrows(NullPointerException.class, () -> builder.nodes(n -> n.wrapMode(null)));
    for (double value : new double[]
    {0, -1, Double.NaN, Double.POSITIVE_INFINITY
    }) {
      assertThrows(IllegalArgumentException.class, () -> builder.nodes(n -> n.minWidth(value)));
      assertThrows(IllegalArgumentException.class, () -> builder.nodes(n -> n.minHeight(value)));
      assertThrows(IllegalArgumentException.class, () -> builder.nodes(n -> n.maxWidth(value)));
    }
    for (double value : new double[]
    {-1, Double.NaN, Double.POSITIVE_INFINITY
    }) {
      assertThrows(IllegalArgumentException.class, () -> builder.nodes(n -> n.padding(value)));
    }
    assertThrows(IllegalArgumentException.class, () -> builder.nodes(n -> n.maxWidth(79)));
    assertEquals(80, builder.nodes(n -> n.maxWidth(80)).build().nodes().orElseThrow().maxWidth());
  }

  @Test
  void capturesCustomMeasurer() {
    TextMeasurer custom = (line, style) -> new TextMetrics(0, 1);
    var builder = AutoSizeOptions.builder().edgeLabels(e -> {
    }).measurer(custom);
    var saved = builder.build();
    builder.measurer(TextMeasurers.approximate());
    assertSame(custom, saved.measurer());
    assertTrue(saved.nodes().isEmpty());
    assertTrue(saved.groupHeaders().isEmpty());
  }

  private void assertTarget(TargetSizeOptions target, double minWidth, double minHeight,
      double maxWidth, double padding) {
    assertEquals(SizeMode.WRAP, target.mode());
    assertEquals(TextWrapMode.EXPLICIT, target.wrapMode());
    assertEquals(minWidth, target.minWidth());
    assertEquals(minHeight, target.minHeight());
    assertEquals(maxWidth, target.maxWidth());
    assertEquals(padding, target.padding());
  }
}
