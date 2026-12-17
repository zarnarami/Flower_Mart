import address.AddressManager;
import admin.AdminAuthentication;
import cart.CustomBouquetHandler;
import cart.ShoppingCart;
import com.sun.net.httpserver.HttpServer;
import contact.ContactManager;
import coupon.CouponManager;
import dashboard.AdminDashboard;
import database.DatabaseConnection;
import database.DatabaseInitializer;
import database.DatabaseManager;
import filter.FlowerFilter;
import flower.CategoryManagement;
import flower.FlowerManagement;
import flower.FlowerPrice;
import flower.FlowerStock;
import invoice.InvoiceGenerator;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.Executors;
import notification.EmailService;
import notification.NotificationHandler;
import order.OrderCancellation;
import order.OrderPlacement;
import order.OrderTracking;
import payment.PaymentManager;
import reports.SalesReportGenerator;
import review.ReviewManager;
import search.FlowerSearch;
import service.CommerceService;
import service.FlowerService;
import service.SessionService;
import service.UserService;
import user.UserLogin;
import user.UserProfile;
import user.UserRegistration;
import util.FlowerValidation;
import util.Validation;
import wishlist.WishlistManager;

/**
 * Entry point for the Flower Mart Core Java Backend Server.
 * Uses only built-in JDK HttpServer (no Spring Boot, Hibernate, Maven, or JDBC).
 */
public class Main {

    private static int resolvePort() {
        String envPort = System.getenv("FLOWERMART_PORT");
        if (envPort != null && !envPort.trim().isEmpty()) {
            try { return Integer.parseInt(envPort.trim()); } catch (NumberFormatException ignored) {}
        }
        for (String path : new String[] { "System/config/server.properties", "../System/config/server.properties", "config/server.properties" }) {
            File file = new File(path);
            if (file.exists() && file.isFile()) {
                Properties props = new Properties();
                try (FileInputStream fis = new FileInputStream(file)) {
                    props.load(fis);
                    return Integer.parseInt(props.getProperty("server.port", "8081").trim());
                } catch (Exception ignored) {}
                break;
            }
        }
        return 8081;
    }

