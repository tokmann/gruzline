// Модель: справочники статусов и форматирование значений для представлений.
export const ORDER_STATUS = {
  DRAFT: { label: 'Черновик', tone: 'neutral' },
  PUBLISHED: { label: 'Опубликована', tone: 'info' },
  CARRIER_PENDING: { label: 'Назначение…', tone: 'warning' },
  ASSIGNED: { label: 'Перевозчик назначен', tone: 'progress' },
  IN_PROGRESS: { label: 'Выполняется', tone: 'progress' },
  COMPLETED: { label: 'Выполнена', tone: 'success' },
  CANCELLED: { label: 'Отменена', tone: 'danger' },
};
export const TRIP_STATUS = {
  PLANNED: { label: 'Запланирован', tone: 'neutral' },
  LOADING: { label: 'Погрузка', tone: 'progress' },
  IN_TRANSIT: { label: 'В пути', tone: 'info' },
  DELAYED: { label: 'Задержка', tone: 'warning' },
  UNLOADING: { label: 'Разгрузка', tone: 'progress' },
  DELIVERED: { label: 'Доставлен', tone: 'success' },
  CLOSED: { label: 'Закрыт', tone: 'success' },
  CANCELLED: { label: 'Отменён', tone: 'danger' },
};
export const OFFER_STATUS = {
  PENDING: { label: 'На рассмотрении', tone: 'info' },
  ACCEPTED: { label: 'Принят', tone: 'success' },
  REJECTED: { label: 'Отклонён', tone: 'neutral' },
};
export const DOC_STATUS = {
  DRAFT: { label: 'Черновик', tone: 'neutral' },
  UPLOADED: { label: 'Загружен', tone: 'warning' },
  SIGNED: { label: 'Подписан', tone: 'success' },
};
export const DOC_TYPE = { WAYBILL: 'Транспортная накладная', ACT: 'Акт', PHOTO: 'Фото груза', OTHER: 'Документ' };
export const ROLE = { SHIPPER: 'Грузовладелец', CARRIER: 'Перевозчик', DISPATCHER: 'Диспетчер', ADMIN: 'Администратор' };
export const BODY_TYPE = { TENT: 'Тент', REFRIGERATOR: 'Рефрижератор', FLATBED: 'Бортовой', CONTAINER: 'Контейнеровоз', ISOTHERMAL: 'Изотерм' };
export const CARGO_TYPE = { BUILDING: 'Стройматериалы', METAL: 'Металлопрокат', FOOD: 'Продукты питания', EQUIPMENT: 'Оборудование', OTHER: 'Прочее' };
/** Кнопки перехода рейса (подписи действий). */
export const TRIP_ACTION = {
  LOADING: 'Начать погрузку', IN_TRANSIT: 'Отправиться в путь', DELAYED: 'Сообщить о задержке',
  UNLOADING: 'Начать разгрузку', DELIVERED: 'Груз доставлен', CLOSED: 'Закрыть рейс', CANCELLED: 'Отменить рейс',
};
export const CITIES = {
  'Москва': [55.7558, 37.6173], 'Санкт-Петербург': [59.9343, 30.3351], 'Казань': [55.7963, 49.1088],
  'Екатеринбург': [56.8389, 60.6057], 'Челябинск': [55.1644, 61.4368], 'Нижний Новгород': [56.2965, 43.9361],
  'Самара': [53.1959, 50.1002], 'Ростов-на-Дону': [47.2357, 39.7015], 'Краснодар': [45.0355, 38.9753],
  'Воронеж': [51.6608, 39.2003], 'Тверь': [56.8587, 35.9176], 'Новосибирск': [55.0084, 82.9357],
};

const rub = new Intl.NumberFormat('ru-RU', { maximumFractionDigits: 0 });
export const money = (m) => (m == null ? '—' : `${rub.format(Number(m.amount ?? m))} ₽`);
export const tons = (kg) => `${(Number(kg) / 1000).toLocaleString('ru-RU', { maximumFractionDigits: 1 })} т`;
export const date = (iso) => (iso ? new Date(iso).toLocaleDateString('ru-RU') : '—');
export const dateTime = (iso) => (iso ? new Date(iso).toLocaleString('ru-RU', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' }) : '—');
export const initials = (name) => (name || '?').split(' ').filter(Boolean).slice(0, 2).map((p) => p[0]).join('').toUpperCase();
export const fileSize = (b) => (b < 1024 * 1024 ? `${Math.max(1, Math.round(b / 1024))} КБ` : `${(b / 1024 / 1024).toFixed(1)} МБ`);
export const totalWeight = (cargo) => cargo.reduce((s, c) => s + Number(c.weightKg), 0);
