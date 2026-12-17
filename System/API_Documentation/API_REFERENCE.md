# Flower Mart — REST/HTTP API Reference

**Base URL (Local Development):** `http://localhost:8081`  
**Content Type:** `application/json; charset=UTF-8`  
**Authentication Header:** `Authorization: Bearer <token>` (or `X-Auth-Token: <token>`)

- **Customer Tokens:** `USR-<uuid>` (customer-scoped access; blocked with `403` on Admin endpoints).
- **Admin Tokens:** `ADM-<uuid>` (required for inventory, pricing, categories, coupons, contact triage, reports, and dashboard).

---

## 1. Health & Database Diagnostics

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `GET` | `/api/health` | Public | Server liveness & `databaseConnected` flag |
| `GET` | `/api/database/status` | Public | JDBC driver load state, `flower_mart_db` connectivity & table list |

## 2. Customer Authentication & Profile

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `POST` | `/api/users/register` | Public | Register customer (`name`, `email`, `phone`, `password`); PBKDF2-HMAC-SHA256 hashed; triggers `REGISTRATION_CONFIRMATION` |
| `POST` | `/api/users/login` | Public | Authenticate customer and issue `USR-...` bearer token (migrates legacy SHA-256 hashes on login) |
| `POST` | `/api/users/logout` | User | Invalidate active customer session |
| `GET` | `/api/users/profile` | User | Fetch logged-in customer profile |
| `PUT` / `POST` | `/api/users/profile` | User | Update `name`, `email`, `phone` |

## 3. Admin Authentication & Customers

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `POST` | `/api/admin/login` | Public (Blocks `USR-...` `403`) | Authenticate admin (`admin@flowermart.in`) and issue `ADM-...` token |
| `GET` | `/api/admin/status` | Admin | Verify active admin session |
| `POST` | `/api/admin/logout` | Admin | Invalidate active admin session |
| `POST` | `/api/admin/change-password` | Admin | Verify `currentPassword`, set `newPassword` (`>=8` chars), persist PBKDF2 hash to `admin.properties` & MySQL |
| `GET` | `/api/admin/customers` | Admin | List registered customers (passwords omitted) |
| `GET` | `/api/admin/dashboard` | Admin | Store KPIs, low-stock items (`?lowStockThreshold=15`), recent orders & MySQL health |

## 4. Flowers, Categories, Pricing & Stock

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `GET` | `/api/flowers` | Public | List flowers (`?id=...` or `?category=...`) |
| `POST` | `/api/flowers` | Admin | Add flower (`name`, `description`, `imagePath`, `categoryId`, `price`, `stockQuantity`) |
| `PUT` | `/api/flowers` | Admin | Edit flower details |
| `DELETE` | `/api/flowers` | Admin | Delete flower (`?id=...`) |
| `POST` / `PUT` | `/api/flowers/assign-category` | Admin | Assign flower to category |
| `GET` | `/api/categories` | Public | List categories (`?id=...` includes assigned flowers) |
| `POST` / `PUT` / `DELETE` | `/api/categories` | Admin | Create, edit, or delete categories (`POST|PUT /api/categories/assign` to assign) |
| `GET` | `/api/flowers/prices` | Public | List INR prices (`?flowerId=...&quantity=...` calculates total) |
| `PUT` / `POST` | `/api/flowers/prices` | Admin | Update flower INR price |
| `GET` / `POST` | `/api/flowers/price/calculate` | Public | Calculate `unitPrice * quantity` in INR |
| `GET` | `/api/flowers/stock` | Public | View available stock and `In Stock` / `Out of Stock` status |
| `PUT` | `/api/flowers/stock` | Admin | Set exact stock quantity (`0` sets `Out of Stock`) |
| `POST` | `/api/flowers/stock/add` | Admin | Add stock quantity |
| `POST` | `/api/flowers/stock/reduce` | Admin | Deduct stock quantity |

