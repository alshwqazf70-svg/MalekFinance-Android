import { normalizeDigits } from './finance.js';

const normalized = value => normalizeDigits(value).trim().replaceAll('٬', '').replaceAll('٫', '.');
export function journalRows(rows, { currency, kind = 'ALL', text = '', period = 'all', newest = true, at = new Date() } = {}) {
  const now = new Date(at);
  const start = period === 'today' ? new Date(now.getFullYear(), now.getMonth(), now.getDate())
    : period === 'month' ? new Date(now.getFullYear(), now.getMonth(), 1) : null;
  const query = normalized(text).toLocaleLowerCase('ar');
  const result = rows.filter(row => {
    const time = new Date(row.at);
    const minor = BigInt(row.amount);
    const absolute = minor < 0n ? -minor : minor;
    const decimal = `${minor < 0n ? '-' : ''}${absolute / 100n}.${(absolute % 100n).toString().padStart(2, '0')}`;
    return (!currency || row.currency === currency) && (kind === 'ALL' || row.kind === kind) &&
      (!start || time >= start && time <= now) &&
      (!query || [row.note, row.category, decimal].some(value => normalized(value).toLocaleLowerCase('ar').includes(query)));
  });
  return result.sort((a, b) => {
    const order = new Date(a.at) - new Date(b.at) || String(a.id).localeCompare(String(b.id));
    return newest ? -order : order;
  });
}
export function journalTotals(rows) {
  const totals = new Map();
  for (const row of rows) {
    if (!totals.has(row.currency)) totals.set(row.currency, { currency: row.currency, count: 0, income: 0n, expense: 0n });
    const total = totals.get(row.currency);
    total.count++;
    if (BigInt(row.amount) > 0n && row.kind === 'INCOME') total.income += BigInt(row.amount);
    if (BigInt(row.amount) > 0n && row.kind === 'EXPENSE') total.expense += BigInt(row.amount);
  }
  return [...totals.values()].sort((a, b) => a.currency.localeCompare(b.currency));
}
