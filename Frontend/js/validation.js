/* =========================================================
   FLOWER MART - Form Validation & Backend Auth / Checkout Integration
   ========================================================= */

window.FormValidator = {
  setError(inputEl, message) {
    if (!inputEl) return;
    inputEl.classList.add('is-invalid');
    const errEl = inputEl.parentElement.querySelector('.form-error');
    if (errEl) errEl.textContent = message;
  },

  clearError(inputEl) {
    if (!inputEl) return;
    inputEl.classList.remove('is-invalid');
    const errEl = inputEl.parentElement.querySelector('.form-error');
    if (errEl) errEl.textContent = '';
  },

  isEmail(val) {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(String(val || '').trim());
  },

  isIndianPhone(val) {
    return /^[6-9]\d{9}$/.test(String(val || '').replace(/[\s\-+]/g, '').replace(/^91/, ''));
  },

  isPincode(val) {
    return /^\d{6}$/.test(String(val || '').trim());
  }
};

window.initCheckoutValidation = function () {
  const form = document.getElementById('checkout-form');
  if (!form) return;

  const summaryHost = document.getElementById('checkout-order-summary');
  const confirmationBox = document.getElementById('checkout-confirmation');
  const checkoutLayout = document.getElementById('checkout-main-layout');
  const savedAddressSelect = document.getElementById('chk-saved-address');
  const couponInput = document.getElementById('chk-coupon-code');
  const applyCouponBtn = document.getElementById('chk-apply-coupon-btn');
  const couponStatusEl = document.getElementById('chk-coupon-status');

  let appliedCoupon = null;
  let savedAddresses = [];
  let razorpayConfigured = false;
  const rzpNoteEl = document.getElementById('rzp-status-note');

  async function checkRazorpayAvailability() {
    if (!window.FlowerMartAPI) return;
    try {
      const res = await window.FlowerMartAPI.request('/api/payments/razorpay/config');
      razorpayConfigured = Boolean(res.configured);
      if (rzpNoteEl) {
        rzpNoteEl.textContent = razorpayConfigured
          ? 'Ready (Live Razorpay signature verification)'
          : 'Requires Razorpay keys in System/config/payment.properties';
      }
    } catch (e) {
      razorpayConfigured = false;
      if (rzpNoteEl) rzpNoteEl.textContent = 'Unavailable right now';
    }
  }

  function renderCheckoutSummary() {
    if (!summaryHost) return;
    const items = window.CartStore.getItems();
    const subtotal = window.CartStore.getSubtotal();
    const discount = appliedCoupon ? Number(appliedCoupon.discountAmount || 0) : 0;
    const delivery = 0; // Backend orders calculate exact subtotal - coupon discount
    const total = Math.max(0, subtotal - discount + delivery);

    if (items.length === 0) {
      summaryHost.innerHTML = `
        <p class="text-muted">Your cart is currently empty.</p>
        <a href="flowers.html" class="btn btn-primary btn-block mt-2">Browse Flowers</a>
      `;
      return;
    }

    summaryHost.innerHTML = `
      <h3 style="margin-bottom:1rem;">Order Summary (${window.CartStore.getTotalCount()} items)</h3>
      <div style="display:flex; flex-direction:column; gap:0.65rem; max-height:280px; overflow-y:auto; margin-bottom:1rem;">
        ${items
          .map(
            item => `
            <div style="display:flex; justify-content:space-between; gap:0.75rem; font-size:0.85rem; border-bottom:1px dashed var(--border-color); padding-bottom:0.55rem;">
              <div>
                <strong>${item.name}</strong> &times; ${item.quantity} (${window.formatINR(item.price)} each)
                ${item.selectedColor ? `<div class="text-muted" style="font-size:0.76rem;">${item.selectedColor}</div>` : ''}
                ${item.customDetails ? `<div class="text-muted" style="font-size:0.74rem;">${item.customDetails.flowers}</div>` : ''}
              </div>
              <strong>${window.formatINR(item.price * item.quantity)}</strong>
            </div>`
          )
          .join('')}
      </div>
      <div class="summary-line"><span>Subtotal</span><strong>${window.formatINR(subtotal)}</strong></div>
      ${appliedCoupon ? `<div class="summary-line"><span>Coupon (${appliedCoupon.code})</span><strong class="text-green">-${window.formatINR(discount)}</strong></div>` : ''}
      <div class="summary-line"><span>Delivery Fee</span><strong class="text-green">FREE</strong></div>
      <div class="summary-total"><span>Payable Total</span><span class="text-pink">${window.formatINR(total)}</span></div>
    `;
  }

  async function loadSavedCustomerData() {
    const token = window.DemoSession.getToken();
    const user = window.DemoSession.getUser();
    if (user) {
      const nameEl = document.getElementById('chk-name');
      const phoneEl = document.getElementById('chk-phone');
      const emailEl = document.getElementById('chk-email');
      if (nameEl && !nameEl.value) nameEl.value = user.name || '';
      if (phoneEl && !phoneEl.value) phoneEl.value = user.phone || '';
      if (emailEl && !emailEl.value) emailEl.value = user.email || '';
    }
    if (!token || !savedAddressSelect) return;

    try {
      const res = await window.FlowerMartAPI.request('/api/addresses');
      savedAddresses = res.addresses || [];
      if (savedAddresses.length > 0) {
        savedAddressSelect.innerHTML = [
          '<option value="">-- Enter a new delivery address below --</option>',
          ...savedAddresses.map(a =>
            `<option value="${a.addressId}" ${a.isDefault ? 'selected' : ''}>${a.addressType}: ${a.streetAddress}, ${a.city} - ${a.pincode}${a.isDefault ? ' (Default)' : ''}</option>`
          )
        ].join('');
        const def = savedAddresses.find(a => a.isDefault) || savedAddresses[0];
        if (def) fillAddressFields(def);
      }
    } catch (e) { /* keep manual form */ }
  }

  function fillAddressFields(addr) {
    if (!addr) return;
    document.getElementById('chk-name').value = addr.fullName || '';
    document.getElementById('chk-phone').value = addr.phone || '';
    document.getElementById('chk-address').value = addr.streetAddress || '';
    document.getElementById('chk-city').value = addr.city || '';
    document.getElementById('chk-pincode').value = addr.pincode || '';
  }

  if (savedAddressSelect) {
    savedAddressSelect.addEventListener('change', e => {
      const selected = savedAddresses.find(a => a.addressId === e.target.value);
      if (selected) fillAddressFields(selected);
    });
  }

  if (applyCouponBtn && couponInput) {
    applyCouponBtn.addEventListener('click', async () => {
      const code = couponInput.value.trim();
      const subtotal = window.CartStore.getSubtotal();
      if (!code) {
        window.showToast('Enter a coupon code such as BLOOM10 or WELCOME50.', 'warning');
        return;
      }
      if (subtotal <= 0) {
        window.showToast('Add flowers to cart before applying a coupon.', 'warning');
        return;
      }
      try {
        const res = await window.FlowerMartAPI.request('/api/coupons/apply', {
          method: 'POST',
          body: { code, subtotal }
        });
        appliedCoupon = res;
        if (couponStatusEl) {
          couponStatusEl.textContent = `Applied ${res.code}: -${res.formattedDiscount} off!`;
          couponStatusEl.style.color = '#2b7a4b';
        }
        renderCheckoutSummary();
        window.showToast(`Coupon ${res.code} applied!`, 'success');
      } catch (err) {
        appliedCoupon = null;
        if (couponStatusEl) {
          couponStatusEl.textContent = err.message;
          couponStatusEl.style.color = '#b9384f';
        }
        renderCheckoutSummary();
        window.showToast(err.message, 'warning');
      }
    });
  }

  renderCheckoutSummary();
  loadSavedCustomerData();
  checkRazorpayAvailability();

  form.addEventListener('submit', async e => {
    e.preventDefault();

    const items = window.CartStore.getItems();
    if (items.length === 0) {
      window.showToast('Add at least one item to your cart before checkout.', 'warning');
      return;
    }

    const token = window.DemoSession.getToken();
    if (!token) {
      window.showToast('Please sign in first to place a verified order.', 'warning');
      setTimeout(() => { window.location.href = 'login.html?redirect=checkout.html'; }, 800);
      return;
    }

    const nameEl = document.getElementById('chk-name');
    const phoneEl = document.getElementById('chk-phone');
    const emailEl = document.getElementById('chk-email');
    const addressEl = document.getElementById('chk-address');
    const cityEl = document.getElementById('chk-city');
    const pinEl = document.getElementById('chk-pincode');
    const dateEl = document.getElementById('chk-date');

    let valid = true;
    [nameEl, phoneEl, emailEl, addressEl, cityEl, pinEl, dateEl].forEach(el => {
      window.FormValidator.clearError(el);
    });

    if (!nameEl.value.trim() || nameEl.value.trim().length < 2) {
      window.FormValidator.setError(nameEl, 'Please enter recipient full name.');
      valid = false;
    }
    if (!window.FormValidator.isIndianPhone(phoneEl.value)) {
      window.FormValidator.setError(phoneEl, 'Enter a valid 10-digit Indian mobile number.');
      valid = false;
    }
    if (!window.FormValidator.isEmail(emailEl.value)) {
      window.FormValidator.setError(emailEl, 'Please enter a valid email address.');
      valid = false;
    }
    if (!addressEl.value.trim() || addressEl.value.trim().length < 5) {
      window.FormValidator.setError(addressEl, 'Enter complete street address.');
      valid = false;
    }
    if (!cityEl.value.trim()) {
      window.FormValidator.setError(cityEl, 'Please enter delivery city.');
      valid = false;
    }
    if (!window.FormValidator.isPincode(pinEl.value)) {
      window.FormValidator.setError(pinEl, 'Enter a valid 6-digit Indian PIN code.');
      valid = false;
    }
    if (!dateEl.value) {
      window.FormValidator.setError(dateEl, 'Select a preferred delivery date.');
      valid = false;
    }

    if (!valid) {
      window.showToast('Please correct the highlighted fields.', 'warning');
      return;
    }

    const paymentMethod = form.querySelector('input[name="payment-method"]:checked')?.value || 'COD';
    if (paymentMethod === 'RAZORPAY' && !razorpayConfigured) {
      window.showToast('Razorpay credentials are not configured on the backend. Select Cash on Delivery (COD) to place your order.', 'warning');
      return;
    }

    try {
      // Sync all cart flowers & custom bouquets cleanly to Java backend before placing order
      await window.FlowerMartAPI.request('/api/cart?clear=true', { method: 'DELETE' }).catch(() => {});
      for (const item of items) {
        if (!item.isCustomBouquet) {
          const ref = item.backendId || item.name;
          await window.FlowerMartAPI.request('/api/cart', {
            method: 'POST',
            body: { flowerId: ref, quantity: Number(item.quantity) || 1 }
          });
        } else if (item.customDetails && item.customDetails.flowers) {
          const stemsSpec = window.CartStore.buildCustomStemsPayload(item);
          if (stemsSpec) {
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
          }
        }
      }

      // Save or reuse delivery address
      let selectedAddrId = savedAddressSelect ? savedAddressSelect.value : '';
      const fullAddrLine = `${addressEl.value.trim()}, ${cityEl.value.trim()} - ${pinEl.value.trim()} (Delivery: ${dateEl.value})`;
      if (!selectedAddrId) {
        try {
          const adrRes = await window.FlowerMartAPI.request('/api/addresses', {
            method: 'POST',
            body: {
              fullName: nameEl.value.trim(),
              phone: phoneEl.value.trim(),
              streetAddress: addressEl.value.trim(),
              city: cityEl.value.trim(),
              state: 'Gujarat',
              pincode: pinEl.value.trim(),
              addressType: 'Home',
              isDefault: savedAddresses.length === 0
            }
          });
          selectedAddrId = adrRes.address.addressId;
        } catch (adrErr) { /* fallback to deliveryAddress text */ }
      }

      const orderRes = await window.FlowerMartAPI.request('/api/orders/place', {
        method: 'POST',
        body: {
          addressId: selectedAddrId,
          deliveryAddress: fullAddrLine,
          couponCode: appliedCoupon ? appliedCoupon.code : '',
          paymentMethod
        }
      });

      const placedOrder = orderRes.order;

      if (paymentMethod === 'RAZORPAY') {
        const rzpOrderRes = await window.FlowerMartAPI.request('/api/payments/razorpay/create-order', {
          method: 'POST',
          body: { orderId: placedOrder.orderId }
        });

        await new Promise((resolve, reject) => {
          const script = document.createElement('script');
          script.src = 'https://checkout.razorpay.com/v1/checkout.js';
          script.onload = resolve;
          script.onerror = () => reject(new Error('Failed to load Razorpay Checkout script.'));
          document.head.appendChild(script);
        });

        await new Promise((resolve, reject) => {
          const rzp = new window.Razorpay({
            key: rzpOrderRes.keyId,
            amount: rzpOrderRes.amountPaise,
            currency: rzpOrderRes.currency,
            name: 'Flower Mart',
            description: 'Order ' + placedOrder.orderId,
            order_id: rzpOrderRes.razorpayOrderId,
            prefill: {
              name: nameEl.value.trim(),
              email: emailEl.value.trim(),
              contact: phoneEl.value.trim()
            },
            handler: async response => {
              try {
                await window.FlowerMartAPI.request('/api/payments/razorpay/verify', {
                  method: 'POST',
                  body: {
                    orderId: placedOrder.orderId,
                    razorpayOrderId: response.razorpay_order_id,
                    razorpayPaymentId: response.razorpay_payment_id,
                    razorpaySignature: response.razorpay_signature
                  }
                });
                placedOrder.paymentStatus = 'PAID';
                resolve();
              } catch (verErr) {
                reject(verErr);
              }
            },
            modal: {
              ondismiss: async () => {
                await window.FlowerMartAPI.request('/api/payments/razorpay/failed', {
                  method: 'POST',
                  body: { orderId: placedOrder.orderId, status: 'CANCELLED', reason: 'Cancelled by customer in Razorpay modal.' }
                }).catch(() => {});
                reject(new Error('Payment window closed before completion.'));
              }
            }
          });
          rzp.on('payment.failed', async resp => {
            await window.FlowerMartAPI.request('/api/payments/razorpay/failed', {
              method: 'POST',
              body: { orderId: placedOrder.orderId, status: 'FAILED', reason: resp.error?.description || 'Gateway payment failed.' }
            }).catch(() => {});
            reject(new Error(resp.error?.description || 'Razorpay payment failed.'));
          });
          rzp.open();
        });
      }

      localStorage.removeItem('flower_mart_cart_v1');
      window.CartStore.updateBadge();

      if (checkoutLayout) checkoutLayout.classList.add('hidden');
      if (confirmationBox) {
        confirmationBox.classList.remove('hidden');
        const idEl = document.getElementById('confirmed-order-id');
        const invEl = document.getElementById('confirmed-invoice-no');
        const payEl = document.getElementById('confirmed-payment-info');
        const pdfBtn = document.getElementById('download-invoice-pdf-btn');
        if (idEl) idEl.textContent = placedOrder.orderId;
        if (invEl) invEl.textContent = placedOrder.invoiceNumber;
        if (payEl) payEl.textContent = `${placedOrder.paymentMethod} (${placedOrder.paymentStatus}) — ${placedOrder.formattedTotal}`;
        if (pdfBtn) {
          pdfBtn.classList.remove('hidden');
          pdfBtn.onclick = () => window.FlowerMartAPI.downloadPdf(
            `/api/invoices/pdf?orderId=${encodeURIComponent(placedOrder.orderId)}`,
            `${placedOrder.invoiceNumber}.pdf`
          ).catch(err => window.showToast(err.message, 'warning'));
        }
      }
      window.showToast(`Order ${placedOrder.orderId} confirmed!`, 'success');
      window.refreshIcons();
    } catch (err) {
      window.showToast(err.message || 'Unable to place order.', 'warning');
    }
  });
};

