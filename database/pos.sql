-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: localhost    Database: pos
-- ------------------------------------------------------
-- Server version	8.0.46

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

--
-- Current Database: `pos`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `pos` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `pos`;

--
-- Table structure for table `accounts`
--

DROP TABLE IF EXISTS `accounts`;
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
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `accounts`
--

LOCK TABLES `accounts` WRITE;
/*!40000 ALTER TABLE `accounts` DISABLE KEYS */;
INSERT INTO `accounts` VALUES (1,'cashier','$2a$10$QbMKd6d7ZgrRd8SuRI.5kei.a9WdRv.vF/Jj0JCUpepDlSx8SgHEK','Trần Minh Anh (Thu ngân)',1,'ACTIVE','2026-11-06 06:49:35.000','2026-11-06 06:49:35.000'),(2,'manager','$2a$10$QbMKd6d7ZgrRd8SuRI.5kei.a9WdRv.vF/Jj0JCUpepDlSx8SgHEK','Nguyễn Lan (Quản lý)',2,'ACTIVE','2026-11-06 06:49:35.000','2026-11-06 06:49:35.000'),(3,'admin','$2a$10$QbMKd6d7ZgrRd8SuRI.5kei.a9WdRv.vF/Jj0JCUpepDlSx8SgHEK','Vũ Hoài Nam (Quản trị)',3,'ACTIVE','2026-11-06 06:49:35.000','2026-11-06 06:49:35.000'),(4,'cashier1','$2a$10$8iVncBcKbplpVC/w6.2BPuh6gWcyXNKyWZ/tkAEhfXfQxBqOBA9tW','Nguyên Tú Toàn (Thu ngân)',1,'ACTIVE','2026-11-12 09:48:54.312','2026-11-12 09:48:54.312'),(5,'test_515daefa7866','$2a$10$FfnR.0Jfft2zv2CUs2T.kOC0t8sM89sfHXVSwB4fMo1.K1sFlgVxK','Nhan vien kiem thu',1,'LOCKED','2026-11-19 03:15:07.926','2026-11-19 03:15:08.182'),(6,'test_0e3f0dc279b9','$2a$10$A0MMZaYX8Cxi3Iz2kOYAmOczPRPB.7q7YFA9.ZZzsNw1mpFQblv5m','Nhan vien kiem thu',1,'ACTIVE','2026-11-19 03:15:13.102','2026-11-19 03:15:13.102');
/*!40000 ALTER TABLE `accounts` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `coupons`
--

DROP TABLE IF EXISTS `coupons`;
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  CONSTRAINT `coupons_chk_1` CHECK ((`discount_type` in (_utf8mb4'PERCENT',_utf8mb4'AMOUNT'))),
  CONSTRAINT `coupons_chk_2` CHECK ((((`discount_type` = _utf8mb4'PERCENT') and (`discount_value` > 0) and (`discount_value` <= 100)) or ((`discount_type` = _utf8mb4'AMOUNT') and (`discount_value` > 0)))),
  CONSTRAINT `coupons_chk_3` CHECK ((`starts_at` < `ends_at`)),
  CONSTRAINT `coupons_chk_4` CHECK ((`lifecycle_status` in (_utf8mb4'ENABLED',_utf8mb4'DISABLED')))
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `coupons`
--

LOCK TABLES `coupons` WRITE;
/*!40000 ALTER TABLE `coupons` DISABLE KEYS */;
INSERT INTO `coupons` VALUES (1,'GIAM10','Giảm 10% toàn đơn','PERCENT',10.00,0.00,'2026-11-26 09:56:39.000','2026-12-27 09:56:39.000','ENABLED'),(2,'GIAM15K','Giảm 15.000đ cho đơn từ 50.000đ','AMOUNT',15000.00,50000.00,'2026-11-26 09:56:39.000','2026-12-27 09:56:39.000','ENABLED');
/*!40000 ALTER TABLE `coupons` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `employees`
--

DROP TABLE IF EXISTS `employees`;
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
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `employees`
--

LOCK TABLES `employees` WRITE;
/*!40000 ALTER TABLE `employees` DISABLE KEYS */;
INSERT INTO `employees` VALUES (1,1,'NV01','ACTIVE'),(2,4,'NV-4','ACTIVE'),(3,5,'NV-5','ACTIVE'),(4,6,'NV-6','ACTIVE');
/*!40000 ALTER TABLE `employees` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `inventory_movements`
--

DROP TABLE IF EXISTS `inventory_movements`;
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
) ENGINE=InnoDB AUTO_INCREMENT=23 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_movements`
--

LOCK TABLES `inventory_movements` WRITE;
/*!40000 ALTER TABLE `inventory_movements` DISABLE KEYS */;
INSERT INTO `inventory_movements` VALUES (1,'SALE-1',2,'SP002',1,'SALE',-3.000,'Bán hàng tại quầy','2026-11-06 07:25:48.906'),(2,'SALE-2',5,'SP005',2,'SALE',-1.000,'Bán hàng tại quầy','2026-11-06 07:25:48.906'),(3,'INITIAL-6',NULL,'SPB6BCC1918C464787BA',NULL,'ADJUSTMENT',3.000,'Tồn đầu khi tạo sản phẩm','2026-11-12 07:49:56.825'),(4,'INITIAL-7',NULL,'SPD30E78ED232F4D4896',NULL,'ADJUSTMENT',50.000,'Tồn đầu khi tạo sản phẩm','2026-11-12 08:24:10.910'),(5,'INITIAL-8',NULL,'SP99BF828F4BE446A390',NULL,'ADJUSTMENT',10.000,'Tồn đầu khi tạo sản phẩm','2026-11-12 08:49:39.501'),(6,'INITIAL-9',NULL,'SP0B16F4B83FA049949E',NULL,'ADJUSTMENT',12.000,'Tồn đầu khi tạo sản phẩm','2026-11-12 08:53:50.098'),(7,'INITIAL-11',NULL,'SP3107E07D15F345BA82',NULL,'ADJUSTMENT',1.500,'Tồn đầu khi tạo sản phẩm','2026-11-12 09:01:42.450'),(8,'INITIAL-12',NULL,'SP602C6936DB3B42FE80',NULL,'ADJUSTMENT',1.500,'Tồn đầu khi tạo sản phẩm','2026-11-12 09:04:49.641'),(9,'INITIAL-13',NULL,'SP1DA18D0F7AFB4D868D',NULL,'ADJUSTMENT',1.550,'Tồn đầu khi tạo sản phẩm','2026-11-12 09:08:27.507'),(10,'INITIAL-14',NULL,'SP5D91F727878A401EB3',NULL,'ADJUSTMENT',12.000,'Tồn đầu khi tạo sản phẩm','2026-11-12 09:10:12.499'),(11,'INITIAL-15',NULL,'SP1D5060500DAA44EBA4',NULL,'ADJUSTMENT',12.000,'Tồn đầu khi tạo sản phẩm','2026-11-12 09:13:01.416'),(12,'INITIAL-16',NULL,'SP728EB4D54D294295A1',NULL,'ADJUSTMENT',11.000,'Tồn đầu khi tạo sản phẩm','2026-11-12 09:14:59.961'),(13,'INITIAL-17',NULL,'SP19C119D3025B447A8A',NULL,'ADJUSTMENT',111.000,'Tồn đầu khi tạo sản phẩm','2026-11-12 09:15:41.604'),(14,'SALE-20',1,'SP001',20,'SALE',-1.000,'Bán hàng tại quầy','2026-11-12 10:24:56.449'),(15,'SALE-21',3,'SP003',21,'SALE',-1.000,'Bán hàng tại quầy','2026-11-12 10:24:56.449'),(16,'SALE-22',1,'SP001',22,'SALE',-1.000,'Bán hàng tại quầy','2026-11-12 10:26:15.325'),(17,'SALE-23',3,'SP003',23,'SALE',-1.000,'Bán hàng tại quầy','2026-11-12 10:26:15.325'),(18,'INITIAL-38',38,'SPC4D311DB5BCB4B79B2',NULL,'ADJUSTMENT',10.000,'Tồn đầu khi tạo sản phẩm','2026-11-15 09:16:14.039'),(19,'SALE-27',1,'SP001',27,'SALE',-1.000,'Bán hàng tại quầy','2026-11-19 03:15:16.655'),(20,'INITIAL-39',39,'SP98B6EB8B14B54F689D',NULL,'ADJUSTMENT',10.000,'Tồn đầu khi tạo sản phẩm','2026-11-19 03:26:16.558'),(21,'SALE-48',1,'SP001',48,'SALE',-1.000,'Bán hàng tại quầy','2026-11-24 16:36:05.927'),(22,'SALE-53',1,'SP001',53,'SALE',-3.000,'Bán hàng tại quầy','2026-11-24 16:45:10.159');
/*!40000 ALTER TABLE `inventory_movements` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `invoices`
--

DROP TABLE IF EXISTS `invoices`;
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
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `invoices`
--

LOCK TABLES `invoices` WRITE;
/*!40000 ALTER TABLE `invoices` DISABLE KEYS */;
INSERT INTO `invoices` VALUES (1,'HD-d83ffd6474bd4a8a95042da4',2,1,1,'2026-11-06 07:25:48.906',112000.00,0.00,112000.00,'ISSUED','Trần Minh Anh (Thu ngân)'),(2,'HD-03aa4d22470146c684c75f42',7,2,1,'2026-11-12 10:24:56.449',38000.00,0.00,38000.00,'ISSUED','Trần Minh Anh (Thu ngân)'),(3,'HD-f0a9e6f4cdcf4106bc69d523',8,3,1,'2026-11-12 10:26:15.325',38000.00,0.00,38000.00,'ISSUED','Trần Minh Anh (Thu ngân)'),(4,'HD-9dc8b63884d945b38604fcf7',10,4,1,'2026-11-19 03:15:16.655',32000.00,0.00,32000.00,'ISSUED','Trần Minh Anh (Thu ngân)'),(5,'HD-e088855358d44bf6a0389b4f',45,5,1,'2026-11-24 16:36:05.927',32000.00,0.00,32000.00,'ISSUED','Trần Minh Anh (Thu ngân)'),(6,'HD-a8d409353ce742de96b4aa38',44,6,1,'2026-11-24 16:45:10.159',96000.00,19200.00,76800.00,'ISSUED','Trần Minh Anh (Thu ngân)');
/*!40000 ALTER TABLE `invoices` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `login_sessions`
--

DROP TABLE IF EXISTS `login_sessions`;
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

--
-- Dumping data for table `login_sessions`
--

LOCK TABLES `login_sessions` WRITE;
/*!40000 ALTER TABLE `login_sessions` DISABLE KEYS */;
/*!40000 ALTER TABLE `login_sessions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `order_items`
--

DROP TABLE IF EXISTS `order_items`;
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
) ENGINE=InnoDB AUTO_INCREMENT=79 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `order_items`
--

LOCK TABLES `order_items` WRITE;
/*!40000 ALTER TABLE `order_items` DISABLE KEYS */;
INSERT INTO `order_items` VALUES (1,2,2,'SP002','Bánh quy bơ Cosy 200g','8934588010011','HOP',3.000,20000.00,NULL,NULL,NULL,0.00,60000.00),(2,2,5,'SP005','Dầu ăn Simply 1L','8936017360012','CHAI',1.000,52000.00,NULL,NULL,NULL,0.00,52000.00),(11,6,2,'SP002','Bánh quy bơ Cosy 200g','8934588010011','HOP',2.000,20000.00,NULL,NULL,NULL,0.00,40000.00),(12,6,5,'SP005','Dầu ăn Simply 1L','8936017360012','CHAI',4.000,52000.00,NULL,NULL,NULL,0.00,208000.00),(13,6,4,'SP004','Mì Hảo Hảo tôm chua cay','8934563130012','CAI',1.000,4500.00,NULL,NULL,NULL,0.00,4500.00),(20,7,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(21,7,3,'SP003','Nước suối Aquafina 500ml','8934803040011','CHAI',1.000,6000.00,NULL,NULL,NULL,0.00,6000.00),(22,8,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(23,8,3,'SP003','Nước suối Aquafina 500ml','8934803040011','CHAI',1.000,6000.00,NULL,NULL,NULL,0.00,6000.00),(27,10,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(28,11,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(29,26,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(30,27,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(31,28,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(32,29,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(33,30,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(34,31,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(35,32,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(36,33,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(37,34,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(38,35,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(39,36,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(40,37,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(41,38,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(42,39,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(43,40,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(44,41,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(45,42,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(48,45,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',1.000,32000.00,NULL,NULL,NULL,0.00,32000.00),(53,44,1,'SP001','Sữa tươi Vinamilk 1L','8934673120012','HOP',3.000,32000.00,1,'KM20','Siêu sale giảm giá 20%',19200.00,76800.00),(70,43,28,'SP016','Bánh mì sandwich','8930000000016','HOP',2.000,26000.00,NULL,NULL,NULL,0.00,52000.00),(71,43,29,'SP017','Bánh snack khoai tây','8930000000017','HOP',5.000,12000.00,NULL,NULL,NULL,0.00,60000.00),(72,43,2,'SP002','Bánh quy bơ Cosy 200g','8934588010011','HOP',1.000,20000.00,NULL,NULL,NULL,0.00,20000.00),(73,46,28,'SP016','Bánh mì sandwich','8930000000016','HOP',1.000,26000.00,NULL,NULL,NULL,5200.00,20800.00),(74,46,2,'SP002','Bánh quy bơ Cosy 200g','8934588010011','HOP',1.000,20000.00,NULL,NULL,NULL,4000.00,16000.00),(75,46,29,'SP017','Bánh snack khoai tây','8930000000017','HOP',1.000,12000.00,NULL,NULL,NULL,2400.00,9600.00),(76,46,22,'SP010','Bơ thực vật 200g','8930000000010','HOP',1.000,22000.00,NULL,NULL,NULL,4400.00,17600.00),(77,46,24,'SP012','Đường trắng 1kg','8930000000012','HOP',1.000,24000.00,NULL,NULL,NULL,4800.00,19200.00),(78,46,33,'SP021','Nước cam 1L','8930000000021','CHAI',1.000,28000.00,NULL,NULL,NULL,5600.00,22400.00);
/*!40000 ALTER TABLE `order_items` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `orders`
--

DROP TABLE IF EXISTS `orders`;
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
) ENGINE=InnoDB AUTO_INCREMENT=47 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `orders`
--

LOCK TABLES `orders` WRITE;
/*!40000 ALTER TABLE `orders` DISABLE KEYS */;
INSERT INTO `orders` VALUES (2,'DH-5ba1858eb919405797aaf00f',1,'PAID',112000.00,0.00,112000.00,'2026-11-06 07:24:57.435','2026-11-06 07:25:48.906',NULL,NULL,'d554c19c-ff5f-4a51-9b37-302152612c21','NONE',NULL,NULL,NULL),(3,'DH-6c28a844f3444ffb8ab32fb1',1,'CANCELLED',0.00,0.00,0.00,'2026-11-12 07:52:14.113',NULL,'2026-11-12 09:02:37.660','','c7ba2451-a2e9-444e-a350-0fd68c54c2ac','NONE',NULL,NULL,NULL),(4,'DH-201590c0219d4451af304613',1,'CANCELLED',0.00,0.00,0.00,'2026-11-12 08:42:04.477',NULL,'2026-11-12 09:02:22.734','','298e9721-aa4b-4a4c-9570-0ba64171d73b','NONE',NULL,NULL,NULL),(6,'DH-8ffb30bcbf3749f38bf66f6f',1,'CANCELLED',252500.00,0.00,252500.00,'2026-11-12 09:51:28.728',NULL,'2026-11-12 09:54:47.481','','1525df00-8d61-4496-ac29-bb5fe022fdd8','NONE',NULL,NULL,NULL),(7,'DH-fefb7ef0c5ed4022b451d862',1,'PAID',38000.00,0.00,38000.00,'2026-11-12 10:14:58.383','2026-11-12 10:24:56.449',NULL,NULL,'c8d16447-4cb1-4c72-9cf8-c8d78db00297','NONE',NULL,NULL,NULL),(8,'DH-464be9cf7b7240f9b7574baa',1,'PAID',38000.00,0.00,38000.00,'2026-11-12 10:25:43.193','2026-11-12 10:26:15.325',NULL,NULL,'7bf7f7e0-48a2-41bd-b284-c8cc99f939ae','NONE',NULL,NULL,NULL),(9,'DH-4df2c4f07f18414983261cd9',1,'DRAFT',0.00,0.00,0.00,'2026-11-12 10:33:17.930',NULL,NULL,NULL,'57eeb11b-0295-42a9-98a2-4c06de2fa915','NONE',NULL,NULL,NULL),(10,'DH-9caabd29ed4247458883c32e',1,'PAID',32000.00,0.00,32000.00,'2026-11-19 03:15:14.627','2026-11-19 03:15:16.655',NULL,NULL,'f30ddf0f-9787-4664-9439-4567cb1cd0ec','NONE',NULL,NULL,NULL),(11,'DH-01f426d4b32b4bcf8ebf63ae',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:15:18.100',NULL,NULL,NULL,'dc26c59a-f6bf-4fd5-8ba2-f39817db8236','NONE',NULL,NULL,NULL),(12,'DH-2710d23926dc4a2ca13ac4e3',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:15:20.491',NULL,NULL,NULL,'2db58ef3-6ba7-475e-9863-eb0b69ecd605','NONE',NULL,NULL,NULL),(13,'DH-850922c0d8974ed5844d5c07',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:23:57.817',NULL,NULL,NULL,'4fc3262a-e598-405c-9dff-43640e6c7816','NONE',NULL,NULL,NULL),(14,'DH-19ef6feed518417796897569',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:24:15.398',NULL,NULL,NULL,'d5a7d589-047d-44be-a051-109ca25f15d7','NONE',NULL,NULL,NULL),(15,'DH-7c9406b59bbe4782b2c6997d',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:25:42.480',NULL,NULL,NULL,'c4c71dc7-fdc2-40c6-8847-4cd7d0249353','NONE',NULL,NULL,NULL),(16,'DH-27da7d0e695943e989e866ad',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:25:59.486',NULL,NULL,NULL,'cb235e49-033b-4d85-8a5b-8d937fa429f0','NONE',NULL,NULL,NULL),(17,'DH-5a7e91be218c48c881c7165f',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:26:58.804',NULL,NULL,NULL,'5d0775f9-e83e-40cb-80fc-c9c58215b9ac','NONE',NULL,NULL,NULL),(18,'DH-cecadecfe9e0460ea0e5de48',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:27:16.046',NULL,NULL,NULL,'cd64b6e6-9563-48c8-a2bd-de9d899c26f3','NONE',NULL,NULL,NULL),(19,'DH-350eb6e23a1044d0bf6fbb31',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:30:23.966',NULL,NULL,NULL,'a945746a-a971-4226-9067-e5b8d820079c','NONE',NULL,NULL,NULL),(20,'DH-c7ba39f9c39e4a77bf9e2dae',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:31:01.999',NULL,NULL,NULL,'ae5c077d-ff37-4060-84e5-6dacc0f00893','NONE',NULL,NULL,NULL),(21,'DH-bf06c2559d3e47c1849c0ccc',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:31:50.110',NULL,NULL,NULL,'089a1e98-3da7-4eeb-ad22-26bad0deda66','NONE',NULL,NULL,NULL),(22,'DH-f768f1c7b4ac4ff29a6765a2',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:34:39.968',NULL,NULL,NULL,'482d016d-7cfe-4991-90ff-145a632f8b07','NONE',NULL,NULL,NULL),(23,'DH-cc7b27ae47934a0a88341279',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:36:41.977',NULL,NULL,NULL,'96038885-fed0-470c-a330-6e9d17525624','NONE',NULL,NULL,NULL),(24,'DH-ba4d8e952bd14764b13aee7e',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:38:49.772',NULL,NULL,NULL,'c32960a2-f729-4af5-891e-5166c12bac6e','NONE',NULL,NULL,NULL),(25,'DH-2e46911469f047178ab7726f',1,'DRAFT',0.00,0.00,0.00,'2026-11-19 03:39:43.239',NULL,NULL,NULL,'b7761860-bb89-43ac-a8cd-d125902fc643','NONE',NULL,NULL,NULL),(26,'DH-3b8a3728c48a4149bedb07e2',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:40:13.726',NULL,NULL,NULL,'a31b4f40-0b26-4aa5-aa85-07367398e633','NONE',NULL,NULL,NULL),(27,'DH-044ba2418a5548ceb83f48cb',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:40:59.420',NULL,NULL,NULL,'36fff7a4-baea-4106-a493-fb9c673fd9e1','NONE',NULL,NULL,NULL),(28,'DH-4782f2200b4846f3905ca96e',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:41:42.903',NULL,NULL,NULL,'025b4f52-b470-45bc-8752-45c65c745dfd','NONE',NULL,NULL,NULL),(29,'DH-f7b006b5b9d34e8590b42824',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:42:58.055',NULL,NULL,NULL,'726a933c-328f-4621-89ef-a9cc6f68b8d1','NONE',NULL,NULL,NULL),(30,'DH-70851212613c47e99a9aa619',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:43:51.376',NULL,NULL,NULL,'e827875f-a6b8-485c-af70-63e585cd0f3d','NONE',NULL,NULL,NULL),(31,'DH-06795113cef3400aa268d3f4',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:45:06.292',NULL,NULL,NULL,'65772a29-3ebb-4fdb-9fb5-ac3b65fa04ad','NONE',NULL,NULL,NULL),(32,'DH-ccbdae0157d24121a45374d7',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:48:10.467',NULL,NULL,NULL,'91069a43-8c6f-4a22-87dc-f5f8ae319547','NONE',NULL,NULL,NULL),(33,'DH-b971de0d568c4c5b943a56da',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:49:03.775',NULL,NULL,NULL,'d8c76cce-d51d-4f76-9146-718dcc7e1759','NONE',NULL,NULL,NULL),(34,'DH-966068ee13864401a4e8265d',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:50:49.238',NULL,NULL,NULL,'6bb1d388-7a92-43bb-b227-c8f3c74786b6','NONE',NULL,NULL,NULL),(35,'DH-e2503fd165c0480ab890f5d9',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:53:49.769',NULL,NULL,NULL,'1c344b40-3c5d-4fc3-a9d9-00e7afc4d12d','NONE',NULL,NULL,NULL),(36,'DH-0c3c2fe15022433c9d26aec9',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:55:38.421',NULL,NULL,NULL,'4c718d88-33d3-4093-9a3f-11e74a258eec','NONE',NULL,NULL,NULL),(37,'DH-4d364792f3c3463ebd6d91a0',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:58:22.617',NULL,NULL,NULL,'708a2cbc-9710-403d-9fc3-52d089ccc74d','NONE',NULL,NULL,NULL),(38,'DH-09b8e4542a694352931dedc4',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 03:59:43.070',NULL,NULL,NULL,'ec0b6bd7-c361-4445-bc51-64a71621d0c7','NONE',NULL,NULL,NULL),(39,'DH-b29b065df8dc49da820807ea',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 04:05:27.575',NULL,NULL,NULL,'ed652c72-89ad-456d-b876-e9c066ba791d','NONE',NULL,NULL,NULL),(40,'DH-31d0307f2dff4f6aa5e1ca07',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 04:11:31.077',NULL,NULL,NULL,'08d07e39-e855-483a-9471-348721992ec3','NONE',NULL,NULL,NULL),(41,'DH-52116ec033274a128fa84ded',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 04:13:49.571',NULL,NULL,NULL,'e0f3bdba-568b-4d53-bb1d-0c994efc998f','NONE',NULL,NULL,NULL),(42,'DH-e90bb1e0823c453b9b966e6b',1,'DRAFT',32000.00,0.00,32000.00,'2026-11-19 04:17:04.102',NULL,NULL,NULL,'c0bd99b5-ea88-412e-899f-d89621a58cdf','NONE',NULL,NULL,NULL),(43,'DH-8f81b6df2c0846db979d41d9',1,'CANCELLED',132000.00,0.00,132000.00,'2026-11-19 04:57:18.094',NULL,'2026-11-30 04:08:03.990','','56db9bb3-1dc3-45b3-8623-9be09088da03','NONE',NULL,NULL,NULL),(44,'DH-f1f72909f58b48e78f9fa8fe',1,'PAID',96000.00,19200.00,76800.00,'2026-11-19 04:58:23.992','2026-11-24 16:45:10.159',NULL,NULL,'8987be1a-3c73-410b-820d-825a75d3a83c','NONE',NULL,NULL,NULL),(45,'DH-18818c6882b54891b5170f89',1,'PAID',32000.00,0.00,32000.00,'2026-11-19 05:14:44.110','2026-11-24 16:36:05.927',NULL,NULL,'c6fdd3b0-37a9-4348-b196-f69a86b5037d','NONE',NULL,NULL,NULL),(46,'DH-321350b6fd8e4ecca1032229',1,'DRAFT',132000.00,26400.00,105600.00,'2026-11-30 04:08:15.481',NULL,NULL,NULL,'bdfad2bc-a0bd-4f3d-9437-ee91f308980e','DIRECT_ORDER',NULL,NULL,2);
/*!40000 ALTER TABLE `orders` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payments`
--

DROP TABLE IF EXISTS `payments`;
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
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payments`
--

LOCK TABLES `payments` WRITE;
/*!40000 ALTER TABLE `payments` DISABLE KEYS */;
INSERT INTO `payments` (`id`, `order_id`, `method`, `status`, `amount_due`, `amount_received`, `change_amount`, `idempotency_key`, `created_at`, `completed_at`, `bank_reference`, `confirmed_by`, `confirmed_at`) VALUES (1,2,'BANK_TRANSFER','SUCCESS',112000.00,112000.00,0.00,'4071ec42-d898-4d24-909f-0d85b414859a','2026-11-06 07:25:48.906','2026-11-06 07:25:48.906','J7UJ5JU5NU',1,'2026-11-06 07:25:48.906'),(2,7,'CASH','SUCCESS',38000.00,50000.00,12000.00,'ac908473-fdc2-4905-83eb-ebf1330205ce','2026-11-12 10:24:56.449','2026-11-12 10:24:56.449',NULL,1,'2026-11-12 10:24:56.449'),(3,8,'CASH','SUCCESS',38000.00,50000.00,12000.00,'9309841a-661a-43f5-8048-dcf8183a62bd','2026-11-12 10:26:15.325','2026-11-12 10:26:15.325',NULL,1,'2026-11-12 10:26:15.325'),(4,10,'CASH','SUCCESS',32000.00,32000.00,0.00,'ec68e231-eb3e-4c50-bdb8-724e280e366b','2026-11-19 03:15:16.655','2026-11-19 03:15:16.655',NULL,1,'2026-11-19 03:15:16.655'),(5,45,'CASH','SUCCESS',32000.00,100000.00,68000.00,'d273fe22-d909-450d-80e2-ec98f4ae4652','2026-11-24 16:36:05.927','2026-11-24 16:36:05.927',NULL,1,'2026-11-24 16:36:05.927'),(6,44,'CASH','SUCCESS',76800.00,100000.00,23200.00,'2245eefb-763e-4d94-80fe-adcbfb93f435','2026-11-24 16:45:10.159','2026-11-24 16:45:10.159',NULL,1,'2026-11-24 16:45:10.159');
/*!40000 ALTER TABLE `payments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `permissions`
--

DROP TABLE IF EXISTS `permissions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `permissions` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(60) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `permissions`
--

LOCK TABLES `permissions` WRITE;
/*!40000 ALTER TABLE `permissions` DISABLE KEYS */;
INSERT INTO `permissions` VALUES (1,'SALE_CREATE','Bán hàng tại quầy'),(2,'SHIFT_OPEN','Mở ca của mình'),(3,'INVOICE_READ','Xem hóa đơn theo phạm vi vai trò'),(4,'PRODUCT_MANAGE','Quản lý sản phẩm'),(5,'ACCOUNT_MANAGE','Tạo và khóa tài khoản');
/*!40000 ALTER TABLE `permissions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `product_categories`
--

DROP TABLE IF EXISTS `product_categories`;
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
) ENGINE=InnoDB AUTO_INCREMENT=22 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `product_categories`
--

LOCK TABLES `product_categories` WRITE;
/*!40000 ALTER TABLE `product_categories` DISABLE KEYS */;
INSERT INTO `product_categories` VALUES (1,'DAIRY','Sữa và trứng','ACTIVE'),(2,'FOOD','Thực phẩm','ACTIVE'),(3,'DRINK','Đồ uống','ACTIVE'),(4,'UNCLASSIFIED','Chưa phân loại','ACTIVE'),(5,'VEGETABLE','Rau củ','ACTIVE'),(6,'FRUIT','Trái cây','ACTIVE'),(7,'MEAT','Thịt và gia cầm','ACTIVE'),(8,'SEAFOOD','Thủy hải sản','ACTIVE'),(9,'FROZEN','Thực phẩm đông lạnh','ACTIVE'),(10,'CANNED','Đồ hộp','ACTIVE'),(11,'INSTANT','Thực phẩm ăn liền','ACTIVE'),(12,'RICE_GRAIN','Gạo và ngũ cốc','ACTIVE'),(13,'SEASONING','Gia vị và dầu ăn','ACTIVE'),(14,'BAKERY','Bánh mì và bánh tươi','ACTIVE'),(15,'SNACK','Bánh kẹo và đồ ăn vặt','ACTIVE'),(16,'PERSONAL_CARE','Chăm sóc cá nhân','ACTIVE'),(17,'CLEANING','Giặt giũ và vệ sinh nhà','ACTIVE'),(18,'HOUSEHOLD','Đồ gia dụng','ACTIVE'),(19,'BABY','Sản phẩm mẹ và bé','ACTIVE'),(20,'PET','Đồ dùng và thức ăn thú cưng','ACTIVE'),(21,'STATIONERY','Văn phòng phẩm','ACTIVE');
/*!40000 ALTER TABLE `product_categories` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `products`
--

DROP TABLE IF EXISTS `products`;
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
) ENGINE=InnoDB AUTO_INCREMENT=40 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `products`
--

LOCK TABLES `products` WRITE;
/*!40000 ALTER TABLE `products` DISABLE KEYS */;
INSERT INTO `products` VALUES (1,'SP001','8934673120012','Sữa tươi Vinamilk 1L',1,1,32000.00,93.000,0.000,'ACTIVE',NULL,'2026-11-06 06:49:35.000','2026-11-24 16:45:10.159',NULL),(2,'SP002','8934588010011','Bánh quy bơ Cosy 200g',2,1,20000.00,39.000,0.000,'ACTIVE',NULL,'2026-11-06 06:49:35.000','2026-11-06 07:25:48.906',NULL),(3,'SP003','8934803040011','Nước suối Aquafina 500ml',3,2,6000.00,118.000,0.000,'ACTIVE',NULL,'2026-11-06 06:49:35.000','2026-11-12 10:26:15.325',NULL),(4,'SP004','8934563130012','Mì Hảo Hảo tôm chua cay',2,3,4500.00,156.000,0.000,'ACTIVE',NULL,'2026-11-06 06:49:35.000','2026-11-06 06:49:35.000',NULL),(5,'SP005','8936017360012','Dầu ăn Simply 1L',2,2,52000.00,17.000,0.000,'ACTIVE',NULL,'2026-11-06 06:49:35.000','2026-11-06 07:25:48.906',NULL),(18,'SP006','8930000000006','Trứng gà hộp 10 quả',1,1,35000.00,40.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(19,'SP007','8930000000007','Sữa chua có đường 100g',1,1,7000.00,60.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(20,'SP008','8930000000008','Phô mai lát 200g',1,1,48000.00,25.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(21,'SP009','8930000000009','Sữa đặc có đường 380g',1,1,28000.00,35.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(22,'SP010','8930000000010','Bơ thực vật 200g',1,1,22000.00,30.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(23,'SP011','8930000000011','Gạo thơm 5kg',2,1,115000.00,20.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(24,'SP012','8930000000012','Đường trắng 1kg',2,1,24000.00,45.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(25,'SP013','8930000000013','Muối i-ốt 500g',2,1,8000.00,50.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(26,'SP014','8930000000014','Nước mắm 500ml',2,2,32000.00,28.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(27,'SP015','8930000000015','Tương ớt 250g',2,1,15000.00,32.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(28,'SP016','8930000000016','Bánh mì sandwich',2,1,26000.00,18.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(29,'SP017','8930000000017','Bánh snack khoai tây',2,1,12000.00,55.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(30,'SP018','8930000000018','Cà phê hòa tan hộp 20 gói',2,1,65000.00,22.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(31,'SP019','8930000000019','Mì ly',2,3,12000.00,48.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(32,'SP020','8930000000020','Bột giặt 800g',2,1,52000.00,16.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(33,'SP021','8930000000021','Nước cam 1L',3,2,28000.00,24.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(34,'SP022','8930000000022','Trà xanh đóng chai 500ml',3,2,10000.00,40.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(35,'SP023','8930000000023','Nước tăng lực 250ml',3,2,12000.00,36.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(36,'SP024','8930000000024','Nước ngọt có ga 330ml',3,2,11000.00,42.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(37,'SP025','8930000000025','Nước khoáng 1.5L',3,2,9000.00,30.000,0.000,'ACTIVE',NULL,'2026-11-12 16:58:56.000','2026-11-12 16:58:56.000',NULL),(38,'SPC4D311DB5BCB4B79B2','1515641651','Pizza',4,3,10000.00,10.000,0.000,'ACTIVE',NULL,'2026-11-15 09:16:14.039','2026-11-15 09:16:14.039',NULL),(39,'SP98B6EB8B14B54F689D','AUTO-1795058776383','Sữa kiểm thử',4,3,20000.00,10.000,0.000,'ACTIVE',NULL,'2026-11-19 03:26:16.558','2026-11-19 03:26:16.558',NULL);
/*!40000 ALTER TABLE `products` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `promotion_products`
--

DROP TABLE IF EXISTS `promotion_products`;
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

--
-- Dumping data for table `promotion_products`
--

LOCK TABLES `promotion_products` WRITE;
/*!40000 ALTER TABLE `promotion_products` DISABLE KEYS */;
INSERT INTO `promotion_products` VALUES (1,1),(2,3);
/*!40000 ALTER TABLE `promotion_products` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `promotions`
--

DROP TABLE IF EXISTS `promotions`;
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
) ENGINE=InnoDB AUTO_INCREMENT=17 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `promotions`
--

LOCK TABLES `promotions` WRITE;
/*!40000 ALTER TABLE `promotions` DISABLE KEYS */;
INSERT INTO `promotions` VALUES (1,'KM20','Siêu sale giảm giá 20%',20.00,'2026-11-23 23:40:44.000','2026-12-24 23:40:44.000','ENABLED',NULL,'PRODUCT',0),(2,'KM10','Giảm giá 10% đồ uống',10.00,'2026-11-23 23:40:44.000','2026-12-24 23:40:44.000','ENABLED',NULL,'PRODUCT',0),(4,'1111','11.11',20.00,'2026-11-11 04:39:00.000','2026-11-30 04:40:00.000','ENABLED',NULL,'ORDER',3),(15,'10K','10k',10.00,'2026-11-30 04:17:00.000','2026-11-30 04:19:00.000','ENABLED',NULL,'ORDER',3),(16,'10CHUC','10chuc',10.00,'2026-11-30 04:19:00.000','2026-11-30 04:21:00.000','ENABLED',NULL,'ORDER',3);
/*!40000 ALTER TABLE `promotions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `registers`
--

DROP TABLE IF EXISTS `registers`;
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `registers`
--

LOCK TABLES `registers` WRITE;
/*!40000 ALTER TABLE `registers` DISABLE KEYS */;
INSERT INTO `registers` VALUES (1,'Q01','Quầy 1','ACTIVE'),(2,'Q02','Quầy 2','ACTIVE');
/*!40000 ALTER TABLE `registers` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `role_permissions`
--

DROP TABLE IF EXISTS `role_permissions`;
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

--
-- Dumping data for table `role_permissions`
--

LOCK TABLES `role_permissions` WRITE;
/*!40000 ALTER TABLE `role_permissions` DISABLE KEYS */;
INSERT INTO `role_permissions` VALUES (1,1),(1,2),(1,3),(2,3),(2,4),(3,5);
/*!40000 ALTER TABLE `role_permissions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `roles`
--

DROP TABLE IF EXISTS `roles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `roles` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(40) NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `roles`
--

LOCK TABLES `roles` WRITE;
/*!40000 ALTER TABLE `roles` DISABLE KEYS */;
INSERT INTO `roles` VALUES (1,'CASHIER','Thu ngân',NULL),(2,'MANAGER','Quản lý',NULL),(3,'ADMIN','Quản trị tài khoản',NULL);
/*!40000 ALTER TABLE `roles` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `shifts`
--

DROP TABLE IF EXISTS `shifts`;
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `shift_no` (`shift_no`),
  UNIQUE KEY `open_request_key` (`open_request_key`),
  UNIQUE KEY `uq_open_employee` (`open_employee_id`),
  KEY `employee_id` (`employee_id`),
  KEY `register_id` (`register_id`),
  CONSTRAINT `shifts_ibfk_1` FOREIGN KEY (`employee_id`) REFERENCES `employees` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `shifts_ibfk_2` FOREIGN KEY (`register_id`) REFERENCES `registers` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `shifts_chk_1` CHECK ((`opening_cash` >= 0)),
  CONSTRAINT `shifts_chk_2` CHECK ((((`status` = _utf8mb4'OPEN') and (`closed_at` is null) and (`closing_revenue` is null) and (`closing_cash_sales` is null) and (`closing_expected_cash` is null) and (`closing_actual_cash` is null) and (`closing_difference` is null)) or ((`status` = _utf8mb4'CLOSED') and (`closed_at` is not null) and (`closed_at` >= `opened_at`) and (`closing_revenue` is not null) and (`closing_revenue` >= 0) and (`closing_cash_sales` is not null) and (`closing_cash_sales` >= 0) and (`closing_expected_cash` is not null) and (`closing_actual_cash` is not null) and (`closing_expected_cash` >= 0) and (`closing_actual_cash` >= 0) and (`closing_difference` is not null) and (`closing_difference` = (`closing_actual_cash` - `closing_expected_cash`)) and (`closing_expected_cash` = (`opening_cash` + `closing_cash_sales`)))))
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `shifts`
--

LOCK TABLES `shifts` WRITE;
/*!40000 ALTER TABLE `shifts` DISABLE KEYS */;
INSERT INTO `shifts` (`id`, `shift_no`, `employee_id`, `register_id`, `status`, `open_request_key`, `opened_at`, `closed_at`, `opening_cash`, `closing_revenue`, `closing_cash_sales`, `closing_expected_cash`, `closing_actual_cash`, `closing_difference`) VALUES (1,'CA-5487f314be7044e0a764bbaf',1,1,'OPEN','d2bcea64-4df9-4a9b-8cae-9b421d2f713a','2026-11-06 07:24:26.838',NULL,1000000.00,NULL,NULL,NULL,NULL,NULL),(2,'CA-874e78ba61a844e8b73c051a',2,2,'OPEN','9f508962-153a-4d8f-bb48-d33b90f00a77','2026-11-12 12:23:21.129',NULL,500000.00,NULL,NULL,NULL,NULL,NULL);
/*!40000 ALTER TABLE `shifts` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `units`
--

DROP TABLE IF EXISTS `units`;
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
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `units`
--

LOCK TABLES `units` WRITE;
/*!40000 ALTER TABLE `units` DISABLE KEYS */;
INSERT INTO `units` VALUES (1,'HOP','Hộp',0),(2,'CHAI','Chai',0),(3,'CAI','Cái',0),(4,'KG','Kilôgam',3);
/*!40000 ALTER TABLE `units` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping events for database 'pos'
--

--
-- Dumping routines for database 'pos'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-03  7:55:57
