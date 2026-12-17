/* =========================================================
   FLOWER MART – A DREAM IN BLOOM
   Floating Glass Navigation, Drifting Petals, Parallax & Cards
   ========================================================= */

const USER_SESSION_KEY = 'flower_mart_demo_user_v1';
const ORDERS_STORAGE_KEY = 'flower_mart_demo_orders_v1';

window.DemoSession = {
  getUser() {
    try {
      const raw = localStorage.getItem(USER_SESSION_KEY);
      return raw ? JSON.parse(raw) : null;
    } catch (e) {
      return null;
    }
  },
  getToken() {
    return window.FlowerMartAPI ? window.FlowerMartAPI.getToken() : '';
  },
  setUser(user) {
    localStorage.setItem(USER_SESSION_KEY, JSON.stringify(user));
  },
  setSession(user, token) {
    if (user) localStorage.setItem(USER_SESSION_KEY, JSON.stringify(user));
    if (token) localStorage.setItem('flower_mart_user_token_v1', token);
  },
  logout() {
    const token = this.getToken();
    if (token && window.FlowerMartAPI) {
      window.FlowerMartAPI.request('/api/users/logout', { method: 'POST' }).catch(() => {});
    }
    localStorage.removeItem(USER_SESSION_KEY);
    localStorage.removeItem('flower_mart_user_token_v1');
  },
  getOrders() {
    try {
      const raw = localStorage.getItem(ORDERS_STORAGE_KEY);
      if (raw) return JSON.parse(raw);
    } catch (e) { /* ignore */ }
    return [];
  },
  addOrder(order) {
    const orders = this.getOrders();
    orders.unshift(order);
    localStorage.setItem(ORDERS_STORAGE_KEY, JSON.stringify(orders));
  }
};

window.showToast = function (message, type = 'info') {
  let container = document.getElementById('toast-container');
  if (!container) {
    container = document.createElement('div');
    container.id = 'toast-container';
    container.className = 'toast-container';
    document.body.appendChild(container);
  }

  const toast = document.createElement('div');
  toast.className = `toast toast-${type}`;
  toast.innerHTML = `
    <i data-lucide="${type === 'success' ? 'check-circle-2' : type === 'warning' ? 'alert-triangle' : 'flower-2'}"></i>
    <span>${message}</span>
  `;
  container.appendChild(toast);
  if (typeof lucide !== 'undefined') lucide.createIcons();

  setTimeout(() => {
    toast.style.opacity = '0';
    toast.style.transform = 'translateY(10px)';
    toast.style.transition = 'all 0.25s ease';
    setTimeout(() => toast.remove(), 260);
  }, 3000);
};

window.refreshIcons = function () {
  if (typeof lucide !== 'undefined') {
    lucide.createIcons();
  }
};

function getCurrentPageName() {
  const path = window.location.pathname;
  return path.substring(path.lastIndexOf('/') + 1) || 'index.html';
}

function injectPageProgressBar() {
  if (document.querySelector('.page-progress-bar')) return;
  const bar = document.createElement('div');
  bar.className = 'page-progress-bar';
  document.body.prepend(bar);
}

/* Lightweight Floating Pastel Petals Layer */
function injectFloatingPetals() {
  if (document.querySelector('.floating-petals-layer')) return;
  const layer = document.createElement('div');
  layer.className = 'floating-petals-layer';
  layer.setAttribute('aria-hidden', 'true');

  const petalColors = ['#F8DDE5', '#E8DFF5', '#DCEFFA', '#FFE6D5', '#E0F0E5'];
  const count = window.innerWidth < 640 ? 6 : 11;

  for (let i = 0; i < count; i++) {
    const petal = document.createElement('div');
    petal.className = 'drifting-petal';
    const left = (i * (100 / count) + Math.random() * 6).toFixed(1);
    const duration = (15 + (i % 5) * 3.5).toFixed(1);
    const delay = (-i * 2.1).toFixed(1);
    const size = 16 + (i % 4) * 6;
    const color = petalColors[i % petalColors.length];

    petal.style.left = `${left}%`;
    petal.style.width = `${size}px`;
    petal.style.height = `${size}px`;
    petal.style.animationDuration = `${duration}s`;
    petal.style.animationDelay = `${delay}s`;
    petal.innerHTML = `
      <svg viewBox="0 0 32 32" fill="${color}" style="width:100%; height:100%; filter:drop-shadow(0 2px 6px rgba(143,118,174,0.18));">
        <path d="M16 2 C23 8, 28 18, 16 30 C4 18, 9 8, 16 2 Z"/>
      </svg>
    `;
    layer.appendChild(petal);
  }
  document.body.appendChild(layer);
}

