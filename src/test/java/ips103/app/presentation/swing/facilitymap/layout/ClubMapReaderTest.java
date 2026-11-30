package ips103.app.presentation.swing.facilitymap.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ips103.app.presentation.swing.facilitymap.layout.ClubMapException.Problem;

/**
 * Tests of the reader of club maps, over definitions written for each case.
 */
class ClubMapReaderTest {

    private static final String SVG = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 100">
              <rect x="0" y="0" width="200" height="100" fill="#eeeeee"/>
            </svg>
            """;

    @TempDir
    Path folder;

    @Test
    void readsAMapWithAnSvgPlan() throws IOException {
        file("plan.svg", SVG);

        ClubMap map = read(definition("""
                <background src="plan.svg"/>
                <facility code="gym">
                  <polygon points="10,10 90,10 90,90 10,90"/>
                  <label x="50" y="50"/>
                </facility>
                """));

        assertEquals(200, map.width());
        assertEquals(100, map.height());
        assertEquals("gym", map.facilities().get(0).code());
        assertTrue(map.facilityAt(new Point2D.Double(50, 50)).isPresent());
        assertTrue(map.facilityAt(new Point2D.Double(150, 50)).isEmpty());
        assertEquals(new Point2D.Double(50, 50), map.facility("gym").orElseThrow().label());
    }

    @Test
    void usesTheDarkPlanInADarkTheme() throws IOException {
        file("plan.svg", SVG);
        file("dark.svg", SVG);

        ClubMap map = read(definition("""
                <background src="plan.svg"/>
                <background src="dark.svg" theme="dark"/>
                """));

        assertFalse(map.background(false) == map.background(true));
    }

    @Test
    void joinsTheShapesOfAFacility() throws IOException {
        file("plan.svg", SVG);

        MapFacility court = read(definition("""
                <background src="plan.svg"/>
                <facility code="padel-court">
                  <rect x="0" y="0" width="40" height="40"/>
                  <rect x="100" y="0" width="40" height="40"/>
                  <label x="20" y="20"/>
                </facility>
                """)).facilities().get(0);

        assertTrue(court.contains(new Point2D.Double(20, 20)));
        assertTrue(court.contains(new Point2D.Double(120, 20)));
        assertFalse(court.contains(new Point2D.Double(70, 20)), "the space between both is not the court");
    }

    @Test
    void refusesTheSameFacilityTwice() throws IOException {
        file("plan.svg", SVG);
        String gym = """
                <facility code="gym">
                  <rect x="0" y="0" width="10" height="10"/>
                  <label x="5" y="5"/>
                </facility>
                """;

        ClubMapException error = assertThrows(ClubMapException.class,
                () -> read(definition("<background src=\"plan.svg\"/>" + gym + gym)));

        assertEquals(Problem.INVALID, error.problem());
    }

    @Test
    void refusesAFacilityWithoutALabelOrAnUnknownElement() throws IOException {
        file("plan.svg", SVG);

        assertEquals(Problem.INVALID, assertThrows(ClubMapException.class, () -> read(definition("""
                <background src="plan.svg"/>
                <facility code="gym"><rect x="0" y="0" width="10" height="10"/></facility>
                """))).problem());
        assertEquals(Problem.INVALID, assertThrows(ClubMapException.class, () -> read(definition("""
                <background src="plan.svg"/>
                <facility code="gym"><circle r="4"/><label x="5" y="5"/></facility>
                """))).problem());
    }

    @Test
    void refusesAnSvgPlanOfAnotherViewBox() throws IOException {
        file("plan.svg", SVG.replace("0 0 200 100", "0 0 201 100"));

        assertEquals(Problem.VIEW_BOX,
                assertThrows(ClubMapException.class, () -> read(definition("<background src=\"plan.svg\"/>")))
                        .problem());
    }

    @Test
    void refusesADefinitionThatDoesNotExist() {
        assertEquals(Problem.NOT_FOUND, assertThrows(ClubMapException.class,
                () -> ClubMapReader.read(url(folder.resolve("nothing.xml")))).problem());
    }

    @Test
    void resolvesAPathOfOneselfOrTheDefaultMap() throws IOException {
        file("plan.svg", SVG);
        Path xml = definition("<background src=\"plan.svg\"/>");

        assertEquals(url(xml), MapSource.resolve(xml.toString()));
        assertTrue(MapSource.resolve(" ").toExternalForm().endsWith(MapSource.DEFAULT));
    }

    private ClubMap read(Path definition) {
        return ClubMapReader.read(url(definition));
    }

    private Path definition(String content) throws IOException {
        return file("map.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<clubMap xmlns=\"urn:ips103:club-map:1\" width=\"200\" height=\"100\">\n" + content
                + "</clubMap>\n");
    }

    private Path file(String name, String content) throws IOException {
        return Files.writeString(folder.resolve(name), content, StandardCharsets.UTF_8);
    }

    private void png(String name, int width, int height) throws IOException {
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png",
                folder.resolve(name).toFile());
    }

    private static URL url(Path path) {
        try {
            return path.toUri().toURL();
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
    }
}
