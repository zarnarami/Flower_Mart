# Flower Mart — Online Flower & Bouquet Shopping Platform

**Flower Mart (*A Dream in Bloom*)** is a full-stack Indian online flower and bouquet e-commerce web application built with **HTML5, CSS3, Vanilla JavaScript, Core Java (`HttpServer`), JDBC, and MySQL** (without Spring Boot or Apache Maven).

**Developer Credit:** Created by **Zarna Rami**

---

## Features

- **Customer Storefront & Pastel Gallery:** Responsive shopping experience across Desktop, Tablet, and Mobile viewports with 10 real Indian flower varieties priced individually in Indian Rupees (`₹5` to `₹30`).
- **Search, Live Filters & Wishlists:** Instant search by flower name or category, multi-criteria price and stock filtering, product detail reviews/ratings, and backend-synced Wishlist management.
- **Interactive Custom Bouquet Builder:** Select multiple flower varieties and stem quantities, pick flower colors, bouquet size, wrapping paper, satin ribbon, and greeting cards with dynamic INR price calculation, backend persistence, and MySQL cart/order storage.
- **Coupons, Addresses, Checkout & Orders:** Customer address book with default shipping selection, expiry-validated discount coupons (e.g., `BLOOM10`), unique order IDs (`ORD-...`), live order tracking, order cancellation with automatic stock restoration, Cash on Delivery (COD), and configurable backend-verified Razorpay integration.
- **Invoices & Notifications:** Pure-Java downloadable PDF invoices (with custom bouquet itemization and add-on breakdowns) plus configurable SMTP email alerts (`registration`, `order confirmation`, `cancellation`, `payment status`, and `admin alerts`) with local fallback logging (`System/logs/notifications.log`).
- **Protected Admin Studio (`admin.html`):** Role-separated admin authentication (`PBKDF2-HMAC-SHA256`), KPI dashboard, Flower/Category/Price/Stock CRUD, Order & Payment management, Coupon administration, Customer feedback & Contact inquiry management, and daily/monthly/best-selling sales reports.
- **Security Best Practices:** Salted `PBKDF2-HMAC-SHA256` password hashing (65,536 iterations), `PreparedStatement` SQL injection protection, strict `401`/`403` customer-vs-admin role isolation, environment-configurable CORS, and gitignored credential files.

---

## Technology Stack

- **Frontend:** HTML5, CSS3, Vanilla JavaScript, Google Fonts (`Playfair Display`, `Cormorant Garamond`, `Poppins`), Lucide Icons
- **Backend:** Core Java (`com.sun.net.httpserver.HttpServer`, JDK `java.net.http.HttpClient`), no Spring Boot, no Apache Maven
- **Database:** MySQL (`flower_mart_db`, 15 relational tables) via JDBC (`mysql-connector-j-9.1.0.jar`)
- **IDE & Version Control:** Visual Studio Code, Git, GitHub

---

## Project Folder Structure

