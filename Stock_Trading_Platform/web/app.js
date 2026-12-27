const state = {
  stocks: [],
  portfolio: null,
  transactions: [],
  orderType: 'BUY',
  selectedSymbol: 'AAPL',
  autoTickTimer: null
};

const el = (id) => document.getElementById(id);

async function api(path, options = {}) {
  const res = await fetch(path, {
    headers: { 'Content-Type': 'application/json' },
    ...options
  });
  const data = await res.json();
  if (!res.ok) {
    throw new Error(data?.error || `Request failed (${res.status})`);
  }
  return data;
}

async function refreshAll() {
  try {
    const [stocks, portfolio, transactions] = await Promise.all([
      api('/api/market'),
      api('/api/portfolio'),
      api('/api/transactions')
    ]);
    state.stocks = stocks;
    state.portfolio = portfolio;
    state.transactions = transactions;
    renderAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

function renderAll() {
  renderKPIs();
  renderPerformanceChart();
  renderMarketTable();
  renderOrderTicket();
  renderHoldings();
  renderTransactions();
}

function renderKPIs() {
  const p = state.portfolio;
  if (!p) return;
  el('kpiEquity').textContent = fmtMoney(p.totalEquity);
  el('kpiTrader').textContent = `Trader: ${p.name}`;
  el('kpiCash').textContent = fmtMoney(p.cashBalance);
  el('kpiHoldingsVal').textContent = fmtMoney(p.holdingsValue);
  el('kpiPositionsCount').textContent = `${p.holdings.length} active position(s)`;

  const retEl = el('kpiReturn');
  const sign = p.totalReturnAmount >= 0 ? '+' : '';
  retEl.textContent = `${sign}${fmtMoney(p.totalReturnAmount)}`;
  retEl.className = `kpi-value ${p.totalReturnAmount >= 0 ? 'pos' : 'neg'}`;
  el('kpiReturnPct').textContent = `${sign}${p.totalReturnPercent.toFixed(2)}% all-time`;
}

function renderPerformanceChart() {
  const snaps = state.portfolio?.performanceHistory || [];
  el('snapCount').textContent = `${snaps.length} snapshot(s)`;
  const svg = el('perfChart');
  if (snaps.length === 0) {
    svg.innerHTML = '';
    return;
  }

  const w = 700;
  const h = 200;
  const pad = 16;
  const values = snaps.map((s) => s.totalValue);
  let minVal = Math.min(...values);
  let maxVal = Math.max(...values);
  if (maxVal === minVal) {
    minVal -= 50;
    maxVal += 50;
  }

  const points = snaps.map((s, idx) => {
    const x = snaps.length === 1
      ? w / 2
      : pad + (idx / (snaps.length - 1)) * (w - pad * 2);
    const y = h - pad - ((s.totalValue - minVal) / (maxVal - minVal)) * (h - pad * 2);
    return { x, y, val: s.totalValue, label: s.label };
  });

  const isGain = values[values.length - 1] >= values[0];
  const stroke = isGain ? '#10b981' : '#f43f5e';
  const polyPoints = points.map((p) => `${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(' ');
  const areaPoints = `${points[0].x.toFixed(1)},${h - pad} ${polyPoints} ${points[points.length - 1].x.toFixed(1)},${h - pad}`;

  svg.innerHTML = `
    <defs>
      <linearGradient id="perfGrad" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${stroke}" stop-opacity="0.32" />
        <stop offset="100%" stop-color="${stroke}" stop-opacity="0.0" />
      </linearGradient>
    </defs>
    <polygon points="${areaPoints}" fill="url(#perfGrad)" />
    <polyline points="${polyPoints}" fill="none" stroke="${stroke}" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round" />
    ${points.map((p) => `<circle cx="${p.x.toFixed(1)}" cy="${p.y.toFixed(1)}" r="3.2" fill="${stroke}" />`).join('')}
  `;
}

function renderMarketTable() {
  const tbody = el('marketBody');
  tbody.innerHTML = state.stocks.map((st) => {
    const isUp = st.changeAmount >= 0;
    const cls = isUp ? 'pos' : 'neg';
    const sign = isUp ? '+' : '';
    return `
      <tr onclick="selectSymbol('${st.symbol}')">
        <td>
          <div class="sym-title">${st.symbol}</div>
          <div class="sym-sub">${st.companyName} · ${st.sector}</div>
        </td>
        <td><strong>$${st.currentPrice.toFixed(2)}</strong></td>
        <td class="${cls}">${sign}${st.changeAmount.toFixed(2)} (${sign}${st.changePercent.toFixed(2)}%)</td>
        <td class="sym-sub">$${st.dayLow.toFixed(2)} – $${st.dayHigh.toFixed(2)}</td>
        <td>${renderSparkline(st.history, isUp ? '#10b981' : '#f43f5e')}</td>
        <td>
          <button class="btn btn-sm btn-ghost" onclick="event.stopPropagation(); selectSymbol('${st.symbol}')">Trade</button>
        </td>
      </tr>
    `;
  }).join('');
}

function renderSparkline(history, color) {
  if (!history || history.length < 2) return '';
  const w = 78;
  const h = 24;
  const min = Math.min(...history);
  const max = Math.max(...history);
  const span = max - min || 1;
  const pts = history.map((v, i) => {
    const x = (i / (history.length - 1)) * w;
    const y = h - 3 - ((v - min) / span) * (h - 6);
    return `${x.toFixed(1)},${y.toFixed(1)}`;
  }).join(' ');
  return `<svg width="${w}" height="${h}" viewBox="0 0 ${w} ${h}"><polyline points="${pts}" fill="none" stroke="${color}" stroke-width="2" /></svg>`;
}

function renderOrderTicket() {
  const select = el('orderSymbol');
  if (select.options.length !== state.stocks.length) {
    select.innerHTML = state.stocks.map((s) => `<option value="${s.symbol}">${s.symbol} — ${s.companyName}</option>`).join('');
  }
  select.value = state.selectedSymbol;

  const stock = state.stocks.find((s) => s.symbol === state.selectedSymbol) || state.stocks[0];
  if (!stock) return;

  const shares = Math.max(0, parseInt(el('orderShares').value || '0', 10));
  el('orderPrice').textContent = `$${stock.currentPrice.toFixed(2)}`;
  el('orderTotal').textContent = fmtMoney(shares * stock.currentPrice);

  if (state.orderType === 'BUY') {
    const maxBuy = Math.floor((state.portfolio?.cashBalance || 0) / stock.currentPrice);
    el('orderCapacity').textContent = `Max Buy: ${maxBuy} shares`;
    el('submitOrderBtn').textContent = `Place BUY Order (${stock.symbol})`;
    el('submitOrderBtn').classList.remove('sell-mode');
  } else {
    const owned = state.portfolio?.holdings.find((h) => h.symbol === stock.symbol)?.shares || 0;
    el('orderCapacity').textContent = `Owned: ${owned} shares`;
    el('submitOrderBtn').textContent = `Place SELL Order (${stock.symbol})`;
    el('submitOrderBtn').classList.add('sell-mode');
  }
}

function renderHoldings() {
  const holdings = state.portfolio?.holdings || [];
  const box = el('holdingsList');
  if (holdings.length === 0) {
    box.innerHTML = '<div class="empty-msg">No stocks owned yet. Buy shares from the Order Ticket!</div>';
    return;
  }
  box.innerHTML = holdings.map((h) => {
    const cls = h.unrealizedPnl >= 0 ? 'pos' : 'neg';
    const sign = h.unrealizedPnl >= 0 ? '+' : '';
    return `
      <div class="stack-item">
        <div>
          <div class="sym-title">${h.symbol} · ${h.shares} sh</div>
          <div class="sym-sub">Avg $${h.averageCost.toFixed(2)} · Now $${h.currentPrice.toFixed(2)}</div>
        </div>
        <div style="text-align:right">
          <div><strong>${fmtMoney(h.marketValue)}</strong></div>
          <div class="${cls}" style="font-size:0.76rem">${sign}${fmtMoney(h.unrealizedPnl)} (${sign}${h.unrealizedPnlPct.toFixed(2)}%)</div>
        </div>
      </div>
    `;
  }).join('');
}

function renderTransactions() {
  const box = el('txList');
  if (state.transactions.length === 0) {
    box.innerHTML = '<div class="empty-msg">No transactions recorded yet.</div>';
    return;
  }
  box.innerHTML = state.transactions.map((tx) => {
    const cls = tx.type === 'BUY' ? 'pos' : 'neg';
    return `
      <div class="stack-item">
        <div>
          <div><span class="${cls}">${tx.type}</span> <strong>${tx.shares} ${tx.symbol}</strong> @ $${tx.pricePerShare.toFixed(2)}</div>
          <div class="sym-sub">${tx.id} · ${tx.timestamp}</div>
        </div>
        <strong>${fmtMoney(tx.totalAmount)}</strong>
      </div>
    `;
  }).join('');
}

window.selectSymbol = function (sym) {
  state.selectedSymbol = sym;
  renderOrderTicket();
};

function fmtMoney(n) {
  const abs = Math.abs(n).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  return (n < 0 ? '-$' : '$') + abs;
}

function showToast(msg, isError = false) {
  const div = document.createElement('div');
  div.className = `toast${isError ? ' error' : ''}`;
  div.textContent = msg;
  el('toastContainer').appendChild(div);
  setTimeout(() => div.remove(), 3200);
}

// Event Listeners
el('tabBuy').addEventListener('click', () => {
  state.orderType = 'BUY';
  el('tabBuy').classList.add('active');
  el('tabSell').classList.remove('active');
  renderOrderTicket();
});

el('tabSell').addEventListener('click', () => {
  state.orderType = 'SELL';
  el('tabSell').classList.add('active');
  el('tabBuy').classList.remove('active');
  renderOrderTicket();
});

el('orderSymbol').addEventListener('change', (e) => {
  state.selectedSymbol = e.target.value;
  renderOrderTicket();
});

el('orderShares').addEventListener('input', renderOrderTicket);

el('orderForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const shares = parseInt(el('orderShares').value, 10);
  try {
    const tx = await api('/api/trade', {
      method: 'POST',
      body: JSON.stringify({ type: state.orderType, symbol: state.selectedSymbol, shares })
    });
    showToast(`${tx.type} ${tx.shares} ${tx.symbol} @ $${tx.pricePerShare.toFixed(2)}`);
    await refreshAll();
  } catch (err) {
    showToast(err.message, true);
  }
});

el('tickBtn').addEventListener('click', async () => {
  await api('/api/market/tick', { method: 'POST' });
  await refreshAll();
});

el('autoTickBtn').addEventListener('click', () => {
  if (state.autoTickTimer) {
    clearInterval(state.autoTickTimer);
    state.autoTickTimer = null;
    el('autoTickBtn').textContent = '▶ Auto-Tick: OFF';
  } else {
    state.autoTickTimer = setInterval(async () => {
      await api('/api/market/tick', { method: 'POST' });
      await refreshAll();
    }, 3000);
    el('autoTickBtn').textContent = '⏸ Auto-Tick: ON';
  }
});

el('resetBtn').addEventListener('click', async () => {
  if (!confirm('Reset portfolio to $10,000.00 cash and clear holdings?')) return;
  await api('/api/portfolio/reset', { method: 'POST' });
  showToast('Portfolio reset to $10,000.00');
  await refreshAll();
});

el('viewHoldingsBtn').addEventListener('click', () => {
  el('viewHoldingsBtn').classList.add('active');
  el('viewTxBtn').classList.remove('active');
  el('holdingsView').hidden = false;
  el('txView').hidden = true;
});

el('viewTxBtn').addEventListener('click', () => {
  el('viewTxBtn').classList.add('active');
  el('viewHoldingsBtn').classList.remove('active');
  el('txView').hidden = false;
  el('holdingsView').hidden = true;
});

el('themeBtn').addEventListener('click', () => {
  const root = document.documentElement;
  const next = root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
  root.setAttribute('data-theme', next);
  el('themeBtn').textContent = next === 'dark' ? '☀️ Theme' : '🌙 Theme';
});

refreshAll();