/* Gentle Scroll Parallax for Floating Floral Elements */
function initScrollParallax() {
  const nodes = document.querySelectorAll('[data-parallax]');
  if (!nodes.length) return;

  let ticking = false;
  const update = () => {
    const y = window.scrollY;
    nodes.forEach(el => {
      const speed = parseFloat(el.getAttribute('data-parallax')) || 0.06;
      el.style.transform = `translate3d(0, ${(y * speed).toFixed(1)}px, 0)`;
    });
    ticking = false;
  };

  window.addEventListener('scroll', () => {
    if (!ticking) {
      window.requestAnimationFrame(update);
      ticking = true;
    }
  }, { passive: true });
}

function renderSharedHeader() {
  const host = document.getElementById('shared-header-root');
  if (!host) return;

  const current = getCurrentPageName();
  const user = window.DemoSession.getUser();
  const navItems = [
    { href: 'index.html', label: 'Home' },
    { href: 'flowers.html', label: 'Flowers' },
    { href: 'bouquets.html', label: 'Bouquets' },
    { href: 'customize.html', label: 'Build Bouquet' },
    { href: 'occasions.html', label: 'Occasions' },
    { href: 'about.html', label: 'About Us' },
    { href: 'contact.html', label: 'Contact' }
  ];

  host.innerHTML = `
    <div class="announcement-bar">
      <div class="container announcement-track">
        <span class="announcement-item"><i data-lucide="sparkles"></i> Flower Mart &bull; A Dream in Bloom</span>
        <span class="announcement-item"><i data-lucide="flower-2"></i> Fresh Farm-Cut Blooms &amp; Floating Floral Artistry</span>
        <span class="announcement-item"><i data-lucide="truck"></i> Complimentary Delivery on Orders Above ₹999</span>
      </div>
    </div>

    <header class="site-header" id="site-header">
      <div class="navbar-shell">
        <div class="navbar">
          <a href="index.html" class="brand-logo" aria-label="Flower Mart Home">
            <span class="brand-mark"><i data-lucide="flower-2"></i></span>
            <span class="brand-text">
              <span class="brand-name">Flower Mart</span>
              <span class="brand-tagline">A Dream in Bloom</span>
            </span>
          </a>

          <nav class="nav-links" aria-label="Primary Navigation">
            ${navItems.map(item => `
              <a href="${item.href}" class="nav-link ${current === item.href ? 'active' : ''}">${item.label}</a>
            `).join('')}
          </nav>

          <div class="nav-actions">
            <button type="button" class="icon-btn" id="open-search-overlay" aria-label="Search flowers" title="Search">
              <i data-lucide="search"></i>
            </button>

            <a href="wishlist.html" class="icon-btn" aria-label="Wishlist" title="Wishlist">
              <i data-lucide="heart"></i>
              <span class="badge-count hidden" data-wishlist-badge>0</span>
            </a>

            <a href="cart.html" class="icon-btn" aria-label="Shopping Cart" title="Shopping Cart">
              <i data-lucide="shopping-bag"></i>
              <span class="badge-count hidden" data-cart-badge>0</span>
            </a>

            <a href="${user ? 'account.html' : 'login.html'}" class="nav-login-btn" title="${user ? 'My Profile' : 'Login'}">
              <i data-lucide="user"></i>
              <span>${user ? user.name.split(' ')[0] : 'Login'}</span>
            </a>

            <button type="button" class="mobile-menu-toggle" id="mobile-menu-open" aria-label="Open menu">
              <i data-lucide="menu"></i>
            </button>
          </div>
        </div>
      </div>
    </header>

    <!-- Search Overlay Modal -->
    <div class="search-overlay" id="search-overlay" aria-hidden="true">
      <div class="search-overlay-box">
        <button type="button" class="modal-close" id="close-search-overlay" aria-label="Close search">
          <i data-lucide="x"></i>
        </button>
        <span class="section-eyebrow">Botanical Search</span>
        <h3 style="margin-bottom:0.35rem;">Find Your Dream Bloom</h3>
        <p style="font-size:0.88rem;">Search single flowers, pooja blossoms, or bespoke pastel bouquets.</p>
        <form class="search-overlay-form" id="header-search-form" role="search">
          <input type="search" id="header-search-input" placeholder="Search Red Rose, Lotus, Marigold, Mogra, Kaner..." aria-label="Search flowers" />
          <button type="submit" class="btn btn-primary">Search</button>
        </form>
        <div class="filter-pills mt-3">
          <a href="flowers.html?flower=Red%20Rose" class="filter-pill">Red Rose</a>
          <a href="flowers.html?flower=Lotus" class="filter-pill">Lotus</a>
          <a href="flowers.html?flower=Marigold" class="filter-pill">Marigold</a>
          <a href="flowers.html?flower=Mogra" class="filter-pill">Mogra</a>
          <a href="flowers.html?flower=Kaner" class="filter-pill">Kaner</a>
          <a href="customize.html" class="filter-pill">Build Your Bouquet</a>
        </div>
      </div>
    </div>

    <!-- Mobile Navigation Drawer -->
    <div class="mobile-drawer" id="mobile-drawer" aria-hidden="true">
      <div class="mobile-drawer-backdrop" id="mobile-drawer-backdrop"></div>
      <div class="mobile-drawer-panel">
        <div class="mobile-drawer-header">
          <a href="index.html" class="brand-logo">
            <span class="brand-mark"><i data-lucide="flower-2"></i></span>
            <span class="brand-text">
              <span class="brand-name">Flower Mart</span>
              <span class="brand-tagline">A Dream in Bloom</span>
            </span>
          </a>
          <button type="button" class="icon-btn" id="mobile-menu-close" aria-label="Close menu">
            <i data-lucide="x"></i>
          </button>
        </div>

        <form class="search-overlay-form" style="margin-top:0;" id="mobile-search-form" role="search">
          <input type="search" id="mobile-search-input" placeholder="Search flowers..." aria-label="Mobile search" />
          <button type="submit" class="btn btn-primary btn-sm">Go</button>
        </form>

        <nav class="mobile-nav-list" aria-label="Mobile Navigation">
          <a href="index.html" class="${current === 'index.html' ? 'active' : ''}"><i data-lucide="home"></i> Home</a>
          <a href="flowers.html" class="${current === 'flowers.html' ? 'active' : ''}"><i data-lucide="flower-2"></i> Flowers</a>
          <a href="bouquets.html" class="${current === 'bouquets.html' ? 'active' : ''}"><i data-lucide="gift"></i> Bouquets</a>
          <a href="customize.html" class="${current === 'customize.html' ? 'active' : ''}"><i data-lucide="wand-2"></i> Build Your Bouquet</a>
          <a href="occasions.html" class="${current === 'occasions.html' ? 'active' : ''}"><i data-lucide="calendar-heart"></i> Occasions</a>
          <a href="wishlist.html" class="${current === 'wishlist.html' ? 'active' : ''}"><i data-lucide="heart"></i> Wishlist</a>
          <a href="cart.html" class="${current === 'cart.html' ? 'active' : ''}"><i data-lucide="shopping-bag"></i> Cart</a>
          <a href="about.html" class="${current === 'about.html' ? 'active' : ''}"><i data-lucide="info"></i> About Us</a>
          <a href="contact.html" class="${current === 'contact.html' ? 'active' : ''}"><i data-lucide="phone"></i> Contact</a>
          <a href="faq.html" class="${current === 'faq.html' ? 'active' : ''}"><i data-lucide="help-circle"></i> FAQ</a>
          <a href="${user ? 'account.html' : 'login.html'}" class="${current === 'login.html' || current === 'account.html' ? 'active' : ''}">
            <i data-lucide="user"></i> ${user ? 'Profile (' + user.name.split(' ')[0] + ')' : 'Login / Register'}
          </a>
        </nav>
      </div>
    </div>
  `;

  const searchOverlay = document.getElementById('search-overlay');
  const openSearchBtn = document.getElementById('open-search-overlay');
  const closeSearchBtn = document.getElementById('close-search-overlay');
  const searchInput = document.getElementById('header-search-input');

  const closeSearch = () => {
    if (!searchOverlay) return;
    searchOverlay.classList.remove('open');
    searchOverlay.setAttribute('aria-hidden', 'true');
  };

  if (openSearchBtn && searchOverlay) {
    openSearchBtn.addEventListener('click', () => {
      searchOverlay.classList.add('open');
      searchOverlay.setAttribute('aria-hidden', 'false');
      if (searchInput) setTimeout(() => searchInput.focus(), 100);
    });
  }
  if (closeSearchBtn) closeSearchBtn.addEventListener('click', closeSearch);
  if (searchOverlay) {
    searchOverlay.addEventListener('click', e => {
      if (e.target === searchOverlay) closeSearch();
    });
  }

  ['header-search-form', 'mobile-search-form'].forEach(formId => {
    const form = document.getElementById(formId);
    if (!form) return;
    form.addEventListener('submit', e => {
      e.preventDefault();
      const input = form.querySelector('input');
      const query = (input.value || '').trim();
      window.location.href = query ? `flowers.html?q=${encodeURIComponent(query)}` : 'flowers.html';
    });
  });

  const drawer = document.getElementById('mobile-drawer');
  const openBtn = document.getElementById('mobile-menu-open');
  const closeBtn = document.getElementById('mobile-menu-close');
  const backdrop = document.getElementById('mobile-drawer-backdrop');

  const closeDrawer = () => {
    drawer.classList.remove('open');
    drawer.setAttribute('aria-hidden', 'true');
  };

  if (openBtn) {
    openBtn.addEventListener('click', () => {
      drawer.classList.add('open');
      drawer.setAttribute('aria-hidden', 'false');
    });
  }
  if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
  if (backdrop) backdrop.addEventListener('click', closeDrawer);

  const updateScrollHeader = () => {
    const header = document.getElementById('site-header');
    if (header) header.classList.toggle('scrolled', window.scrollY > 24);
  };
  window.addEventListener('scroll', updateScrollHeader, { passive: true });
  updateScrollHeader();
}

