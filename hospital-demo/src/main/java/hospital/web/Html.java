package hospital.web;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** HTML rendering, escaping, and HTTP response helpers. */
public final class Html {

    private static final Pattern TOKEN = Pattern.compile("\\{\\{([A-Za-z0-9_]+)}}");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final String[][] NAV_ITEMS = {
            {"reception", "Reception"},
            {"visits", "Visits"},
            {"clinical", "Clinical"},
            {"pharmacy", "Pharmacy"},
            {"services", "Services"},
            {"billing", "Billing"},
            {"catalogues", "Catalogues"},
            {"summary", "Summary"}
    };

    private Html() {
    }

    /**
     * Renders a page template inside the standard layout.
     *
     * @param page page name under {@code web/pages}
     * @param title page title
     * @param activeNav active navigation key
     * @param banner banner HTML, or {@code null} to derive one from {@code msg}/{@code err}
     * @param values token values
     * @return complete HTML page
     */
    public static String renderPage(String page, String title, String activeNav, String banner,
                                    Map<String, String> values) {
        Map<String, String> tokens = values == null ? new HashMap<>() : new HashMap<>(values);
        String content = render(load("web/pages/" + page + ".html"), tokens);
        String bannerHtml = banner;
        if (bannerHtml == null) {
            String message = tokens.get("err");
            if (message != null && !message.isBlank()) {
                bannerHtml = banner(message, true);
            } else {
                message = tokens.get("msg");
                if (message != null && !message.isBlank()) {
                    bannerHtml = banner(message, false);
                }
            }
        }
        tokens.put("title", esc(title));
        tokens.put("nav", nav(activeNav));
        tokens.put("banner", bannerHtml == null ? "" : bannerHtml);
        tokens.put("content", content);
        return render(load("web/layout.html"), tokens);
    }

    /**
     * Replaces {@code {{token}}} placeholders. Unknown tokens become empty strings.
     *
     * @param template template text
     * @param values token values
     * @return rendered text
     */
    public static String render(String template, Map<String, String> values) {
        Matcher matcher = TOKEN.matcher(template);
        StringBuilder output = new StringBuilder();
        while (matcher.find()) {
            String value = values == null ? null : values.get(matcher.group(1));
            matcher.appendReplacement(output, Matcher.quoteReplacement(value == null ? "" : value));
        }
        matcher.appendTail(output);
        return output.toString();
    }

    /**
     * Renders the standard layout.
     *
     * @param title page title
     * @param activeNav active navigation key
     * @param banner banner HTML
     * @param content page content HTML
     * @return complete layout HTML
     */
    public static String layout(String title, String activeNav, String banner, String content) {
        Map<String, String> values = new HashMap<>();
        values.put("title", esc(title));
        values.put("nav", nav(activeNav));
        values.put("banner", banner == null ? "" : banner);
        values.put("content", content == null ? "" : content);
        return render(load("web/layout.html"), values);
    }

    /**
     * Builds the navigation bar.
     *
     * @param activeNav active navigation key
     * @return navigation HTML
     */
    public static String nav(String activeNav) {
        StringBuilder html = new StringBuilder("<nav class=\"main-nav\" aria-label=\"Main\">");
        for (String[] item : NAV_ITEMS) {
            boolean active = item[0].equals(activeNav);
            html.append("<a href=\"/").append(item[0]).append("\"");
            if (active) {
                html.append(" class=\"active\" aria-current=\"page\"");
            }
            html.append('>').append(esc(item[1])).append("</a>");
        }
        return html.append("</nav>").toString();
    }

    /**
     * Renders a success or error banner.
     *
     * @param message message text
     * @param error whether this is an error
     * @return banner HTML or an empty string
     */
    public static String banner(String message, boolean error) {
        if (message == null || message.isBlank()) {
            return "";
        }
        String css = error ? "banner error" : "banner success";
        return "<div class=\"" + css + "\" role=\"status\">" + esc(message) + "</div>";
    }

