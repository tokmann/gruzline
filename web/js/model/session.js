// Модель: сессия пользователя (JWT и профиль) в localStorage браузера.
const KEY = 'gruzline.session';

let current = null;
try { current = JSON.parse(localStorage.getItem(KEY)); } catch { current = null; }

export const session = {
  token: () => current?.token ?? null,
  user: () => current?.user ?? null,
  role: () => current?.user?.role ?? null,
  isExpired: () => !current || new Date(current.expiresAt) <= new Date(),
  save(auth) {
    current = { token: auth.token, expiresAt: auth.expiresAt, user: auth.user };
    localStorage.setItem(KEY, JSON.stringify(current));
  },
  clear() {
    current = null;
    localStorage.removeItem(KEY);
  },
};
