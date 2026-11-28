// Контроллер: колокольчик уведомлений (опрос количества непрочитанных каждые 15 секунд).
import { api } from '../model/api.js';
import { bellPanel } from '../views/layout.js';

let timer = null;

async function refreshCount() {
  const el = document.getElementById('bell-count');
  if (!el) return;
  try {
    const { count } = await api.unreadCount();
    el.textContent = count;
    el.classList.toggle('hidden', count === 0);
  } catch { /* сервис уведомлений может быть недоступен — интерфейс продолжает работать */ }
}

export function startBell() {
  stopBell();
  refreshCount();
  timer = setInterval(refreshCount, 15000);
}

export function stopBell() {
  if (timer) clearInterval(timer);
  timer = null;
}

export async function toggleBell() {
  const panel = document.getElementById('bell-panel');
  if (!panel.classList.contains('hidden')) return panel.classList.add('hidden');
  panel.innerHTML = '<p class="bell-empty muted">Загрузка…</p>';
  panel.classList.remove('hidden');
  try {
    panel.innerHTML = String(bellPanel(await api.notifications()));
  } catch (e) {
    panel.innerHTML = `<p class="bell-empty muted">${e.message}</p>`;
  }
}

export async function openNotification(el) {
  await api.readNotification(el.dataset.id).catch(() => null);
  document.getElementById('bell-panel').classList.add('hidden');
  refreshCount();
  if (el.dataset.link) location.hash = el.dataset.link;
}

export async function readAll() {
  await api.readAllNotifications();
  document.getElementById('bell-panel').classList.add('hidden');
  refreshCount();
}
