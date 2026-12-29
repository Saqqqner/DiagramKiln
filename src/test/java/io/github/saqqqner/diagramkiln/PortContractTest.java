package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.config.Port;
import io.github.saqqqner.diagramkiln.config.Side;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

class PortContractTest {
  @Test
  void strictValues() {
    assertEquals(Anchor.Kind.AUTO, Anchor.auto().kind());
    assertEquals(" p ", Port.on(" p ", Side.LEFT).name());
    assertThrows(IllegalArgumentException.class, () -> Anchor.at(0.5, 0.5));
    assertThrows(IllegalArgumentException.class, () -> Port.at("p", 1, Double.NaN));
  }

  @Test
  void selectorExposesOnlyItsOwnFields() {
    var automatic = Anchor.auto();
    var side = Anchor.on(Side.BOTTOM);
    var point = Anchor.at(0.25, 1);
    var named = Anchor.named(" HTTP ");

    assertEquals(Anchor.Kind.SIDE, side.kind());
    assertEquals(Anchor.Kind.POINT, point.kind());
    assertEquals(Anchor.Kind.NAMED, named.kind());
    assertEquals(Side.BOTTOM, side.side().orElseThrow());
    assertEquals(0.25, point.x().orElseThrow());
    assertEquals(1, point.y().orElseThrow());
    assertEquals(" HTTP ", named.name().orElseThrow());

    assertTrue(automatic.side().isEmpty());
    assertTrue(point.side().isEmpty());
    assertTrue(named.side().isEmpty());
    assertTrue(automatic.name().isEmpty());
    assertTrue(side.name().isEmpty());
    assertTrue(point.name().isEmpty());
    for (var anchor : List.of(automatic, side, named)) {
      assertTrue(anchor.x().isEmpty());
      assertTrue(anchor.y().isEmpty());
    }
  }

  @Test
  void rejectsNumbersOutsideTheExactBoundary() {
    var invalidValues = List.of(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY,
        -Double.MIN_VALUE, Math.nextUp(1.0));
    for (double invalid : invalidValues) {
      assertThrows(IllegalArgumentException.class, () -> Anchor.at(invalid, 0));
      assertThrows(IllegalArgumentException.class, () -> Anchor.at(0, invalid));
    }
    assertThrows(IllegalArgumentException.class, () -> Anchor.at(Double.MIN_VALUE, 0.5));
    assertThrows(IllegalArgumentException.class, () -> Anchor.at(0.5, Double.MIN_VALUE));
    assertThrows(IllegalArgumentException.class,
        () -> Anchor.at(Double.MIN_VALUE, Math.nextDown(1.0)));
    assertThrows(IllegalArgumentException.class, () -> Port.at("service", 0.5, 0.5));
  }

  @Test
  void acceptsAllCornersAndNormalizesNegativeZero() {
    var endpoints = List.of(0.0, 1.0);
    for (double x : endpoints) {
      for (double y : endpoints) {
        var anchor = Anchor.at(x, y);
        assertEquals(x, anchor.x().orElseThrow());
        assertEquals(y, anchor.y().orElseThrow());
      }
    }
    var left = Anchor.at(-0.0, 0.25);
    var top = Anchor.at(0.25, -0.0);
    assertEquals(0, left.x().orElseThrow());
    assertEquals(0, top.y().orElseThrow());
    assertEquals(Anchor.at(0, 0.25), left);
    assertEquals(Anchor.at(0, 0.25).hashCode(), left.hashCode());
    assertEquals(Double.MIN_VALUE, Anchor.at(Double.MIN_VALUE, 0).x().orElseThrow());
  }

  @Test
  void acceptsExactNamesAndRejectsBlankOrNonXmlNames() {
    for (String invalid : Arrays.asList(null, "", " \t\r\n", "bad\u0000name", "bad\ud800name",
        "bad\uffffname")) {
      assertThrows(IllegalArgumentException.class, () -> Anchor.named(invalid));
      assertThrows(IllegalArgumentException.class, () -> Port.on(invalid, Side.RIGHT));
      assertThrows(IllegalArgumentException.class, () -> Port.at(invalid, 0, 0));
    }
    String name = " port-\uD83C\uDF10\t";
    assertEquals(name, Anchor.named(name).name().orElseThrow());
    assertEquals(name, Port.at(name, 0, 0).name());
    assertNotEquals(Anchor.named("Http"), Anchor.named("http"));
    assertThrows(IllegalArgumentException.class, () -> Anchor.on(null));
    assertThrows(IllegalArgumentException.class, () -> Port.on("port", null));
  }

  @Test
  void declaredPortsHaveValueSemantics() {
    var left = Port.on("api", Side.LEFT);
    assertEquals(Anchor.on(Side.LEFT), left.anchor());
    assertEquals(left, Port.on("api", Side.LEFT));
    assertEquals(left.hashCode(), Port.on("api", Side.LEFT).hashCode());
    assertNotEquals(left, Port.on("api", Side.RIGHT));
    assertNotEquals(left, Port.on("API", Side.LEFT));
    var point = Port.at("api", 0, 0.5);
    assertEquals(Anchor.at(0, 0.5), point.anchor());
    assertNotEquals(left, point);
  }
}
