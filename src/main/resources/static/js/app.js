import {
  apiFetch,
  badge,
  confirmAction,
  esc,
  exportCsv,
  formatINR,
  initDialogBehavior,
  openFormModal,
  showToast,
  todayISO
} from './api.js';
import { drawRevenueBarChart, drawStatusDonutChart } from './charts.js';

const contentEl = document.getElementById('app-content');
const headingEl = document.getElementById('page-heading');
const sidebarEl = document.getElementById('sidebar');
const menuToggleBtn = document.getElementById('menu-toggle');

const ROUTE_TITLES = {
  dashboard: 'Dashboard',
  properties: 'Properties & Search',
  customers: 'Customers',
  agents: 'Agents & Commissions',
  bookings: 'Bookings & Sales',
  rentals: 'Rentals & Leases',
  payments: 'Payments & Balances',
  reports: 'Reports & Exports'
};

let currentUser = null;
let propertyViewMode = 'grid'; // 'grid' | 'table'

async function bootstrap() {
  initDialogBehavior(document.getElementById('form-dialog'));
  initDialogBehavior(document.getElementById('confirm-dialog'));
  initDialogBehavior(document.getElementById('account-dialog'));

  document.getElementById('form-dialog-close').addEventListener('click', () => {
    document.getElementById('form-dialog').close();
  });
  document.getElementById('confirm-dialog-close').addEventListener('click', () => {
    document.getElementById('confirm-dialog').close();
  });
  document.getElementById('account-dialog-close').addEventListener('click', () => {
    document.getElementById('account-dialog').close();
  });

  menuToggleBtn.addEventListener('click', () => {
    const isOpen = sidebarEl.classList.toggle('open');
    menuToggleBtn.setAttribute('aria-expanded', String(isOpen));
  });

  document.querySelectorAll('.nav-link').forEach((link) => {
    link.addEventListener('click', () => {
      sidebarEl.classList.remove('open');
      menuToggleBtn.setAttribute('aria-expanded', 'false');
    });
  });

  document.getElementById('logout-btn').addEventListener('click', async () => {
    try {
      await apiFetch('/api/auth/logout', { method: 'POST' });
    } catch (_) {
      // ignore
    }
    window.location.href = '/login.html';
  });

  setupAccountModal();

  try {
    currentUser = await apiFetch('/api/auth/me');
    document.getElementById('current-user-chip').textContent = `Admin: ${currentUser.username}`;
  } catch (_) {
    return;
  }

  window.addEventListener('hashchange', renderCurrentRoute);
  renderCurrentRoute();
}

function setupAccountModal() {
  const accountDialog = document.getElementById('account-dialog');
  const tabChange = document.getElementById('tab-change-pw');
  const tabReg = document.getElementById('tab-register-admin');
  const formChange = document.getElementById('change-pw-form');
  const formReg = document.getElementById('register-admin-form');

  document.getElementById('account-btn').addEventListener('click', () => {
    formChange.reset();
    formReg.reset();
    accountDialog.showModal();
  });

  tabChange.addEventListener('click', () => {
    tabChange.setAttribute('aria-selected', 'true');
    tabReg.setAttribute('aria-selected', 'false');
    formChange.hidden = false;
    formReg.hidden = true;
  });

  tabReg.addEventListener('click', () => {
    tabChange.setAttribute('aria-selected', 'false');
    tabReg.setAttribute('aria-selected', 'true');
    formChange.hidden = true;
    formReg.hidden = false;
  });

  formChange.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!formChange.checkValidity()) {
      formChange.reportValidity();
      return;
    }
    try {
      await apiFetch('/api/auth/change-password', {
        method: 'POST',
        body: JSON.stringify({
          currentPassword: document.getElementById('cur-pw').value,
          newPassword: document.getElementById('new-pw').value
        })
      });
      showToast('Password updated successfully', 'success');
      accountDialog.close();
    } catch (err) {
      showToast(err.message, 'error');
    }
  });

  formReg.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!formReg.checkValidity()) {
      formReg.reportValidity();
      return;
    }
    try {
      const res = await apiFetch('/api/auth/register', {
        method: 'POST',
        body: JSON.stringify({
          username: document.getElementById('reg-user').value.trim(),
          password: document.getElementById('reg-pw').value
        })
      });
      showToast(`Admin "${res.username}" registered`, 'success');
      accountDialog.close();
    } catch (err) {
      showToast(err.message, 'error');
    }
  });
}

function getRoute() {
  const hash = (window.location.hash || '#dashboard').replace('#', '').trim();
  return ROUTE_TITLES[hash] ? hash : 'dashboard';
}

function setLoading() {
  contentEl.innerHTML = `
    <div class="loading-state">
      <div class="spinner" aria-hidden="true"></div>
      <p>Loading data...</p>
    </div>`;
}

async function renderCurrentRoute() {
  const route = getRoute();
  headingEl.textContent = ROUTE_TITLES[route];

  document.querySelectorAll('.nav-link').forEach((link) => {
    if (link.dataset.route === route) {
      link.setAttribute('aria-current', 'page');
    } else {
      link.removeAttribute('aria-current');
    }
  });

  setLoading();
  try {
    switch (route) {
      case 'dashboard': await renderDashboard(); break;
      case 'properties': await renderProperties(); break;
      case 'customers': await renderCustomers(); break;
      case 'agents': await renderAgents(); break;
      case 'bookings': await renderBookings(); break;
      case 'rentals': await renderRentals(); break;
      case 'payments': await renderPayments(); break;
      case 'reports': await renderReports(); break;
    }
  } catch (err) {
    contentEl.innerHTML = `
      <div class="card"><div class="card-body">
        <div class="alert-banner">${esc(err.message)}</div>
        <button type="button" class="btn btn-primary" id="retry-route">Retry</button>
      </div></div>`;
    document.getElementById('retry-route')?.addEventListener('click', renderCurrentRoute);
  }
}

// ==================== DASHBOARD ====================
async function renderDashboard() {
  const data = await apiFetch('/api/reports/dashboard');
  const sc = data.statusCounts || {};
  const recent = data.recentBookings || [];

  contentEl.innerHTML = `
    <section class="kpi-grid" aria-label="Key metrics">
      <div class="kpi-card">
        <div class="kpi-label">Total Properties</div>
        <div class="kpi-value">${esc(data.totalProperties)}</div>
        <div class="kpi-sub">${esc(sc.AVAILABLE || 0)} Available • ${esc(sc.BOOKED || 0)} Booked</div>
      </div>
      <div class="kpi-card teal">
        <div class="kpi-label">Sold / Rented</div>
        <div class="kpi-value">${esc((sc.SOLD || 0) + (sc.RENTED || 0))}</div>
        <div class="kpi-sub">${esc(sc.SOLD || 0)} Sold • ${esc(sc.RENTED || 0)} Rented</div>
      </div>
      <div class="kpi-card success">
        <div class="kpi-label">Total Payments</div>
        <div class="kpi-value">${esc(formatINR(data.totalPayments))}</div>
        <div class="kpi-sub">Advance, Sale &amp; Rent collected</div>
      </div>
      <div class="kpi-card accent">
        <div class="kpi-label">Outstanding Balance</div>
        <div class="kpi-value">${esc(formatINR(data.totalOutstanding))}</div>
        <div class="kpi-sub">Pending on active/booked sales</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-label">Customers &amp; Leases</div>
        <div class="kpi-value">${esc(data.totalCustomers)}</div>
        <div class="kpi-sub">${esc(data.activeRentals)} Active rental leases</div>
      </div>
    </section>

    <section class="charts-grid" aria-label="Analytics charts">
      <div class="card">
        <div class="card-header"><h2 class="card-title">Properties by Status</h2></div>
        <div class="card-body chart-box">
          <canvas id="status-chart" class="chart-canvas" aria-label="Property status breakdown chart" role="img"></canvas>
        </div>
      </div>
      <div class="card">
        <div class="card-header"><h2 class="card-title">Payments Collected by Type</h2></div>
        <div class="card-body chart-box">
          <canvas id="revenue-chart" class="chart-canvas" aria-label="Payments by type bar chart" role="img"></canvas>
        </div>
      </div>
    </section>

    <section class="card">
      <div class="card-header">
        <h2 id="recent-bookings-title" class="card-title">Recent Bookings</h2>
        <a href="#bookings" class="btn btn-outline btn-sm">Manage Bookings</a>
      </div>
      <div class="table-wrapper" tabindex="0" role="region" aria-labelledby="recent-bookings-title">
        ${recent.length === 0 ? `<div class="empty-state">No bookings recorded yet.</div>` : `
        <table class="data-table">
          <thead>
            <tr>
              <th>ID</th>
              <th>Property</th>
              <th>Customer</th>
              <th>Booking Date</th>
              <th>Advance</th>
              <th>Balance</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            ${recent.map((b) => `
              <tr>
                <td data-label="ID">#${esc(b.bookingId)}</td>
                <td data-label="Property">${esc(b.propertyType)} — ${esc(b.propertyLocation)}</td>
                <td data-label="Customer">${esc(b.customerName)}</td>
                <td data-label="Booking Date">${esc(b.bookingDate)}</td>
                <td data-label="Advance">${esc(formatINR(b.advance))}</td>
                <td data-label="Balance">${esc(formatINR(b.outstandingBalance))}</td>
                <td data-label="Status">${badge(b.status)}</td>
              </tr>
            `).join('')}
          </tbody>
        </table>`}
      </div>
    </section>
  `;

  drawStatusDonutChart(document.getElementById('status-chart'), sc);
  drawRevenueBarChart(document.getElementById('revenue-chart'), data.paymentsByType);
}

