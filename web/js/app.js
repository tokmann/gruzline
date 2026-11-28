// Точка входа клиентского приложения (MVC): регистрация маршрутов и глобальных действий.
import { route, render } from './controllers/router.js';
import * as auth from './controllers/auth.js';
import * as orders from './controllers/orders.js';
import * as carrier from './controllers/carrier.js';
import * as trips from './controllers/trips.js';
import * as admin from './controllers/admin.js';
import { toggleBell, openNotification, readAll } from './controllers/notifications.js';

route(/^#\/login$/, auth.login, null);
route(/^#\/register$/, auth.register, null);
route(/^#\/orders$/, (ctx) => orders.list(ctx), ['SHIPPER', 'DISPATCHER', 'ADMIN']);
route(/^#\/orders\/new$/, orders.create, ['SHIPPER']);
route(/^#\/orders\/([\w-]+)$/, orders.details);
route(/^#\/market$/, carrier.market, ['CARRIER']);
route(/^#\/offers$/, carrier.myOffers, ['CARRIER']);
route(/^#\/vehicles$/, carrier.vehicles, ['CARRIER']);
route(/^#\/trips$/, trips.list, ['CARRIER', 'SHIPPER']);
route(/^#\/trips\/([\w-]+)$/, trips.details);
route(/^#\/dispatch$/, (ctx) => trips.dispatch(ctx), ['DISPATCHER', 'ADMIN']);
route(/^#\/users$/, admin.users, ['ADMIN']);

// действия каркаса: выход и уведомления
document.addEventListener('click', (e) => {
  const el = e.target.closest('[data-action]');
  if (!el) {
    if (!e.target.closest('.bell')) document.getElementById('bell-panel')?.classList.add('hidden');
    return;
  }
  if (el.dataset.action === 'logout') auth.logout();
  if (el.dataset.action === 'toggle-bell') toggleBell();
  if (el.dataset.action === 'open-notification') openNotification(el);
  if (el.dataset.action === 'read-all') readAll();
});

window.addEventListener('hashchange', render);
render();
