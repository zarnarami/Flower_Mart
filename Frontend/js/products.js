/* =========================================================
   FLOWER MART - 10 Real Flower Varieties & Individual INR Pricing
   Structured cleanly for future Java Spring Boot REST API integration
   ========================================================= */

window.FLOWER_MART_DATA = {
  // Strictly the 10 unique flower varieties with individual per-flower prices in INR
  flowers: [
    {
      id: 'flw-red-rose',
      sku: 'FM-FLW-001',
      name: 'Red Rose',
      hindiName: 'Lal Gulab',
      category: 'Roses',
      type: 'flower',
      price: 25,
      oldPrice: 35,
      unit: 'per flower',
      description: 'Velvety crimson red rose with fresh morning dewdrops and sturdy stem, hand-harvested at dawn.',
      colors: [
        { name: 'Crimson Red', hex: '#C81D3B' }
      ],
      stockStatus: 'In Stock',
      stockCount: 150,
      rating: 4.9,
      reviewsCount: 248,
      isBestSeller: true,
      isTrending: true,
      occasions: ['Valentine\'s Day', 'Anniversary', 'Wedding', 'Birthday'],
      image: 'assets/flowers/red-rose.jpg',
      careTips: 'Trim stem diagonally by 2 cm and place in cool fresh water away from direct noon sunlight.'
    },
    {
      id: 'flw-lotus',
      sku: 'FM-FLW-002',
      name: 'Lotus',
      hindiName: 'Kamal',
      category: 'Sacred & Traditional',
      type: 'flower',
      price: 20,
      oldPrice: 28,
      unit: 'per flower',
      description: 'Sacred pink Indian lotus bloom with delicate veined petals, prized for poojas, serene decor, and gifting.',
      colors: [
        { name: 'Sacred Pink', hex: '#E36B94' }
      ],
      stockStatus: 'In Stock',
      stockCount: 90,
      rating: 4.9,
      reviewsCount: 185,
      isBestSeller: true,
      isTrending: true,
      occasions: ['Festival', 'Wedding', 'Thank You'],
      image: 'assets/flowers/lotus.jpg',
      careTips: 'Keep stem submerged in deep cool water; gently open outer petals by hand.'
    },
    {
      id: 'flw-marigold',
      sku: 'FM-FLW-003',
      name: 'Marigold',
      hindiName: 'Genda Phool',
      category: 'Sacred & Traditional',
      type: 'flower',
      price: 5,
      oldPrice: 8,
      unit: 'per flower',
      description: 'Vibrant saffron-orange Indian marigold blossom essential for Diwali, weddings, and auspicious welcomes.',
      colors: [
        { name: 'Saffron Orange', hex: '#F27D16' },
        { name: 'Haldi Yellow', hex: '#F5B71A' }
      ],
      stockStatus: 'In Stock',
      stockCount: 400,
      rating: 4.8,
      reviewsCount: 310,
      isBestSeller: true,
      isTrending: false,
      occasions: ['Festival', 'Wedding', 'Congratulations'],
      image: 'assets/flowers/marigold.jpg',
      careTips: 'Sprinkle lightly with cool water and store in a shaded ventilated spot.'
    },
    {
      id: 'flw-yellow-rose',
      sku: 'FM-FLW-004',
      name: 'Yellow Rose',
      hindiName: 'Peela Gulab',
      category: 'Roses',
      type: 'flower',
      price: 25,
      oldPrice: 35,
      unit: 'per flower',
      description: 'Radiant butter-yellow rose bursting with cheerful warmth, crafted to celebrate friendship and sunny milestones.',
      colors: [
        { name: 'Sunny Yellow', hex: '#F6C945' }
      ],
      stockStatus: 'In Stock',
      stockCount: 120,
      rating: 4.8,
      reviewsCount: 139,
      isBestSeller: false,
      isTrending: true,
      occasions: ['Friendship', 'Congratulations', 'Get Well Soon', 'Birthday'],
      image: 'assets/flowers/yellow-rose.jpg',
      careTips: 'Remove submerged leaves to keep vase water crystal clear.'
    },
    {
      id: 'flw-gerbera',
      sku: 'FM-FLW-005',
      name: 'Gerbera',
      hindiName: 'Gerbera Daisy',
      category: 'Garden Daisies & Sunflowers',
      type: 'flower',
      price: 15,
      oldPrice: 22,
      unit: 'per flower',
      description: 'Cheerful coral-orange gerbera daisy bloom bringing natural brightness and lively color to any arrangement.',
      colors: [
        { name: 'Coral Orange', hex: '#F07F52' },
        { name: 'Blush Pink', hex: '#F06A8E' }
      ],
      stockStatus: 'In Stock',
      stockCount: 140,
      rating: 4.7,
      reviewsCount: 141,
      isBestSeller: true,
      isTrending: false,
      occasions: ['Birthday', 'Friendship', 'Get Well Soon'],
      image: 'assets/flowers/gerbera.jpg',
      careTips: 'Use 5 cm of water only so soft stems remain crisp and upright.'
    },
    {
      id: 'flw-mogra',
      sku: 'FM-FLW-006',
      name: 'Mogra',
      hindiName: 'Arabian Jasmine',
      category: 'Sacred & Traditional',
      type: 'flower',
      price: 5,
      oldPrice: 8,
      unit: 'per flower',
      description: 'Fresh white Mogra (Arabian Jasmine) blossoms celebrated for their rich, sweet aroma in poojas, gajras, and weddings.',
      colors: [
        { name: 'Pure White', hex: '#FAF8F5' }
      ],
      stockStatus: 'In Stock',
      stockCount: 280,
      rating: 4.9,
      reviewsCount: 176,
      isBestSeller: true,
      isTrending: true,
      occasions: ['Festival', 'Wedding', 'Mother’s Day', 'Thank You'],
      image: 'assets/flowers/mogra.jpg',
      careTips: 'Keep Mogra blooms in a cool shaded tray lightly misted with fresh water.'
    },
    {
      id: 'flw-hibiscus',
      sku: 'FM-FLW-007',
      name: 'Hibiscus',
      hindiName: 'Gudhal',
      category: 'Sacred & Traditional',
      type: 'flower',
      price: 10,
      oldPrice: 15,
      unit: 'per flower',
      description: 'Fresh scarlet red Indian hibiscus bloom gathered at sunrise for traditional rituals, offerings, and tropical styling.',
      colors: [
        { name: 'Scarlet Red', hex: '#D92B3A' }
      ],
      stockStatus: 'In Stock',
      stockCount: 110,
      rating: 4.8,
      reviewsCount: 94,
      isBestSeller: false,
      isTrending: false,
      occasions: ['Festival', 'Thank You'],
      image: 'assets/flowers/hibiscus.jpg',
      careTips: 'Best enjoyed fresh on the day of delivery; float blooms in a decorative urli bowl.'
    },
    {
      id: 'flw-jasmine',
      sku: 'FM-FLW-008',
      name: 'Jasmine',
      hindiName: 'Chameli',
      category: 'Sacred & Traditional',
      type: 'flower',
      price: 5,
      oldPrice: 8,
      unit: 'per flower',
      description: 'Fragrant pearl-white jasmine buds picked fresh every morning for serene poojas and celebrations.',
      colors: [
        { name: 'Pearl White', hex: '#FCFAF5' }
      ],
      stockStatus: 'In Stock',
      stockCount: 350,
      rating: 4.9,
      reviewsCount: 204,
      isBestSeller: true,
      isTrending: false,
      occasions: ['Festival', 'Wedding', 'Mother’s Day'],
      image: 'assets/flowers/jasmine.jpg',
      careTips: 'Wrap gently in a damp muslin cloth and keep cool to preserve fragrance.'
    },
    {
      id: 'flw-sunflower',
      sku: 'FM-FLW-009',
      name: 'Sunflower',
      hindiName: 'Surajmukhi',
      category: 'Garden Daisies & Sunflowers',
      type: 'flower',
      price: 30,
      oldPrice: 40,
      unit: 'per flower',
      description: 'Bold golden-rayed sunflower bloom that radiates warmth and instantly lifts the spirit of any room.',
      colors: [
        { name: 'Golden Yellow', hex: '#F3B718' }
      ],
      stockStatus: 'In Stock',
      stockCount: 85,
      rating: 4.8,
      reviewsCount: 152,
      isBestSeller: true,
      isTrending: false,
      occasions: ['Friendship', 'Birthday', 'Get Well Soon', 'Congratulations'],
      image: 'assets/flowers/sunflower.jpg',
      careTips: 'Sunflowers love plenty of clean water; top up the vase daily.'
    },
    {
      id: 'flw-kaner',
      sku: 'FM-FLW-010',
      name: 'Kaner',
      hindiName: 'Oleander',
      category: 'Ornamental Blooms',
      type: 'flower',
      price: 10,
      oldPrice: 15,
      unit: 'per flower',
      description: 'Fresh pink Kaner (Oleander) blossom with delicate five-petaled beauty, traditionally cherished for temple offerings and festive garlands.',
      colors: [
        { name: 'Blush Pink', hex: '#F28BB2' },
        { name: 'Ivory White', hex: '#FAF8F5' }
      ],
      stockStatus: 'Low Stock',
      stockCount: 24,
      rating: 4.9,
      reviewsCount: 143,
      isBestSeller: true,
      isTrending: false,
      occasions: ['Festival', 'Wedding', 'Thank You', 'Congratulations'],
      image: 'assets/flowers/kaner.jpg',
      careTips: 'Place freshly trimmed stems in clean water; ideal for outdoor altars and festive decor.'
    }
  ],

  // Keep occasion definitions for occasion browsing & filters
  occasions: [
    { name: 'Birthday', icon: 'cake', desc: 'Vibrant blooms to make their birthday unforgettable.' },
    { name: 'Anniversary', icon: 'heart', desc: 'Timeless roses, lotus, and mogra to celebrate your journey.' },
    { name: 'Wedding', icon: 'sparkles', desc: 'Auspicious roses, mogra, kaner, and marigold accents.' },
    { name: 'Valentine\'s Day', icon: 'flame', desc: 'Velvety red roses and pink kaner crafted for romance.' },
    { name: 'Friendship', icon: 'sun', desc: 'Sunny sunflowers, gerberas, and yellow roses for dear friends.' },
    { name: 'Congratulations', icon: 'award', desc: 'Celebrate new beginnings, milestones, and success.' },
    { name: 'Get Well Soon', icon: 'heart-handshake', desc: 'Gentle, uplifting blooms sending warmth and care.' },
    { name: 'Mother’s Day', icon: 'flower-2', desc: 'Fragrant mogra and jasmine made just for Mom.' },
    { name: 'Festival', icon: 'lamp', desc: 'Marigold, Lotus, Kaner, Hibiscus, and Mogra for Diwali & Pooja.' },
    { name: 'Thank You', icon: 'smile', desc: 'Thoughtful flowers to express sincere gratitude.' },
    { name: 'Luxury Bouquets', icon: 'crown', desc: 'Signature Lotus, Sunflower, and Rose arrangements.' },
    { name: 'Premium Rose Bouquets', icon: 'gem', desc: 'Signature long-stemmed Red & Yellow Roses.' }
  ],

  // Custom Bouquet Builder Configuration (per-flower individual pricing + customization add-ons)
  builderOptions: {
    sizes: [
      { id: 'small', name: 'Small', stemsHint: 'Ideal for 5–10 flowers', basePrice: 40, desc: 'Petite hand-tied wrap' },
      { id: 'medium', name: 'Medium', stemsHint: 'Ideal for 11–18 flowers', basePrice: 80, desc: 'Classic generous arrangement' },
      { id: 'large', name: 'Large', stemsHint: 'Ideal for 19–30 flowers', basePrice: 140, desc: 'Lush celebration statement' },
      { id: 'premium', name: 'Premium', stemsHint: 'Ideal for 30+ flowers', basePrice: 220, desc: 'Grand presentation + baby\'s breath' }
    ],
    wrappings: [
      { id: 'classic-paper', name: 'Classic Paper', price: 30, desc: 'Crisp matte ivory & blush wrap' },
      { id: 'premium-wrapping', name: 'Premium Wrapping', price: 75, desc: 'Double-layered Korean silk-finish wrap' },
      { id: 'kraft-paper', name: 'Kraft Paper', price: 25, desc: 'Earthy artisanal brown kraft paper' },
      { id: 'transparent-wrap', name: 'Transparent Wrap', price: 40, desc: 'Clear botanical sleeve with gold border' },
      { id: 'designer-wrap', name: 'Designer Wrap', price: 110, desc: 'Textured floral couture linen & gold foil' }
    ],
    ribbons: [
      { id: 'blush-pink', name: 'Blush Pink', hex: '#F497B6', price: 15 },
      { id: 'crimson-red', name: 'Crimson Red', hex: '#C81D3B', price: 15 },
      { id: 'champagne-gold', name: 'Champagne Gold', hex: '#D4AF37', price: 25 },
      { id: 'ivory-white', name: 'Ivory White', hex: '#F8F5EE', price: 15 },
      { id: 'sage-green', name: 'Sage Green', hex: '#8FAF8B', price: 20 },
      { id: 'royal-plum', name: 'Royal Plum', hex: '#7A3B69', price: 20 }
    ],
    greetingCards: [
      { id: 'none', name: 'No Greeting Card', price: 0 },
      { id: 'Birthday', name: 'Birthday Card', price: 25 },
      { id: 'Anniversary', name: 'Anniversary Card', price: 25 },
      { id: 'Wedding', name: 'Wedding Card', price: 30 },
      { id: 'Congratulations', name: 'Congratulations Card', price: 25 },
      { id: 'Thank You', name: 'Thank You Card', price: 25 },
      { id: 'Custom Message', name: 'Custom Message Card', price: 35 }
    ]
  },

  reviews: [
    {
      name: 'Ananya Patel',
      city: 'Ahmedabad',
      initials: 'AP',
      rating: 5,
      quote: 'Ordering fresh Red Roses at ₹25 and Lotuses at ₹20 per flower makes budgeting effortless! Every stem arrived crisp and fragrant in Vastral.'
    },
    {
      name: 'Rohan Desai',
      city: 'Ahmedabad',
      initials: 'RD',
      rating: 5,
      quote: 'Being able to pick fresh Marigold, Hibiscus, Mogra, and Kaner individually for our morning pooja alongside Red Roses is wonderful.'
    },
    {
      name: 'Meera Shah',
      city: 'Gandhinagar',
      initials: 'MS',
      rating: 5,
      quote: 'The pastel aesthetic is so calming, filters work smoothly, and the handwritten greeting card looked genuinely personal.'
    }
  ]
};