```text
Flower_Mart/
├── Frontend/
│   ├── index.html                  # Homepage (Hero, categories, best sellers, occasions, builder promo)
│   ├── flowers.html                # All 10 flowers catalog with individual INR pricing
│   ├── bouquets.html               # Ready-made occasion bouquets
│   ├── customize.html              # Interactive Custom Bouquet Builder
│   ├── occasions.html              # Occasion-based floral shopping
│   ├── product-details.html        # Product details, color swatches & customer reviews
│   ├── cart.html                   # Shopping cart (stems & custom bouquets)
│   ├── wishlist.html               # Saved wishlist items
│   ├── checkout.html               # Delivery address, coupons, COD & Razorpay checkout UI
│   ├── orders.html                 # Order tracking, cancellation & PDF invoice download
│   ├── login.html / register.html  # Customer authentication
│   ├── account.html                # Customer profile & saved addresses
│   ├── admin.html                  # Protected Admin Dashboard & Management Studio
│   ├── about.html / contact.html / faq.html
│   ├── css/                        # style.css, components.css, pages.css, responsive.css
│   ├── js/                         # products.js, cart.js, wishlist.js, bouquet-builder.js, filters.js, validation.js, main.js
│   └── assets/                     # Real flower photography, icons & images
├── Backend/
│   ├── Database/
│   │   ├── database.sql            # MySQL 15-table relational schema
│   │   ├── DatabaseConnection.java # JDBC connection loader (env + System/config/db.properties)
│   │   ├── DatabaseInitializer.java# Auto-schema & seed initializer
│   │   └── DatabaseManager.java    # PreparedStatement CRUD & ACID transaction manager
│   ├── src/
│   │   ├── Main.java               # Core Java HTTP Server entry point (port 8081)
│   │   ├── admin/                  # Admin model & authentication + PBKDF2 password rotation
│   │   ├── user/                   # Registration, login/logout & profile management
│   │   ├── flower/                 # Flowers, categories, prices & stock handlers
│   │   ├── service/                # UserService, FlowerService, SessionService
│   │   └── util/                   # PBKDF2 hashing, CORS & validation utilities
│   └── README.md
├── System/
│   ├── src/                        # Search, filter, cart, wishlist, order, payment (COD + Razorpay),
│   │                               # coupon, address, review, contact, notification, invoice, reports, dashboard
│   ├── config/                     # Safe .properties.example templates (copy locally; gitignored in production)
│   ├── lib/                        # mysql-connector-j-9.1.0.jar
│   ├── logs/                       # Local notification fallback & runtime logs (gitignored)
│   ├── API_Documentation/          # API_REFERENCE.md
│   ├── Documentation/              # DATABASE_DOCUMENTATION.md, INSTALLATION_GUIDE.md, ADMIN_GUIDE.md, TEST_REPORT.md
│   └── README.md
├── .gitignore
└── README.md
```

---

## Prerequisites

- **Java Development Kit (JDK):** JDK 17 or newer (verified on OpenJDK `21.0.13.1` LTS)
- **MySQL Server:** MySQL 8.x / 9.x running locally (default `localhost:3306`) or managed cloud MySQL
- **Static File Server:** Python 3 (`python -m http.server`) or VS Code Live Server
- **Tools:** VS Code, Git, modern web browser

---

## MySQL Database Setup Instructions

1. Ensure the **MySQL** service (`MySQL80` / `MySQL95`) is running on `localhost:3306`.
2. Copy `System\config\db.properties.example` to `System\config\db.properties` *(already excluded from Git by `.gitignore`)* and configure your local credentials:
   ```properties
   db.host=localhost
   db.port=3306
   db.name=flower_mart_db
   db.url=jdbc:mysql://localhost:3306/flower_mart_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata
   db.serverUrl=jdbc:mysql://localhost:3306/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata
   db.user=root
   db.password=YOUR_LOCAL_MYSQL_PASSWORD
   ```
   Alternatively, export the environment variable in CMD before starting Java:
   ```cmd
   set FLOWERMART_DB_PASSWORD=YOUR_LOCAL_MYSQL_PASSWORD
   ```
3. *(Optional)* Import `Backend\Database\database.sql` in MySQL Workbench/CLI, or start the Java backend directly—`DatabaseInitializer` automatically creates `flower_mart_db` and all 15 tables (`users`, `admins`, `categories`, `flowers`, `flower_stock`, `cart`, `wishlist`, `addresses`, `coupons`, `orders`, `order_items`, `payments`, `reviews`, `contact_messages`, `notifications`).

---

## How to Start the Java Backend

Open VS Code CMD in the `Flower_Mart` root directory:

