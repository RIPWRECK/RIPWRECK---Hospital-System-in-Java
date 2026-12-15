package hospital.web;

import com.sun.net.httpserver.HttpExchange;

import java.util.Map;

/** Handles one HTTP route. */
@FunctionalInterface
public interface Handler {

    /**
     * Handles a request.
     *
     * @param exchange HTTP exchange
     * @param pathParams path placeholders
     * @throws Exception on handler failure
     */
    void handle(HttpExchange exchange, Map<String, String> pathParams) throws Exception;
}
