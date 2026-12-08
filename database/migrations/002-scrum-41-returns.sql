-- MySQL 8.0.16+. Run once on an existing Sprint 3 database with the application stopped.
-- For a new installation use database/schema.sql. Existing receipt/refund stubs are preserved.
SET time_zone = '+00:00';

CREATE TABLE IF NOT EXISTS return_receipts (
 id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
 return_no VARCHAR(30) NOT NULL UNIQUE,
 invoice_id BIGINT UNSIGNED NOT NULL,
 status VARCHAR(12) NOT NULL DEFAULT 'DRAFT',
 created_at DATETIME(3) NOT NULL,
 completed_at DATETIME(3) NULL,
 FOREIGN KEY (invoice_id) REFERENCES invoices(id) ON DELETE RESTRICT,
 CONSTRAINT ck_return_completion CHECK ((status='COMPLETED' AND completed_at IS NOT NULL AND completed_at >= created_at)
   OR (status<>'COMPLETED' AND completed_at IS NULL)),
 CONSTRAINT ck_return_status CHECK (status IN ('DRAFT','COMPLETED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS refund_payments (
 id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
 return_receipt_id BIGINT UNSIGNED NOT NULL,
 shift_id BIGINT UNSIGNED NOT NULL,
 method VARCHAR(16) NOT NULL,
 status VARCHAR(10) NOT NULL,
 refund_amount DECIMAL(18,2) NOT NULL,
 idempotency_key VARCHAR(64) NOT NULL UNIQUE,
 confirmed_by BIGINT UNSIGNED NULL,
 created_at DATETIME(3) NOT NULL,
 completed_at DATETIME(3) NULL,
 success_return_id BIGINT UNSIGNED GENERATED ALWAYS AS (CASE WHEN status='SUCCESS' THEN return_receipt_id END) STORED,
 pending_return_id BIGINT UNSIGNED GENERATED ALWAYS AS (CASE WHEN status='PENDING' THEN return_receipt_id END) STORED,
 UNIQUE KEY uq_refund_success (success_return_id),
 UNIQUE KEY uq_refund_pending (pending_return_id),
 KEY idx_refund_shift_status_method (shift_id,status,method),
 FOREIGN KEY (return_receipt_id) REFERENCES return_receipts(id) ON DELETE RESTRICT,
 FOREIGN KEY (shift_id) REFERENCES shifts(id) ON DELETE RESTRICT,
 FOREIGN KEY (confirmed_by) REFERENCES accounts(id) ON DELETE RESTRICT,
 CONSTRAINT ck_refund_amount CHECK (refund_amount > 0),
 CONSTRAINT ck_refund_completion CHECK (
   (status='SUCCESS' AND confirmed_by IS NOT NULL AND completed_at IS NOT NULL AND completed_at >= created_at)
   OR (status='FAILED' AND confirmed_by IS NULL AND completed_at IS NOT NULL AND completed_at >= created_at)
   OR (status='PENDING' AND confirmed_by IS NULL AND completed_at IS NULL)),
 CONSTRAINT ck_refund_method CHECK (method IN ('CASH','BANK_TRANSFER')),
 CONSTRAINT ck_refund_status CHECK (status IN ('PENDING','SUCCESS','FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE return_receipts
 DROP CHECK ck_return_status,
 ADD COLUMN request_key VARCHAR(64) NULL,
 ADD COLUMN request_fingerprint CHAR(64) NULL,
 ADD COLUMN cashier_id BIGINT UNSIGNED NULL,
 ADD COLUMN shift_id BIGINT UNSIGNED NULL,
 ADD COLUMN reason VARCHAR(255) NULL,
 ADD COLUMN draft_version INT NOT NULL DEFAULT 0,
 ADD COLUMN approved_version INT NULL,
 ADD COLUMN approved_by BIGINT UNSIGNED NULL,
 ADD COLUMN approved_at DATETIME(3) NULL,
 ADD COLUMN return_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
 ADD COLUMN bank_funding_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
 ADD COLUMN replacement_total DECIMAL(18,2) NOT NULL DEFAULT 0,
 ADD COLUMN bank_invoice_id BIGINT UNSIGNED GENERATED ALWAYS AS
   (CASE WHEN status IN ('BANK_PENDING','BANK_PAID') THEN invoice_id END) STORED,
 ADD UNIQUE KEY uq_return_request (invoice_id,cashier_id,request_key),
 ADD UNIQUE KEY uq_return_bank_in_progress (bank_invoice_id),
 ADD KEY idx_return_shift_status (shift_id,status),
 ADD FOREIGN KEY (cashier_id) REFERENCES accounts(id) ON DELETE RESTRICT,
 ADD FOREIGN KEY (approved_by) REFERENCES accounts(id) ON DELETE RESTRICT,
 ADD FOREIGN KEY (shift_id) REFERENCES shifts(id) ON DELETE RESTRICT,
 ADD CONSTRAINT ck_return_status CHECK (status IN ('DRAFT','APPROVED','BANK_PENDING','BANK_PAID','COMPLETED','CANCELLED')),
 ADD CONSTRAINT ck_return_workflow CHECK (request_key IS NULL OR
   (request_fingerprint IS NOT NULL AND cashier_id IS NOT NULL AND shift_id IS NOT NULL AND reason IS NOT NULL AND draft_version > 0)),
 ADD CONSTRAINT ck_return_approval CHECK (
   (approved_version IS NULL AND approved_by IS NULL AND approved_at IS NULL
     AND (request_key IS NULL OR status IN ('DRAFT','CANCELLED')))
   OR (approved_version IS NOT NULL AND approved_by IS NOT NULL AND approved_at IS NOT NULL
     AND approved_version=draft_version AND approved_at>=created_at AND status<>'DRAFT')),
 ADD CONSTRAINT ck_return_amounts CHECK (bank_funding_amount >= 0 AND return_amount >= bank_funding_amount AND replacement_total >= 0);

ALTER TABLE refund_payments
 DROP INDEX uq_refund_success,
 DROP INDEX uq_refund_pending,
 ADD COLUMN bank_reference VARCHAR(100) NULL,
 ADD COLUMN bank_reference_required BOOLEAN NOT NULL DEFAULT FALSE,
 ADD COLUMN authorized_by BIGINT UNSIGNED NULL,
 ADD COLUMN released_by BIGINT UNSIGNED NULL,
 ADD FOREIGN KEY (authorized_by) REFERENCES accounts(id) ON DELETE RESTRICT,
 ADD FOREIGN KEY (released_by) REFERENCES accounts(id) ON DELETE RESTRICT,
 ADD UNIQUE KEY uq_refund_success (success_return_id,method),
 ADD UNIQUE KEY uq_refund_pending (pending_return_id,method),
 ADD UNIQUE KEY uq_refund_bank_reference (bank_reference),
 ADD CONSTRAINT ck_refund_bank_reference CHECK (
   (bank_reference IS NULL OR (method='BANK_TRANSFER' AND status='SUCCESS' AND TRIM(bank_reference) <> ''))
   AND (bank_reference_required=FALSE OR (method='BANK_TRANSFER' AND (status<>'SUCCESS' OR bank_reference IS NOT NULL)))),
 ADD CONSTRAINT ck_refund_release CHECK (released_by IS NULL OR status='FAILED');

CREATE TABLE return_items (
 id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
 return_receipt_id BIGINT UNSIGNED NOT NULL,
 order_item_id BIGINT UNSIGNED NOT NULL,
 quantity DECIMAL(15,3) NOT NULL,
 refund_amount DECIMAL(18,2) NOT NULL,
 resale_eligible BOOLEAN NOT NULL,
 packaging_intact BOOLEAN NOT NULL,
 unexpired BOOLEAN NOT NULL,
 UNIQUE KEY uq_return_line (return_receipt_id,order_item_id),
 CHECK (quantity > 0 AND refund_amount >= 0),
 CHECK (resale_eligible=TRUE AND packaging_intact=TRUE AND unexpired=TRUE),
 FOREIGN KEY (return_receipt_id) REFERENCES return_receipts(id) ON DELETE RESTRICT,
 FOREIGN KEY (order_item_id) REFERENCES order_items(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE return_replacements (
 id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
 return_receipt_id BIGINT UNSIGNED NOT NULL,
 product_id BIGINT UNSIGNED NOT NULL,
 product_code_snapshot VARCHAR(20) NOT NULL,
 product_name_snapshot VARCHAR(200) NOT NULL,
 barcode_snapshot VARCHAR(50) NOT NULL,
 unit_code_snapshot VARCHAR(12) NOT NULL,
 quantity DECIMAL(15,3) NOT NULL,
 unit_price DECIMAL(18,2) NOT NULL,
 line_total DECIMAL(18,2) NOT NULL,
 UNIQUE KEY uq_return_replacement (return_receipt_id,product_id),
 CHECK (quantity > 0 AND unit_price > 0 AND line_total = ROUND(quantity * unit_price, 2)),
 FOREIGN KEY (return_receipt_id) REFERENCES return_receipts(id) ON DELETE RESTRICT,
 FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE payments
 DROP CHECK ck_payment_method,
 DROP CHECK ck_transfer_confirmation,
 ADD CONSTRAINT ck_payment_method CHECK (method IN ('CASH','BANK_TRANSFER','EXCHANGE')),
 ADD CONSTRAINT ck_transfer_confirmation CHECK (
   (status='SUCCESS' AND confirmed_by IS NOT NULL AND confirmed_at IS NOT NULL AND
     ((method='CASH' AND bank_reference IS NULL) OR
      (method='EXCHANGE' AND bank_reference IS NULL AND amount_received=amount_due AND change_amount=0) OR
      (method='BANK_TRANSFER' AND bank_reference IS NOT NULL AND TRIM(bank_reference)<>'' AND amount_received=amount_due AND change_amount=0)))
   OR (status<>'SUCCESS' AND method<>'EXCHANGE' AND bank_reference IS NULL AND confirmed_by IS NULL AND confirmed_at IS NULL));

CREATE TABLE exchange_settlements (
 return_receipt_id BIGINT UNSIGNED PRIMARY KEY,
 replacement_invoice_id BIGINT UNSIGNED NOT NULL UNIQUE,
 credit_amount DECIMAL(18,2) NOT NULL,
 credit_bank_amount DECIMAL(18,2) NOT NULL,
 cash_amount DECIMAL(18,2) NOT NULL,
 CHECK (credit_bank_amount >= 0 AND credit_amount >= credit_bank_amount AND cash_amount >= 0),
 FOREIGN KEY (return_receipt_id) REFERENCES return_receipts(id) ON DELETE RESTRICT,
 FOREIGN KEY (replacement_invoice_id) REFERENCES invoices(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- MySQL may have assigned a generated name to the previous movement CHECK.
SET @old_movement_check = (
 SELECT tc.CONSTRAINT_NAME FROM information_schema.TABLE_CONSTRAINTS tc
 JOIN information_schema.CHECK_CONSTRAINTS cc
   ON cc.CONSTRAINT_SCHEMA=tc.CONSTRAINT_SCHEMA AND cc.CONSTRAINT_NAME=tc.CONSTRAINT_NAME
 WHERE tc.TABLE_SCHEMA=DATABASE() AND tc.TABLE_NAME='inventory_movements' AND tc.CONSTRAINT_TYPE='CHECK'
   AND LOWER(cc.CHECK_CLAUSE) LIKE '%movement_type%' LIMIT 1
);
SET @drop_movement_check = IF(@old_movement_check IS NULL, 'SELECT 1',
 CONCAT('ALTER TABLE inventory_movements DROP CHECK `',REPLACE(@old_movement_check,'`','``'),'`'));
PREPARE movement_check_stmt FROM @drop_movement_check;
EXECUTE movement_check_stmt;
DEALLOCATE PREPARE movement_check_stmt;
ALTER TABLE inventory_movements
 ADD COLUMN return_item_id BIGINT UNSIGNED NULL,
 ADD UNIQUE KEY uq_return_movement (return_item_id),
 ADD FOREIGN KEY (return_item_id) REFERENCES return_items(id) ON DELETE RESTRICT,
 ADD CONSTRAINT ck_inventory_movement CHECK (
   (movement_type='SALE' AND quantity_delta<0 AND order_item_id IS NOT NULL AND return_item_id IS NULL)
   OR (movement_type='RETURN' AND quantity_delta>0 AND order_item_id IS NOT NULL AND return_item_id IS NOT NULL)
   OR (movement_type='ADJUSTMENT' AND quantity_delta<>0 AND return_item_id IS NULL));
