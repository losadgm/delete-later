package ips103.app.presentation.swing.facilitymap.layout;

import java.awt.Graphics2D;

/**
 * The plan of the club, painted to fill the canvas exactly.
 */
public interface MapBackground {

    /**
     * Paints the plan over the rectangle from the origin to the size of the canvas,
     * in the units the graphics are transformed to.
     *
     * @param graphics where to paint, already transformed to the canvas.
     * @param width    the width of the canvas.
     * @param height   the height of the canvas.
     */
    void paint(Graphics2D graphics, double width, double height);
}
