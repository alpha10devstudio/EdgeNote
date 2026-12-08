export type HandleSide = 'LEFT' | 'RIGHT';
export type HandleSize = 'SMALL' | 'MEDIUM' | 'LARGE';
export type ThemeMode = 'DARK' | 'LIGHT' | 'SYSTEM';
export type ViewMode = 'LIST' | 'GRID';
export type RibbonPosition = 'TOP' | 'BOTTOM';
export type SortOption =
  | 'RECENTLY_EDITED'
  | 'RECENTLY_CREATED'
  | 'OLDEST_FIRST'
  | 'ALPHA_ASC'
  | 'ALPHA_DESC';
export type NoteFilter = 'ALL' | 'PINNED' | 'UNPINNED';

export interface DailyNoteDocument {
  id: string;
  noteDate: string; // YYYY-MM-DD in local timezone
  createdAt: number;
  updatedAt: number;
}

export interface QuickNoteEntry {
  id: string;
  dailyNoteId: string;
  title: string;
  content: string;
  isPinned: boolean;
  color: string; // '' for default or hex
  createdAt: number;
  updatedAt: number;
}

export interface RegularNote {
  id: string;
  title: string;
  content: string;
  contentHtml?: string;
  createdAt: number;
  updatedAt: number;
  isPinned: boolean;
  isFavorite?: boolean;
  color: string; // '' for default or hex
  isTrashed: boolean;
  trashedAt: number | null;
}

export interface EdgeNoteSettings {
  handleEnabled: boolean;
  handleSide: HandleSide;
  handleYPercent: number;
  handleSize: HandleSize;
  handleOpacity: number;
  handleColor: string;
  positionLocked: boolean;

  panelHeightPercent: 40 | 45 | 50;
  autoFocus: boolean;
  autoKeyboard: boolean;
  autoSave: boolean;
  outsideTapMinimize: boolean;
  swipeDownMinimize: boolean;

  themeMode: ThemeMode;
  accentColor: string;
  fontSizeScale: 0.9 | 1 | 1.15;
  compactCards: boolean;
  defaultView: ViewMode;

  defaultNoteColor: string;
  defaultSort: SortOption;
  confirmBeforeDelete: boolean;
  autoSaveIntervalMs: 400 | 650 | 1200;
  trashRetentionDays: 7 | 30 | 90;
  ribbonPosition: RibbonPosition;
}

export interface QuickDraft {
  targetId: string | null;
  isRegularNote: boolean;
  title: string;
  content: string;
  isPinned: boolean;
  color: string;
}

export const NOTE_COLORS: { label: string; value: string }[] = [
  { label: 'Default', value: '' },
  { label: 'Indigo', value: '#27365F' },
  { label: 'Slate Blue', value: '#1E3A5F' },
  { label: 'Emerald', value: '#1B3B2F' },
  { label: 'Amber', value: '#3E301B' },
  { label: 'Rose', value: '#3D222B' },
  { label: 'Violet', value: '#2E2447' },
];

export const ACCENT_COLORS: { label: string; value: string }[] = [
  { label: 'Indigo', value: '#A5B4FC' },
  { label: 'Sky', value: '#7DD3FC' },
  { label: 'Mint', value: '#6EE7B7' },
  { label: 'Amber', value: '#FCD34D' },
  { label: 'Coral', value: '#FCA5A5' },
];
