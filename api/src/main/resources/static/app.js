'use strict';
/*
 * Interfaz de Mini Calypso. No tiene logica de negocio: todo lo calcula el
 * backend Java (core + extensiones del banco) y esta pagina lo muestra por la API.
 * Los datos se insertan siempre como texto (nunca como HTML).
 */
const API = '/api';
const state = { selected: null, lastEod: null, ref: null, busy: false };
const $ = (id) => document.getElementById(id);
const NF2 = new Intl.NumberFormat('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const NFP = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 4 });
const money = (v) => NF2.format(Number(v));
const qty = (v) => NFP.format(Number(v));
const date = (s) => (s ? s.split('-').reverse().join('/') : '');
const ACTION_LABEL = { VERIFY: 'Verificar', CANCEL: 'Cancelar', AMEND: 'Corregir' };
const DEFAULTS = { Bond: ['100000', '98.50'], 'USD/ARS': ['10000', '1450'], 'EUR/ARS': ['10000', '1580'], 'EUR/USD': ['10000', '1.09'] };

// ---------- utilidades de DOM ----------

function el(tag, props, ...children) {
  const e = document.createElement(tag);
  if (props) {
    for (const [k, v] of Object.entries(props)) {
      if (v == null || v === false) continue;
      if (k === 'class') e.className = v;
      else if (k === 'text') e.textContent = v;
      else if (k.startsWith('on')) e.addEventListener(k.slice(2), v);
      else e.setAttribute(k, v === true ? '' : String(v));
    }
  }
  for (const c of children.flat(Infinity)) {
    if (c == null || c === false) continue;
    e.append(c instanceof Node ? c : document.createTextNode(String(c)));
  }
  return e;
}

const chip = (text, cls) => el('span', { class: 'chip s-' + (cls || text), text });
const td = (content, cls) => el('td', { class: cls }, content);

function table(cols, rows, opts = {}) {
  if (!rows.length) return el('p', { class: 'empty', text: opts.empty || 'Sin datos todavía.' });
  return el('div', { class: 'tbl' + (opts.scroll ? ' scroll' : '') },
    el('table', null,
      el('thead', null, el('tr', null, cols.map((c) => el('th', { class: c.endsWith(' >') ? 'r' : null, text: c.replace(' >', '') })))),
      el('tbody', null, rows)));
}

function head(eyebrow, title, text) {
  return el('div', { class: 'head' }, el('div', null, el('span', { class: 'eyebrow', text: eyebrow }), el('h1', { text: title }),
    text ? el('p', { text }) : null));
}

// ---------- API ----------

async function api(path, opts = {}) {
  const init = { method: opts.method || 'GET', headers: { Accept: 'application/json' } };
  if (init.method === 'POST') {
    init.headers['Content-Type'] = 'application/json';
    init.body = JSON.stringify(opts.body || {});
  }
  let res;
  try {
    res = await fetch(API + path, init);
  } catch (e) {
    setApi('bad');
    throw new Error('No hay conexión con el backend.');
  }
  setApi('ok');
  const data = await res.json().catch(() => null);
  if (!res.ok) throw new Error((data && data.detail) || 'Error ' + res.status);
  return data;
}

function setApi(kind) {
  const s = $('api-state');
  s.textContent = kind === 'ok' ? 'conectado' : kind === 'bad' ? 'sin conexión' : 'conectando';
  s.className = 'state ' + kind;
}

function flash(text, kind) {
  const f = $('flash');
  f.textContent = text;
  f.className = 'flash ' + (kind || 'info');
  f.hidden = false;
}

async function act(fn) {
  if (state.busy) return;
  state.busy = true;
  document.querySelectorAll('button').forEach((b) => { b.disabled = true; });
  try {
    await fn();
  } catch (e) {
    flash(e.message, 'bad');
  } finally {
    state.busy = false;
    await render();
  }
}

function showResult(r, okText) {
  const msgs = r.messages && r.messages.length ? '\n' + r.messages.join('\n') : '';
  const notice = r.notice ? r.notice + '\n' : '';
  if (r.accepted) flash(notice + okText(r.trade) + msgs, 'ok');
  else flash(notice + 'No pasó el workflow:' + msgs, 'bad');
}

// ---------- acciones ----------

function doAction(id, action) {
  if (action === 'AMEND') {
    state.selected = id;
    state.amend = true;
    render();
    return;
  }
  act(async () => {
    const r = await api('/trades/' + id + '/actions/' + action, { method: 'POST' });
    showResult(r, (t) => 'Trade ' + t.id + ': ahora está ' + t.status + '.');
    state.selected = id;
  });
}

function actionButtons(t) {
  return el('div', { class: 'actions' }, t.actions.map((a) => el('button', {
    class: 'btn sm' + (a === 'CANCEL' ? ' danger' : a === 'VERIFY' ? ' primary' : ''), type: 'button', text: ACTION_LABEL[a] || a,
    onclick: (ev) => { ev.stopPropagation(); doAction(t.id, a); },
  })));
}

// ---------- pantallas ----------

// ---------- recorrido de una operacion ----------

const ICON_PATHS = {
  clientes: 'M16 19v-1a4 4 0 0 0-4-4H7a4 4 0 0 0-4 4v1M9.5 10a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM21 19v-1a4 4 0 0 0-3-3.9M15.5 3.2a3.5 3.5 0 0 1 0 6.6',
  operar: 'M12 5v14M5 12h14',
  check: 'M5 12.5l4.5 4.5L19 7.5',
  send: 'M21 3L10 14M21 3l-7 18-4-7-7-4z',
  cierre: 'M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z',
  contable: 'M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2zM4 19V5M9 8h6',
  arrow: 'M5 12h14M13 6l6 6-6 6',
};

function icon(name) {
  const NS = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(NS, 'svg');
  svg.setAttribute('viewBox', '0 0 24 24');
  svg.setAttribute('class', 'ico');
  svg.setAttribute('aria-hidden', 'true');
  const path = document.createElementNS(NS, 'path');
  path.setAttribute('d', ICON_PATHS[name]);
  svg.append(path);
  return svg;
}

/** Las seis etapas, con contadores reales del backend. */
function stages(d) {
  return [
    { name: 'El cliente pide', icon: 'clientes', count: d.ref.counterparties.length, who: 'Oficial de cuenta',
      calypso: 'LegalEntity', tab: '#operaciones', go: 'Cargar una operación',
      text: 'La pyme le cuenta su necesidad al banco: pagar un proveedor en dólares, cobrar una exportación, invertir en un bono. Cada cliente es una contraparte registrada en los datos de referencia.' },
    { name: 'Se carga la operación', icon: 'operar', count: d.status.trades, who: 'Front office (la mesa)',
      calypso: 'Trade + Product · NEW', tab: '#operaciones', go: 'Ver operaciones',
      text: 'Se registra un trade con producto, contraparte, libro, cantidad, precio y fechas. La acción NEW corre las reglas de alta y, si pasan, queda en PENDING. Todavía no mueve plata.' },
    { name: 'Se controla', icon: 'check', count: d.status.pending, who: 'Back office',
      calypso: 'Workflow · VERIFY · CheckLimit', tab: '#operaciones', go: 'Ver pendientes',
      text: 'Al verificar corren las reglas del workflow. CheckLimit es la regla del banco que reemplaza a la del core: si la exposición con el cliente supera el límite, el trade queda en PENDING con el motivo.' },
    { name: 'Se arman los pagos', icon: 'send', count: d.status.pendingTransfers, who: 'Back office',
      calypso: 'TransferEngine · Transfer', tab: '#backoffice', go: 'Ver transferencias',
      text: 'Cuando el trade pasa a VERIFIED se publica un evento. El TransferEngine lo escucha y genera solo las transferencias de efectivo y de títulos con su fecha valor.' },
    { name: 'Cierre del día', icon: 'cierre', count: d.config.scheduledTasks.length, who: 'Operaciones',
      calypso: 'ScheduledTask · ' + d.config.scheduledTasks.join(', '), tab: '#backoffice', go: 'Ir al cierre',
      text: 'Cada noche corren las tareas configuradas: se liquidan los pagos del día, se calculan las posiciones y se genera el reporte CSV del banco. Después la fecha del sistema pasa al día hábil siguiente.' },
    { name: 'Contabilidad', icon: 'contable', count: d.status.postings, who: 'Contabilidad',
      calypso: 'AccountingEngine · Posting', tab: '#contabilidad', go: 'Ver asientos',
      text: 'Cada evento pasa por las reglas contables: la del core registra el compromiso y la liquidación; la del banco agrega el interés corrido de los bonos. Un trade cancelado no se borra: se revierte.' },
  ];
}

function journeyCard(d) {
  const list = stages(d);
  const i = Math.min(state.stage || 0, list.length - 1);
  const s = list[i];
  const card = el('section', { class: 'card', id: 'flow' },
    el('h2', { text: 'El recorrido de una operación' }),
    el('div', { class: 'pipe' }, list.map((x, n) => el('button', {
      type: 'button', class: 'pstage', 'aria-pressed': String(n === i),
      onclick: () => { state.stage = n; card.replaceWith(journeyCard(d)); },
    }, el('span', { class: 'dotc' }, icon(x.icon), el('span', { class: 'bd', text: String(x.count) })), el('b', { text: x.name })))),
    el('div', { class: 'pinfo' },
      el('div', { class: 'pinfo-text' },
        el('div', { class: 'row' }, el('b', { text: (i + 1) + '. ' + s.name }), el('span', { class: 'chip', text: s.who }),
          el('span', { class: 'chip s-calypso', text: s.calypso })),
        el('p', { class: 'small', text: s.text })),
      el('a', { class: 'btn primary sm', href: s.tab }, s.go, icon('arrow'))));
  return card;
}

async function inicio(status) {
  const [trades, ref, config] = await Promise.all([api('/trades'), state.ref ? state.ref : api('/reference'), api('/config')]);
  state.ref = ref;
  const pending = trades.filter((t) => t.status === 'PENDING');
  return [
    head('Resumen del día · ' + date(status.valDate), 'Book Pymes',
      'Cada operación pasa por el workflow del core, las reglas del banco y los engines de transferencias y contabilidad. Todo lo calcula el backend en Java.'),
    el('section', { class: 'tiles' },
      tile(status.trades, 'Operaciones', '#operaciones'),
      tile(status.pending, 'Esperan control', '#operaciones', status.pending > 0),
      tile(status.verified, 'Verificadas', '#operaciones'),
      tile(status.pendingTransfers, 'Pagos por liquidar', '#backoffice'),
      tile(status.postings, 'Asientos', '#contabilidad'),
      tile(status.events, 'Eventos publicados', '#eventos')),
    journeyCard({ status, ref, config }),
    el('section', { class: 'card' },
      el('h2', { text: 'Pendientes de control' }),
      table(['Trade', 'Producto', 'Contraparte', 'Importe >', ''], pending.map((t) => el('tr', null,
        td(String(t.id), 'num'), td(t.productType + ' ' + t.productKey), td(t.counterparty),
        td(t.currency + ' ' + money(t.cashAmount), 'r num'), td(actionButtons(t)))), { empty: 'No hay operaciones pendientes.' })),
  ];
}

function tile(value, label, href, warn) {
  return el('a', { class: 'tile' + (warn ? ' warn' : ''), href }, el('b', { text: String(value) }), el('span', { text: label }));
}

async function operaciones() {
  if (!state.ref) state.ref = await api('/reference');
  const trades = await api('/trades');
  const nodes = [head('Front y back office', 'Operaciones',
    'Cargá una operación y aplicale acciones de workflow. Probá una compra grande de dólares: la regla de límites del banco la frena.')];
  nodes.push(tradeForm(state.ref));
  if (state.selected && trades.some((t) => t.id === state.selected)) nodes.push(await tradeDetail(state.selected));
  nodes.push(el('section', { class: 'card' }, el('h2', { text: 'Trades' }),
    table(['Id', 'Estado', 'Producto', 'Contraparte', 'Sentido', 'Cantidad >', 'Precio >', 'Importe >', 'Acciones'],
      trades.slice().reverse().map((t) => el('tr', {
        class: 'click' + (t.id === state.selected ? ' sel' : ''), tabindex: 0,
        onclick: () => { state.selected = t.id; state.amend = false; render(); },
        onkeydown: (ev) => { if (ev.key === 'Enter') { state.selected = t.id; render(); } },
      },
      td(String(t.id), 'num'), td(chip(t.status)), td(t.productType + ' ' + t.productKey, 'nowrap'),
      td(t.counterparty), td(t.direction), td(qty(t.quantity), 'r num'), td(qty(t.price), 'r num'),
      td(t.currency + ' ' + money(t.cashAmount), 'r num'), td(actionButtons(t)))),
      { scroll: true })));
  return nodes;
}

function tradeForm(ref) {
  const product = el('select', { name: 'product', 'aria-label': 'Producto' },
    ref.products.map((p, i) => el('option', { value: String(i), text: (p.type === 'Bond' ? 'Bono ' : '') + p.label + ' (' + p.key + ')' })));
  const cpty = el('select', { name: 'counterparty' }, ref.counterparties.map((c) => el('option', { value: c.code, text: c.name })));
  const book = el('select', { name: 'book' }, ref.books.map((b) => el('option', { value: b.name, text: b.name })));
  const dir = el('select', { name: 'direction' }, el('option', { value: 'BUY', text: 'Compra (BUY)' }), el('option', { value: 'SELL', text: 'Venta (SELL)' }));
  const quantity = el('input', { name: 'quantity', class: 'num', inputmode: 'decimal', required: true });
  const price = el('input', { name: 'price', class: 'num', inputmode: 'decimal', required: true });
  const priceLabel = el('span');
  const quantityLabel = el('span');
  function syncDefaults() {
    const p = ref.products[Number(product.value)];
    const d = DEFAULTS[p.type === 'Bond' ? 'Bond' : p.key] || ['1000', '1'];
    quantity.value = d[0];
    price.value = d[1];
    quantityLabel.textContent = p.type === 'Bond' ? 'Valor nominal' : 'Monto en ' + p.key.slice(0, 3);
    priceLabel.textContent = p.type === 'Bond' ? 'Precio (% del nominal)' : 'Tipo de cambio';
    book.value = p.type === 'Bond' ? 'TESORERIA' : 'PYMES';
    cpty.value = p.type === 'Bond' ? 'BANCO_CORRESPONSAL' : 'IMPORTADORA_DEL_SUR';
  }
  product.addEventListener('change', syncDefaults);
  syncDefaults();
  const form = el('form', { class: 'trade', novalidate: true },
    el('label', null, 'Producto', product), el('label', null, 'Contraparte', cpty), el('label', null, 'Libro', book),
    el('label', null, 'Sentido', dir), el('label', null, quantityLabel, quantity), el('label', null, priceLabel, price),
    el('button', { class: 'btn primary', type: 'submit', text: 'Cargar (NEW)' }));
  form.addEventListener('submit', (ev) => {
    ev.preventDefault();
    const p = ref.products[Number(product.value)];
    act(async () => {
      const r = await api('/trades', {
        method: 'POST',
        body: { productType: p.type, productKey: p.key, counterparty: cpty.value, book: book.value, direction: dir.value,
          quantity: quantity.value.replace(',', '.'), price: price.value.replace(',', '.') },
      });
      showResult(r, (t) => 'Trade ' + t.id + ' cargado en ' + t.status + '. Ahora podés verificarlo.');
      if (r.trade) state.selected = r.trade.id;
    });
  });
  return el('section', { class: 'card' }, el('h2', { text: 'Nueva operación' }), form,
    el('p', { class: 'small muted', text: 'Fecha del trade: la fecha del sistema. Liquidación: dos días hábiles después (T+2).' }));
}

async function tradeDetail(id) {
  const d = await api('/trades/' + id);
  const t = d.trade;
  const parts = [
    el('div', { class: 'row' }, el('h2', { text: 'Trade ' + t.id + ' · versión ' + t.version }), chip(t.status), actionButtons(t)),
    el('p', { class: 'small', text: t.direction + ' ' + t.productType + ' ' + t.productKey + ' · ' + t.counterparty + ' · libro '
      + t.book + ' · ' + qty(t.quantity) + ' a ' + qty(t.price) + ' = ' + t.currency + ' ' + money(t.cashAmount)
      + ' · trade ' + date(t.tradeDate) + ' · liquida ' + date(t.settleDate) }),
  ];
  if (state.amend && t.actions.includes('AMEND')) parts.push(amendForm(t));
  parts.push(el('div', { class: 'grid2' },
    el('div', null, el('h3', { text: 'Transferencias' }), table(['Id', 'Tipo', 'Sentido', 'Activo', 'Importe >', 'Estado'],
      d.transfers.map((x) => el('tr', null, td(String(x.id), 'num'), td(x.type), td(x.direction, x.direction === 'PAY' ? 'neg' : 'pos'),
        td(x.asset), td(money(x.amount), 'r num'), td(chip(x.status)))), { empty: 'Se generan al verificar.' })),
    el('div', null, el('h3', { text: 'Asientos' }), table(['Debe', 'Haber', 'Importe >', 'Regla'],
      d.postings.map((p) => el('tr', null, td(p.debit), td(p.credit), td(p.currency + ' ' + money(p.amount), 'r num'),
        td(p.reversalOf ? 'reversa' : p.rule))), { empty: 'Se generan al verificar.' }))));
  parts.push(el('div', null, el('h3', { text: 'Eventos' }), el('ul', { class: 'plain small mono' }, d.events.map((e) => el('li', { text: e })))));
  return el('section', { class: 'card detail' }, parts);
}

function amendForm(t) {
  const quantity = el('input', { class: 'num', value: String(Number(t.quantity)), inputmode: 'decimal' });
  const price = el('input', { class: 'num', value: String(Number(t.price)), inputmode: 'decimal' });
  const form = el('form', { class: 'trade' }, el('label', null, 'Cantidad nueva', quantity), el('label', null, 'Precio nuevo', price),
    el('button', { class: 'btn primary', type: 'submit', text: 'Corregir (AMEND)' }),
    el('button', { class: 'btn', type: 'button', text: 'Cancelar corrección', onclick: () => { state.amend = false; render(); } }));
  form.addEventListener('submit', (ev) => {
    ev.preventDefault();
    act(async () => {
      const r = await api('/trades/' + t.id + '/amend', { method: 'POST',
        body: { quantity: quantity.value.replace(',', '.'), price: price.value.replace(',', '.') } });
      showResult(r, (x) => 'Trade ' + x.id + ' corregido: vuelve a ' + x.status + ' y hay que verificarlo de nuevo.');
      state.amend = false;
    });
  });
  return form;
}

async function backoffice(status) {
  const [transfers, positions] = await Promise.all([api('/transfers'), api('/positions')]);
  const nodes = [head('Transferencias, cierre y posiciones', 'Back office',
    '“Cerrar el día” corre las tareas configuradas en domain values y pasa al día hábil siguiente. Las transferencias se liquidan en su fecha valor.')];
  if (state.lastEod) {
    nodes.push(el('section', { class: 'card' }, el('h2', { text: 'Último cierre: ' + date(state.lastEod.processedDate) }),
      table(['Tarea', 'Resultado', 'Detalle'], state.lastEod.tasks.map((k) => el('tr', null, td(k.task, 'mono'),
        td(chip(k.success ? 'OK' : 'ERROR', k.success ? 'ok' : 'bad')), td(k.lines.join(' · ')))))));
  }
  nodes.push(el('section', { class: 'card' }, el('h2', { text: 'Transferencias (' + transfers.filter((x) => x.status === 'PENDING').length + ' pendientes)' }),
    table(['Id', 'Trade', 'Tipo', 'Sentido', 'Activo', 'Importe >', 'Fecha valor', 'Estado'],
      transfers.slice().reverse().map((x) => el('tr', null, td(String(x.id), 'num'), td(String(x.tradeId), 'num'), td(x.type),
        td(x.direction === 'PAY' ? 'Paga' : 'Cobra', x.direction === 'PAY' ? 'neg' : 'pos'), td(x.asset), td(money(x.amount), 'r num'),
        td(date(x.valueDate), 'num'), td(chip(x.status)))), { scroll: true, empty: 'Se generan cuando se verifica una operación.' })));
  nodes.push(el('section', { class: 'card' }, el('h2', { text: 'Posiciones (trades verificados)' }),
    table(['Libro', 'Producto', 'Cantidad neta >'], positions.map((p) => el('tr', null, td(p.book), td(p.productType + ' ' + p.productKey),
      td(qty(p.quantity), 'r num'))))));
  return nodes;
}

async function contabilidad() {
  const [balance, postings] = await Promise.all([api('/trial-balance'), api('/postings')]);
  return [
    head('AccountingEngine · bo_posting', 'Contabilidad',
      'Los asientos los genera el AccountingEngine con las reglas configuradas: la del core (Trade) y la del banco (BondAccruedInterest). Un trade cancelado no se borra: se revierte.'),
    el('section', { class: 'card' }, el('h2', { text: 'Balance de sumas y saldos' }),
      table(['Moneda', 'Cuenta', 'Debe >', 'Haber >', 'Saldo >'], balance.map((b) => el('tr', null, td(b.currency, 'mono'), td(b.account),
        td(money(b.debit), 'r num'), td(money(b.credit), 'r num'), td(money(b.balance), 'r num' + (Number(b.balance) < 0 ? ' neg' : '')))))),
    el('section', { class: 'card' }, el('h2', { text: 'Asientos' }),
      table(['Id', 'Trade', 'Fecha', 'Debe', 'Haber', 'Importe >', 'Regla', 'Evento'], postings.slice().reverse().map((p) => el('tr', null,
        td(String(p.id), 'num'), td(String(p.tradeId), 'num'), td(date(p.date), 'num'), td(p.debit), td(p.credit),
        td(p.currency + ' ' + money(p.amount), 'r num'), td(p.reversalOf ? 'reversa de ' + p.reversalOf : p.rule), td(p.eventType, 'mono small'))),
      { scroll: true })),
  ];
}

async function arquitectura() {
  const c = await api('/config');
  const limits = Object.entries(c.limits).map(([k, v]) => k + ' ' + money(v));
  return [
    head('core + custom', 'Arquitectura',
      'El core es la plataforma del proveedor. El banco la extiende en el paquete customx sin modificarla: el core busca cada extensión primero en customx y, si no existe, usa la propia.'),
    el('section', { class: 'card' }, el('h2', { text: 'Qué clase resolvió cada extensión' }),
      table(['Área', 'Nombre', 'Implementación', 'Origen'], c.extensions.map((e) => el('tr', null, td(e.area, 'mono small'), td(e.name),
        td(e.implementation, 'mono small'), td(chip(e.origin)))))),
    el('div', { class: 'grid2' },
      el('section', { class: 'card' }, el('h2', { text: 'Workflow (domain values)' }),
        table(['Desde', 'Acción', 'Hasta', 'Reglas'], c.workflow.map((w) => el('tr', null, td(chip(w.from, w.from)), td(w.action, 'mono'),
          td(chip(w.to, w.to)), td(w.rules.join(', ') || '—', 'small'))))),
      el('section', { class: 'card' }, el('h2', { text: 'Configuración activa' }),
        el('ul', { class: 'plain' },
          el('li', null, el('b', { text: 'Reglas contables: ' }), c.accountingRules.join(', ')),
          el('li', null, el('b', { text: 'Tareas del cierre: ' }), c.scheduledTasks.join(' → ')),
          el('li', null, el('b', { text: 'Límites de CheckLimit: ' }), limits.join(' · '))),
        el('pre', { class: 'code', text: 'nombre "CheckLimit" en WORKFLOW\n  1) customx.workflow.CheckLimitRule           ← existe: la usa\n  2) minicalypso.core.workflow.rules.CheckLimitRule' }))),
  ];
}

async function eventos() {
  const events = await api('/events?limit=150');
  return [
    head('EventBus · ps_event', 'Eventos',
      'Cada cambio publica un evento. Los engines están suscriptos y reaccionan; todos quedan registrados para soporte.'),
    el('section', { class: 'card' }, table(['Id', 'Tipo', 'Trade', 'Detalle'], events.map((e) => el('tr', null, td(String(e.id), 'num'),
      td(e.type, 'mono small'), td(String(e.tradeId), 'num'), td(e.detail))), { scroll: true })),
  ];
}

const VIEWS = { inicio, operaciones, backoffice, contabilidad, arquitectura, eventos };

async function render() {
  const name = location.hash.slice(1);
  const tab = Object.prototype.hasOwnProperty.call(VIEWS, name) ? name : 'inicio';
  document.querySelectorAll('.tabs a').forEach((a) => a.classList.toggle('on', a.dataset.tab === tab));
  const view = $('view');
  try {
    const status = await api('/status');
    $('val-date').textContent = date(status.valDate);
    const nodes = await VIEWS[tab](status);
    view.replaceChildren(...[].concat(nodes));
  } catch (e) {
    view.replaceChildren(el('section', { class: 'card' }, el('h2', { text: 'No se pudo cargar' }), el('p', { text: e.message }),
      el('p', { class: 'small muted', text: 'Si el servidor estaba dormido (plan gratuito), puede tardar hasta un minuto en arrancar.' }),
      el('div', { class: 'row' }, el('button', { class: 'btn primary', type: 'button', text: 'Reintentar', onclick: () => render() }))));
  }
  document.querySelectorAll('button').forEach((b) => { b.disabled = state.busy; });
}

document.addEventListener('DOMContentLoaded', () => {
  $('eod-btn').addEventListener('click', () => act(async () => {
    const r = await api('/end-of-day', { method: 'POST' });
    state.lastEod = r;
    flash('Cierre del ' + date(r.processedDate) + ' hecho. Nueva fecha del sistema: ' + date(r.newDate) + '.\n'
      + r.tasks.map((k) => k.task + ': ' + k.lines.join(' · ')).join('\n'), 'ok');
    if (location.hash !== '#backoffice') {
      state.keepFlash = true;
      location.hash = '#backoffice';
    }
  }));
  $('reset-btn').addEventListener('click', () => act(async () => {
    await api('/demo/reset', { method: 'POST' });
    state.selected = null;
    state.lastEod = null;
    flash('Demo reiniciada con las operaciones de ejemplo.', 'info');
  }));
  window.addEventListener('hashchange', () => {
    if (!state.keepFlash) $('flash').hidden = true;
    state.keepFlash = false;
    render();
  });
  render();
});
