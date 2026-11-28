// Контроллер: управление учётными записями (администратор).
import { api } from '../model/api.js';
import { usersView } from '../views/admin.js';
import { toast } from '../views/ui.js';

export async function users({ root, user }) {
  const load = async () => { root.innerHTML = String(usersView(await api.users(), user)); };
  root.onclick = async (e) => {
    const btn = e.target.closest('[data-action="toggle-user"]');
    if (!btn) return;
    try {
      await api.setUserActive(btn.dataset.id, btn.dataset.active !== 'true');
      toast(btn.dataset.active === 'true' ? 'Учётная запись заблокирована' : 'Учётная запись разблокирована');
      await load();
    } catch (err) { toast(err.message, true); }
  };
  await load();
}
