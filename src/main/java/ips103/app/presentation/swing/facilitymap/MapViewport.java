package ips103.app.presentation.swing.facilitymap;

import java.awt.geom.AffineTransform;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Point2D;
import java.util.Optional;

/**
 * How the canvas of the club map fits a component: one uniform scale and the shift
 * that centres it. The plan and the shapes are painted with this same transform and
 * the pointer is read back with its inverse, so what is seen is what is clicked.
 *
 * @param canvasWidth     the width of the canvas, in its own units.
 * @param canvasHeight    the height of the canvas.
 * @param componentWidth  the width of the component, in pixels.
 * @param componentHeight the height of the component.
 */
public record MapViewport(double canvasWidth, double canvasHeight, double componentWidth, double componentHeight) {

    /** Checks that the canvas has a size; a component may still have none. */
    public MapViewport {
        assert canvasWidth > 0 && canvasHeight > 0 : "the canvas has a size";
    }

    /** @return how many pixels a unit of the canvas takes, the same across and down. */
    public double scale() {
        if (componentWidth <= 0 || componentHeight <= 0)
            return 0;
        return Math.min(componentWidth / canvasWidth, componentHeight / canvasHeight);
    }

    /**
     * Returns the transform from the canvas to the component: the canvas scaled to
     * fit whole and centred, with bands on the sides it does not fill.
     *
     * @return the transform.
     */
    public AffineTransform transform() {
        double scale = scale();
        AffineTransform transform = AffineTransform.getTranslateInstance(
                (componentWidth - canvasWidth * scale) / 2, (componentHeight - canvasHeight * scale) / 2);
        transform.scale(scale, scale);
        return transform;
    }

    /**
     * Returns the point of the canvas under a point of the component.
     *
     * @param point a point of the component, in pixels.
     * @return the point of the canvas, or empty while the component has no size.
     */
    public Optional<Point2D> toCanvas(Point2D point) {
        assert point != null : "the point cannot be null";
        try {
            return Optional.of(transform().inverseTransform(point, null));
        } catch (NoninvertibleTransformException noSize) {
            return Optional.empty();
        }
    }

    /**
     * Returns the point of the component over a point of the canvas.
     *
     * @param point a point of the canvas.
     * @return the point of the component, in pixels.
     */
    public Point2D toComponent(Point2D point) {
        assert point != null : "the point cannot be null";
        return transform().transform(point, null);
    }
}
