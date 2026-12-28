-- MySQL 8.0.16+. Apply once after 002-scrum-41-returns.sql with the application stopped.
ALTER TABLE return_receipts
 DROP CHECK ck_return_status,
 DROP CHECK ck_return_approval,
 ADD COLUMN rejected_by BIGINT UNSIGNED NULL,
 ADD COLUMN rejected_at DATETIME(3) NULL,
 ADD COLUMN rejection_reason VARCHAR(255) NULL,
 ADD FOREIGN KEY (rejected_by) REFERENCES accounts(id) ON DELETE RESTRICT,
 ADD CONSTRAINT ck_return_status CHECK (status IN ('DRAFT','APPROVED','BANK_PENDING','BANK_PAID','COMPLETED','CANCELLED','REJECTED')),
 ADD CONSTRAINT ck_return_approval CHECK (
   (approved_version IS NULL AND approved_by IS NULL AND approved_at IS NULL
     AND (request_key IS NULL OR status IN ('DRAFT','CANCELLED','REJECTED')))
   OR (approved_version IS NOT NULL AND approved_by IS NOT NULL AND approved_at IS NOT NULL
     AND approved_version=draft_version AND approved_at>=created_at AND status<>'DRAFT')),
 ADD CONSTRAINT ck_return_rejection CHECK (
   (status='REJECTED' AND request_key IS NOT NULL AND approved_version IS NULL
     AND rejected_by IS NOT NULL AND rejected_at IS NOT NULL AND rejected_at>=created_at
     AND rejection_reason IS NOT NULL AND TRIM(rejection_reason)<>'')
   OR (status<>'REJECTED' AND rejected_by IS NULL AND rejected_at IS NULL AND rejection_reason IS NULL));
