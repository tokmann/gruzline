// Представления: рейсы, карточка рейса, контроль рейсов диспетчером.
import { html, badge, stat, card, pageHeader, empty, routeLine, kv, alert, tripProgress } from './ui.js';
import { TRIP_STATUS, DOC_STATUS, DOC_TYPE, TRIP_ACTION, money, date, dateTime, fileSize } from '../model/format.js';

const tripRow = (t, showCarrier) => html`<tr>
  <td><a class="strong-link" href="#/trips/${t.id}">${t.orderNumber}</a></td>
  <td>${routeLine(t.fromCity, t.toCity)}</td>
  <td>${showCarrier ? html`${t.carrierCompanyName}<div class="muted small">${t.vehicleModel} · ${t.vehiclePlate}</div>` : html`${t.vehicleModel}<div class="muted small"><span class="plate">${t.vehiclePlate}</span></div>`}</td>
  <td>${date(t.plannedStart)} — ${date(t.plannedEnd)}</td>
  <td class="small">${t.lastCheckpoint ? html`${t.lastCheckpoint.note || ''}<div class="muted">${dateTime(t.lastCheckpoint.recordedAt)}</div>` : html`<span class="muted">—</span>`}</td>
  <td>${badge(TRIP_STATUS, t.status)}</td>
</tr>`;

const tripsTable = (items, showCarrier) => items.length === 0 ? empty('Рейсов нет') : html`
  <table class="table">
    <thead><tr><th>Заявка</th><th>Маршрут</th><th>${showCarrier ? 'Перевозчик / ТС' : 'Транспорт'}</th><th>План</th><th>Последняя точка</th><th>Статус</th></tr></thead>
    <tbody>${items.map((t) => tripRow(t, showCarrier))}</tbody>
  </table>`;

export function tripsView(page, role) {
  return html`
    ${pageHeader(role === 'CARRIER' ? 'Мои рейсы' : 'Рейсы', role === 'CARRIER' ? 'Рейсы вашей компании' : 'Перевозки по вашим заявкам')}
    ${card('', tripsTable(page.items, role !== 'CARRIER'))}`;
}

export function dispatchView(page, stats, status) {
  const filter = html`<select class="compact" id="status-filter"><option value="">Все статусы</option>${Object.entries(TRIP_STATUS).map(([k, v]) => html`<option value="${k}" ${k === status ? 'selected' : ''}>${v.label}</option>`)}</select>`;
  return html`
    ${pageHeader('Контроль рейсов', 'Исполнение перевозок всеми перевозчиками')}
    <div class="stats">
      ${stat('Запланировано', stats.PLANNED)}
      ${stat('В пути', stats.LOADING + stats.IN_TRANSIT + stats.UNLOADING, 'info')}
      ${stat('Задержки', stats.DELAYED, 'warning')}
      ${stat('Ждут закрытия', stats.DELIVERED, 'progress')}
      ${stat('Закрыто', stats.CLOSED, 'success')}
    </div>
    ${card('Рейсы', tripsTable(page.items, true), filter)}`;
}

