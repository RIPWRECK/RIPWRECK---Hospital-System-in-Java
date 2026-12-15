package hospital.web.screen;

import com.sun.net.httpserver.HttpExchange;
import hospital.error.AppException;
import hospital.model.Consultation;
import hospital.model.Doctor;
import hospital.model.HealthcareWorker;
import hospital.model.StaffAssignment;
import hospital.model.Visit;
import hospital.service.AdmissionService;
import hospital.service.ClinicalService;
import hospital.web.Form;
import hospital.web.Html;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Clinical screen for assignments, consultations, and medical records. */
public final class ClinicalScreen {

    private static final int MAX = Integer.MAX_VALUE;

    private final AdmissionService admission;
    private final ClinicalService clinical;

    /**
     * Creates a clinical screen.
     *
     * @param admission admission service
     * @param clinical clinical service
     */
    public ClinicalScreen(AdmissionService admission, ClinicalService clinical) {
        this.admission = admission;
        this.clinical = clinical;
    }

    /**
     * Shows the selected visit, consultation and assignment forms, and medical record.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void get(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        Map<String, String> query = Form.query(exchange);
        Integer selectedId = Form.optionalInteger(query, "visit", 1, MAX);
        Visit visit = selectedId == null ? null : admission.find(selectedId).orElse(null);

        List<Visit> open = admission.openVisits();
        if (visit != null && open.stream().noneMatch(item -> item.visitId() == visit.visitId())) {
            open = new ArrayList<>(open);
            open.add(visit);
        }
        List<String[]> visitOptions = new ArrayList<>();
        for (Visit item : open) {
            visitOptions.add(new String[]{String.valueOf(item.visitId()),
                    "#" + item.visitId() + " — " + item.patient().fullName() + " (" + item.typeLabel() + ")"});
        }

        List<String[]> doctorOptions = new ArrayList<>();
        for (Doctor doctor : clinical.consultingDoctors()) {
            doctorOptions.add(new String[]{String.valueOf(doctor.staffId()),
                    doctor.fullName() + " — " + doctor.specialty().name() + " ("
                            + Html.money(doctor.consultationFee()) + ")"});
        }
        List<String[]> staffOptions = new ArrayList<>();
        for (HealthcareWorker worker : clinical.allStaff()) {
            staffOptions.add(new String[]{String.valueOf(worker.staffId()),
                    worker.fullName() + " (" + worker.roleDescription() + ")"});
        }

        String consultationRows = "";
        String assignmentRows = "";
        if (visit != null) {
            List<Consultation> consultations = clinical.consultations(visit.visitId());
            List<List<String>> consultationCells = new ArrayList<>();
            for (Consultation consultation : consultations) {
                consultationCells.add(List.of(
                        Html.esc(consultation.consultedOn()),
                        Html.esc(consultation.doctorName()),
                        Html.esc(consultation.specialtyName()),
                        Html.esc(Html.money(consultation.feeCharged()))));
            }
            consultationRows = consultationCells.isEmpty()
                    ? Html.emptyTable(4, "No consultations recorded")
                    : Html.table(List.of("Date", "Doctor", "Specialty", "Fee"), consultationCells);

            List<StaffAssignment> assignments = clinical.assignments(visit.visitId());
            List<List<String>> assignmentCells = new ArrayList<>();
            for (StaffAssignment assignment : assignments) {
                assignmentCells.add(List.of(
                        Html.esc(assignment.assignedOn()),
                        Html.esc(assignment.staffName()),
                        Html.esc(assignment.staffType())));
            }
            assignmentRows = assignmentCells.isEmpty()
                    ? Html.emptyTable(3, "No staff assigned")
                    : Html.table(List.of("Date", "Staff", "Type"), assignmentCells);
        } else {
            consultationRows = Html.emptyTable(4, "Select a visit");
            assignmentRows = Html.emptyTable(3, "Select a visit");
        }

        Map<String, String> values = new HashMap<>();
        values.put("visitOptions", Html.options(visitOptions, selectedId == null ? null : String.valueOf(selectedId)));
        values.put("visitPanel", panel(visit));
        values.put("selectedVisitId", visit == null ? "" : String.valueOf(visit.visitId()));
        values.put("doctorOptions", Html.options(doctorOptions, null));
        values.put("staffOptions", Html.options(staffOptions, null));
        values.put("consultationRows", consultationRows);
        values.put("assignmentRows", assignmentRows);
        values.put("medicalForm", medicalForm(visit));
        Html.send(exchange, 200, Html.renderPage("clinical", "Clinical", "clinical", banner(query), values));
    }

    /**
     * Records a consultation.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postConsultation(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        String target = "/clinical";
        try {
            Map<String, String> form = Form.read(exchange);
            int visitId = Form.id(form, "visitId");
            target = "/clinical?visit=" + visitId;
            clinical.addConsultation(visitId, Form.id(form, "doctorId"),
                    Form.optionalDate(form, "consultedOn"));
            Html.redirect(exchange, target + "&msg=" + Html.urlEncode("Consultation recorded"));
        } catch (AppException ex) {
            redirectError(exchange, target, ex.getMessage());
        }
    }

    /**
     * Saves the visit medical record.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postRecord(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        String target = "/clinical";
        try {
            Map<String, String> form = Form.read(exchange);
            int visitId = Form.id(form, "visitId");
            target = "/clinical?visit=" + visitId;
            clinical.saveMedicalRecord(visitId, Form.optional(form, "complaint"),
                    Form.optional(form, "diagnosis"), Form.optional(form, "treatmentNotes"),
                    Form.optional(form, "dischargeSummary"));
            Html.redirect(exchange, target + "&msg=" + Html.urlEncode("Medical record saved"));
        } catch (AppException ex) {
            redirectError(exchange, target, ex.getMessage());
        }
    }

    /**
     * Assigns a staff member to the selected visit.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postAssign(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        String target = "/clinical";
        try {
            Map<String, String> form = Form.read(exchange);
            int visitId = Form.id(form, "visitId");
            target = "/clinical?visit=" + visitId;
            clinical.assignStaff(visitId, Form.id(form, "staffId"));
            Html.redirect(exchange, target + "&msg=" + Html.urlEncode("Staff assigned"));
        } catch (AppException ex) {
            redirectError(exchange, target, ex.getMessage());
        }
    }

    private static String panel(Visit visit) {
        if (visit == null) {
            return "<p class=\"muted\">Choose a visit above, or open one from the Visits screen.</p>";
        }
        return "<div class=\"card-panel\"><h3>Visit #" + visit.visitId() + " — "
                + Html.esc(visit.typeLabel()) + "</h3><dl class=\"details\">"
                + "<dt>Patient</dt><dd>" + Html.esc(visit.patient().patientId() + " — "
                + visit.patient().fullName()) + "</dd>"
                + "<dt>Status</dt><dd>" + Html.badge(visit.status().name(),
                visit.status().name().toLowerCase()) + "</dd>"
                + "<dt>Visit date</dt><dd>" + Html.esc(Html.date(visit.visitDate())) + "</dd>"
                + "<dt>Reason</dt><dd>" + Html.esc(visit.reason()) + "</dd>"
                + "</dl><p class=\"links\">" + Html.link("/visits?visit=" + visit.visitId(), "Visits")
                + " " + Html.link("/billing?visit=" + visit.visitId(), "Billing") + "</p></div>";
    }

    private static String medicalForm(Visit visit) {
        if (visit == null) {
            return "<p class=\"muted\">Select a visit to edit its medical record.</p>";
        }
        return "<form method=\"post\" action=\"/clinical/record\">"
                + "<input type=\"hidden\" name=\"visitId\" value=\"" + visit.visitId() + "\">"
                + "<label>Complaint<textarea name=\"complaint\">" + Html.esc(visit.complaint())
                + "</textarea></label>"
                + "<label>Diagnosis<textarea name=\"diagnosis\">" + Html.esc(visit.diagnosis())
                + "</textarea></label>"
                + "<label>Treatment notes<textarea name=\"treatmentNotes\">"
                + Html.esc(visit.treatmentNotes()) + "</textarea></label>"
                + "<label>Discharge summary<textarea name=\"dischargeSummary\">"
                + Html.esc(visit.dischargeSummary()) + "</textarea></label>"
                + "<button type=\"submit\">Save medical record</button></form>";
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