// ==================== PROPERTIES ====================
async function renderProperties(filters = {}) {
  const params = new URLSearchParams();
  Object.entries(filters).forEach(([k, v]) => {
    if (v !== undefined && v !== null && String(v).trim() !== '') {
      params.set(k, String(v).trim());
    }
  });

  const [properties, agents] = await Promise.all([
    apiFetch('/api/properties' + (params.toString() ? '?' + params.toString() : '')),
    apiFetch('/api/agents')
  ]);

  contentEl.innerHTML = `
    <div class="section-toolbar">
      <div class="btn-group">
        <button type="button" id="view-grid-btn" class="btn btn-sm ${propertyViewMode === 'grid' ? 'btn-primary' : 'btn-outline'}">Grid View</button>
        <button type="button" id="view-table-btn" class="btn btn-sm ${propertyViewMode === 'table' ? 'btn-primary' : 'btn-outline'}">Table View</button>
      </div>
      <button type="button" id="add-property-btn" class="btn btn-teal">+ Add Property</button>
    </div>

    <search class="filter-bar">
      <form id="property-filter-form" class="filter-grid">
        <div class="field" style="margin:0;">
          <label for="f-location">Location</label>
          <input type="search" id="f-location" name="location" placeholder="Bhatkal, Mangaluru..." value="${esc(filters.location || '')}">
        </div>
        <div class="field" style="margin:0;">
          <label for="f-type">Type</label>
          <select id="f-type" name="type">
            <option value="">All Types</option>
            ${['Flat', 'Villa', 'Plot', 'Shop', 'Commercial'].map((t) =>
              `<option value="${t}" ${filters.type === t ? 'selected' : ''}>${t}</option>`
            ).join('')}
          </select>
        </div>
        <div class="field" style="margin:0;">
          <label for="f-listing">Listing</label>
          <select id="f-listing" name="listingType">
            <option value="">Sale &amp; Rent</option>
            <option value="SALE" ${filters.listingType === 'SALE' ? 'selected' : ''}>SALE</option>
            <option value="RENT" ${filters.listingType === 'RENT' ? 'selected' : ''}>RENT</option>
          </select>
        </div>
        <div class="field" style="margin:0;">
          <label for="f-status">Availability</label>
          <select id="f-status" name="status">
            <option value="">All Statuses</option>
            ${['AVAILABLE', 'BOOKED', 'SOLD', 'RENTED'].map((s) =>
              `<option value="${s}" ${filters.status === s ? 'selected' : ''}>${s}</option>`
            ).join('')}
          </select>
        </div>
        <div class="field" style="margin:0;">
          <label for="f-beds">Min Bedrooms</label>
          <input type="number" id="f-beds" name="minBedrooms" min="0" value="${esc(filters.minBedrooms || '')}">
        </div>
        <div class="field" style="margin:0;">
          <label for="f-minp">Min Price (₹)</label>
          <input type="number" id="f-minp" name="minPrice" min="0" step="1000" value="${esc(filters.minPrice || '')}">
        </div>
        <div class="field" style="margin:0;">
          <label for="f-maxp">Max Price (₹)</label>
          <input type="number" id="f-maxp" name="maxPrice" min="0" step="1000" value="${esc(filters.maxPrice || '')}">
        </div>
        <div class="btn-group">
          <button type="submit" class="btn btn-primary btn-sm">Search</button>
          <button type="button" id="reset-prop-filters" class="btn btn-outline btn-sm">Reset</button>
        </div>
      </form>
    </search>

    <div id="properties-results"></div>
  `;

  const resultsEl = document.getElementById('properties-results');
  const defaultImg = (type) => {
    const t = String(type || '').toLowerCase();
    if (t === 'villa') return '/images/properties/villa.jpg';
    if (t === 'plot') return '/images/properties/plot.jpg';
    if (t === 'shop' || t === 'commercial') return '/images/properties/shop.jpg';
    return '/images/properties/flat.jpg';
  };

  if (properties.length === 0) {
    resultsEl.innerHTML = `<div class="card"><div class="empty-state">No properties match your filters.</div></div>`;
  } else if (propertyViewMode === 'grid') {
    resultsEl.innerHTML = `<div class="property-grid">${properties.map((p) => {
      const imgSrc = p.imageUrl || defaultImg(p.type);
      const fallbackSrc = defaultImg(p.type);
      return `
      <article class="property-card">
        <div class="property-media">
          <img src="${esc(imgSrc)}" alt="${esc(p.type)} in ${esc(p.location)}" loading="lazy" data-fallback="${esc(fallbackSrc)}">
          <div class="property-badges-overlay">
            ${badge(p.status)}
            ${badge(p.listingType)}
          </div>
        </div>
        <div class="property-body">
          <div>
            <div class="property-card-top">
              <div>
                <h2 class="property-title">#${esc(p.propertyId)} • ${esc(p.type)}</h2>
                <div class="property-loc">${esc(p.location)}</div>
              </div>
            </div>
            <div class="property-price" style="margin-block:0.6rem 0.4rem;">
              ${esc(formatINR(p.price))}${p.listingType === 'RENT' ? ' <small style="font-size:0.75rem;color:#475569;">/mo</small>' : ''}
            </div>
            <div class="property-meta">
              <span>${esc(p.area)} sq.ft</span>
              <span>${esc(p.bedrooms)} Beds</span>
              <span>Agent: ${esc(p.agentName)}</span>
            </div>
            <p class="property-desc" style="margin-block-start:0.5rem;">${esc(p.description || 'No description provided.')}</p>
          </div>
          <div class="property-actions">
            <button type="button" class="btn btn-outline btn-sm edit-prop-btn" data-id="${p.propertyId}">Edit</button>
            <button type="button" class="btn btn-outline btn-sm status-prop-btn" data-id="${p.propertyId}">Status</button>
            ${p.status === 'AVAILABLE' && p.listingType === 'SALE'
              ? `<button type="button" class="btn btn-accent btn-sm quick-book-btn" data-id="${p.propertyId}">Book</button>`
              : ''}
            ${p.status === 'AVAILABLE' && p.listingType === 'RENT'
              ? `<button type="button" class="btn btn-teal btn-sm quick-rent-btn" data-id="${p.propertyId}">Rent</button>`
              : ''}
            <button type="button" class="btn btn-danger btn-sm del-prop-btn" data-id="${p.propertyId}">Delete</button>
          </div>
        </div>
      </article>
    `; }).join('')}</div>`;
  } else {
    resultsEl.innerHTML = `
      <div class="card">
        <div class="table-wrapper" tabindex="0" role="region" aria-label="Properties list">
          <table class="data-table">
            <thead>
              <tr>
                <th>ID</th><th>Photo</th><th>Type</th><th>Location</th><th>Listing</th><th>Price</th>
                <th>Area (sq.ft)</th><th>Beds</th><th>Agent</th><th>Status</th><th>Actions</th>
              </tr>
            </thead>
            <tbody>
              ${properties.map((p) => {
                const imgSrc = p.imageUrl || defaultImg(p.type);
                const fallbackSrc = defaultImg(p.type);
                return `
                <tr>
                  <td data-label="ID">#${esc(p.propertyId)}</td>
                  <td data-label="Photo"><img class="property-thumb" src="${esc(imgSrc)}" alt="${esc(p.type)}" loading="lazy" data-fallback="${esc(fallbackSrc)}"></td>
                  <td data-label="Type">${esc(p.type)}</td>
                  <td data-label="Location">${esc(p.location)}</td>
                  <td data-label="Listing">${badge(p.listingType)}</td>
                  <td data-label="Price">${esc(formatINR(p.price))}</td>
                  <td data-label="Area">${esc(p.area)}</td>
                  <td data-label="Beds">${esc(p.bedrooms)}</td>
                  <td data-label="Agent">${esc(p.agentName)}</td>
                  <td data-label="Status">${badge(p.status)}</td>
                  <td data-label="Actions">
                    <div class="btn-group">
                      <button type="button" class="btn btn-outline btn-sm edit-prop-btn" data-id="${p.propertyId}">Edit</button>
                      <button type="button" class="btn btn-outline btn-sm status-prop-btn" data-id="${p.propertyId}">Status</button>
                      <button type="button" class="btn btn-danger btn-sm del-prop-btn" data-id="${p.propertyId}">Delete</button>
                    </div>
                  </td>
                </tr>
              `; }).join('')}
            </tbody>
          </table>
        </div>
      </div>`;
  }

  resultsEl.querySelectorAll('img[data-fallback]').forEach((img) => {
    img.addEventListener('error', () => {
      if (img.dataset.fallback && img.getAttribute('src') !== img.dataset.fallback) {
        img.src = img.dataset.fallback;
      }
    }, { once: true });
  });

  document.getElementById('view-grid-btn').addEventListener('click', () => {
    propertyViewMode = 'grid';
    renderProperties(filters);
  });
  document.getElementById('view-table-btn').addEventListener('click', () => {
    propertyViewMode = 'table';
    renderProperties(filters);
  });
  document.getElementById('property-filter-form').addEventListener('submit', (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    renderProperties(Object.fromEntries(fd.entries()));
  });
  document.getElementById('reset-prop-filters').addEventListener('click', () => renderProperties({}));
  document.getElementById('add-property-btn').addEventListener('click', () => openPropertyModal(null, agents, filters));

  const propById = new Map(properties.map((p) => [p.propertyId, p]));
  resultsEl.querySelectorAll('.edit-prop-btn').forEach((btn) => {
    btn.addEventListener('click', () => openPropertyModal(propById.get(Number(btn.dataset.id)), agents, filters));
  });
  resultsEl.querySelectorAll('.status-prop-btn').forEach((btn) => {
    btn.addEventListener('click', () => openPropertyStatusModal(propById.get(Number(btn.dataset.id)), filters));
  });
  resultsEl.querySelectorAll('.del-prop-btn').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const p = propById.get(Number(btn.dataset.id));
      const ok = await confirmAction({
        title: 'Delete Property',
        message: `Delete property #${p.propertyId} (${p.type} at ${p.location})?`,
        okLabel: 'Delete'
      });
      if (!ok) return;
      try {
        await apiFetch(`/api/properties/${p.propertyId}`, { method: 'DELETE' });
        showToast('Property deleted', 'success');
        renderProperties(filters);
      } catch (err) {
        showToast(err.message, 'error');
      }
    });
  });
  resultsEl.querySelectorAll('.quick-book-btn').forEach((btn) => {
    btn.addEventListener('click', () => openNewBookingModal(Number(btn.dataset.id), () => renderProperties(filters)));
  });
  resultsEl.querySelectorAll('.quick-rent-btn').forEach((btn) => {
    btn.addEventListener('click', () => openStartRentalModal(Number(btn.dataset.id), () => renderProperties(filters)));
  });
}

