-- =====================================================================
--  PREMIUM EARRINGS E-COMMERCE  |  MySQL 8 (Aiven compatible)
--  Full schema for all 6 backend services.
--
--  IMPORTANT NAMING NOTE
--  ---------------------
--  `user`, `order` and `status` are reserved words in MySQL 8.
--  We therefore name the physical tables `users`, `orders` and use
--  `order_status` for the status column so the schema can be used
--  without backticks everywhere. The Java entities still expose the
--  exact field names required by the spec (Userid, Oid, Status, ...).
--
--  Table -> owning service
--  -----------------------
--  users            -> user-service      (written by user-service,
--                                           read-only by auth-service)
--  auth             -> auth-service
--  category         -> product-service
--  product          -> product-service   (read-only by cart-service
--                                           and order-service)
--  product_image    -> product-service
--  cart             -> cart-service      (read-only + cleared by
--                                           order-service)
--  orders           -> order-service
--  order_items      -> order-service
--  payment          -> payment-service
-- =====================================================================

CREATE DATABASE IF NOT EXISTS earrings_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE earrings_db;

-- ---------------------------------------------------------------------
-- 1. users  (user-service)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
  userid       BIGINT       NOT NULL AUTO_INCREMENT,
  username     VARCHAR(100) NOT NULL,
  email        VARCHAR(190) NOT NULL,
  password     VARCHAR(100) NOT NULL,          -- BCrypt hash, never plain text
  ph_no        VARCHAR(20)  NOT NULL,
  address      VARCHAR(500) NOT NULL,
  role         VARCHAR(20)  NOT NULL DEFAULT 'CUSTOMER',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                            ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (userid),
  UNIQUE KEY uk_users_email (email),
  KEY idx_users_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- 2. auth  (auth-service)  -- one active session row per issued JWT
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS auth (
  tid         BIGINT   NOT NULL AUTO_INCREMENT,
  userid      BIGINT   NOT NULL,
  token       TEXT     NOT NULL,               -- the signed JWT
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  expired_at  DATETIME NOT NULL,
  PRIMARY KEY (tid),
  KEY idx_auth_userid (userid),
  KEY idx_auth_expired_at (expired_at),
  CONSTRAINT fk_auth_user FOREIGN KEY (userid) REFERENCES users (userid)
    ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- 3. category  (product-service)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS category (
  cid          BIGINT       NOT NULL AUTO_INCREMENT,
  cname        VARCHAR(120) NOT NULL,
  cdescription VARCHAR(500) DEFAULT NULL,
  PRIMARY KEY (cid),
  UNIQUE KEY uk_category_name (cname)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- 4. product  (product-service)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS product (
  pid          BIGINT         NOT NULL AUTO_INCREMENT,
  pname        VARCHAR(200)   NOT NULL,
  pprice       DECIMAL(10, 2) NOT NULL,
  pdescription VARCHAR(1000)  DEFAULT NULL,
  pcategoryid  BIGINT         NOT NULL,
  created_at   DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (pid),
  KEY idx_product_category (pcategoryid),
  CONSTRAINT fk_product_category FOREIGN KEY (pcategoryid) REFERENCES category (cid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- 5. product_image  (product-service)   Product 1 --- * Product_Image
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS product_image (
  imgid   BIGINT       NOT NULL AUTO_INCREMENT,
  pid     BIGINT       NOT NULL,
  imgurl  VARCHAR(500) NOT NULL,
  PRIMARY KEY (imgid),
  KEY idx_product_image_product (pid),
  CONSTRAINT fk_product_image_product FOREIGN KEY (pid) REFERENCES product (pid)
    ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- 6. cart  (cart-service)   Users 1 --- * Cart --- 1 Products
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS cart (
  cid       BIGINT NOT NULL AUTO_INCREMENT,
  userid    BIGINT NOT NULL,
  pid       BIGINT NOT NULL,
  quantity  INT    NOT NULL DEFAULT 1,
  added_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (cid),
  UNIQUE KEY uk_cart_userid_pid (userid, pid),   -- one row per product per user
  KEY idx_cart_pid (pid),
  CONSTRAINT fk_cart_user FOREIGN KEY (userid) REFERENCES users (userid)
    ON DELETE CASCADE,
  CONSTRAINT fk_cart_product FOREIGN KEY (pid) REFERENCES product (pid)
    ON DELETE CASCADE,
  CONSTRAINT chk_cart_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- 7. orders  (order-service)   Users 1 --- * Orders
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS orders (
  oid                BIGINT         NOT NULL AUTO_INCREMENT,
  userid             BIGINT         NOT NULL,
  order_status       VARCHAR(20)    NOT NULL DEFAULT 'CREATED',
  -- The three amounts are stored separately on purpose.
  --   subtotal_amount  = sum of the order_items line totals
  --   shipping_amount  = what delivery costs for THIS order, frozen at
  --                      checkout (0 when the order qualified for free
  --                      shipping, which is why it cannot be recomputed
  --                      from the threshold alone later)
  --   total_amount     = subtotal_amount + shipping_amount
  -- This is the amount payment-service converts to paise and charges, so
  -- it must equal what the customer was shown in the cart. Keeping the
  -- breakdown means a disputed charge can be explained afterwards.
  subtotal_amount    DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
  shipping_amount    DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
  total_amount       DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
  razorpay_order_id  VARCHAR(100)            DEFAULT NULL,
  razorpay_payment_id VARCHAR(100)           DEFAULT NULL,
  created_at         DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at         DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP
                                     ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (oid),
  KEY idx_orders_userid (userid),
  KEY idx_orders_status (order_status),
  CONSTRAINT fk_orders_user FOREIGN KEY (userid) REFERENCES users (userid)
    ON DELETE CASCADE,
  CONSTRAINT chk_orders_status CHECK (order_status IN ('CREATED', 'SUCCESS', 'FAILED')),
  CONSTRAINT chk_orders_amounts CHECK (subtotal_amount >= 0
                                   AND shipping_amount >= 0
                                   AND total_amount = subtotal_amount + shipping_amount)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- 8. order_items  (order-service)   Orders 1 --- * Order_Items
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_items (
  oiid      BIGINT         NOT NULL AUTO_INCREMENT,
  oid       BIGINT         NOT NULL,
  pid       BIGINT         NOT NULL,
  pname     VARCHAR(200)   NOT NULL,          -- snapshot at purchase time
  pprice    DECIMAL(10, 2) NOT NULL,          -- snapshot at purchase time
  quantity  INT            NOT NULL,
  PRIMARY KEY (oiid),
  KEY idx_order_items_order (oid),
  KEY idx_order_items_product (pid),
  CONSTRAINT fk_order_items_order FOREIGN KEY (oid) REFERENCES orders (oid)
    ON DELETE CASCADE,
  CONSTRAINT fk_order_items_product FOREIGN KEY (pid) REFERENCES product (pid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- 9. payment  (payment-service)
--    result: 1 = SUCCESS, 0 = FAILURE
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS payment (
  payid               BIGINT         NOT NULL AUTO_INCREMENT,
  oid                 BIGINT         NOT NULL,
  userid              BIGINT         NOT NULL,
  amount              DECIMAL(10, 2) NOT NULL,
  currency            VARCHAR(10)    NOT NULL DEFAULT 'INR',
  razorpay_order_id   VARCHAR(100)   NOT NULL,
  razorpay_payment_id VARCHAR(100)            DEFAULT NULL,
  result              INT            NOT NULL DEFAULT 0,   -- 1 = SUCCESS, 0 = FAILURE
  failure_reason      VARCHAR(255)            DEFAULT NULL,
  created_at          DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (payid),
  KEY idx_payment_order (oid),
  UNIQUE KEY uk_payment_razorpay_order (razorpay_order_id),
  CONSTRAINT chk_payment_result CHECK (result IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================================
--  Seed data (idempotent -- safe to run more than once)
-- =====================================================================

INSERT INTO category (cid, cname, cdescription) VALUES
  (1, 'Stud Earrings',     'Delicate everyday studs crafted for understated elegance.'),
  (2, 'Hoop Earrings',     'Classic hoops with a modern, lightweight finish.'),
  (3, 'Drop Earrings',     'Statement drops that frame the face beautifully.'),
  (4, 'Jhumka Earrings',   'Traditional jhumkas with intricate bell detailing.'),
  (5, 'Chandbali Earrings','Royal chandbali silhouettes for festive occasions.'),
  (6, 'Statement Earrings','Bold, artistic pieces made to be noticed.')
ON DUPLICATE KEY UPDATE cdescription = VALUES(cdescription);

INSERT INTO product (pid, pname, pprice, pdescription, pcategoryid) VALUES
  (1,  'Aurora Pearl Studs',             699.00,  'Luminous freshwater pearl studs set on 14k gold-plated sterling silver. Lightweight enough for all-day wear.', 1),
  (2,  'Solitaire Sparkle Studs',        549.00,  'A single brilliant-cut CZ in a four-prong setting. The perfect everyday pair.', 1),
  (3,  'Petite Floral Gold Studs',       599.00,  'Dainty floral motif studs with micro-pavé detailing in 18k yellow gold polish.', 1),
  (4,  'Celestial Starburst Studs',      749.00,  'Radiant eight-point starburst studs accented with high-clarity cubic zirconia.', 1),
  (5,  'Blush Quartz Cushion Studs',     699.00,  'Soft rose-tinted cushion cut quartz set in warm rose gold prongs.', 1),
  (6,  'Emerald Halo Mini Studs',        799.00,  'Deep simulated emerald center stone embraced by a delicate halo of brilliant stones.', 1),
  (7,  'Baroque Teardrop Studs',         749.00,  'Organic baroque-inspired silhouette with shimmering iridescent lustre.', 1),
  (8,  'Golden Knot Everyday Studs',     599.00,  'Intertwined love knot design cast in hypoallergenic 14k gold vermeil.', 1),
  (9,  'Sienna Gold Mini Hoops',         799.00,  '18mm sculpted hoops with a high-polish gold finish and click-through closure.', 2),
  (10, 'Twisted Rope Hoops',             949.00,  'Hand-twisted rope design in rose gold plating with a soft, satin drape.', 2),
  (11, 'Chunky Huggie Hoops',            849.00,  'Modern minimalist huggies with secure latch-back for effortless everyday elegance.', 2),
  (12, 'Pavé Crystal Tube Hoops',        1099.00, 'Slim hollow tube hoops encrusted with fine pave stones for subtle brilliance.', 2),
  (13, 'Textured Bamboo Hoops',          899.00,  'Artisan ribbed bamboo-inspired hoops with vintage warm gold oxidization.', 2),
  (14, 'Oval Ripple Contour Hoops',      999.00,  'Elongated oval hoops featuring undulating liquid-gold organic wave contours.', 2),
  (15, 'Pearl Charm Accent Hoops',       1149.00, 'Polished mini hoops adorned with detachable baroque pearl droplets.', 2),
  (16, 'Dual-Tone Interlock Hoops',      1199.00, 'Sophisticated intertwining loops of polished silver and radiant gold vermeil.', 2),
  (17, 'Midnight Cascade Drops',         1249.00, 'Graduated teardrop drops with deep sapphire-toned stones and a fine chain link.', 3),
  (18, 'Rosewater Layered Drops',        1099.00, 'Three delicate layers of blush-toned stones that catch the light with every movement.', 3),
  (19, 'Moonlit Prism Linear Drops',     1299.00, 'Architectural linear drops featuring faceted crystal prisms suspended on fine box chain.', 3),
  (20, 'Gilded Willow Leaf Drops',       1149.00, 'Fluid botanical leaf silhouettes articulated to sway gently with each step.', 3),
  (21, 'Amethyst Glow Chandelier Drops', 1399.00, 'Regal lavender amethyst drops paired with antique brass filigree accents.', 3),
  (22, 'Champagne Pearl Tassel Drops',   1299.00, 'Cascading fine seed pearls terminating in rich champagne gold bead caps.', 3),
  (23, 'Sapphire Silhouette Teardrops',  1349.00, 'Deep cobalt faceted teardrops framed in micro-claw settings.', 3),
  (24, 'Opaline Feather Filament Drops', 1199.00, 'Shimmering opalescent doublet stones dangling from whisper-thin gold ear wires.', 3),
  (25, 'Sunstone Horizon Fringe Drops',  1449.00, 'Warm sunstone baguettes arranged in a radiant horizon fringe design.', 3),
  (26, 'Meher Kundan Jhumkas',           1399.00, 'Traditional kundan-set jhumkas with ghungroo-inspired drops, hand-finished in Jaipur.', 4),
  (27, 'Noor Pearl Jhumkas',             1199.00, 'Pearl-fringed jhumkas with antique gold detailing for a soft, bridal finish.', 4),
  (28, 'Zari Dome Filigree Jhumkas',     1499.00, 'Intricately perforated golden dome jhumkas inspired by Mughal palace jaali arches.', 4),
  (29, 'Ruby Floret Tiered Jhumkas',     1599.00, 'Two-tiered jhumkas crowned with ruby-red stones and miniature suspended golden beads.', 4),
  (30, 'Kashmiri Lotus Silk Jhumkas',    1449.00, 'Delicate lotus motif studs supporting bell-shaped jhumkas accented with pastel green enamel.', 4),
  (31, 'Temple Heritage Kemp Jhumkas',   1699.00, 'Antique temple jewelry styling with deep crimson kemp stones and embossed deity motifs.', 4),
  (32, 'Gulabi Meena Mini Jhumkis',      1099.00, 'Charming lightweight jhumkis painted with Banarasi pink gulabi meenakari enamel work.', 4),
  (33, 'Chandrika Filigree Bell Jhumkas',1549.00, 'Moon-phase engraved upper posts with bell bottoms fringed with natural river pearls.', 4),
  (34, 'Sitara Polki Heritage Jhumkas',  1749.00, 'Opulent open-setting uncut polki glass stone jhumkas with emerald bead clusters.', 4),
  (35, 'Rajwada Chandbali',              1799.00, 'Grand chandbali earrings with kundan polki centres and pearl fringe. Made for weddings.', 5),
  (36, 'Meenakari Chandbali Pair',       1499.00, 'Enamel-meenakari detailing on a classic chandbali frame with antique gold finish.', 5),
  (37, 'Jodha Royal Crescent Chandbali', 1899.00, 'Regal double-crescent chandbali with intricate peacocks and dangling seed pearl fringes.', 5),
  (38, 'Rani Pink Gemstone Chandbali',   1649.00, 'Vibrant rani pink tourmaline-hued stones highlighted by micro-kundan craftsmanship.', 5),
  (39, 'Noorani Jadau Polki Chandbali',  1949.00, 'Heirloom-grade jadau polki work set in silver foil mounts with rich emerald drops.', 5),
  (40, 'Chanderi Gold Leaf Chandbali',   1399.00, 'Sleek, lightweight crescent silhouette adorned with brushed gold floral appliques.', 5),
  (41, 'Basra Pearl Arch Chandbali',     1749.00, 'A triple-tier crescent arch lined with exquisite lustrous miniature Basra pearls.', 5),
  (42, 'Firoza Turquoise Chandbali',     1599.00, 'Vibrant Persian turquoise stones nestled in an antiqued oxidized silver frame.', 5),
  (43, 'Sculpted Fan Earrings',          1499.00, 'Sculptural fan-shaped statement earrings in brushed gold with a bold silhouette.', 6),
  (44, 'Art Deco Emerald Drops',         1699.00, 'Geometric art-deco drops pairing deep emerald stones with baguette diamonds.', 6),
  (45, 'Solaris Hammered Disc Earrings', 1349.00, 'Oversized reflective discs hand-hammered to catch and refract ambient evening light.', 6),
  (46, 'Modernist Wire Sculpture Pairs', 1449.00, 'Continuous abstract line art forged from sturdy yet featherlight tempered brass.', 6),
  (47, 'Eclipse Agate Statement Hoops',  1599.00, 'Dramatic cutout statement rings featuring sliced natural black banded agate.', 6),
  (48, 'Baroque Golden Coral Earrings',  1799.00, 'Organic coral reef textures cast in high-relief gold with scattered baroque pearls.', 6),
  (49, 'Siren Song Fringe Statement',    1899.00, 'Dramatic shoulder-dusting liquid mesh fringe earrings for unforgettable red carpet nights.', 6),
  (50, 'Mosaic Byzantine Chandelier',    1999.00, 'Intricate Byzantine mosaic tilework reimagined in multifaceted gemstone clusters.', 6)
ON DUPLICATE KEY UPDATE
  pname = VALUES(pname),
  pprice = VALUES(pprice),
  pdescription = VALUES(pdescription),
  pcategoryid = VALUES(pcategoryid);

INSERT INTO product_image (imgid, pid, imgurl) VALUES
  (1,  1,  '/images/earrings/img1.jpeg'),
  (2,  2,  '/images/earrings/img2.jpeg'),
  (3,  3,  '/images/earrings/img3.jpeg'),
  (4,  4,  '/images/earrings/img4.jpeg'),
  (5,  5,  '/images/earrings/img5.jpeg'),
  (6,  6,  '/images/earrings/img6.jpeg'),
  (7,  7,  '/images/earrings/img7.jpeg'),
  (8,  8,  '/images/earrings/img8.jpeg'),
  (9,  9,  '/images/earrings/img9.jpeg'),
  (10, 10, '/images/earrings/img10.jpeg'),
  (11, 11, '/images/earrings/img11.jpeg'),
  (12, 12, '/images/earrings/img12.jpeg'),
  (13, 13, '/images/earrings/img13.jpeg'),
  (14, 14, '/images/earrings/img14.jpeg'),
  (15, 15, '/images/earrings/img15.jpeg'),
  (16, 16, '/images/earrings/img16.jpeg'),
  (17, 17, '/images/earrings/img17.jpeg'),
  (18, 18, '/images/earrings/img18.jpeg'),
  (19, 19, '/images/earrings/img19.jpeg'),
  (20, 20, '/images/earrings/img20.jpeg'),
  (21, 21, '/images/earrings/img21.jpeg'),
  (22, 22, '/images/earrings/img22.jpeg'),
  (23, 23, '/images/earrings/img23.jpeg'),
  (24, 24, '/images/earrings/img24.jpeg'),
  (25, 25, '/images/earrings/img25.jpeg'),
  (26, 26, '/images/earrings/img26.jpeg'),
  (27, 27, '/images/earrings/img27.jpeg'),
  (28, 28, '/images/earrings/img28.jpeg'),
  (29, 29, '/images/earrings/img29.jpeg'),
  (30, 30, '/images/earrings/img30.jpeg'),
  (31, 31, '/images/earrings/img31.jpeg'),
  (32, 32, '/images/earrings/img32.jpeg'),
  (33, 33, '/images/earrings/img33.jpeg'),
  (34, 34, '/images/earrings/img34.jpeg'),
  (35, 35, '/images/earrings/img35.jpeg'),
  (36, 36, '/images/earrings/img36.jpeg'),
  (37, 37, '/images/earrings/img37.jpeg'),
  (38, 38, '/images/earrings/img38.jpeg'),
  (39, 39, '/images/earrings/img39.jpeg'),
  (40, 40, '/images/earrings/img40.jpeg'),
  (41, 41, '/images/earrings/img41.jpeg'),
  (42, 42, '/images/earrings/img42.jpeg'),
  (43, 43, '/images/earrings/img43.jpeg'),
  (44, 44, '/images/earrings/img44.jpeg'),
  (45, 45, '/images/earrings/img45.jpeg'),
  (46, 46, '/images/earrings/img46.jpeg'),
  (47, 47, '/images/earrings/img47.jpeg'),
  (48, 48, '/images/earrings/img48.jpeg'),
  (49, 49, '/images/earrings/img49.jpeg'),
  (50, 50, '/images/earrings/img50.jpeg')
ON DUPLICATE KEY UPDATE imgurl = VALUES(imgurl);

-- Default admin account. Password = "Admin@12345"
INSERT INTO users (userid, username, email, password, ph_no, address, role) VALUES
  (1, 'admin', 'admin@earrings.com',
   '$2a$10$giynSC7xYMTBMPQKzArTU.OQCzwaQrFGNVqWB7rGN78Dky5eNZAbu',
   '9999999999', 'Head Office, Johari Bazaar, Jaipur, Rajasthan', 'ADMIN')
ON DUPLICATE KEY UPDATE role = 'ADMIN';
