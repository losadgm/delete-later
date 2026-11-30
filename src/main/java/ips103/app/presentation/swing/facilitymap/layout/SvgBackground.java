package ips103.app.presentation.swing.facilitymap.layout;

import java.awt.Graphics2D;
import java.net.URL;
import java.util.Optional;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.parser.SVGLoader;
import com.github.weisj.jsvg.view.ViewBox;

/** A vector plan: sharp at any size. Its view box must be the canvas. */
final class SvgBackground implements MapBackground {

    private final SVGDocument document;

    private SvgBackground(SVGDocument document) {
        this.document = document;
    }

    /**
     * Reads a plan and checks that its view box is the canvas.
     *
     * @param source where the plan is.
     * @param width  the width of the canvas.
     * @param height the height of the canvas.
     * @return the plan.
     * @throws ClubMapException if it cannot be read or its view box is another.
     */
    static SvgBackground load(URL source, int width, int height) {
        SVGDocument document;
        try {
            document = new SVGLoader().load(source);
        } catch (RuntimeException error) {
            throw new ClubMapException(ClubMapException.Problem.IMAGE, Optional.empty(), source.toString(), error);
        }
        if (document == null)
            throw new ClubMapException(ClubMapException.Problem.IMAGE, Optional.empty(), source.toString(), null);
        ViewBox box = document.viewBox();
        if (box.getX() != 0 || box.getY() != 0 || box.getWidth() != width || box.getHeight() != height)
            throw new ClubMapException(ClubMapException.Problem.VIEW_BOX, Optional.empty(),
                    source + ": " + box.getWidth() + "x" + box.getHeight() + " at " + box.getX() + "," + box.getY()
                            + ", not 0,0 " + width + "x" + height,
                    null);
        return new SvgBackground(document);
    }

    /** {@inheritDoc} */
    @Override
    public void paint(Graphics2D graphics, double width, double height) {
        document.render(null, graphics, new ViewBox(0, 0, (float) width, (float) height));
    }
}
