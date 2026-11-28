// Контроллер: маршрутизация по адресу (#/…), проверка роли и отрисовка каркаса.
import { session } from '../model/session.js';
import { shell } from '../views/layout.js';
import { loading } from '../views/ui.js';
import { startBell } from './notifications.js';

export const HOME = { SHIPPER: '#/orders', CARRIER: '#/market', DISPATCHER: '#/dispatch', ADMIN: '#/users' };
const routes = [];
let shellUser = null;

/** Регистрация маршрута: шаблон адреса, обработчик-контроллер и допустимые роли (null — публичная страница). */
export function route(pattern, handler, roles = 'any') {
  routes.push({ pattern, handler, roles });
}

export function navigate(hash) {
  if (location.hash === hash) render(); else location.hash = hash;
}

export async function render() {
  const app = document.getElementById('app');
  const hash = location.hash || '#/';
  const user = session.isExpired() ? null : session.user();
  const match = routes.map((r) => ({ r, m: hash.match(r.pattern) })).find((x) => x.m);
  if (!match) return navigate(user ? HOME[user.role] : '#/login');
  const { r, m } = match;
  if (r.roles === null) {
    shellUser = null;
    return r.handler({ root: app, params: m.slice(1), user });
  }
  if (!user) return navigate('#/login');
  if (r.roles !== 'any' && !r.roles.includes(user.role)) return navigate(HOME[user.role]);
  if (shellUser !== user.id || !document.getElementById('content')) {
    app.innerHTML = String(shell(user, hash));
    shellUser = user.id;
    startBell();
  } else {
    document.querySelectorAll('.sidebar nav a').forEach((a) => a.classList.toggle('active',
      hash.startsWith(a.getAttribute('href')) && ![...document.querySelectorAll('.sidebar nav a')]
        .some((b) => b !== a && hash.startsWith(b.getAttribute('href')) && b.getAttribute('href').length > a.getAttribute('href').length)));
  }
  const content = document.getElementById('content');
  content.onclick = content.onsubmit = content.onchange = content.oninput = null;
  content.innerHTML = String(loading());
  try {
    await r.handler({ root: content, params: m.slice(1), user });
  } catch (e) {
    content.innerHTML = `<div class="alert alert-error">${e.message}</div>`;
  }
}
