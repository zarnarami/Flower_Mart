/* =========================================================
   FLOWER MART - Interactive Custom Bouquet Builder
   Supports all 8 interactive steps + dynamic INR calculation
   ========================================================= */

const BUILDER_DRAFT_KEY = 'flower_mart_bouquet_draft_v1';

window.initBouquetBuilder = function () {
  const root = document.getElementById('bouquet-builder-app');
  if (!root) return;

  const data = window.FLOWER_MART_DATA;
  const builderOpts = data.builderOptions;

  // Exclude 'Mixed Flowers' from individual stem selection if desired, or include all 16 single varieties
  const availableFlowers = data.flowers.filter(f => f.id !== 'flw-mixed');

  const defaultState = {
    selectedFlowers: [
      {
        id: availableFlowers[0].id,
        name: availableFlowers[0].name,
        price: availableFlowers[0].price,
        color: availableFlowers[0].colors[0].name,
        colorHex: availableFlowers[0].colors[0].hex,
        quantity: 6,
        image: availableFlowers[0].image
      },
      {
        id: availableFlowers[1].id,
        name: availableFlowers[1].name,
        price: availableFlowers[1].price,
        color: availableFlowers[1].colors[0].name,
        colorHex: availableFlowers[1].colors[0].hex,
        quantity: 4,
        image: availableFlowers[1].image
      }
    ],
    sizeId: 'medium',
    wrappingId: 'premium-wrapping',
    ribbonId: 'blush-pink',
    greetingCardId: 'Birthday',
    customMessage: ''
  };

  let state = loadState();

  // Check if arriving from "Customize" button on a bouquet preset
  const params = new URLSearchParams(window.location.search);
  const presetId = params.get('preset');
  if (presetId) {
    const preset = window.findCatalogItemById(presetId);
    if (preset) {
      state.customMessage = `Inspired by ${preset.name}`;
    }
  }

  function loadState() {
    try {
      const saved = localStorage.getItem(BUILDER_DRAFT_KEY);
      if (saved) {
        const parsed = JSON.parse(saved);
        if (parsed && Array.isArray(parsed.selectedFlowers)) {
          return { ...defaultState, ...parsed };
        }
      }
    } catch (e) { /* ignore */ }
    return JSON.parse(JSON.stringify(defaultState));
  }

  function saveState() {
    localStorage.setItem(BUILDER_DRAFT_KEY, JSON.stringify(state));
  }

  function getSelectedSize() {
    return builderOpts.sizes.find(s => s.id === state.sizeId) || builderOpts.sizes[1];
  }

  function getSelectedWrapping() {
    return builderOpts.wrappings.find(w => w.id === state.wrappingId) || builderOpts.wrappings[0];
  }

  function getSelectedRibbon() {
    return builderOpts.ribbons.find(r => r.id === state.ribbonId) || builderOpts.ribbons[0];
  }

  function getSelectedCard() {
    return builderOpts.greetingCards.find(c => c.id === state.greetingCardId) || builderOpts.greetingCards[0];
  }

  function calculatePricing() {
    const stemsTotal = state.selectedFlowers.reduce(
      (sum, f) => sum + (Number(f.price) * Number(f.quantity)),
      0
    );
    const totalStems = state.selectedFlowers.reduce((sum, f) => sum + Number(f.quantity), 0);
    const size = getSelectedSize();
    const wrap = getSelectedWrapping();
    const ribbon = getSelectedRibbon();
    const card = getSelectedCard();

    const total = stemsTotal + size.basePrice + wrap.price + ribbon.price + card.price;
    return {
      stemsTotal,
      totalStems,
      sizePrice: size.basePrice,
      wrapPrice: wrap.price,
      ribbonPrice: ribbon.price,
      cardPrice: card.price,
      total
    };
  }

  function renderFlowerPicker() {
    const host = document.getElementById('builder-flower-picker');
    if (!host) return;

    host.innerHTML = availableFlowers
      .map(flw => {
        const isSelected = state.selectedFlowers.some(sf => sf.id === flw.id);
        return `
          <div class="builder-flower-item ${isSelected ? 'selected' : ''}" data-pick-flower="${flw.id}" role="button" tabindex="0">
            <img src="${flw.image}" alt="${flw.name}" />
            <div class="builder-flower-name">${flw.name}</div>
            <div class="builder-flower-price">${window.formatINR(flw.price)} / stem</div>
          </div>
        `;
      })
      .join('');
  }

  function renderSelectedColorsAndQty() {
    const colorHost = document.getElementById('builder-color-controls');
    const qtyHost = document.getElementById('builder-qty-controls');
    if (!colorHost || !qtyHost) return;

    if (state.selectedFlowers.length === 0) {
      const emptyMsg = `<p class="text-muted">Select at least one flower in Step 1 to customize colors and stem quantities.</p>`;
      colorHost.innerHTML = emptyMsg;
      qtyHost.innerHTML = emptyMsg;
      return;
    }

    colorHost.innerHTML = state.selectedFlowers
      .map(sf => {
        const catalogFlower = availableFlowers.find(f => f.id === sf.id);
        const colors = catalogFlower ? catalogFlower.colors : [{ name: sf.color, hex: sf.colorHex }];
        return `
          <div class="selected-stem-row">
            <div>
              <strong>${sf.name}</strong>
              <div class="text-muted" style="font-size:0.8rem;">Selected: ${sf.color}</div>
            </div>
            <div class="product-colors">
              ${colors
                .map(
                  c => `
                  <button type="button"
                    class="ribbon-chip ${sf.color === c.name ? 'selected' : ''}"
                    data-builder-color="${sf.id}"
                    data-color-name="${c.name}"
                    data-color-hex="${c.hex}">
                    <span class="ribbon-dot" style="background:${c.hex};"></span>
                    <span>${c.name}</span>
                  </button>`
                )
                .join('')}
            </div>
          </div>
        `;
      })
      .join('');

    qtyHost.innerHTML = state.selectedFlowers
      .map(sf => `
        <div class="selected-stem-row">
          <div style="display:flex; align-items:center; gap:0.75rem;">
            <img src="${sf.image}" alt="${sf.name}" style="width:44px; height:44px; border-radius:8px; object-fit:cover;" />
            <div>
              <strong>${sf.name}</strong>
              <div class="text-muted" style="font-size:0.78rem;">${sf.color} &bull; ${window.formatINR(sf.price)} each</div>
            </div>
          </div>
          <div style="display:flex; align-items:center; gap:0.85rem;">
            <div class="qty-control">
              <button type="button" class="qty-btn" data-stem-dec="${sf.id}" aria-label="Decrease ${sf.name} stems">&minus;</button>
              <span class="qty-value">${sf.quantity}</span>
              <button type="button" class="qty-btn" data-stem-inc="${sf.id}" aria-label="Increase ${sf.name} stems">+</button>
            </div>
            <strong style="min-width:65px; text-align:right;">${window.formatINR(sf.price * sf.quantity)}</strong>
            <button type="button" class="icon-btn" style="width:32px; height:32px;" data-stem-remove="${sf.id}" aria-label="Remove ${sf.name}">
              <i data-lucide="trash-2"></i>
            </button>
          </div>
        </div>
      `)
      .join('');
  }

  function renderSizes() {
    const host = document.getElementById('builder-size-options');
    if (!host) return;
    host.innerHTML = builderOpts.sizes
      .map(sz => `
        <button type="button" class="option-tile ${state.sizeId === sz.id ? 'selected' : ''}" data-pick-size="${sz.id}">
          <strong>${sz.name} (+${window.formatINR(sz.basePrice)})</strong>
          <span>${sz.stemsHint}</span>
        </button>
      `)
      .join('');
  }

  function renderWrappings() {
    const host = document.getElementById('builder-wrapping-options');
    if (!host) return;
    host.innerHTML = builderOpts.wrappings
      .map(w => `
        <button type="button" class="option-tile ${state.wrappingId === w.id ? 'selected' : ''}" data-pick-wrap="${w.id}">
          <strong>${w.name} (+${window.formatINR(w.price)})</strong>
          <span>${w.desc}</span>
        </button>
      `)
      .join('');
  }

  function renderRibbons() {
    const host = document.getElementById('builder-ribbon-options');
    if (!host) return;
    host.innerHTML = builderOpts.ribbons
      .map(r => `
        <button type="button" class="ribbon-chip ${state.ribbonId === r.id ? 'selected' : ''}" data-pick-ribbon="${r.id}">
          <span class="ribbon-dot" style="background:${r.hex};"></span>
          <span>${r.name} (+${window.formatINR(r.price)})</span>
        </button>
      `)
      .join('');
  }

  function renderGreetingCards() {
    const host = document.getElementById('builder-card-options');
    const msgInput = document.getElementById('builder-card-message');
    if (!host) return;

    host.innerHTML = builderOpts.greetingCards
      .map(c => `
        <button type="button" class="option-tile ${state.greetingCardId === c.id ? 'selected' : ''}" data-pick-card="${c.id}">
          <strong>${c.name}</strong>
          <span>${c.price === 0 ? 'Complimentary' : '+' + window.formatINR(c.price)}</span>
        </button>
      `)
      .join('');

    if (msgInput) {
      msgInput.value = state.customMessage || '';
      msgInput.disabled = state.greetingCardId === 'none';
      msgInput.placeholder =
        state.greetingCardId === 'none'
          ? 'Select a greeting card above to write a personal message'
          : 'Write your heartfelt greeting message (up to 200 characters)...';
    }
  }

  function renderSummary() {
    const host = document.getElementById('builder-summary-content');
    if (!host) return;

    const size = getSelectedSize();
    const wrap = getSelectedWrapping();
    const ribbon = getSelectedRibbon();
    const card = getSelectedCard();
    const pricing = calculatePricing();

    const flowersListHtml = state.selectedFlowers.length
      ? state.selectedFlowers
          .map(
            sf => `
            <div class="summary-line">
              <span>${sf.name} (${sf.color}) &times; ${sf.quantity}</span>
              <strong>${window.formatINR(sf.price * sf.quantity)}</strong>
            </div>`
          )
          .join('')
      : `<p class="text-muted" style="font-size:0.85rem; padding:0.5rem 0;">No flowers selected yet.</p>`;

    const visualChips = state.selectedFlowers
      .map(
        sf => `
        <span class="badge badge-pink" style="border: 1px solid ${sf.colorHex};">
          ${sf.quantity}&times; ${sf.name}
        </span>`
      )
      .join('');

    host.innerHTML = `
      <div class="bouquet-visual-preview">
        <div style="font-size:0.75rem; text-transform:uppercase; letter-spacing:0.12em; color:var(--primary-pink); font-weight:600;">
          Live Bouquet Composition
        </div>
        <div style="font-family:var(--font-heading); font-size:1.15rem; margin-top:0.25rem;">
          ${size.name} Bespoke Bouquet (${pricing.totalStems} Stems)
        </div>
        <div class="preview-flower-chips">
          ${visualChips || '<span class="text-muted" style="font-size:0.82rem;">Pick flowers to preview stems</span>'}
        </div>
        <div style="display:flex; justify-content:center; gap:0.75rem; flex-wrap:wrap; font-size:0.78rem; color:var(--body-text); margin-top:0.4rem;">
          <span>Wrap: <strong>${wrap.name}</strong></span>
          <span>&bull;</span>
          <span style="display:inline-flex; align-items:center; gap:0.3rem;">
            Ribbon: <span class="ribbon-dot" style="width:11px; height:11px; background:${ribbon.hex}; display:inline-block;"></span>
            <strong>${ribbon.name}</strong>
          </span>
        </div>
      </div>

      <div style="margin-bottom:1rem;">
        <h4 style="font-family:var(--font-body); font-size:0.88rem; margin-bottom:0.4rem; color:var(--muted-text); text-transform:uppercase; letter-spacing:0.06em;">
          Selected Flowers
        </h4>
        ${flowersListHtml}
      </div>

      <div>
        <div class="summary-line">
          <span>Bouquet Size (${size.name})</span>
          <strong>${window.formatINR(size.basePrice)}</strong>
        </div>
        <div class="summary-line">
          <span>Wrapping (${wrap.name})</span>
          <strong>${window.formatINR(wrap.price)}</strong>
        </div>
        <div class="summary-line">
          <span>Ribbon (${ribbon.name})</span>
          <strong>${window.formatINR(ribbon.price)}</strong>
        </div>
        <div class="summary-line">
          <span>Greeting Card (${card.name})</span>
          <strong>${card.price === 0 ? '₹0' : window.formatINR(card.price)}</strong>
        </div>
        ${state.customMessage && card.id !== 'none' ? `
          <div style="background:var(--soft-bg); padding:0.65rem 0.85rem; border-radius:8px; margin-top:0.65rem; font-size:0.82rem; font-style:italic; border-left:3px solid var(--primary-pink);">
            "${state.customMessage.replace(/</g, '&lt;')}"
          </div>
        ` : ''}
      </div>

      <div class="summary-total">
        <span>Total Price</span>
        <span class="text-pink">${window.formatINR(pricing.total)}</span>
      </div>
    `;
  }

  function renderAll() {
    renderFlowerPicker();
    renderSelectedColorsAndQty();
    renderSizes();
    renderWrappings();
    renderRibbons();
    renderGreetingCards();
    renderSummary();
    saveState();
    window.refreshIcons();
  }

  // Event Delegation inside Builder
  root.addEventListener('click', e => {
    const pickFlower = e.target.closest('[data-pick-flower]');
    if (pickFlower) {
      const id = pickFlower.getAttribute('data-pick-flower');
      const existingIdx = state.selectedFlowers.findIndex(f => f.id === id);
      if (existingIdx > -1) {
        state.selectedFlowers.splice(existingIdx, 1);
      } else {
        const flw = availableFlowers.find(f => f.id === id);
        if (flw) {
          state.selectedFlowers.push({
            id: flw.id,
            name: flw.name,
            price: flw.price,
            color: flw.colors[0].name,
            colorHex: flw.colors[0].hex,
            quantity: 3,
            image: flw.image
          });
        }
      }
      renderAll();
      return;
    }

    const colorBtn = e.target.closest('[data-builder-color]');
    if (colorBtn) {
      const id = colorBtn.getAttribute('data-builder-color');
      const colorName = colorBtn.getAttribute('data-color-name');
      const colorHex = colorBtn.getAttribute('data-color-hex');
      const target = state.selectedFlowers.find(f => f.id === id);
      if (target) {
        target.color = colorName;
        target.colorHex = colorHex;
        renderAll();
      }
      return;
    }

    const decBtn = e.target.closest('[data-stem-dec]');
    if (decBtn) {
      const id = decBtn.getAttribute('data-stem-dec');
      const target = state.selectedFlowers.find(f => f.id === id);
      if (target) {
        if (target.quantity > 1) {
          target.quantity -= 1;
        } else {
          state.selectedFlowers = state.selectedFlowers.filter(f => f.id !== id);
        }
        renderAll();
      }
      return;
    }

    const incBtn = e.target.closest('[data-stem-inc]');
    if (incBtn) {
      const id = incBtn.getAttribute('data-stem-inc');
      const target = state.selectedFlowers.find(f => f.id === id);
      if (target) {
        target.quantity = Math.min(50, target.quantity + 1);
        renderAll();
      }
      return;
    }

    const removeBtn = e.target.closest('[data-stem-remove]');
    if (removeBtn) {
      const id = removeBtn.getAttribute('data-stem-remove');
      state.selectedFlowers = state.selectedFlowers.filter(f => f.id !== id);
      renderAll();
      return;
    }

    const sizeBtn = e.target.closest('[data-pick-size]');
    if (sizeBtn) {
      state.sizeId = sizeBtn.getAttribute('data-pick-size');
      renderAll();
      return;
    }

    const wrapBtn = e.target.closest('[data-pick-wrap]');
    if (wrapBtn) {
      state.wrappingId = wrapBtn.getAttribute('data-pick-wrap');
      renderAll();
      return;
    }

    const ribbonBtn = e.target.closest('[data-pick-ribbon]');
    if (ribbonBtn) {
      state.ribbonId = ribbonBtn.getAttribute('data-pick-ribbon');
      renderAll();
      return;
    }

    const cardBtn = e.target.closest('[data-pick-card]');
    if (cardBtn) {
      state.greetingCardId = cardBtn.getAttribute('data-pick-card');
      renderAll();
    }
  });

  const msgInput = document.getElementById('builder-card-message');
  if (msgInput) {
    msgInput.addEventListener('input', e => {
      state.customMessage = e.target.value;
      renderSummary();
      saveState();
    });
  }

  // Action Buttons: Preview, Add to Cart, Reset
  const previewBtn = document.getElementById('builder-preview-btn');
  const addCartBtn = document.getElementById('builder-add-cart-btn');
  const resetBtn = document.getElementById('builder-reset-btn');

  if (previewBtn) {
    previewBtn.addEventListener('click', () => {
      if (state.selectedFlowers.length === 0) {
        window.showToast('Please select at least one flower to preview your bouquet.', 'warning');
        return;
      }
      openPreviewModal();
    });
  }

  if (addCartBtn) {
    addCartBtn.addEventListener('click', () => {
      if (state.selectedFlowers.length === 0) {
        window.showToast('Please select at least one flower before adding to cart.', 'warning');
        return;
      }
      const pricing = calculatePricing();
      const size = getSelectedSize();
      const wrap = getSelectedWrapping();
      const ribbon = getSelectedRibbon();
      const card = getSelectedCard();

      const flowersSummary = state.selectedFlowers
        .map(f => `${f.quantity}x ${f.name} (${f.color})`)
        .join(', ');

      window.CartStore.addItem({
        id: 'custom-bouquet-' + Date.now(),
        name: `Custom ${size.name} Bouquet`,
        price: pricing.total,
        image: state.selectedFlowers[0].image,
        unit: `${pricing.totalStems} stems`,
        selectedColor: `${wrap.name} / ${ribbon.name} Ribbon`,
        quantity: 1,
        isCustomBouquet: true,
        customDetails: {
          flowers: flowersSummary,
          size: size.name,
          wrapping: wrap.name,
          ribbon: ribbon.name,
          greetingCard: card.name,
          message: state.customMessage
        }
      });
    });
  }

  if (resetBtn) {
    resetBtn.addEventListener('click', () => {
      state = JSON.parse(JSON.stringify(defaultState));
      localStorage.removeItem(BUILDER_DRAFT_KEY);
      renderAll();
      window.showToast('Bouquet builder reset to default selection.', 'info');
    });
  }

  function openPreviewModal() {
    const existing = document.getElementById('bouquet-preview-modal');
    if (existing) existing.remove();

    const size = getSelectedSize();
    const wrap = getSelectedWrapping();
    const ribbon = getSelectedRibbon();
    const card = getSelectedCard();
    const pricing = calculatePricing();

    const modal = document.createElement('div');
    modal.id = 'bouquet-preview-modal';
    modal.className = 'modal-backdrop';
    modal.innerHTML = `
      <div class="modal-dialog" role="dialog" aria-modal="true" aria-labelledby="preview-modal-title">
        <button type="button" class="modal-close" id="close-preview-modal" aria-label="Close preview">
          <i data-lucide="x"></i>
        </button>
        <span class="section-eyebrow">Custom Bouquet Preview</span>
        <h2 id="preview-modal-title" style="margin-bottom:0.5rem;">Your Bespoke ${size.name} Bouquet</h2>
        <p class="text-muted" style="margin-bottom:1.25rem;">
          Handcrafted with ${pricing.totalStems} fresh stems, ${wrap.name}, and a ${ribbon.name} satin ribbon.
        </p>

        <div style="display:flex; gap:0.65rem; flex-wrap:wrap; margin-bottom:1.25rem;">
          ${state.selectedFlowers
            .map(
              f => `
              <div style="display:flex; align-items:center; gap:0.5rem; background:var(--soft-bg); padding:0.45rem 0.75rem; border-radius:10px; border:1px solid var(--border-color);">
                <img src="${f.image}" alt="${f.name}" style="width:36px; height:36px; border-radius:6px; object-fit:cover;" />
                <div style="font-size:0.8rem;">
                  <strong>${f.quantity}&times; ${f.name}</strong>
                  <div class="text-muted">${f.color}</div>
                </div>
              </div>`
            )
            .join('')}
        </div>

        <div class="card-panel" style="padding:1rem; background:var(--soft-bg); margin-bottom:1.25rem;">
          <div class="summary-line"><span>Bouquet Size</span><strong>${size.name} (${size.stemsHint})</strong></div>
          <div class="summary-line"><span>Wrapping Style</span><strong>${wrap.name}</strong></div>
          <div class="summary-line"><span>Ribbon Color</span><strong>${ribbon.name}</strong></div>
          <div class="summary-line"><span>Greeting Card</span><strong>${card.name}</strong></div>
          ${state.customMessage && card.id !== 'none'
            ? `<div style="margin-top:0.65rem; font-size:0.85rem;"><strong>Card Note:</strong> "${state.customMessage.replace(/</g, '&lt;')}"</div>`
            : ''}
          <div class="summary-total"><span>Total Price</span><span class="text-pink">${window.formatINR(pricing.total)}</span></div>
        </div>

        <div style="display:flex; gap:0.75rem; justify-content:flex-end; flex-wrap:wrap;">
          <button type="button" class="btn btn-secondary" id="modal-continue-edit">Edit Bouquet</button>
          <button type="button" class="btn btn-primary" id="modal-add-cart">Add Bouquet to Cart</button>
        </div>
      </div>
    `;

    document.body.appendChild(modal);
    window.refreshIcons();

    const close = () => modal.remove();
    modal.querySelector('#close-preview-modal').addEventListener('click', close);
    modal.querySelector('#modal-continue-edit').addEventListener('click', close);
    modal.addEventListener('click', e => {
      if (e.target === modal) close();
    });
    modal.querySelector('#modal-add-cart').addEventListener('click', () => {
      if (addCartBtn) addCartBtn.click();
      close();
    });
  }

  renderAll();
};