function openPropertyModal(prop, agents, filters) {
  const isEdit = Boolean(prop);
  const typeImg = (t) => {
    const k = String(t || '').toLowerCase();
    if (k === 'villa') return '/images/properties/villa.jpg';
    if (k === 'plot') return '/images/properties/plot.jpg';
    if (k === 'shop' || k === 'commercial') return '/images/properties/shop.jpg';
    return '/images/properties/flat.jpg';
  };
  const initialImg = prop?.imageUrl || typeImg(prop?.type || 'Flat');

  openFormModal({
    title: isEdit ? `Edit Property #${prop.propertyId}` : 'Add New Property',
    html: `
      <form novalidate>
        <div class="field-row">
          <div class="field">
            <label for="p-type">Property Type <span aria-hidden="true">*</span></label>
            <select id="p-type" name="type" required>
              ${['Flat', 'Villa', 'Plot', 'Shop', 'Commercial'].map((t) =>
                `<option value="${t}" ${prop?.type === t ? 'selected' : ''}>${t}</option>`
              ).join('')}
            </select>
          </div>
          <div class="field">
            <label for="p-listing">Listing Type <span aria-hidden="true">*</span></label>
            <select id="p-listing" name="listingType" required>
              <option value="SALE" ${prop?.listingType === 'SALE' ? 'selected' : ''}>SALE</option>
              <option value="RENT" ${prop?.listingType === 'RENT' ? 'selected' : ''}>RENT</option>
            </select>
          </div>
        </div>
        <div class="field">
          <label for="p-loc">Location <span aria-hidden="true">*</span></label>
          <input type="text" id="p-loc" name="location" required value="${esc(prop?.location || '')}" placeholder="e.g., Nawayath Colony, Bhatkal">
        </div>
        <div class="field-row">
          <div class="field">
            <label for="p-price">Price / Monthly Rent (₹) <span aria-hidden="true">*</span></label>
            <input type="number" id="p-price" name="price" required min="1" step="0.01" value="${esc(prop?.price || '')}">
          </div>
          <div class="field">
            <label for="p-area">Area (sq.ft) <span aria-hidden="true">*</span></label>
            <input type="number" id="p-area" name="area" required min="1" step="0.01" value="${esc(prop?.area || '')}">
          </div>
          <div class="field">
            <label for="p-beds">Bedrooms <span aria-hidden="true">*</span></label>
            <input type="number" id="p-beds" name="bedrooms" required min="0" value="${esc(prop?.bedrooms ?? 0)}">
          </div>
        </div>
        <div class="field">
          <label for="p-agent">Assigned Agent <span aria-hidden="true">*</span></label>
          <select id="p-agent" name="agentId" required>
            ${agents.map((a) =>
              `<option value="${a.agentId}" ${prop?.agentId === a.agentId ? 'selected' : ''}>${esc(a.name)} (${esc(a.commissionRate)}%)</option>`
            ).join('')}
          </select>
        </div>
        <div class="field">
          <label for="p-image-url">Property Image</label>
          <div class="image-preview-box">
            <img id="p-image-preview" src="${esc(initialImg)}" alt="Property preview">
            <div style="flex:1;min-width:0;">
              <input type="text" id="p-image-url" name="imageUrl" value="${esc(prop?.imageUrl || '')}" placeholder="Leave blank for default type image or paste URL">
              <div style="margin-top:0.5rem;">
                <label for="p-image-file" class="btn btn-outline btn-sm" style="cursor:pointer;">Upload Photo (JPG/PNG/WebP)</label>
                <input type="file" id="p-image-file" accept="image/jpeg,image/png,image/webp" class="visually-hidden">
                <span id="p-upload-status" class="hint" style="margin-inline-start:0.5rem;"></span>
              </div>
            </div>
          </div>
        </div>
        <div class="field">
          <label for="p-desc">Description</label>
          <textarea id="p-desc" name="description" placeholder="Key highlights, amenities...">${esc(prop?.description || '')}</textarea>
        </div>
        <div class="dialog-foot" style="padding-inline:0;background:transparent;border:0;">
          <button type="submit" class="btn btn-primary">${isEdit ? 'Update Property' : 'Create Property'}</button>
        </div>
      </form>
    `,
    onMount: (body) => {
      const typeSel = body.querySelector('#p-type');
      const urlInput = body.querySelector('#p-image-url');
      const fileInput = body.querySelector('#p-image-file');
      const preview = body.querySelector('#p-image-preview');
      const uploadStatus = body.querySelector('#p-upload-status');

      const updatePreview = () => {
        const val = urlInput.value.trim();
        preview.src = val || typeImg(typeSel.value);
      };

      preview.addEventListener('error', () => {
        preview.src = typeImg(typeSel.value);
      });
      typeSel.addEventListener('change', updatePreview);
      urlInput.addEventListener('input', updatePreview);

      fileInput.addEventListener('change', async () => {
        const file = fileInput.files?.[0];
        if (!file) return;
        uploadStatus.textContent = 'Uploading...';
        try {
          const fd = new FormData();
          fd.append('file', file);
          const res = await fetch('/api/properties/upload-image', {
            method: 'POST',
            credentials: 'same-origin',
            body: fd
          });
          const data = await res.json().catch(() => ({}));
          if (!res.ok) throw new Error(data.error || 'Upload failed');
          urlInput.value = data.imageUrl;
          updatePreview();
          uploadStatus.textContent = 'Uploaded';
        } catch (err) {
          uploadStatus.textContent = '';
          showToast(err.message, 'error');
        }
      });
    },
    onSubmit: async (fd) => {
      const payload = {
        type: fd.get('type'),
        listingType: fd.get('listingType'),
        location: fd.get('location'),
        price: Number(fd.get('price')),
        area: Number(fd.get('area')),
        bedrooms: Number(fd.get('bedrooms')),
        agentId: Number(fd.get('agentId')),
        imageUrl: (fd.get('imageUrl') || '').trim(),
        description: fd.get('description'),
        status: prop ? prop.status : 'AVAILABLE'
      };
      if (isEdit) {
        await apiFetch(`/api/properties/${prop.propertyId}`, { method: 'PUT', body: JSON.stringify(payload) });
        showToast('Property updated', 'success');
      } else {
        await apiFetch('/api/properties', { method: 'POST', body: JSON.stringify(payload) });
        showToast('Property created', 'success');
      }
      await renderProperties(filters);
    }
  });
}

