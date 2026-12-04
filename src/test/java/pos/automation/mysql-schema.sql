-- Structure only, exported from synchronized MySQL pos on 2026-12-04.
-- Import only into the dedicated pos_sprint2_automation database.

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `accounts` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `username` varchar(100) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `full_name` varchar(200) NOT NULL,
  `role_id` bigint unsigned NOT NULL,
  `status` varchar(10) NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime(3) NOT NULL,
  `updated_at` datetime(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `username` (`username`),
  KEY `role_id` (`role_id`),
  CONSTRAINT `accounts_ibfk_1` FOREIGN KEY (`role_id`) REFERENCES `roles` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `accounts_chk_1` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'LOCKED')))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `coupons` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(30) NOT NULL,
  `name` varchar(200) NOT NULL,
  `discount_type` varchar(10) NOT NULL,
  `discount_value` decimal(18,2) NOT NULL,
  `min_order_amount` decimal(18,2) NOT NULL DEFAULT '0.00',
  `starts_at` datetime(3) NOT NULL,
  `ends_at` datetime(3) NOT NULL,
  `lifecycle_status` varchar(10) NOT NULL DEFAULT 'ENABLED',
  `scope` varchar(10) NOT NULL DEFAULT 'ORDER',
  `product_id` bigint unsigned DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  KEY `fk_coupon_product` (`product_id`),
  CONSTRAINT `fk_coupon_product` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `ck_coupon_scope` CHECK ((((`scope` = _utf8mb4'ORDER') and (`product_id` is null)) or ((`scope` = _utf8mb4'PRODUCT') and (`product_id` is not null)))),
  CONSTRAINT `coupons_chk_1` CHECK ((`discount_type` in (_utf8mb4'PERCENT',_utf8mb4'AMOUNT'))),
  CONSTRAINT `coupons_chk_2` CHECK ((((`discount_type` = _utf8mb4'PERCENT') and (`discount_value` > 0) and (`discount_value` <= 100)) or ((`discount_type` = _utf8mb4'AMOUNT') and (`discount_value` > 0)))),
  CONSTRAINT `coupons_chk_3` CHECK ((`starts_at` < `ends_at`)),
  CONSTRAINT `coupons_chk_4` CHECK ((`lifecycle_status` in (_utf8mb4'ENABLED',_utf8mb4'DISABLED')))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `employees` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `account_id` bigint unsigned NOT NULL,
  `employee_code` varchar(30) NOT NULL,
  `status` varchar(10) NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (`id`),
  UNIQUE KEY `account_id` (`account_id`),
  UNIQUE KEY `employee_code` (`employee_code`),
  CONSTRAINT `employees_ibfk_1` FOREIGN KEY (`account_id`) REFERENCES `accounts` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `employees_chk_1` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'INACTIVE')))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `inventory_movements` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `event_key` varchar(64) NOT NULL,
  `product_id` bigint unsigned DEFAULT NULL,
  `product_code_snapshot` varchar(20) NOT NULL,
  `order_item_id` bigint unsigned DEFAULT NULL,
  `movement_type` varchar(10) NOT NULL,
  `quantity_delta` decimal(15,3) NOT NULL,
  `reason` varchar(255) NOT NULL,
  `created_at` datetime(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `event_key` (`event_key`),
  KEY `product_id` (`product_id`),
  KEY `order_item_id` (`order_item_id`),
  CONSTRAINT `inventory_movements_ibfk_1` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`) ON DELETE SET NULL,
  CONSTRAINT `inventory_movements_ibfk_2` FOREIGN KEY (`order_item_id`) REFERENCES `order_items` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `inventory_movements_chk_1` CHECK ((((`movement_type` = _utf8mb4'SALE') and (`quantity_delta` < 0) and (`order_item_id` is not null)) or ((`movement_type` = _utf8mb4'ADJUSTMENT') and (`quantity_delta` <> 0))))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `invoices` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `invoice_no` varchar(30) NOT NULL,
  `order_id` bigint unsigned NOT NULL,
  `payment_id` bigint unsigned NOT NULL,
  `issued_by` bigint unsigned NOT NULL,
  `issued_at` datetime(3) NOT NULL,
  `subtotal_amount` decimal(18,2) NOT NULL,
  `discount_amount` decimal(18,2) NOT NULL,
  `total_amount` decimal(18,2) NOT NULL,
  `status` varchar(10) NOT NULL DEFAULT 'ISSUED',
  `cashier_name_snapshot` varchar(200) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `invoice_no` (`invoice_no`),
  UNIQUE KEY `order_id` (`order_id`),
  UNIQUE KEY `payment_id` (`payment_id`),
  KEY `idx_invoice_status_date` (`status`,`issued_at`),
  KEY `payment_id_2` (`payment_id`,`order_id`),
  KEY `issued_by` (`issued_by`),
  CONSTRAINT `invoices_ibfk_1` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `invoices_ibfk_2` FOREIGN KEY (`payment_id`, `order_id`) REFERENCES `payments` (`id`, `order_id`) ON DELETE RESTRICT,
  CONSTRAINT `invoices_ibfk_3` FOREIGN KEY (`issued_by`) REFERENCES `accounts` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `invoices_chk_1` CHECK ((`status` in (_utf8mb4'ISSUED',_utf8mb4'VOID'))),
  CONSTRAINT `invoices_chk_2` CHECK (((`subtotal_amount` >= 0) and (`discount_amount` >= 0) and (`discount_amount` <= `subtotal_amount`) and (`total_amount` = (`subtotal_amount` - `discount_amount`))))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `login_sessions` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `account_id` bigint unsigned NOT NULL,
  `token_hash` varchar(255) NOT NULL,
  `created_at` datetime(3) NOT NULL,
  `expires_at` datetime(3) NOT NULL,
  `revoked_at` datetime(3) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `token_hash` (`token_hash`),
  KEY `idx_sessions_account` (`account_id`),
  CONSTRAINT `login_sessions_ibfk_1` FOREIGN KEY (`account_id`) REFERENCES `accounts` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `login_sessions_chk_1` CHECK ((`expires_at` > `created_at`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `order_items` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `order_id` bigint unsigned NOT NULL,
  `product_id` bigint unsigned NOT NULL,
  `product_code_snapshot` varchar(20) NOT NULL,
  `product_name_snapshot` varchar(200) NOT NULL,
  `barcode_snapshot` varchar(50) NOT NULL,
  `unit_code_snapshot` varchar(12) NOT NULL,
  `quantity` decimal(15,3) NOT NULL,
  `unit_price` decimal(18,2) NOT NULL,
  `promotion_id` bigint unsigned DEFAULT NULL,
  `promotion_code_snapshot` varchar(20) DEFAULT NULL,
  `promotion_name_snapshot` varchar(200) DEFAULT NULL,
  `discount_amount` decimal(18,2) NOT NULL DEFAULT '0.00',
  `line_total` decimal(18,2) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_item_product` (`order_id`,`product_id`),
  KEY `product_id` (`product_id`),
  KEY `promotion_id` (`promotion_id`),
  CONSTRAINT `order_items_ibfk_1` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `order_items_ibfk_2` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `order_items_ibfk_3` FOREIGN KEY (`promotion_id`) REFERENCES `promotions` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `order_items_chk_1` CHECK (((`quantity` > 0) and (`unit_price` > 0) and (`discount_amount` >= 0) and (`discount_amount` <= round((`quantity` * `unit_price`),2)) and (`line_total` = (round((`quantity` * `unit_price`),2) - `discount_amount`))))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `orders` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `order_no` varchar(30) NOT NULL,
  `shift_id` bigint unsigned NOT NULL,
  `status` varchar(12) NOT NULL DEFAULT 'DRAFT',
  `subtotal_amount` decimal(18,2) NOT NULL DEFAULT '0.00',
  `discount_amount` decimal(18,2) NOT NULL DEFAULT '0.00',
  `total_amount` decimal(18,2) NOT NULL DEFAULT '0.00',
  `created_at` datetime(3) NOT NULL,
  `paid_at` datetime(3) DEFAULT NULL,
  `cancelled_at` datetime(3) DEFAULT NULL,
  `cancellation_reason` varchar(255) DEFAULT NULL,
  `create_request_key` varchar(64) NOT NULL,
  `discount_mode` varchar(20) NOT NULL DEFAULT 'NONE',
  `coupon_id` bigint unsigned DEFAULT NULL,
  `coupon_code_snapshot` varchar(30) DEFAULT NULL,
  `approved_by` bigint unsigned DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `order_no` (`order_no`),
  UNIQUE KEY `uq_order_create_request` (`create_request_key`),
  KEY `idx_orders_shift_status` (`shift_id`,`status`),
  KEY `fk_order_coupon` (`coupon_id`),
  KEY `fk_order_approver` (`approved_by`),
  CONSTRAINT `fk_order_approver` FOREIGN KEY (`approved_by`) REFERENCES `accounts` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_order_coupon` FOREIGN KEY (`coupon_id`) REFERENCES `coupons` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `orders_ibfk_1` FOREIGN KEY (`shift_id`) REFERENCES `shifts` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `orders_chk_1` CHECK ((`status` in (_utf8mb4'DRAFT',_utf8mb4'PENDING',_utf8mb4'PAID',_utf8mb4'CANCELLED'))),
  CONSTRAINT `orders_chk_2` CHECK (((`subtotal_amount` >= 0) and (`discount_amount` >= 0) and (`discount_amount` <= `subtotal_amount`) and (`total_amount` = (`subtotal_amount` - `discount_amount`)))),
  CONSTRAINT `orders_chk_3` CHECK ((((`status` = _utf8mb4'PAID') and (`paid_at` is not null)) or ((`status` <> _utf8mb4'PAID') and (`paid_at` is null)))),
  CONSTRAINT `orders_chk_4` CHECK ((((`status` = _utf8mb4'CANCELLED') and (`cancelled_at` is not null)) or ((`status` <> _utf8mb4'CANCELLED') and (`cancelled_at` is null))))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payments` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `order_id` bigint unsigned NOT NULL,
  `method` varchar(16) NOT NULL DEFAULT 'CASH',
  `status` varchar(10) NOT NULL,
  `amount_due` decimal(18,2) NOT NULL,
  `amount_received` decimal(18,2) NOT NULL DEFAULT '0.00',
  `change_amount` decimal(18,2) NOT NULL DEFAULT '0.00',
  `idempotency_key` varchar(64) NOT NULL,
  `created_at` datetime(3) NOT NULL,
  `completed_at` datetime(3) DEFAULT NULL,
  `success_order_id` bigint unsigned GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'SUCCESS') then `order_id` else NULL end)) STORED,
  `pending_order_id` bigint unsigned GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'PENDING') then `order_id` else NULL end)) STORED,
  `bank_reference` varchar(100) DEFAULT NULL,
  `confirmed_by` bigint unsigned DEFAULT NULL,
  `confirmed_at` datetime(3) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idempotency_key` (`idempotency_key`),
  UNIQUE KEY `uq_payment_order` (`id`,`order_id`),
  UNIQUE KEY `uq_payment_success` (`success_order_id`),
  UNIQUE KEY `uq_payment_pending` (`pending_order_id`),
  UNIQUE KEY `uq_bank_reference` (`bank_reference`),
  KEY `order_id` (`order_id`),
  KEY `fk_payment_confirmer` (`confirmed_by`),
  CONSTRAINT `fk_payment_confirmer` FOREIGN KEY (`confirmed_by`) REFERENCES `accounts` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `payments_ibfk_1` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `ck_payment_method` CHECK ((`method` in (_utf8mb4'CASH',_utf8mb4'BANK_TRANSFER'))),
  CONSTRAINT `ck_transfer_confirmation` CHECK ((((`status` = _utf8mb4'SUCCESS') and (`confirmed_by` is not null) and (`confirmed_at` is not null) and (((`method` = _utf8mb4'CASH') and (`bank_reference` is null)) or ((`method` = _utf8mb4'BANK_TRANSFER') and (`bank_reference` is not null) and (trim(`bank_reference`) <> _utf8mb4'') and (`amount_received` = `amount_due`) and (`change_amount` = 0)))) or ((`status` <> _utf8mb4'SUCCESS') and (`bank_reference` is null) and (`confirmed_by` is null) and (`confirmed_at` is null)))),
  CONSTRAINT `payments_chk_2` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'SUCCESS',_utf8mb4'FAILED'))),
  CONSTRAINT `payments_chk_3` CHECK (((`amount_due` >= 0) and (`amount_received` >= 0) and (`change_amount` >= 0))),
  CONSTRAINT `payments_chk_4` CHECK ((((`status` = _utf8mb4'SUCCESS') and (`completed_at` is not null) and (`amount_received` >= `amount_due`) and (`change_amount` = (`amount_received` - `amount_due`))) or ((`status` = _utf8mb4'FAILED') and (`completed_at` is not null) and (`amount_received` = 0) and (`change_amount` = 0)) or ((`status` = _utf8mb4'PENDING') and (`completed_at` is null) and (`amount_received` = 0) and (`change_amount` = 0))))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `permissions` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(60) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `product_categories` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(20) NOT NULL,
  `name` varchar(100) NOT NULL,
  `status` varchar(10) NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  CONSTRAINT `product_categories_chk_1` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'INACTIVE')))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `products` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(20) NOT NULL,
  `barcode` varchar(50) NOT NULL,
  `name` varchar(200) NOT NULL,
  `category_id` bigint unsigned NOT NULL,
  `unit_id` bigint unsigned NOT NULL,
  `sale_price` decimal(18,2) NOT NULL,
  `stock_quantity` decimal(15,3) NOT NULL DEFAULT '0.000',
  `reserved_quantity` decimal(15,3) NOT NULL DEFAULT '0.000',
  `status` varchar(10) NOT NULL DEFAULT 'ACTIVE',
  `stopped_at` datetime(3) DEFAULT NULL,
  `created_at` datetime(3) NOT NULL,
  `updated_at` datetime(3) NOT NULL,
  `image_url` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  UNIQUE KEY `barcode` (`barcode`),
  KEY `category_id` (`category_id`),
  KEY `unit_id` (`unit_id`),
  CONSTRAINT `products_ibfk_1` FOREIGN KEY (`category_id`) REFERENCES `product_categories` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `products_ibfk_2` FOREIGN KEY (`unit_id`) REFERENCES `units` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `products_chk_1` CHECK (((`sale_price` > 0) and (`stock_quantity` >= 0) and (`reserved_quantity` >= 0) and (`reserved_quantity` <= `stock_quantity`))),
  CONSTRAINT `products_chk_2` CHECK ((((`status` = _utf8mb4'ACTIVE') and (`stopped_at` is null)) or ((`status` = _utf8mb4'STOPPED') and (`stopped_at` is not null))))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `promotion_products` (
  `promotion_id` bigint unsigned NOT NULL,
  `product_id` bigint unsigned NOT NULL,
  PRIMARY KEY (`promotion_id`,`product_id`),
  KEY `product_id` (`product_id`),
  CONSTRAINT `promotion_products_ibfk_1` FOREIGN KEY (`promotion_id`) REFERENCES `promotions` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `promotion_products_ibfk_2` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `promotions` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(20) NOT NULL,
  `name` varchar(200) NOT NULL,
  `discount_percent` decimal(5,2) NOT NULL,
  `starts_at` datetime(3) NOT NULL,
  `ends_at` datetime(3) NOT NULL,
  `lifecycle_status` varchar(10) NOT NULL DEFAULT 'ENABLED',
  `canceled_at` datetime(3) DEFAULT NULL,
  `apply_scope` varchar(16) NOT NULL DEFAULT 'PRODUCT',
  `min_quantity` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  CONSTRAINT `promotions_chk_1` CHECK (((`discount_percent` > 0) and (`discount_percent` <= 100) and (`starts_at` < `ends_at`))),
  CONSTRAINT `promotions_chk_2` CHECK ((((`lifecycle_status` = _utf8mb4'ENABLED') and (`canceled_at` is null)) or ((`lifecycle_status` = _utf8mb4'CANCELED') and (`canceled_at` is not null))))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `refund_payments` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `return_receipt_id` bigint unsigned NOT NULL,
  `shift_id` bigint unsigned NOT NULL,
  `method` varchar(16) NOT NULL,
  `status` varchar(10) NOT NULL,
  `refund_amount` decimal(18,2) NOT NULL,
  `idempotency_key` varchar(64) NOT NULL,
  `confirmed_by` bigint unsigned DEFAULT NULL,
  `created_at` datetime(3) NOT NULL,
  `completed_at` datetime(3) DEFAULT NULL,
  `success_return_id` bigint unsigned GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'SUCCESS') then `return_receipt_id` else NULL end)) STORED,
  `pending_return_id` bigint unsigned GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'PENDING') then `return_receipt_id` else NULL end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idempotency_key` (`idempotency_key`),
  UNIQUE KEY `uq_refund_success` (`success_return_id`),
  UNIQUE KEY `uq_refund_pending` (`pending_return_id`),
  KEY `idx_refund_shift_status_method` (`shift_id`,`status`,`method`),
  KEY `return_receipt_id` (`return_receipt_id`),
  KEY `confirmed_by` (`confirmed_by`),
  CONSTRAINT `refund_payments_ibfk_1` FOREIGN KEY (`return_receipt_id`) REFERENCES `return_receipts` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `refund_payments_ibfk_2` FOREIGN KEY (`shift_id`) REFERENCES `shifts` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `refund_payments_ibfk_3` FOREIGN KEY (`confirmed_by`) REFERENCES `accounts` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `ck_refund_amount` CHECK ((`refund_amount` > 0)),
  CONSTRAINT `ck_refund_completion` CHECK ((((`status` = _utf8mb4'SUCCESS') and (`confirmed_by` is not null) and (`completed_at` is not null) and (`completed_at` >= `created_at`)) or ((`status` = _utf8mb4'FAILED') and (`confirmed_by` is null) and (`completed_at` is not null) and (`completed_at` >= `created_at`)) or ((`status` = _utf8mb4'PENDING') and (`confirmed_by` is null) and (`completed_at` is null)))),
  CONSTRAINT `ck_refund_method` CHECK ((`method` in (_utf8mb4'CASH',_utf8mb4'BANK_TRANSFER'))),
  CONSTRAINT `ck_refund_status` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'SUCCESS',_utf8mb4'FAILED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `registers` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(30) NOT NULL,
  `name` varchar(100) NOT NULL,
  `status` varchar(10) NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  CONSTRAINT `registers_chk_1` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'INACTIVE')))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `return_receipts` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `return_no` varchar(30) NOT NULL,
  `invoice_id` bigint unsigned NOT NULL,
  `status` varchar(12) NOT NULL DEFAULT 'DRAFT',
  `created_at` datetime(3) NOT NULL,
  `completed_at` datetime(3) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `return_no` (`return_no`),
  KEY `invoice_id` (`invoice_id`),
  CONSTRAINT `return_receipts_ibfk_1` FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `ck_return_completion` CHECK ((((`status` = _utf8mb4'COMPLETED') and (`completed_at` is not null) and (`completed_at` >= `created_at`)) or ((`status` <> _utf8mb4'COMPLETED') and (`completed_at` is null)))),
  CONSTRAINT `ck_return_status` CHECK ((`status` in (_utf8mb4'DRAFT',_utf8mb4'COMPLETED',_utf8mb4'CANCELLED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `role_permissions` (
  `role_id` bigint unsigned NOT NULL,
  `permission_id` bigint unsigned NOT NULL,
  PRIMARY KEY (`role_id`,`permission_id`),
  KEY `permission_id` (`permission_id`),
  CONSTRAINT `role_permissions_ibfk_1` FOREIGN KEY (`role_id`) REFERENCES `roles` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `role_permissions_ibfk_2` FOREIGN KEY (`permission_id`) REFERENCES `permissions` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `roles` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(40) NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `shifts` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `shift_no` varchar(30) NOT NULL,
  `employee_id` bigint unsigned NOT NULL,
  `register_id` bigint unsigned NOT NULL,
  `status` varchar(10) NOT NULL DEFAULT 'OPEN',
  `open_request_key` varchar(64) NOT NULL,
  `opened_at` datetime(3) NOT NULL,
  `closed_at` datetime(3) DEFAULT NULL,
  `opening_cash` decimal(18,2) NOT NULL,
  `closing_revenue` decimal(18,2) DEFAULT NULL,
  `closing_cash_sales` decimal(18,2) DEFAULT NULL,
  `closing_expected_cash` decimal(18,2) DEFAULT NULL,
  `closing_actual_cash` decimal(18,2) DEFAULT NULL,
  `closing_difference` decimal(18,2) DEFAULT NULL,
  `open_employee_id` bigint unsigned GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'OPEN') then `employee_id` else NULL end)) STORED,
  `closing_cash_refunds` decimal(18,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `shift_no` (`shift_no`),
  UNIQUE KEY `open_request_key` (`open_request_key`),
  UNIQUE KEY `uq_open_employee` (`open_employee_id`),
  KEY `employee_id` (`employee_id`),
  KEY `register_id` (`register_id`),
  CONSTRAINT `shifts_ibfk_1` FOREIGN KEY (`employee_id`) REFERENCES `employees` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `shifts_ibfk_2` FOREIGN KEY (`register_id`) REFERENCES `registers` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `ck_shift_closing` CHECK ((((`status` = _utf8mb4'OPEN') and (`closed_at` is null) and (`closing_revenue` is null) and (`closing_cash_sales` is null) and (`closing_cash_refunds` is null) and (`closing_expected_cash` is null) and (`closing_actual_cash` is null) and (`closing_difference` is null)) or ((`status` = _utf8mb4'CLOSED') and (`closed_at` is not null) and (`closed_at` >= `opened_at`) and (`closing_revenue` is not null) and (`closing_revenue` >= 0) and (`closing_cash_sales` is not null) and (`closing_cash_sales` >= 0) and (`closing_cash_refunds` is not null) and (`closing_cash_refunds` >= 0) and (`closing_expected_cash` is not null) and (`closing_expected_cash` >= 0) and (`closing_actual_cash` is not null) and (`closing_actual_cash` >= 0) and (`closing_difference` is not null) and (`closing_expected_cash` = ((`opening_cash` + `closing_cash_sales`) - `closing_cash_refunds`)) and (`closing_difference` = (`closing_actual_cash` - `closing_expected_cash`))))),
  CONSTRAINT `shifts_chk_1` CHECK ((`opening_cash` >= 0))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `units` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(12) NOT NULL,
  `name` varchar(50) NOT NULL,
  `quantity_scale` tinyint unsigned NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  CONSTRAINT `units_chk_1` CHECK ((`quantity_scale` in (0,3)))
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;
