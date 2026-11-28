// Контроллер: рейсы — списки, карточка рейса (статусы, документы, контрольные точки), контроль диспетчера.
import { api } from '../model/api.js';
import { tripsView, dispatchView, tripDetailsView } from '../views/trips.js';
import { toast } from '../views/ui.js';

export async function list({ root, user }) {
  root.innerHTML = String(tripsView(await api.trips({ size: 50 }), user.role));
}

export async function dispatch({ root }, status = '') {
  const [page, stats] = await Promise.all([api.trips({ status, size: 50 }), api.tripStats()]);
  root.innerHTML = String(dispatchView(page, stats, status));
  root.onchange = (e) => { if (e.target.id === 'status-filter') dispatch({ root }, e.target.value); };
}

export async function details({ root, params, user }) {
  const id = params[0];
  const load = async (error = '') => {
    const [trip, documents, checkpoints] = await Promise.all([api.trip(id), api.documents(id), api.checkpoints(id)]);
    root.innerHTML = String(tripDetailsView(trip, documents, checkpoints, user.role, error));
    const fileInput = root.querySelector('#doc-file');
    if (fileInput) {
      fileInput.onchange = async () => {
        if (!fileInput.files[0]) return;
        try {
          await api.uploadDocument(id, root.querySelector('#doc-type').value, fileInput.files[0]);
          toast('Файл загружен');
          await load();
        } catch (err) { await load(err.message); }
      };
    }
  };
  root.onclick = async (e) => {
    const btn = e.target.closest('[data-action]');
    if (!btn) return;
    try {
      switch (btn.dataset.action) {
        case 'status': {
          const comment = btn.dataset.status === 'DELAYED' ? root.querySelector('#delay-comment').value || 'задержка в пути' : null;
          await api.changeTripStatus(id, btn.dataset.status, comment);
          toast('Статус рейса изменён');
          return await load();
        }
        case 'sign':
          await api.signDocument(btn.dataset.id);
          toast('Накладная подписана');
          return await load();
        case 'choose-file':
          return root.querySelector('#doc-file').click();
        case 'download': {
          const res = await api.documentFile(btn.dataset.id);
          window.open(URL.createObjectURL(await res.blob()), '_blank');
          return;
        }
        default:
      }
    } catch (err) {
      await load(err.message);
    }
  };
  root.onsubmit = async (e) => {
    if (e.target.id !== 'checkpoint-form') return;
    e.preventDefault();
    const f = e.target.elements;
    try {
      await api.addCheckpoint(id, { lat: Number(f.lat.value), lon: Number(f.lon.value), note: f.note.value || null });
      toast('Контрольная точка отмечена');
      await load();
    } catch (err) { await load(err.message); }
  };
  await load();
}