function openPropertyStatusModal(prop, filters) {
  openFormModal({
    title: `Update Status — Property #${prop.propertyId}`,
    html: `
      <form novalidate>
        <p style="margin-top:0;">${esc(prop.type)} at <strong>${esc(prop.location)}</strong></p>
        <div class="field">
          <label for="ps-status">New Status</label>
          <select id="ps-status" name="status" required>
            ${['AVAILABLE', 'BOOKED', 'SOLD', 'RENTED'].map((s) =>
              `<option value="${s}" ${prop.status === s ? 'selected' : ''}>${s}</option>`
            ).join('')}
          </select>
        </div>
        <div class="dialog-foot" style="padding-inline:0;background:transparent;border:0;">
          <button type="submit" class="btn btn-primary">Save Status</button>
        </div>
      </form>
    `,
    onSubmit: async (fd) => {
      await apiFetch(`/api/properties/${prop.propertyId}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status: fd.get('status') })
      });
      showToast('Property status updated', 'success');
      await renderProperties(filters);
    }
  });
}

// ==================== CUSTOMERS ====================
async function renderCustomers(query = '') {
  const customers = await apiFetch('/api/customers' + (query ? `?q=${encodeURIComponent(query)}` : ''));
  contentEl.innerHTML = `
    <div class="section-toolbar">
      <search>
        <form id="customer-search-form" class="search-inline-form">
          <input type="search" id="cust-q" name="q" placeholder="Search name, phone, email, preferences..." value="${esc(query)}">
          <button type="submit" class="btn btn-primary btn-sm">Search</button>
          ${query ? `<button type="button" id="cust-reset" class="btn btn-outline btn-sm">Clear</button>` : ''}
        </form>
      </search>
      <button type="button" id="add-customer-btn" class="btn btn-teal">+ Add Customer</button>
    </div>

    <div class="card">
      <div class="table-wrapper" tabindex="0" role="region" aria-label="Customers directory">
        ${customers.length === 0 ? `<div class="empty-state">No customers found.</div>` : `
        <table class="data-table">
          <thead>
            <tr>
              <th>ID</th><th>Name</th><th>Phone</th><th>Email</th><th>Address</th><th>Preferences</th><th>Actions</th>
            </tr>
          </thead>
          <tbody>
            ${customers.map((c) => `
              <tr>
                <td data-label="ID">#${esc(c.customerId)}</td>
                <td data-label="Name"><strong>${esc(c.name)}</strong></td>
                <td data-label="Phone">${esc(c.phone)}</td>
                <td data-label="Email">${esc(c.email)}</td>
                <td data-label="Address">${esc(c.address || '—')}</td>
                <td data-label="Preferences">${esc(c.preferences || '—')}</td>
                <td data-label="Actions">
                  <div class="btn-group">
                    <button type="button" class="btn btn-outline btn-sm edit-cust-btn" data-id="${c.customerId}">Edit</button>
                    <button type="button" class="btn btn-danger btn-sm del-cust-btn" data-id="${c.customerId}">Delete</button>
                  </div>
                </td>
              </tr>
            `).join('')}
          </tbody>
        </table>`}
      </div>
    </div>
  `;

  document.getElementById('customer-search-form').addEventListener('submit', (e) => {
    e.preventDefault();
    renderCustomers(document.getElementById('cust-q').value.trim());
  });
  document.getElementById('cust-reset')?.addEventListener('click', () => renderCustomers(''));
  document.getElementById('add-customer-btn').addEventListener('click', () => openCustomerModal(null, query));

  const map = new Map(customers.map((c) => [c.customerId, c]));
  contentEl.querySelectorAll('.edit-cust-btn').forEach((btn) => {
    btn.addEventListener('click', () => openCustomerModal(map.get(Number(btn.dataset.id)), query));
  });
  contentEl.querySelectorAll('.del-cust-btn').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const c = map.get(Number(btn.dataset.id));
      const ok = await confirmAction({
        title: 'Delete Customer',
        message: `Delete customer "${c.name}"?`,
        okLabel: 'Delete'
      });
      if (!ok) return;
      try {
        await apiFetch(`/api/customers/${c.customerId}`, { method: 'DELETE' });
        showToast('Customer deleted', 'success');
        renderCustomers(query);
      } catch (err) {
        showToast(err.message, 'error');
      }
    });
  });
}

function openCustomerModal(cust, query) {
  const isEdit = Boolean(cust);
  openFormModal({
    title: isEdit ? `Edit Customer #${cust.customerId}` : 'Add Customer',
    html: `
      <form novalidate>
        <div class="field">
          <label for="c-name">Full Name <span aria-hidden="true">*</span></label>
          <input type="text" id="c-name" name="name" required value="${esc(cust?.name || '')}">
        </div>
        <div class="field-row">
          <div class="field">
            <label for="c-phone">Phone <span aria-hidden="true">*</span></label>
            <input type="tel" id="c-phone" name="phone" required value="${esc(cust?.phone || '')}">
          </div>
          <div class="field">
            <label for="c-email">Email <span aria-hidden="true">*</span></label>
            <input type="email" id="c-email" name="email" required value="${esc(cust?.email || '')}">
          </div>
        </div>
        <div class="field">
          <label for="c-addr">Address</label>
          <input type="text" id="c-addr" name="address" value="${esc(cust?.address || '')}">
        </div>
        <div class="field">
          <label for="c-pref">Preferences</label>
          <input type="text" id="c-pref" name="preferences" placeholder="e.g., 3BHK Flat in Bhatkal" value="${esc(cust?.preferences || '')}">
        </div>
        <div class="dialog-foot" style="padding-inline:0;background:transparent;border:0;">
          <button type="submit" class="btn btn-primary">${isEdit ? 'Update Customer' : 'Add Customer'}</button>
        </div>
      </form>
    `,
    onSubmit: async (fd) => {
      const payload = Object.fromEntries(fd.entries());
      if (isEdit) {
        await apiFetch(`/api/customers/${cust.customerId}`, { method: 'PUT', body: JSON.stringify(payload) });
        showToast('Customer updated', 'success');
      } else {
        await apiFetch('/api/customers', { method: 'POST', body: JSON.stringify(payload) });
        showToast('Customer added', 'success');
      }
      await renderCustomers(query);
    }
  });
}

// ==================== AGENTS ====================
async function renderAgents() {
  const agents = await apiFetch('/api/agents');
  contentEl.innerHTML = `
    <div class="section-toolbar">
      <p style="margin:0;color:var(--text-muted);">Commission is automatically calculated as <strong>Commission Rate (%) × Total Payments Received</strong> on assigned properties.</p>
      <button type="button" id="add-agent-btn" class="btn btn-teal">+ Add Agent</button>
    </div>

    <div class="card">
      <div class="table-wrapper" tabindex="0" role="region" aria-label="Agents and commissions">
        ${agents.length === 0 ? `<div class="empty-state">No agents registered.</div>` : `
        <table class="data-table">
          <thead>
            <tr>
              <th>ID</th><th>Agent</th><th>Phone</th><th>Email</th>
              <th>Rate</th><th>Properties</th><th>Payments Received</th><th>Commission Earned</th><th>Actions</th>
            </tr>
          </thead>
          <tbody>
            ${agents.map((a) => `
              <tr>
                <td data-label="ID">#${esc(a.agentId)}</td>
                <td data-label="Agent"><strong>${esc(a.name)}</strong></td>
                <td data-label="Phone">${esc(a.phone)}</td>
                <td data-label="Email">${esc(a.email)}</td>
                <td data-label="Rate">${esc(a.commissionRate)}%</td>
                <td data-label="Properties">${esc(a.assignedPropertyCount)}</td>
                <td data-label="Payments">${esc(formatINR(a.totalPaymentsReceived))}</td>
                <td data-label="Commission"><strong style="color:var(--success);">${esc(formatINR(a.totalCommission))}</strong></td>
                <td data-label="Actions">
                  <div class="btn-group">
                    <button type="button" class="btn btn-outline btn-sm view-agent-props-btn" data-id="${a.agentId}">Properties</button>
                    <button type="button" class="btn btn-outline btn-sm edit-agent-btn" data-id="${a.agentId}">Edit</button>
                    <button type="button" class="btn btn-danger btn-sm del-agent-btn" data-id="${a.agentId}">Delete</button>
                  </div>
                </td>
              </tr>
            `).join('')}
          </tbody>
        </table>`}
      </div>
    </div>
  `;

  document.getElementById('add-agent-btn').addEventListener('click', () => openAgentModal(null));
  const map = new Map(agents.map((a) => [a.agentId, a]));

  contentEl.querySelectorAll('.view-agent-props-btn').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const a = map.get(Number(btn.dataset.id));
      try {
        const props = await apiFetch(`/api/agents/${a.agentId}/properties`);
        openFormModal({
          title: `Assigned Properties — ${a.name}`,
          wide: true,
          html: props.length === 0
            ? `<div class="empty-state">No properties assigned to this agent yet.</div>`
            : `<div class="table-wrapper" tabindex="0">
                <table class="data-table">
                  <thead><tr><th>ID</th><th>Type</th><th>Location</th><th>Listing</th><th>Price</th><th>Status</th></tr></thead>
                  <tbody>
                    ${props.map((p) => `
                      <tr>
                        <td data-label="ID">#${esc(p.propertyId)}</td>
                        <td data-label="Type">${esc(p.type)}</td>
                        <td data-label="Location">${esc(p.location)}</td>
                        <td data-label="Listing">${badge(p.listingType)}</td>
                        <td data-label="Price">${esc(formatINR(p.price))}</td>
                        <td data-label="Status">${badge(p.status)}</td>
                      </tr>
                    `).join('')}
                  </tbody>
                </table>
              </div>`
        });
      } catch (err) {
        showToast(err.message, 'error');
      }
    });
  });

  contentEl.querySelectorAll('.edit-agent-btn').forEach((btn) => {
    btn.addEventListener('click', () => openAgentModal(map.get(Number(btn.dataset.id))));
  });

  contentEl.querySelectorAll('.del-agent-btn').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const a = map.get(Number(btn.dataset.id));
      const ok = await confirmAction({
        title: 'Delete Agent',
        message: `Delete agent "${a.name}"?`,
        okLabel: 'Delete'
      });
      if (!ok) return;
      try {
        await apiFetch(`/api/agents/${a.agentId}`, { method: 'DELETE' });
        showToast('Agent deleted', 'success');
        renderAgents();
      } catch (err) {
        showToast(err.message, 'error');
      }
    });
  });
}