    /**
     * Escapes text for HTML.
     *
     * @param value value, may be {@code null}
     * @return escaped text
     */
    public static String esc(Object value) {
        if (value == null) {
            return "";
        }
        String text = String.valueOf(value);
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    /**
     * Builds a table. Cells are treated as HTML fragments; callers escape untrusted values.
     *
     * @param headers column headers
     * @param rows body rows
     * @return table HTML
     */
    public static String table(List<String> headers, List<List<String>> rows) {
        StringBuilder html = new StringBuilder("<div class=\"table-wrap\"><table><thead><tr>");
        for (String header : headers) {
            html.append("<th>").append(esc(header)).append("</th>");
        }
        html.append("</tr></thead><tbody>");
        for (List<String> row : rows) {
            html.append("<tr>");
            for (String cell : row) {
                html.append("<td>").append(cell == null ? "" : cell).append("</td>");
            }
            html.append("</tr>");
        }
        return html.append("</tbody></table></div>").toString();
    }

    /**
     * Builds a one-cell empty table row.
     *
     * @param columns number of columns
     * @param message message
     * @return empty table HTML
     */
    public static String emptyTable(int columns, String message) {
        return "<div class=\"table-wrap\"><table><tbody><tr><td colspan=\"" + columns
                + "\" class=\"empty\">" + esc(message) + "</td></tr></tbody></table></div>";
    }

    /**
     * Builds select options.
     *
     * @param options value/label pairs
     * @param selected selected value
     * @return option HTML
     */
    public static String options(List<String[]> options, String selected) {
        StringBuilder html = new StringBuilder();
        for (String[] option : options) {
            if (option == null || option.length < 2) {
                continue;
            }
            html.append("<option value=\"").append(esc(option[0])).append("\"")
                    .append(option[0].equals(selected) ? " selected" : "")
                    .append('>').append(esc(option[1])).append("</option>");
        }
        return html.toString();
    }

    /**
     * Formats money as {@code KES 1,234.50}.
     *
     * @param value amount
     * @return formatted amount
     */
    public static String money(BigDecimal value) {
        if (value == null) {
            return "";
        }
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        return "KES " + format.format(value);
    }

    /**
     * Formats a date as {@code yyyy-MM-dd}.
     *
     * @param value date
     * @return formatted date
     */
    public static String date(LocalDate value) {
        return value == null ? "" : DATE.format(value);
    }

    /**
     * Builds an anchor.
     *
     * @param href destination
     * @param text link text
     * @return anchor HTML
     */
    public static String link(String href, String text) {
        return "<a href=\"" + esc(href) + "\">" + esc(text) + "</a>";
    }

    /**
     * Builds a status badge.
     *
     * @param text badge text
     * @param cssClass additional CSS class
     * @return badge HTML
     */
    public static String badge(String text, String cssClass) {
        return "<span class=\"badge " + esc(cssClass) + "\">" + esc(text) + "</span>";
    }

    /**
     * Builds a preformatted block.
     *
     * @param text text
     * @return pre HTML
     */
    public static String pre(String text) {
        return "<pre>" + esc(text) + "</pre>";
    }

    /**
     * URL-encodes a query value.
     *
     * @param value value
     * @return encoded value
     */
    public static String urlEncode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8)
                .replace("+", "%20");
    }

    /**
     * Returns the selected attribute when values match.
     *
     * @param value option value
     * @param current current value
     * @return {@code " selected"} or an empty string
     */
    public static String selected(String value, String current) {
        return value != null && value.equals(current) ? " selected" : "";
    }

    /**
     * Loads a UTF-8 classpath resource under {@code /}.
     *
     * @param resource resource path
     * @return text
     */
    public static String load(String resource) {
        String path = resource.startsWith("/") ? resource : "/" + resource;
        try (InputStream input = Html.class.getResourceAsStream(path)) {
            if (input == null) {
                throw new IllegalStateException("Missing resource: " + resource);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot read resource: " + resource, ex);
        }
    }

    /**
     * Sends an HTML response.
     *
     * @param exchange HTTP exchange
     * @param status HTTP status
     * @param html body
     * @throws IOException on write failure
     */
    public static void send(HttpExchange exchange, int status, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (java.io.OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    /**
     * Sends a 303 redirect.
     *
     * @param exchange HTTP exchange
     * @param location root-relative destination
     * @throws IOException on write failure
     */
    public static void redirect(HttpExchange exchange, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(303, -1);
        exchange.close();
    }

    /**
     * Builds a standard error page.
     *
     * @param status HTTP status
     * @param message safe message
     * @return complete HTML page
     */
    public static String errorPage(int status, String message) {
        String content = "<section class=\"card\"><h2>Error " + status + "</h2><p>"
                + esc(message) + "</p><p><a href=\"/summary\">Return to Summary</a></p></section>";
        return layout("Error " + status, "", "", content);
    }
}
