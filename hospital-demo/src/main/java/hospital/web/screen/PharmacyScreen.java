package hospital.web.screen;

import com.sun.net.httpserver.HttpExchange;
import hospital.error.AppException;
import hospital.model.Drug;
import hospital.model.Visit;
import hospital.model.VisitDrug;
import hospital.service.AdmissionService;
import hospital.service.PharmacyService;
import hospital.web.Form;
import hospital.web.Html;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pharmacy screen for dispensing drugs. */
public final class PharmacyScreen {

    private static final int MAX = Integer.MAX_VALUE;

    private final AdmissionService admission;
    private final PharmacyService pharmacy;

    /**
     * Creates a pharmacy screen.
     *
     * @param admission admission service
     * @param pharmacy pharmacy service
     */
    public PharmacyScreen(AdmissionService admission, PharmacyService pharmacy) {
        this.admission = admission;
        this.pharmacy = pharmacy;
    }

    /**
     * Shows the selected visit, drug catalogue, and dispensed drugs.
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
        List<String[]> drugOptions = new ArrayList<>();
        for (Drug drug : pharmacy.catalogue()) {
            drugOptions.add(new String[]{String.valueOf(drug.drugId()),
                    drug.name() + " (" + drug.unit() + ", " + Html.money(drug.unitPrice())
                            + ", stock " + drug.stockQuantity() + ")"});
        }

        String dispensedRows;
        if (visit == null) {
            dispensedRows = Html.emptyTable(5, "Select a visit");
        } else {
            List<VisitDrug> drugs = pharmacy.dispensed(visit.visitId());
            List<List<String>> rows = new ArrayList<>();
            for (VisitDrug drug : drugs) {
                BigDecimal total = drug.unitPriceCharged().multiply(BigDecimal.valueOf(drug.quantity()));
                rows.add(List.of(
                        Html.esc(drug.dispensedOn()),
                        Html.esc(drug.drugName()),
                        Html.esc(drug.unit()),
                        Html.esc(String.valueOf(drug.quantity())),
                        Html.esc(Html.money(drug.unitPriceCharged())),
                        Html.esc(Html.money(total))));
            }
            dispensedRows = rows.isEmpty()
                    ? Html.emptyTable(6, "No drugs dispensed")
                    : Html.table(List.of("Date", "Drug", "Unit", "Qty", "Unit price", "Line total"), rows);
        }

        Map<String, String> values = new HashMap<>();
        values.put("visitOptions", Html.options(visitOptions, selectedId == null ? null : String.valueOf(selectedId)));
        values.put("visitPanel", panel(visit));
        values.put("selectedVisitId", visit == null ? "" : String.valueOf(visit.visitId()));
        values.put("drugOptions", Html.options(drugOptions, null));
        values.put("dispensedRows", dispensedRows);
        Html.send(exchange, 200, Html.renderPage("pharmacy", "Pharmacy", "pharmacy", banner(query), values));
    }

    /**
     * Dispenses a drug.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postDispense(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        String target = "/pharmacy";
        try {
            Map<String, String> form = Form.read(exchange);
            int visitId = Form.id(form, "visitId");
            target = "/pharmacy?visit=" + visitId;
            pharmacy.dispense(visitId, Form.id(form, "drugId"),
                    Form.integer(form, "quantity", 1, 1_000_000), Form.optionalDate(form, "dispensedOn"));
            Html.redirect(exchange, target + "&msg=" + Html.urlEncode("Drug dispensed and stock updated"));
        } catch (AppException ex) {
            redirectError(exchange, target, ex.getMessage());
        }
    }

    private static String panel(Visit visit) {
        if (visit == null) {
            return "<p class=\"muted\">Choose a visit above to dispense drugs.</p>";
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
                + " " + Html.link("/services?visit=" + visit.visitId(), "Services")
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
