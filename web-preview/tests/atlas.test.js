import test from 'node:test';
import assert from 'node:assert/strict';
import { comparableSpending } from '../src/atlas.js';
const date = (month, day, hour = 12, year = 2026) => new Date(year, month, day, hour);
const row = (amount, at, currency = 'YER', kind = 'EXPENSE') => ({ amount, at: at.toISOString(), currency, kind });

test('elapsed comparison excludes later previous-month dates and future current records', () => {
  const result = comparableSpending([row('100', date(10, 15)), row('200', date(9, 15, 11)), row('900', date(9, 15, 13)), row('900', date(9, 30)), row('999', date(10, 16))], 'YER', date(10, 15));
  assert.equal(result.current, 100n); assert.equal(result.previous, 200n); assert.equal(result.change, -100n);
});
test('short previous months clamp correctly without rolling into the next month', () => {
  const result = comparableSpending([row('250', date(1, 28, 11)), row('900', date(1, 28, 13))], 'YER', date(2, 31));
  assert.equal(result.previousEnd.getMonth(), 1); assert.equal(result.previousEnd.getDate(), 28); assert.equal(result.previous, 250n);
});
test('comparison isolates currency, movement type and invalid amounts with exact aggregate', () => {
  const max = '9223372036854775807';
  const result = comparableSpending([row(max,date(10,15)),row(max,date(10,15)), row('900',date(10,15),'USD'),row('-2',date(10,15)),row('50',date(10,15),'YER','INCOME')], 'YER', date(10,15));
  assert.equal(result.current, BigInt(max) * 2n);
});
test('empty comparison and year rollover never invent previous spending', () => {
  assert.equal(comparableSpending([], 'YER', date(0,15)).previous, 0n);
  assert.equal(comparableSpending([row('20',date(11,10,12,2025))], 'YER', date(0,15)).previous, 20n);
});
