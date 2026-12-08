import { RegularNote, SortOption } from '../types/edgenote';
import { getLocalDateString } from '../hooks/useEdgeNoteStore';

export function formatTime(ms: number): string {
  return new Intl.DateTimeFormat(undefined, {
    hour: 'numeric',
    minute: '2-digit',
  }).format(ms);
}

export function formatShortDateTime(ms: number): string {
  return new Intl.DateTimeFormat(undefined, {
    month: 'short',
    day: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  }).format(ms);
}

export function formatFullDateTime(ms: number): string {
  return new Intl.DateTimeFormat(undefined, {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  }).format(ms);
}

export function friendlyDailyLabel(isoDate: string): string {
  const today = new Date();
  const yesterday = new Date(today);
  yesterday.setDate(today.getDate() - 1);

  if (isoDate === getLocalDateString(today)) return 'Today';
  if (isoDate === getLocalDateString(yesterday)) return 'Yesterday';

  const [y, m, d] = isoDate.split('-').map(Number);
  if (!y || !m || !d) return isoDate;
  return new Intl.DateTimeFormat(undefined, {
    weekday: 'short',
    month: 'short',
    day: 'numeric',
    year: 'numeric',
  }).format(new Date(y, m - 1, d));
}

export function recentGroupLabel(ms: number): string {
  const d = new Date(ms);
  const iso = getLocalDateString(d);
  const today = new Date();
  const yesterday = new Date(today);
  yesterday.setDate(today.getDate() - 1);
  const weekAgo = new Date(today);
  weekAgo.setDate(today.getDate() - 7);

  if (iso === getLocalDateString(today)) return 'Today';
  if (iso === getLocalDateString(yesterday)) return 'Yesterday';
  if (d.getTime() >= weekAgo.getTime()) return 'Earlier This Week';
  return 'Older';
}

export function sortRegularNotes(notes: RegularNote[], sort: SortOption): RegularNote[] {
  const copy = [...notes];
  switch (sort) {
    case 'RECENTLY_EDITED':
      return copy.sort((a, b) => b.updatedAt - a.updatedAt);
    case 'RECENTLY_CREATED':
      return copy.sort((a, b) => b.createdAt - a.createdAt);
    case 'OLDEST_FIRST':
      return copy.sort((a, b) => a.createdAt - b.createdAt);
    case 'ALPHA_ASC':
      return copy.sort((a, b) => a.title.localeCompare(b.title));
    case 'ALPHA_DESC':
      return copy.sort((a, b) => b.title.localeCompare(a.title));
  }
}
