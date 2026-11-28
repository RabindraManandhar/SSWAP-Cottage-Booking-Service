package fi.jyu.ties4520.cottage.mediator;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpTimeoutException;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.apache.jena.datatypes.xsd.XSDDatatype;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.rdf.model.Property;
import org.apache.jena.rdf.model.RDFNode;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.rdf.model.ResourceFactory;
import org.apache.jena.rdf.model.Statement;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.riot.RiotException;
import org.apache.jena.vocabulary.RDF;

/**
 * Performs the SSWAP Mediator exchange:
 * GET RDG -> fill input values and create RIG -> POST RIG -> parse RRG.
 */
public class SswapMediator {

    private static final String SSWAP_NS = "http://sswapmeet.sswap.info/sswap/";
    private static final Resource SSWAP_SUBJECT =
            ResourceFactory.createResource(SSWAP_NS + "Subject");
    private static final Resource SSWAP_OBJECT =
            ResourceFactory.createResource(SSWAP_NS + "Object");
    private static final Property SSWAP_MAPS_TO =
            ResourceFactory.createProperty(SSWAP_NS, "mapsTo");

    private static final int MAX_RDF_BYTES = 5 * 1024 * 1024;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    private final HttpClient httpClient;

    public SswapMediator() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /** Invokes the remote service and returns the suggestions contained in its RRG. */
    public List<BookingSuggestion> invoke(String serviceUrl, BookingSearchInput input)
            throws MediatorException {
        URI endpoint = validateServiceUri(serviceUrl);

        Model rdg = getRemoteRdg(endpoint);
        Model rig = null;
        Model rrg = null;
        try {
            rig = createRig(rdg, input);
            byte[] rigBytes = serializeRdfXml(rig);
            rrg = postRig(endpoint, rigBytes);
            return readSuggestions(rrg);
        } finally {
            rdg.close();
            // createRig edits the RDG model in place, so rig and rdg are the same model.
            if (rrg != null) {
                rrg.close();
            }
        }
    }

