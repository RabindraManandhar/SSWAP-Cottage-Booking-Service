package fi.jyu.ties4520.cottage.mediator;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** HTTP API used by the Mediator browser interface. */
public class MediatorServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private transient SswapMediator mediator;

    @Override
    public void init() throws ServletException {
        mediator = new SswapMediator();
    }

    /**
     * Accepts application/x-www-form-urlencoded values and returns JSON.
     * The browser UI added in Step 4 will call this endpoint.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        response.setHeader("Cache-Control", "no-store");

        try {
            String serviceUrl = requiredParameter(request, "serviceUrl");
            BookingSearchInput input = readInput(request);
            List<BookingSuggestion> suggestions = mediator.invoke(serviceUrl, input);
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write(successJson(serviceUrl, suggestions));
        } catch (IllegalArgumentException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (MediatorException e) {
            writeError(response, e.httpStatus(), e.getMessage());
        } catch (RuntimeException e) {
            log("Unexpected Mediator backend error", e);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "The Mediator could not complete the SSWAP request.");
        }
    }

    private static BookingSearchInput readInput(HttpServletRequest request) {
        String bookerName = requiredParameter(request, "bookerName");
        int requiredPlaces = requiredInteger(request, "requiredPlaces");
        int requiredBedrooms = requiredInteger(request, "requiredBedrooms");
        int maxDistanceFromLake = requiredInteger(request, "maxDistanceFromLake");
        String requiredCity = requiredParameter(request, "requiredCity");
        int maxDistanceToCity = requiredInteger(request, "maxDistanceToCity");
        int requiredDays = requiredInteger(request, "requiredDays");
        LocalDate startingDay = BookingSearchInput.parseStartingDay(
                requiredParameter(request, "startingDay"));
        int maxStartShift = requiredInteger(request, "maxStartShift");

        return new BookingSearchInput(
                bookerName,
                requiredPlaces,
                requiredBedrooms,
                maxDistanceFromLake,
                requiredCity,
                maxDistanceToCity,
                requiredDays,
                startingDay,
                maxStartShift);
    }

    private static String requiredParameter(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " is required.");
        }
        return value.trim();
    }

    private static int requiredInteger(HttpServletRequest request, String name) {
        String value = requiredParameter(request, name);
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " must be a whole number.", e);
        }
    }

    private static String successJson(String serviceUrl, List<BookingSuggestion> suggestions) {
        StringBuilder json = new StringBuilder(512);
        json.append("{\"success\":true,\"serviceUrl\":")
                .append(jsonString(serviceUrl))
                .append(",\"count\":")
                .append(suggestions.size())
                .append(",\"suggestions\":[");

        for (int i = 0; i < suggestions.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            BookingSuggestion suggestion = suggestions.get(i);
            json.append('{')
                    .append("\"bookerName\":").append(jsonString(suggestion.bookerName())).append(',')
                    .append("\"bookingNumber\":").append(jsonString(suggestion.bookingNumber())).append(',')
                    .append("\"cottageAddress\":").append(jsonString(suggestion.cottageAddress())).append(',')
                    .append("\"cottageImage\":").append(jsonString(suggestion.cottageImage())).append(',')
                    .append("\"actualCapacity\":").append(suggestion.actualCapacity()).append(',')
                    .append("\"actualBedrooms\":").append(suggestion.actualBedrooms()).append(',')
                    .append("\"actualDistanceFromLake\":").append(suggestion.actualDistanceFromLake()).append(',')
                    .append("\"nearestCityName\":").append(jsonString(suggestion.nearestCityName())).append(',')
                    .append("\"actualDistanceToCity\":").append(suggestion.actualDistanceToCity()).append(',')
                    .append("\"bookingStart\":").append(jsonString(suggestion.bookingStart())).append(',')
                    .append("\"bookingEnd\":").append(jsonString(suggestion.bookingEnd())).append(',')
                    .append("\"suggestedCottage\":").append(jsonString(suggestion.suggestedCottage()))
                    .append('}');
        }
        return json.append("]}").toString();
    }

    private static String jsonString(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder escaped = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\b' -> escaped.append("\\b");
                case '\f' -> escaped.append("\\f");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (ch < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) ch));
                    } else {
                        escaped.append(ch);
                    }
                }
            }
        }
        return escaped.append('"').toString();
    }

    private static void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.resetBuffer();
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        response.getWriter().write("{\"success\":false,\"error\":"
                + jsonString(message == null ? "The request could not be completed." : message)
                + "}");
    }
}
