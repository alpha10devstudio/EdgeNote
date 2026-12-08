import { useCallback, useEffect, useState } from 'react';
import {
  DailyNoteDocument,
  EdgeNoteSettings,
  QuickDraft,
  QuickNoteEntry,
  RegularNote,
} from '../types/edgenote';

const STORAGE_KEYS = {
  DAILY_NOTES: 'edgenote_daily_notes_v1',
  QUICK_ENTRIES: 'edgenote_quick_entries_v1',
  REGULAR_NOTES: 'edgenote_regular_notes_v1',
  SETTINGS: 'edgenote_settings_v1',
  DRAFT: 'edgenote_quick_draft_v1',
};

export const DEFAULT_SETTINGS: EdgeNoteSettings = {
  handleEnabled: true,
  handleSide: 'RIGHT',
  handleYPercent: 42,
  handleSize: 'MEDIUM',
  handleOpacity: 0.85,
  handleColor: '#A5B4FC',
  positionLocked: false,

  panelHeightPercent: 45,
  autoFocus: true,
  autoKeyboard: true,
  autoSave: true,
  outsideTapMinimize: true,
  swipeDownMinimize: true,

  themeMode: 'DARK',
  accentColor: '#A5B4FC',
  fontSizeScale: 1,
  compactCards: false,
  defaultView: 'LIST',

  defaultNoteColor: '',
  defaultSort: 'RECENTLY_EDITED',
  confirmBeforeDelete: true,
  autoSaveIntervalMs: 650,
  trashRetentionDays: 30,
  ribbonPosition: 'BOTTOM',
};

export function getLocalDateString(date = new Date()): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

function readJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

function createId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

