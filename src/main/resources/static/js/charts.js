// Lightweight HTML5 Canvas charts (zero external dependencies)

export function drawStatusDonutChart(canvas, statusCounts) {
  if (!canvas) return;
  const ctx = canvas.getContext('2d');
  const dpr = window.devicePixelRatio || 1;
  const w = 360;
  const h = 230;
  canvas.width = w * dpr;
  canvas.height = h * dpr;
  canvas.style.width = w + 'px';
  canvas.style.height = h + 'px';
  ctx.scale(dpr, dpr);
  ctx.clearRect(0, 0, w, h);

  const items = [
    { label: 'Available', value: statusCounts.AVAILABLE || 0, color: '#047857' },
    { label: 'Booked', value: statusCounts.BOOKED || 0, color: '#d97706' },
    { label: 'Sold', value: statusCounts.SOLD || 0, color: '#1d4ed8' },
    { label: 'Rented', value: statusCounts.RENTED || 0, color: '#0d7a78' }
  ];

  const total = items.reduce((sum, i) => sum + i.value, 0);
  const cx = 105;
  const cy = 115;
  const radius = 78;
  const innerRadius = 46;

  if (total === 0) {
    ctx.fillStyle = '#94a3b8';
    ctx.font = '14px system-ui, sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText('No property data', w / 2, h / 2);
    return;
  }

  let startAngle = -Math.PI / 2;
  for (const item of items) {
    if (item.value <= 0) continue;
    const slice = (item.value / total) * Math.PI * 2;
    ctx.beginPath();
    ctx.arc(cx, cy, radius, startAngle, startAngle + slice);
    ctx.arc(cx, cy, innerRadius, startAngle + slice, startAngle, true);
    ctx.closePath();
    ctx.fillStyle = item.color;
    ctx.fill();
    startAngle += slice;
  }

  // Center text
  ctx.fillStyle = '#0f172a';
  ctx.font = 'bold 22px system-ui, sans-serif';
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.fillText(String(total), cx, cy - 6);
  ctx.fillStyle = '#64748b';
  ctx.font = '12px system-ui, sans-serif';
  ctx.fillText('Properties', cx, cy + 14);

  // Legend
  let ly = 56;
  ctx.textAlign = 'left';
  ctx.textBaseline = 'middle';
  for (const item of items) {
    ctx.fillStyle = item.color;
    ctx.fillRect(212, ly - 6, 12, 12);
    ctx.fillStyle = '#1e293b';
    ctx.font = '600 13px system-ui, sans-serif';
    ctx.fillText(`${item.label}: ${item.value}`, 232, ly);
    ly += 34;
  }
}

export function drawRevenueBarChart(canvas, paymentsByType) {
  if (!canvas) return;
  const ctx = canvas.getContext('2d');
  const dpr = window.devicePixelRatio || 1;
  const w = 380;
  const h = 230;
  canvas.width = w * dpr;
  canvas.height = h * dpr;
  canvas.style.width = w + 'px';
  canvas.style.height = h + 'px';
  ctx.scale(dpr, dpr);
  ctx.clearRect(0, 0, w, h);

  const map = {};
  for (const row of paymentsByType || []) {
    map[row.type] = Number(row.total || 0);
  }
  const bars = [
    { label: 'Advance', value: map.ADVANCE || 0, color: '#d97706' },
    { label: 'Sale', value: map.SALE || 0, color: '#0f3d5e' },
    { label: 'Rent', value: map.RENT || 0, color: '#0d7a78' }
  ];

  const maxVal = Math.max(...bars.map((b) => b.value), 1);
  const padLeft = 58;
  const padBottom = 38;
  const padTop = 24;
  const chartW = w - padLeft - 24;
  const chartH = h - padTop - padBottom;

  // Baseline & gridlines
  ctx.strokeStyle = '#e2e8f0';
  ctx.lineWidth = 1;
  ctx.fillStyle = '#64748b';
  ctx.font = '11px system-ui, sans-serif';
  ctx.textAlign = 'right';
  ctx.textBaseline = 'middle';

  for (let i = 0; i <= 3; i++) {
    const y = padTop + chartH - (chartH * i) / 3;
    ctx.beginPath();
    ctx.moveTo(padLeft, y);
    ctx.lineTo(w - 16, y);
    ctx.stroke();

    const tickVal = (maxVal * i) / 3;
    const label = tickVal >= 100000
      ? (tickVal / 100000).toFixed(1) + 'L'
      : Math.round(tickVal / 1000) + 'k';
    ctx.fillText('₹' + label, padLeft - 6, y);
  }

  const slotW = chartW / bars.length;
  const barW = Math.min(54, slotW * 0.55);

  bars.forEach((b, idx) => {
    const barH = (b.value / maxVal) * chartH;
    const x = padLeft + idx * slotW + (slotW - barW) / 2;
    const y = padTop + chartH - barH;

    ctx.fillStyle = b.color;
    ctx.fillRect(x, y, barW, Math.max(barH, 2));

    ctx.fillStyle = '#0f172a';
    ctx.font = '600 12px system-ui, sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(b.label, x + barW / 2, padTop + chartH + 18);

    const shortAmt = b.value >= 100000
      ? '₹' + (b.value / 100000).toFixed(1) + 'L'
      : '₹' + Math.round(b.value / 1000) + 'k';
    ctx.fillStyle = '#334155';
    ctx.font = '11px system-ui, sans-serif';
    ctx.fillText(shortAmt, x + barW / 2, Math.max(y - 9, 10));
  });
}
