// Контроллер: вход, регистрация, выход.
import { api } from '../model/api.js';
import { session } from '../model/session.js';
import { loginView, registerView } from '../views/auth.js';
import { HOME, navigate } from './router.js';
import { stopBell } from './notifications.js';

export function login({ root }) {
  const show = (error) => {
    root.innerHTML = String(loginView(error));
    const form = root.querySelector('#login-form');
    form.onsubmit = async (e) => {
      e.preventDefault();
      try {
        const auth = await api.login(form.email.value.trim(), form.password.value);
        session.save(auth);
        navigate(HOME[auth.user.role]);
      } catch (err) {
        show(err.message);
      }
    };
    root.querySelectorAll('[data-action="demo"]').forEach((b) => b.onclick = () => {
      form.email.value = b.dataset.email;
      form.password.value = 'Demo1234!';
    });
  };
  show('');
}

export function register({ root }) {
  const show = (error) => {
    root.innerHTML = String(registerView(error));
    const form = root.querySelector('#register-form');
    const company = root.querySelector('#company-fields');
    form.role.onchange = () => company.classList.toggle('hidden', form.role.value === 'DISPATCHER');
    form.onsubmit = async (e) => {
      e.preventDefault();
      const f = form.elements;
      const data = { email: f.email.value.trim(), password: f.password.value, fullName: f.fullName.value.trim(), phone: f.phone.value || null, role: f.role.value };
      if (data.role !== 'DISPATCHER') data.company = { name: f.companyName.value.trim(), inn: f.inn.value.trim() };
      try {
        session.save(await api.register(data));
        navigate(HOME[data.role]);
      } catch (err) {
        show(err.problem?.errors ? err.problem.errors.map((x) => x.message).join('; ') : err.message);
      }
    };
  };
  show('');
}

export async function logout() {
  try { await api.logout(); } catch { /* токен мог уже истечь */ }
  stopBell();
  session.clear();
  navigate('#/login');
}
