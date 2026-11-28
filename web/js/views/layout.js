// Представление: каркас приложения — боковое меню по роли, верхняя панель, колокольчик уведомлений.
import { html } from './ui.js';
import { ROLE, initials, dateTime } from '../model/format.js';

const MENU = {
  SHIPPER: [['#/orders', '▤', 'Мои заявки'], ['#/orders/new', '＋', 'Новая заявка'], ['#/trips', '⇄', 'Рейсы']],
  CARRIER: [['#/market', '◎', 'Биржа заявок'], ['#/offers', '✉', 'Мои отклики'], ['#/trips', '⇄', 'Мои рейсы'], ['#/vehicles', '▣', 'Автопарк']],
  DISPATCHER: [['#/dispatch', '⇄', 'Контроль рейсов'], ['#/orders', '▤', 'Все заявки']],
  ADMIN: [['#/users', '◉', 'Пользователи'], ['#/dispatch', '⇄', 'Рейсы'], ['#/orders', '▤', 'Заявки']],
};

export function shell(user, activeHash) {
  const items = MENU[user.role] || [];
  const active = items.map(([h]) => h).filter((h) => activeHash.startsWith(h)).sort((a, b) => b.length - a.length)[0];
  return html`
  <div class="shell">
    <aside class="sidebar">
      <div class="brand"><div class="brand-mark">ГЛ</div><div><strong>ГрузЛайн</strong><span>междугородние перевозки</span></div></div>
      <nav>${items.map(([href, icon, label]) => html`<a href="${href}" class="${href === active ? 'active' : ''}"><span class="nav-icon">${icon}</span>${label}</a>`)}</nav>
      <div class="sidebar-foot">MVP · Spring Boot + REST API</div>
    </aside>
    <div class="main">
      <header class="topbar">
        <div class="topbar-company">${user.company?.name || ROLE[user.role]}</div>
        <div class="topbar-right">
          <div class="bell">
            <button class="icon-button" data-action="toggle-bell" title="Уведомления">🔔<span class="bell-count hidden" id="bell-count"></span></button>
            <div class="bell-panel hidden" id="bell-panel"></div>
          </div>
          <div class="user"><div class="avatar">${initials(user.fullName)}</div><div><strong>${user.fullName}</strong><span>${ROLE[user.role]}</span></div></div>
          <button class="btn btn-ghost" data-action="logout">Выйти</button>
        </div>
      </header>
      <main class="content" id="content"></main>
    </div>
  </div>`;
}

export function bellPanel(items) {
  return html`
    <div class="bell-head"><strong>Уведомления</strong><button class="link-button" data-action="read-all">Прочитать все</button></div>
    ${items.length === 0 ? html`<p class="bell-empty muted">Новых уведомлений нет</p>` : html`<ul>${items.map((n) => html`
      <li class="${n.read ? '' : 'unread'}" data-action="open-notification" data-id="${n.id}" data-link="${n.link || ''}">
        <span class="bell-title">${n.title}</span><span class="bell-message">${n.body}</span><span class="bell-time">${dateTime(n.createdAt)}</span>
      </li>`)}</ul>`}`;
}
