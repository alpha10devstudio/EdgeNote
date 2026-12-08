import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeftRight,
  Book,
  Check,
  ChevronUp,
  ClipboardPaste,
  Copy,
  Eraser,
  EyeOff,
  NotebookPen,
  Palette,
  Pin,
  Plus,
  Redo2,
  Save,
  Search,
  Undo2,
  X,
} from 'lucide-react';
import {
  EdgeNoteSettings,
  NOTE_COLORS,
  QuickDraft,
  QuickNoteEntry,
  RegularNote,
} from '../types/edgenote';
import { formatShortDateTime } from '../utils/dateUtils';

export type FloatingOverlayMode = 'HANDLE' | 'ACTION_BAR' | 'QUICK_PANEL' | 'QUICK_LIST';

interface FloatingOverlayProps {
  mode: FloatingOverlayMode;
  onModeChange: (mode: FloatingOverlayMode) => void;
  settings: EdgeNoteSettings;
  onUpdateSettings: (patch: Partial<EdgeNoteSettings>) => void;
  quickEntries: QuickNoteEntry[];
  regularNotes: RegularNote[];
  draft: QuickDraft | null;
  onSetDraft: (draft: QuickDraft | null) => void;
  onSaveQuickEntry: (params: {
    entryId: string | null;
    title: string;
    content: string;
    isPinned?: boolean;
    color?: string;
  }) => QuickNoteEntry;
  onSaveRegularNote: (params: {
    id: string | null;
    title: string;
    content: string;
    isPinned?: boolean;
    color?: string;
  }) => RegularNote;
  onNotify: (message: string) => void;
}

