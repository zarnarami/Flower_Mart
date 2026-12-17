/* =========================================================
   FLOWER MART - Complete Multi-Filter Engine (10 Real Flowers)
   Supports: Flower Name, Category, Min/Max Price, Price Slider,
             Availability, Search, Occasion, Sorting & Reset
   ========================================================= */

window.initFlowerCatalogFilters = function (config = {}) {
  const grid = document.getElementById(config.gridId || 'catalog-products-grid');
  if (!grid) return;

  const searchInput = document.getElementById(config.searchId || 'filter-search-input');
  const nameSelect = document.getElementById(config.nameSelectId || 'filter-flower-name');
  const categorySelect = document.getElementById(config.categorySelectId || 'filter-category-select');
  const availabilitySelect = document.getElementById(config.availabilitySelectId || 'filter-availability');
  const minPriceInput = document.getElementById(config.minPriceId || 'filter-min-price');
  const maxPriceInput = document.getElementById(config.maxPriceId || 'filter-max-price');
  const priceRange = document.getElementById(config.priceRangeId || 'filter-price-range');
  const priceRangeVal = document.getElementById(config.priceRangeValId || 'filter-price-value');
  const sortSelect = document.getElementById(config.sortId || 'filter-sort-select');
  const resultsCount = document.getElementById(config.countId || 'filter-results-count');
  const clearBtn = document.getElementById(config.clearId || 'clear-filters-btn');
  const categoryPillsHost = document.getElementById(config.categoryPillsId || 'filter-category-pills');

  let flowers = window.getAllCatalogItems();
  const uniqueNames = flowers.map(f => f.name).filter(Boolean);
  const uniqueCategories = [...new Set(flowers.map(f => f.category || 'Seasonal Blooms').filter(Boolean))];

  const params = new URLSearchParams(window.location.search);
  const paramCat = params.get('category') || '';
  const paramFlower = params.get('flower') || '';
  const paramOccasion = params.get('occasion') || '';
  const paramQuery = params.get('q') || '';

  let state = {
    search: paramQuery,
    flowerName: paramFlower || (uniqueNames.includes(paramCat) ? paramCat : 'All'),
    category: uniqueCategories.includes(paramCat) ? paramCat : 'All',
    availability: 'All',
    minPrice: 0,
    maxPrice: 30,
    occasion: paramOccasion,
    sort: 'featured'
  };

  // Populate Flower Name dropdown
  if (nameSelect) {
    nameSelect.innerHTML = [
      '<option value="All">All 10 Flowers</option>',
      ...uniqueNames.map(n => `<option value="${n}">${n}</option>`)
    ].join('');
    nameSelect.value = state.flowerName;
    nameSelect.addEventListener('change', e => {
      state.flowerName = e.target.value;
      render();
    });
  }

  // Populate Flower Category dropdown
  if (categorySelect) {
    categorySelect.innerHTML = [
      '<option value="All">All Categories</option>',
      ...uniqueCategories.map(c => `<option value="${c}">${c}</option>`)
    ].join('');
    categorySelect.value = state.category;
    categorySelect.addEventListener('change', e => {
      state.category = e.target.value;
      syncCategoryPills();
      render();
    });
  }

  // Populate Category Pills if present
  function syncCategoryPills() {
    if (!categoryPillsHost) return;
    categoryPillsHost.querySelectorAll('[data-cat-pill]').forEach(btn => {
      btn.classList.toggle('active', btn.getAttribute('data-cat-pill') === state.category);
    });
  }

  if (categoryPillsHost) {
    categoryPillsHost.innerHTML = ['All', ...uniqueCategories]
      .map(cat => `
        <button type="button" class="filter-pill ${state.category === cat ? 'active' : ''}" data-cat-pill="${cat}">
          ${cat === 'All' ? 'All Categories' : cat}
        </button>
      `)
      .join('');
    categoryPillsHost.addEventListener('click', e => {
      const btn = e.target.closest('[data-cat-pill]');
      if (!btn) return;
      state.category = btn.getAttribute('data-cat-pill');
      if (categorySelect) categorySelect.value = state.category;
      syncCategoryPills();
      render();
    });
  }

  // Availability filter
  if (availabilitySelect) {
    availabilitySelect.value = state.availability;
    availabilitySelect.addEventListener('change', e => {
      state.availability = e.target.value;
      render();
    });
  }

  // Search input
  if (searchInput) {
    searchInput.value = state.search;
    searchInput.addEventListener('input', e => {
      state.search = e.target.value.trim();
      render();
    });
  }

  // Min & Max Price inputs + Price Slider
  function updatePriceLabel() {
    if (priceRangeVal) {
      priceRangeVal.textContent = `${window.formatINR(state.minPrice)} – ${window.formatINR(state.maxPrice)}`;
    }
  }

  if (minPriceInput) {
    minPriceInput.value = state.minPrice;
    minPriceInput.addEventListener('input', e => {
      const val = e.target.value === '' ? 0 : Math.max(0, Number(e.target.value));
      state.minPrice = val;
      render();
    });
  }

  if (maxPriceInput) {
    maxPriceInput.value = state.maxPrice;
    maxPriceInput.addEventListener('input', e => {
      const val = e.target.value === '' ? 30 : Math.max(0, Number(e.target.value));
      state.maxPrice = val;
      if (priceRange) priceRange.value = Math.min(30, val);
      updatePriceLabel();
      render();
    });
  }

  if (priceRange) {
    priceRange.min = 5;
    priceRange.max = 30;
    priceRange.step = 5;
    priceRange.value = state.maxPrice;
    updatePriceLabel();
    priceRange.addEventListener('input', e => {
      state.maxPrice = Number(e.target.value);
      if (maxPriceInput) maxPriceInput.value = state.maxPrice;
      updatePriceLabel();
      render();
    });
  }

  if (sortSelect) {
    sortSelect.value = state.sort;
    sortSelect.addEventListener('change', e => {
      state.sort = e.target.value;
      render();
    });
  }

  function resetAllFilters() {
    state = {
      search: '',
      flowerName: 'All',
      category: 'All',
      availability: 'All',
      minPrice: 0,
      maxPrice: 30,
      occasion: '',
      sort: 'featured'
    };
    if (searchInput) searchInput.value = '';
    if (nameSelect) nameSelect.value = 'All';
    if (categorySelect) categorySelect.value = 'All';
    if (availabilitySelect) availabilitySelect.value = 'All';
    if (minPriceInput) minPriceInput.value = 0;
    if (maxPriceInput) maxPriceInput.value = 30;
    if (priceRange) priceRange.value = 30;
    if (sortSelect) sortSelect.value = 'featured';
    updatePriceLabel();
    syncCategoryPills();
    if (window.location.search) {
      window.history.replaceState({}, '', window.location.pathname);
    }
    render();
  }

  if (clearBtn) {
    clearBtn.addEventListener('click', resetAllFilters);
  }

  function render() {
    let items = [...flowers];

    if (state.flowerName && state.flowerName !== 'All') {
      items = items.filter(f => (f.name || '').toLowerCase() === state.flowerName.toLowerCase());
    }

    if (state.category && state.category !== 'All') {
      items = items.filter(f => (f.category || '').toLowerCase() === state.category.toLowerCase());
    }

    if (state.availability && state.availability !== 'All') {
      items = items.filter(f => (f.stockStatus || '').toLowerCase() === state.availability.toLowerCase());
    }

    if (state.occasion) {
      items = items.filter(f =>
        (f.occasions || []).some(o => (o || '').toLowerCase() === state.occasion.toLowerCase())
      );
    }

    if (state.search) {
      const q = state.search.toLowerCase();
      items = items.filter(f =>
        (f.name || '').toLowerCase().includes(q) ||
        (f.hindiName && f.hindiName.toLowerCase().includes(q)) ||
        (f.category || '').toLowerCase().includes(q) ||
        (f.description || '').toLowerCase().includes(q)
      );
    }

    const low = Math.min(state.minPrice, state.maxPrice);
    const high = Math.max(state.minPrice, state.maxPrice);
    items = items.filter(f => f.price >= low && f.price <= high);

    if (state.sort === 'price-asc') {
      items.sort((a, b) => a.price - b.price);
    } else if (state.sort === 'price-desc') {
      items.sort((a, b) => b.price - a.price);
    } else if (state.sort === 'name-asc') {
      items.sort((a, b) => a.name.localeCompare(b.name));
    } else {
      items.sort((a, b) => Number(Boolean(b.isBestSeller)) - Number(Boolean(a.isBestSeller)));
    }

    if (resultsCount) {
      const occNote = state.occasion ? ` for "${state.occasion}"` : '';
      resultsCount.textContent = `Showing ${items.length} of ${flowers.length} flowers${occNote}`;
    }

    if (items.length === 0) {
      grid.innerHTML = `
        <div class="empty-state" style="grid-column: 1 / -1;">
          <div class="empty-state-icon"><i data-lucide="search-x"></i></div>
          <h3>No matching flowers found</h3>
          <p>No flowers match your selected filters. Try adjusting the price range or resetting filters.</p>
          <button type="button" class="btn btn-primary" id="inline-reset-filters-btn">Reset Filters</button>
        </div>
      `;
      const inlineBtn = document.getElementById('inline-reset-filters-btn');
      if (inlineBtn) inlineBtn.addEventListener('click', resetAllFilters);
    } else {
      grid.innerHTML = items.map(window.renderProductCard).join('');
    }
    window.refreshIcons();
  }

  updatePriceLabel();
  render();
  window.addEventListener('flowermart:catalog-updated', () => {
    flowers = window.getAllCatalogItems();
    render();
  });
};

