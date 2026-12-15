package hospital.web;

import com.sun.net.httpserver.HttpExchange;
import hospital.error.AppException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Small method-and-path router with literal and placeholder segments. */
public final class Router {

    private static final Logger LOG = Logger.getLogger(Router.class.getName());

    private final List<Route> routes = new ArrayList<>();

    /**
     * Registers a GET route.
     *
     * @param pattern path pattern such as {@code /summary/receipt/{paymentId}}
     * @param handler handler
     */
    public void get(String pattern, Handler handler) {
        routes.add(new Route("GET", segments(pattern), handler));
    }

    /**
     * Registers a POST route.
     *
     * @param pattern path pattern
     * @param handler handler
     */
    public void post(String pattern, Handler handler) {
        routes.add(new Route("POST", segments(pattern), handler));
    }

    /**
     * Dispatches a request. Unmatched routes return 404. Application exceptions use their status;
     * unexpected exceptions are logged and return 500.
     *
     * @param exchange HTTP exchange
     */
    public void dispatch(HttpExchange exchange) {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        if (path == null || path.isEmpty()) {
            path = "/";
        }
        Route route = match(method, path);
        if (route == null) {
            sendError(exchange, 404, "Page not found");
            return;
        }
        try {
            route.handler().handle(exchange, pathParams(route, path));
        } catch (AppException ex) {
            sendError(exchange, ex.status(), ex.getMessage());
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Request failed: " + method + " " + path, ex);
            sendError(exchange, 500, "An unexpected error occurred");
        }
    }

    private Route match(String method, String path) {
        String[] parts = segments(path);
        for (Route route : routes) {
            if (!route.method().equals(method) || route.segments().length != parts.length) {
                continue;
            }
            boolean matches = true;
            for (int i = 0; i < parts.length; i++) {
                String expected = route.segments()[i];
                if (!expected.startsWith("{") && !expected.equals(parts[i])) {
                    matches = false;
                    break;
                }
            }
            if (matches) {
                return route;
            }
        }
        return null;
    }

    private Map<String, String> pathParams(Route route, String path) {
        String[] parts = segments(path);
        Map<String, String> params = new HashMap<>();
        for (int i = 0; i < parts.length; i++) {
            String expected = route.segments()[i];
            if (expected.startsWith("{") && expected.endsWith("}")) {
                params.put(expected.substring(1, expected.length() - 1), parts[i]);
            }
        }
        return params;
    }

    private void sendError(HttpExchange exchange, int status, String message) {
        try {
            Html.send(exchange, status, Html.errorPage(status, message));
        } catch (IOException ex) {
            LOG.log(Level.WARNING, "Could not send error response", ex);
        }
    }

    private static String[] segments(String pattern) {
        String cleaned = pattern == null ? "" : pattern.trim();
        if (cleaned.startsWith("/")) {
            cleaned = cleaned.substring(1);
        }
        if (cleaned.endsWith("/")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        return cleaned.isEmpty() ? new String[0] : cleaned.split("/");
    }

    private record Route(String method, String[] segments, Handler handler) {
    }
}
