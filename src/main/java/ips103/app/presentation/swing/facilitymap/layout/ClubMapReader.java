package ips103.app.presentation.swing.facilitymap.layout;

import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * Reads a club map from its XML definition, checked against its schema. The plans
 * it names are read too, and must fill the canvas the definition declares.
 */
public final class ClubMapReader {

    /** The namespace of a club map definition. */
    public static final String NAMESPACE = "urn:ips103:club-map:1";
    /** Where the schema of a definition is, on the class path. */
    public static final String SCHEMA = "/map/club-map.xsd";

    private ClubMapReader() {
    }

    /**
     * Reads a club map.
     *
     * @param definition where the XML definition is; the plans are relative to it.
     * @return the club map.
     * @throws ClubMapException if the definition or a plan cannot be read, breaks
     *                          the schema or does not fill the canvas.
     */
    public static ClubMap read(URL definition) {
        assert definition != null : "the definition cannot be null";
        Element root = parse(definition).getDocumentElement();
        int width = Integer.parseInt(root.getAttribute("width"));
        int height = Integer.parseInt(root.getAttribute("height"));

        Optional<MapBackground> light = Optional.empty();
        Optional<MapBackground> dark = Optional.empty();
        for (Element background : children(root, "background")) {
            MapBackground plan = background(resolve(definition, background.getAttribute("src")), width, height);
            if ("dark".equals(background.getAttribute("theme")))
                dark = Optional.of(plan);
            else
                light = Optional.of(plan);
        }
        if (light.isEmpty())
            throw new ClubMapException(ClubMapException.Problem.INVALID, Optional.empty(),
                    "a light background is needed", null);

        List<MapFacility> facilities = new ArrayList<>();
        for (Element facility : children(root, "facility"))
            facilities.add(facility(facility));
        return new ClubMap(width, height, light.get(), dark, facilities);
    }

    /** Parses the definition and checks it against the schema, failing on the first error. */
    private static Document parse(URL definition) {
        try (InputStream in = definition.openStream()) {
            DocumentBuilder builder = factory().newDocumentBuilder();
            builder.setErrorHandler(new FailFast());
            return builder.parse(in, definition.toExternalForm());
        } catch (SAXParseException error) {
            throw new ClubMapException(ClubMapException.Problem.INVALID,
                    error.getLineNumber() > 0 ? Optional.of(error.getLineNumber()) : Optional.empty(),
                    error.getMessage(), error);
        } catch (SAXException | ParserConfigurationException error) {
            throw new ClubMapException(ClubMapException.Problem.INVALID, Optional.empty(), error.getMessage(), error);
        } catch (IOException error) {
            throw new ClubMapException(ClubMapException.Problem.NOT_FOUND, Optional.empty(),
                    definition.toExternalForm(), error);
        }
    }

    /**
     * A parser that validates against the schema and never reaches outside the file:
     * no document type, no external entity, no external schema.
     */
    private static DocumentBuilderFactory factory() throws SAXException, ParserConfigurationException {
        SchemaFactory schemas = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
        schemas.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        schemas.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        URL schemaFile = ClubMapReader.class.getResource(SCHEMA);
        if (schemaFile == null)
            throw new SAXException("the schema " + SCHEMA + " is missing");
        Schema schema = schemas.newSchema(schemaFile);

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setSchema(schema);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setIgnoringElementContentWhitespace(true);
        return factory;
    }

    /** Turns warnings into nothing and every error into a failure. */
    private static final class FailFast implements ErrorHandler {
        @Override
        public void warning(SAXParseException exception) {
            // A warning does not stop the map.
        }

        @Override
        public void error(SAXParseException exception) throws SAXException {
            throw exception;
        }

        @Override
        public void fatalError(SAXParseException exception) throws SAXException {
            throw exception;
        }
    }

    /** Reads a plan by the extension of its file. */
    private static MapBackground background(URL source, int width, int height) {
        String path = source.getPath().toLowerCase(Locale.ROOT);
        return path.endsWith(".svg") ? SvgBackground.load(source, width, height)
                : RasterBackground.load(source, width, height);
    }

    private static URL resolve(URL definition, String source) {
        try {
            return new URL(definition, source);
        } catch (MalformedURLException error) {
            throw new ClubMapException(ClubMapException.Problem.IMAGE, Optional.empty(), source, error);
        }
    }

    private static MapFacility facility(Element element) {
        Area area = new Area();
        Point2D label = null;
        for (Element child : children(element, null)) {
            switch (child.getLocalName()) {
                case "polygon" -> area.add(new Area(polygon(child.getAttribute("points"))));
                case "rect" -> area.add(new Area(new Rectangle2D.Double(number(child, "x"), number(child, "y"),
                        number(child, "width"), number(child, "height"))));
                case "label" -> label = new Point2D.Double(number(child, "x"), number(child, "y"));
                default -> throw new ClubMapException(ClubMapException.Problem.INVALID, Optional.empty(),
                        "unknown element " + child.getLocalName(), null);
            }
        }
        assert label != null : "the schema requires a label";
        return new MapFacility(element.getAttribute("code"), area, label);
    }

    /** A closed polygon from the points of an SVG polygon: x,y pairs apart by spaces. */
    static Path2D polygon(String points) {
        Path2D.Double path = new Path2D.Double();
        String[] pairs = points.strip().split("\\s+");
        for (int index = 0; index < pairs.length; index++) {
            String[] xy = pairs[index].split(",");
            double x = Double.parseDouble(xy[0]);
            double y = Double.parseDouble(xy[1]);
            if (index == 0)
                path.moveTo(x, y);
            else
                path.lineTo(x, y);
        }
        path.closePath();
        return path;
    }

    private static double number(Element element, String attribute) {
        return Double.parseDouble(element.getAttribute(attribute));
    }

    /** The child elements of the namespace, all of them or those with a name. */
    private static List<Element> children(Element parent, String name) {
        List<Element> found = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling())
            if (node instanceof Element element && NAMESPACE.equals(element.getNamespaceURI())
                    && (name == null || name.equals(element.getLocalName())))
                found.add(element);
        return found;
    }
}
