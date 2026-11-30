package ips103.app.presentation.swing.facilitymap.layout;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Optional;

import javax.imageio.ImageIO;

/**
 * A plan made of pixels. It may be larger than the canvas, to stay sharp, but it
 * keeps its proportions: it is scaled to the canvas, never stretched.
 */
final class RasterBackground implements MapBackground {

    /** How far the proportions of the image may be from those of the canvas. */
    static final double RATIO_TOLERANCE = 0.005;

    private final BufferedImage image;

    private RasterBackground(BufferedImage image) {
        this.image = image;
    }

    /**
     * Reads a plan and checks that it has the proportions of the canvas.
     *
     * @param source where the plan is.
     * @param width  the width of the canvas.
     * @param height the height of the canvas.
     * @return the plan.
     * @throws ClubMapException if it cannot be read or its proportions are others.
     */
    static RasterBackground load(URL source, int width, int height) {
        BufferedImage image;
        try (InputStream in = source.openStream()) {
            image = ImageIO.read(in);
        } catch (IOException error) {
            throw new ClubMapException(ClubMapException.Problem.IMAGE, Optional.empty(), source.toString(), error);
        }
        if (image == null)
            throw new ClubMapException(ClubMapException.Problem.IMAGE, Optional.empty(), source.toString(), null);
        double expected = (double) width / height;
        double actual = (double) image.getWidth() / image.getHeight();
        if (Math.abs(actual - expected) / expected > RATIO_TOLERANCE)
            throw new ClubMapException(ClubMapException.Problem.RATIO, Optional.empty(),
                    source + ": " + image.getWidth() + "x" + image.getHeight() + ", not like " + width + "x" + height,
                    null);
        return new RasterBackground(image);
    }

    /** {@inheritDoc} */
    @Override
    public void paint(Graphics2D graphics, double width, double height) {
        Object before = graphics.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.drawImage(image, 0, 0, (int) Math.round(width), (int) Math.round(height), null);
        if (before != null)
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, before);
    }
}
