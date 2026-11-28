// Контроллер: биржа заявок, отклики и автопарк перевозчика.
import { api } from '../model/api.js';
import { marketView, offerForm, myOffersView, vehiclesView } from '../views/carrier.js';
import { toast } from '../views/ui.js';

export async function market({ root }) {
  const filters = { fromCity: '', toCity: '' };
  let timer = null;
  let vehicles = null;
  let page = null;
  const load = async () => {
    const [p, mine] = await Promise.all([api.market({ ...filters, size: 50 }), api.myOffers()]);
    page = p;
    root.innerHTML = String(marketView(page, mine, filters));
    const input = root.querySelector(document.activeElement?.id ? '#' + document.activeElement.id : '#f-from');
    if (timer !== null && input) { input.focus(); input.setSelectionRange(input.value.length, input.value.length); }
  };
  root.oninput = (e) => {
    if (!['f-from', 'f-to'].includes(e.target.id)) return;
    filters.fromCity = root.querySelector('#f-from').value;
    filters.toCity = root.querySelector('#f-to').value;
    clearTimeout(timer);
    timer = setTimeout(load, 400);
  };
  root.onclick = async (e) => {
    const btn = e.target.closest('[data-action="offer-form"]');
    if (!btn) return;
    vehicles = vehicles || await api.vehicles();
    const order = page.items.find((o) => o.id === btn.dataset.id);
    btn.closest('.market-card').querySelector('.offer-slot').innerHTML = String(offerForm(order, vehicles));
    btn.classList.add('hidden');
  };
  root.onsubmit = async (e) => {
    const form = e.target.closest('[data-action="send-offer"]');
    if (!form) return;
    e.preventDefault();
    try {
      await api.createOffer(form.dataset.id, { vehicleId: form.vehicleId.value, proposedPrice: { amount: Number(form.amount.value) }, comment: form.comment.value || null });
      toast('Отклик отправлен грузовладельцу');
      await load();
    } catch (err) {
      toast(err.message, true);
    }
  };
  await load();
}

export async function myOffers({ root }) {
  root.innerHTML = String(myOffersView(await api.myOffers()));
}

export async function vehicles({ root }) {
  const load = async (error = '') => {
    root.innerHTML = String(vehiclesView(await api.vehicles(), error));
  };
  root.onsubmit = async (e) => {
    if (e.target.id !== 'vehicle-form') return;
    e.preventDefault();
    const f = e.target.elements;
    try {
      await api.addVehicle({ plateNumber: f.plateNumber.value.trim(), model: f.model.value.trim(), bodyType: f.bodyType.value,
        capacityKg: Number(f.capacityKg.value), volumeM3: Number(f.volumeM3.value) });
      toast('Транспортное средство добавлено');
      await load();
    } catch (err) {
      await load(err.message);
    }
  };
  await load();
}