// Dynamically resolve catalog items (with live backend sync support)
window.getAllCatalogItems = function () {
  return [...window.FLOWER_MART_DATA.flowers];
};

window.findCatalogItemById = function (id) {
  if (!id) return null;
  const key = String(id).toLowerCase();
  return window.getAllCatalogItems().find(item =>
    item.id.toLowerCase() === key ||
    (item.backendId && item.backendId.toLowerCase() === key) ||
    item.name.toLowerCase() === key
  ) || null;
};

window.formatINR = function (amount) {
  return '₹' + Number(amount || 0).toLocaleString('en-IN');
};

/* =========================================================
   Core Java Backend HTTP + JSON API Client
   ========================================================= */
function resolveFlowerMartApiBaseUrl() {
  if (window.FLOWER_MART_API_URL) return String(window.FLOWER_MART_API_URL).replace(/\/+$/, '');
  const metaTag = document.querySelector('meta[name="flowermart-api-url"]');
  if (metaTag && metaTag.content) return metaTag.content.trim().replace(/\/+$/, '');
  const storedUrl = localStorage.getItem('flower_mart_api_url');
  if (storedUrl && storedUrl.trim()) return storedUrl.trim().replace(/\/+$/, '');
  if (window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1') {
    return 'http://localhost:8081';
  }
  return window.location.origin;
}

