package hospital.web.screen;

import com.sun.net.httpserver.HttpExchange;
import hospital.error.AppException;
import hospital.model.Bed;
import hospital.model.Disposition;
import hospital.model.HealthcareWorker;
import hospital.model.Patient;
import hospital.model.Visit;
import hospital.model.VisitType;
import hospital.service.AdmissionService;
import hospital.service.ClinicalService;
import hospital.service.RegistrationService;
import hospital.service.VisitRegistration;
import hospital.web.Form;
import hospital.web.Html;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Visits screen for opening, admitting, discharging, and closing visits. */
public final class VisitsScreen {

    private static final int MAX = Integer.MAX_VALUE;

    private final AdmissionService admission;
    private final RegistrationService registration;
    private final ClinicalService clinical;

    /**
     * Creates a visits screen.
     *
     * @param admission admission service
     * @param registration registration service
     * @param clinical clinical service
     */
    public VisitsScreen(AdmissionService admission, RegistrationService registration,
                        ClinicalService clinical) {
        this.admission = admission;
        this.registration = registration;
        this.clinical = clinical;
    }

    /**
     * Shows visit forms, recent visits, and the selected visit.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void get(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        Map<String, String> query = Form.query(exchange);
        String patientId = Form.optional(query, "patient");
        Integer selectedId = Form.optionalInteger(query, "visit", 1, MAX);
        Visit selected = selectedId == null ? null : admission.find(selectedId).orElse(null);
        List<Visit> visits = patientId == null ? admission.recentVisits(20) : admission.byPatient(patientId);

        List<List<String>> visitRows = new ArrayList<>();
        for (Visit visit : visits) {
            visitRows.add(List.of(
                    Html.link("/visits?visit=" + visit.visitId(), "#" + visit.visitId()),
                    Html.esc(visit.patient().patientId() + " — " + visit.patient().fullName()),
                    Html.esc(visit.typeLabel()),
                    Html.esc(visit.visitDate()),
                    Html.badge(visit.status().name(), visit.status().name().toLowerCase()),
                    Html.esc(visit.reason())));
        }
        String openVisitRows = visitRows.isEmpty()
                ? Html.emptyTable(6, "No visits yet")
                : Html.table(List.of("Visit", "Patient", "Type", "Date", "Status", "Reason"), visitRows);

        List<String[]> patientOptions = new ArrayList<>();
        List<Patient> patients = registration.recentPatients(100);
        for (Patient patient : patients) {
            patientOptions.add(new String[]{patient.patientId(),
                    patient.patientId() + " — " + patient.fullName()});
        }
        if (patientId != null && patients.stream().noneMatch(p -> p.patientId().equals(patientId))) {
            registration.findPatient(patientId).ifPresent(patient -> patientOptions.add(0,
                    new String[]{patient.patientId(), patient.patientId() + " — " + patient.fullName()}));
        }

        List<String[]> staffOptions = new ArrayList<>();
        for (HealthcareWorker worker : clinical.allStaff()) {
            staffOptions.add(new String[]{String.valueOf(worker.staffId()),
                    worker.fullName() + " (" + worker.roleDescription() + ")"});
        }

        Map<String, String> values = new HashMap<>();
        values.put("patientOptions", Html.options(patientOptions, patientId));
        values.put("visitTypeOptions", Html.options(List.of(
                new String[]{"OUTPATIENT", "Outpatient"},
                new String[]{"INPATIENT", "Inpatient"},
                new String[]{"EMERGENCY", "Emergency"}), null));
        values.put("priorityOptions", Html.options(List.of(
                new String[]{"", "None"},
                new String[]{"1", "1 — highest"},
                new String[]{"2", "2"},
                new String[]{"3", "3"},
                new String[]{"4", "4"},
                new String[]{"5", "5 — lowest"}), null));
        values.put("dispositionOptions", Html.options(List.of(
                new String[]{"ADMITTED", "Admitted"},
                new String[]{"DIED", "Died"},
                new String[]{"REFERRED", "Referred"}), "ADMITTED"));
        values.put("closeDispositionOptions", Html.options(List.of(
                new String[]{"RELEASED", "Released"},
                new String[]{"DIED", "Died"},
                new String[]{"REFERRED", "Referred"}), "RELEASED"));
        values.put("openVisitRows", openVisitRows);
        values.put("selectedVisitPanel", panel(selected));
        values.put("selectedVisitId", selected == null ? "" : String.valueOf(selected.visitId()));
        values.put("freeBedRows", bedOptions(admission.freeBeds()));
        values.put("staffOptions", Html.options(staffOptions, null));
        Html.send(exchange, 200, Html.renderPage("visits", "Visits", "visits", banner(query), values));
    }

    /**
     * Opens a visit.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postOpen(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        String target = "/visits";
        try {
            Map<String, String> form = Form.read(exchange);
            Visit visit = admission.openVisit(new VisitRegistration(
                    Form.required(form, "patientId"),
                    Form.enumValue(form, "visitType", VisitType.class),
                    Form.optional(form, "reason"),
                    Form.optionalInteger(form, "priorityLevel", 1, 5),
                    Form.optionalDate(form, "visitDate")));
            Html.redirect(exchange, "/visits?visit=" + visit.visitId()
                    + "&msg=" + Html.urlEncode("Visit opened"));
        } catch (AppException ex) {
            redirectError(exchange, target, ex.getMessage());
        }
    }

    /**
     * Admits the selected visit to a free bed.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postAdmit(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        String target = "/visits";
        try {
            Map<String, String> form = Form.read(exchange);
            int visitId = Form.id(form, "visitId");
            target = "/visits?visit=" + visitId;
            admission.admit(visitId, Form.id(form, "bedId"), Form.optionalDate(form, "admittedOn"));
            Html.redirect(exchange, target + "&msg=" + Html.urlEncode("Visit admitted"));
        } catch (AppException ex) {
            redirectError(exchange, target, ex.getMessage());
        }
    }

    /**
     * Discharges the selected visit and generates its bill.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postDischarge(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        String target = "/visits";
        try {
            Map<String, String> form = Form.read(exchange);
            int visitId = Form.id(form, "visitId");
            target = "/billing?visit=" + visitId;
            admission.discharge(visitId, Form.optionalDate(form, "dischargedOn"),
                    Form.optionalEnum(form, "disposition", Disposition.class));
            Html.redirect(exchange, target + "&msg=" + Html.urlEncode("Visit discharged and bill generated"));
        } catch (AppException ex) {
            redirectError(exchange, target, ex.getMessage());
        }
    }

    /**
     * Closes the selected unadmitted visit and generates its bill.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postClose(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        String target = "/visits";
        try {
            Map<String, String> form = Form.read(exchange);
            int visitId = Form.id(form, "visitId");
            target = "/billing?visit=" + visitId;
            admission.closeVisit(visitId, Form.optionalDate(form, "closeDate"),
                    Form.optionalEnum(form, "disposition", Disposition.class));
            Html.redirect(exchange, target + "&msg=" + Html.urlEncode("Visit closed and bill generated"));
        } catch (AppException ex) {
            redirectError(exchange, target, ex.getMessage());
        }
    }

    private static String panel(Visit visit) {
        if (visit == null) {
            return "<p class=\"muted\">Select a visit from the table, or open a new one.</p>";
        }
        StringBuilder html = new StringBuilder("<div class=\"card-panel\">");
        html.append("<h3>Visit #").append(visit.visitId()).append(" — ")
                .append(Html.esc(visit.typeLabel())).append("</h3>");
        html.append("<dl class=\"details\">");
        detail(html, "Patient", visit.patient().patientId() + " — " + visit.patient().fullName());
        detail(html, "Status", visit.status().name());
        detail(html, "Visit date", Html.date(visit.visitDate()));
        detail(html, "Reason", visit.reason());
        detail(html, "Bed", visit.bedLabel() == null ? "—" : visit.bedLabel());
        detail(html, "Admitted", Html.date(visit.admittedOn()));
        detail(html, "Discharged", Html.date(visit.dischargedOn()));
        detail(html, "Priority", visit.priorityLevel() == null ? "—" : String.valueOf(visit.priorityLevel()));
        detail(html, "Disposition", visit.disposition() == null ? "—" : visit.disposition().name());
        detail(html, "Issued", Html.date(visit.issuedOn()));
        detail(html, "Total", visit.total() == null ? "Not billed" : Html.money(visit.total()));
        html.append("</dl>");
        html.append("<div class=\"medical-summary\"><strong>Medical record:</strong> ")
                .append(visit.complaint() == null ? "<span class=\"muted\">No complaint recorded</span>"
                        : Html.esc(visit.complaint()))
                .append(visit.diagnosis() == null ? "" : " · " + Html.esc(visit.diagnosis()))
                .append("</div>");
        html.append("<p class=\"links\">")
                .append(Html.link("/clinical?visit=" + visit.visitId(), "Clinical")).append(" ")
                .append(Html.link("/pharmacy?visit=" + visit.visitId(), "Pharmacy")).append(" ")
                .append(Html.link("/services?visit=" + visit.visitId(), "Services")).append(" ")
                .append(Html.link("/billing?visit=" + visit.visitId(), "Billing"))
                .append("</p></div>");
        return html.toString();
    }

    private static void detail(StringBuilder html, String label, String value) {
        html.append("<dt>").append(Html.esc(label)).append("</dt><dd>")
                .append(Html.esc(value)).append("</dd>");
    }

    private static String bedOptions(List<Bed> beds) {
        if (beds.isEmpty()) {
            return "<option value=\"\">No free beds</option>";
        }
        StringBuilder html = new StringBuilder();
        String ward = null;
        for (Bed bed : beds) {
            if (!bed.wardName().equals(ward)) {
                if (ward != null) {
                    html.append("</optgroup>");
                }
                ward = bed.wardName();
                html.append("<optgroup label=\"").append(Html.esc(ward)).append("\">");
            }
            html.append("<option value=\"").append(bed.bedId()).append("\">")
                    .append(Html.esc(bed.label() + " — " + bed.comfortTier() + "/" + bed.severityTier()
                            + " — " + Html.money(bed.dailyRate()) + "/night"))
                    .append("</option>");
        }
        if (ward != null) {
            html.append("</optgroup>");
        }
        return html.toString();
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