function renderSharedFooter() {
  const host = document.getElementById('shared-footer-root');
  if (!host) return;

  host.innerHTML = `
    <footer class="site-footer">
      <svg class="footer-petal-decor decor-1" viewBox="0 0 120 120" fill="currentColor" aria-hidden="true">
        <path d="M60 8 C84 30, 102 64, 60 112 C18 64, 36 30, 60 8 Z"/>
      </svg>
      <svg class="footer-petal-decor decor-2" viewBox="0 0 120 120" fill="currentColor" aria-hidden="true">
        <circle cx="60" cy="34" r="22"/><circle cx="85" cy="56" r="22"/><circle cx="75" cy="84" r="22"/><circle cx="45" cy="84" r="22"/><circle cx="35" cy="56" r="22"/>
      </svg>

      <div class="container">
        <div class="footer-grid">
          <div class="footer-brand">
            <a href="index.html" class="brand-logo">
              <span class="brand-mark"><i data-lucide="flower-2"></i></span>
              <span class="brand-text">
                <span class="brand-name">Flower Mart</span>
                <span class="brand-tagline">A Dream in Bloom</span>
              </span>
            </a>
            <p class="footer-desc">
              A peaceful botanical sanctuary where fragrant Indian blooms, pastel roses, and floating floral creations bring quiet magic to every celebration.
            </p>
            <div class="social-links">
              <a href="contact.html" class="social-link" aria-label="Instagram"><i data-lucide="instagram"></i></a>
              <a href="contact.html" class="social-link" aria-label="Facebook"><i data-lucide="facebook"></i></a>
              <a href="contact.html" class="social-link" aria-label="Twitter"><i data-lucide="twitter"></i></a>
              <a href="contact.html" class="social-link" aria-label="YouTube"><i data-lucide="youtube"></i></a>
            </div>
          </div>

          <div class="footer-col">
            <h4>Garden Links</h4>
            <ul class="footer-links">
              <li><a href="index.html">Home</a></li>
              <li><a href="flowers.html">Flowers</a></li>
              <li><a href="bouquets.html">Occasion Collections</a></li>
              <li><a href="customize.html">Build Your Bouquet</a></li>
              <li><a href="occasions.html">Shop by Occasion</a></li>
              <li><a href="about.html">About Us</a></li>
              <li><a href="admin.html">Admin Portal</a></li>
            </ul>
          </div>

          <div class="footer-col">
            <h4>Flower Varieties</h4>
            <ul class="footer-links">
              <li><a href="flowers.html?flower=Red%20Rose">Red Rose &amp; Yellow Rose</a></li>
              <li><a href="flowers.html?flower=Lotus">Lotus &amp; Hibiscus</a></li>
              <li><a href="flowers.html?flower=Marigold">Marigold &amp; Jasmine</a></li>
              <li><a href="flowers.html?flower=Gerbera">Gerbera &amp; Sunflower</a></li>
              <li><a href="flowers.html?flower=Mogra">Mogra &amp; Kaner</a></li>
              <li><a href="flowers.html">All 10 Flowers</a></li>
            </ul>
          </div>

          <div class="footer-col">
            <h4>Customer Support</h4>
            <ul class="footer-links">
              <li><a href="account.html">My Profile</a></li>
              <li><a href="orders.html">My Orders</a></li>
              <li><a href="wishlist.html">Wishlist</a></li>
              <li><a href="cart.html">Shopping Cart</a></li>
              <li><a href="faq.html">FAQ &amp; Care Guide</a></li>
              <li><a href="contact.html">Contact Us</a></li>
            </ul>
          </div>

          <div class="footer-col">
            <h4>Floral Letters</h4>
            <p style="font-size:0.84rem; margin-bottom:0.75rem;">Receive gentle seasonal bloom dispatches.</p>
            <form id="footer-newsletter-form" style="display:flex; gap:0.45rem; margin-bottom:1.15rem;">
              <input type="email" id="footer-newsletter-email" placeholder="Your email..." required class="form-control" style="padding:0.55rem 0.9rem; border-radius:999px; font-size:0.82rem;" aria-label="Footer newsletter email" />
              <button type="submit" class="btn btn-primary btn-sm">Join</button>
            </form>
            <div class="footer-contact-list">
              <div class="footer-contact-item">
                <i data-lucide="map-pin"></i>
                <span>Vastral, Ahmedabad, Gujarat, India.</span>
              </div>
              <div class="footer-contact-item">
                <i data-lucide="phone"></i>
                <a href="tel:9512149998" style="color:inherit; font-weight:600;">9512149998</a>
              </div>
              <div class="footer-contact-item">
                <i data-lucide="mail"></i>
                <span>care@flowermart.in</span>
              </div>
            </div>
          </div>
        </div>

        <div class="footer-bottom" style="flex-direction:column; text-align:center; gap:0.45rem;">
          <div style="font-weight:600; font-size:0.95rem; color:var(--ink-primary); letter-spacing:0.03em;">
            Created by Zarna Rami
          </div>
          <div style="display:flex; justify-content:center; align-items:center; gap:1.25rem; flex-wrap:wrap;">
            <span>&copy; 2026 Flower Mart &bull; A Dream in Bloom. All rights reserved.</span>
            <span class="footer-note">Floating softly between sky and crystal-clear water</span>
          </div>
        </div>
      </div>
    </footer>
  `;

  const footerNews = document.getElementById('footer-newsletter-form');
  if (footerNews) {
    footerNews.addEventListener('submit', e => {
      e.preventDefault();
      const email = document.getElementById('footer-newsletter-email').value.trim();
      if (email) {
        window.showToast(`Thank you! ${email} joined Flower Mart Letters (Demo).`, 'success');
        footerNews.reset();
      }
    });
  }
}