function openAgentModal(agent) {
  const isEdit = Boolean(agent);
  openFormModal({
    title: isEdit ? `Edit Agent #${agent.agentId}` : 'Add Agent',
    html: `
      <form novalidate>
        <div class="field">
          <label for="a-name">Agent Name <span aria-hidden="true">*</span></label>
          <input type="text" id="a-name" name="name" required value="${esc(agent?.name || '')}">
        </div>
        <div class="field-row">
          <div class="field">
            <label for="a-phone">Phone <span aria-hidden="true">*</span></label>
            <input type="tel" id="a-phone" name="phone" required value="${esc(agent?.phone || '')}">
          </div>
          <div class="field">
            <label for="a-email">Email <span aria-hidden="true">*</span></label>
            <input type="email" id="a-email" name="email" required value="${esc(agent?.email || '')}">
          </div>
        </div>
        <div class="field">
          <label for="a-rate">Commission Rate (%) <span aria-hidden="true">*</span></label>
          <input type="number" id="a-rate" name="commissionRate" required min="0" max="100" step="0.01" value="${esc(agent?.commissionRate ?? '2.00')}">
        </div>
        <div class="dialog-foot" style="padding-inline:0;background:transparent;border:0;">
          <button type="submit" class="btn btn-primary">${isEdit ? 'Update Agent' : 'Add Agent'}</button>
        </div>
      </form>
    `,
    onSubmit: async (fd) => {
      const payload = {
        name: fd.get('name'),
        phone: fd.get('phone'),
        email: fd.get('email'),
        commissionRate: Number(fd.get('commissionRate'))
      };
      if (isEdit) {
        await apiFetch(`/api/agents/${agent.agentId}`, { method: 'PUT', body: JSON.stringify(payload) });
        showToast('Agent updated', 'success');
      } else {
        await apiFetch('/api/agents', { method: 'POST', body: JSON.stringify(payload) });
        showToast('Agent added', 'success');
      }
      await renderAgents();
    }
  });
}

// ==================== BOOKINGS ====================
async function renderBookings() {
  const bookings = await apiFetch('/api/bookings');
  contentEl.innerHTML = `
    <div class="section-toolbar">
      <p style="margin:0;color:var(--text-muted);">Bookings lock an <strong>AVAILABLE</strong> SALE property as <strong>BOOKED</strong> and record advance payments atomically.</p>
      <button type="button" id="add-booking-btn" class="btn btn-teal">+ New Booking</button>
    </div>

    <div class="card">
      <div class="table-wrapper" tabindex="0" role="region" aria-label="Bookings workflow">
        ${bookings.length === 0 ? `<div class="empty-state">No bookings yet.</div>` : `
        <table class="data-table">
          <thead>
            <tr>
              <th>ID</th><th>Property</th><th>Customer</th><th>Dates</th>
              <th>Price / Paid / Balance</th><th>Property Status</th><th>Booking Status</th><th>Workflow Actions</th>
            </tr>
          </thead>
          <tbody>
            ${bookings.map((b) => {
              const active = !['CANCELLED', 'COMPLETED'].includes(b.status);
              return `
                <tr>
                  <td data-label="ID">#${esc(b.bookingId)}</td>
                  <td data-label="Property">
                    <strong>#${esc(b.propertyId)} ${esc(b.propertyType)}</strong><br>
                    <small style="color:var(--text-muted);">${esc(b.propertyLocation)}</small>
                  </td>
                  <td data-label="Customer">
                    ${esc(b.customerName)}<br>
                    <small style="color:var(--text-muted);">${esc(b.customerPhone)}</small>
                  </td>
                  <td data-label="Dates">
                    Booked: ${esc(b.bookingDate)}<br>
                    Visit: ${esc(b.visitDate || 'Not set')}
                  </td>
                  <td data-label="Financials">
                    Price: ${esc(formatINR(b.propertyPrice))}<br>
                    Paid: ${esc(formatINR(b.totalPaid))}<br>
                    Bal: <strong>${esc(formatINR(b.outstandingBalance))}</strong>
                  </td>
                  <td data-label="Property Status">${badge(b.propertyStatus)}</td>
                  <td data-label="Booking Status">${badge(b.status)}</td>
                  <td data-label="Actions">
                    <div class="btn-group">
                      ${active ? `<button type="button" class="btn btn-outline btn-sm visit-btn" data-id="${b.bookingId}">Schedule Visit</button>` : ''}
                      ${(b.status === 'ENQUIRY' || b.status === 'VISIT_SCHEDULED')
                        ? `<button type="button" class="btn btn-accent btn-sm confirm-btn" data-id="${b.bookingId}">Confirm</button>`
                        : ''}
                      ${b.status === 'CONFIRMED'
                        ? `<button type="button" class="btn btn-teal btn-sm complete-btn" data-id="${b.bookingId}">Complete Sale</button>`
                        : ''}
                      ${active ? `<button type="button" class="btn btn-danger btn-sm cancel-btn" data-id="${b.bookingId}">Cancel</button>` : ''}
                    </div>
                  </td>
                </tr>
              `;
            }).join('')}
          </tbody>
        </table>`}
      </div>
    </div>
  `;

  document.getElementById('add-booking-btn').addEventListener('click', () => openNewBookingModal(null, renderBookings));
  const map = new Map(bookings.map((b) => [b.bookingId, b]));

  contentEl.querySelectorAll('.visit-btn').forEach((btn) => {
    btn.addEventListener('click', () => {
      const b = map.get(Number(btn.dataset.id));
      openFormModal({
        title: `Schedule Visit — Booking #${b.bookingId}`,
        html: `
          <form novalidate>
            <div class="field">
              <label for="v-date">Visit Date <span aria-hidden="true">*</span></label>
              <input type="date" id="v-date" name="visitDate" required value="${esc(b.visitDate || todayISO())}">
            </div>
            <div class="dialog-foot" style="padding-inline:0;background:transparent;border:0;">
              <button type="submit" class="btn btn-primary">Save Visit Date</button>
            </div>
          </form>
        `,
        onSubmit: async (fd) => {
          await apiFetch(`/api/bookings/${b.bookingId}/schedule-visit`, {
            method: 'PUT',
            body: JSON.stringify({ visitDate: fd.get('visitDate') })
          });
          showToast('Visit scheduled', 'success');
          await renderBookings();
        }
      });
    });
  });

  contentEl.querySelectorAll('.confirm-btn').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const id = Number(btn.dataset.id);
      try {
        await apiFetch(`/api/bookings/${id}/confirm`, { method: 'PUT' });
        showToast(`Booking #${id} confirmed`, 'success');
        await renderBookings();
      } catch (err) {
        showToast(err.message, 'error');
      }
    });
  });

  contentEl.querySelectorAll('.complete-btn').forEach((btn) => {
    btn.addEventListener('click', () => {
      const b = map.get(Number(btn.dataset.id));
      openFormModal({
        title: `Complete Sale — Booking #${b.bookingId}`,
        html: `
          <form novalidate>
            <div class="balance-callout">
              <strong>${esc(b.propertyType)} — ${esc(b.propertyLocation)}</strong><br>
              Property Price: ${esc(formatINR(b.propertyPrice))} • Paid: ${esc(formatINR(b.totalPaid))}<br>
              Outstanding Balance: <strong>${esc(formatINR(b.outstandingBalance))}</strong>
            </div>
            <div class="field">
              <label for="cs-final">Final Sale Payment Now (₹, optional)</label>
              <input type="number" id="cs-final" name="finalPaymentAmount" min="0" step="0.01" value="${esc(b.outstandingBalance ?? 0)}">
              <span class="hint">Recorded as a SALE payment in the same transaction as marking property SOLD. Set 0 if paid separately.</span>
            </div>
            <div class="dialog-foot" style="padding-inline:0;background:transparent;border:0;">
              <button type="submit" class="btn btn-teal">Complete Sale &amp; Mark SOLD</button>
            </div>
          </form>
        `,
        onSubmit: async (fd) => {
          const amt = Number(fd.get('finalPaymentAmount') || 0);
          await apiFetch(`/api/bookings/${b.bookingId}/complete-sale`, {
            method: 'PUT',
            body: JSON.stringify({ finalPaymentAmount: amt > 0 ? amt : 0 })
          });
          showToast(`Sale completed! Property #${b.propertyId} is now SOLD.`, 'success');
          await renderBookings();
        }
      });
    });
  });

  contentEl.querySelectorAll('.cancel-btn').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const b = map.get(Number(btn.dataset.id));
      const ok = await confirmAction({
        title: 'Cancel Booking',
        message: `Cancel booking #${b.bookingId}? Property #${b.propertyId} will return to AVAILABLE.`,
        okLabel: 'Cancel Booking'
      });
      if (!ok) return;
      try {
        await apiFetch(`/api/bookings/${b.bookingId}/cancel`, { method: 'PUT' });
        showToast('Booking cancelled and property released', 'success');
        await renderBookings();
      } catch (err) {
        showToast(err.message, 'error');
      }
    });
  });
}

