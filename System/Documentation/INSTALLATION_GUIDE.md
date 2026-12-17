# Flower Mart — Installation & Deployment Guide

## 1. Prerequisites

- **Java JDK 17 or 21+** (`java -version`, `javac -version`)
- **MySQL Server 8.x / 9.x** running on `localhost:3306`
- **Python 3.x** (optional, for serving `Frontend/` statically during local development)
- **VS Code** (Command Prompt `cmd` terminal recommended)

---

## 2. Private Configuration (`System/config/`)

All configuration templates live in `System/config/*.example` and are tracked cleanly in Git. Real configuration files are excluded by `.gitignore`:

1. **MySQL Database (`System\config\db.properties`):**
   ```properties
   db.host=localhost
   db.port=3306
   db.name=flower_mart_db
   db.url=jdbc:mysql://localhost:3306/flower_mart_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata
   db.serverUrl=jdbc:mysql://localhost:3306/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata
   db.user=root
   db.password=YOUR_LOCAL_MYSQL_PASSWORD
   ```
   *(Or export `FLOWERMART_DB_PASSWORD` in CMD.)*

2. **Email / SMTP (`System\config\email.properties`):**
   Configure `email.mode=SMTP_OR_LOG`, `smtp.host`, `smtp.port`, `smtp.ssl`, `smtp.username`, and `smtp.password` (or `FLOWERMART_SMTP_*` env vars). If unconfigured/unreachable, notifications automatically write to `System/logs/notifications.log`.

3. **Online Payments (`System\config\payment.properties`):**
   Configure `razorpay.keyId` and `razorpay.keySecret` (or `FLOWERMART_RAZORPAY_KEY_ID` / `FLOWERMART_RAZORPAY_KEY_SECRET`) to activate Razorpay alongside Cash on Delivery.

4. **Server & Production CORS (`System\config\server.properties`):**
   Set `server.port=8081` (or `FLOWERMART_PORT`), `environment=production`, and `cors.allowedOrigin=https://your-frontend-domain.com` (or `FLOWERMART_ALLOWED_ORIGIN`).

---

## 3. Compile & Start Locally (VS Code CMD)

```cmd
cd C:\Users\Zarnarami\OneDrive\Desktop\Flower_Mart
mkdir Backend\out
javac -cp "System\lib\mysql-connector-j-9.1.0.jar" -d Backend\out Backend\Database\*.java System\src\util\*.java Backend\src\util\*.java Backend\src\user\*.java Backend\src\admin\*.java Backend\src\flower\*.java Backend\src\service\*.java System\src\cart\*.java System\src\wishlist\*.java System\src\coupon\*.java System\src\address\*.java System\src\order\*.java System\src\payment\*.java System\src\review\*.java System\src\contact\*.java System\src\notification\*.java System\src\invoice\*.java System\src\search\*.java System\src\filter\*.java System\src\reports\*.java System\src\dashboard\*.java System\src\service\*.java Backend\src\Main.java
```

Start Java Backend (`http://localhost:8081`):
```cmd
java -cp "Backend\out;System\lib\mysql-connector-j-9.1.0.jar" Main
```

Start Frontend (`http://localhost:8080`) in a second CMD terminal:
```cmd
python -m http.server 8080 --directory Frontend
```

---

## 4. Production Deployment Architecture

1. **Database:** Provision a managed MySQL instance, import `Backend/Database/database.sql`, and supply `FLOWERMART_DB_URL`, `FLOWERMART_DB_USER`, and `FLOWERMART_DB_PASSWORD` via environment variables.
2. **Backend (Core Java HTTP Server):** Run `java -cp "Backend/out:System/lib/mysql-connector-j-9.1.0.jar" Main` behind an HTTPS reverse proxy (Nginx or Caddy terminating TLS on port 443 and forwarding `/api/*` to `127.0.0.1:8081`). Set `FLOWERMART_ALLOWED_ORIGIN` to the exact production HTTPS origin.
3. **Frontend (Static Hosting):** Host `Frontend/` on Nginx, Cloudflare Pages, Vercel static, or GitHub Pages. When hosted on a different origin than the backend, add `<meta name="flowermart-api-url" content="https://api.yourdomain.com">` in HTML `<head>` or host frontend & `/api/*` reverse proxy under the same HTTPS origin.
