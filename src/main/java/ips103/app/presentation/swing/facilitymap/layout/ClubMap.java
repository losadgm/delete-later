package ips103.app.presentation.swing.facilitymap.layout;

import java.awt.geom.Point2D;
import java.util.List;
import java.util.Optional;

/**
 * The club map: the size of its canvas, its plan for each theme and where each
 * facility is on it.
 *
 * @param width      the width of the canvas, in its own units.
 * @param height     the height of the canvas.
 * @param light      the plan for a light theme, which a dark theme also uses when
 *                   it has none of its own.
 * @param dark       the plan for a dark theme, when there is one.
 * @param facilities where each facility is, in the order of the definition.
 */
public record ClubMap(int width, int height, MapBackground light, Optional<MapBackground> dark,
        List<MapFacility> facilities) {

    /** Copies the facilities and checks that nothing is missing. */
    public ClubMap {
        assert width > 0 && height > 0 : "the canvas has a size";
        assert light != null && dark != null : "the light plan is needed";
        facilities = List.copyOf(facilities);
    }

    /**
     * Returns the plan for a theme.
     *
     * @param darkTheme whether the theme in use is dark.
     * @return its own plan, or the light one when a dark theme has none.
     */
    public MapBackground background(boolean darkTheme) {
        return darkTheme ? dark.orElse(light) : light;
    }

    /**
     * Returns where a facility is.
     *
     * @param code the code of the facility.
     * @return its place, or empty when the map does not show it.
     */
    public Optional<MapFacility> facility(String code) {
        return facilities.stream().filter(facility -> facility.code().equals(code)).findFirst();
    }

    /**
     * Returns the facility under a point of the canvas.
     *
     * @param point a point in the units of the canvas.
     * @return the facility there, or empty when the point falls on none.
     */
    public Optional<MapFacility> facilityAt(Point2D point) {
        return facilities.stream().filter(facility -> facility.contains(point)).findFirst();
    }
}
