// Представление: управление учётными записями (администратор).
import { html, stat, card, pageHeader, badge } from './ui.js';
import { ROLE, dateTime } from '../model/format.js';

export function usersView(users, me) {
  const count = (role) => users.filter((u) => u.role === role).length;
  return html`
    ${pageHeader('Пользователи', 'Учётные записи участников системы')}
    <div class="stats">
      ${stat('Грузовладельцы', count('SHIPPER'), 'info')}
      ${stat('Перевозчики', count('CARRIER'), 'progress')}
      ${stat('Диспетчеры', count('DISPATCHER'))}
      ${stat('Заблокированы', users.filter((u) => !u.active).length, 'danger')}
    </div>
    ${card('Учётные записи', html`
      <table class="table">
        <thead><tr><th>Пользователь</th><th>Роль</th><th>Компания</th><th>Зарегистрирован</th><th>Состояние</th><th></th></tr></thead>
        <tbody>${users.map((u) => html`<tr>
          <td><strong>${u.fullName}</strong><div class="muted small">${u.email}</div></td>
          <td>${ROLE[u.role]}</td>
          <td>${u.company ? html`${u.company.name}<div class="muted small">ИНН ${u.company.inn}</div>` : '—'}</td>
          <td class="small">${dateTime(u.createdAt)}</td>
          <td>${badge({ true: { label: 'Активен', tone: 'success' }, false: { label: 'Заблокирован', tone: 'danger' } }, String(u.active))}</td>
          <td class="num">${u.id !== me.id ? html`<button class="btn ${u.active ? 'btn-danger-ghost' : 'btn-ghost'} btn-small" data-action="toggle-user" data-id="${u.id}" data-active="${u.active}">${u.active ? 'Заблокировать' : 'Разблокировать'}</button>` : ''}</td>
        </tr>`)}</tbody>
      </table>`)}`;
}