window.initAuthForms = function () {
  const loginForm = document.getElementById('login-form');
  if (loginForm) {
    loginForm.addEventListener('submit', async e => {
      e.preventDefault();
      const emailEl = document.getElementById('login-email');
      const passEl = document.getElementById('login-password');
      window.FormValidator.clearError(emailEl);
      window.FormValidator.clearError(passEl);

      let ok = true;
      if (!window.FormValidator.isEmail(emailEl.value)) {
        window.FormValidator.setError(emailEl, 'Enter a valid email address.');
        ok = false;
      }
      if (!passEl.value || passEl.value.length < 6) {
        window.FormValidator.setError(passEl, 'Password must be at least 6 characters.');
        ok = false;
      }
      if (!ok) return;

      try {
        const res = await window.FlowerMartAPI.request('/api/users/login', {
          method: 'POST',
          body: {
            email: emailEl.value.trim(),
            password: passEl.value
          }
        });
        window.DemoSession.setSession(res.user, res.token);
        await window.CartStore.syncLocalItemsToBackend();
        await window.WishlistStore.syncLocalIdsToBackend();
        window.showToast('Signed in successfully!', 'success');
        const next = new URLSearchParams(window.location.search).get('redirect') || 'account.html';
        setTimeout(() => { window.location.href = next; }, 550);
      } catch (err) {
        window.FormValidator.setError(passEl, err.message);
        window.showToast(err.message, 'warning');
      }
    });
  }

  const regForm = document.getElementById('register-form');
  if (regForm) {
    regForm.addEventListener('submit', async e => {
      e.preventDefault();
      const nameEl = document.getElementById('reg-name');
      const emailEl = document.getElementById('reg-email');
      const phoneEl = document.getElementById('reg-phone');
      const passEl = document.getElementById('reg-password');
      const confirmEl = document.getElementById('reg-confirm-password');

      [nameEl, emailEl, phoneEl, passEl, confirmEl].forEach(el => window.FormValidator.clearError(el));

      let ok = true;
      if (!nameEl.value.trim() || nameEl.value.trim().length < 2) {
        window.FormValidator.setError(nameEl, 'Please enter your full name.');
        ok = false;
      }
      if (!window.FormValidator.isEmail(emailEl.value)) {
        window.FormValidator.setError(emailEl, 'Please enter a valid email address.');
        ok = false;
      }
      if (!window.FormValidator.isIndianPhone(phoneEl.value)) {
        window.FormValidator.setError(phoneEl, 'Enter a valid 10-digit Indian phone number.');
        ok = false;
      }
      if (!passEl.value || passEl.value.length < 6) {
        window.FormValidator.setError(passEl, 'Password must be at least 6 characters.');
        ok = false;
      }
      if (confirmEl.value !== passEl.value) {
        window.FormValidator.setError(confirmEl, 'Passwords do not match.');
        ok = false;
      }
      if (!ok) return;

      try {
        await window.FlowerMartAPI.request('/api/users/register', {
          method: 'POST',
          body: {
            name: nameEl.value.trim(),
            email: emailEl.value.trim(),
            phone: phoneEl.value.trim(),
            password: passEl.value
          }
        });
        const loginRes = await window.FlowerMartAPI.request('/api/users/login', {
          method: 'POST',
          body: {
            email: emailEl.value.trim(),
            password: passEl.value
          }
        });
        window.DemoSession.setSession(loginRes.user, loginRes.token);
        await window.CartStore.syncLocalItemsToBackend();
        await window.WishlistStore.syncLocalIdsToBackend();
        window.showToast('Account registered & signed in!', 'success');
        setTimeout(() => { window.location.href = 'account.html'; }, 600);
      } catch (err) {
        window.FormValidator.setError(emailEl, err.message);
        window.showToast(err.message, 'warning');
      }
    });
  }
};