## 5. Search, Filter, Cart, Wishlist & Custom Bouquets

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `GET` | `/api/search` | Public | Search by `?q=...`, `?name=...`, `?category=...` |
| `GET` | `/api/filter` | Public | Filter by `category`, `minPrice`, `maxPrice`, `inStock`, `minStock`, `sort=price_asc|price_desc` |
| `GET` / `POST` / `PUT` / `DELETE` | `/api/cart` | User | View, add, update, remove standard items (`?clear=true` clears cart & bouquets) |
| `GET` / `POST` / `DELETE` | `/api/bouquets/custom` | User | Save/view/remove custom bouquets (`stems`, `size`, `wrapping`, `ribbon`, `greetingCard`, `message`) |
| `GET` / `POST` / `DELETE` | `/api/wishlist` | User | View, add, remove wishlist blooms |

## 6. Addresses, Coupons, Orders, Payments & Invoices

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `GET` / `POST` / `PUT` / `DELETE` | `/api/addresses` | User | Customer address CRUD (`POST|PUT /api/addresses/default`) |
| `GET` | `/api/coupons` | Public / Admin | Active valid coupons (Admin views all) |
| `POST` / `PUT` / `DELETE` | `/api/coupons` | Admin | Manage discount coupons (`PERCENT` or `FLAT`, expiry date) |
| `POST` | `/api/coupons/apply` | Public / User | Validate expiry & minimum order amount and compute INR discount |
| `POST` | `/api/orders` / `/api/orders/place` | User | Place order from cart & custom bouquets (`COD` or `RAZORPAY`); generates `ORD-...` & `INV-...` |
| `GET` | `/api/orders` | User / Admin | Customer views own orders; Admin views all orders |
| `GET` | `/api/orders/track` | User / Admin | Track order status (`?orderId=...`) |
| `PUT` | `/api/orders/track` | Admin | Update fulfillment status (`CONFIRMED`, `PACKED`, `OUT_FOR_DELIVERY`, `DELIVERED`) |
| `POST` / `PUT` | `/api/orders/cancel` | User / Admin | Cancel eligible order, restore stock, and update payment status |
| `GET` | `/api/payments` | User / Admin | View payment status (`?orderId=...`) |
| `PUT` | `/api/payments` | Admin | Update COD/payment status (`PENDING`, `PAID`, `FAILED`, `REFUNDED`) |
| `GET` | `/api/payments/razorpay/config` | Public | Returns Razorpay readiness & public `keyId` (never `keySecret`) |
| `POST` | `/api/payments/razorpay/create-order` | User / Admin | Creates Razorpay order on backend (requires keys in `payment.properties`) |
| `POST` | `/api/payments/razorpay/verify` | User / Admin | Verifies `HmacSHA256` signature before setting `PAID` & `CONFIRMED` |
| `POST` | `/api/payments/razorpay/failed` | User / Admin | Records failed/cancelled online payment attempt safely |
| `GET` | `/api/invoices` | User / Admin | JSON invoice (`?orderId=...` or `?invoiceNumber=...`) |
| `GET` | `/api/invoices/pdf` | User / Admin | Downloads generated `%PDF-1.4` invoice (`application/pdf`) |

## 7. Reviews, Contact, Notifications & Sales Reports

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `GET` | `/api/reviews` | Public | List flower reviews & average star rating (`?flowerId=...`) |
| `POST` | `/api/reviews` | User | Submit 1–5 star rating & comment |
| `DELETE` | `/api/reviews` | Owner / Admin | Delete a review (`?reviewId=...`) |
| `POST` | `/api/contact` | Public | Submit contact form inquiry (`name`, `email`, `subject`, `message`) |
| `GET` / `PUT` | `/api/contact` | Admin | View inquiries or mark status (`NEW`, `REVIEWED`, `RESOLVED`) |
| `GET` | `/api/notifications` | User / Admin | View dispatched order/payment/registration notifications (`?orderId=...`) |
| `GET` | `/api/reports/sales` | Admin | Daily/monthly/all revenue & best-selling flowers (`?type=daily|monthly|all`) |
