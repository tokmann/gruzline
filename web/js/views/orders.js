// Представления: заявки грузовладельца.
import { html, badge, stat, card, pageHeader, empty, routeLine, kv, field, alert, tripProgress } from './ui.js';
import { ORDER_STATUS, OFFER_STATUS, DOC_STATUS, DOC_TYPE, TRIP_STATUS, CARGO_TYPE, CITIES, money, tons, date, dateTime, totalWeight } from '../model/format.js';

const from = (o) => o.route[0]?.city;
const to = (o) => o.route[o.route.length - 1]?.city;

export function ordersView(page, role, status) {
  const items = page.items;
  const count = (...s) => items.filter((o) => s.includes(o.status)).length;
  const filter = html`<select class="compact" id="status-filter"><option value="">Все статусы</option>${Object.entries(ORDER_STATUS).map(([k, v]) => html`<option value="${k}" ${k === status ? 'selected' : ''}>${v.label}</option>`)}</select>`;
  return html`
    ${pageHeader(role === 'SHIPPER' ? 'Мои заявки' : 'Заявки на перевозку', 'Заявки на междугородние перевозки и их статусы',
      role === 'SHIPPER' ? html`<a class="btn btn-primary" href="#/orders/new">＋ Новая заявка</a>` : '')}
    <div class="stats">
      ${stat('Всего заявок', page.totalElements)}
      ${stat('Опубликовано', count('PUBLISHED'), 'info')}
      ${stat('В работе', count('ASSIGNED', 'IN_PROGRESS', 'CARRIER_PENDING'), 'progress')}
      ${stat('Выполнено', count('COMPLETED'), 'success')}
    </div>
    ${card('Реестр заявок', items.length === 0 ? empty('Заявок пока нет', role === 'SHIPPER' ? 'Создайте первую заявку на перевозку' : '') : html`
      <table class="table">
        <thead><tr><th>Номер</th><th>Маршрут</th><th>Погрузка</th><th>Груз</th><th class="num">Ставка</th><th class="num">Отклики</th><th>Статус</th></tr></thead>
        <tbody>${items.map((o) => html`<tr>
          <td><a class="strong-link" href="#/orders/${o.id}">${o.number}</a>${role !== 'SHIPPER' ? html`<div class="muted small">${o.shipperCompanyName}</div>` : ''}</td>
          <td>${routeLine(from(o), to(o))}</td>
          <td>${date(o.loadingDate)}</td>
          <td>${o.cargo[0]?.name}<div class="muted small">${tons(totalWeight(o.cargo))}</div></td>
          <td class="num">${money(o.price)}</td>
          <td class="num">${o.offersCount}</td>
          <td>${badge(ORDER_STATUS, o.status)}</td>
        </tr>`)}</tbody>
      </table>`, filter)}`;
}

const cityOptions = html`<datalist id="cities">${Object.keys(CITIES).map((c) => html`<option value="${c}">`)}</datalist>`;
const point = (type, label) => html`
  <div class="route-point" data-point="${type}">
    <div class="route-point-type">${label}</div>
    <div class="grid-route">
      ${field('Город', html`<input name="city" list="cities" required>`)}
      ${field('Адрес', html`<input name="address" required>`)}
      ${field('Широта', html`<input name="lat" type="number" step="any">`)}
      ${field('Долгота', html`<input name="lon" type="number" step="any">`)}
      ${field('Дата и время', html`<input name="plannedAt" type="datetime-local" required>`)}
    </div>
  </div>`;

export function newOrderView(error = '') {
  return html`
    ${pageHeader('Новая заявка на перевозку', 'Заполните данные о грузе, маршруте и ставке')}
    <form id="order-form" class="form-page">
      ${alert(error)}
      ${card('Груз', html`<div class="grid-3">
        ${field('Наименование груза', html`<input name="cargoName" required>`)}
        ${field('Тип груза', html`<select name="cargoType">${Object.entries(CARGO_TYPE).map(([k, v]) => html`<option value="${k}">${v}</option>`)}</select>`)}
        ${field('Упаковка', html`<input name="packaging" placeholder="паллеты, коробки…">`)}
        ${field('Вес, кг', html`<input name="weightKg" type="number" min="1" required>`)}
        ${field('Объём, м³', html`<input name="volumeM3" type="number" min="0.1" step="0.1">`)}
        ${field('Ставка, ₽', html`<input name="price" type="number" min="1" required>`)}
      </div>`)}
      ${card('Маршрут', html`${cityOptions}${point('LOADING', 'Погрузка')}${point('UNLOADING', 'Выгрузка')}
        <p class="muted small">Координаты известных городов подставляются автоматически — они нужны для поиска заявок по расстоянию.</p>`)}
      ${card('Дополнительно', html`
        ${field('Комментарий для перевозчика', html`<textarea name="comment" rows="2"></textarea>`)}
        <label class="checkbox"><input type="checkbox" name="publish" checked> Сразу опубликовать заявку на бирже</label>`)}
      <div class="form-actions"><a class="btn btn-ghost" href="#/orders">Отмена</a><button class="btn btn-primary" id="order-submit">Создать заявку</button></div>
    </form>`;
}