/* =========================================================
   Artistic Floral Display Product Card Renderer
   ========================================================= */

window.renderProductCard = function (item) {
  const isWishlisted = window.WishlistStore.has(item.id);
  const stockClass =
    item.stockStatus === 'In Stock'
      ? 'in-stock'
      : item.stockStatus === 'Low Stock'
      ? 'low-stock'
      : 'out-of-stock';

  const discountPct =
    item.oldPrice && item.oldPrice > item.price
      ? Math.round(((item.oldPrice - item.price) / item.oldPrice) * 100)
      : 0;

  const colorsHtml = (item.colors || [])
    .map(
      (c, idx) => `
      <button type="button"
        class="color-dot ${idx === 0 ? 'selected' : ''}"
        style="background-color: ${c.hex};"
        title="${c.name}"
        data-color-select="${item.id}"
        data-color-name="${c.name}"
        aria-label="Select ${c.name} color"></button>`
    )
    .join('');

  const defaultColor = item.colors && item.colors[0] ? item.colors[0].name : '';

  return `
    <article class="product-card" data-product-card="${item.id}">
      <div class="product-media">
        <a href="product-details.html?id=${encodeURIComponent(item.id)}">
          <img src="${item.image}" alt="${item.name}" />
        </a>
        <div class="product-badges">
          ${discountPct > 0 ? `<span class="badge badge-discount">${discountPct}% OFF</span>` : ''}
          ${item.isBestSeller ? '<span class="badge badge-pink">Best Seller</span>' : ''}
          ${item.isLuxury ? '<span class="badge badge-luxury">Luxury</span>' : ''}
        </div>
        <button type="button"
          class="wishlist-toggle-btn ${isWishlisted ? 'active' : ''}"
          data-wishlist-btn="${item.id}"
          aria-label="Add ${item.name} to wishlist"
          aria-pressed="${isWishlisted}">
          <i data-lucide="heart"></i>
        </button>

        <div class="product-hover-drawer">
          <div class="hover-story-snippet">
            ${item.combination ? item.combination : item.description}
          </div>
          <button type="button" class="quick-view-btn" data-quick-view="${item.id}">
            <i data-lucide="eye" style="width:14px;height:14px;"></i> Quick View
          </button>
        </div>
      </div>

      <div class="product-body">
        <div class="product-meta-top">
          <span class="product-category-label">${item.type === 'bouquet' ? item.occasion : item.category}</span>
          <span class="product-rating">
            <i data-lucide="star" style="width:13px;height:13px;fill:currentColor;"></i>
            ${item.rating || '4.9'}
          </span>
        </div>

        <h3 class="product-title">
          <a href="product-details.html?id=${encodeURIComponent(item.id)}">${item.name}</a>
        </h3>

        <p class="product-desc">${item.combination ? item.combination + ' — ' + item.description : item.description}</p>

        <div style="display:flex; align-items:center; justify-content:space-between; gap:0.5rem; flex-wrap:wrap;">
          ${colorsHtml ? `
            <div class="product-colors" data-color-group="${item.id}" data-selected-color="${defaultColor}">
              ${colorsHtml}
              <span class="color-text" data-color-label="${item.id}">${defaultColor}</span>
            </div>
          ` : '<span></span>'}
          <span class="product-stock ${stockClass}">${item.stockStatus}</span>
        </div>

        <div class="product-price-row">
          <div>
            <span class="price-current">${window.formatINR(item.price)}</span>
            ${item.oldPrice ? `<span class="price-old">${window.formatINR(item.oldPrice)}</span>` : ''}
          </div>
          <span class="product-unit">${item.unit || 'bouquet'}</span>
        </div>

        <div class="product-controls-row">
          <div class="qty-control" data-qty-control="${item.id}">
            <button type="button" class="qty-btn" data-qty-dec="${item.id}" aria-label="Decrease quantity">&minus;</button>
            <span class="qty-value" data-qty-val="${item.id}">1</span>
            <button type="button" class="qty-btn" data-qty-inc="${item.id}" aria-label="Increase quantity">+</button>
          </div>
          <a href="product-details.html?id=${encodeURIComponent(item.id)}" class="btn btn-secondary btn-sm">Details</a>
        </div>

        <div class="product-actions-row">
          <button type="button" class="btn btn-primary btn-sm" data-add-cart="${item.id}">
            <i data-lucide="shopping-bag"></i> Add to Cart
          </button>
          ${item.type === 'bouquet'
            ? `<a href="customize.html?preset=${encodeURIComponent(item.id)}" class="btn btn-outline-pink btn-sm" title="Customize this bouquet">Customize</a>`
            : `<button type="button" class="btn btn-outline-pink btn-sm" data-quick-view="${item.id}" title="Quick View"><i data-lucide="eye"></i></button>`}
        </div>
      </div>
    </article>
  `;
};

