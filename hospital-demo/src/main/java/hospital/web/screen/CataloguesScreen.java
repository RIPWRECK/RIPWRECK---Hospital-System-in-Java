package hospital.web.screen;

import com.sun.net.httpserver.HttpExchange;
import hospital.error.AppException;
import hospital.model.Bed;
import hospital.model.BedRate;
import hospital.model.ComfortTier;
import hospital.model.Drug;
import hospital.model.Service;
import hospital.model.ServiceCategory;
import hospital.model.SeverityTier;
import hospital.model.Specialty;
import hospital.model.Ward;
import hospital.service.CatalogueService;
import hospital.web.Form;
import hospital.web.Html;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Catalogue screen for add/edit forms and lookup tables. */
public final class CataloguesScreen {

    private static final int MAX = Integer.MAX_VALUE;
    private static final BigDecimal MAX_MONEY = new BigDecimal("999999999.99");

    private final CatalogueService catalogue;

    /** @param catalogue catalogue service */
    public CataloguesScreen(CatalogueService catalogue) {
        this.catalogue = catalogue;
    }

    /**
     * Shows all catalogue sections, with optional pre-filled edit forms.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void get(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        Map<String, String> query = Form.query(exchange);
        Integer drugId = Form.optionalInteger(query, "drug", 1, MAX);
        Integer serviceId = Form.optionalInteger(query, "service", 1, MAX);
        Integer specialtyId = Form.optionalInteger(query, "specialty", 1, MAX);
        Integer wardId = Form.optionalInteger(query, "ward", 1, MAX);
        Integer bedId = Form.optionalInteger(query, "bed", 1, MAX);
        String rateKey = Form.optional(query, "rate");
        String settingKey = Form.optional(query, "setting");

        List<String[]> comfortOptions = enumOptions(ComfortTier.values());
        List<String[]> severityOptions = enumOptions(SeverityTier.values());
        List<String[]> categoryOptions = enumOptions(ServiceCategory.values());
        List<Ward> wards = catalogue.wards();
        List<String[]> wardOptions = new ArrayList<>();
        for (Ward ward : wards) {
            wardOptions.add(new String[]{String.valueOf(ward.wardId()), ward.name()});
        }
        Map<String, String> settings = catalogue.settings();
        List<String[]> settingOptions = new ArrayList<>();
        for (String key : settings.keySet()) {
            settingOptions.add(new String[]{key, key});
        }

        Map<String, String> values = new HashMap<>();
        values.put("drugRows", drugRows());
        values.put("serviceRows", serviceRows());
        values.put("specialtyRows", specialtyRows());
        values.put("wardRows", wardRows());
        values.put("bedRows", bedRows());
        values.put("rateRows", rateRows());
        values.put("settingRows", settingRows(settings));

        values.put("serviceCategoryOptions", Html.options(categoryOptions, null));
        values.put("comfortOptions", Html.options(comfortOptions, null));
        values.put("severityOptions", Html.options(severityOptions, null));
        values.put("wardOptions", Html.options(wardOptions, null));
        values.put("settingOptions", Html.options(settingOptions, null));

        Drug drug = drugId == null ? null : catalogue.drug(drugId).orElse(null);
        values.put("drugId", drug == null ? "" : String.valueOf(drug.drugId()));
        values.put("drugName", Html.esc(drug == null ? "" : drug.name()));
        values.put("drugUnit", Html.esc(drug == null ? "" : drug.unit()));
        values.put("drugUnitPrice", drug == null ? "" : drug.unitPrice().toPlainString());
        values.put("drugStock", drug == null ? "0" : String.valueOf(drug.stockQuantity()));
        values.put("drugSubmitLabel", drug == null ? "Add drug" : "Update drug");
        values.put("drugHeading", drug == null ? "Add drug" : "Edit drug #" + drug.drugId());

        Service service = serviceId == null ? null : catalogue.service(serviceId).orElse(null);
        values.put("serviceId", service == null ? "" : String.valueOf(service.serviceId()));
        values.put("serviceCode", Html.esc(service == null ? "" : service.code()));
        values.put("serviceName", Html.esc(service == null ? "" : service.name()));
        values.put("serviceSubCategory", Html.esc(service == null ? "" : service.subCategory()));
        values.put("servicePrice", service == null ? "" : service.price().toPlainString());
        values.put("serviceCategoryOptions", Html.options(categoryOptions,
                service == null ? null : service.category().name()));
        values.put("serviceSubmitLabel", service == null ? "Add service" : "Update service");
        values.put("serviceHeading", service == null ? "Add service" : "Edit service #" + service.serviceId());

        Specialty specialty = specialtyId == null ? null : catalogue.specialty(specialtyId).orElse(null);
        values.put("specialtyId", specialty == null ? "" : String.valueOf(specialty.specialtyId()));
        values.put("specialtyName", Html.esc(specialty == null ? "" : specialty.name()));
        values.put("specialtyFee", specialty == null ? "" : specialty.consultationFee().toPlainString());
        values.put("specialtySubmitLabel", specialty == null ? "Add specialty" : "Update specialty");
        values.put("specialtyHeading", specialty == null ? "Add specialty" : "Edit specialty #" + specialty.specialtyId());

        Ward ward = wardId == null ? null : catalogue.ward(wardId).orElse(null);
        values.put("wardId", ward == null ? "" : String.valueOf(ward.wardId()));
        values.put("wardName", Html.esc(ward == null ? "" : ward.name()));
        values.put("wardBeds", ward == null ? "1" : String.valueOf(ward.bedsPerRoom()));
        values.put("comfortOptions", Html.options(comfortOptions,
                ward == null ? "GENERAL" : ward.comfortTier().name()));
        values.put("severityOptions", Html.options(severityOptions,
                ward == null ? "NORMAL" : ward.severityTier().name()));
        values.put("wardRateHint", ward == null ? "Select an existing comfort/severity pair."
                : "Current rate: " + Html.money(ward.rate().dailyRate()) + " per night");
        values.put("wardSubmitLabel", ward == null ? "Add ward" : "Update ward");
        values.put("wardHeading", ward == null ? "Add ward" : "Edit ward #" + ward.wardId());

        Bed bed = bedId == null ? null : catalogue.bed(bedId).orElse(null);
        values.put("bedId", bed == null ? "" : String.valueOf(bed.bedId()));
        values.put("bedLabel", Html.esc(bed == null ? "" : bed.label()));
        values.put("wardOptions", Html.options(wardOptions, bed == null ? null : String.valueOf(bed.wardId())));
        values.put("bedSubmitLabel", bed == null ? "Add bed" : "Update bed");
        values.put("bedHeading", bed == null ? "Add bed" : "Edit bed #" + bed.bedId());

        ComfortTier rateComfort = ComfortTier.GENERAL;
        SeverityTier rateSeverity = SeverityTier.NORMAL;
        BigDecimal rateValue = new BigDecimal("2000.00");
        if (rateKey != null && rateKey.contains(":")) {
            String[] parts = rateKey.split(":", 2);
            try {
                rateComfort = ComfortTier.valueOf(parts[0]);
                rateSeverity = SeverityTier.valueOf(parts[1]);
            } catch (IllegalArgumentException ignored) {
                // Keep defaults for an invalid edit key.
            }
        }
        for (BedRate rate : catalogue.rates()) {
            if (rate.comfortTier() == rateComfort && rate.severityTier() == rateSeverity) {
                rateValue = rate.dailyRate();
            }
        }
        values.put("rateComfortOptions", Html.options(comfortOptions, rateComfort.name()));
        values.put("rateSeverityOptions", Html.options(severityOptions, rateSeverity.name()));
        values.put("rateDailyRate", rateValue.toPlainString());
        values.put("rateHeading", "Edit bed rate " + rateComfort + " / " + rateSeverity);

        String selectedSetting = settingKey != null && settings.containsKey(settingKey)
                ? settingKey : (settings.isEmpty() ? "" : settings.keySet().iterator().next());
        values.put("settingOptions", Html.options(settingOptions, selectedSetting));
        values.put("settingValue", Html.esc(settings.get(selectedSetting)));
        values.put("settingHeading", "Edit billing setting");

        Html.send(exchange, 200, Html.renderPage("catalogues", "Catalogues", "catalogues", banner(query), values));
    }

    /**
     * Adds or updates a drug.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postDrug(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        try {
            Map<String, String> form = Form.read(exchange);
            Integer id = Form.optionalInteger(form, "drugId", 1, MAX);
            String name = Form.required(form, "name");
            String unit = Form.required(form, "unit");
            BigDecimal price = Form.decimal(form, "unitPrice", BigDecimal.ZERO, MAX_MONEY);
            int stock = Form.integer(form, "stockQuantity", 0, 1_000_000);
            String target = "/catalogues";
            if (id == null) {
                catalogue.addDrug(name, unit, price, stock);
            } else {
                catalogue.updateDrug(id, name, unit, price, stock);
                target = "/catalogues?drug=" + id;
            }
            Html.redirect(exchange, target + (target.contains("?") ? "&" : "?")
                    + "msg=" + Html.urlEncode("Drug saved"));
        } catch (AppException ex) {
            redirectError(exchange, "/catalogues", ex.getMessage());
        }
    }

    /**
     * Adds or updates a service.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postService(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        try {
            Map<String, String> form = Form.read(exchange);
            Integer id = Form.optionalInteger(form, "serviceId", 1, MAX);
            String code = Form.required(form, "code");
            String name = Form.required(form, "name");
            ServiceCategory category = Form.enumValue(form, "category", ServiceCategory.class);
            String sub = Form.optional(form, "subCategory");
            BigDecimal price = Form.decimal(form, "price", BigDecimal.ZERO, MAX_MONEY);
            String target = "/catalogues";
            if (id == null) {
                catalogue.addService(code, name, category, sub, price);
            } else {
                catalogue.updateService(id, code, name, category, sub, price);
                target = "/catalogues?service=" + id;
            }
            Html.redirect(exchange, target + (target.contains("?") ? "&" : "?")
                    + "msg=" + Html.urlEncode("Service saved"));
        } catch (AppException ex) {
            redirectError(exchange, "/catalogues", ex.getMessage());
        }
    }

    /**
     * Adds or updates a specialty.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postSpecialty(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        try {
            Map<String, String> form = Form.read(exchange);
            Integer id = Form.optionalInteger(form, "specialtyId", 1, MAX);
            String name = Form.required(form, "name");
            BigDecimal fee = Form.decimal(form, "consultationFee", BigDecimal.ZERO, MAX_MONEY);
            String target = "/catalogues";
            if (id == null) {
                catalogue.addSpecialty(name, fee);
            } else {
                catalogue.updateSpecialty(id, name, fee);
                target = "/catalogues?specialty=" + id;
            }
            Html.redirect(exchange, target + (target.contains("?") ? "&" : "?")
                    + "msg=" + Html.urlEncode("Specialty saved"));
        } catch (AppException ex) {
            redirectError(exchange, "/catalogues", ex.getMessage());
        }
    }

    /**
     * Adds or updates a ward.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postWard(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        try {
            Map<String, String> form = Form.read(exchange);
            Integer id = Form.optionalInteger(form, "wardId", 1, MAX);
            String name = Form.required(form, "name");
            ComfortTier comfort = Form.enumValue(form, "comfortTier", ComfortTier.class);
            SeverityTier severity = Form.enumValue(form, "severityTier", SeverityTier.class);
            int beds = Form.integer(form, "bedsPerRoom", 1, 100);
            String target = "/catalogues";
            if (id == null) {
                catalogue.addWard(name, comfort, severity, beds);
            } else {
                catalogue.updateWard(id, name, comfort, severity, beds);
                target = "/catalogues?ward=" + id;
            }
            Html.redirect(exchange, target + (target.contains("?") ? "&" : "?")
                    + "msg=" + Html.urlEncode("Ward saved"));
        } catch (AppException ex) {
            redirectError(exchange, "/catalogues", ex.getMessage());
        }
    }

    /**
     * Adds or updates a bed.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postBed(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        try {
            Map<String, String> form = Form.read(exchange);
            Integer bedId = Form.optionalInteger(form, "bedId", 1, MAX);
            int wardId = Form.id(form, "wardId");
            String label = Form.required(form, "bedLabel");
            String target = "/catalogues";
            if (bedId == null) {
                catalogue.addBed(wardId, label);
            } else {
                catalogue.updateBed(bedId, wardId, label);
                target = "/catalogues?bed=" + bedId;
            }
            Html.redirect(exchange, target + (target.contains("?") ? "&" : "?")
                    + "msg=" + Html.urlEncode("Bed saved"));
        } catch (AppException ex) {
            redirectError(exchange, "/catalogues", ex.getMessage());
        }
    }

    /**
     * Updates one of the nine bed rates.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postBedRate(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        try {
            Map<String, String> form = Form.read(exchange);
            ComfortTier comfort = Form.enumValue(form, "comfortTier", ComfortTier.class);
            SeverityTier severity = Form.enumValue(form, "severityTier", SeverityTier.class);
            BigDecimal rate = Form.decimal(form, "dailyRate", BigDecimal.ZERO, MAX_MONEY);
            catalogue.updateRate(comfort, severity, rate);
            Html.redirect(exchange, "/catalogues?rate=" + comfort + ":" + severity
                    + "&msg=" + Html.urlEncode("Bed rate updated"));
        } catch (AppException ex) {
            redirectError(exchange, "/catalogues", ex.getMessage());
        }
    }

    /**
     * Updates a billing setting.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postSetting(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        try {
            Map<String, String> form = Form.read(exchange);
            String key = Form.required(form, "settingKey");
            BigDecimal value = Form.decimal(form, "settingValue", BigDecimal.ZERO, BigDecimal.valueOf(100));
            catalogue.updateSetting(key, value.toPlainString());
            Html.redirect(exchange, "/catalogues?setting=" + Html.urlEncode(key)
                    + "&msg=" + Html.urlEncode("Setting updated"));
        } catch (AppException ex) {
            redirectError(exchange, "/catalogues", ex.getMessage());
        }
    }

    private String drugRows() {
        List<List<String>> rows = new ArrayList<>();
        for (Drug drug : catalogue.drugs()) {
            rows.add(List.of(
                    Html.esc(String.valueOf(drug.drugId())),
                    Html.esc(drug.name()),
                    Html.esc(drug.unit()),
                    Html.esc(Html.money(drug.unitPrice())),
                    Html.esc(String.valueOf(drug.stockQuantity())),
                    Html.link("/catalogues?drug=" + drug.drugId(), "Edit")));
        }
        return rows.isEmpty() ? Html.emptyTable(6, "No drugs")
                : Html.table(List.of("ID", "Name", "Unit", "Price", "Stock", ""), rows);
    }

    private String serviceRows() {
        List<List<String>> rows = new ArrayList<>();
        for (Service service : catalogue.services()) {
            rows.add(List.of(
                    Html.esc(String.valueOf(service.serviceId())),
                    Html.esc(service.code()),
                    Html.esc(service.name()),
                    Html.esc(service.category()),
                    Html.esc(service.subCategory()),
                    Html.esc(Html.money(service.price())),
                    Html.link("/catalogues?service=" + service.serviceId(), "Edit")));
        }
        return rows.isEmpty() ? Html.emptyTable(7, "No services")
                : Html.table(List.of("ID", "Code", "Name", "Category", "Sub-category", "Price", ""), rows);
    }

    private String specialtyRows() {
        List<List<String>> rows = new ArrayList<>();
        for (Specialty specialty : catalogue.specialties()) {
            rows.add(List.of(
                    Html.esc(String.valueOf(specialty.specialtyId())),
                    Html.esc(specialty.name()),
                    Html.esc(Html.money(specialty.consultationFee())),
                    Html.link("/catalogues?specialty=" + specialty.specialtyId(), "Edit")));
        }
        return rows.isEmpty() ? Html.emptyTable(4, "No specialties")
                : Html.table(List.of("ID", "Name", "Consultation fee", ""), rows);
    }

    private String wardRows() {
        List<List<String>> rows = new ArrayList<>();
        for (Ward ward : catalogue.wards()) {
            rows.add(List.of(
                    Html.esc(String.valueOf(ward.wardId())),
                    Html.esc(ward.name()),
                    Html.esc(ward.comfortTier()),
                    Html.esc(ward.severityTier()),
                    Html.esc(String.valueOf(ward.bedsPerRoom())),
                    Html.esc(Html.money(ward.rate().dailyRate())),
                    Html.link("/catalogues?ward=" + ward.wardId(), "Edit")));
        }
        return rows.isEmpty() ? Html.emptyTable(7, "No wards")
                : Html.table(List.of("ID", "Name", "Comfort", "Severity", "Beds/room", "Nightly rate", ""), rows);
    }

    private String bedRows() {
        List<List<String>> rows = new ArrayList<>();
        for (Bed bed : catalogue.beds()) {
            rows.add(List.of(
                    Html.esc(String.valueOf(bed.bedId())),
                    Html.esc(bed.wardName()),
                    Html.esc(bed.label()),
                    Html.esc(bed.comfortTier() + " / " + bed.severityTier()),
                    Html.badge(bed.free() ? "FREE" : "OCCUPIED", bed.free() ? "paid" : "partial"),
                    Html.esc(Html.money(bed.dailyRate())),
                    Html.link("/catalogues?bed=" + bed.bedId(), "Edit")));
        }
        return rows.isEmpty() ? Html.emptyTable(7, "No beds")
                : Html.table(List.of("ID", "Ward", "Label", "Tier", "State", "Nightly rate", ""), rows);
    }

    private String rateRows() {
        List<List<String>> rows = new ArrayList<>();
        for (BedRate rate : catalogue.rates()) {
            rows.add(List.of(
                    Html.esc(rate.comfortTier()),
                    Html.esc(rate.severityTier()),
                    Html.esc(Html.money(rate.dailyRate())),
                    Html.link("/catalogues?rate=" + rate.comfortTier() + ":" + rate.severityTier(), "Edit")));
        }
        return rows.isEmpty() ? Html.emptyTable(4, "No bed rates")
                : Html.table(List.of("Comfort", "Severity", "Nightly rate", ""), rows);
    }

    private static String settingRows(Map<String, String> settings) {
        List<List<String>> rows = new ArrayList<>();
        for (Map.Entry<String, String> entry : settings.entrySet()) {
            rows.add(List.of(
                    Html.esc(entry.getKey()),
                    Html.esc(entry.getValue()),
                    Html.link("/catalogues?setting=" + Html.urlEncode(entry.getKey()), "Edit")));
        }
        return rows.isEmpty() ? Html.emptyTable(3, "No settings")
                : Html.table(List.of("Key", "Value", ""), rows);
    }

    private static List<String[]> enumOptions(Enum<?>[] values) {
        List<String[]> options = new ArrayList<>();
        for (Enum<?> value : values) {
            options.add(new String[]{value.name(), value.name().replace('_', ' ')});
        }
        return options;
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