    public static void main(String[] args) {
        int port = resolvePort();
        try {
            // Initialize MySQL JDBC Connectivity (Backend/Database)
            DatabaseConnection dbConnection = new DatabaseConnection();
            DatabaseInitializer dbInitializer = new DatabaseInitializer(dbConnection);
            boolean dbReady = dbInitializer.initialize();
            DatabaseManager dbManager = new DatabaseManager(dbConnection);
            dbManager.setDbAvailable(dbReady, dbInitializer.getStatusMessage());

            SessionService sessionService = new SessionService();
            UserService userService = new UserService(sessionService);
            userService.setDatabaseManager(dbManager);

            FlowerService flowerService = new FlowerService();
            flowerService.setDatabaseManager(dbManager);

            EmailService emailService = new EmailService(dbManager);
            CommerceService commerceService = new CommerceService(userService, flowerService, dbManager, emailService);

            // Hydrate persisted MySQL records across restarts when database connection is active
            if (dbReady) {
                userService.hydrateFromDatabase();
                flowerService.hydrateFromDatabase();
                emailService.hydrateFromDatabase();
                commerceService.hydrateFromDatabase();
            }

            HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

            // Simple health check endpoint
            server.createContext("/api/health", exchange -> {
                if (Validation.handleCorsPreflight(exchange)) {
                    return;
                }
                Validation.sendJson(
                    exchange,
                    200,
                    "{\"success\":true,\"service\":\"Flower Mart Core Java Backend\","
                    + "\"status\":\"running\",\"databaseConnected\":" + dbManager.isDbAvailable() + "}"
                );
            });

            // 25. MySQL JDBC Database Status endpoint
            server.createContext("/api/database/status", exchange -> {
                if (FlowerValidation.handleCorsPreflight(exchange)) {
                    return;
                }
                List<String> tables = dbManager.listDatabaseTables();
                StringBuilder tblJson = new StringBuilder("[");
                for (int i = 0; i < tables.size(); i++) {
                    if (i > 0) tblJson.append(",");
                    tblJson.append("\"").append(Validation.escapeJson(tables.get(i))).append("\"");
                }
                tblJson.append("]");
                String msg = dbManager.isDbAvailable()
                    ? "Connected to flower_mart_db via JDBC."
                    : dbManager.getLastDbError();
                Validation.sendJson(
                    exchange,
                    200,
                    "{\"success\":true,"
                    + "\"driverLoaded\":" + dbConnection.isDriverLoaded() + ","
                    + "\"connected\":" + dbManager.isDbAvailable() + ","
                    + "\"database\":\"flower_mart_db\","
                    + "\"tablesCount\":" + tables.size() + ","
                    + "\"tables\":" + tblJson + ","
                    + "\"message\":\"" + Validation.escapeJson(msg) + "\""
                    + "}"
                );
            });

            // 1. User Registration
            UserRegistration userRegHandler = new UserRegistration(userService);
            userRegHandler.setEmailService(emailService);
            server.createContext("/api/users/register", userRegHandler);

            // 2. User Login & Logout
            UserLogin userLoginHandler = new UserLogin(userService, sessionService);
            server.createContext("/api/users/login", userLoginHandler);
            server.createContext("/api/users/logout", userLoginHandler);

            // 3. User Profile Management
            server.createContext("/api/users/profile", new UserProfile(userService, sessionService));

            // 4. Separate Admin Authentication & Secure Password Rotation
            AdminAuthentication adminAuthHandler = new AdminAuthentication(sessionService);
            adminAuthHandler.setDatabaseManager(dbManager);
            server.createContext("/api/admin/login", adminAuthHandler);
            server.createContext("/api/admin/logout", adminAuthHandler);
            server.createContext("/api/admin/status", adminAuthHandler);
            server.createContext("/api/admin/change-password", adminAuthHandler);

            // 5. Flower Management (Add, Edit, Delete, Display, Assign Category)
            server.createContext("/api/flowers", new FlowerManagement(flowerService, sessionService));

            // 6. Flower Category Management
            server.createContext("/api/categories", new CategoryManagement(flowerService, sessionService));

            // 7. Flower Price Management
            FlowerPrice flowerPriceHandler = new FlowerPrice(flowerService, sessionService);
            server.createContext("/api/flowers/prices", flowerPriceHandler);
            server.createContext("/api/flowers/price/calculate", flowerPriceHandler);

            // 8. Flower Stock Management
            server.createContext("/api/flowers/stock", new FlowerStock(flowerService, sessionService));

            // 9. Search Functionality
            server.createContext("/api/search", new FlowerSearch(commerceService));

            // 10. Filter Functionality
            server.createContext("/api/filter", new FlowerFilter(commerceService));

            // 11. Shopping Cart Management & Custom Bouquet Integration
            server.createContext("/api/cart", new ShoppingCart(commerceService, sessionService));
            CustomBouquetHandler customBouquetHandler = new CustomBouquetHandler(commerceService, sessionService);
            server.createContext("/api/bouquets/custom", customBouquetHandler);
            server.createContext("/api/cart/custom", customBouquetHandler);

            // 12. Wishlist Management
            server.createContext("/api/wishlist", new WishlistManager(commerceService, sessionService));

            // 13. Order Placement
            OrderPlacement orderPlacement = new OrderPlacement(commerceService, sessionService);
            server.createContext("/api/orders", orderPlacement);
            server.createContext("/api/orders/place", orderPlacement);

            // 14. Order Tracking
            server.createContext("/api/orders/track", new OrderTracking(commerceService, sessionService));

            // 15. Order Cancellation
            server.createContext("/api/orders/cancel", new OrderCancellation(commerceService, sessionService));

            // 16. Payment Management
            server.createContext("/api/payments", new PaymentManager(commerceService, sessionService));

            // 17. Coupon & Discount Management
            CouponManager couponManager = new CouponManager(commerceService, sessionService);
            server.createContext("/api/coupons", couponManager);
            server.createContext("/api/coupons/apply", couponManager);

            // 18. Customer Address Management
            AddressManager addressManager = new AddressManager(commerceService, sessionService);
            server.createContext("/api/addresses", addressManager);
            server.createContext("/api/addresses/default", addressManager);

            // 19. Customer Feedback & Reviews
            server.createContext("/api/reviews", new ReviewManager(commerceService, sessionService));

            // 20. Contact Form Management
            server.createContext("/api/contact", new ContactManager(commerceService, sessionService));

            // 21. Email Notifications
            server.createContext("/api/notifications", new NotificationHandler(emailService, sessionService));

            // 22. Invoice Generation (JSON + PDF)
            InvoiceGenerator invoiceGenerator = new InvoiceGenerator(commerceService, sessionService);
            server.createContext("/api/invoices", invoiceGenerator);
            server.createContext("/api/invoices/pdf", invoiceGenerator);

            // 23. Sales Reports (Admin only)
            server.createContext("/api/reports/sales", new SalesReportGenerator(commerceService, sessionService));

            // 24. Admin Dashboard Management & Admin Customers
            AdminDashboard adminDashboard = new AdminDashboard(commerceService, sessionService, dbManager);
            server.createContext("/api/admin/dashboard", adminDashboard);
            server.createContext("/api/admin/customers", adminDashboard);

            server.setExecutor(Executors.newFixedThreadPool(8));
            server.start();

            System.out.println("===================================================");
            System.out.println("  Flower Mart Core Java Backend running on :" + port);
            System.out.println("  Health Check : http://localhost:" + port + "/api/health");
            System.out.println("  JDBC Status  : " + dbInitializer.getStatusMessage());
            System.out.println("===================================================");
        } catch (IOException ex) {
            System.err.println("Failed to start Flower Mart backend server: " + ex.getMessage());
        }
    }
}
