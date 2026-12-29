package io.github.saqqqner.diagramkiln.layout;

import org.eclipse.elk.alg.layered.options.LayeredMetaDataProvider;
import org.eclipse.elk.alg.layered.options.LayeredOptions;
import org.eclipse.elk.alg.layered.options.InternalProperties;
import org.eclipse.elk.alg.layered.options.OrderingStrategy;
import org.eclipse.elk.core.RecursiveGraphLayoutEngine;
import org.eclipse.elk.core.data.LayoutMetaDataService;
import org.eclipse.elk.core.math.ElkPadding;
import org.eclipse.elk.core.math.KVector;
import org.eclipse.elk.core.options.CoreOptions;
import org.eclipse.elk.core.options.EdgeRouting;
import org.eclipse.elk.core.options.EdgeLabelPlacement;
import io.github.saqqqner.diagramkiln.SizedDiagramEdge;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LabeledLayoutResult;
import io.github.saqqqner.diagramkiln.dto.PositionedEdgeLabel;
import org.eclipse.elk.core.options.HierarchyHandling;
import org.eclipse.elk.core.options.SizeConstraint;
import org.eclipse.elk.core.util.BasicProgressMonitor;
import org.eclipse.elk.graph.ElkConnectableShape;
import org.eclipse.elk.graph.ElkEdge;
import org.eclipse.elk.graph.ElkNode;
import org.eclipse.elk.graph.util.ElkGraphUtil;
import io.github.saqqqner.diagramkiln.DiagramData;
import io.github.saqqqner.diagramkiln.DiagramGroup;
import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.EdgeWithPorts;
import io.github.saqqqner.diagramkiln.GroupHeaderLayout;
import io.github.saqqqner.diagramkiln.SizedDiagramNode;
import io.github.saqqqner.diagramkiln.LayoutDiagramNode;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.dto.RoutedEdge;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramIndex;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.internal.geometry.NodeGeometry;
import io.github.saqqqner.diagramkiln.internal.geometry.PortLocation;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

/**
 * ELK Layered adapter. Each invocation owns its graph and returns page-coordinate geometry.
 */
public final class ElkLayout implements LayoutEngine {
  private static final String ALGORITHM = "org.eclipse.elk.layered";

  /**
   * Creates a reusable compound layout adapter.
   */
  public ElkLayout() {
  }

  @Override
  public LayoutResult layout(DiagramData diagram, LayoutOptions options) {
    return compute(diagram, options, null).geometry();
  }

  @Override
  public LabeledLayoutResult layoutWithEdgeLabels(DiagramData diagram, LayoutOptions options,
      EdgeLabelSize fallbackSize) {
    if (fallbackSize == null)
      throw new IllegalArgumentException("edge label fallback size must not be null");
    return compute(diagram, options, fallbackSize);
  }

  private LabeledLayoutResult compute(DiagramData diagram, LayoutOptions options,
      EdgeLabelSize fallbackSize) {
    if (options == null)
      throw new IllegalArgumentException("layout options must not be null");
    var data = DiagramValidator.snapshot(diagram);
    var index = new DiagramIndex(data);
    if (index.nodes().isEmpty())
      return new LabeledLayoutResult(new LayoutResult(List.of(), List.of()), List.of());
    registerAlgorithm();
    return layoutGraph(index, options, fallbackSize, Set.of());
  }

