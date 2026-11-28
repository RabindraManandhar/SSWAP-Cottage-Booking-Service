package fi.jyu.ties4520.cottage.sswap;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFDataMgr;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Step 1: The SSWAP resource description (RDG), served using HTTP GET.
 * The RDF source is maintained in Turtle and serialized as RDF/XML.
 */
@WebServlet("/CottageBookingService")
public class RdgServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private byte[] descriptionXml;

    @Override
    public void init() throws ServletException {
        try (InputStream in = getClass().getResourceAsStream("/sswap/RDG.ttl")) {
            if (in == null) {
                throw new ServletException("Missing classpath resource: /sswap/RDG.ttl");
            }

            Model model = ModelFactory.createDefaultModel();
            RDFDataMgr.read(model, in, Lang.TURTLE);

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            RDFDataMgr.write(output, model, Lang.RDFXML);
            descriptionXml = output.toByteArray();
        } catch (IOException | RuntimeException e) {
            throw new ServletException("Cannot load the SSWAP RDG", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/rdf+xml");
        response.setCharacterEncoding("UTF-8");
        response.setContentLength(descriptionXml.length);
        try (OutputStream out = response.getOutputStream()) {
            out.write(descriptionXml);
        }
    }
}