// Keep backwards compatibility alias if called from any script
window.initShopPage = window.initFlowerCatalogFilters;

// Occasion Bouquet / Arrangement Page initializer using the 10 real flowers
window.initBouquetsPage = function () {
  const grid = document.getElementById('bouquets-grid');
  const pillsHost = document.getElementById('occasion-filter-pills');
  const sortSelect = document.getElementById('bouquet-sort-select');
  if (!grid || !pillsHost) return;

  const params = new URLSearchParams(window.location.search);
  let activeOccasion = params.get('occasion') || 'All';

  const occasions = ['All', ...window.FLOWER_MART_DATA.occasions.map(o => o.name)];
  pillsHost.innerHTML = occasions
    .map(occ => `
      <button type="button" class="filter-pill ${activeOccasion === occ ? 'active' : ''}" data-occ-pill="${occ}">
        ${occ}
      </button>
    `)
    .join('');

  pillsHost.addEventListener('click', e => {
    const btn = e.target.closest('[data-occ-pill]');
    if (!btn) return;
    activeOccasion = btn.getAttribute('data-occ-pill');
    pillsHost.querySelectorAll('.filter-pill').forEach(p => p.classList.remove('active'));
    btn.classList.add('active');
    renderItems();
  });

  if (sortSelect) sortSelect.addEventListener('change', renderItems);

  function renderItems() {
    let items = window.getAllCatalogItems();
    if (activeOccasion !== 'All') {
      items = items.filter(f => (f.occasions || []).includes(activeOccasion));
    }

    const sortBy = sortSelect ? sortSelect.value : 'featured';
    if (sortBy === 'price-asc') items.sort((a, b) => a.price - b.price);
    if (sortBy === 'price-desc') items.sort((a, b) => b.price - a.price);

    grid.innerHTML = items.length
      ? items.map(window.renderProductCard).join('')
      : `<div class="empty-state" style="grid-column: 1 / -1;">
           <h3>No flowers listed for "${activeOccasion}"</h3>
           <p>Design a bespoke arrangement for "${activeOccasion}" in our Bouquet Studio.</p>
           <a href="customize.html" class="btn btn-primary">Build Your Bouquet</a>
         </div>`;
    window.refreshIcons();
  }

  renderItems();
};