export function useEdgeNoteStore() {
  const [dailyNotes, setDailyNotes] = useState<DailyNoteDocument[]>(() =>
    readJson<DailyNoteDocument[]>(STORAGE_KEYS.DAILY_NOTES, [])
  );
  const [quickEntries, setQuickEntries] = useState<QuickNoteEntry[]>(() =>
    readJson<QuickNoteEntry[]>(STORAGE_KEYS.QUICK_ENTRIES, [])
  );
  const [regularNotes, setRegularNotes] = useState<RegularNote[]>(() =>
    readJson<RegularNote[]>(STORAGE_KEYS.REGULAR_NOTES, [])
  );
  const [settings, setSettings] = useState<EdgeNoteSettings>(() => ({
    ...DEFAULT_SETTINGS,
    ...readJson<Partial<EdgeNoteSettings>>(STORAGE_KEYS.SETTINGS, {}),
  }));
  const [draft, setDraft] = useState<QuickDraft | null>(() =>
    readJson<QuickDraft | null>(STORAGE_KEYS.DRAFT, null)
  );

  // Purge expired trash on startup
  useEffect(() => {
    const cutoff = Date.now() - settings.trashRetentionDays * 86_400_000;
    setRegularNotes((prev) =>
      prev.filter((n) => !(n.isTrashed && n.trashedAt !== null && n.trashedAt < cutoff))
    );
  }, [settings.trashRetentionDays]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.DAILY_NOTES, JSON.stringify(dailyNotes));
  }, [dailyNotes]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.QUICK_ENTRIES, JSON.stringify(quickEntries));
  }, [quickEntries]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.REGULAR_NOTES, JSON.stringify(regularNotes));
  }, [regularNotes]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.SETTINGS, JSON.stringify(settings));
  }, [settings]);

  useEffect(() => {
    if (draft) {
      localStorage.setItem(STORAGE_KEYS.DRAFT, JSON.stringify(draft));
    } else {
      localStorage.removeItem(STORAGE_KEYS.DRAFT);
    }
  }, [draft]);

  // Apply Theme & Accent CSS variables
  useEffect(() => {
    const root = document.documentElement;
    const prefersDark =
      typeof window !== 'undefined' &&
      window.matchMedia('(prefers-color-scheme: dark)').matches;
    const isDark =
      settings.themeMode === 'DARK' ||
      (settings.themeMode === 'SYSTEM' && prefersDark);

    root.classList.toggle('dark', isDark);
    root.style.setProperty(
      '--edge-accent',
      isDark ? settings.accentColor : settings.accentColor === '#A5B4FC' ? '#4F46E5' : settings.accentColor
    );
  }, [settings.themeMode, settings.accentColor]);

  // --- System 1: Daily Quick Notes (Date-based Daily Document + Entries) ---
  const saveQuickEntry = useCallback(
    (params: {
      entryId: string | null;
      title: string;
      content: string;
      isPinned?: boolean;
      color?: string;
    }): QuickNoteEntry => {
      const now = Date.now();
      const resolvedTitle = params.title.trim() || 'Untitled Note';
      const today = getLocalDateString();

      // Update existing entry in-place (preserving its Daily Document & timestamps)
      if (params.entryId) {
        const existingEntry = quickEntries.find((e) => e.id === params.entryId);
        if (existingEntry) {
          const updatedEntry: QuickNoteEntry = {
            ...existingEntry,
            title: resolvedTitle,
            content: params.content,
            isPinned: params.isPinned ?? existingEntry.isPinned,
            color: params.color ?? existingEntry.color,
            updatedAt: now,
          };
          setQuickEntries((prev) =>
            prev.map((e) => (e.id === params.entryId ? updatedEntry : e))
          );
          setDailyNotes((prev) =>
            prev.map((d) =>
              d.id === existingEntry.dailyNoteId ? { ...d, updatedAt: now } : d
            )
          );
          return updatedEntry;
        }
      }

      // Find or create today's unique Daily Document deterministically
      const existingTodayDoc = dailyNotes.find((d) => d.noteDate === today);
      const todayDocId = existingTodayDoc?.id || createId();

      setDailyNotes((prev) => {
        const existing = prev.find((d) => d.noteDate === today);
        if (existing) {
          return prev.map((d) => (d.id === existing.id ? { ...d, updatedAt: now } : d));
        }
        return [
          {
            id: todayDocId,
            noteDate: today,
            createdAt: now,
            updatedAt: now,
          },
          ...prev,
        ];
      });

      const resolvedDocId = existingTodayDoc?.id || todayDocId;

      const newEntry: QuickNoteEntry = {
        id: params.entryId || createId(),
        dailyNoteId: resolvedDocId,
        title: resolvedTitle,
        content: params.content,
        isPinned: params.isPinned ?? false,
        color: params.color ?? settings.defaultNoteColor,
        createdAt: now,
        updatedAt: now,
      };

      setQuickEntries((prev) => {
        if (prev.some((e) => e.id === newEntry.id)) {
          return prev.map((e) => (e.id === newEntry.id ? { ...e, ...newEntry, createdAt: e.createdAt } : e));
        }
        return [newEntry, ...prev];
      });

      return newEntry;
    },
    [dailyNotes, quickEntries, settings.defaultNoteColor]
  );

  const togglePinQuickEntry = useCallback((entryId: string) => {
    const now = Date.now();
    setQuickEntries((prev) =>
      prev.map((e) => (e.id === entryId ? { ...e, isPinned: !e.isPinned, updatedAt: now } : e))
    );
  }, []);

  const deleteQuickEntry = useCallback((entryId: string) => {
    setQuickEntries((prev) => {
      const remaining = prev.filter((e) => e.id !== entryId);
      setDailyNotes((docs) =>
        docs.filter((doc) => remaining.some((entry) => entry.dailyNoteId === doc.id))
      );
      return remaining;
    });
  }, []);

  // --- System 2: Regular Notes (Independent Notes) ---
  const saveRegularNote = useCallback(
    (params: {
      id: string | null;
      title: string;
      content: string;
      contentHtml?: string;
      isPinned?: boolean;
      isFavorite?: boolean;
      color?: string;
    }): RegularNote => {
      const now = Date.now();
      const resolvedTitle = params.title.trim() || 'Untitled Note';
      const targetId = params.id || createId();
      let savedNote: RegularNote = {
        id: targetId,
        title: resolvedTitle,
        content: params.content,
        contentHtml: params.contentHtml ?? '',
        createdAt: now,
        updatedAt: now,
        isPinned: params.isPinned ?? false,
        isFavorite: params.isFavorite ?? false,
        color: params.color ?? settings.defaultNoteColor,
        isTrashed: false,
        trashedAt: null,
      };

      setRegularNotes((prev) => {
        const existing = prev.find((n) => n.id === targetId);
        if (existing) {
          savedNote = {
            ...existing,
            title: resolvedTitle,
            content: params.content,
            contentHtml: params.contentHtml ?? existing.contentHtml ?? '',
            isPinned: params.isPinned ?? existing.isPinned,
            isFavorite: params.isFavorite ?? existing.isFavorite ?? false,
            color: params.color ?? existing.color,
            updatedAt: now,
          };
          return prev.map((n) => (n.id === targetId ? savedNote : n));
        }
        return [savedNote, ...prev];
      });

      return savedNote;
    },
    [settings.defaultNoteColor]
  );

  const togglePinRegularNote = useCallback((id: string) => {
    const now = Date.now();
    setRegularNotes((prev) =>
      prev.map((n) => (n.id === id ? { ...n, isPinned: !n.isPinned, updatedAt: now } : n))
    );
  }, []);

  const toggleFavoriteRegularNote = useCallback((id: string) => {
    const now = Date.now();
    setRegularNotes((prev) =>
      prev.map((n) => (n.id === id ? { ...n, isFavorite: !n.isFavorite, updatedAt: now } : n))
    );
  }, []);

  const renameRegularNote = useCallback((id: string, newTitle: string) => {
    const now = Date.now();
    const resolved = newTitle.trim() || 'Untitled Note';
    setRegularNotes((prev) =>
      prev.map((n) => (n.id === id ? { ...n, title: resolved, updatedAt: now } : n))
    );
  }, []);

  const duplicateRegularNote = useCallback((id: string) => {
    const now = Date.now();
    setRegularNotes((prev) => {
      const src = prev.find((n) => n.id === id);
      if (!src) return prev;
      const copy: RegularNote = {
        ...src,
        id: createId(),
        title: `${src.title} (Copy)`,
        createdAt: now,
        updatedAt: now,
        isPinned: false,
        isTrashed: false,
        trashedAt: null,
      };
      return [copy, ...prev];
    });
  }, []);

  const moveRegularNoteToTrash = useCallback((id: string) => {
    const now = Date.now();
    setRegularNotes((prev) =>
      prev.map((n) =>
        n.id === id ? { ...n, isTrashed: true, isPinned: false, trashedAt: now } : n
      )
    );
  }, []);

  const bulkMoveToTrash = useCallback((ids: Set<string>) => {
    const now = Date.now();
    setRegularNotes((prev) =>
      prev.map((n) =>
        ids.has(n.id) ? { ...n, isTrashed: true, isPinned: false, trashedAt: now } : n
      )
    );
  }, []);

  const restoreRegularNote = useCallback((id: string) => {
    const now = Date.now();
    setRegularNotes((prev) =>
      prev.map((n) =>
        n.id === id ? { ...n, isTrashed: false, trashedAt: null, updatedAt: now } : n
      )
    );
  }, []);

  const deleteRegularNotePermanently = useCallback((id: string) => {
    setRegularNotes((prev) => prev.filter((n) => n.id !== id));
  }, []);

  const bulkDeletePermanently = useCallback((ids: Set<string>) => {
    setRegularNotes((prev) => prev.filter((n) => !ids.has(n.id)));
  }, []);

  const emptyTrash = useCallback(() => {
    setRegularNotes((prev) => prev.filter((n) => !n.isTrashed));
  }, []);

  const updateSettings = useCallback((patch: Partial<EdgeNoteSettings>) => {
    setSettings((prev) => ({ ...prev, ...patch }));
  }, []);

  const exportBackupJson = useCallback(() => {
    return JSON.stringify(
      {
        app: 'EdgeNote',
        version: 2,
        exportedAt: Date.now(),
        dailyNotes,
        quickEntries,
        regularNotes,
      },
      null,
      2
    );
  }, [dailyNotes, quickEntries, regularNotes]);

  const importBackupJson = useCallback((raw: string): number => {
    const parsed = JSON.parse(raw);
    let count = 0;

    if (Array.isArray(parsed.dailyNotes)) {
      setDailyNotes((prev) => {
        const existingDates = new Set(prev.map((d) => d.noteDate));
        const additions = (parsed.dailyNotes as DailyNoteDocument[]).filter(
          (d) => d.id && d.noteDate && !existingDates.has(d.noteDate)
        );
        return [...additions, ...prev];
      });
    }

    if (Array.isArray(parsed.quickEntries)) {
      setQuickEntries((prev) => {
        const existingIds = new Set(prev.map((e) => e.id));
        const additions = (parsed.quickEntries as QuickNoteEntry[]).filter(
          (e) => e.id && e.dailyNoteId && !existingIds.has(e.id)
        );
        count += additions.length;
        return [...additions, ...prev];
      });
    }

    if (Array.isArray(parsed.regularNotes)) {
      setRegularNotes((prev) => {
        const existingIds = new Set(prev.map((r) => r.id));
        const additions = (parsed.regularNotes as RegularNote[]).filter(
          (r) => r.id && !existingIds.has(r.id)
        );
        count += additions.length;
        return [...additions, ...prev];
      });
    }

    return count;
  }, []);

  const clearAllData = useCallback(() => {
    setDailyNotes([]);
    setQuickEntries([]);
    setRegularNotes([]);
    setDraft(null);
  }, []);

  return {
    dailyNotes,
    quickEntries,
    regularNotes,
    settings,
    draft,
    setDraft,
    saveQuickEntry,
    togglePinQuickEntry,
    deleteQuickEntry,
    saveRegularNote,
    togglePinRegularNote,
    toggleFavoriteRegularNote,
    renameRegularNote,
    duplicateRegularNote,
    moveRegularNoteToTrash,
    bulkMoveToTrash,
    restoreRegularNote,
    deleteRegularNotePermanently,
    bulkDeletePermanently,
    emptyTrash,
    updateSettings,
    exportBackupJson,
    importBackupJson,
    clearAllData,
  };
}