async function openNewBookingModal(preselectedPropertyId, onSuccess) {
  const [properties, customers] = await Promise.all([
    apiFetch('/api/properties?listingType=SALE'),
    apiFetch('/api/customers')
  ]);
  const sortedProps = [...properties].sort((a, b) => {
    if (a.status === 'AVAILABLE' && b.status !== 'AVAILABLE') return -1;
    if (a.status !== 'AVAILABLE' && b.status === 'AVAILABLE') return 1;
    return b.propertyId - a.propertyId;
  });

  openFormModal({
    title: 'New Property Booking',
    html: `
      <form novalidate>
        <div class="field">
          <label for="bk-prop">SALE Property <span aria-hidden="true">*</span></label>
          <select id="bk-prop" name="propertyId" required>
            ${sortedProps.map((p) => `
              <option value="${p.propertyId}" ${preselectedPropertyId === p.propertyId ? 'selected' : ''}>
                #${esc(p.propertyId)} — ${esc(p.type)}, ${esc(p.location)} (${esc(formatINR(p.price))}) [${esc(p.status)}]
              </option>
            `).join('')}
          </select>
          <span class="hint">Only AVAILABLE properties can be booked; selecting BOOKED/SOLD tests double-booking rejection.</span>
        </div>
        <div class="field">
          <label for="bk-cust">Customer <span aria-hidden="true">*</span></label>
          <select id="bk-cust" name="customerId" required>
            ${customers.map((c) => `<option value="${c.customerId}">${esc(c.name)} (${esc(c.phone)})</option>`).join('')}
          </select>
        </div>
        <div class="field-row">
          <div class="field">
            <label for="bk-date">Booking Date <span aria-hidden="true">*</span></label>
            <input type="date" id="bk-date" name="bookingDate" required value="${todayISO()}">
          </div>
          <div class="field">
            <label for="bk-visit">Visit Date (optional)</label>
            <input type="date" id="bk-visit" name="visitDate">
          </div>
        </div>
        <div class="field">
          <label for="bk-adv">Advance Payment (₹)</label>
          <input type="number" id="bk-adv" name="advance" min="0" step="0.01" value="100000">
          <span class="hint">Saved automatically as an ADVANCE payment in the same transaction.</span>
        </div>
        <div class="dialog-foot" style="padding-inline:0;background:transparent;border:0;">
          <button type="submit" class="btn btn-primary">Create Booking</button>
        </div>
      </form>
    `,
    onSubmit: async (fd) => {
      const payload = {
        propertyId: Number(fd.get('propertyId')),
        customerId: Number(fd.get('customerId')),
        bookingDate: fd.get('bookingDate'),
        visitDate: fd.get('visitDate') || null,
        advance: Number(fd.get('advance') || 0)
      };
      const created = await apiFetch('/api/bookings', { method: 'POST', body: JSON.stringify(payload) });
      showToast(`Booking #${created.bookingId} created & property marked BOOKED`, 'success');
      if (onSuccess) await onSuccess();
    }
  });
}

// ==================== RENTALS ====================
async function renderRentals() {
  const rentals = await apiFetch('/api/rentals');
  contentEl.innerHTML = `
    <div class="section-toolbar">
      <p style="margin:0;color:var(--text-muted);">Starting a lease marks the property <strong>RENTED</strong>; ending a lease returns it to <strong>AVAILABLE</strong>.</p>
      <button type="button" id="add-rental-btn" class="btn btn-teal">+ Start Rental Lease</button>
    </div>

    <div class="card">
      <div class="table-wrapper" tabindex="0" role="region" aria-label="Rentals table">
        ${rentals.length === 0 ? `<div class="empty-state">No rentals found.</div>` : `
        <table class="data-table">
          <thead>
            <tr>
              <th>ID</th><th>Property</th><th>Tenant</th><th>Monthly Rent</th>
              <th>Start Date</th><th>End Date</th><th>Status</th><th>Actions</th>
            </tr>
          </thead>
          <tbody>
            ${rentals.map((r) => `
              <tr>
                <td data-label="ID">#${esc(r.rentalId)}</td>
                <td data-label="Property">#${esc(r.propertyId)} ${esc(r.propertyType)} — ${esc(r.propertyLocation)}</td>
                <td data-label="Tenant">${esc(r.tenantName)} (${esc(r.tenantPhone)})</td>
                <td data-label="Monthly Rent"><strong>${esc(formatINR(r.monthlyRent))}</strong></td>
                <td data-label="Start Date">${esc(r.startDate)}</td>
                <td data-label="End Date">${esc(r.endDate || 'Ongoing')}</td>
                <td data-label="Status">${badge(r.status)}</td>
                <td data-label="Actions">
                  ${r.status === 'ACTIVE'
                    ? `<button type="button" class="btn btn-danger btn-sm end-rental-btn" data-id="${r.rentalId}">End Lease</button>`
                    : '—'}
                </td>
              </tr>
            `).join('')}
          </tbody>
        </table>`}
      </div>
    </div>
  `;

  document.getElementById('add-rental-btn').addEventListener('click', () => openStartRentalModal(null, renderRentals));
  contentEl.querySelectorAll('.end-rental-btn').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const id = Number(btn.dataset.id);
      const ok = await confirmAction({
        title: 'End Rental Lease',
        message: `End rental lease #${id} today and restore property status to AVAILABLE?`,
        okLabel: 'End Lease'
      });
      if (!ok) return;
      try {
        await apiFetch(`/api/rentals/${id}/end`, {
          method: 'PUT',
          body: JSON.stringify({ endDate: todayISO() })
        });
        showToast('Rental ended and property is now AVAILABLE', 'success');
        await renderRentals();
      } catch (err) {
        showToast(err.message, 'error');
      }
    });
  });
}

async function openStartRentalModal(preselectedPropertyId, onSuccess) {
  const [properties, customers] = await Promise.all([
    apiFetch('/api/properties?listingType=RENT'),
    apiFetch('/api/customers')
  ]);
  const sortedProps = [...properties].sort((a, b) => {
    if (a.status === 'AVAILABLE' && b.status !== 'AVAILABLE') return -1;
    if (a.status !== 'AVAILABLE' && b.status === 'AVAILABLE') return 1;
    return b.propertyId - a.propertyId;
  });
  const propMap = new Map(sortedProps.map((p) => [p.propertyId, p]));
  const firstProp = preselectedPropertyId ? propMap.get(preselectedPropertyId) : sortedProps[0];

  openFormModal({
    title: 'Start Rental Lease',
    html: `
      <form novalidate>
        <div class="field">
          <label for="rn-prop">RENT Property <span aria-hidden="true">*</span></label>
          <select id="rn-prop" name="propertyId" required>
            ${sortedProps.map((p) => `
              <option value="${p.propertyId}" ${preselectedPropertyId === p.propertyId ? 'selected' : ''}>
                #${esc(p.propertyId)} — ${esc(p.type)}, ${esc(p.location)} (${esc(formatINR(p.price))}/mo) [${esc(p.status)}]
              </option>
            `).join('')}
          </select>
        </div>
        <div class="field">
          <label for="rn-tenant">Tenant (Customer) <span aria-hidden="true">*</span></label>
          <select id="rn-tenant" name="tenantId" required>
            ${customers.map((c) => `<option value="${c.customerId}">${esc(c.name)} (${esc(c.phone)})</option>`).join('')}
          </select>
        </div>
        <div class="field-row">
          <div class="field">
            <label for="rn-rent">Monthly Rent (₹) <span aria-hidden="true">*</span></label>
            <input type="number" id="rn-rent" name="monthlyRent" required min="1" step="0.01" value="${esc(firstProp?.price || '')}">
          </div>
          <div class="field">
            <label for="rn-start">Start Date <span aria-hidden="true">*</span></label>
            <input type="date" id="rn-start" name="startDate" required value="${todayISO()}">
          </div>
          <div class="field">
            <label for="rn-end">End Date (optional)</label>
            <input type="date" id="rn-end" name="endDate">
          </div>
        </div>
        <div class="dialog-foot" style="padding-inline:0;background:transparent;border:0;">
          <button type="submit" class="btn btn-teal">Start Lease</button>
        </div>
      </form>
    `,
    onMount: (body) => {
      const selectEl = body.querySelector('#rn-prop');
      const rentEl = body.querySelector('#rn-rent');
      selectEl.addEventListener('change', () => {
        const chosen = propMap.get(Number(selectEl.value));
        if (chosen) rentEl.value = chosen.price;
      });
    },
    onSubmit: async (fd) => {
      const payload = {
        propertyId: Number(fd.get('propertyId')),
        tenantId: Number(fd.get('tenantId')),
        monthlyRent: Number(fd.get('monthlyRent')),
        startDate: fd.get('startDate'),
        endDate: fd.get('endDate') || null
      };
      const created = await apiFetch('/api/rentals', { method: 'POST', body: JSON.stringify(payload) });
      showToast(`Rental #${created.rentalId} started & property marked RENTED`, 'success');
      if (onSuccess) await onSuccess();
    }
  });
}

