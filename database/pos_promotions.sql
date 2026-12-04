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
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-03  8:51:01
