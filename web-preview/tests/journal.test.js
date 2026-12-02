import test from 'node:test';
import assert from 'node:assert/strict';
import { journalRows, journalTotals } from '../src/journal.js';
const row = (id, values = {}) => ({ id, amount: '1250', currency: 'YER', kind: 'EXPENSE', note: 'قهوة', category: 'طعام', at: new Date(2026, 10, 15, 12).toISOString(), ...values });

test('Arabic/Persian decimal amount search and literal matching', () => {
  assert.equal(journalRows([row('a'), row('b', { amount: '125000' })], { text: '١٢٫٥٠' }).length, 1);
  assert.equal(journalRows([row('a')], { text: '۱۲.۵۰' }).length, 1);
  assert.equal(journalRows([row('a')], { text: '.*' }).length, 0);
});
test('period and currency filters combine; future records are not today', () => {
  const at = new Date(2026, 10, 15, 13);
  const rows = [row('a'), row('b', { currency: 'USD' }), row('c', { at: new Date(2026, 10, 15, 14).toISOString() }), row('d', { at: new Date(2026, 10, 14, 23).toISOString() })];
  assert.deepEqual(journalRows(rows, { currency: 'YER', period: 'today', at }).map(r => r.id), ['a']);
});
test('stable sorting leaves input unchanged', () => {
  const rows = [row('a'), row('c'), row('b')];
  assert.deepEqual(journalRows(rows).map(r => r.id), ['c', 'b', 'a']);
  assert.deepEqual(journalRows(rows, { newest: false }).map(r => r.id), ['a', 'b', 'c']);
  assert.deepEqual(rows.map(r => r.id), ['a', 'c', 'b']);
});
test('totals isolate currencies, keep exact aggregates, and exclude neutral movements', () => {
  const totals = journalTotals([row('a', { amount: '9223372036854775807' }), row('b', { amount: '9223372036854775807' }), row('c', { currency: 'USD' }), row('d', { kind: 'SAVINGS_WITHDRAWAL' })]);
  assert.equal(totals[0].currency, 'USD');
  assert.equal(totals[1].expense, 18446744073709551614n);
  assert.equal(totals[1].income, 0n);
  assert.deepEqual(journalTotals([]), []);
});
