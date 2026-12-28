package io.github.saqqqner.diagramkiln.internal.sizing;

import io.github.saqqqner.diagramkiln.SizedDiagramEdge;
import io.github.saqqqner.diagramkiln.SizedDiagramNode;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.PositionedEdgeLabel;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramIndex;
import java.util.HashMap;
import java.util.List;

/** Enforces the geometry requirements introduced by automatic measurement. */
public final class PreparedGeometryValidator {
  private static final double EPSILON = 0.00001;

  private PreparedGeometryValidator() {
  }

  /**
   * Checks measured dimensions in the engine output before the writer checks structural geometry.
   * Supply an empty label list for ordinary layouts.
   */
  public static void validate(PreparedDiagram prepared, LayoutResult geometry,
      List<PositionedEdgeLabel> labels) {
    if (geometry == null) {
      throw new IllegalArgumentException("Layout engine returned null geometry");
    }
    if (labels == null) {
      throw new IllegalArgumentException("Layout engine returned null labels");
    }
    if (prepared.leafIds().isEmpty() && prepared.edgeIndices().isEmpty()
        && prepared.headerWidths().isEmpty()) {
      return;
    }

    var index = new DiagramIndex(prepared.data());
    var nodes = new HashMap<String, PositionedNode>();
    for (var node : geometry.nodes()) {
      nodes.putIfAbsent(node.id(), node);
    }
    for (String id : prepared.leafIds()) {
      var expected = ((SizedDiagramNode) index.node(id)).size();
      var node = nodes.get(id);
      if (node == null) {
        throw new IllegalArgumentException("Missing layout geometry for measured node " + id);
      }
      checkSize("measured node " + id, expected.width(), expected.height(), node.width(),
          node.height());
    }
    prepared.headerWidths().forEach((id, minimumWidth) -> {
      var group = nodes.get(id);
      if (group == null) {
        throw new IllegalArgumentException("Missing layout geometry for measured group " + id);
      }
      if (!Double.isFinite(group.width()) || !Double.isFinite(group.height())
          || minimumWidth - group.width() > EPSILON) {
        throw new IllegalArgumentException("Invalid geometry for measured group " + id
            + ": expected finite dimensions and width " + "of at least " + minimumWidth + ", got "
            + group.width() + " x " + group.height());
      }
    });

    var labelsByIndex = new HashMap<Integer, PositionedEdgeLabel>();
    for (var label : labels) {
      labelsByIndex.putIfAbsent(label.edgeIndex(), label);
    }
    for (int edgeIndex : prepared.edgeIndices()) {
      var expected = ((SizedDiagramEdge) index.edges().get(edgeIndex)).labelSize();
      var label = labelsByIndex.get(edgeIndex);
      if (label == null) {
        throw new IllegalArgumentException("Missing measured label for edge " + edgeIndex);
      }
      checkSize("measured label for edge " + edgeIndex, expected.width(), expected.height(),
          label.width(), label.height());
    }
  }

  private static void checkSize(String context, double expectedWidth, double expectedHeight,
      double width, double height) {
    if (!Double.isFinite(width) || !Double.isFinite(height)
        || Math.abs(width - expectedWidth) > EPSILON
        || Math.abs(height - expectedHeight) > EPSILON) {
      throw new IllegalArgumentException("Invalid dimensions for " + context + ": expected "
          + expectedWidth + " x " + expectedHeight + ", got " + width + " x " + height);
    }
  }
}
