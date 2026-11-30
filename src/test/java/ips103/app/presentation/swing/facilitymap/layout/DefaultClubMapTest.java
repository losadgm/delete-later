package ips103.app.presentation.swing.facilitymap.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Rectangle2D;
import java.io.InputStream;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * Checks that the club map that ships with the application lies exactly on its
 * plans: every shape of the definition is the shape the plans draw for it.
 */
class DefaultClubMapTest {

    /** How far a shape may be from the drawing, in units of the canvas. */
    private static final double TOLERANCE = 1;

    private final ClubMap map = ClubMapReader.read(MapSource.resolve(""));

    @Test
    void keepsEveryShapeInsideTheCanvasWithItsLabel() {
        Rectangle2D canvas = new Rectangle2D.Double(0, 0, map.width(), map.height());
        for (MapFacility facility : map.facilities()) {
            assertTrue(canvas.contains(facility.bounds()), facility.code() + " is inside the canvas");
            assertTrue(facility.contains(facility.label()), "the label of " + facility.code() + " is on it");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = { "/map/club-map.svg", "/map/club-map-dark.svg" })
    void drawsEachFacilityWhereItsShapeIs(String plan) throws Exception {
        Document svg = svg(plan);
        for (MapFacility facility : map.facilities()) {
            Element drawn = svg.getElementById(facility.code());
            assertTrue(drawn != null, plan + " draws " + facility.code() + " with that id");
            Rectangle2D expected = facility.bounds();
            Rectangle2D actual = boundsOf(drawn);
            assertEquals(expected.getMinX(), actual.getMinX(), TOLERANCE, facility.code() + " left");
            assertEquals(expected.getMinY(), actual.getMinY(), TOLERANCE, facility.code() + " top");
            assertEquals(expected.getMaxX(), actual.getMaxX(), TOLERANCE, facility.code() + " right");
            assertEquals(expected.getMaxY(), actual.getMaxY(), TOLERANCE, facility.code() + " bottom");
        }
    }

    /** Reads a plan as XML, with its {@code id} attributes as ids. */
    private static Document svg(String plan) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        try (InputStream in = DefaultClubMapTest.class.getResourceAsStream(plan)) {
            Document document = factory.newDocumentBuilder().parse(in);
            markIds(document.getDocumentElement());
            return document;
        }
    }

    private static void markIds(Element element) {
        if (element.hasAttribute("id"))
            element.setIdAttribute("id", true);
        for (var node = element.getFirstChild(); node != null; node = node.getNextSibling())
            if (node instanceof Element child)
                markIds(child);
    }

    /** The bounds of a rectangle or a polygon of a plan. */
    private static Rectangle2D boundsOf(Element drawn) {
        return switch (drawn.getLocalName()) {
            case "rect" -> new Rectangle2D.Double(number(drawn, "x"), number(drawn, "y"), number(drawn, "width"),
                    number(drawn, "height"));
            case "polygon" -> ClubMapReader.polygon(drawn.getAttribute("points")).getBounds2D();
            default -> throw new AssertionError("a facility is drawn as a rect or a polygon: " + drawn.getLocalName());
        };
    }

    private static double number(Element element, String attribute) {
        return Double.parseDouble(element.getAttribute(attribute));
    }
}
