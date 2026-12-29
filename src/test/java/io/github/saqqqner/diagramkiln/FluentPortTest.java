package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.config.Port;
import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.NodeSize;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FluentPortTest {
  @Test
  void registeredBeforeNode() {
    var data = Diagrams.fluent("A").edge("a", "b", e -> e.fromPort("grpc").to(Side.LEFT))
        .node("a", "A", n -> n.port("grpc", Side.RIGHT)).node("b", "B").build();

    var edge = assertInstanceOf(EdgeWithPorts.class, data.edges().get(0));
    assertEquals("grpc", edge.sourceAnchor().name().orElseThrow());
    assertEquals(Anchor.on(Side.LEFT), edge.targetAnchor());
  }

  @Test
  void declarationsAndSelectionsAreFrozenAfterCallbacks() {
    var retainedNode = new AtomicReference<NodeOptions>();
    var retainedEdge = new AtomicReference<EdgeOptions>();
    var builder = Diagrams.fluent("A").node("a", "A", n -> {
      retainedNode.set(n);
      assertSame(n, n.tooltip("Help").size(90, 50).port("grpc", 1, 0.25).port("GRPC", 1, 0.25)
          .port("unused", Side.RIGHT));
    }).node("b", "B", n -> n.port("grpc", Side.LEFT)).node("c", "C").edge("a", "b", e -> {
      retainedEdge.set(e);
      assertSame(e, e.label("Call").labelSize(25, 16).from(1, 0.25));
    }).edge("a", "b", e -> e.toPort("grpc")).edge("b", "a", e -> e.to(0, 0.75)).edge("b", "a");

    retainedNode.get().port("later", Side.BOTTOM);
    retainedEdge.get().to(Side.LEFT);
    var data = builder.build();

    var first = data.nodes().get(0);
    var ports = assertInstanceOf(NodeWithPorts.class, first).ports();
    assertEquals(
        List.of(Port.at("grpc", 1, 0.25), Port.at("GRPC", 1, 0.25), Port.on("unused", Side.RIGHT)),
        ports);
    assertThrows(UnsupportedOperationException.class, () -> ports.add(Port.on("later", Side.TOP)));
    assertEquals("Help",
        assertInstanceOf(NodeWithPresentation.class, first).presentation().tooltip().orElseThrow());
    assertEquals(new NodeSize(90, 50), assertInstanceOf(SizedDiagramNode.class, first).size());
    assertEquals(List.of(Port.on("grpc", Side.LEFT)),
        assertInstanceOf(NodeWithPorts.class, data.nodes().get(1)).ports());
    assertFalse(data.nodes().get(2) instanceof NodeWithPorts);

    var inlineSource = assertInstanceOf(EdgeWithPorts.class, data.edges().get(0));
    assertEquals(Anchor.at(1, 0.25), inlineSource.sourceAnchor());
    assertEquals(Anchor.auto(), inlineSource.targetAnchor());
    assertEquals("Call", inlineSource.label());
    assertEquals(new EdgeLabelSize(25, 16),
        assertInstanceOf(SizedDiagramEdge.class, inlineSource).labelSize());
    var namedTarget = assertInstanceOf(EdgeWithPorts.class, data.edges().get(1));
    assertEquals(Anchor.auto(), namedTarget.sourceAnchor());
    assertEquals(Anchor.named("grpc"), namedTarget.targetAnchor());
    var inlineTarget = assertInstanceOf(EdgeWithPorts.class, data.edges().get(2));
    assertEquals(Anchor.auto(), inlineTarget.sourceAnchor());
    assertEquals(Anchor.at(0, 0.75), inlineTarget.targetAnchor());
    assertFalse(data.edges().get(3) instanceof EdgeWithPorts);
  }

  @Test
  void rejectsInvalidSelectionsAtEachOptionsCall() {
    var data = Diagrams.fluent("A").node("a", "A", n -> {
      assertThrows(IllegalArgumentException.class, () -> n.port(null, Side.RIGHT));
      assertThrows(IllegalArgumentException.class, () -> n.port("blank", null));
      assertThrows(IllegalArgumentException.class, () -> n.port("\u0000", 1, 0));
      assertThrows(IllegalArgumentException.class, () -> n.port("p", 0.5, 0.5));
      assertThrows(IllegalArgumentException.class, () -> n.port("p", Double.NaN, 0));
      n.port("p", Side.RIGHT);
      assertThrows(IllegalArgumentException.class, () -> n.port("p", Side.RIGHT));
      assertThrows(IllegalArgumentException.class, () -> n.port("p", 1, 0.25));
    }).node("b", "B").edge("a", "b", e -> {
      assertThrows(IllegalArgumentException.class, () -> e.from(null));
      assertThrows(IllegalArgumentException.class, () -> e.fromPort(null));
      assertThrows(IllegalArgumentException.class, () -> e.from(0, Double.POSITIVE_INFINITY));
      assertThrows(IllegalArgumentException.class, () -> e.to(null));
      assertThrows(IllegalArgumentException.class, () -> e.toPort(" "));
      assertThrows(IllegalArgumentException.class, () -> e.to(1.1, 0));
      e.from(Side.RIGHT);
      assertThrows(IllegalArgumentException.class, () -> e.from(Side.RIGHT));
      assertThrows(IllegalArgumentException.class, () -> e.fromPort("p"));
      e.to(0, 0.25);
      assertThrows(IllegalArgumentException.class, () -> e.to(0, 0.25));
      assertThrows(IllegalArgumentException.class, () -> e.to(Side.LEFT));
    }).build();

    assertEquals(List.of(Port.on("p", Side.RIGHT)),
        assertInstanceOf(NodeWithPorts.class, data.nodes().get(0)).ports());
    var edge = assertInstanceOf(EdgeWithPorts.class, data.edges().get(0));
    assertEquals(Anchor.on(Side.RIGHT), edge.sourceAnchor());
    assertEquals(Anchor.at(0, 0.25), edge.targetAnchor());
  }

  @Test
  void failedPortCallbacksLeaveNoPartialRegistration() {
    var builder = Diagrams.fluent("A").node("a", "A");
    var failure = new IllegalStateException("callback failed");
    assertSame(failure,
        assertThrows(IllegalStateException.class, () -> builder.node("b", "B", n -> {
          n.port("p", Side.LEFT);
          throw failure;
        })));
    assertSame(failure,
        assertThrows(IllegalStateException.class, () -> builder.edge("a", "b", e -> {
          e.toPort("p");
          throw failure;
        })));

    var data = builder.node("b", "B", n -> n.port("p", Side.RIGHT)).build();
    assertEquals(List.of("a", "b"), data.nodes().stream().map(DiagramNode::id).toList());
    assertEquals(List.of(Port.on("p", Side.RIGHT)),
        assertInstanceOf(NodeWithPorts.class, data.nodes().get(1)).ports());
    assertEquals(List.of(), data.edges());
  }
}