window.FlowerMartAPI = {
  BASE_URL: resolveFlowerMartApiBaseUrl(),
  USER_KEY: 'flower_mart_demo_user_v1',
  TOKEN_KEY: 'flower_mart_user_token_v1',
  ADMIN_TOKEN_KEY: 'flower_mart_admin_token_v1',

  getToken() {
    return localStorage.getItem(this.TOKEN_KEY) || '';
  },

  getAdminToken() {
    return localStorage.getItem(this.ADMIN_TOKEN_KEY) || '';
  },

  setAdminToken(token) {
    if (token) localStorage.setItem(this.ADMIN_TOKEN_KEY, token);
    else localStorage.removeItem(this.ADMIN_TOKEN_KEY);
  },

  async request(path, options = {}) {
    const token = options.useAdmin ? this.getAdminToken() : this.getToken();
    const headers = Object.assign({ 'Content-Type': 'application/json' }, options.headers || {});
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }
    const fetchOpts = {
      method: options.method || 'GET',
      headers
    };
    if (options.body !== undefined) {
      fetchOpts.body = typeof options.body === 'string' ? options.body : JSON.stringify(options.body);
    }

    const res = await fetch(this.BASE_URL + path, fetchOpts);
    const contentType = res.headers.get('Content-Type') || '';
    if (contentType.includes('application/pdf')) {
      if (!res.ok) throw new Error('Unable to download invoice PDF.');
      return res.blob();
    }
    const data = await res.json().catch(() => ({}));
    if (!res.ok || data.success === false) {
      const err = new Error(data.message || `Request failed (${res.status})`);
      err.status = res.status;
      throw err;
    }
    return data;
  },

  async downloadPdf(path, filename) {
    const token = this.getToken() || this.getAdminToken();
    const res = await fetch(this.BASE_URL + path, {
      headers: token ? { 'Authorization': `Bearer ${token}` } : {}
    });
    if (!res.ok) {
      throw new Error('Could not generate PDF invoice.');
    }
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename || 'flower-mart-invoice.pdf';
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }
};

