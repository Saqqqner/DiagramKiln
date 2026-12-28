package io.github.saqqqner.diagramkiln.style;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StyleOverridesTest {
  private static final NodeStyle CUSTOM_NODE = new NodeStyle(NodeShape.DIAMOND, true, "#123456",
      "#234567", 2, true, "#345678", 14, true, 23);
  private static final GroupStyle CUSTOM_GROUP = new GroupStyle("#123456", "#234567", 2, true,
      "#345678", 14, true, 35);
  private static final EdgeStyle CUSTOM_EDGE = new EdgeStyle("#234567", 2, true, "#345678", 14,
      true, Arrow.OPEN, Arrow.DIAMOND, JumpStyle.ARC, 8, 9, true, 24);

  @Test
  void explicitDefaultWins() {
    var base = Themes.MODERN.node();
    var builder = NodeStyle.builder();
    var empty = builder.buildOverrides();
    var square = builder.rounded(false).buildOverrides();

    assertNotEquals(empty, square);
    assertTrue(empty.applyTo(base).rounded());
    assertFalse(square.applyTo(base).rounded());
    assertEquals("#2563EB", square.applyTo(base).strokeColor());
  }

  @Test
  void overlaysEachNodePropertyIndependently() {
    var base = CUSTOM_NODE;
    assertEquals(new NodeStyle(NodeShape.RECTANGLE, true, "#123456", "#234567", 2, true, "#345678",
        14, true, 23),
        NodeStyle.builder().shape(NodeShape.RECTANGLE).buildOverrides().applyTo(base));
    assertEquals(new NodeStyle(NodeShape.DIAMOND, false, "#123456", "#234567", 2, true, "#345678",
        14, true, 23), NodeStyle.builder().rounded(false).buildOverrides().applyTo(base));
    assertEquals(new NodeStyle(NodeShape.DIAMOND, true, "#FFFFFF", "#234567", 2, true, "#345678",
        14, true, 23), NodeStyle.builder().fillColor("#FFFFFF").buildOverrides().applyTo(base));
    assertEquals(new NodeStyle(NodeShape.DIAMOND, true, "#123456", "#000000", 2, true, "#345678",
        14, true, 23), NodeStyle.builder().strokeColor("#000000").buildOverrides().applyTo(base));
    assertEquals(new NodeStyle(NodeShape.DIAMOND, true, "#123456", "#234567", 1, true, "#345678",
        14, true, 23), NodeStyle.builder().strokeWidth(1).buildOverrides().applyTo(base));
    assertEquals(new NodeStyle(NodeShape.DIAMOND, true, "#123456", "#234567", 2, false, "#345678",
        14, true, 23), NodeStyle.builder().dashed(false).buildOverrides().applyTo(base));
    assertEquals(new NodeStyle(NodeShape.DIAMOND, true, "#123456", "#234567", 2, true, "#000000",
        14, true, 23), NodeStyle.builder().fontColor("#000000").buildOverrides().applyTo(base));
    assertEquals(new NodeStyle(NodeShape.DIAMOND, true, "#123456", "#234567", 2, true, "#345678",
        12, true, 23), NodeStyle.builder().fontSize(12).buildOverrides().applyTo(base));
    assertEquals(new NodeStyle(NodeShape.DIAMOND, true, "#123456", "#234567", 2, true, "#345678",
        14, false, 23), NodeStyle.builder().bold(false).buildOverrides().applyTo(base));
    assertEquals(new NodeStyle(NodeShape.DIAMOND, true, "#123456", "#234567", 2, true, "#345678",
        14, true, 0), NodeStyle.builder().arcSize(0).buildOverrides().applyTo(base));
  }

  @Test
  void overlaysEachGroupPropertyIndependently() {
    var base = CUSTOM_GROUP;
    assertEquals(new GroupStyle("#FFFFFF", "#234567", 2, true, "#345678", 14, true, 35),
        GroupStyle.builder().fillColor("#FFFFFF").buildOverrides().applyTo(base));
    assertEquals(new GroupStyle("#123456", "#000000", 2, true, "#345678", 14, true, 35),
        GroupStyle.builder().strokeColor("#000000").buildOverrides().applyTo(base));
    assertEquals(new GroupStyle("#123456", "#234567", 1, true, "#345678", 14, true, 35),
        GroupStyle.builder().strokeWidth(1).buildOverrides().applyTo(base));
    assertEquals(new GroupStyle("#123456", "#234567", 2, false, "#345678", 14, true, 35),
        GroupStyle.builder().dashed(false).buildOverrides().applyTo(base));
    assertEquals(new GroupStyle("#123456", "#234567", 2, true, "#000000", 14, true, 35),
        GroupStyle.builder().fontColor("#000000").buildOverrides().applyTo(base));
    assertEquals(new GroupStyle("#123456", "#234567", 2, true, "#345678", 12, true, 35),
        GroupStyle.builder().fontSize(12).buildOverrides().applyTo(base));
    assertEquals(new GroupStyle("#123456", "#234567", 2, true, "#345678", 14, false, 35),
        GroupStyle.builder().bold(false).buildOverrides().applyTo(base));
    assertEquals(new GroupStyle("#123456", "#234567", 2, true, "#345678", 14, true, 0),
        GroupStyle.builder().headerHeight(0).buildOverrides().applyTo(base));
  }

  @Test
  void overlaysEachEdgePropertyIndependently() {
    var base = CUSTOM_EDGE;
    assertEquals(
        new EdgeStyle("#000000", 2, true, "#345678", 14, true, Arrow.OPEN, Arrow.DIAMOND,
            JumpStyle.ARC, 8, 9, true, 24),
        EdgeStyle.builder().strokeColor("#000000").buildOverrides().applyTo(base));
    assertEquals(
        new EdgeStyle("#234567", 1, true, "#345678", 14, true, Arrow.OPEN, Arrow.DIAMOND,
            JumpStyle.ARC, 8, 9, true, 24),
        EdgeStyle.builder().strokeWidth(1).buildOverrides().applyTo(base));
    assertEquals(
        new EdgeStyle("#234567", 2, false, "#345678", 14, true, Arrow.OPEN, Arrow.DIAMOND,
            JumpStyle.ARC, 8, 9, true, 24),
        EdgeStyle.builder().dashed(false).buildOverrides().applyTo(base));
    assertEquals(
        new EdgeStyle("#234567", 2, true, "#000000", 14, true, Arrow.OPEN, Arrow.DIAMOND,
            JumpStyle.ARC, 8, 9, true, 24),
        EdgeStyle.builder().fontColor("#000000").buildOverrides().applyTo(base));
    assertEquals(
        new EdgeStyle("#234567", 2, true, "#345678", 12, true, Arrow.OPEN, Arrow.DIAMOND,
            JumpStyle.ARC, 8, 9, true, 24),
        EdgeStyle.builder().fontSize(12).buildOverrides().applyTo(base));
    assertEquals(
        new EdgeStyle("#234567", 2, true, "#345678", 14, false, Arrow.OPEN, Arrow.DIAMOND,
            JumpStyle.ARC, 8, 9, true, 24),
        EdgeStyle.builder().bold(false).buildOverrides().applyTo(base));
    assertEquals(
        new EdgeStyle("#234567", 2, true, "#345678", 14, true, Arrow.NONE, Arrow.DIAMOND,
            JumpStyle.ARC, 8, 9, true, 24),
        EdgeStyle.builder().startArrow(Arrow.NONE).buildOverrides().applyTo(base));
    assertEquals(
        new EdgeStyle("#234567", 2, true, "#345678", 14, true, Arrow.OPEN, Arrow.NONE,
            JumpStyle.ARC, 8, 9, true, 24),
        EdgeStyle.builder().endArrow(Arrow.NONE).buildOverrides().applyTo(base));
    assertEquals(
        new EdgeStyle("#234567", 2, true, "#345678", 14, true, Arrow.OPEN, Arrow.DIAMOND,
            JumpStyle.NONE, 8, 9, true, 24),
        EdgeStyle.builder().jumpStyle(JumpStyle.NONE).buildOverrides().applyTo(base));
    assertEquals(
        new EdgeStyle("#234567", 2, true, "#345678", 14, true, Arrow.OPEN, Arrow.DIAMOND,
            JumpStyle.ARC, 0, 9, true, 24),
        EdgeStyle.builder().jumpSize(0).buildOverrides().applyTo(base));
    assertEquals(
        new EdgeStyle("#234567", 2, true, "#345678", 14, true, Arrow.OPEN, Arrow.DIAMOND,
            JumpStyle.ARC, 8, 0, true, 24),
        EdgeStyle.builder().endSize(0).buildOverrides().applyTo(base));
    assertEquals(
        new EdgeStyle("#234567", 2, true, "#345678", 14, true, Arrow.OPEN, Arrow.DIAMOND,
            JumpStyle.ARC, 8, 9, false, 24),
        EdgeStyle.builder().rounded(false).buildOverrides().applyTo(base));
    assertEquals(
        new EdgeStyle("#234567", 2, true, "#345678", 14, true, Arrow.OPEN, Arrow.DIAMOND,
            JumpStyle.ARC, 8, 9, true, 0),
        EdgeStyle.builder().arcSize(0).buildOverrides().applyTo(base));
  }

  @Test
  void emptySelectionsInheritAndAllSelectionsPinCompleteStyles() {
    assertEquals(Themes.MODERN.node(),
        NodeStyle.builder().buildOverrides().applyTo(Themes.MODERN.node()));
    assertEquals(Themes.MODERN.group(),
        GroupStyle.builder().buildOverrides().applyTo(Themes.MODERN.group()));
    assertEquals(Themes.MODERN.edge(),
        EdgeStyle.builder().buildOverrides().applyTo(Themes.MODERN.edge()));

    assertEquals(NodeStyle.defaults(),
        NodeStyleOverrides.all(NodeStyle.defaults()).applyTo(CUSTOM_NODE));
    assertEquals(GroupStyle.defaults(),
        GroupStyleOverrides.all(GroupStyle.defaults()).applyTo(CUSTOM_GROUP));
    assertEquals(EdgeStyle.defaults(),
        EdgeStyleOverrides.all(EdgeStyle.defaults()).applyTo(CUSTOM_EDGE));

    assertNotEquals(NodeStyle.builder().buildOverrides(),
        NodeStyleOverrides.all(NodeStyle.defaults()));
    assertNotEquals(GroupStyle.builder().buildOverrides(),
        GroupStyleOverrides.all(GroupStyle.defaults()));
    assertNotEquals(EdgeStyle.builder().buildOverrides(),
        EdgeStyleOverrides.all(EdgeStyle.defaults()));
  }

  @Test
  void buildersPreserveSelectionsAndFreezeValuesAtEachBuild() {
    var node = NodeStyle.builder().rounded(false);
    var square = node.buildOverrides();
    node.build();
    assertEquals(square, node.buildOverrides());
    node.rounded(true).rounded(false).arcSize(0);
    assertFalse(node.buildOverrides().applyTo(Themes.MODERN.node()).rounded());
    assertEquals(0, node.buildOverrides().applyTo(Themes.MODERN.node()).arcSize());
    assertEquals(15, square.applyTo(Themes.MODERN.node()).arcSize());

    var group = GroupStyle.builder().headerHeight(0);
    var hiddenHeader = group.buildOverrides();
    group.build();
    assertEquals(hiddenHeader, group.buildOverrides());
    group.headerHeight(40).headerHeight(35).bold(false);
    assertEquals(35, group.buildOverrides().applyTo(Themes.MODERN.group()).headerHeight());
    assertFalse(group.buildOverrides().applyTo(Themes.MODERN.group()).bold());
    assertEquals(0, hiddenHeader.applyTo(Themes.MODERN.group()).headerHeight());
    assertTrue(hiddenHeader.applyTo(Themes.MODERN.group()).bold());

    var edge = EdgeStyle.builder().rounded(false);
    var squareBends = edge.buildOverrides();
    edge.build();
    assertEquals(squareBends, edge.buildOverrides());
    edge.rounded(false).rounded(true).arcSize(0);
    assertTrue(edge.buildOverrides().applyTo(Themes.MODERN.edge()).rounded());
    assertEquals(0, edge.buildOverrides().applyTo(Themes.MODERN.edge()).arcSize());
    assertFalse(squareBends.applyTo(Themes.MODERN.edge()).rounded());
    assertEquals(20, squareBends.applyTo(Themes.MODERN.edge()).arcSize());
  }

  @Test
  void equalityAndHashingUseSelectedValuesAndFields() {
    var node = NodeStyle.builder().rounded(false).bold(true).buildOverrides();
    var equalNode = NodeStyle.builder().bold(true).rounded(false).buildOverrides();
    assertEquals(node, equalNode);
    assertEquals(node.hashCode(), equalNode.hashCode());
    assertNotEquals(node, NodeStyle.builder().rounded(true).bold(true).buildOverrides());

    var group = GroupStyle.builder().fontSize(12).dashed(false).buildOverrides();
    var equalGroup = GroupStyle.builder().dashed(false).fontSize(12).buildOverrides();
    assertEquals(group, equalGroup);
    assertEquals(group.hashCode(), equalGroup.hashCode());
    assertNotEquals(group, GroupStyle.builder().fontSize(12).buildOverrides());
    assertNotEquals(group, GroupStyle.builder().fontSize(16).dashed(false).buildOverrides());

    var edge = EdgeStyle.builder().jumpStyle(JumpStyle.NONE).endArrow(Arrow.NONE).buildOverrides();
    var equalEdge = EdgeStyle.builder().endArrow(Arrow.NONE).jumpStyle(JumpStyle.NONE)
        .buildOverrides();
    assertEquals(edge, equalEdge);
    assertEquals(edge.hashCode(), equalEdge.hashCode());
    assertNotEquals(edge, EdgeStyle.builder().endArrow(Arrow.NONE).buildOverrides());
    assertNotEquals(edge,
        EdgeStyle.builder().jumpStyle(JumpStyle.NONE).endArrow(Arrow.BLOCK).buildOverrides());
  }

  @Test
  void rejectsNullCompleteStylesAndBases() {
    assertThrows(IllegalArgumentException.class, () -> NodeStyleOverrides.all(null));
    assertThrows(IllegalArgumentException.class, () -> GroupStyleOverrides.all(null));
    assertThrows(IllegalArgumentException.class, () -> EdgeStyleOverrides.all(null));
    assertThrows(IllegalArgumentException.class,
        () -> NodeStyle.builder().buildOverrides().applyTo(null));
    assertThrows(IllegalArgumentException.class,
        () -> GroupStyle.builder().buildOverrides().applyTo(null));
    assertThrows(IllegalArgumentException.class,
        () -> EdgeStyle.builder().buildOverrides().applyTo(null));
  }

  @Test
  void validatesSelectedValuesAtBuildTime() {
    var node = NodeStyle.builder().shape(null);
    assertThrows(IllegalArgumentException.class, node::buildOverrides);
    assertThrows(IllegalArgumentException.class,
        () -> NodeStyle.builder().fillColor(null).buildOverrides());
    assertThrows(IllegalArgumentException.class,
        () -> NodeStyle.builder().arcSize(101).buildOverrides());

    var group = GroupStyle.builder().fontColor(null);
    assertThrows(IllegalArgumentException.class, group::buildOverrides);
    assertThrows(IllegalArgumentException.class,
        () -> GroupStyle.builder().headerHeight(-1).buildOverrides());

    var edge = EdgeStyle.builder().jumpStyle(null);
    assertThrows(IllegalArgumentException.class, edge::buildOverrides);
    assertThrows(IllegalArgumentException.class,
        () -> EdgeStyle.builder().startArrow(null).buildOverrides());
    assertThrows(IllegalArgumentException.class,
        () -> EdgeStyle.builder().endArrow(null).buildOverrides());
    assertThrows(IllegalArgumentException.class,
        () -> EdgeStyle.builder().jumpSize(Double.NaN).buildOverrides());
    assertThrows(IllegalArgumentException.class,
        () -> EdgeStyle.builder().endSize(-1).buildOverrides());
    assertThrows(IllegalArgumentException.class,
        () -> EdgeStyle.builder().arcSize(-1).buildOverrides());
  }
}