  private LabeledLayoutResult layoutGraph(DiagramIndex index, LayoutOptions options,
      EdgeLabelSize fallbackSize, Set<String> paddedGroups) {
    var graph = ElkGraphUtil.createGraph();
    configure(graph, options);
    var elkNodes = new LinkedHashMap<String, ElkNode>();
    for (var node : index.nodes()) {
      String parentId = index.parentId(node.id());
      var elk = ElkGraphUtil.createNode(parentId == null ? graph : elkNodes.get(parentId));
      elk.setIdentifier(node.id());
      if (node instanceof DiagramGroup group) {
        configure(elk, options);
        double minimumWidth = group instanceof GroupHeaderLayout header ? header.minimumWidth() : 0;
        double padding = options.groupPadding();
        boolean usePadding = paddedGroups.contains(node.id());
        double horizontal = usePadding ? Math.max(padding, minimumWidth / 2) : padding;
        elk.setProperty(CoreOptions.PADDING, new ElkPadding(
            group.groupStyle().headerHeight() + padding, horizontal, padding, horizontal));
        if (group.diagram().nodes().isEmpty())
          elk.setDimensions(Math.max(options.nodeWidth(), minimumWidth),
              options.nodeHeight() + group.groupStyle().headerHeight());
        else if (minimumWidth > 0 && !usePadding) {
          elk.setProperty(CoreOptions.NODE_SIZE_CONSTRAINTS,
              EnumSet.of(SizeConstraint.MINIMUM_SIZE));
          elk.setProperty(CoreOptions.NODE_SIZE_MINIMUM, new KVector(minimumWidth, 0));
        }
      }
      else if (node instanceof SizedDiagramNode sized) {
        var size = sized.size();
        elk.setProperty(CoreOptions.NODE_SIZE_CONSTRAINTS, SizeConstraint.fixed());
        elk.setDimensions(size.width(), size.height());
      }
      else
        elk.setDimensions(options.nodeWidth(), options.nodeHeight());
      if (node instanceof LayoutDiagramNode configured)
        elk.setProperty(LayeredOptions.LAYERING_LAYER_CONSTRAINT,
            org.eclipse.elk.alg.layered.options.LayerConstraint
                .valueOf(configured.layout().layerConstraint().name()));
      elkNodes.put(node.id(), elk);
    }
    if (options.preserveNodeOrder() || options.layered()
        .cycleBreaking() != io.github.saqqqner.diagramkiln.config.CycleBreaking.GREEDY) {
      // ELK 0.11 initializes these properties only on the root during hierarchical import.
      // Nested comparators need the global index bound and the number of explicit CB groups.
      // This adapter does not assign cycle-breaking group IDs, so that count is zero.
      for (var node : elkNodes.values()) {
        if (!node.getChildren().isEmpty()) {
          node.setProperty(InternalProperties.MAX_MODEL_ORDER_NODES, elkNodes.size());
          node.setProperty(InternalProperties.CB_NUM_MODEL_ORDER_GROUPS, 0);
        }
      }
    }
    var elkEdges = new ArrayList<BoundEdge>();
    var ports = new ElkPorts();
    for (var edge : index.edges()) {
      var sourceNode = elkNodes.get(edge.sourceId());
      var targetNode = elkNodes.get(edge.targetId());
      ElkConnectableShape source = sourceNode;
      ElkConnectableShape target = targetNode;
      if (edge instanceof EdgeWithPorts pinned) {
        int edgeIndex = elkEdges.size();
        source = ports.endpoint(sourceNode, index.node(edge.sourceId()), pinned.sourceAnchor(),
            edgeIndex, true);
        target = ports.endpoint(targetNode, index.node(edge.targetId()), pinned.targetAnchor(),
            edgeIndex, false);
      }
      var elk = ElkGraphUtil.createSimpleEdge(source, target);
      if (fallbackSize != null && !edge.label().isEmpty()) {
        var size = edge instanceof SizedDiagramEdge sized ? sized.labelSize() : fallbackSize;
        var label = ElkGraphUtil.createLabel(edge.label(), elk);
        label.setDimensions(size.width(), size.height());
        label.setProperty(CoreOptions.EDGE_LABELS_PLACEMENT, EdgeLabelPlacement.CENTER);
        label.setProperty(CoreOptions.EDGE_LABELS_INLINE, false);
      }
      elkEdges.add(new BoundEdge(elk, ports.location(source), ports.location(target)));
    }
    new RecursiveGraphLayoutEngine().layout(graph, new BasicProgressMonitor());
    // ELK 0.11 can ignore compound width minimums in vertical layouts. Rebuild once with
    // symmetric padding so children, routes and labels all use the final group bounds.
    var undersized = new HashSet<String>();
    var nodes = new LinkedHashMap<String, PositionedNode>();
    elkNodes.forEach((id, node) -> {
      if (index.node(id) instanceof GroupHeaderLayout header
          && node.getWidth() + 1e-5 < header.minimumWidth())
        undersized.add(id);
      var origin = origin(node, graph);
      nodes.put(id,
          new PositionedNode(id, origin.x(), origin.y(), node.getWidth(), node.getHeight()));
    });
    if (!undersized.isEmpty()) {
      if (!paddedGroups.isEmpty())
        throw new IllegalStateException("ELK could not fit group headers: " + undersized);
      return layoutGraph(index, options, fallbackSize, undersized);
    }
    var edges = new ArrayList<RoutedEdge>();
    var labels = new ArrayList<PositionedEdgeLabel>();
    for (int i = 0; i < elkEdges.size(); i++) {
      var binding = elkEdges.get(i);
      var edge = binding.edge();
      if (edge.getSections().size() != 1)
        throw new IllegalStateException(
            "Expected one ELK route section for edge " + i + ", got " + edge.getSections().size());
      var offset = origin(edge.getContainingNode(), graph);
      var section = edge.getSections().get(0);
      var points = new ArrayList<Point>();
      points.add(new Point(section.getStartX() + offset.x(), section.getStartY() + offset.y()));
      for (var bend : section.getBendPoints())
        points.add(new Point(bend.getX() + offset.x(), bend.getY() + offset.y()));
      points.add(new Point(section.getEndX() + offset.x(), section.getEndY() + offset.y()));
      var input = index.edges().get(i);
      var source = nodes.get(input.sourceId());
      var target = nodes.get(input.targetId());
      var sourcePin = binding.source();
      var targetPin = binding.target();
      // Check both terminal legs against the original route before projecting either end.
      if (sourcePin != null)
        PortRouteCheck.raw(i, true, points, source, sourcePin);
      if (targetPin != null)
        PortRouteCheck.raw(i, false, points, target, targetPin);
      points.set(0, attach(points.get(0), source, index.node(input.sourceId()), sourcePin));
      int last = points.size() - 1;
      points.set(last, attach(points.get(last), target, index.node(input.targetId()), targetPin));
      edges.add(new RoutedEdge(i, points));
      if (fallbackSize != null && !input.label().isEmpty()) {
        if (edge.getLabels().size() != 1)
          throw new IllegalStateException("Expected one ELK label for edge " + i);
        var label = edge.getLabels().get(0);
        labels.add(new PositionedEdgeLabel(i, label.getX() + offset.x(), label.getY() + offset.y(),
            label.getWidth(), label.getHeight()));
      }
    }
    return new LabeledLayoutResult(new LayoutResult(new ArrayList<>(nodes.values()), edges),
        labels);
  }

