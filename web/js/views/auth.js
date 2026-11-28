// Представления: вход и регистрация.
import { html, field, alert } from './ui.js';

const aside = html`
  <aside class="auth-aside">
    <div class="brand brand-large"><div class="brand-mark">ГЛ</div><div><strong>ГрузЛайн</strong><span>система управления междугородними перевозками</span></div></div>
    <ul class="auth-points">
      <li>Заявки грузовладельцев и отклики перевозчиков в одном месте</li>
      <li>Назначение перевозчика и формирование рейса в один клик</li>
      <li>Статусы рейса, документы и уведомления в реальном времени</li>
    </ul>
  </aside>`;

export const DEMO = [['shipper@demo.ru', 'Грузовладелец'], ['carrier@demo.ru', 'Перевозчик'], ['dispatcher@demo.ru', 'Диспетчер'], ['admin@demo.ru', 'Администратор']];

export function loginView(error = '') {
  return html`
  <div class="auth">${aside}
    <form class="auth-form" id="login-form">
      <h1>Вход в систему</h1>
      <p class="muted">Используйте учётную запись вашей компании</p>
      ${alert(error)}
      ${field('E-mail', html`<input name="email" type="email" required autocomplete="username">`)}
      ${field('Пароль', html`<input name="password" type="password" required autocomplete="current-password">`)}
      <button class="btn btn-primary btn-block">Войти</button>
      <div class="demo"><span class="muted">Демо-учётные записи (пароль Demo1234!):</span>
        <div class="demo-list">${DEMO.map(([email, label]) => html`<button type="button" class="chip" data-action="demo" data-email="${email}">${label}</button>`)}</div>
      </div>
      <p class="muted">Нет учётной записи? <a href="#/register">Зарегистрироваться</a></p>
    </form>
  </div>`;
}

export function registerView(error = '') {
  return html`
  <div class="auth">${aside}
    <form class="auth-form" id="register-form">
      <h1>Регистрация</h1>
      ${alert(error)}
      ${field('Роль', html`<select name="role"><option value="SHIPPER">Грузовладелец</option><option value="CARRIER">Перевозчик</option><option value="DISPATCHER">Диспетчер</option></select>`)}
      <div class="grid-2">
        ${field('ФИО', html`<input name="fullName" required>`)}
        ${field('Телефон', html`<input name="phone" placeholder="+7 900 000-00-00">`)}
        ${field('E-mail', html`<input name="email" type="email" required>`)}
        ${field('Пароль', html`<input name="password" type="password" minlength="8" required>`, 'не менее 8 символов')}
      </div>
      <div id="company-fields" class="grid-2">
        ${field('Компания', html`<input name="companyName" placeholder="ООО «…»">`)}
        ${field('ИНН', html`<input name="inn" pattern="\\d{10}|\\d{12}">`)}
      </div>
      <button class="btn btn-primary btn-block">Зарегистрироваться</button>
      <p class="muted">Уже есть учётная запись? <a href="#/login">Войти</a></p>
    </form>
  </div>`;
}
