import type { Provider } from '../types/provider';
import { PROVIDERS } from './constants';

export function providerLabel(p: Provider): string {
  return PROVIDERS.find((x) => x.id === p)?.label ?? p;
}

/** 214000 -> "3:34"; 0 (unknown) -> "–". */
export function formatDuration(ms: number): string {
  if (!ms || ms <= 0) return '–';
  const total = Math.round(ms / 1000);
  return `${Math.floor(total / 60)}:${String(total % 60).padStart(2, '0')}`;
}

export function formatScore(score: number): string {
  return `${Math.round(score * 100)}%`;
}
