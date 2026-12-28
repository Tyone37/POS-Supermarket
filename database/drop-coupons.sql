-- Remove the coupon table and its order foreign key while preserving
-- coupon_code_snapshot so old orders and invoices retain their displayed code.
USE `pos`;

-- Safe to run again if a previous attempt already removed any of these objects.
SET @ddl = IF(
  EXISTS (SELECT 1 FROM information_schema.REFERENTIAL_CONSTRAINTS
          WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'orders'
            AND CONSTRAINT_NAME = 'fk_order_coupon'),
  'ALTER TABLE `orders` DROP FOREIGN KEY `fk_order_coupon`',
  'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
  EXISTS (SELECT 1 FROM information_schema.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders'
            AND INDEX_NAME = 'fk_order_coupon'),
  'ALTER TABLE `orders` DROP INDEX `fk_order_coupon`',
  'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
  EXISTS (SELECT 1 FROM information_schema.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders'
            AND COLUMN_NAME = 'coupon_id'),
  'ALTER TABLE `orders` DROP COLUMN `coupon_id`',
  'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

DROP TABLE IF EXISTS `coupons`;