/* =========================================================
   Dreamy Quick View Modal
   ========================================================= */

window.openQuickViewModal = function (itemId) {
  const item = window.findCatalogItemById(itemId);
  if (!item) return;

  const existing = document.getElementById('bloomverse-quick-view');
  if (existing) existing.remove();

  let selectedColor = item.colors && item.colors[0] ? item.colors[0].name : '';
  let qty = 1;
  const isWishlisted = window.WishlistStore.has(item.id);
  const discountPct =
    item.oldPrice && item.oldPrice > item.price
      ? Math.round(((item.oldPrice - item.price) / item.oldPrice) * 100)
      : 0;

  const modal = document.createElement('div');
  modal.id = 'bloomverse-quick-view';
  modal.className = 'modal-backdrop';
  modal.innerHTML = `
    <div class="modal-dialog" role="dialog" aria-modal="true" aria-labelledby="qv-title">
      <button type="button" class="modal-close" id="qv-close" aria-label="Close Quick View">
        <i data-lucide="x"></i>
      </button>
      <div class="grid-2" style="gap:1.75rem; align-items:center;">
        <div style="border-radius:24px; overflow:hidden; border:var(--glass-border); background:var(--blush-pink); box-shadow:var(--shadow-dream-sm);">
          <img src="${item.image}" alt="${item.name}" style="width:100%; aspect-ratio:1/1; object-fit:cover;" />
        </div>
        <div>
          <div style="display:flex; gap:0.45rem; flex-wrap:wrap; margin-bottom:0.65rem;">
            <span class="badge badge-pink">${item.type === 'bouquet' ? item.occasion : item.category}</span>
            ${discountPct > 0 ? `<span class="badge badge-discount">${discountPct}% OFF</span>` : ''}
          </div>
          <h2 id="qv-title" style="font-size:1.75rem; margin-bottom:0.25rem;">${item.name}</h2>
          ${item.hindiName ? `<div class="font-editorial" style="font-style:italic; color:var(--rose-accent-hover); font-size:1.08rem; margin-bottom:0.6rem;">${item.hindiName}</div>` : ''}

          <div style="display:flex; align-items:center; gap:0.5rem; margin-bottom:0.85rem; font-size:0.85rem;">
            <span class="product-rating"><i data-lucide="star" style="width:14px;height:14px;fill:currentColor;"></i> ${item.rating || '4.9'}</span>
            <span class="text-muted">(${item.reviewsCount || 120} reviews)</span>
            <span class="product-stock in-stock">&bull; ${item.stockStatus}</span>
          </div>

          <div style="margin-bottom:0.9rem;">
            <span style="font-size:1.65rem; font-weight:700; color:var(--ink-primary);">${window.formatINR(item.price)}</span>
            ${item.oldPrice ? `<span class="price-old">${window.formatINR(item.oldPrice)}</span>` : ''}
            <span class="text-muted" style="font-size:0.82rem; margin-left:0.3rem;">${item.unit || 'bouquet'}</span>
          </div>

          <p style="font-size:0.88rem; margin-bottom:1rem;">${item.combination ? item.combination + ' — ' + item.description : item.description}</p>

          ${(item.colors && item.colors.length) ? `
            <div style="margin-bottom:1rem;">
              <div style="font-size:0.8rem; color:var(--ink-secondary); margin-bottom:0.4rem;">Shade: <strong id="qv-color-label">${selectedColor}</strong></div>
              <div class="product-colors">
                ${item.colors.map((c, i) => `
                  <button type="button" class="color-dot ${i === 0 ? 'selected' : ''}" style="background:${c.hex};" data-qv-color="${c.name}" aria-label="${c.name}"></button>
                `).join('')}
              </div>
            </div>
          ` : ''}

          <div style="display:flex; gap:0.65rem; align-items:center; flex-wrap:wrap; margin-bottom:0.85rem;">
            <div class="qty-control">
              <button type="button" class="qty-btn" id="qv-dec">&minus;</button>
              <span class="qty-value" id="qv-qty">1</span>
              <button type="button" class="qty-btn" id="qv-inc">+</button>
            </div>
            <button type="button" class="btn btn-primary btn-sm" id="qv-add" style="flex:1;">
              <i data-lucide="shopping-bag"></i> Add to Cart
            </button>
            <button type="button" class="wishlist-toggle-btn ${isWishlisted ? 'active' : ''}" style="position:static;" data-wishlist-btn="${item.id}" aria-label="Wishlist">
              <i data-lucide="heart"></i>
            </button>
          </div>

          <a href="product-details.html?id=${encodeURIComponent(item.id)}" class="btn btn-secondary btn-sm btn-block">
            View Full Botanical Details
          </a>
        </div>
      </div>
    </div>
  `;

  document.body.appendChild(modal);
  window.refreshIcons();

  const close = () => modal.remove();
  modal.querySelector('#qv-close').addEventListener('click', close);
  modal.addEventListener('click', e => { if (e.target === modal) close(); });

  modal.querySelectorAll('[data-qv-color]').forEach(btn => {
    btn.addEventListener('click', () => {
      modal.querySelectorAll('[data-qv-color]').forEach(b => b.classList.remove('selected'));
      btn.classList.add('selected');
      selectedColor = btn.getAttribute('data-qv-color');
      const lbl = modal.querySelector('#qv-color-label');
      if (lbl) lbl.textContent = selectedColor;
    });
  });

  modal.querySelector('#qv-dec').addEventListener('click', () => {
    qty = Math.max(1, qty - 1);
    modal.querySelector('#qv-qty').textContent = qty;
  });
  modal.querySelector('#qv-inc').addEventListener('click', () => {
    qty = Math.min(50, qty + 1);
    modal.querySelector('#qv-qty').textContent = qty;
  });
  modal.querySelector('#qv-add').addEventListener('click', () => {
    window.CartStore.addItem({
      id: item.id,
      name: item.name,
      price: item.price,
      image: item.image,
      unit: item.unit || 'bouquet',
      selectedColor,
      quantity: qty
    });
    close();
  });
};

