/* =========================================================
   FLOWER MART - Shopping Cart Management (Java Backend + localStorage Sync)
   ========================================================= */

const CART_STORAGE_KEY = 'flower_mart_cart_v1';

window.CartStore = {
  getItems() {
    try {
      const raw = localStorage.getItem(CART_STORAGE_KEY);
      return raw ? JSON.parse(raw) : [];
    } catch (e) {
      return [];
    }
  },

  saveItems(items) {
    localStorage.setItem(CART_STORAGE_KEY, JSON.stringify(items));
    this.updateBadge();
    window.dispatchEvent(new CustomEvent('flowermart:cart-updated'));
  },

  resolveBackendFlowerRef(item) {
    if (!item || item.isCustomBouquet) return null;
    if (item.backendId) return item.backendId;
    const catItem = window.findCatalogItemById ? window.findCatalogItemById(item.id || item.name) : null;
    if (catItem && catItem.backendId) return catItem.backendId;
    return item.name || item.id;
  },

  async syncFromBackend() {
    if (!window.FlowerMartAPI || !window.FlowerMartAPI.getToken()) return;
    try {
      const data = await window.FlowerMartAPI.request('/api/cart');
      const localUnsyncedCustom = this.getItems().filter(i => i.isCustomBouquet && !i.bouquetId && !i.pendingSync);
      const backendItems = (data.items || []).map(bi => {
        const localMeta = window.findCatalogItemById
          ? (window.findCatalogItemById(bi.flowerId) || window.findCatalogItemById(bi.flowerName))
          : null;
        return {
          cartItemId: 'api-' + bi.flowerId,
          id: localMeta ? localMeta.id : bi.flowerId.toLowerCase(),
          backendId: bi.flowerId,
          name: bi.flowerName,
          price: Number(bi.unitPrice),
          image: bi.imagePath || (localMeta ? localMeta.image : 'assets/flowers/red-rose.jpg'),
          unit: 'per flower',
          selectedColor: localMeta && localMeta.colors && localMeta.colors[0] ? localMeta.colors[0].name : '',
          quantity: Number(bi.quantity),
          isCustomBouquet: false
        };
      });
      const backendBouquets = (data.customBouquets || []).map(bq => {
        const firstStem = bq.stems && bq.stems[0];
        const localFirst = firstStem && window.findCatalogItemById ? window.findCatalogItemById(firstStem.flowerName) : null;
        return {
          cartItemId: 'api-' + bq.bouquetId,
          bouquetId: bq.bouquetId,
          id: 'custom-' + bq.bouquetId.toLowerCase(),
          name: bq.title,
          price: Number(bq.unitPrice),
          image: localFirst ? localFirst.image : 'assets/flowers/red-rose.jpg',
          unit: `${(bq.stems || []).reduce((s, x) => s + x.quantity, 0)} stems`,
          selectedColor: `${bq.wrappingName} / ${bq.ribbonName} Ribbon`,
          quantity: Number(bq.quantity) || 1,
          isCustomBouquet: true,
          customDetails: {
            flowers: bq.stemsSummary,
            size: bq.sizeName,
            wrapping: bq.wrappingName,
            ribbon: bq.ribbonName,
            greetingCard: bq.greetingCardName,
            message: bq.customMessage || '',
            addonCharges: Number(bq.addonCharges)
          }
        };
      });
      this.saveItems([...backendItems, ...backendBouquets, ...localUnsyncedCustom]);
    } catch (e) {
      // Keep cached items if backend unreachable
    }
  },

  buildCustomStemsPayload(item) {
    if (!item || !item.customDetails || !item.customDetails.flowers) return '';
    return item.customDetails.flowers.split(',').map(part => {
      const m = part.trim().match(/^(\d+)x\s+([^(]+?)(?:\s*\(([^)]+)\))?$/i);
      if (!m) return '';
      return `${m[2].trim()}:${m[1].trim()}:${(m[3] || '').trim()}`;
    }).filter(Boolean).join(';');
  },

  async syncLocalItemsToBackend() {
    if (!window.FlowerMartAPI || !window.FlowerMartAPI.getToken()) return;
    const all = this.getItems();
    for (const item of all) {
      if (!item.isCustomBouquet) {
        const ref = this.resolveBackendFlowerRef(item);
        if (ref) {
          try {
            await window.FlowerMartAPI.request('/api/cart', {
              method: 'POST',
              body: { flowerId: ref, quantity: Number(item.quantity) || 1 }
            });
          } catch (e) { /* ignore stock mismatch */ }
        }
      } else if (!item.bouquetId) {
        const stemsSpec = this.buildCustomStemsPayload(item);
        if (stemsSpec) {
          try {
            await window.FlowerMartAPI.request('/api/bouquets/custom', {
              method: 'POST',
              body: {
                stems: stemsSpec,
                size: item.customDetails.size || 'Medium',
                wrapping: item.customDetails.wrapping || 'Premium Wrapping',
                ribbon: item.customDetails.ribbon || 'Blush Pink',
                greetingCard: item.customDetails.greetingCard || 'None',
                message: item.customDetails.message || '',
                quantity: Number(item.quantity) || 1
              }
            });
          } catch (e) { /* ignore */ }
        }
      }
    }
    await this.syncFromBackend();
  },

  addItem(item) {
    const items = this.getItems();
    const existingIndex = items.findIndex(
      i => i.id === item.id && i.selectedColor === item.selectedColor && !i.isCustomBouquet
    );

    const catItem = window.findCatalogItemById ? window.findCatalogItemById(item.id) : null;
    const backendId = item.backendId || (catItem && catItem.backendId) || null;

    const tempId = item.cartItemId || ('ci-' + Date.now() + '-' + Math.random().toString(36).slice(2, 6));
    const hasBackendSession = Boolean(window.FlowerMartAPI && window.FlowerMartAPI.getToken());

    if (existingIndex > -1 && !item.isCustomBouquet) {
      items[existingIndex].quantity += Number(item.quantity) || 1;
      if (backendId) items[existingIndex].backendId = backendId;
    } else {
      items.push({
        cartItemId: tempId,
        id: item.id,
        backendId,
        name: item.name,
        price: Number(item.price),
        image: item.image,
        unit: item.unit || 'item',
        selectedColor: item.selectedColor || '',
        quantity: Number(item.quantity) || 1,
        isCustomBouquet: Boolean(item.isCustomBouquet),
        pendingSync: Boolean(item.isCustomBouquet && hasBackendSession),
        customDetails: item.customDetails || null
      });
    }

    this.saveItems(items);
    if (window.showToast) {
      window.showToast(`${item.name} added to your cart!`, 'success');
    }

    if (window.FlowerMartAPI && window.FlowerMartAPI.getToken()) {
      if (!item.isCustomBouquet) {
        const ref = backendId || item.name;
        window.FlowerMartAPI.request('/api/cart', {
          method: 'POST',
          body: { flowerId: ref, quantity: Number(item.quantity) || 1 }
        })
          .then(() => this.syncFromBackend())
          .catch(err => {
            if (window.showToast) window.showToast(err.message, 'warning');
            this.syncFromBackend();
          });
      } else {
        const stemsSpec = this.buildCustomStemsPayload(item);
        if (stemsSpec) {
          window.FlowerMartAPI.request('/api/bouquets/custom', {
            method: 'POST',
            body: {
              stems: stemsSpec,
              size: item.customDetails.size || 'Medium',
              wrapping: item.customDetails.wrapping || 'Premium Wrapping',
              ribbon: item.customDetails.ribbon || 'Blush Pink',
              greetingCard: item.customDetails.greetingCard || 'None',
              message: item.customDetails.message || '',
              quantity: Number(item.quantity) || 1
            }
          })
            .then(() => this.syncFromBackend())
            .catch(err => {
              if (window.showToast) window.showToast(err.message, 'warning');
              this.syncFromBackend();
            });
        }
      }
    }
  },

  updateQuantity(cartItemId, newQty) {
    let items = this.getItems();
    const target = items.find(i => i.cartItemId === cartItemId);
    if (newQty <= 0) {
      items = items.filter(i => i.cartItemId !== cartItemId);
    } else {
      items = items.map(i =>
        i.cartItemId === cartItemId ? { ...i, quantity: Math.min(99, Number(newQty)) } : i
      );
    }
    this.saveItems(items);

    if (target && window.FlowerMartAPI && window.FlowerMartAPI.getToken() && !target.isCustomBouquet) {
      const ref = this.resolveBackendFlowerRef(target);
      window.FlowerMartAPI.request('/api/cart', {
        method: 'PUT',
        body: { flowerId: ref, quantity: Math.max(0, Number(newQty)) }
      })
        .then(() => this.syncFromBackend())
        .catch(err => {
          if (window.showToast) window.showToast(err.message, 'warning');
          this.syncFromBackend();
        });
    }
  },

  removeItem(cartItemId) {
    const target = this.getItems().find(i => i.cartItemId === cartItemId);
    const items = this.getItems().filter(i => i.cartItemId !== cartItemId);
    this.saveItems(items);
    if (window.showToast) {
      window.showToast('Item removed from cart.', 'info');
    }

    if (target && window.FlowerMartAPI && window.FlowerMartAPI.getToken()) {
      if (!target.isCustomBouquet) {
        const ref = this.resolveBackendFlowerRef(target);
        window.FlowerMartAPI.request(`/api/cart?flowerId=${encodeURIComponent(ref)}`, {
          method: 'DELETE'
        }).catch(() => {});
      } else if (target.bouquetId) {
        window.FlowerMartAPI.request(`/api/bouquets/custom?bouquetId=${encodeURIComponent(target.bouquetId)}`, {
          method: 'DELETE'
        }).catch(() => {});
      }
    }
  },

  clearCart() {
    localStorage.removeItem(CART_STORAGE_KEY);
    this.updateBadge();
    window.dispatchEvent(new CustomEvent('flowermart:cart-updated'));
    if (window.FlowerMartAPI && window.FlowerMartAPI.getToken()) {
      window.FlowerMartAPI.request('/api/cart?clear=true', { method: 'DELETE' }).catch(() => {});
    }
  },

  getTotalCount() {
    return this.getItems().reduce((sum, item) => sum + (Number(item.quantity) || 1), 0);
  },

  getSubtotal() {
    return this.getItems().reduce(
      (sum, item) => sum + (Number(item.price) * (Number(item.quantity) || 1)),
      0
    );
  },

  getDeliveryFee(subtotal) {
    return 0;
  },

  updateBadge() {
    const count = this.getTotalCount();
    document.querySelectorAll('[data-cart-badge]').forEach(el => {
      el.textContent = count;
      el.classList.toggle('hidden', count === 0);
    });
  }
};
