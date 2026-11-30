package ips103.app.presentation.swing.facilitymap.layout;

import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Path;
import java.util.Optional;

import ips103.app.AppProperties;

/**
 * Where the club map is: the file the configuration names, or the plan of the
 * club that ships with the application.
 */
public final class MapSource {

    /** The key of the configuration that names a club map of one's own. */
    public static final String PROPERTY = "map.definition";
    /** The club map that ships with the application, on the class path. */
    public static final String DEFAULT = "/map/club-map.xml";

    private MapSource() {
    }

    /**
     * Returns where the club map is.
     *
     * @return the file of {@value #PROPERTY}, or the default map when it is blank.
     * @throws ClubMapException if the file named cannot be turned into a location or
     *                          the default map is missing.
     */
    public static URL resolve() {
        return resolve(AppProperties.get(PROPERTY));
    }

    /**
     * Returns where a club map is.
     *
     * @param configured the path of a definition on disk, or blank for the default.
     * @return where the definition is.
     * @throws ClubMapException if the path cannot be turned into a location or the
     *                          default map is missing.
     */
    public static URL resolve(String configured) {
        assert configured != null : "the configured path cannot be null";
        if (configured.isBlank()) {
            URL bundled = MapSource.class.getResource(DEFAULT);
            if (bundled == null)
                throw new ClubMapException(ClubMapException.Problem.NOT_FOUND, Optional.empty(), DEFAULT, null);
            return bundled;
        }
        try {
            return Path.of(configured.strip()).toAbsolutePath().toUri().toURL();
        } catch (MalformedURLException | RuntimeException error) {
            throw new ClubMapException(ClubMapException.Problem.NOT_FOUND, Optional.empty(), configured, error);
        }
    }
}
