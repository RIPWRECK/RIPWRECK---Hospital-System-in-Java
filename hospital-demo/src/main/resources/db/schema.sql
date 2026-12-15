CREATE TABLE patient (
    patient_id VARCHAR(10) NOT NULL,
    first_name VARCHAR(50) NOT NULL,
    last_name VARCHAR(50) NOT NULL,
    date_of_birth DATE NOT NULL,
    gender ENUM('M', 'F', 'OTHER') NOT NULL,
    phone VARCHAR(20) NULL,
    registered_on DATE NOT NULL,
    payment_method ENUM('CASH', 'INSURANCE') NOT NULL,
    insurance_number VARCHAR(30) NULL,
    insurance_company VARCHAR(80) NULL,
    PRIMARY KEY (patient_id),
    KEY idx_patient_name (last_name, first_name),
    CONSTRAINT chk_patient_insurance CHECK (
        (payment_method = 'CASH' AND insurance_number IS NULL AND insurance_company IS NULL)
        OR (payment_method = 'INSURANCE' AND insurance_number IS NOT NULL AND insurance_company IS NOT NULL)
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE specialty (
    specialty_id INT NOT NULL AUTO_INCREMENT,
    name VARCHAR(80) NOT NULL,
    consultation_fee DECIMAL(12, 2) NOT NULL,
    PRIMARY KEY (specialty_id),
    UNIQUE KEY uq_specialty_name (name),
    CONSTRAINT chk_specialty_fee CHECK (consultation_fee >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE staff (
    staff_id INT NOT NULL AUTO_INCREMENT,
    first_name VARCHAR(50) NOT NULL,
    last_name VARCHAR(50) NOT NULL,
    date_of_birth DATE NOT NULL,
    gender ENUM('M', 'F', 'OTHER') NOT NULL,
    phone VARCHAR(20) NULL,
    staff_type ENUM('DOCTOR', 'NURSE', 'LAB_TECHNICIAN', 'RADIOGRAPHER') NOT NULL,
    doctor_type ENUM('GENERAL', 'SPECIALIST', 'DENTIST', 'OPTICIAN') NULL,
    specialty_id INT NULL,
    nurse_unit ENUM('GENERAL', 'ICU') NULL,
    licence_number VARCHAR(30) NOT NULL,
    hired_on DATE NOT NULL,
    PRIMARY KEY (staff_id),
    UNIQUE KEY uq_staff_licence (licence_number),
    KEY idx_staff_specialty (specialty_id),
    CONSTRAINT fk_staff_specialty FOREIGN KEY (specialty_id) REFERENCES specialty (specialty_id),
    CONSTRAINT chk_staff_role CHECK (
        (staff_type = 'DOCTOR' AND doctor_type IS NOT NULL AND specialty_id IS NOT NULL AND nurse_unit IS NULL)
        OR (staff_type = 'NURSE' AND doctor_type IS NULL AND specialty_id IS NULL AND nurse_unit IS NOT NULL)
        OR (staff_type IN ('LAB_TECHNICIAN', 'RADIOGRAPHER') AND doctor_type IS NULL
            AND specialty_id IS NULL AND nurse_unit IS NULL)
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE bed_rate (
    comfort_tier ENUM('GENERAL', 'STANDARD', 'PRIVATE') NOT NULL,
    severity_tier ENUM('NORMAL', 'HDU', 'ICU') NOT NULL,
    daily_rate DECIMAL(12, 2) NOT NULL,
    PRIMARY KEY (comfort_tier, severity_tier),
    CONSTRAINT chk_bed_rate_price CHECK (daily_rate >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE ward (
    ward_id INT NOT NULL AUTO_INCREMENT,
    ward_name VARCHAR(80) NOT NULL,
    comfort_tier ENUM('GENERAL', 'STANDARD', 'PRIVATE') NOT NULL,
    severity_tier ENUM('NORMAL', 'HDU', 'ICU') NOT NULL,
    beds_per_room INT NOT NULL,
    PRIMARY KEY (ward_id),
    UNIQUE KEY uq_ward_name (ward_name),
    CONSTRAINT fk_ward_rate FOREIGN KEY (comfort_tier, severity_tier)
        REFERENCES bed_rate (comfort_tier, severity_tier),
    CONSTRAINT chk_ward_beds CHECK (beds_per_room > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE bed (
    bed_id INT NOT NULL AUTO_INCREMENT,
    ward_id INT NOT NULL,
    bed_label VARCHAR(20) NOT NULL,
    PRIMARY KEY (bed_id),
    UNIQUE KEY uq_bed_label (ward_id, bed_label),
    KEY idx_bed_ward (ward_id),
    CONSTRAINT fk_bed_ward FOREIGN KEY (ward_id) REFERENCES ward (ward_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE visit (
    visit_id INT NOT NULL AUTO_INCREMENT,
    patient_id VARCHAR(10) NOT NULL,
    visit_type ENUM('OUTPATIENT', 'INPATIENT', 'EMERGENCY') NOT NULL,
    priority_level TINYINT NULL,
    disposition ENUM('RELEASED', 'ADMITTED', 'DIED', 'REFERRED') NULL,
    visit_date DATE NOT NULL,
    reason VARCHAR(255) NULL,
    status ENUM('OPEN', 'CLOSED') NOT NULL DEFAULT 'OPEN',
    bed_id INT NULL,
    admitted_on DATE NULL,
    discharged_on DATE NULL,
    open_bed_id INT AS (CASE WHEN discharged_on IS NULL THEN bed_id ELSE NULL END) STORED,
    complaint VARCHAR(255) NULL,
    diagnosis VARCHAR(255) NULL,
    treatment_notes TEXT NULL,
    discharge_summary TEXT NULL,
    issued_on DATE NULL,
    subtotal DECIMAL(12, 2) NULL,
    surcharge DECIMAL(12, 2) NULL,
    insurance_covered DECIMAL(12, 2) NULL,
    total DECIMAL(12, 2) NULL,
    PRIMARY KEY (visit_id),
    UNIQUE KEY uq_visit_open_bed (open_bed_id),
    KEY idx_visit_patient (patient_id),
    KEY idx_visit_type (visit_type),
    KEY idx_visit_status (status),
    KEY idx_visit_date (visit_date),
    KEY idx_visit_bed (bed_id),
    CONSTRAINT fk_visit_patient FOREIGN KEY (patient_id) REFERENCES patient (patient_id),
    CONSTRAINT fk_visit_bed FOREIGN KEY (bed_id) REFERENCES bed (bed_id),
    CONSTRAINT chk_visit_priority CHECK (
        priority_level IS NULL OR (visit_type = 'EMERGENCY' AND priority_level BETWEEN 1 AND 5)
    ),
    CONSTRAINT chk_visit_disposition CHECK (disposition IS NULL OR visit_type = 'EMERGENCY'),
    CONSTRAINT chk_visit_bed CHECK (bed_id IS NULL OR admitted_on IS NOT NULL),
    CONSTRAINT chk_visit_dates CHECK (
        discharged_on IS NULL OR (admitted_on IS NOT NULL AND discharged_on >= admitted_on)
    ),
    CONSTRAINT chk_visit_billed CHECK (
        (status = 'OPEN' AND issued_on IS NULL)
        OR (status = 'CLOSED' AND issued_on IS NOT NULL AND subtotal IS NOT NULL
            AND surcharge IS NOT NULL AND insurance_covered IS NOT NULL AND total IS NOT NULL)
    ),
    CONSTRAINT chk_visit_total CHECK (issued_on IS NULL OR total = subtotal + surcharge),
    CONSTRAINT chk_visit_coverage CHECK (
        issued_on IS NULL OR (insurance_covered >= 0 AND insurance_covered <= total)
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE staff_assignment (
    assignment_id INT NOT NULL AUTO_INCREMENT,
    visit_id INT NOT NULL,
    staff_id INT NOT NULL,
    assigned_on DATE NOT NULL,
    PRIMARY KEY (assignment_id),
    UNIQUE KEY uq_assignment (visit_id, staff_id),
    KEY idx_assignment_staff (staff_id),
    CONSTRAINT fk_assignment_visit FOREIGN KEY (visit_id) REFERENCES visit (visit_id),
    CONSTRAINT fk_assignment_staff FOREIGN KEY (staff_id) REFERENCES staff (staff_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE consultation (
    consultation_id INT NOT NULL AUTO_INCREMENT,
    visit_id INT NOT NULL,
    doctor_id INT NOT NULL,
    consulted_on DATE NOT NULL,
    fee_charged DECIMAL(12, 2) NOT NULL,
    PRIMARY KEY (consultation_id),
    KEY idx_consultation_visit (visit_id),
    KEY idx_consultation_doctor (doctor_id),
    CONSTRAINT fk_consultation_visit FOREIGN KEY (visit_id) REFERENCES visit (visit_id),
    CONSTRAINT fk_consultation_doctor FOREIGN KEY (doctor_id) REFERENCES staff (staff_id),
    CONSTRAINT chk_consultation_fee CHECK (fee_charged >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE drug (
    drug_id INT NOT NULL AUTO_INCREMENT,
    name VARCHAR(80) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    unit_price DECIMAL(12, 2) NOT NULL,
    stock_quantity INT NOT NULL,
    PRIMARY KEY (drug_id),
    UNIQUE KEY uq_drug_name (name),
    CONSTRAINT chk_drug_price CHECK (unit_price >= 0),
    CONSTRAINT chk_drug_stock CHECK (stock_quantity >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE visit_drug (
    visit_drug_id INT NOT NULL AUTO_INCREMENT,
    visit_id INT NOT NULL,
    drug_id INT NOT NULL,
    quantity INT NOT NULL,
    unit_price_charged DECIMAL(12, 2) NOT NULL,
    dispensed_on DATE NOT NULL,
    PRIMARY KEY (visit_drug_id),
    KEY idx_visit_drug_visit (visit_id),
    KEY idx_visit_drug_drug (drug_id),
    CONSTRAINT fk_visit_drug_visit FOREIGN KEY (visit_id) REFERENCES visit (visit_id),
    CONSTRAINT fk_visit_drug_drug FOREIGN KEY (drug_id) REFERENCES drug (drug_id),
    CONSTRAINT chk_visit_drug_quantity CHECK (quantity > 0),
    CONSTRAINT chk_visit_drug_price CHECK (unit_price_charged >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE service (
    service_id INT NOT NULL AUTO_INCREMENT,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(80) NOT NULL,
    category ENUM('LAB_TEST', 'IMAGING', 'SURGERY', 'CHRONIC_CARE', 'MATERNITY', 'DENTAL', 'OPTICAL') NOT NULL,
    sub_category VARCHAR(50) NULL,
    price DECIMAL(12, 2) NOT NULL,
    PRIMARY KEY (service_id),
    UNIQUE KEY uq_service_code (code),
    CONSTRAINT chk_service_price CHECK (price >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE visit_service (
    visit_service_id INT NOT NULL AUTO_INCREMENT,
    visit_id INT NOT NULL,
    service_id INT NOT NULL,
    performed_by INT NOT NULL,
    quantity INT NOT NULL,
    unit_price_charged DECIMAL(12, 2) NOT NULL,
    PRIMARY KEY (visit_service_id),
    KEY idx_visit_service_visit (visit_id),
    KEY idx_visit_service_service (service_id),
    KEY idx_visit_service_staff (performed_by),
    CONSTRAINT fk_visit_service_visit FOREIGN KEY (visit_id) REFERENCES visit (visit_id),
    CONSTRAINT fk_visit_service_service FOREIGN KEY (service_id) REFERENCES service (service_id),
    CONSTRAINT fk_visit_service_staff FOREIGN KEY (performed_by) REFERENCES staff (staff_id),
    CONSTRAINT chk_visit_service_quantity CHECK (quantity > 0),
    CONSTRAINT chk_visit_service_price CHECK (unit_price_charged >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE billing_setting (
    setting_key VARCHAR(50) NOT NULL,
    setting_value VARCHAR(50) NOT NULL,
    description VARCHAR(255) NULL,
    PRIMARY KEY (setting_key)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE bill_item (
    bill_item_id INT NOT NULL AUTO_INCREMENT,
    visit_id INT NOT NULL,
    item_type ENUM('CONSULTATION', 'DRUG', 'SERVICE', 'BED') NOT NULL,
    description VARCHAR(255) NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(12, 2) NOT NULL,
    line_total DECIMAL(12, 2) NOT NULL,
    PRIMARY KEY (bill_item_id),
    KEY idx_bill_item_visit (visit_id),
    CONSTRAINT fk_bill_item_visit FOREIGN KEY (visit_id) REFERENCES visit (visit_id),
    CONSTRAINT chk_bill_item_quantity CHECK (quantity > 0),
    CONSTRAINT chk_bill_item_price CHECK (unit_price >= 0),
    CONSTRAINT chk_bill_item_total CHECK (line_total = quantity * unit_price)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE payment (
    payment_id INT NOT NULL AUTO_INCREMENT,
    visit_id INT NOT NULL,
    paid_on DATE NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    method ENUM('CASH', 'INSURANCE') NOT NULL,
    PRIMARY KEY (payment_id),
    KEY idx_payment_visit (visit_id),
    CONSTRAINT fk_payment_visit FOREIGN KEY (visit_id) REFERENCES visit (visit_id),
    CONSTRAINT chk_payment_amount CHECK (amount > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
