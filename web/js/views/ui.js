// Представления: шаблонизатор с экранированием и общие элементы интерфейса.
import { TRIP_STATUS } from '../model/format.js';

class Raw { constructor(s) { this.s = s; } toString() { return this.s; } }
export const raw = (s) => new Raw(s);
const esc = (s) => s.replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const fmt = (v) => (v == null || v === false ? '' : Array.isArray(v) ? v.map(fmt).join('') : v instanceof Raw ? v.s : esc(String(v)));

/** Тегированный шаблон: подставляемые значения экранируются (защита от XSS), вложенные шаблоны — нет. */
export function html(strings, ...values) {
  let out = '';
  strings.forEach((s, i) => { out += s + (i < values.length ? fmt(values[i]) : ''); });
  return raw(out);
}

export const badge = (map, value) => {
  const item = map[value] || { label: value, tone: 'neutral' };
  return html`<span class="badge badge-${item.tone}">${item.label}</span>`;
};
export const stat = (label, value, tone = '') => html`<div class="stat ${tone ? 'stat-' + tone : ''}"><span class="stat-value">${value}</span><span class="stat-label">${label}</span></div>`;
export const card = (title, body, actions = '') => html`<section class="card">${title || actions ? html`<div class="card-head"><h2>${title}</h2>${actions}</div>` : ''}${body}</section>`;
export const pageHeader = (title, subtitle = '', actions = '') => html`<div class="page-header"><div><h1>${title}</h1>${subtitle ? html`<p class="muted">${subtitle}</p>` : ''}</div><div class="page-actions">${actions}</div></div>`;
export const empty = (title, hint = '') => html`<div class="empty"><div class="empty-icon">◌</div><strong>${title}</strong>${hint ? html`<p class="muted">${hint}</p>` : ''}</div>`;
export const routeLine = (from, to) => html`<span class="route">${from} <span class="route-arrow">→</span> ${to}</span>`;
export const kv = (items) => html`<dl class="kv">${items.map(([k, v]) => html`<div><dt>${k}</dt><dd>${v}</dd></div>`)}</dl>`;
export const field = (label, control, hint = '') => html`<label class="field"><span class="field-label">${label}</span>${control}${hint ? html`<span class="field-hint">${hint}</span>` : ''}</label>`;
export const alert = (message, kind = 'error') => (message ? html`<div class="alert alert-${kind}">${message}</div>` : '');
export const loading = () => html`<div class="loading">Загрузка…</div>`;

const STEPS = ['PLANNED', 'LOADING', 'IN_TRANSIT', 'UNLOADING', 'DELIVERED', 'CLOSED'];
/** Индикатор жизненного цикла рейса по диаграмме состояний. */
export function tripProgress(status) {
  if (status === 'CANCELLED') return html`<div class="progress-cancelled">Рейс отменён</div>`;
  const current = STEPS.indexOf(status === 'DELAYED' ? 'IN_TRANSIT' : status);
  return html`<ol class="progress">${STEPS.map((s, i) => {
    const cls = i < current || status === 'CLOSED' ? 'step-done' : i === current ? (status === 'DELAYED' ? 'step-current step-warning' : 'step-current') : '';
    const label = i === current && status === 'DELAYED' ? 'Задержка' : TRIP_STATUS[s].label;
    return html`<li class="step ${cls}"><span class="step-dot">${cls.includes('step-done') ? '✓' : i + 1}</span>${label}</li>`;
  })}</ol>`;
}

/** Всплывающее сообщение о результате действия. */
export function toast(message, isError = false) {
  const el = document.createElement('div');
  el.className = 'toast' + (isError ? ' toast-error' : '');
  el.textContent = message;
  document.body.appendChild(el);
  setTimeout(() => el.remove(), 3500);
}
