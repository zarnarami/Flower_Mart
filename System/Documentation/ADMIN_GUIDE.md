# Flower Mart — Administrator Guide

## 1. Admin Portal Access

- **Admin Portal URL:** `http://localhost:8080/admin.html` (or footer link **Admin Portal**)
- **Admin Email:** `admin@flowermart.in` (`ADM-001`)
- **Authentication Isolation:** Admin sessions issue `ADM-...` tokens. Regular customer tokens (`USR-...`) are blocked with `HTTP 403` on all Admin APIs.

---

## 2. Changing & Resetting the Admin Password

- **Rotate Password from Admin Studio:** Sign in to `admin.html`, scroll to **"Security: Rotate Admin Password (PBKDF2-HMAC-SHA256)"**, enter your current password and a new password (`>= 8` characters), and click **Update Admin Password**. The backend hashes the new password with `PBKDF2WithHmacSHA256` (65,536 iterations) and saves it to `System/config/admin.properties` and MySQL `admins.password_hash`.
- **Emergency Reset:** Stop the backend, delete `System/config/admin.properties`, optionally set `FLOWERMART_ADMIN_PASSWORD`, start the backend, sign in, and rotate via the UI.

---

## 3. Admin Studio Capabilities

1. **Dashboard Overview:** Live totals for flowers, categories, registered customers, orders, net INR revenue, low-stock alerts, and MySQL JDBC table count.
2. **Manage Categories & Flowers:** Add/delete categories, add new flowers with INR pricing and local image paths, update prices, adjust exact stock quantities (`0` triggers `Out of Stock`), or remove retired blooms.
3. **Manage Orders & Payments:** Inspect itemized stems + Custom Bouquet details (`size`, `wrapping`, `ribbon`, `greetingCard`, add-on charges), mark orders `DELIVERED`, and mark COD payments `PAID`.
4. **Coupons, Reviews, Customers & Inquiries:** Create/delete `PERCENT` or `FLAT` discount coupons with expiry validation, view registered customer directory, moderate customer reviews, mark contact messages `RESOLVED`, and inspect sales revenue summaries.