    private Model getRemoteRdg(URI endpoint) throws MediatorException {
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/rdf+xml")
                .GET()
                .build();

        HttpResponse<InputStream> response = send(request, "GET RDG");
        byte[] body = readLimitedBody(response, "RDG");
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw upstreamStatusError("GET RDG", response.statusCode(), body);
        }
        return parseRemoteGraph(body, response.headers().firstValue("Content-Type").orElse(""),
                endpoint, "RDG");
    }

    private Model postRig(URI endpoint, byte[] rigBytes) throws MediatorException {
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/rdf+xml; charset=UTF-8")
                .header("Accept", "application/rdf+xml")
                .POST(HttpRequest.BodyPublishers.ofByteArray(rigBytes))
                .build();

        HttpResponse<InputStream> response = send(request, "POST RIG");
        byte[] body = readLimitedBody(response, "RRG");
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw upstreamStatusError("POST RIG", response.statusCode(), body);
        }
        return parseRemoteGraph(body, response.headers().firstValue("Content-Type").orElse(""),
                endpoint, "RRG");
    }

    private HttpResponse<InputStream> send(HttpRequest request, String operation)
            throws MediatorException {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (HttpTimeoutException e) {
            throw new MediatorException(504,
                    "The remote SSWAP service timed out during " + operation + ".", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MediatorException(504,
                    "The remote SSWAP service request was interrupted during " + operation + ".", e);
        } catch (IOException e) {
            throw new MediatorException(502,
                    "Could not reach the remote SSWAP service during " + operation + ". Check the service URL and server status.",
                    e);
        }
    }

    private static byte[] readLimitedBody(HttpResponse<InputStream> response, String label)
            throws MediatorException {
        try (InputStream body = response.body()) {
            byte[] bytes = body.readNBytes(MAX_RDF_BYTES + 1);
            if (bytes.length > MAX_RDF_BYTES) {
                throw new MediatorException(502,
                        "The remote service returned an " + label + " larger than 5 MB.");
            }
            return bytes;
        } catch (IOException e) {
            throw new MediatorException(502,
                    "Could not read the remote service's " + label + " response.", e);
        }
    }

    private static MediatorException upstreamStatusError(String operation, int status, byte[] body) {
        String detail = new String(body, java.nio.charset.StandardCharsets.UTF_8).trim();
        if (detail.length() > 350) {
            detail = detail.substring(0, 350) + "…";
        }
        String message = "Remote service returned HTTP " + status + " during " + operation + ".";
        if (!detail.isEmpty()) {
            message += " Response: " + detail;
        }
        return new MediatorException(502, message);
    }

    private static Model parseRemoteGraph(byte[] body, String contentType, URI base, String label)
            throws MediatorException {
        Model model = ModelFactory.createDefaultModel();
        try {
            RDFDataMgr.read(model, new ByteArrayInputStream(body), base.toString(),
                    languageFor(contentType));
            return model;
        } catch (RuntimeException e) {
            model.close();
            if (e instanceof RiotException || e instanceof IllegalArgumentException) {
                throw new MediatorException(502,
                        "The remote service returned an invalid or unsupported RDF " + label + ".", e);
            }
            throw e;
        }
    }

    private static Lang languageFor(String contentType) {
        String mediaType = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (mediaType.contains("text/turtle") || mediaType.contains("application/x-turtle")) {
            return Lang.TURTLE;
        }
        if (mediaType.contains("n-triples") || mediaType.contains("ntriples")) {
            return Lang.NTRIPLES;
        }
        // The Cottage Booking service's default response is RDF/XML. Treat
        // application/xml and unspecified media types as RDF/XML as well.
        return Lang.RDFXML;
    }

    private static Model createRig(Model rdg, BookingSearchInput input) throws MediatorException {
        try {
            List<Resource> subjects = rdg.listResourcesWithProperty(RDF.type, SSWAP_SUBJECT).toList();
            if (subjects.size() != 1) {
                throw new IllegalArgumentException(
                        "The RDG must describe exactly one sswap:Subject mapping.");
            }

            Resource subject = subjects.get(0);
            if (!subject.hasProperty(SSWAP_MAPS_TO)) {
                throw new IllegalArgumentException(
                        "The RDG subject mapping is missing sswap:mapsTo.");
            }

            setString(rdg, subject, "bookerName", input.bookerName());
            setInteger(rdg, subject, "requiredPlaces", input.requiredPlaces());
            setInteger(rdg, subject, "requiredBedrooms", input.requiredBedrooms());
            setInteger(rdg, subject, "maxDistanceFromLake", input.maxDistanceFromLake());
            setString(rdg, subject, "requiredCity", input.requiredCity());
            setInteger(rdg, subject, "maxDistanceToCity", input.maxDistanceToCity());
            setInteger(rdg, subject, "requiredDays", input.requiredDays());
            setString(rdg, subject, "startingDay", input.formattedStartingDay());
            setInteger(rdg, subject, "maxStartShift", input.maxStartShift());
            return rdg;
        } catch (RuntimeException e) {
            throw new MediatorException(502,
                    "The remote RDG does not contain the expected Cottage Booking input mapping.", e);
        }
    }

    private static void setString(Model model, Resource subject, String localName, String value) {
        Property property = findSubjectProperty(subject, localName);
        model.removeAll(subject, property, null);
        subject.addProperty(property, model.createLiteral(value));
    }

    private static void setInteger(Model model, Resource subject, String localName, int value) {
        Property property = findSubjectProperty(subject, localName);
        model.removeAll(subject, property, null);
        subject.addProperty(property,
                model.createTypedLiteral(Integer.toString(value), XSDDatatype.XSDinteger));
    }

    private static Property findSubjectProperty(Resource subject, String localName) {
        List<Property> matches = new ArrayList<>();
        for (Statement statement : subject.listProperties().toList()) {
            Property predicate = statement.getPredicate();
            if (localName.equals(predicate.getLocalName()) && !matches.contains(predicate)) {
                matches.add(predicate);
            }
        }
        if (matches.size() != 1) {
            throw new IllegalArgumentException(
                    "Expected exactly one RDG input property named " + localName + ".");
        }
        return matches.get(0);
    }

    private static byte[] serializeRdfXml(Model model) throws MediatorException {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            RDFDataMgr.write(output, model, Lang.RDFXML);
            return output.toByteArray();
        } catch (RuntimeException e) {
            throw new MediatorException(502, "Could not create the SSWAP RIG RDF/XML graph.", e);
        }
    }

    private static List<BookingSuggestion> readSuggestions(Model rrg) throws MediatorException {
        try {
            List<Resource> outputResources = rrg
                    .listResourcesWithProperty(RDF.type, SSWAP_OBJECT).toList();
            List<BookingSuggestion> suggestions = new ArrayList<>();
            for (Resource output : outputResources) {
                // Ignore non-booking objects, but do not mistake the RDG's
                // empty output template for an actual response suggestion.
                if (!hasLocalProperty(output, "bookingNumber")) {
                    continue;
                }
                suggestions.add(new BookingSuggestion(
                        requiredString(output, "bookerName"),
                        requiredString(output, "bookingNumber"),
                        requiredString(output, "cottageAddress"),
                        requiredString(output, "cottageImage"),
                        requiredInteger(output, "actualCapacity"),
                        requiredInteger(output, "actualBedrooms"),
                        requiredInteger(output, "actualDistanceFromLake"),
                        requiredString(output, "nearestCityName"),
                        requiredInteger(output, "actualDistanceToCity"),
                        requiredString(output, "bookingStart"),
                        requiredString(output, "bookingEnd"),
                        requiredResourceUri(output, "suggestedCottage")));
            }
            suggestions.sort(Comparator
                    .comparing((BookingSuggestion suggestion) ->
                            BookingSearchInput.parseStartingDay(suggestion.bookingStart()))
                    .thenComparing(BookingSuggestion::cottageAddress));
            return List.copyOf(suggestions);
        } catch (RuntimeException e) {
            throw new MediatorException(502,
                    "The remote service returned an RRG that does not match the Cottage Booking response format.",
                    e);
        }
    }

    private static boolean hasLocalProperty(Resource resource, String localName) {
        for (Statement statement : resource.listProperties().toList()) {
            if (localName.equals(statement.getPredicate().getLocalName())) {
                return true;
            }
        }
        return false;
    }

    private static RDFNode requiredNode(Resource resource, String localName) {
        List<RDFNode> matches = new ArrayList<>();
        for (Statement statement : resource.listProperties().toList()) {
            if (localName.equals(statement.getPredicate().getLocalName())) {
                matches.add(statement.getObject());
            }
        }
        if (matches.size() != 1) {
            throw new IllegalArgumentException(
                    "Expected exactly one RRG value for " + localName + ".");
        }
        return matches.get(0);
    }

    private static String requiredString(Resource resource, String localName) {
        RDFNode node = requiredNode(resource, localName);
        if (!node.isLiteral()) {
            throw new IllegalArgumentException("RRG value " + localName + " must be a literal.");
        }
        return node.asLiteral().getLexicalForm();
    }

    private static int requiredInteger(Resource resource, String localName) {
        RDFNode node = requiredNode(resource, localName);
        if (!node.isLiteral()) {
            throw new IllegalArgumentException("RRG value " + localName + " must be an integer literal.");
        }
        return node.asLiteral().getInt();
    }

    private static String requiredResourceUri(Resource resource, String localName) {
        RDFNode node = requiredNode(resource, localName);
        if (!node.isURIResource()) {
            throw new IllegalArgumentException("RRG value " + localName + " must be a URI resource.");
        }
        return node.asResource().getURI();
    }

    private static URI validateServiceUri(String serviceUrl) throws MediatorException {
        if (serviceUrl == null || serviceUrl.isBlank()) {
            throw new MediatorException(400, "serviceUrl is required.");
        }
        try {
            URI uri = URI.create(serviceUrl.trim());
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http")
                    || scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null || uri.getUserInfo() != null
                    || uri.getFragment() != null) {
                throw new IllegalArgumentException("Only absolute HTTP or HTTPS service URLs are supported.");
            }
            return uri;
        } catch (IllegalArgumentException e) {
            throw new MediatorException(400,
                    "Invalid serviceUrl. Enter the full HTTP/HTTPS URL of the SSWAP endpoint.", e);
        }
    }
}