export const FloatingOverlay: React.FC<FloatingOverlayProps> = ({
  mode,
  onModeChange,
  settings,
  onUpdateSettings,
  quickEntries,
  regularNotes,
  draft,
  onSetDraft,
  onSaveQuickEntry,
  onSaveRegularNote,
  onNotify,
}) => {
  const [isHandleActive, setIsHandleActive] = useState(false);
  const [dragYPercent, setDragYPercent] = useState(settings.handleYPercent);

  // Quick Panel state
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editingIsRegular, setEditingIsRegular] = useState(false);
  const [title, setTitle] = useState('');
  const [content, setContent] = useState('');
  const [isPinned, setIsPinned] = useState(false);
  const [noteColor, setNoteColor] = useState(settings.defaultNoteColor);
  const [saveState, setSaveState] = useState<'idle' | 'editing' | 'saving' | 'saved'>('idle');
  const [undoStack, setUndoStack] = useState<string[]>([]);
  const [redoStack, setRedoStack] = useState<string[]>([]);
  const [showColorMenu, setShowColorMenu] = useState(false);
  const [showClearConfirm, setShowClearConfirm] = useState(false);
  const [listQuery, setListQuery] = useState('');

  const contentRef = useRef<HTMLTextAreaElement | null>(null);
  const pointerState = useRef<{
    startX: number;
    startY: number;
    startPercent: number;
    moved: boolean;
    longPressFired: boolean;
    timer: number | null;
  }>({
    startX: 0,
    startY: 0,
    startPercent: settings.handleYPercent,
    moved: false,
    longPressFired: false,
    timer: null,
  });

  const panelDragRef = useRef<number | null>(null);

  useEffect(() => {
    setDragYPercent(settings.handleYPercent);
  }, [settings.handleYPercent]);

  const openPanelBlank = () => {
    setEditingId(null);
    setEditingIsRegular(false);
    setTitle('');
    setContent('');
    setIsPinned(false);
    setNoteColor(settings.defaultNoteColor);
    setUndoStack([]);
    setRedoStack([]);
    setSaveState('idle');
    setShowColorMenu(false);
    setShowClearConfirm(false);
    onModeChange('QUICK_PANEL');
  };

  const openPanelWithDraftOrBlank = () => {
    if (draft && (draft.content.trim() || (draft.title.trim() && draft.title !== 'Untitled Note'))) {
      setEditingId(draft.targetId);
      setEditingIsRegular(draft.isRegularNote);
      setTitle(draft.title);
      setContent(draft.content);
      setIsPinned(draft.isPinned);
      setNoteColor(draft.color);
      setUndoStack([]);
      setRedoStack([]);
      setSaveState('saved');
      onModeChange('QUICK_PANEL');
    } else {
      openPanelBlank();
    }
  };

  const openQuickEntryInPanel = (entry: QuickNoteEntry) => {
    setEditingId(entry.id);
    setEditingIsRegular(false);
    setTitle(entry.title);
    setContent(entry.content);
    setIsPinned(entry.isPinned);
    setNoteColor(entry.color);
    setUndoStack([]);
    setRedoStack([]);
    setSaveState('saved');
    onModeChange('QUICK_PANEL');
  };

  const openRegularNoteInPanel = (note: RegularNote) => {
    setEditingId(note.id);
    setEditingIsRegular(true);
    setTitle(note.title);
    setContent(note.content);
    setIsPinned(note.isPinned);
    setNoteColor(note.color);
    setUndoStack([]);
    setRedoStack([]);
    setSaveState('saved');
    onModeChange('QUICK_PANEL');
  };

  const persistPanelNow = (explicit = false): string | null => {
    if (!editingId && !content.trim() && !title.trim()) return null;
    setSaveState('saving');
    let savedId = editingId;
    if (editingIsRegular) {
      const saved = onSaveRegularNote({
        id: editingId,
        title,
        content,
        isPinned,
        color: noteColor,
      });
      savedId = saved.id;
    } else {
      const saved = onSaveQuickEntry({
        entryId: editingId,
        title,
        content,
        isPinned,
        color: noteColor,
      });
      savedId = saved.id;
    }
    setEditingId(savedId);
    onSetDraft({
      targetId: savedId,
      isRegularNote: editingIsRegular,
      title,
      content,
      isPinned,
      color: noteColor,
    });
    setSaveState('saved');
    if (explicit) {
      onNotify(editingIsRegular ? 'Note saved' : 'Saved to Today’s Daily Quick Notes');
    }
    return savedId;
  };

  // Focus editor when panel opens
  useEffect(() => {
    if (mode === 'QUICK_PANEL' && settings.autoFocus) {
      const t = window.setTimeout(() => {
        contentRef.current?.focus();
      }, 60);
      return () => window.clearTimeout(t);
    }
  }, [mode, settings.autoFocus]);

  // Debounced Auto-save
  useEffect(() => {
    if (mode !== 'QUICK_PANEL' || !settings.autoSave) return;
    if (!editingId && !content.trim() && !title.trim()) return;

    setSaveState('editing');
    const timer = window.setTimeout(() => {
      persistPanelNow(false);
    }, settings.autoSaveIntervalMs);

    return () => window.clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [title, content, isPinned, noteColor, mode, settings.autoSave, settings.autoSaveIntervalMs]);

  const handleMinimize = () => {
    persistPanelNow(false);
    onModeChange('HANDLE');
  };

  const handleClosePanel = () => {
    persistPanelNow(false);
    onSetDraft(null);
    setEditingId(null);
    setTitle('');
    setContent('');
    onModeChange('HANDLE');
  };

  const handlePasteAndSave = async () => {
    try {
      const clipText = (await navigator.clipboard.readText()).trim();
      if (!clipText) {
        onNotify('Clipboard is empty');
        onModeChange('HANDLE');
        return;
      }
      onSaveQuickEntry({
        entryId: null,
        title: 'Clipboard Note',
        content: clipText,
        isPinned: false,
        color: settings.defaultNoteColor,
      });
      onNotify('Clipboard saved to Today’s Daily Quick Notes');
      onModeChange('HANDLE');
    } catch {
      onNotify('Clipboard access blocked by browser — paste inside Quick Note instead');
      openPanelBlank();
    }
  };

  // Handle pointer gestures (Single Tap, Swipe Inward, Long Press, Vertical Drag)
  const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    e.currentTarget.setPointerCapture(e.pointerId);
    setIsHandleActive(true);
    pointerState.current = {
      startX: e.clientX,
      startY: e.clientY,
      startPercent: dragYPercent,
      moved: false,
      longPressFired: false,
      timer: window.setTimeout(() => {
        pointerState.current.longPressFired = true;
        setIsHandleActive(false);
        onModeChange('ACTION_BAR');
      }, 380),
    };
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!isHandleActive) return;
    const dx = e.clientX - pointerState.current.startX;
    const dy = e.clientY - pointerState.current.startY;
    if (Math.abs(dx) > 8 || Math.abs(dy) > 8) {
      pointerState.current.moved = true;
      if (pointerState.current.timer) {
        window.clearTimeout(pointerState.current.timer);
        pointerState.current.timer = null;
      }
    }

    const inward = settings.handleSide === 'RIGHT' ? -dx : dx;
    if (inward > 28 && Math.abs(dx) > Math.abs(dy)) {
      setIsHandleActive(false);
      openPanelWithDraftOrBlank();
      return;
    }

    if (!settings.positionLocked && Math.abs(dy) > Math.abs(dx)) {
      const vh = window.innerHeight || 800;
      const nextPercent = Math.min(85, Math.max(8, pointerState.current.startPercent + (dy / vh) * 100));
      setDragYPercent(nextPercent);
    }
  };

  const handlePointerUp = () => {
    if (pointerState.current.timer) {
      window.clearTimeout(pointerState.current.timer);
      pointerState.current.timer = null;
    }
    setIsHandleActive(false);

    if (pointerState.current.longPressFired) return;

    if (!pointerState.current.moved) {
      openPanelWithDraftOrBlank();
    } else if (!settings.positionLocked) {
      onUpdateSettings({ handleYPercent: Math.round(dragYPercent) });
    }
  };

  const baseHeightPx = settings.handleSize === 'SMALL' ? 48 : settings.handleSize === 'LARGE' ? 68 : 56;
  const activeHeightPx = baseHeightPx + 14;

  const filteredEntries = useMemo(() => {
    const q = listQuery.trim().toLowerCase();
    return [...quickEntries]
      .sort((a, b) => b.updatedAt - a.updatedAt)
      .filter((e) => !q || e.title.toLowerCase().includes(q) || e.content.toLowerCase().includes(q));
  }, [quickEntries, listQuery]);

  const filteredRegular = useMemo(() => {
    const q = listQuery.trim().toLowerCase();
    return [...regularNotes]
      .filter((n) => !n.isTrashed)
      .sort((a, b) => b.updatedAt - a.updatedAt)
      .filter((n) => !q || n.title.toLowerCase().includes(q) || n.content.toLowerCase().includes(q));
  }, [regularNotes, listQuery]);

  if (!settings.handleEnabled && mode === 'HANDLE') {
    return null;
  }

  return (
    <>
      {/* 1. Floating Edge Handle */}
      {mode === 'HANDLE' && settings.handleEnabled && (
        <div
          role="button"
          tabIndex={0}
          aria-label="EdgeNote Floating Handle. Tap or swipe inward for Quick Note, long press for Quick Actions."
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ' ') openPanelWithDraftOrBlank();
          }}
          onContextMenu={(e) => {
            e.preventDefault();
            onModeChange('ACTION_BAR');
          }}
          onPointerDown={handlePointerDown}
          onPointerMove={handlePointerMove}
          onPointerUp={handlePointerUp}
          onPointerCancel={handlePointerUp}
          style={{ top: `${dragYPercent}%` }}
          className={`fixed z-50 -translate-y-1/2 touch-none select-none cursor-pointer flex items-center py-3 ${
            settings.handleSide === 'RIGHT' ? 'right-0 pl-3 pr-0.5 justify-end' : 'left-0 pr-3 pl-0.5 justify-start'
          }`}
        >
          <div
            style={{
              width: isHandleActive ? '14px' : '6px',
              height: isHandleActive ? `${activeHeightPx}px` : `${baseHeightPx}px`,
              backgroundColor: settings.handleColor,
              opacity: isHandleActive ? 1 : settings.handleOpacity,
            }}
            className="rounded-full transition-all duration-150 ease-out"
          />
        </div>
      )}

      {/* 2. Horizontal Quick Action Bar (Exact 5 Icons, Capsule #27365F, Zero Text Labels) */}
      {mode === 'ACTION_BAR' && (
        <div
          className="fixed inset-0 z-50"
          onClick={() => onModeChange('HANDLE')}
        >
          <div
            style={{ top: `${dragYPercent}%` }}
            onClick={(e) => e.stopPropagation()}
            className={`fixed -translate-y-1/2 flex items-center gap-1.5 px-2.5 py-1.5 rounded-full bg-[#27365F] shadow-xl transition-transform duration-150 ${
              settings.handleSide === 'RIGHT' ? 'right-4' : 'left-4'
            }`}
          >
            <button
              type="button"
              onClick={openPanelBlank}
              aria-label="New Note"
              title="New Note"
              className="w-12 h-12 rounded-full flex items-center justify-center text-white hover:bg-white/10 active:scale-95 transition"
            >
              <NotebookPen className="w-6 h-6" />
            </button>
            <button
              type="button"
              onClick={() => onModeChange('QUICK_LIST')}
              aria-label="All Notes"
              title="All Notes"
              className="w-12 h-12 rounded-full flex items-center justify-center text-white hover:bg-white/10 active:scale-95 transition"
            >
              <Book className="w-6 h-6" />
            </button>
            <button
              type="button"
              onClick={handlePasteAndSave}
              aria-label="Paste and Save"
              title="Paste and Save"
              className="w-12 h-12 rounded-full flex items-center justify-center text-white hover:bg-white/10 active:scale-95 transition"
            >
              <ClipboardPaste className="w-6 h-6" />
            </button>
            <button
              type="button"
              onClick={() => {
                onUpdateSettings({
                  handleSide: settings.handleSide === 'RIGHT' ? 'LEFT' : 'RIGHT',
                });
                onModeChange('HANDLE');
                onNotify(`Edge Handle moved to ${settings.handleSide === 'RIGHT' ? 'Left' : 'Right'}`);
              }}
              aria-label="Switch Side"
              title="Switch Side"
              className="w-12 h-12 rounded-full flex items-center justify-center text-white hover:bg-white/10 active:scale-95 transition"
            >
              <ArrowLeftRight className="w-6 h-6" />
            </button>
            <button
              type="button"
              onClick={() => {
                onUpdateSettings({ handleEnabled: false });
                onModeChange('HANDLE');
                onNotify('Floating Edge Handle hidden (re-enable in Settings)');
              }}
              aria-label="Hide Handle"
              title="Hide Handle"
              className="w-12 h-12 rounded-full flex items-center justify-center text-white hover:bg-white/10 active:scale-95 transition"
            >
              <EyeOff className="w-6 h-6" />
            </button>
          </div>
        </div>
      )}

      {/* 3. Quick Note Panel */}
      {mode === 'QUICK_PANEL' && (
        <div
          className="fixed inset-0 z-50 bg-black/45 flex justify-center items-start p-2.5 sm:p-4"
          onClick={() => {
            if (settings.outsideTapMinimize) handleMinimize();
          }}
        >
          <div
            onClick={(e) => e.stopPropagation()}
            style={{
              height: `${settings.panelHeightPercent}vh`,
              backgroundColor: noteColor ? noteColor : 'var(--edge-surface)',
            }}
            className="w-full max-w-2xl rounded-[20px] border border-[var(--edge-divider)] shadow-2xl flex flex-col overflow-hidden transition-all duration-200"
          >
            {/* Header (supports swipe down to minimize) */}
            <div
              onPointerDown={(e) => {
                panelDragRef.current = e.clientY;
              }}
              onPointerUp={(e) => {
                if (
                  settings.swipeDownMinimize &&
                  panelDragRef.current !== null &&
                  e.clientY - panelDragRef.current > 48
                ) {
                  handleMinimize();
                }
                panelDragRef.current = null;
              }}
              className="flex items-center justify-between px-4 py-2 border-b border-[var(--edge-divider)] select-none"
            >
              <div className="flex items-center gap-2.5 min-w-0">
                <NotebookPen className="w-5 h-5 text-[var(--edge-accent)] shrink-0" />
                <div className="min-w-0">
                  <div className="text-sm font-semibold text-[var(--edge-text)] truncate">
                    Quick Note
                  </div>
                  <div className="text-xs text-[var(--edge-muted)] flex items-center gap-1.5">
                    <span>{editingIsRegular ? 'Regular Note' : 'Daily Quick Note · Today'}</span>
                    {saveState === 'saved' && (
                      <>
                        <span aria-hidden="true">·</span>
                        <span className="text-[var(--edge-success)] inline-flex items-center gap-1">
                          <Check className="w-3 h-3" /> Saved
                        </span>
                      </>
                    )}
                    {saveState === 'editing' && (
                      <>
                        <span aria-hidden="true">·</span>
                        <span>Saving...</span>
                      </>
                    )}
                  </div>
                </div>
              </div>

              <div className="flex items-center">
                <button
                  type="button"
                  onClick={() => {
                    persistPanelNow(false);
                    onModeChange('QUICK_LIST');
                  }}
                  aria-label="All Notes"
                  title="All Notes"
                  className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] hover:bg-black/10 dark:hover:bg-white/10 transition"
                >
                  <Book className="w-5 h-5" />
                </button>
                <button
                  type="button"
                  onClick={handleMinimize}
                  aria-label="Minimize Quick Note"
                  title="Minimize"
                  className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] hover:bg-black/10 dark:hover:bg-white/10 transition"
                >
                  <ChevronUp className="w-5 h-5" />
                </button>
                <button
                  type="button"
                  onClick={handleClosePanel}
                  aria-label="Close Quick Note"
                  title="Close"
                  className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] hover:bg-black/10 dark:hover:bg-white/10 transition"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
            </div>

            {/* Note Title Input */}
            <input
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Untitled Note"
              aria-label="Note Title"
              className="w-full px-4 py-2.5 bg-transparent text-base font-semibold text-[var(--edge-text)] placeholder:text-[var(--edge-muted)] border-b border-[var(--edge-divider)]/60 focus:outline-none"
            />

            {/* Main Multiline Text Editor */}
            <div className="relative flex-1 min-h-0 flex flex-col">
              <textarea
                ref={contentRef}
                value={content}
                onChange={(e) => {
                  const next = e.target.value;
                  setUndoStack((prev) => [...prev.slice(-39), content]);
                  setRedoStack([]);
                  setContent(next);
                }}
                placeholder="Write quick note in Bangla or English..."
                aria-label="Quick Note Content"
                className="w-full flex-1 min-h-0 px-4 py-3 pb-10 bg-transparent resize-none overflow-y-auto overscroll-contain text-[15px] leading-relaxed text-[var(--edge-text)] placeholder:text-[var(--edge-muted)] focus:outline-none"
              />
              <div className="px-4 pb-1.5 text-right text-[11px] font-mono-tabular text-[var(--edge-muted)]">
                {content.length} chars
              </div>
            </div>

            {/* Optional Color Row */}
            {showColorMenu && (
              <div className="px-4 py-2 bg-[var(--edge-secondary)] border-t border-[var(--edge-divider)] flex items-center gap-2.5 overflow-x-auto">
                {NOTE_COLORS.map((c) => (
                  <button
                    key={c.label}
                    type="button"
                    aria-label={`Color ${c.label}`}
                    onClick={() => {
                      setNoteColor(c.value);
                      setShowColorMenu(false);
                    }}
                    style={{ backgroundColor: c.value || 'var(--edge-surface)' }}
                    className={`w-7 h-7 rounded-full border shrink-0 ${
                      noteColor === c.value
                        ? 'border-2 border-[var(--edge-accent)]'
                        : 'border-[var(--edge-divider)]'
                    }`}
                  />
                ))}
              </div>
            )}

            {/* Clear Confirmation Strip */}
            {showClearConfirm && (
              <div className="px-4 py-2 bg-[var(--edge-secondary)] border-t border-[var(--edge-divider)] flex items-center justify-between gap-2">
                <span className="text-xs text-[var(--edge-text)]">
                  Clear editor text? Saved notes stay safe.
                </span>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => setShowClearConfirm(false)}
                    className="px-3 py-1.5 text-xs rounded-lg text-[var(--edge-muted)] hover:bg-white/5"
                  >
                    Cancel
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setUndoStack((prev) => [...prev, content]);
                      setContent('');
                      setShowClearConfirm(false);
                    }}
                    className="px-3 py-1.5 text-xs rounded-lg bg-[#EF5350] text-white font-medium"
                  >
                    Clear
                  </button>
                </div>
              </div>
            )}

            {/* 7-Icon Editor Action Bar */}
            <div className="px-2 py-1 border-t border-[var(--edge-divider)] flex items-center justify-between">
              <button
                type="button"
                disabled={undoStack.length === 0}
                onClick={() => {
                  const prev = undoStack[undoStack.length - 1];
                  if (prev === undefined) return;
                  setUndoStack((s) => s.slice(0, -1));
                  setRedoStack((s) => [...s, content]);
                  setContent(prev);
                }}
                aria-label="Undo"
                title="Undo"
                className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] disabled:opacity-30 hover:bg-black/10 dark:hover:bg-white/10"
              >
                <Undo2 className="w-5 h-5" />
              </button>
              <button
                type="button"
                disabled={redoStack.length === 0}
                onClick={() => {
                  const next = redoStack[redoStack.length - 1];
                  if (next === undefined) return;
                  setRedoStack((s) => s.slice(0, -1));
                  setUndoStack((s) => [...s, content]);
                  setContent(next);
                }}
                aria-label="Redo"
                title="Redo"
                className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] disabled:opacity-30 hover:bg-black/10 dark:hover:bg-white/10"
              >
                <Redo2 className="w-5 h-5" />
              </button>
              <button
                type="button"
                onClick={() => setShowClearConfirm((v) => !v)}
                aria-label="Clear Editor"
                title="Clear"
                className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-muted)] hover:text-[var(--edge-error)] hover:bg-black/10 dark:hover:bg-white/10"
              >
                <Eraser className="w-5 h-5" />
              </button>
              <button
                type="button"
                onClick={() => {
                  navigator.clipboard?.writeText(content);
                  onNotify('Note content copied');
                }}
                aria-label="Copy Content"
                title="Copy"
                className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] hover:bg-black/10 dark:hover:bg-white/10"
              >
                <Copy className="w-5 h-5" />
              </button>
              <button
                type="button"
                onClick={() => setIsPinned((v) => !v)}
                aria-label={isPinned ? 'Unpin Note' : 'Pin Note'}
                title="Pin"
                className={`w-11 h-11 rounded-xl flex items-center justify-center hover:bg-black/10 dark:hover:bg-white/10 ${
                  isPinned ? 'text-[var(--edge-accent)]' : 'text-[var(--edge-muted)]'
                }`}
              >
                <Pin className="w-5 h-5" />
              </button>
              <button
                type="button"
                onClick={() => setShowColorMenu((v) => !v)}
                aria-label="Note Color"
                title="Color"
                className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] hover:bg-black/10 dark:hover:bg-white/10"
              >
                <Palette className="w-5 h-5" />
              </button>
              <button
                type="button"
                onClick={() => persistPanelNow(true)}
                aria-label="Save Note"
                title="Save"
                className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-success)] hover:bg-black/10 dark:hover:bg-white/10"
              >
                <Save className="w-5 h-5" />
              </button>
            </div>
          </div>
        </div>
      )}

      {/* 4. Compact Quick Notes List */}
      {mode === 'QUICK_LIST' && (
        <div
          className="fixed inset-0 z-50 bg-black/45 flex justify-center items-start p-2.5 sm:p-4"
          onClick={() => onModeChange('HANDLE')}
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-2xl max-h-[70vh] rounded-[20px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] shadow-2xl flex flex-col overflow-hidden"
          >
            <div className="flex items-center justify-between px-4 py-2.5 border-b border-[var(--edge-divider)]">
              <div className="flex items-center gap-2">
                <Book className="w-5 h-5 text-[var(--edge-accent)]" />
                <span className="text-sm font-semibold text-[var(--edge-text)]">Quick Notes List</span>
              </div>
              <div className="flex items-center gap-1">
                <button
                  type="button"
                  onClick={openPanelBlank}
                  className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-medium text-[var(--edge-accent)] hover:bg-black/10 dark:hover:bg-white/10"
                >
                  <Plus className="w-4 h-4" />
                  <span>New Note</span>
                </button>
                <button
                  type="button"
                  onClick={() => onModeChange('HANDLE')}
                  aria-label="Close List"
                  className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] hover:bg-black/10 dark:hover:bg-white/10"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
            </div>

            <div className="p-3 border-b border-[var(--edge-divider)]">
              <div className="flex items-center gap-2 px-3 py-2 rounded-xl bg-[var(--edge-secondary)] border border-[var(--edge-divider)]">
                <Search className="w-4 h-4 text-[var(--edge-muted)] shrink-0" />
                <input
                  type="text"
                  value={listQuery}
                  onChange={(e) => setListQuery(e.target.value)}
                  placeholder="Search quick entries and notes..."
                  className="w-full bg-transparent text-sm text-[var(--edge-text)] placeholder:text-[var(--edge-muted)] focus:outline-none"
                />
              </div>
            </div>

            <div className="flex-1 overflow-y-auto p-3 space-y-4">
              {filteredEntries.length === 0 && filteredRegular.length === 0 ? (
                <div className="py-10 text-center text-sm text-[var(--edge-muted)]">
                  No saved notes yet. Tap New Note to start writing.
                </div>
              ) : (
                <>
                  {filteredEntries.length > 0 && (
                    <div className="space-y-2">
                      <div className="text-xs font-medium text-[var(--edge-accent)] px-1">
                        Daily Quick Entries
                      </div>
                      {filteredEntries.map((entry) => (
                        <button
                          key={entry.id}
                          type="button"
                          onClick={() => openQuickEntryInPanel(entry)}
                          className="w-full text-left p-3 rounded-[14px] bg-[var(--edge-secondary)] hover:border-[var(--edge-accent)] border border-[var(--edge-divider)] transition"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <span className="text-sm font-medium text-[var(--edge-text)] truncate">
                              {entry.title || 'Untitled Note'}
                            </span>
                            {entry.isPinned && <Pin className="w-3.5 h-3.5 text-[var(--edge-accent)] shrink-0" />}
                          </div>
                          {entry.content && (
                            <p className="text-xs text-[var(--edge-muted)] line-clamp-2 mt-1">
                              {entry.content}
                            </p>
                          )}
                          <div className="text-[11px] font-mono-tabular text-[var(--edge-muted)] mt-1.5">
                            {formatShortDateTime(entry.updatedAt)}
                          </div>
                        </button>
                      ))}
                    </div>
                  )}

                  {filteredRegular.length > 0 && (
                    <div className="space-y-2">
                      <div className="text-xs font-medium text-[var(--edge-accent)] px-1">
                        My Notes
                      </div>
                      {filteredRegular.map((note) => (
                        <button
                          key={note.id}
                          type="button"
                          onClick={() => openRegularNoteInPanel(note)}
                          className="w-full text-left p-3 rounded-[14px] bg-[var(--edge-secondary)] hover:border-[var(--edge-accent)] border border-[var(--edge-divider)] transition"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <span className="text-sm font-medium text-[var(--edge-text)] truncate">
                              {note.title || 'Untitled Note'}
                            </span>
                            {note.isPinned && <Pin className="w-3.5 h-3.5 text-[var(--edge-accent)] shrink-0" />}
                          </div>
                          {note.content && (
                            <p className="text-xs text-[var(--edge-muted)] line-clamp-2 mt-1">
                              {note.content}
                            </p>
                          )}
                          <div className="text-[11px] font-mono-tabular text-[var(--edge-muted)] mt-1.5">
                            {formatShortDateTime(note.updatedAt)}
                          </div>
                        </button>
                      ))}
                    </div>
                  )}
                </>
              )}
            </div>
          </div>
        </div>
      )}
    </>
  );
};
