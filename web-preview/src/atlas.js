// Read-only comparison of this month's elapsed period with the matching prior
// local calendar date/time. BigInt money never passes through Number arithmetic.
export function comparableSpending(transactions, currency, at = new Date()) {
  const now = new Date(at);
  const start = new Date(now.getFullYear(), now.getMonth(), 1);
  const previousStart = new Date(now.getFullYear(), now.getMonth() - 1, 1);
  const last = new Date(now.getFullYear(), now.getMonth(), 0).getDate();
  const previousEnd = new Date(previousStart.getFullYear(), previousStart.getMonth(), Math.min(now.getDate(), last),
    now.getHours(), now.getMinutes(), now.getSeconds(), now.getMilliseconds());
  let current = 0n, previous = 0n;
  for (const row of transactions) {
    if (row.currency !== currency || row.kind !== 'EXPENSE') continue;
    const time = new Date(row.at);
    let value;
    try { value = BigInt(row.amount); } catch { continue; }
    if (value <= 0n || !Number.isFinite(time.getTime()) || time > now) continue;
    if (time >= start) current += value;
    if (time >= previousStart && time <= previousEnd) previous += value;
  }
  return { current, previous, change: current - previous, previousEnd };
}
