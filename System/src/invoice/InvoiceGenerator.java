package invoice;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import order.OrderItem;
import service.CommerceService;
import service.SessionService;
import util.FlowerValidation;
import util.SystemValidation;
import util.Validation;

/**
 * HTTP handler for Invoice Generation (Functionality 22).
 * Generates unique invoice numbers, itemized INR calculations, and simple Core Java PDF invoices.
 *
 * Endpoints:
 *   GET /api/invoices?orderId=...           - Retrieve JSON invoice
 *   GET /api/invoices/pdf?orderId=...       - Download generated PDF invoice
 */
public class InvoiceGenerator implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;

    public InvoiceGenerator(CommerceService commerceService, SessionService sessionService) {
        this.commerceService = commerceService;
        this.sessionService = sessionService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (FlowerValidation.handleCorsPreflight(exchange)) {
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use GET."));
            return;
        }

        String caller = SystemValidation.requireCustomerOrAdmin(exchange, sessionService, null);
        if (caller == null) return;

        Map<String, String> query = FlowerValidation.parseQueryParams(exchange.getRequestURI().getRawQuery());
        String orderId = FlowerValidation.resolveParam(query, null, "orderId", "id");
        String invoiceNumber = query.get("invoiceNumber");

        if (orderId == null && !Validation.isNotBlank(invoiceNumber)) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "Provide orderId or invoiceNumber."));
            return;
        }

        Invoice invoice = commerceService.getInvoiceByOrderOrNumber(orderId, invoiceNumber);
        if (invoice == null) {
            Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Invoice not found."));
            return;
        }
        if (!"ADMIN".equals(caller) && !invoice.getCustomerEmail().equalsIgnoreCase(caller)) {
            Validation.sendJson(exchange, 403, Validation.jsonMessage(false, "Access denied: you can view only your own invoices."));
            return;
        }

        String path = exchange.getRequestURI().getPath();
        if (path.endsWith("/pdf")) {
            byte[] pdfBytes = buildSimplePdf(invoice);
            exchange.getResponseHeaders().set("Content-Type", "application/pdf");
            exchange.getResponseHeaders().set(
                "Content-Disposition",
                "attachment; filename=\"" + invoice.getInvoiceNumber() + ".pdf\""
            );
            exchange.sendResponseHeaders(200, pdfBytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(pdfBytes);
            }
            return;
        }

        Validation.sendJson(exchange, 200, "{\"success\":true,\"invoice\":" + invoice.toJson() + "}");
    }

    /** Generate a valid minimal PDF 1.4 document using only Core Java. */
    private byte[] buildSimplePdf(Invoice invoice) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("FLOWER MART INDIA - TAX INVOICE");
        lines.add("Vastral, Ahmedabad, Gujarat, India | Phone: 9512149998");
        lines.add("----------------------------------------------------------------");
        lines.add("Invoice No : " + invoice.getInvoiceNumber());
        lines.add("Order ID   : " + invoice.getOrderId());
        lines.add("Issued At  : " + invoice.getIssuedAt());
        lines.add("Customer   : " + invoice.getCustomerName() + " (" + invoice.getCustomerEmail() + ")");
        lines.add("Address    : " + invoice.getDeliveryAddress());
        lines.add("Payment    : " + invoice.getPaymentMethod() + " (" + invoice.getPaymentStatus() + ")");
        lines.add("----------------------------------------------------------------");
        lines.add("Items:");
        for (OrderItem item : invoice.getItems()) {
            lines.add(String.format(
                "  - %s x %d @ Rs. %.2f = Rs. %.2f",
                item.getFlowerName(), item.getQuantity(), item.getUnitPrice(), item.getLineTotal()
            ));
        }
        lines.add("----------------------------------------------------------------");
        if (invoice.getBouquetDetails() != null && !invoice.getBouquetDetails().isEmpty()) {
            lines.add("Custom Bouquet : " + invoice.getBouquetDetails());
            lines.add(String.format("Addon Charges  : Rs. %.2f (Size/Wrap/Ribbon/Card)", invoice.getBouquetAddonCharges()));
        }
        lines.add(String.format("Subtotal   : Rs. %.2f", invoice.getSubtotal()));
        if (!invoice.getCouponCode().isEmpty()) {
            lines.add(String.format("Discount (%s) : -Rs. %.2f", invoice.getCouponCode(), invoice.getDiscountAmount()));
        } else {
            lines.add(String.format("Discount   : -Rs. %.2f", invoice.getDiscountAmount()));
        }
        lines.add(String.format("TOTAL PAID : Rs. %.2f", invoice.getTotalAmount()));
        lines.add("----------------------------------------------------------------");
        lines.add("Thank you for shopping with Flower Mart!");

        StringBuilder stream = new StringBuilder();
        stream.append("BT\n/F1 11 Tf\n50 770 Td\n16 TL\n");
        for (int i = 0; i < lines.size(); i++) {
            String escaped = escapePdfText(lines.get(i));
            if (i == 0) {
                stream.append("(").append(escaped).append(") Tj\n");
            } else {
                stream.append("T* (").append(escaped).append(") Tj\n");
            }
        }
        stream.append("ET\n");
        byte[] contentBytes = stream.toString().getBytes(StandardCharsets.US_ASCII);

        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();

        writeAscii(pdf, "%PDF-1.4\n");

        offsets.add(pdf.size());
        writeAscii(pdf, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

        offsets.add(pdf.size());
        writeAscii(pdf, "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n");

        offsets.add(pdf.size());
        writeAscii(pdf, "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] "
            + "/Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n");

        offsets.add(pdf.size());
        writeAscii(pdf, "4 0 obj\n<< /Length " + contentBytes.length + " >>\nstream\n");
        pdf.write(contentBytes);
        writeAscii(pdf, "endstream\nendobj\n");

        offsets.add(pdf.size());
        writeAscii(pdf, "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>\nendobj\n");

        int xrefStart = pdf.size();
        writeAscii(pdf, "xref\n0 " + (offsets.size() + 1) + "\n");
        writeAscii(pdf, "0000000000 65535 f \n");
        for (int off : offsets) {
            writeAscii(pdf, String.format("%010d 00000 n \n", off));
        }
        writeAscii(pdf, "trailer\n<< /Size " + (offsets.size() + 1) + " /Root 1 0 R >>\n");
        writeAscii(pdf, "startxref\n" + xrefStart + "\n%%EOF\n");

        return pdf.toByteArray();
    }

    private void writeAscii(ByteArrayOutputStream out, String text) throws IOException {
        out.write(text.getBytes(StandardCharsets.US_ASCII));
    }

    private String escapePdfText(String text) {
        if (text == null) return "";
        StringBuilder safe = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\' || c == '(' || c == ')') {
                safe.append('\\').append(c);
            } else if (c >= 32 && c <= 126) {
                safe.append(c);
            } else {
                safe.append(' ');
            }
        }
        return safe.toString();
    }
}
