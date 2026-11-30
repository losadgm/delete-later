package ips103.app.presentation.swing.facilitymap.layout;

import java.awt.geom.Area;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * Where a facility is on the club map, in the units of the canvas.
 *
 * @param code  the code of the facility, {@code Facilities.code}.
 * @param area  its shapes, joined.
 * @param label where its label goes.
 */
public record MapFacility(String code, Area area, Point2D label) {

    /** Keeps its own copies, so nobody changes the shape from outside. */
    public MapFacility {
        assert code != null && area != null && label != null : "the facility is whole";
        area = new Area(area);
        label = (Point2D) label.clone();
    }

    /** @return a copy of its shapes, joined. */
    @Override
    public Area area() {
        return new Area(area);
    }

    /** @return a copy of where its label goes. */
    @Override
    public Point2D label() {
        return (Point2D) label.clone();
    }

    /**
     * Returns whether a point of the canvas falls on the facility.
     *
     * @param point a point in the units of the canvas.
     * @return whether it is inside one of its shapes.
     */
    public boolean contains(Point2D point) {
        return area.contains(point);
    }

    /** @return the smallest rectangle that holds its shapes. */
    public Rectangle2D bounds() {
        return area.getBounds2D();
    }
}
