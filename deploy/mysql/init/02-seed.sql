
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

LOCK TABLES `user` WRITE;
/*!40000 ALTER TABLE `user` DISABLE KEYS */;
INSERT INTO `user` (`id`, `phone`, `password`, `nickname`, `avatar`, `balance`, `user_type`, `status`, `created_at`, `updated_at`, `deleted_flag`) VALUES (1,'13900000010','$2a$10$MHUq3VfTM1EJjD6WHRx0x.BGkkyLRb1FN7kITdl1N2NNR35ACPlm2','测试买家01',NULL,0.00,2,1,'2026-09-28 20:14:55','2026-10-23 17:41:38',0),(3,'13900000003','$2a$10$PrnH2AhRDX1dT3M/zZZVLuDbwWGlAT.enSald2YXvIZytFTRtzMTi','测试商家',NULL,0.00,2,1,'2026-10-01 12:35:26','2026-11-29 23:49:03',0),(4,'13900000011','$2a$10$UTmzny1KUIkYPaHHqwuNQuqB2.4CdHqlyj9m/aqaS80r6z8tU93W2','测试商家02',NULL,0.00,2,1,'2026-10-29 17:44:29','2026-11-10 16:05:13',0),(5,'13900000009','$2a$10$aZJj3OHLWZi.PHn7jFSxbecxwG3iMveTPm/TpkgyUR7GVKZiJ26zq','管理',NULL,0.00,9,1,'2026-11-01 09:51:46','2026-11-30 15:48:03',0),(6,'13900000016','$2a$10$ILvT3H.BjA8DH/quk2jt7uNZsJAbqgTjx56knG3M2mTaESVA1A2Au','测试买家02',NULL,0.00,1,1,'2026-11-10 17:06:36','2026-11-10 17:06:36',0),(7,'13900000017','$2a$10$LZCw5v8rw9o4o/3iKAsQXeR7KFP7MriEoPmzFVkF/eaKHMQZWHR8e','测试买家03',NULL,0.00,1,1,'2026-11-10 17:20:42','2026-11-10 17:20:42',0),(8,'13900000018','$2a$10$bQmWV9Q1QQkjbLAe3KYbwuaDvSR1bRrd1.JALKxO2Wbgc7gwDVqxO','测试买家04',NULL,0.00,1,1,'2026-11-10 17:22:29','2026-11-10 17:22:29',0),(9,'13900000002','$2a$10$Lk.bb3P3NFPUP4G3SVgfZuycz41by8TGHNrVIBqOiZ6lPEVN9ELne','测试买家06',NULL,0.00,1,1,'2026-11-29 15:37:23','2026-11-29 15:37:23',0),(10,'13900000004','$2a$10$TYiv0gXz5PfiDcoXdTJ3aebcvcu/ztJJFerR.qRy7Kmt36JaI6QQi','测试买家07',NULL,0.00,1,1,'2026-11-29 15:42:09','2026-11-29 15:42:09',0),(11,'13900000012','$2a$10$MyztpBoVxItgKqzoEp3dR.p7AlVWGBTTGZ899i1zMdQJEZWJoQZLC','测试买家05',NULL,0.00,1,1,'2026-11-29 15:43:53','2026-11-29 15:43:53',0),(12,'13900000013','$2a$10$CSP/Imdbj2xolRyT8Tc.veyBSXPemphJpm4O9Q04xgqoV1uYH3jaq','测试买家04',NULL,100.00,1,1,'2026-11-29 21:43:59','2026-12-02 12:28:33',0),(13,'13900000001','$2a$10$aZJj3OHLWZi.PHn7jFSxbecxwG3iMveTPm/TpkgyUR7GVKZiJ26zq','测试买家',NULL,0.00,1,1,'2026-11-29 21:48:21','2026-12-02 00:38:24',0);
/*!40000 ALTER TABLE `user` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `merchant` WRITE;
/*!40000 ALTER TABLE `merchant` DISABLE KEYS */;
INSERT INTO `merchant` (`id`, `user_id`, `shop_name`, `logo`, `created_at`, `deleted_flag`) VALUES (1,3,'测试数码旗舰店','https://img.alicdn.com/bao/uploaded/i4/1/O1CN01.jpg','2026-10-01 11:37:35',0),(4,1,'耐克旗舰店','https://img.shetu66.com/2023/06/28/1687934804170757.jpg','2026-10-23 17:41:38',0),(8,4,'测试旗舰店','https://img95.699pic.com/photo/50059/8720.jpg_wh860.jpg','2026-11-10 16:05:14',0);
/*!40000 ALTER TABLE `merchant` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `category` WRITE;
/*!40000 ALTER TABLE `category` DISABLE KEYS */;
INSERT INTO `category` (`id`, `parent_id`, `name`, `level`, `sort`, `created_at`) VALUES (1,0,'日用百货',1,30,'2026-09-30 20:36:59'),(2,0,'手机数码',1,10,'2026-09-30 20:36:59'),(3,0,'家用电器',1,20,'2026-09-30 20:36:59'),(4,2,'手机',2,1,'2026-09-30 20:36:59'),(5,2,'电脑办公',2,2,'2026-09-30 20:36:59'),(6,3,'电视',2,1,'2026-09-30 20:36:59'),(7,3,'冰箱',2,2,'2026-09-30 20:36:59'),(9,1,'洗发护发',2,2,'2026-09-30 20:36:59'),(10,0,'服饰',1,31,'2026-11-01 18:02:34'),(11,10,'外套',2,1,'2026-11-01 18:06:54'),(12,10,'上装',2,2,'2026-11-01 18:09:32');
/*!40000 ALTER TABLE `category` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `spu` WRITE;
/*!40000 ALTER TABLE `spu` DISABLE KEYS */;
INSERT INTO `spu` (`id`, `merchant_id`, `category_id`, `title`, `subtitle`, `main_image`, `images`, `details`, `sales`, `status`, `created_at`, `updated_at`, `deleted_flag`) VALUES (1,1,4,'测试手机 Pro','高性能旗舰手机','https://img.alicdn.com/bao/uploaded/i4/1/O1CN01.jpg',NULL,NULL,130,1,'2026-10-01 11:37:35','2026-12-01 22:45:21',0),(2,1,6,'测试智能电视','超高清护眼大屏','https://img.alicdn.com/bao/uploaded/i4/2/O1CN01.jpg',NULL,NULL,53,1,'2026-09-01 11:37:35','2026-12-01 23:51:34',0),(3,4,1,'夏季纯棉T恤','极互相关于就现在离开意识伟大全部','https://ts1.tc.mm.bing.net/th/id/OIP-C.agDelZtYARCHk7NE7ymIrQHaEx?r=0&rs=1&pid=ImgDetMain&o=7&rm=3','[https://loremflickr.com/400/400?lock=91642389303445.png, https://loremflickr.com/400/400?lock=8994069013382857.png, https://loremflickr.com/400/400?lock=3756517442261202.png]','nulla',0,0,'2026-10-25 14:02:20','2026-10-25 17:57:37',1),(4,4,1,'然而只要从哼特地甚至好些逐步抽','只要围绕着嗯敢情好些','https://tse4-mm.cn.bing.net/th/id/OIP-C.HFWfDG9sr_J851x2ksUnYgHaE7?w=279&h=185&c=7&r=0&o=7&dpr=2&pid=1.7&rm=3.png','[https://loremflickr.com/400/400?lock=920463830820545.png]','aliquip veniam enim Ut',0,0,'2026-10-25 15:00:28','2026-10-25 17:13:03',0),(5,4,2,'冬季衣服','便宜','https://loremflickr.com/400/400?lock=2315984362049601.png','[https://loremflickr.com/400/400?lock=1048878190217214.jpg, https://loremflickr.com/400/400?lock=3140474875375436.jpg, https://loremflickr.com/400/400?lock=7256447357453726.jpg]','oasdoaisjdoim Ut',0,1,'2026-10-25 15:02:33','2026-10-27 09:10:28',0),(6,1,5,'测试耳机','',NULL,'[]',NULL,0,0,'2026-11-30 15:35:07','2026-11-30 15:38:21',1),(7,1,4,'真不错','厉害','/uploads/product/20261201/6ac79f059c1b47e3aa5d8f750bde0a7a.jpg','/uploads/product/20261201/adc8b9ccaaa7438c9deee925f1707cb7.jpg','厉害了',0,1,'2026-12-01 18:15:21','2026-12-01 18:16:12',0);
/*!40000 ALTER TABLE `spu` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `sku` WRITE;
/*!40000 ALTER TABLE `sku` DISABLE KEYS */;
INSERT INTO `sku` (`id`, `spu_id`, `specs`, `price`, `stock`, `locked_stock`, `image`, `status`, `created_at`, `updated_at`, `deleted_flag`) VALUES (104,2,'{\"尺寸\": \"65寸\"}',2999.00,800,0,'https://img.alicdn.com/bao/uploaded/i4/2/O1CN01_65.jpg',0,'2026-10-01 11:37:35','2026-10-30 10:17:50',0),(105,3,'黑色色/XL',19.90,100,0,'https://loremflickr.com/400/400?lock=291553311062220.png',0,'2026-10-25 14:02:20','2026-10-25 14:02:20',0),(106,3,'红色/XL',29.90,500,0,'https://loremflickr.com/400/400?lock=4626540940318727.png',0,'2026-10-25 14:02:20','2026-10-25 14:02:20',0),(107,4,'灰色色/XL',39.90,100,0,'https://loremflickr.com/400/400?lock=291553311062220.png',1,'2026-10-25 15:00:28','2026-10-25 15:00:28',0),(108,5,'灰色色/XL',39.90,98,0,NULL,1,'2026-10-25 15:02:33','2026-11-29 23:39:52',0),(109,5,'红色/XL',29.90,500,0,'https://loremflickr.com/400/400?lock=2672862888453586.png',0,'2026-10-27 09:33:52','2026-10-27 09:33:52',0),(110,4,'白色/XL',29.99,5000,0,NULL,0,'2026-10-27 09:52:46','2026-10-27 09:52:46',0),(115,4,'蓝色/XL',29.90,500,0,'https://loremflickr.com/400/400?lock=5875659286265200.png',0,'2026-10-27 10:15:52','2026-10-27 10:15:52',0),(117,2,'绿色',3000.00,93,0,'https://loremflickr.com/400/400?lock=291553311062220.png',1,'2026-10-31 09:59:24','2026-12-02 00:29:40',0),(118,6,'标准版',99.00,10,0,NULL,1,'2026-11-30 15:35:07','2026-11-30 15:38:21',1),(120,7,'黑色',1999.00,100,0,NULL,1,'2026-12-01 18:15:21','2026-12-01 18:15:21',0);
/*!40000 ALTER TABLE `sku` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `coupon` WRITE;
/*!40000 ALTER TABLE `coupon` DISABLE KEYS */;
INSERT INTO `coupon` (`id`, `title`, `type`, `condition_amount`, `discount_amount`, `discount_rate`, `valid_from`, `valid_to`, `total`, `issued`, `created_at`) VALUES (1,'满减券',1,2000.00,1000.00,NULL,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),100,0,'2026-10-07 11:09:00'),(2,'新人专享满减券',1,30.00,5.00,NULL,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),10000,1257,'2026-10-21 16:17:14'),(3,'通用满100减20券',1,100.00,20.00,NULL,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),5000,3210,'2026-10-21 16:17:14'),(4,'通用8折折扣券',2,50.00,NULL,0.80,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),8000,4521,'2026-10-21 16:17:14'),(5,'大额满500减100券',1,500.00,100.00,NULL,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),2000,892,'2026-10-21 16:17:14'),(6,'全场95折无门槛券',2,0.00,NULL,0.95,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),20000,15680,'2026-10-21 16:17:14'),(7,'生鲜品类满80减15券',1,80.00,15.00,NULL,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),3000,1120,'2026-10-21 16:17:14'),(8,'双11限时7折券',2,200.00,NULL,0.70,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),1000,980,'2026-10-21 16:17:14'),(9,'老用户回馈满200减30券',1,200.00,30.00,NULL,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),6000,2340,'2026-10-21 16:17:14'),(10,'首单立减10元券',1,0.00,10.00,NULL,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),5000,3670,'2026-10-21 16:17:14'),(11,'会员专属9折券',2,100.00,NULL,0.90,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),4000,1850,'2026-10-21 16:17:14'),(12,'舞敢情那到那哎呀',1,1000.00,200.00,NULL,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),1000,0,'2026-11-07 23:47:48'),(13,'折扣券12',2,NULL,NULL,0.95,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),1000,0,'2026-11-07 23:55:13'),(14,'折扣券4折',2,NULL,NULL,0.40,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),1000,0,'2026-11-12 22:52:58'),(15,'满减券满200减20',1,200.00,20.00,NULL,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),100,0,'2026-11-12 22:53:58');
/*!40000 ALTER TABLE `coupon` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `groupon_define` WRITE;
/*!40000 ALTER TABLE `groupon_define` DISABLE KEYS */;
INSERT INTO `groupon_define` (`id`, `sku_id`, `spu_id`, `group_price`, `target_count`, `expire_hours`, `start_time`, `end_time`, `status`, `created_at`) VALUES (1,100,1,3699.00,2,24,'2026-10-01 00:00:00','2026-12-31 23:59:59',1,'2026-10-01 11:37:35'),(2,104,2,2099.00,3,24,'2026-10-01 00:00:00','2026-12-31 23:59:59',0,'2026-10-01 11:37:35'),(4,117,2,2999.00,2,4,'2026-11-29 00:00:00','2026-12-10 23:59:59',1,'2026-11-30 15:39:59');
/*!40000 ALTER TABLE `groupon_define` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `user_address` WRITE;
/*!40000 ALTER TABLE `user_address` DISABLE KEYS */;
INSERT INTO `user_address` (`id`, `user_id`, `receiver_name`, `receiver_phone`, `province`, `city`, `district`, `detail`, `is_default`, `created_at`, `updated_at`, `deleted_flag`) VALUES (1,1,'测试收货人1','13900000003','浙江省','杭州市','萧山区','测试路1号',1,'2026-09-30 15:09:49','2026-09-30 18:23:12',0),(2,1,'张无忌','13900000014','广东省','广州市','海珠区','测试路2号',0,'2026-09-30 15:09:49','2026-09-30 18:23:12',0),(3,1,'张三','13900000015','广东省','深圳市','南山区','测试路3号',0,'2026-09-30 15:09:49','2026-09-30 15:09:49',0),(4,1,'测试收货人2','13900000010','广东省','潮州市','潮安区','测试路4号',0,'2026-09-30 17:14:47','2026-09-30 17:14:47',0),(6,3,'测试收货人3','13900000010','广东省','潮州市','潮安区','测试路3号',1,'2026-10-18 15:27:20','2026-10-18 15:27:20',0),(7,4,'测试收货人4','13900000011','广东省','深圳市','南山区','测试路5号',1,'2026-10-29 17:45:53','2026-10-29 17:45:53',0),(8,13,'张三','13900000010','广东省','深圳市','南山区','测试路6号',1,'2026-11-29 23:24:56','2026-11-30 15:09:47',0),(11,9,'测试买家2','13900000002','广东省','深圳市','南山区','深圳市南山区测试街道123号',1,'2026-11-30 16:46:57','2026-11-30 16:46:57',0);
/*!40000 ALTER TABLE `user_address` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