window.syncCatalogFromBackend = async function () {
  try {
    const data = await window.FlowerMartAPI.request('/api/flowers');
    if (!data || !Array.isArray(data.flowers)) return;

    const existingList = window.FLOWER_MART_DATA.flowers;
    const synced = [];

    data.flowers.forEach(bf => {
      const match = existingList.find(f =>
        (f.backendId && f.backendId === bf.flowerId) ||
        f.name.toLowerCase() === String(bf.name).toLowerCase()
      );
      if (match) {
        match.backendId = bf.flowerId;
        match.price = Number(bf.price);
        match.stockCount = Number(bf.stockQuantity);
        match.stockStatus = bf.stockStatus || (bf.stockQuantity > 0 ? 'In Stock' : 'Out of Stock');
        match.description = bf.description || match.description;
        if (bf.categoryName) match.category = bf.categoryName;
        synced.push(match);
      } else {
        synced.push({
          id: bf.flowerId.toLowerCase(),
          backendId: bf.flowerId,
          sku: bf.flowerId,
          name: bf.name,
          hindiName: '',
          category: bf.categoryName || 'Seasonal Blooms',
          type: 'flower',
          price: Number(bf.price),
          oldPrice: null,
          unit: 'per flower',
          description: bf.description || 'Fresh farm-cut bloom.',
          colors: [{ name: 'Natural Bloom', hex: '#E85D75' }],
          stockStatus: bf.stockStatus || (bf.stockQuantity > 0 ? 'In Stock' : 'Out of Stock'),
          stockCount: Number(bf.stockQuantity),
          rating: 4.9,
          reviewsCount: 1,
          isBestSeller: false,
          isTrending: true,
          occasions: ['Birthday', 'Thank You', 'Congratulations'],
          image: bf.imagePath || 'assets/flowers/red-rose.jpg',
          careTips: 'Trim stem diagonally and place in clean cool water.'
        });
      }
    });

    if (synced.length > 0) {
      window.FLOWER_MART_DATA.flowers = synced;
      window.dispatchEvent(new CustomEvent('flowermart:catalog-updated', { detail: synced }));
    }
  } catch (err) {
    // Graceful fallback to static catalog when backend server is stopped
  }
};
