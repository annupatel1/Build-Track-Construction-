-- Site supervisors, attendance audit, richer contractor profiles and requirement quotes.

ALTER TABLE attendance ADD COLUMN marked_by_id INT;
ALTER TABLE attendance ADD CONSTRAINT fk_attendance_marked_by
    FOREIGN KEY (marked_by_id) REFERENCES users (id);

ALTER TABLE contractor_profile ADD COLUMN services VARCHAR(500);
ALTER TABLE contractor_profile ADD COLUMN team_size INT NOT NULL DEFAULT 0;
ALTER TABLE contractor_profile ADD COLUMN completed_projects INT NOT NULL DEFAULT 0;

CREATE TABLE requirement_quote (
    id INT NOT NULL AUTO_INCREMENT,
    requirement_id INT NOT NULL,
    contractor_id INT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'REQUESTED',
    amount DECIMAL(14, 2),
    duration_days INT,
    message VARCHAR(1000),
    response_note VARCHAR(1000),
    created_at DATETIME(6) NOT NULL,
    responded_at DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_requirement_quote_contractor UNIQUE (requirement_id, contractor_id),
    CONSTRAINT fk_requirement_quote_requirement FOREIGN KEY (requirement_id) REFERENCES project_requirement (id),
    CONSTRAINT fk_requirement_quote_contractor FOREIGN KEY (contractor_id) REFERENCES users (id)
);

CREATE INDEX idx_requirement_quote_requirement ON requirement_quote (requirement_id, status);
CREATE INDEX idx_requirement_quote_contractor ON requirement_quote (contractor_id, status);
