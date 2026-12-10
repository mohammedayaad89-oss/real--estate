// API client, formatting, dialog helpers, and toast notifications

const inrFormatter = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  maximumFractionDigits: 0
});

export function formatINR(value) {
  const n = Number(value ?? 0);
  return Number.isFinite(n) ? inrFormatter.format(n) : '₹0';
}

export function esc(value) {
  if (value === null || value === undefined) return '';
  return String(value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export function todayISO() {
  return new Date().toISOString().slice(0, 10);
}

export function badge(value) {
  const clean = String(value || '').trim();
  const cls = 'badge-' + clean.toLowerCase();
  return `<span class="badge ${esc(cls)}">${esc(clean.replace(/_/g, ' '))}</span>`;
}

export async function apiFetch(url, options = {}) {
  const opts = {
    credentials: 'same-origin',
    ...options,
    headers: {
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...(options.headers || {})
    }
  };
  const res = await fetch(url, opts);
  if (res.status === 401) {
    window.location.href = '/login.html';
    throw new Error('Session expired. Redirecting to login...');
  }
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

export function showToast(message, type = 'info') {
  const container = document.getElementById('toast-container');
  const toast = document.createElement('div');
  toast.className = `toast ${type === 'error' ? 'toast-error' : type === 'success' ? 'toast-success' : ''}`;
  toast.setAttribute('role', 'status');

  const span = document.createElement('span');
  span.textContent = message;

  const closeBtn = document.createElement('button');
  closeBtn.type = 'button';
  closeBtn.className = 'btn btn-sm';
  closeBtn.style.cssText = 'min-height:28px;padding:2px 8px;background:rgba(255,255,255,0.18);color:#fff;';
  closeBtn.textContent = '×';
  closeBtn.setAttribute('aria-label', 'Dismiss notification');
  closeBtn.addEventListener('click', () => toast.remove());

  toast.append(span, closeBtn);
  container.append(toast);
  if (typeof container.showPopover === 'function') {
    try {
      if (container.matches(':popover-open')) container.hidePopover();
      container.showPopover();
    } catch (_) {
      // fallback to fixed positioning
    }
  }
  setTimeout(() => {
    toast.remove();
    if (container.children.length === 0 && typeof container.hidePopover === 'function') {
      try {
        if (container.matches(':popover-open')) container.hidePopover();
      } catch (_) {}
    }
  }, 4500);
}

export function initDialogBehavior(dialog) {
  dialog.addEventListener('close', () => {
    dialog.returnValue = '';
  });

  if (!('closedBy' in HTMLDialogElement.prototype)) {
    dialog.addEventListener('click', (event) => {
      if (event.target !== dialog) return;
      const rect = dialog.getBoundingClientRect();
      const inside =
        rect.top <= event.clientY &&
        event.clientY <= rect.top + rect.height &&
        rect.left <= event.clientX &&
        event.clientX <= rect.left + rect.width;
      if (!inside) {
        dialog.close();
      }
    });
  }
}

export function openFormModal({ title, html, wide = false, onMount, onSubmit }) {
  const dialog = document.getElementById('form-dialog');
  const titleEl = document.getElementById('form-dialog-title');
  const bodyEl = document.getElementById('form-dialog-body');

  titleEl.textContent = title;
  dialog.classList.toggle('dialog-wide', Boolean(wide));
  bodyEl.innerHTML = `<div id="modal-error-banner" class="alert-banner" role="alert" hidden></div>` + html;
  dialog.showModal();

  const modalAlert = bodyEl.querySelector('#modal-error-banner');
  const form = bodyEl.querySelector('form');
  if (onMount) {
    onMount(bodyEl, form, dialog);
  }

  if (form && onSubmit) {
    form.querySelectorAll('input, select, textarea').forEach((el) => {
      el.setAttribute('aria-invalid', 'false');
      el.addEventListener('blur', () => {
        if (!CSS.supports('selector(:user-invalid)')) {
          el.classList.toggle('user-invalid-fallback', !el.validity.valid);
        }
        el.setAttribute('aria-invalid', String(!el.validity.valid && (el.matches(':user-invalid') || el.classList.contains('user-invalid-fallback'))));
      });
    });

    form.addEventListener('submit', async (e) => {
      e.preventDefault();
      modalAlert.hidden = true;
      modalAlert.textContent = '';

      if (!form.checkValidity()) {
        form.querySelectorAll('input, select, textarea').forEach((el) => {
          if (!el.validity.valid) {
            el.classList.add('user-invalid-fallback');
            el.setAttribute('aria-invalid', 'true');
          }
        });
        form.querySelector(':invalid')?.focus();
        return;
      }

      const submitBtn = form.querySelector('button[type="submit"]');
      const originalText = submitBtn ? submitBtn.textContent : '';
      if (submitBtn) {
        submitBtn.disabled = true;
        submitBtn.textContent = 'Saving...';
      }
      try {
        await onSubmit(new FormData(form), form, dialog);
        dialog.close();
      } catch (err) {
        modalAlert.textContent = err.message;
        modalAlert.hidden = false;
        showToast(err.message, 'error');
      } finally {
        if (submitBtn) {
          submitBtn.disabled = false;
          submitBtn.textContent = originalText;
        }
      }
    });
  }
}

export function confirmAction({ title, message, okLabel = 'Confirm', okClass = 'btn-danger' }) {
  return new Promise((resolve) => {
    const dialog = document.getElementById('confirm-dialog');
    const titleEl = document.getElementById('confirm-dialog-title');
    const msgEl = document.getElementById('confirm-dialog-message');
    const okBtn = document.getElementById('confirm-dialog-ok');

    titleEl.textContent = title;
    msgEl.textContent = message;
    okBtn.textContent = okLabel;
    okBtn.className = `btn ${okClass}`;

    const onClose = () => {
      const confirmed = dialog.returnValue === 'confirm';
      dialog.removeEventListener('close', onClose);
      resolve(confirmed);
    };
    dialog.addEventListener('close', onClose);
    dialog.showModal();
  });
}

export function exportCsv(filename, headers, rows) {
  const escapeCell = (v) => {
    const str = v === null || v === undefined ? '' : String(v);
    if (/[",\n\r]/.test(str)) {
      return '"' + str.replace(/"/g, '""') + '"';
    }
    return str;
  };
  const lines = [
    headers.map(escapeCell).join(','),
    ...rows.map((r) => r.map(escapeCell).join(','))
  ];
  const blob = new Blob([lines.join('\r\n')], { type: 'text/csv;charset=utf-8;' });
  const link = document.createElement('a');
  link.href = URL.createObjectURL(blob);
  link.download = filename;
  document.body.append(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(link.href);
}
