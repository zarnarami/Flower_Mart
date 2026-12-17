/* =========================================================
   FLOWER MART - Wishlist Management (Java Backend + localStorage Sync)
   ========================================================= */

const WISHLIST_STORAGE_KEY = 'flower_mart_wishlist_v1';

window.WishlistStore = {
  getIds() {
    try {
      const raw = localStorage.getItem(WISHLIST_STORAGE_KEY);
      return raw ? JSON.parse(raw) : [];
    } catch (e) {
      return [];
    }
  },

  saveIds(ids) {
    localStorage.setItem(WISHLIST_STORAGE_KEY, JSON.stringify(ids));
    this.updateBadge();
    window.dispatchEvent(new CustomEvent('flowermart:wishlist-updated'));
  },

  has(itemId) {
    return this.getIds().includes(itemId);
  },

  async syncFromBackend() {
    if (!window.FlowerMartAPI || !window.FlowerMartAPI.getToken()) return;
    try {
      const data = await window.FlowerMartAPI.request('/api/wishlist');
      const mappedIds = (data.items || []).map(wi => {
        const local = window.findCatalogItemById
          ? (window.findCatalogItemById(wi.flowerId) || window.findCatalogItemById(wi.flowerName))
          : null;
        return local ? local.id : wi.flowerId.toLowerCase();
      });
      this.saveIds(mappedIds);
    } catch (e) {
      // Keep cached ids offline
    }
  },

  async syncLocalIdsToBackend() {
    if (!window.FlowerMartAPI || !window.FlowerMartAPI.getToken()) return;
    for (const id of this.getIds()) {
      const item = window.findCatalogItemById ? window.findCatalogItemById(id) : null;
      const ref = (item && item.backendId) || (item && item.name) || id;
      try {
        await window.FlowerMartAPI.request('/api/wishlist', {
          method: 'POST',
          body: { flowerId: ref }
        });
      } catch (e) { /* ignore */ }
    }
    await this.syncFromBackend();
  },

  toggle(itemId) {
    const ids = this.getIds();
    const exists = ids.includes(itemId);
    const updated = exists ? ids.filter(id => id !== itemId) : [...ids, itemId];
    this.saveIds(updated);

    const item = window.findCatalogItemById ? window.findCatalogItemById(itemId) : null;
    if (window.showToast && item) {
      window.showToast(
        exists ? `${item.name} removed from wishlist.` : `${item.name} saved to wishlist!`,
        exists ? 'info' : 'success'
      );
    }

    document.querySelectorAll(`[data-wishlist-btn="${itemId}"]`).forEach(btn => {
      btn.classList.toggle('active', !exists);
      btn.setAttribute('aria-pressed', String(!exists));
    });

    if (window.FlowerMartAPI && window.FlowerMartAPI.getToken()) {
      const ref = (item && item.backendId) || (item && item.name) || itemId;
      if (exists) {
        window.FlowerMartAPI.request(`/api/wishlist?flowerId=${encodeURIComponent(ref)}`, {
          method: 'DELETE'
        }).catch(() => {});
      } else {
        window.FlowerMartAPI.request('/api/wishlist', {
          method: 'POST',
          body: { flowerId: ref }
        }).catch(() => {});
      }
    }

    return !exists;
  },

  remove(itemId) {
    const item = window.findCatalogItemById ? window.findCatalogItemById(itemId) : null;
    const updated = this.getIds().filter(id => id !== itemId);
    this.saveIds(updated);
    if (window.FlowerMartAPI && window.FlowerMartAPI.getToken()) {
      const ref = (item && item.backendId) || (item && item.name) || itemId;
      window.FlowerMartAPI.request(`/api/wishlist?flowerId=${encodeURIComponent(ref)}`, {
        method: 'DELETE'
      }).catch(() => {});
    }
  },

  getItems() {
    if (!window.findCatalogItemById) return [];
    return this.getIds()
      .map(id => window.findCatalogItemById(id))
      .filter(Boolean);
  },

  updateBadge() {
    const count = this.getIds().length;
    document.querySelectorAll('[data-wishlist-badge]').forEach(el => {
      el.textContent = count;
      el.classList.toggle('hidden', count === 0);
    });
  }
};
