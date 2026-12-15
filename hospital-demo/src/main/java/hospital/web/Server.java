package hospital.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import hospital.config.AppConfig;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

/** HTTP server lifecycle and static CSS delivery. */
public final class Server {

    private static final Logger LOG = Logger.getLogger(Server.class.getName());

    private final AppConfig config;
    private final Router router;
    private HttpServer http;
    private ExecutorService executor;

    /**
     * Creates a server.
     *
     * @param config configuration
     * @param router request router
     */
    public Server(AppConfig config, Router router) {
        this.config = config;
        this.router = router;
    }

    /**
     * Starts the HTTP server on the configured local address.
     *
     * @throws IOException on bind failure
     */
    public void start() throws IOException {
        http = HttpServer.create(new InetSocketAddress(config.httpHost(), config.httpPort()), 0);
        executor = Executors.newFixedThreadPool(8);
        http.setExecutor(executor);
        http.createContext("/static/", this::serveStatic);
        http.createContext("/", router::dispatch);
        http.start();
        LOG.info("Serving at " + config.displayUrl());
    }

    /** Stops the server and its executor. */
    public void stop() {
        if (http != null) {
            http.stop(1);
            http = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    private void serveStatic(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String file = path == null ? "" : path.substring("/static/".length());
        if (!"style.css".equals(file)) {
            Html.send(exchange, 404, Html.errorPage(404, "Page not found"));
            return;
        }
        byte[] bytes = Html.load("web/style.css").getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/css; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
