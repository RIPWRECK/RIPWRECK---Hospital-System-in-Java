package hospital.web.screen;

import com.sun.net.httpserver.HttpExchange;
import hospital.error.AppException;
import hospital.model.HealthcareWorker;
import hospital.model.Service;
import hospital.model.Visit;
import hospital.model.VisitService;
import hospital.service.AdmissionService;
import hospital.service.ProcedureService;
import hospital.web.Form;
import hospital.web.Html;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Services screen for recording performed procedures. */
public final class ServicesScreen {

    private static final int MAX = Integer.MAX_VALUE;

    private final AdmissionService admission;
    private final ProcedureService procedures;

    /**
     * Creates a services screen.
     *
     * @param admission admission service
     * @param procedures procedure service
     */
    public ServicesScreen(AdmissionService admission, ProcedureService procedures) {
        this.admission = admission;
        this.procedures = procedures;
    }

    /**
     * Shows the selected visit, service catalogue, staff, and performed services.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void get(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        Map<String, String> query = Form.query(exchange);
        Integer selectedId = Form.optionalInteger(query, "visit", 1, MAX);
        Visit visit = selectedId == null ? null : admission.find(selectedId).orElse(null);
        List<Visit> open = new ArrayList<>(admission.openVisits());
        if (visit != null && open.stream().noneMatch(item -> item.visitId() == visit.visitId())) {
            open.add(visit);
        }

        List<String[]> visitOptions = new ArrayList<>();
        for (Visit item : open) {
            visitOptions.add(new String[]{String.valueOf(item.visitId()),
                    "#" + item.visitId() + " — " + item.patient().fullName() + " (" + item.typeLabel() + ")"});
        }
        List<String[]> serviceOptions = new ArrayList<>();
        for (Service service : procedures.catalogue()) {
            serviceOptions.add(new String[]{String.valueOf(service.serviceId()),
                    service.code() + " — " + service.name() + " (" + Html.money(service.price()) + ")"});
        }
        List<String[]> staffOptions = new ArrayList<>();
        for (HealthcareWorker worker : procedures.staff()) {
            staffOptions.add(new String[]{String.valueOf(worker.staffId()),
                    worker.fullName() + " (" + worker.roleDescription() + ")"});
        }

        String performedRows;
        if (visit == null) {
            performedRows = Html.emptyTable(6, "Select a visit");
        } else {
            List<VisitService> performed = procedures.performed(visit.visitId());
            List<List<String>> rows = new ArrayList<>();
            for (VisitService service : performed) {
                BigDecimal total = service.unitPriceCharged().multiply(BigDecimal.valueOf(service.quantity()));
                rows.add(List.of(
                        Html.esc(service.serviceCode()),
                        Html.esc(service.serviceName()),
                        Html.esc(service.performedByName()),
                        Html.esc(String.valueOf(service.quantity())),
                        Html.esc(Html.money(service.unitPriceCharged())),
                        Html.esc(Html.money(total))));
            }
            performedRows = rows.isEmpty()
                    ? Html.emptyTable(6, "No services performed")
                    : Html.table(List.of("Code", "Service", "Performed by", "Qty", "Unit price", "Line total"), rows);
        }

        Map<String, String> values = new HashMap<>();
        values.put("visitOptions", Html.options(visitOptions, selectedId == null ? null : String.valueOf(selectedId)));
        values.put("visitPanel", panel(visit));
        values.put("selectedVisitId", visit == null ? "" : String.valueOf(visit.visitId()));
        values.put("serviceOptions", Html.options(serviceOptions, null));
        values.put("staffOptions", Html.options(staffOptions, null));
        values.put("performedRows", performedRows);
        Html.send(exchange, 200, Html.renderPage("services", "Services", "services", banner(query), values));
    }

    /**
     * Records a performed service.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postRecord(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        String target = "/services";
        try {
            Map<String, String> form = Form.read(exchange);
            int visitId = Form.id(form, "visitId");
            target = "/services?visit=" + visitId;
            procedures.record(visitId, Form.id(form, "serviceId"), Form.id(form, "performedBy"),
                    Form.integer(form, "quantity", 1, 1_000_000));
            Html.redirect(exchange, target + "&msg=" + Html.urlEncode("Service recorded"));
        } catch (AppException ex) {
            redirectError(exchange, target, ex.getMessage());
        }
    }

    private static String panel(Visit visit) {
        if (visit == null) {
            return "<p class=\"muted\">Choose a visit above to record services.</p>";
        }
        return "<div class=\"card-panel\"><h3>Visit #" + visit.visitId() + " — "
                + Html.esc(visit.typeLabel()) + "</h3><dl class=\"details\">"
                + "<dt>Patient</dt><dd>" + Html.esc(visit.patient().patientId() + " — "
                + visit.patient().fullName()) + "</dd>"
                + "<dt>Status</dt><dd>" + Html.badge(visit.status().name(),
                visit.status().name().toLowerCase()) + "</dd>"
                + "<dt>Visit date</dt><dd>" + Html.esc(Html.date(visit.visitDate())) + "</dd>"
                + "<dt>Reason</dt><dd>" + Html.esc(visit.reason()) + "</dd>"
                + "</dl><p class=\"links\">" + Html.link("/clinical?visit=" + visit.visitId(), "Clinical")
                + " " + Html.link("/pharmacy?visit=" + visit.visitId(), "Pharmacy")
                + " " + Html.link("/billing?visit=" + visit.visitId(), "Billing") + "</p></div>";
    }

    private static String banner(Map<String, String> query) {
        String error = Form.optional(query, "err");
        if (error != null) {
            return Html.banner(error, true);
        }
        return Html.banner(Form.optional(query, "msg"), false);
    }

    private static void redirectError(HttpExchange exchange, String target, String message) throws Exception {
        String separator = target.contains("?") ? "&" : "?";
        Html.redirect(exchange, target + separator + "err=" + Html.urlEncode(message));
    }
}