// ==================== PAYMENTS ====================
async function renderPayments(typeFilter = '') {
  const [payments, balances] = await Promise.all([
    apiFetch('/api/payments' + (typeFilter ? `?type=${encodeURIComponent(typeFilter)}` : '')),
    apiFetch('/api/payments/outstanding')
  ]);

  contentEl.innerHTML = `
    <div class="section-toolbar">
      <div class="btn-group">
        ${['', 'ADVANCE', 'SALE', 'RENT'].map((t) => `
          <button type="button" class="btn btn-sm pay-filter-btn ${typeFilter === t ? 'btn-primary' : 'btn-outline'}" data-type="${t}">
            ${t || 'All Payments'}
          </button>
        `).join('')}
      </div>
      <button type="button" id="add-payment-btn" class="btn btn-teal">+ Record Payment</button>
    </div>

    <div class="card">
      <div class="card-header">
        <h2 id="bal-heading" class="card-title">Outstanding Sale Balances</h2>
      </div>
      <div class="table-wrapper" tabindex="0" role="region" aria-labelledby="bal-heading">
        ${balances.length === 0 ? `<div class="empty-state">No active/completed sale bookings.</div>` : `
        <table class="data-table">
          <thead>
            <tr>
              <th>Booking</th><th>Customer</th><th>Property</th><th>Price</th>
              <th>Paid (Advance + Sale)</th><th>Outstanding Balance</th><th>Status</th>
            </tr>
          </thead>
          <tbody>
            ${balances.map((b) => `
              <tr>
                <td data-label="Booking">#${esc(b.bookingId)}</td>
                <td data-label="Customer">${esc(b.customerName)}</td>
                <td data-label="Property">#${esc(b.propertyId)} ${esc(b.propertyType)} — ${esc(b.propertyLocation)}</td>
                <td data-label="Price">${esc(formatINR(b.propertyPrice))}</td>
                <td data-label="Paid">${esc(formatINR(b.totalPaid))}</td>
                <td data-label="Outstanding">
                  <strong style="color:${Number(b.outstandingBalance) > 0 ? 'var(--accent-hover)' : 'var(--success)'};">
                    ${esc(formatINR(b.outstandingBalance))}
                  </strong>
                </td>
                <td data-label="Status">${badge(b.bookingStatus)}</td>
              </tr>
            `).join('')}
          </tbody>
        </table>`}
      </div>
    </div>

    <div class="card">
      <div class="card-header">
        <h2 id="pay-hist-heading" class="card-title">Payment History (${payments.length})</h2>
      </div>
      <div class="table-wrapper" tabindex="0" role="region" aria-labelledby="pay-hist-heading">
        ${payments.length === 0 ? `<div class="empty-state">No payments recorded for this filter.</div>` : `
        <table class="data-table">
          <thead>
            <tr>
              <th>ID</th><th>Date</th><th>Customer</th><th>Property</th><th>Type</th><th>Amount</th><th>Remarks</th>
            </tr>
          </thead>
          <tbody>
            ${payments.map((p) => `
              <tr>
                <td data-label="ID">#${esc(p.paymentId)}</td>
                <td data-label="Date">${esc(p.paymentDate)}</td>
                <td data-label="Customer">${esc(p.customerName)}</td>
                <td data-label="Property">#${esc(p.propertyId)} ${esc(p.propertyType)} — ${esc(p.propertyLocation)}</td>
                <td data-label="Type">${badge(p.type)}</td>
                <td data-label="Amount"><strong>${esc(formatINR(p.amount))}</strong></td>
                <td data-label="Remarks">${esc(p.remarks || '—')}</td>
              </tr>
            `).join('')}
          </tbody>
        </table>`}
      </div>
    </div>
  `;

  contentEl.querySelectorAll('.pay-filter-btn').forEach((btn) => {
    btn.addEventListener('click', () => renderPayments(btn.dataset.type));
  });
  document.getElementById('add-payment-btn').addEventListener('click', () => openRecordPaymentModal(typeFilter));
}

async function openRecordPaymentModal(typeFilter) {
  const [customers, properties] = await Promise.all([
    apiFetch('/api/customers'),
    apiFetch('/api/properties')
  ]);

  openFormModal({
    title: 'Record Payment',
    html: `
      <form novalidate>
        <div class="field">
          <label for="pm-cust">Customer <span aria-hidden="true">*</span></label>
          <select id="pm-cust" name="customerId" required>
            ${customers.map((c) => `<option value="${c.customerId}">${esc(c.name)} (${esc(c.phone)})</option>`).join('')}
          </select>
        </div>
        <div class="field">
          <label for="pm-prop">Property <span aria-hidden="true">*</span></label>
          <select id="pm-prop" name="propertyId" required>
            ${properties.map((p) => `
              <option value="${p.propertyId}">
                #${esc(p.propertyId)} — ${esc(p.type)}, ${esc(p.location)} [${esc(p.listingType)} • ${esc(p.status)}]
              </option>
            `).join('')}
          </select>
        </div>
        <div id="pm-balance-box" class="balance-callout">Checking balance...</div>
        <div class="field-row">
          <div class="field">
            <label for="pm-type">Payment Type <span aria-hidden="true">*</span></label>
            <select id="pm-type" name="type" required>
              <option value="SALE">SALE</option>
              <option value="ADVANCE">ADVANCE</option>
              <option value="RENT">RENT</option>
            </select>
          </div>
          <div class="field">
            <label for="pm-amt">Amount (₹) <span aria-hidden="true">*</span></label>
            <input type="number" id="pm-amt" name="amount" required min="1" step="0.01">
          </div>
          <div class="field">
            <label for="pm-date">Payment Date <span aria-hidden="true">*</span></label>
            <input type="date" id="pm-date" name="paymentDate" required value="${todayISO()}">
          </div>
        </div>
        <div class="field">
          <label for="pm-rem">Remarks</label>
          <input type="text" id="pm-rem" name="remarks" placeholder="Installment / Month / Reference">
        </div>
        <div class="dialog-foot" style="padding-inline:0;background:transparent;border:0;">
          <button type="submit" class="btn btn-primary">Record Payment</button>
        </div>
      </form>
    `,
    onMount: (body) => {
      const custSel = body.querySelector('#pm-cust');
      const propSel = body.querySelector('#pm-prop');
      const typeSel = body.querySelector('#pm-type');
      const box = body.querySelector('#pm-balance-box');
      const propMap = new Map(properties.map((p) => [p.propertyId, p]));

      const refreshBalance = async () => {
        const cid = Number(custSel.value);
        const pid = Number(propSel.value);
        const prop = propMap.get(pid);
        if (prop) {
          typeSel.value = prop.listingType === 'RENT' ? 'RENT' : 'SALE';
        }
        try {
          const bal = await apiFetch(`/api/payments/outstanding?customerId=${cid}&propertyId=${pid}`);
          box.innerHTML = `
            Property Price: <strong>${esc(formatINR(bal.propertyPrice))}</strong> •
            Paid (Advance+Sale): <strong>${esc(formatINR(bal.totalPaid))}</strong> •
            Outstanding Balance: <strong>${esc(formatINR(bal.outstandingBalance))}</strong>
          `;
        } catch (err) {
          box.textContent = err.message;
        }
      };

      custSel.addEventListener('change', refreshBalance);
      propSel.addEventListener('change', refreshBalance);
      refreshBalance();
    },
    onSubmit: async (fd) => {
      const payload = {
        customerId: Number(fd.get('customerId')),
        propertyId: Number(fd.get('propertyId')),
        type: fd.get('type'),
        amount: Number(fd.get('amount')),
        paymentDate: fd.get('paymentDate'),
        remarks: fd.get('remarks')
      };
      await apiFetch('/api/payments', { method: 'POST', body: JSON.stringify(payload) });
      showToast('Payment recorded successfully', 'success');
      await renderPayments(typeFilter);
    }
  });
}

