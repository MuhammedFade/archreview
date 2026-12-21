import { describe, expect, it } from 'vitest';
import { formatBytes, timeAgo } from '../lib/format';

describe('timeAgo', () => {
  const now = new Date('2026-06-01T12:00:00Z').getTime();
  it.each([
    ['2026-06-01T11:59:40Z', 'just now'],
    ['2026-06-01T11:55:00Z', '5 min ago'],
    ['2026-06-01T09:00:00Z', '3 h ago'],
    ['2026-05-29T12:00:00Z', '3 d ago'],
  ])('%s is %s', (iso, expected) => {
    expect(timeAgo(iso, now)).toBe(expected);
  });

  it('falls back to a date after a month', () => {
    expect(timeAgo('2026-01-15T12:00:00Z', now)).toMatch(/2026/);
  });

  it('is empty for missing dates', () => {
    expect(timeAgo(null)).toBe('');
  });
});

describe('formatBytes', () => {
  it('picks a sensible unit', () => {
    expect(formatBytes(512)).toBe('512 B');
    expect(formatBytes(2048)).toBe('2.0 KB');
    expect(formatBytes(5 * 1024 * 1024)).toBe('5.0 MB');
  });
});
