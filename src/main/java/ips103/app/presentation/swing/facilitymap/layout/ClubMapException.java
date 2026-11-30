package ips103.app.presentation.swing.facilitymap.layout;

import java.util.Optional;

/**
 * A club map that cannot be read: what is wrong, as a code the window translates,
 * where, and the detail the parser gave.
 */
public class ClubMapException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** What can be wrong with a club map. */
    public enum Problem {
        /** The file does not exist or cannot be opened. */
        NOT_FOUND,
        /** The file breaks the schema or is not XML. */
        INVALID,
        /** A plan cannot be read. */
        IMAGE,
        /** The view box of an SVG plan is not the canvas. */
        VIEW_BOX,
        /** The proportions of a PNG plan are not those of the canvas. */
        RATIO
    }

    private final Problem problem;
    private final transient Optional<Integer> line;

    /**
     * Creates the exception.
     *
     * @param problem what is wrong.
     * @param line    the line of the definition it is on, when the parser knows it.
     * @param detail  what the parser or the check found, for the log and the window.
     * @param cause   the failure underneath, or {@code null} when there is none.
     */
    public ClubMapException(Problem problem, Optional<Integer> line, String detail, Throwable cause) {
        super(detail, cause);
        assert problem != null && line != null : "the problem and the line are needed";
        this.problem = problem;
        this.line = line;
    }

    /** @return what is wrong. */
    public Problem problem() {
        return problem;
    }

    /** @return the line of the definition it is on, when known. */
    public Optional<Integer> line() {
        return line;
    }
}