function bindGlobalProductCardEvents() {
  document.addEventListener('click', e => {
    const qvBtn = e.target.closest('[data-quick-view]');
    if (qvBtn) {
      window.openQuickViewModal(qvBtn.getAttribute('data-quick-view'));
      return;
    }

    const wishBtn = e.target.closest('[data-wishlist-btn]');
    if (wishBtn) {
      const id = wishBtn.getAttribute('data-wishlist-btn');
      window.WishlistStore.toggle(id);
      return;
    }

    const colorDot = e.target.closest('[data-color-select]');
    if (colorDot) {
      const id = colorDot.getAttribute('data-color-select');
      const colorName = colorDot.getAttribute('data-color-name');
      const group = document.querySelector(`[data-color-group="${id}"]`);
      if (group) {
        group.querySelectorAll('.color-dot').forEach(d => d.classList.remove('selected'));
        colorDot.classList.add('selected');
        group.setAttribute('data-selected-color', colorName);
        const label = group.querySelector(`[data-color-label="${id}"]`);
        if (label) label.textContent = colorName;
      }
      return;
    }

    const decBtn = e.target.closest('[data-qty-dec]');
    if (decBtn) {
      const id = decBtn.getAttribute('data-qty-dec');
      const valEl = decBtn.parentElement.querySelector(`[data-qty-val="${id}"]`);
      if (valEl) {
        const current = parseInt(valEl.textContent, 10) || 1;
        valEl.textContent = Math.max(1, current - 1);
      }
      return;
    }

    const incBtn = e.target.closest('[data-qty-inc]');
    if (incBtn) {
      const id = incBtn.getAttribute('data-qty-inc');
      const valEl = incBtn.parentElement.querySelector(`[data-qty-val="${id}"]`);
      if (valEl) {
        const current = parseInt(valEl.textContent, 10) || 1;
        valEl.textContent = Math.min(50, current + 1);
      }
      return;
    }

    const addBtn = e.target.closest('[data-add-cart]');
    if (addBtn) {
      const id = addBtn.getAttribute('data-add-cart');
      const item = window.findCatalogItemById(id);
      if (!item) return;

      const card = addBtn.closest(`[data-product-card="${id}"]`);
      let qty = 1;
      let selectedColor = item.colors && item.colors[0] ? item.colors[0].name : '';

      if (card) {
        const qtyEl = card.querySelector(`[data-qty-val="${id}"]`);
        if (qtyEl) qty = parseInt(qtyEl.textContent, 10) || 1;
        const colorGroup = card.querySelector(`[data-color-group="${id}"]`);
        if (colorGroup) selectedColor = colorGroup.getAttribute('data-selected-color') || selectedColor;
      }

      window.CartStore.addItem({
        id: item.id,
        name: item.name,
        price: item.price,
        image: item.image,
        unit: item.unit || 'bouquet',
        selectedColor,
        quantity: qty
      });
    }
  });
}

function initScrollReveal() {
  const targets = document.querySelectorAll('.reveal');
  if (!targets.length) return;
  if (!('IntersectionObserver' in window)) {
    targets.forEach(el => el.classList.add('is-visible'));
    return;
  }

  const obs = new IntersectionObserver(
    entries => {
      entries.forEach(entry => {
        if (entry.isIntersecting) {
          entry.target.classList.add('is-visible');
          obs.unobserve(entry.target);
        }
      });
    },
    { threshold: 0.08 }
  );
  targets.forEach(el => obs.observe(el));
}

document.addEventListener('DOMContentLoaded', () => {
  injectPageProgressBar();
  injectFloatingPetals();
  renderSharedHeader();
  renderSharedFooter();
  bindGlobalProductCardEvents();
  window.CartStore.updateBadge();
  window.WishlistStore.updateBadge();
  initScrollReveal();
  initScrollParallax();
  window.refreshIcons();

  // Sync live flower catalog, prices, stock, cart, and wishlist from Core Java backend
  if (window.syncCatalogFromBackend) {
    window.syncCatalogFromBackend().then(() => {
      if (window.DemoSession.getToken()) {
        window.CartStore.syncFromBackend();
        window.WishlistStore.syncFromBackend();
      }
    });
  }
});