export function tripDetailsView(t, documents, checkpoints, role, error = '') {
  const actions = t.allowedTransitions.filter((s) => s !== 'DELAYED');
  const canDelay = t.allowedTransitions.includes('DELAYED');
  const isCarrier = role === 'CARRIER';
  const canUpload = (isCarrier || role === 'DISPATCHER') && !['CLOSED', 'CANCELLED'].includes(t.status);
  return html`
    ${pageHeader(html`Рейс по заявке ${t.orderNumber} ${badge(TRIP_STATUS, t.status)}`, routeLine(t.fromCity, t.toCity))}
    ${alert(error)}
    <section class="card">${tripProgress(t.status)}
      ${t.allowedTransitions.length ? html`<div class="trip-actions">
        ${canDelay ? html`<input id="delay-comment" class="grow" placeholder="Причина задержки (для «Сообщить о задержке»)"><button class="btn btn-danger-ghost" data-action="status" data-status="DELAYED">${TRIP_ACTION.DELAYED}</button>` : ''}
        ${actions.map((s) => html`<button class="btn ${s === 'CANCELLED' ? 'btn-danger-ghost' : 'btn-primary'}" data-action="status" data-status="${s}">${TRIP_ACTION[s]}</button>`)}
      </div>` : ''}
      ${t.status === 'LOADING' && !t.waybillSigned ? html`<p class="muted small">Начать перевозку можно после подписания транспортной накладной диспетчером.</p>` : ''}
    </section>
    <div class="grid-main">
      <div class="stack">
        ${card('Документы', html`
          ${documents.length === 0 ? empty('Документов нет') : html`
          <table class="table">
            <thead><tr><th>Документ</th><th>Файл</th><th>Статус</th><th></th></tr></thead>
            <tbody>${documents.map((d) => html`<tr>
              <td><strong>${DOC_TYPE[d.type]}</strong><div class="muted small">${d.number || ''}</div></td>
              <td>${d.file ? html`<button class="link-button" data-action="download" data-id="${d.id}">📄 ${d.file.fileName}</button><div class="muted small">${fileSize(d.file.sizeBytes)} · ${dateTime(d.file.uploadedAt)}</div>` : html`<span class="muted">не загружен</span>`}</td>
              <td>${badge(DOC_STATUS, d.status)}${d.signedByName ? html`<div class="muted small">${d.signedByName}</div>` : ''}</td>
              <td class="num">${role === 'DISPATCHER' && d.type === 'WAYBILL' && d.status === 'UPLOADED' ? html`<button class="btn btn-primary btn-small" data-action="sign" data-id="${d.id}">Подписать</button>` : ''}</td>
            </tr>`)}</tbody>
          </table>`}`,
          canUpload ? html`<div class="upload">
            <select class="compact" id="doc-type"><option value="WAYBILL">Скан накладной</option><option value="ACT">Акт</option><option value="PHOTO">Фото груза</option></select>
            <input type="file" id="doc-file" accept="application/pdf,image/jpeg,image/png" class="hidden">
            <button class="btn btn-ghost btn-small" data-action="choose-file">Загрузить файл</button></div>` : '')}
        ${card('Контрольные точки маршрута', html`
          ${isCarrier && ['LOADING', 'IN_TRANSIT', 'DELAYED', 'UNLOADING'].includes(t.status) ? html`<form class="checkpoint-form" id="checkpoint-form">
            <input name="lat" type="number" step="any" placeholder="Широта" required><input name="lon" type="number" step="any" placeholder="Долгота" required>
            <input name="note" class="grow" placeholder="Примечание (населённый пункт)"><button class="btn btn-ghost btn-small">Отметить</button></form>` : ''}
          ${checkpoints.length === 0 ? html`<p class="muted">Отметок пока нет</p>` : html`<ul class="checkpoints">${checkpoints.map((c) => html`
            <li><span>${c.note || '—'}</span><span class="muted small">${c.lat.toFixed(4)}, ${c.lon.toFixed(4)}</span><span class="muted small">${dateTime(c.recordedAt)}</span></li>`)}</ul>`}`)}
      </div>
      <div class="stack">
        ${card('Перевозка', kv([['Грузовладелец', t.shipperCompanyName], ['Перевозчик', t.carrierCompanyName], ['ТС', `${t.vehicleModel}, ${t.vehiclePlate}`],
          ['Груз', t.cargoSummary], ['Ставка', money(t.price)], ['План', `${date(t.plannedStart)} — ${date(t.plannedEnd)}`],
          ['Накладная', t.waybillSigned ? badge(DOC_STATUS, 'SIGNED') : html`<span class="muted">не подписана</span>`], ['Заявка', html`<a href="#/orders/${t.orderId}">${t.orderNumber}</a>`]]))}
        ${card('История статусов', html`<ul class="history">${t.history.map((h) => html`
          <li>${badge(TRIP_STATUS, h.toStatus)}<span class="muted small">${dateTime(h.changedAt)} · ${h.actorName || 'система'}</span>${h.comment ? html`<span class="small">${h.comment}</span>` : ''}</li>`)}</ul>`)}
      </div>
    </div>`;
}
