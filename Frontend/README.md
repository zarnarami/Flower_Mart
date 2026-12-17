# Flower Mart — Frontend Showcase

**Flower Mart** is a responsive Indian online flower shopping storefront built purely with **HTML5, CSS3, and Vanilla JavaScript**, designed for future integration with a **Java / Spring Boot REST API** and **MySQL** database.

## Folder Structure

```
Frontend/
├── index.html
├── shop.html
├── categories.html
├── bouquets.html
├── customize.html
├── occasions.html
├── product-details.html
├── cart.html
├── wishlist.html
├── checkout.html
├── login.html
├── register.html
├── account.html
├── orders.html
├── about.html
├── contact.html
├── faq.html
├── css/
│   ├── style.css
│   ├── components.css
│   ├── pages.css
│   └── responsive.css
├── js/
│   ├── products.js
│   ├── cart.js
│   ├── wishlist.js
│   ├── bouquet-builder.js
│   ├── filters.js
│   ├── validation.js
│   └── main.js
├── assets/
│   ├── images/
│   ├── icons/
│   └── fonts/
└── README.md
```

## Key Features Implemented (Frontend Demo)

- **17 Flower Varieties** with realistic Indian Rupee (₹) pricing, color swatches, stock badges, and quantity selectors.
- **12 Occasion Bouquet Categories** on `bouquets.html` and `occasions.html`.
- **8-Step Interactive Custom Bouquet Builder** (`customize.html`) with live dynamic INR calculation, preview modal, reset, and add-to-cart.
- **Search, Category Filtering, Price Range Filtering & Sorting** (`shop.html`).
- **Shopping Cart, Wishlist, Checkout Validation & Demo Account Flow** persisted via `localStorage`.

> **Note:** This phase is a frontend-only demonstration. Authentication, checkout order confirmation, and account profiles operate locally in `localStorage` without a live backend or payment gateway.

## How to Run

1. Open `Frontend/index.html` directly in any modern web browser, **or**
2. Serve the `Frontend/` folder via any static server (e.g. VS Code Live Server or `python -m http.server 8080`).