  private Point attach(Point point, PositionedNode bounds, DiagramNode node, PortLocation pin) {
    return pin == null ? NodeGeometry.attach(point, bounds, node) : pin.project(bounds, node);
  }

  private void configure(ElkNode node, LayoutOptions options) {
    node.setProperty(CoreOptions.ALGORITHM, ALGORITHM);
    node.setProperty(CoreOptions.DIRECTION,
        org.eclipse.elk.core.options.Direction.valueOf(options.direction().name()));
    node.setProperty(CoreOptions.HIERARCHY_HANDLING, HierarchyHandling.INCLUDE_CHILDREN);
    node.setProperty(CoreOptions.EDGE_ROUTING, EdgeRouting.ORTHOGONAL);
    node.setProperty(LayeredOptions.FEEDBACK_EDGES, options.feedbackEdges());
    if (options.preserveNodeOrder()) {
      node.setProperty(LayeredOptions.CONSIDER_MODEL_ORDER_STRATEGY,
          OrderingStrategy.NODES_AND_EDGES);
      node.setProperty(LayeredOptions.CROSSING_MINIMIZATION_FORCE_NODE_MODEL_ORDER, true);
    }
    node.setProperty(CoreOptions.SPACING_NODE_NODE, options.nodeSpacing());
    node.setProperty(LayeredOptions.SPACING_NODE_NODE_BETWEEN_LAYERS, options.layerSpacing());
    node.setProperty(CoreOptions.SPACING_EDGE_NODE, options.edgeNodeSpacing());
    node.setProperty(CoreOptions.SPACING_EDGE_EDGE, options.edgeSpacing());
    node.setProperty(LayeredOptions.SPACING_EDGE_EDGE_BETWEEN_LAYERS,
        options.edgeSpacingBetweenLayers());
    node.setProperty(CoreOptions.SPACING_PORT_PORT, options.portSpacing());
    node.setProperty(LayeredOptions.CYCLE_BREAKING_STRATEGY,
        org.eclipse.elk.alg.layered.options.CycleBreakingStrategy
            .valueOf(options.layered().cycleBreaking().name()));
    node.setProperty(LayeredOptions.NODE_PLACEMENT_STRATEGY,
        org.eclipse.elk.alg.layered.options.NodePlacementStrategy
            .valueOf(options.layered().nodePlacement().name()));
    node.setProperty(CoreOptions.ALIGNMENT,
        org.eclipse.elk.core.options.Alignment.valueOf(options.layered().alignment().name()));
    node.setProperty(LayeredOptions.THOROUGHNESS, options.layered().thoroughness());
  }

  private Point origin(ElkNode node, ElkNode root) {
    double x = 0, y = 0;
    for (var current = node; current != null && current != root; current = current.getParent()) {
      x += current.getX();
      y += current.getY();
    }
    return new Point(x, y);
  }

  private void registerAlgorithm() {
    var metadata = LayoutMetaDataService.getInstance();
    synchronized (metadata) {
      if (metadata.getAlgorithmData(ALGORITHM) == null)
        metadata.registerLayoutMetaDataProviders(new LayeredMetaDataProvider());
    }
  }

  private record BoundEdge(ElkEdge edge, PortLocation source, PortLocation target) {
  }
}
