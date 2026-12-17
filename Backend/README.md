# Flower Mart — Core Java Backend

Core Java backend for **Flower Mart** built with JDK `com.sun.net.httpserver.HttpServer`, JDBC (`mysql-connector-j-9.1.0.jar`), and PBKDF2-HMAC-SHA256 authentication.

> **Scope:** Implements all 25 backend functionalities: Authentication/Profile (1–4), Flower/Category/Price/Stock Management (5–8), Search/Filter/Cart (with Custom Bouquet persistence)/Wishlist/Orders/Payments (COD + Razorpay)/Coupons/Addresses/Reviews/Contact/Notifications/Invoices/Sales Reports/Dashboard (9–24), and MySQL JDBC Database Integration (25).

## Folder Structure

```text
Flower_Mart/
├── Backend/
│   ├── Database/
│   │   ├── database.sql
│   │   ├── DatabaseConnection.java
│   │   ├── DatabaseInitializer.java
│   │   └── DatabaseManager.java
│   ├── src/
│   │   ├── Main.java
│   │   ├── user/
│   │   ├── admin/
│   │   ├── flower/
│   │   ├── service/
│   │   └── util/
│   └── README.md
└── System/
    ├── src/
    ├── config/
    ├── lib/
    ├── logs/
    ├── API_Documentation/
    ├── Documentation/
    └── README.md
```

## How to Compile (VS Code CMD / Terminal from `Flower_Mart` root)

```cmd
if not exist Backend\out mkdir Backend\out
javac -cp "System\lib\mysql-connector-j-9.1.0.jar" -d Backend\out Backend\Database\*.java System\src\util\*.java Backend\src\util\*.java Backend\src\user\*.java Backend\src\admin\*.java Backend\src\flower\*.java Backend\src\service\*.java System\src\cart\*.java System\src\wishlist\*.java System\src\coupon\*.java System\src\address\*.java System\src\order\*.java System\src\payment\*.java System\src\review\*.java System\src\contact\*.java System\src\notification\*.java System\src\invoice\*.java System\src\search\*.java System\src\filter\*.java System\src\reports\*.java System\src\dashboard\*.java System\src\service\*.java Backend\src\Main.java
```

## How to Run the Backend Server

```cmd
java -cp "Backend\out;System\lib\mysql-connector-j-9.1.0.jar" Main
```

The server listens on port `8081` by default (configurable via `FLOWERMART_PORT` or `System/config/server.properties`). CORS origin is configurable via `FLOWERMART_ALLOWED_ORIGIN` or `server.cors.allowedOrigin`.

## API Endpoints Summary

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/health` | Server health status & database summary |
| `POST` | `/api/users/register` | Register a new user (`name`, `email`, `phone`, `password`) + confirmation email |
| `POST` | `/api/users/login` | Log in a user (`email`, `password`) and return `USR-...` token |
| `POST` | `/api/users/logout` | Log out user (`Authorization: Bearer <token>`) |
| `GET` / `PUT` | `/api/users/profile` | View or update logged-in user's `name`, `email`, `phone` |
| `POST` | `/api/admin/login` | Log in admin (`admin@flowermart.in`; credentials backed by `System/config/admin.properties`) |
| `GET` | `/api/admin/status` | Verify active admin session (`ADM-...` token only; `403` for customer tokens) |
| `POST` | `/api/admin/change-password` | Change admin password (`currentPassword`, `newPassword`, **Admin only**) |
| `POST` | `/api/admin/logout` | Log out admin session |
| `GET` / `POST` / `PUT` / `DELETE` | `/api/flowers` | List flowers or Admin CRUD (**Admin only** for writes) |
| `POST` / `PUT` | `/api/flowers/assign-category` | Assign a flower to a category (**Admin only**) |
| `GET` / `POST` / `PUT` / `DELETE` | `/api/categories` | List categories or Admin CRUD (**Admin only** for writes) |
| `GET` / `PUT` / `POST` | `/api/flowers/prices` | List or Admin-update flower prices in `₹` |
| `GET` / `POST` | `/api/flowers/price/calculate` | Calculate total INR price for a flower and quantity |
| `GET` / `PUT` | `/api/flowers/stock` | Display or set flower stock (`0` -> `Out of Stock`, **Admin only**) |
| `POST` | `/api/flowers/stock/add` & `/reduce` | Add or reduce stock quantity (**Admin only**) |
| `GET` | `/api/search` | Search flowers by `?q=...` / `?name=...` / `?category=...` |
| `GET` | `/api/filter` | Filter by `category`, `minPrice`, `maxPrice`, `inStock`, `minStock`, `sort` |
| `GET` / `POST` / `PUT` / `DELETE` | `/api/cart` | Customer shopping cart (individual stems & custom bouquets) |
| `GET` / `POST` / `DELETE` | `/api/wishlist` | Customer wishlist items |
| `GET` / `POST` | `/api/orders` / `/api/orders/place` | Place order (`COD` or `RAZORPAY`) or list orders + Admin notification |
| `GET` / `PUT` | `/api/orders/track` | Track order by `?orderId=...`; Admin updates fulfillment status |
| `POST` / `PUT` | `/api/orders/cancel` | Cancel eligible order & restore flower stock |
| `GET` / `POST` / `PUT` | `/api/payments` | Payment details (COD + Admin payment status updates) |
| `GET` | `/api/payments/razorpay/config` | Report Razorpay gateway availability & public Key ID |
| `POST` | `/api/payments/razorpay/create-order` | Create backend Razorpay order (`503` if keys unconfigured) |
| `POST` | `/api/payments/razorpay/verify` | Verify `HmacSHA256` Razorpay signature & mark payment/order confirmed |
| `POST` | `/api/payments/razorpay/failed` | Record failed or cancelled Razorpay checkout attempt |
| `GET` / `POST` / `PUT` / `DELETE` | `/api/coupons` & `/api/coupons/apply` | Coupon management & discount validation |
| `GET` / `POST` / `PUT` / `DELETE` | `/api/addresses` & `/api/addresses/default` | Customer address CRUD + default selection |
| `GET` / `POST` / `DELETE` | `/api/reviews` | Flower star ratings (1–5) and customer feedback |
| `POST` / `GET` / `PUT` | `/api/contact` | Submit contact inquiry; Admin views/updates status |
| `GET` | `/api/notifications` | View registration, order, cancellation, payment & admin notifications |
| `GET` | `/api/invoices` & `/api/invoices/pdf` | JSON & downloadable PDF invoices (including custom bouquet details) |
| `GET` | `/api/reports/sales` | Daily/monthly sales, revenue & best-selling flowers (**Admin only**) |
| `GET` | `/api/admin/dashboard` | Store summary, low-stock alerts & recent orders (**Admin only**) |
| `GET` | `/api/database/status` | MySQL `flower_mart_db` JDBC connection & tables check |

For full request/response schemas and status codes, see [`../System/API_Documentation/API_REFERENCE.md`](../System/API_Documentation/API_REFERENCE.md).