1. **Compile all Core Java & System modules:**
   ```cmd
   if not exist Backend\out mkdir Backend\out
   javac -cp "System\lib\mysql-connector-j-9.1.0.jar" -d Backend\out Backend\Database\*.java System\src\util\*.java Backend\src\util\*.java Backend\src\user\*.java Backend\src\admin\*.java Backend\src\flower\*.java Backend\src\service\*.java System\src\cart\*.java System\src\wishlist\*.java System\src\coupon\*.java System\src\address\*.java System\src\order\*.java System\src\payment\*.java System\src\review\*.java System\src\contact\*.java System\src\notification\*.java System\src\invoice\*.java System\src\search\*.java System\src\filter\*.java System\src\reports\*.java System\src\dashboard\*.java System\src\service\*.java Backend\src\Main.java
   ```

2. **Start the backend server (`http://localhost:8081`):**
   ```cmd
   java -cp "Backend\out;System\lib\mysql-connector-j-9.1.0.jar" Main
   ```

---

## How to Run the Frontend

Open a second VS Code CMD terminal in the `Flower_Mart` root directory and run:

```cmd
python -m http.server 8080 --directory Frontend
```

Then open **`http://localhost:8080`** in your browser.

---

## Admin Panel Access Instructions

1. Open **`http://localhost:8080/admin.html`** (note: sign out of any customer session first—customer tokens are blocked with HTTP `403`).
2. **Admin Email:** `admin@flowermart.in`
3. **Password Configuration (Private / Local Only):**
   - For local first-time setup, set `FLOWERMART_ADMIN_PASSWORD` in your environment before launching Java (or log in once with the initial local setup password inside `Backend/src/admin/Admin.java` and immediately rotate it).
   - Once rotated via `POST /api/admin/change-password`, the salted `PBKDF2-HMAC-SHA256` hash is saved locally in `System/config/admin.properties` (excluded from Git).
   - See [`System/Documentation/ADMIN_GUIDE.md`](System/Documentation/ADMIN_GUIDE.md) for password recovery and full Admin Studio operations.

---

## Optional Private Configs (SMTP & Razorpay)

Copy these `.example` templates in `System/config/` before enabling live email or online payments:
- `email.properties.example` → `email.properties` (SMTP settings; defaults cleanly to `System/logs/notifications.log`)
- `payment.properties.example` → `payment.properties` (Razorpay `keyId` & `keySecret`; COD remains active when unconfigured)
- `server.properties.example` → `server.properties` (production port & `FLOWERMART_ALLOWED_ORIGIN` CORS settings)

---

## Screenshots & Page Previews

| View | Page | Highlights |
|---|---|---|
| Storefront Homepage | `Frontend/index.html` | Pastel editorial hero, floating petals, 10 real flowers (₹5–₹30), occasion & bouquet sections |
| All Flowers Gallery | `Frontend/flowers.html` | 10 realistic flower cards with live search, INR pricing, stock badges & wishlist hearts |
| Custom Bouquet Builder | `Frontend/customize.html` | Multi-flower stem picker, size, wrapping, satin ribbon, greeting card & live ₹ calculator |
| Checkout & Orders | `Frontend/checkout.html`, `orders.html` | Coupons (`BLOOM10`), COD/Razorpay UI, order tracking, cancellation & downloadable PDF invoices |
| Admin Studio | `Frontend/admin.html` | KPI cards, flower/category/stock CRUD, order bouquet breakdown, contact inquiries & sales reports |

---

## Additional Documentation

- [`System/API_Documentation/API_REFERENCE.md`](System/API_Documentation/API_REFERENCE.md)
- [`System/Documentation/DATABASE_DOCUMENTATION.md`](System/Documentation/DATABASE_DOCUMENTATION.md)
- [`System/Documentation/INSTALLATION_GUIDE.md`](System/Documentation/INSTALLATION_GUIDE.md)
- [`System/Documentation/ADMIN_GUIDE.md`](System/Documentation/ADMIN_GUIDE.md)
- [`System/Documentation/TEST_REPORT.md`](System/Documentation/TEST_REPORT.md)

---

*Created by Zarna Rami*
