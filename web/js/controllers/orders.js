// Контроллер: заявки грузовладельца — список, создание, карточка с откликами.
import { api } from '../model/api.js';
import { CITIES } from '../model/format.js';
import { ordersView, newOrderView, orderDetailsView } from '../views/orders.js';
import { toast } from '../views/ui.js';
import { navigate } from './router.js';

export async function list({ root, user }, status = '') {
  const page = await api.orders({ status, size: 50 });
  root.innerHTML = String(ordersView(page, user.role, status));
  root.onchange = (e) => { if (e.target.id === 'status-filter') list({ root, user }, e.target.value); };
}

export function create({ root }) {
  const show = (error) => {
    root.innerHTML = String(newOrderView(error));
    const form = root.querySelector('#order-form');
    // координаты известного города подставляются автоматически
    root.oninput = (e) => {
      if (e.target.name !== 'city') return;
      const coords = CITIES[e.target.value.trim()];
      const box = e.target.closest('.route-point');
      if (coords) { box.querySelector('[name=lat]').value = coords[0]; box.querySelector('[name=lon]').value = coords[1]; }
    };
    form.onsubmit = async (e) => {
      e.preventDefault();
      const f = form.elements;
      const route = [...root.querySelectorAll('.route-point')].map((p) => {
        const v = (n) => p.querySelector(`[name=${n}]`).value;
        return { type: p.dataset.point, city: v('city').trim(), address: v('address').trim(),
          lat: v('lat') ? Number(v('lat')) : null, lon: v('lon') ? Number(v('lon')) : null,
          plannedAt: new Date(v('plannedAt')).toISOString() };
      });
      const data = {
        cargo: [{ name: f.cargoName.value.trim(), cargoType: f.cargoType.value, weightKg: Number(f.weightKg.value),
          volumeM3: f.volumeM3.value ? Number(f.volumeM3.value) : null, packaging: f.packaging.value || null }],
        route, loadingDate: route[0].plannedAt, deliveryDate: route[route.length - 1].plannedAt,
        price: { amount: Number(f.price.value), currency: 'RUB' }, comment: f.comment.value || null,
      };
      root.querySelector('#order-submit').disabled = true;
      try {
        const order = await api.createOrder(data);
        if (f.publish.checked) await api.publishOrder(order.id);
        toast(`Заявка ${order.number} создана`);
        navigate(`#/orders/${order.id}`);
      } catch (err) {
        show(err.problem?.errors ? err.problem.errors.map((x) => `${x.field}: ${x.message}`).join('; ') : err.message);
      }
    };
  };
  show('');
}

export async function details({ root, params, user }) {
  const id = params[0];
  const load = async (error = '') => {
    // карточка собирается шлюзом из трёх сервисов одним запросом (API Composition)
    const [card, offers] = await Promise.all([api.orderCard(id), api.offers(id)]);
    root.innerHTML = String(orderDetailsView(card, offers, user.role, error));
  };
  root.onclick = async (e) => {
    const btn = e.target.closest('[data-action]');
    if (!btn) return;
    btn.disabled = true;
    try {
      if (btn.dataset.action === 'publish') { await api.publishOrder(id); toast('Заявка опубликована на бирже'); }
      if (btn.dataset.action === 'cancel') { await api.cancelOrder(id, 'Отменена грузовладельцем'); toast('Заявка отменена'); }
      if (btn.dataset.action === 'accept') { btn.textContent = 'Назначение…'; await api.acceptOffer(btn.dataset.id); toast('Перевозчик назначен, рейс сформирован'); }
      await load();
    } catch (err) {
      await load(err.message);
    }
  };
  await load();
}
