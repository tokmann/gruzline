// Представления: биржа заявок, отклики и автопарк перевозчика.
import { html, badge, card, pageHeader, empty, routeLine, field, alert } from './ui.js';
import { ORDER_STATUS, OFFER_STATUS, BODY_TYPE, CARGO_TYPE, money, tons, date, dateTime, totalWeight } from '../model/format.js';

export function marketView(page, myOffers, filters) {
  const offered = new Set(myOffers.filter((o) => o.status === 'PENDING').map((o) => o.orderId));
  return html`
    ${pageHeader('Биржа заявок', 'Опубликованные заявки грузовладельцев')}
    <section class="card"><div class="filters">
      ${field('Откуда', html`<input id="f-from" placeholder="город погрузки" value="${filters.fromCity || ''}">`)}
      ${field('Куда', html`<input id="f-to" placeholder="город выгрузки" value="${filters.toCity || ''}">`)}
      <div class="filters-total muted">Найдено: ${page.totalElements}</div>
    </div></section>
    ${page.items.length === 0 ? card('', empty('Подходящих заявок нет', 'Измените фильтр или загляните позже')) : html`
    <div class="cards">${page.items.map((o) => html`
      <article class="market-card" data-order="${o.id}">
        <div class="market-head">${routeLine(o.route[0].city, o.route[o.route.length - 1].city)}<strong class="market-price">${money(o.price)}</strong></div>
        <div class="market-meta">
          <span>📅 ${date(o.loadingDate)} — ${date(o.deliveryDate)}</span>
          <span>📦 ${o.cargo[0]?.name}</span>
          <span>⚖ ${tons(totalWeight(o.cargo))}${o.cargo[0]?.volumeM3 ? ` · ${o.cargo[0].volumeM3} м³` : ''}</span>
        </div>
        ${o.comment ? html`<div class="muted small">«${o.comment}»</div>` : ''}
        <div class="market-foot">
          <span class="muted small">${o.number} · ${o.shipperCompanyName} · откликов: ${o.offersCount}</span>
          ${offered.has(o.id) ? html`<span class="badge badge-success">Отклик отправлен</span>` : html`<button class="btn btn-primary btn-small" data-action="offer-form" data-id="${o.id}">Откликнуться</button>`}
        </div>
        <div class="offer-slot"></div>
      </article>`)}
    </div>`}`;
}

export function offerForm(order, vehicles) {
  if (vehicles.length === 0) return alert('Сначала добавьте транспортное средство в разделе «Автопарк»', 'info');
  return html`
    <form class="offer-form" data-action="send-offer" data-id="${order.id}">
      ${field('Транспорт', html`<select name="vehicleId">${vehicles.map((v) => html`<option value="${v.id}">${v.model} · ${v.plateNumber}</option>`)}</select>`)}
      ${field('Цена, ₽', html`<input name="amount" type="number" min="1" value="${order.price.amount}" required>`)}
      ${field('Комментарий', html`<input name="comment" placeholder="условия, время подачи…">`)}
      <button class="btn btn-primary">Отправить</button>
    </form>`;
}

export function myOffersView(offers) {
  return html`
    ${pageHeader('Мои отклики', 'Предложения вашей компании по заявкам грузовладельцев')}
    ${card('', offers.length === 0 ? empty('Откликов пока нет', 'Найдите подходящую заявку на бирже') : html`
      <table class="table">
        <thead><tr><th>Заявка</th><th>Маршрут</th><th>Погрузка</th><th>Транспорт</th><th class="num">Предложение</th><th>Отклик</th><th>Заявка</th></tr></thead>
        <tbody>${offers.map((o) => html`<tr>
          <td><a class="strong-link" href="#/orders/${o.orderId}">${o.order?.number}</a><div class="muted small">${o.order?.shipperCompanyName}</div></td>
          <td>${routeLine(o.order?.fromCity, o.order?.toCity)}</td>
          <td>${date(o.order?.loadingDate)}</td>
          <td>${o.vehicleModel}<div class="muted small"><span class="plate">${o.vehiclePlate}</span></div></td>
          <td class="num">${money(o.proposedPrice)}</td>
          <td>${badge(OFFER_STATUS, o.status)}</td>
          <td>${badge(ORDER_STATUS, o.order?.status)}${o.status === 'ACCEPTED' && o.order?.tripId ? html`<div><a class="small" href="#/trips/${o.order.tripId}">рейс →</a></div>` : ''}</td>
        </tr>`)}</tbody>
      </table>`)}`;
}

export function vehiclesView(vehicles, error = '') {
  return html`
    ${pageHeader('Автопарк', 'Транспортные средства компании')}
    ${card('Добавить транспортное средство', html`${alert(error)}
      <form id="vehicle-form" class="vehicles-form">
        ${field('Госномер', html`<input name="plateNumber" placeholder="А123ВС77" required>`)}
        ${field('Модель', html`<input name="model" placeholder="КАМАЗ 65207" required>`)}
        ${field('Кузов', html`<select name="bodyType">${Object.entries(BODY_TYPE).map(([k, v]) => html`<option value="${k}">${v}</option>`)}</select>`)}
        ${field('Грузоподъёмность, кг', html`<input name="capacityKg" type="number" min="1" required>`)}
        ${field('Объём, м³', html`<input name="volumeM3" type="number" min="1" step="0.1" required>`)}
        <button class="btn btn-primary">Добавить</button>
      </form>`)}
    ${card(`Транспортные средства (${vehicles.length})`, vehicles.length === 0 ? empty('ТС не добавлены') : html`
      <table class="table">
        <thead><tr><th>Госномер</th><th>Модель</th><th>Кузов</th><th class="num">Грузоподъёмность</th><th class="num">Объём</th></tr></thead>
        <tbody>${vehicles.map((v) => html`<tr><td><span class="plate">${v.plateNumber}</span></td><td>${v.model}</td><td>${BODY_TYPE[v.bodyType]}</td><td class="num">${tons(v.capacityKg)}</td><td class="num">${v.volumeM3} м³</td></tr>`)}</tbody>
      </table>`)}`;
}
