# Flower Mart — System Modules & Configuration

This folder contains the Core Java e-commerce system modules (Functionalities 9–24), JDBC configuration, MySQL Connector/J library, and system/notification logs.

## Folder Structure

```text
System/
├── src/
│   ├── search/        (FlowerSearch)
│   ├── filter/        (FlowerFilter)
│   ├── cart/          (CartItem, ShoppingCart)
│   ├── wishlist/      (WishlistItem, WishlistManager)
│   ├── order/         (Order, OrderItem, OrderPlacement, OrderTracking, OrderCancellation)
│   ├── payment/       (Payment, PaymentManager, RazorpayGateway)
│   ├── coupon/        (Coupon, CouponManager)
│   ├── address/       (CustomerAddress, AddressManager)
│   ├── review/        (FlowerReview, ReviewManager)
│   ├── contact/       (ContactMessage, ContactManager)
│   ├── notification/  (EmailNotification, EmailService, NotificationHandler)
│   ├── invoice/       (Invoice, InvoiceGenerator)
│   ├── reports/       (SalesReportGenerator)
│   ├── dashboard/     (AdminDashboard)
│   ├── service/       (CommerceService)
│   └── util/          (SystemValidation)
├── config/
│   ├── db.properties.example        (copy to db.properties)
│   ├── email.properties.example     (copy to email.properties)
│   ├── payment.properties.example   (copy to payment.properties)
│   ├── server.properties.example    (copy to server.properties)
│   └── admin.properties             (runtime hashed admin credentials, gitignored)
├── lib/
│   └── mysql-connector-j-9.1.0.jar
├── API_Documentation/
│   └── API_REFERENCE.md
├── Documentation/
│   ├── DATABASE_DOCUMENTATION.md
│   ├── INSTALLATION_GUIDE.md
│   ├── ADMIN_GUIDE.md
│   └── TEST_REPORT.md
└── logs/
```

## Private Configuration (`System/config/`)

All sensitive configuration lives inside `System/config/` (outside `Frontend/` and excluded by `.gitignore`):
- `db.properties` / `FLOWERMART_DB_PASSWORD`: MySQL 9.x / JDBC connection settings.
- `email.properties` / `FLOWERMART_SMTP_*`: Optional SMTP mail delivery (`notifications.log` fallback always active).
- `payment.properties` / `FLOWERMART_RAZORPAY_*`: Optional Razorpay `key_id` and `key_secret` for verified online payments.
- `server.properties` / `FLOWERMART_PORT` / `FLOWERMART_ALLOWED_ORIGIN`: Production server port and CORS origin settings.

## Compile & Run (VS Code CMD from `Flower_Mart` root)

```cmd
if not exist Backend\out mkdir Backend\out
javac -cp "System\lib\mysql-connector-j-9.1.0.jar" -d Backend\out Backend\Database\*.java System\src\util\*.java Backend\src\util\*.java Backend\src\user\*.java Backend\src\admin\*.java Backend\src\flower\*.java Backend\src\service\*.java System\src\cart\*.java System\src\wishlist\*.java System\src\coupon\*.java System\src\address\*.java System\src\order\*.java System\src\payment\*.java System\src\review\*.java System\src\contact\*.java System\src\notification\*.java System\src\invoice\*.java System\src\search\*.java System\src\filter\*.java System\src\reports\*.java System\src\dashboard\*.java System\src\service\*.java Backend\src\Main.java
java -cp "Backend\out;System\lib\mysql-connector-j-9.1.0.jar" Main
```