// ==================== REPORTS ====================
let activeReportTab = 'availability';

async function renderReports() {
  const reportDefs = [
    { key: 'availability', label: 'Property Availability' },
    { key: 'sales', label: 'Sales & Bookings' },
    { key: 'rentals', label: 'Rentals' },
    { key: 'customers', label: 'Customers' },
    { key: 'payments', label: 'Payments' },
    { key: 'outstanding', label: 'Outstanding Balances' },
    { key: 'commissions', label: 'Agent Commissions' }
  ];

  contentEl.innerHTML = `
    <div class="section-toolbar no-print">
      <div class="tabs" role="tablist" aria-label="Report types">
        ${reportDefs.map((r) => `
          <button type="button" role="tab" class="tab-btn report-tab-btn" data-key="${r.key}" aria-selected="${activeReportTab === r.key}">
            ${r.label}
          </button>
        `).join('')}
      </div>
      <div class="btn-group">
        <button type="button" id="export-csv-btn" class="btn btn-teal btn-sm">Export CSV</button>
        <button type="button" id="print-report-btn" class="btn btn-outline btn-sm">Print</button>
      </div>
    </div>
    <div id="report-body"></div>
  `;

  contentEl.querySelectorAll('.report-tab-btn').forEach((btn) => {
    btn.addEventListener('click', () => {
      activeReportTab = btn.dataset.key;
      renderReports();
    });
  });
  document.getElementById('print-report-btn').addEventListener('click', () => window.print());

  await loadActiveReport();
}

async function loadActiveReport() {
  const bodyEl = document.getElementById('report-body');
  bodyEl.innerHTML = `<div class="loading-state"><div class="spinner" aria-hidden="true"></div><p>Generating report...</p></div>`;

  let headers = [];
  let csvRows = [];
  let tableHtml = '';

  if (activeReportTab === 'availability') {
    const rows = await apiFetch('/api/reports/availability');
    headers = ['ID', 'Type', 'Location', 'Listing', 'Price', 'Area', 'Bedrooms', 'Agent', 'Status'];
    csvRows = rows.map((r) => [r.propertyId, r.type, r.location, r.listingType, r.price, r.area, r.bedrooms, r.agentName, r.status]);
    tableHtml = buildReportTable('Property Availability Report', headers, rows.map((r) => [
      `#${esc(r.propertyId)}`, esc(r.type), esc(r.location), badge(r.listingType),
      esc(formatINR(r.price)), `${esc(r.area)} sq.ft`, esc(r.bedrooms), esc(r.agentName), badge(r.status)
    ]));
  } else if (activeReportTab === 'sales') {
    const rows = await apiFetch('/api/reports/sales');
    headers = ['Booking ID', 'Date', 'Property', 'Location', 'Customer', 'Agent', 'Price', 'Total Paid', 'Balance', 'Booking Status', 'Property Status'];
    csvRows = rows.map((r) => [r.bookingId, r.bookingDate, r.propertyType, r.location, r.customerName, r.agentName, r.price, r.totalPaid, r.outstandingBalance, r.bookingStatus, r.propertyStatus]);
    tableHtml = buildReportTable('Sales & Bookings Report', headers, rows.map((r) => [
      `#${esc(r.bookingId)}`, esc(r.bookingDate), esc(r.propertyType), esc(r.location),
      esc(r.customerName), esc(r.agentName), esc(formatINR(r.price)), esc(formatINR(r.totalPaid)),
      esc(formatINR(r.outstandingBalance)), badge(r.bookingStatus), badge(r.propertyStatus)
    ]));
  } else if (activeReportTab === 'rentals') {
    const rows = await apiFetch('/api/reports/rentals');
    headers = ['Rental ID', 'Property', 'Location', 'Tenant', 'Monthly Rent', 'Start Date', 'End Date', 'Rent Paid', 'Status'];
    csvRows = rows.map((r) => [r.rentalId, r.propertyType, r.location, r.tenantName, r.monthlyRent, r.startDate, r.endDate || 'Ongoing', r.totalRentPaid, r.status]);
    tableHtml = buildReportTable('Rentals Report', headers, rows.map((r) => [
      `#${esc(r.rentalId)}`, esc(r.propertyType), esc(r.location), esc(r.tenantName),
      esc(formatINR(r.monthlyRent)), esc(r.startDate), esc(r.endDate || 'Ongoing'),
      esc(formatINR(r.totalRentPaid)), badge(r.status)
    ]));
  } else if (activeReportTab === 'customers') {
    const rows = await apiFetch('/api/reports/customers');
    headers = ['Customer ID', 'Name', 'Phone', 'Email', 'Address', 'Bookings', 'Rentals', 'Total Paid'];
    csvRows = rows.map((r) => [r.customerId, r.name, r.phone, r.email, r.address, r.bookingCount, r.rentalCount, r.totalPaid]);
    tableHtml = buildReportTable('Customer Activity Report', headers, rows.map((r) => [
      `#${esc(r.customerId)}`, `<strong>${esc(r.name)}</strong>`, esc(r.phone), esc(r.email),
      esc(r.address || '—'), esc(r.bookingCount), esc(r.rentalCount), esc(formatINR(r.totalPaid))
    ]));
  } else if (activeReportTab === 'payments') {
    const rows = await apiFetch('/api/reports/payments');
    headers = ['Payment ID', 'Date', 'Customer', 'Property', 'Location', 'Type', 'Amount', 'Remarks'];
    csvRows = rows.map((r) => [r.paymentId, r.paymentDate, r.customerName, r.propertyType, r.propertyLocation, r.type, r.amount, r.remarks]);
    tableHtml = buildReportTable('Payments Report', headers, rows.map((r) => [
      `#${esc(r.paymentId)}`, esc(r.paymentDate), esc(r.customerName), esc(r.propertyType),
      esc(r.propertyLocation), badge(r.type), `<strong>${esc(formatINR(r.amount))}</strong>`, esc(r.remarks || '—')
    ]));
  } else if (activeReportTab === 'outstanding') {
    const rows = await apiFetch('/api/reports/outstanding');
    headers = ['Booking ID', 'Customer', 'Phone', 'Property', 'Location', 'Price', 'Total Paid', 'Outstanding Balance', 'Booking Status'];
    csvRows = rows.map((r) => [r.bookingId, r.customerName, r.customerPhone, r.propertyType, r.propertyLocation, r.propertyPrice, r.totalPaid, r.outstandingBalance, r.bookingStatus]);
    tableHtml = buildReportTable('Outstanding Balances Report', headers, rows.map((r) => [
      `#${esc(r.bookingId)}`, esc(r.customerName), esc(r.customerPhone), esc(r.propertyType),
      esc(r.propertyLocation), esc(formatINR(r.propertyPrice)), esc(formatINR(r.totalPaid)),
      `<strong>${esc(formatINR(r.outstandingBalance))}</strong>`, badge(r.bookingStatus)
    ]));
  } else if (activeReportTab === 'commissions') {
    const rows = await apiFetch('/api/reports/commissions');
    headers = ['Agent ID', 'Agent Name', 'Phone', 'Commission Rate %', 'Assigned Properties', 'Payments Received', 'Total Commission'];
    csvRows = rows.map((r) => [r.agentId, r.name, r.phone, r.commissionRate, r.assignedPropertyCount, r.totalPaymentsReceived, r.totalCommission]);
    tableHtml = buildReportTable('Agent Commission Report', headers, rows.map((r) => [
      `#${esc(r.agentId)}`, `<strong>${esc(r.name)}</strong>`, esc(r.phone), `${esc(r.commissionRate)}%`,
      esc(r.assignedPropertyCount), esc(formatINR(r.totalPaymentsReceived)),
      `<strong style="color:var(--success);">${esc(formatINR(r.totalCommission))}</strong>`
    ]));
  }

  bodyEl.innerHTML = tableHtml;
  const exportBtn = document.getElementById('export-csv-btn');
  exportBtn.onclick = () => {
    exportCsv(`real-estate-${activeReportTab}-${todayISO()}.csv`, headers, csvRows);
    showToast(`Exported ${activeReportTab} report to CSV`, 'success');
  };
}

function buildReportTable(title, headers, htmlRows) {
  return `
    <div class="card">
      <div class="card-header">
        <h2 id="rep-title" class="card-title">${esc(title)} (${htmlRows.length})</h2>
      </div>
      <div class="table-wrapper" tabindex="0" role="region" aria-labelledby="rep-title">
        ${htmlRows.length === 0 ? `<div class="empty-state">No records found for this report.</div>` : `
        <table class="data-table">
          <thead>
            <tr>${headers.map((h) => `<th>${esc(h)}</th>`).join('')}</tr>
          </thead>
          <tbody>
            ${htmlRows.map((cells) => `
              <tr>${cells.map((cell, i) => `<td data-label="${esc(headers[i])}">${cell}</td>`).join('')}</tr>
            `).join('')}
          </tbody>
        </table>`}
      </div>
    </div>
  `;
}

bootstrap();