export function orderDetailsView({ order, trip, documents, degraded }, offers, role, error = '') {
  const isOwner = role === 'SHIPPER';
  const actions = isOwner ? html`
    ${order.status === 'DRAFT' ? html`<button class="btn btn-primary" data-action="publish">Опубликовать</button>` : ''}
    ${['DRAFT', 'PUBLISHED'].includes(order.status) ? html`<button class="btn btn-danger-ghost" data-action="cancel">Отменить заявку</button>` : ''}` : '';
  return html`
    ${pageHeader(html`Заявка ${order.number} ${badge(ORDER_STATUS, order.status)}`, routeLine(from(order), to(order)), actions)}
    ${alert(error)}
    ${degraded?.length ? alert('Часть данных временно недоступна: ' + degraded.join(', ') + '. Показана карточка без этих блоков.', 'info') : ''}
    <div class="grid-main">
      <div class="stack">
        ${card('Маршрут', html`<ol class="timeline">${order.route.map((p) => html`
          <li class="timeline-${p.type.toLowerCase()}"><span class="timeline-dot"></span><div>
            <strong>${p.type === 'LOADING' ? 'Погрузка' : 'Выгрузка'} · ${p.city}</strong><div class="muted">${p.address}</div><div class="small">${dateTime(p.plannedAt)}</div>
          </div></li>`)}</ol>`)}
        ${trip ? card('Рейс', html`${tripProgress(trip.status)}
          <div class="docs-inline">${(documents || []).map((d) => html`<span class="doc-pill">${DOC_TYPE[d.type]} ${d.number || ''} ${badge(DOC_STATUS, d.status)}</span>`)}</div>`,
          html`<a class="btn btn-ghost btn-small" href="#/trips/${trip.id}">Открыть рейс →</a>`) : ''}
        ${card(`Отклики перевозчиков (${offers.length})`, html`
          ${order.status === 'CARRIER_PENDING' ? alert('Идёт назначение перевозчика…', 'info') : ''}
          ${offers.length === 0 ? empty(order.status === 'PUBLISHED' ? 'Ожидаем отклики' : 'Откликов нет', order.status === 'DRAFT' ? 'Опубликуйте заявку, чтобы её увидели перевозчики' : '') : html`
          <table class="table">
            <thead><tr><th>Перевозчик</th><th>Транспорт</th><th class="num">Предложение</th><th>Комментарий</th><th>Статус</th><th></th></tr></thead>
            <tbody>${offers.map((o) => html`<tr>
              <td><strong>${o.carrierCompanyName}</strong><div class="muted small">${dateTime(o.createdAt)}</div></td>
              <td>${o.vehicleModel}<div class="muted small"><span class="plate">${o.vehiclePlate}</span></div></td>
              <td class="num">${money(o.proposedPrice)}</td>
              <td class="muted">${o.comment || '—'}</td>
              <td>${badge(OFFER_STATUS, o.status)}</td>
              <td class="num">${isOwner && order.status === 'PUBLISHED' && o.status === 'PENDING' ? html`<button class="btn btn-primary btn-small" data-action="accept" data-id="${o.id}">Принять</button>` : ''}</td>
            </tr>`)}</tbody>
          </table>`}`)}
      </div>
      <div class="stack">
        ${card('Условия', kv([['Ставка', html`<strong>${money(order.price)}</strong>`], ['Погрузка', date(order.loadingDate)], ['Доставка', date(order.deliveryDate)], ['Грузовладелец', order.shipperCompanyName], ['Создана', dateTime(order.createdAt)]]))}
        ${card('Груз', html`${order.cargo.map((c) => kv([['Наименование', c.name], ['Тип', CARGO_TYPE[c.cargoType]], ['Вес', tons(c.weightKg)], ['Объём', c.volumeM3 ? `${c.volumeM3} м³` : '—'], ['Упаковка', c.packaging || '—']]))}
          ${order.comment ? html`<p class="muted comment">«${order.comment}»</p>` : ''}`)}
        ${trip ? card('Перевозчик', kv([['Компания', trip.carrierCompanyName], ['ТС', `${trip.vehicleModel}, ${trip.vehiclePlate}`], ['Статус рейса', badge(TRIP_STATUS, trip.status)]])) : ''}
      </div>
    </div>`;
}
