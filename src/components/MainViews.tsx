import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  ArrowUpDown,
  Calendar,
  Check,
  Copy,
  Download,
  Edit3,
  EyeOff,
  FilePlus2,
  Files,
  LayoutGrid,
  List,
  MoreVertical,
  NotebookPen,
  Palette,
  Pin,
  Plus,
  RotateCcw,
  Save,
  Search,
  Share2,
  ShieldCheck,
  Smartphone,
  Star,
  Trash2,
  Undo2,
  Upload,
  X,
} from 'lucide-react';
import { EdgeNoteLogoSymbol, OpenTrashBinIcon } from './BrandSplash';
import { RichNoteEditor } from './RichNoteEditor';
import {
  ACCENT_COLORS,
  DailyNoteDocument,
  EdgeNoteSettings,
  NOTE_COLORS,
  NoteFilter,
  QuickNoteEntry,
  RegularNote,
  SortOption,
} from '../types/edgenote';
import {
  formatFullDateTime,
  formatShortDateTime,
  formatTime,
  friendlyDailyLabel,
  recentGroupLabel,
  sortRegularNotes,
} from '../utils/dateUtils';

/* ---------------- Shared Reusable Components ---------------- */

export const SearchInput: React.FC<{
  value: string;
  onChange: (val: string) => void;
  placeholder?: string;
}> = ({ value, onChange, placeholder = 'Search notes and daily entries...' }) => (
  <div className="flex items-center gap-2.5 px-3.5 py-2.5 rounded-[14px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] focus-within:border-[var(--edge-accent)] transition-colors">
    <Search className="w-4 h-4 text-[var(--edge-muted)] shrink-0" />
    <input
      type="text"
      value={value}
      onChange={(e) => onChange(e.target.value)}
      placeholder={placeholder}
      aria-label={placeholder}
      className="w-full bg-transparent text-sm text-[var(--edge-text)] placeholder:text-[var(--edge-muted)] focus:outline-none"
    />
    {value && (
      <button
        type="button"
        onClick={() => onChange('')}
        aria-label="Clear search"
        className="w-8 h-8 rounded-lg flex items-center justify-center text-[var(--edge-muted)] hover:text-[var(--edge-text)]"
      >
        <X className="w-4 h-4" />
      </button>
    )}
  </div>
);

const ConfirmModal: React.FC<{
  title: string;
  message: string;
  confirmLabel: string;
  onConfirm: () => void;
  onCancel: () => void;
}> = ({ title, message, confirmLabel, onConfirm, onCancel }) => (
  <div
    className="fixed inset-0 z-50 bg-black/55 flex items-center justify-center p-4"
    onClick={onCancel}
  >
    <div
      onClick={(e) => e.stopPropagation()}
      className="w-full max-w-sm rounded-[18px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-5 shadow-2xl space-y-4"
    >
      <h3 className="text-base font-semibold text-[var(--edge-text)]">{title}</h3>
      <p className="text-sm text-[var(--edge-muted)] leading-relaxed">{message}</p>
      <div className="flex justify-end gap-2 pt-1">
        <button
          type="button"
          onClick={onCancel}
          className="px-4 py-2 rounded-[12px] text-sm font-medium text-[var(--edge-muted)] hover:bg-black/5 dark:hover:bg-white/5"
        >
          Cancel
        </button>
        <button
          type="button"
          onClick={onConfirm}
          className="px-4 py-2 rounded-[12px] text-sm font-medium bg-[#EF5350] text-white hover:opacity-90"
        >
          {confirmLabel}
        </button>
      </div>
    </div>
  </div>
);

const NoteCard: React.FC<{
  note: RegularNote;
  compact: boolean;
  multiSelectMode: boolean;
  isSelected: boolean;
  onOpen: () => void;
  onToggleSelect: () => void;
  onStartMultiSelect: () => void;
  onTogglePin: () => void;
  onDuplicate: () => void;
  onShare: () => void;
  onTrash: () => void;
}> = ({
  note,
  compact,
  multiSelectMode,
  isSelected,
  onOpen,
  onToggleSelect,
  onStartMultiSelect,
  onTogglePin,
  onDuplicate,
  onShare,
  onTrash,
}) => {
  const [menuOpen, setMenuOpen] = useState(false);

  return (
    <div
      style={{
        backgroundColor: isSelected
          ? 'rgba(39, 54, 95, 0.35)'
          : note.color
            ? note.color
            : 'var(--edge-surface)',
      }}
      className={`relative rounded-[16px] border transition-colors ${
        isSelected ? 'border-[var(--edge-accent)]' : 'border-[var(--edge-divider)] hover:border-[var(--edge-accent)]/60'
      } ${compact ? 'p-3.5' : 'p-4'}`}
    >
      <div className="flex items-start justify-between gap-2">
        <button
          type="button"
          onClick={multiSelectMode ? onToggleSelect : onOpen}
          onContextMenu={(e) => {
            e.preventDefault();
            onStartMultiSelect();
          }}
          className="flex-1 min-w-0 text-left"
        >
          <div className="flex items-center gap-2">
            {multiSelectMode && (
              <span
                className={`w-4 h-4 rounded border flex items-center justify-center shrink-0 ${
                  isSelected
                    ? 'bg-[var(--edge-accent)] border-[var(--edge-accent)] text-[#101318]'
                    : 'border-[var(--edge-muted)]'
                }`}
              >
                {isSelected && <Check className="w-3 h-3" />}
              </span>
            )}
            <h3 className="text-[15px] font-semibold text-[var(--edge-text)] truncate">
              {note.title || 'Untitled Note'}
            </h3>
            {note.isFavorite && (
              <Star className="w-3.5 h-3.5 text-[#FCD34D] fill-[#FCD34D] shrink-0" />
            )}
            {note.isPinned && (
              <Pin className="w-3.5 h-3.5 text-[var(--edge-accent)] shrink-0" />
            )}
          </div>
          {note.content && (
            <p
              className={`mt-1.5 text-sm text-[var(--edge-muted)] leading-relaxed ${
                compact ? 'line-clamp-2' : 'line-clamp-3'
              }`}
            >
              {note.content}
            </p>
          )}
          <div className="mt-3 flex items-center gap-2 text-xs text-[var(--edge-muted)] font-mono-tabular">
            <span>{formatShortDateTime(note.updatedAt)}</span>
          </div>
        </button>

        <div className="relative shrink-0">
          <button
            type="button"
            onClick={() => setMenuOpen((v) => !v)}
            aria-label="Note options"
            className="w-10 h-10 -mr-2 -mt-1 rounded-xl flex items-center justify-center text-[var(--edge-muted)] hover:text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/5"
          >
            <MoreVertical className="w-4 h-4" />
          </button>

          {menuOpen && (
            <div
              onMouseLeave={() => setMenuOpen(false)}
              className="absolute right-0 top-10 z-30 w-44 rounded-[14px] bg-[var(--edge-secondary)] border border-[var(--edge-divider)] shadow-xl py-1"
            >
              <button
                type="button"
                onClick={() => {
                  setMenuOpen(false);
                  onOpen();
                }}
                className="w-full px-3 py-2 text-left text-sm text-[var(--edge-text)] hover:bg-white/5 flex items-center gap-2.5"
              >
                <Edit3 className="w-4 h-4" /> Edit
              </button>
              <button
                type="button"
                onClick={() => {
                  setMenuOpen(false);
                  onTogglePin();
                }}
                className="w-full px-3 py-2 text-left text-sm text-[var(--edge-text)] hover:bg-white/5 flex items-center gap-2.5"
              >
                <Pin className="w-4 h-4 text-[var(--edge-accent)]" />{' '}
                {note.isPinned ? 'Unpin' : 'Pin'}
              </button>
              <button
                type="button"
                onClick={() => {
                  setMenuOpen(false);
                  onDuplicate();
                }}
                className="w-full px-3 py-2 text-left text-sm text-[var(--edge-text)] hover:bg-white/5 flex items-center gap-2.5"
              >
                <Files className="w-4 h-4" /> Duplicate
              </button>
              <button
                type="button"
                onClick={() => {
                  setMenuOpen(false);
                  onShare();
                }}
                className="w-full px-3 py-2 text-left text-sm text-[var(--edge-text)] hover:bg-white/5 flex items-center gap-2.5"
              >
                <Share2 className="w-4 h-4" /> Share
              </button>
              <button
                type="button"
                onClick={() => {
                  setMenuOpen(false);
                  onTrash();
                }}
                className="w-full px-3 py-2 text-left text-sm text-[var(--edge-error)] hover:bg-white/5 flex items-center gap-2.5"
              >
                <OpenTrashBinIcon className="w-4 h-4" /> Move to Trash
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

/* ---------------- 1. Home View (Daily Quick Notes + My Notes) ---------------- */

export const HomeView: React.FC<{
  dailyNotes: DailyNoteDocument[];
  quickEntries: QuickNoteEntry[];
  regularNotes: RegularNote[];
  settings: EdgeNoteSettings;
  onOpenAllNotes: () => void;
  onOpenPinned: () => void;
  onOpenTrash: () => void;
  onCreateRegularNote: () => void;
  onOpenEditor: (kind: 'regular' | 'quick', id: string | null) => void;
  onOpenQuickPanel: () => void;
  onTogglePinRegular: (id: string) => void;
  onDuplicateRegular: (id: string) => void;
  onTrashRegular: (id: string) => void;
  onTogglePinQuick: (id: string) => void;
  onDeleteQuick: (id: string) => void;
  onShareNote: (note: RegularNote) => void;
}> = ({
  dailyNotes,
  quickEntries,
  regularNotes,
  settings,
  onOpenAllNotes,
  onOpenPinned,
  onOpenTrash,
  onCreateRegularNote,
  onOpenEditor,
  onOpenQuickPanel,
  onTogglePinRegular,
  onDuplicateRegular,
  onTrashRegular,
  onTogglePinQuick,
  onDeleteQuick,
  onShareNote,
}) => {
  const [query, setQuery] = useState('');
  const [selectedDate, setSelectedDate] = useState<string | null>(null);
  const [confirmTarget, setConfirmTarget] = useState<{
    kind: 'regular' | 'quick';
    id: string;
    label: string;
  } | null>(null);

  const q = query.trim().toLowerCase();

  const dailyGroups = useMemo(() => {
    const sortedDocs = [...dailyNotes].sort((a, b) => b.noteDate.localeCompare(a.noteDate));
    return sortedDocs
      .filter((d) => !selectedDate || d.noteDate === selectedDate)
      .map((doc) => {
        const entries = quickEntries
          .filter((e) => e.dailyNoteId === doc.id)
          .filter(
            (e) =>
              !q ||
              e.title.toLowerCase().includes(q) ||
              e.content.toLowerCase().includes(q)
          )
          .sort((a, b) => b.createdAt - a.createdAt);
        return { doc, entries };
      })
      .filter((g) => g.entries.length > 0);
  }, [dailyNotes, quickEntries, selectedDate, q]);

  const activeRegular = useMemo(
    () =>
      regularNotes
        .filter((n) => !n.isTrashed)
        .filter(
          (n) =>
            !q ||
            n.title.toLowerCase().includes(q) ||
            n.content.toLowerCase().includes(q)
        )
        .sort((a, b) => b.updatedAt - a.updatedAt),
    [regularNotes, q]
  );

  const pinnedRegular = useMemo(
    () => activeRegular.filter((n) => n.isPinned),
    [activeRegular]
  );

  const handleTrashRegular = (note: RegularNote) => {
    if (settings.confirmBeforeDelete) {
      setConfirmTarget({
        kind: 'regular',
        id: note.id,
        label: note.title || 'Untitled Note',
      });
    } else {
      onTrashRegular(note.id);
    }
  };

  const handleDeleteQuick = (entry: QuickNoteEntry) => {
    if (settings.confirmBeforeDelete) {
      setConfirmTarget({
        kind: 'quick',
        id: entry.id,
        label: entry.title || 'Quick Entry',
      });
    } else {
      onDeleteQuick(entry.id);
    }
  };

  return (
    <div className="space-y-6 pb-24">
      {/* Header (Launcher Icon + EdgeNote + Tagline on Left; Open Trash Bin on Right; Settings removed) */}
      <div className="flex items-center justify-between gap-4">
        <div className="flex items-center gap-3 min-w-0">
          <EdgeNoteLogoSymbol className="w-10 h-10 shrink-0" />
          <div className="min-w-0">
            <h1 className="text-2xl font-bold tracking-tight text-[var(--edge-text)] leading-tight">
              EdgeNote
            </h1>
            <p className="text-xs text-[var(--edge-muted)] mt-0.5 truncate">
              Quick Notes. Always Within Reach.
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={onOpenTrash}
          aria-label="Open Trash"
          className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-muted)] hover:text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/5 shrink-0"
        >
          <OpenTrashBinIcon className="w-5 h-5" />
        </button>
      </div>

      {/* Search */}
      <SearchInput value={query} onChange={setQuery} />

      {/* Section A: Daily Quick Notes */}
      <section className="space-y-3">
        <div className="flex items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-semibold text-[var(--edge-text)]">
              Daily Quick Notes
            </h2>
            <p className="text-xs text-[var(--edge-muted)]">
              Date-based quick entries from the Floating Edge Handle
            </p>
          </div>
          <div className="flex items-center gap-2">
            <label className="relative inline-flex items-center gap-1.5 px-3 py-2 rounded-[12px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-xs font-medium text-[var(--edge-text)] cursor-pointer hover:border-[var(--edge-accent)]">
              <Calendar className="w-3.5 h-3.5 text-[var(--edge-accent)]" />
              <span>{selectedDate ? friendlyDailyLabel(selectedDate) : 'Calendar'}</span>
              <input
                type="date"
                value={selectedDate || ''}
                onChange={(e) => setSelectedDate(e.target.value || null)}
                className="absolute inset-0 opacity-0 cursor-pointer"
                aria-label="Filter by calendar date"
              />
            </label>
            <button
              type="button"
              onClick={onOpenQuickPanel}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-[12px] bg-[#27365F] text-white text-xs font-medium hover:opacity-95 whitespace-nowrap"
            >
              <NotebookPen className="w-3.5 h-3.5" />
              <span>Quick Entry</span>
            </button>
          </div>
        </div>

        {/* Date Filter Buttons */}
        {dailyNotes.length > 0 && (
          <div className="flex items-center gap-2 overflow-x-auto pb-1">
            <button
              type="button"
              onClick={() => setSelectedDate(null)}
              className={`px-3 py-1.5 rounded-[12px] text-xs font-medium whitespace-nowrap transition-colors ${
                selectedDate === null
                  ? 'bg-[#27365F] text-white'
                  : 'bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-[var(--edge-muted)]'
              }`}
            >
              All Dates
            </button>
            {[...dailyNotes]
              .sort((a, b) => b.noteDate.localeCompare(a.noteDate))
              .map((doc) => (
                <button
                  key={doc.id}
                  type="button"
                  onClick={() =>
                    setSelectedDate(selectedDate === doc.noteDate ? null : doc.noteDate)
                  }
                  className={`px-3 py-1.5 rounded-[12px] text-xs font-medium whitespace-nowrap transition-colors ${
                    selectedDate === doc.noteDate
                      ? 'bg-[#27365F] text-white'
                      : 'bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-[var(--edge-muted)]'
                  }`}
                >
                  {friendlyDailyLabel(doc.noteDate)}
                </button>
              ))}
          </div>
        )}

        {dailyGroups.length === 0 ? (
          <div className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-6 text-center space-y-2">
            <NotebookPen className="w-7 h-7 text-[var(--edge-muted)] mx-auto" />
            <div className="text-sm font-medium text-[var(--edge-text)]">
              No daily quick entries {selectedDate ? `for ${friendlyDailyLabel(selectedDate)}` : 'yet'}
            </div>
            <p className="text-xs text-[var(--edge-muted)] max-w-md mx-auto">
              Tap or swipe the Floating Edge Handle on the edge of the screen to capture a quick note into today’s date document.
            </p>
          </div>
        ) : (
          <div className="space-y-3">
            {dailyGroups.map(({ doc, entries }) => (
              <div
                key={doc.id}
                className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-4 space-y-3"
              >
                <div className="flex items-center justify-between border-b border-[var(--edge-divider)] pb-2.5">
                  <div className="flex items-center gap-2">
                    <Calendar className="w-4 h-4 text-[var(--edge-accent)]" />
                    <span className="text-sm font-semibold text-[var(--edge-text)]">
                      {friendlyDailyLabel(doc.noteDate)}
                    </span>
                  </div>
                  <span className="text-xs text-[var(--edge-muted)] font-mono-tabular">
                    {entries.length} {entries.length === 1 ? 'entry' : 'entries'}
                  </span>
                </div>

                <div className="divide-y divide-[var(--edge-divider)]/60">
                  {entries.map((entry) => (
                    <div
                      key={entry.id}
                      className="py-2.5 first:pt-0 last:pb-0 flex items-start justify-between gap-3"
                    >
                      <button
                        type="button"
                        onClick={() => onOpenEditor('quick', entry.id)}
                        className="flex-1 min-w-0 text-left"
                      >
                        {entry.title && entry.title !== 'Untitled Note' && (
                          <div className="text-sm font-medium text-[var(--edge-text)] truncate">
                            {entry.title}
                          </div>
                        )}
                        <p className="text-sm text-[var(--edge-text)]/90 whitespace-pre-wrap break-words line-clamp-3">
                          {entry.content || '(Empty entry)'}
                        </p>
                        <div className="mt-1 text-xs text-[var(--edge-muted)] font-mono-tabular">
                          {formatTime(entry.updatedAt)}
                        </div>
                      </button>

                      <div className="flex items-center shrink-0">
                        <button
                          type="button"
                          onClick={() => onTogglePinQuick(entry.id)}
                          aria-label={entry.isPinned ? 'Unpin entry' : 'Pin entry'}
                          className={`w-10 h-10 rounded-xl flex items-center justify-center hover:bg-black/5 dark:hover:bg-white/5 ${
                            entry.isPinned ? 'text-[var(--edge-accent)]' : 'text-[var(--edge-muted)]'
                          }`}
                        >
                          <Pin className="w-4 h-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() => handleDeleteQuick(entry)}
                          aria-label="Delete entry"
                          className="w-10 h-10 rounded-xl flex items-center justify-center text-[var(--edge-error)] hover:bg-black/5 dark:hover:bg-white/5"
                        >
                          <Trash2 className="w-4 h-4" />
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Pinned Regular Notes Strip */}
      {pinnedRegular.length > 0 && !q && (
        <section className="space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-semibold text-[var(--edge-text)]">Pinned Notes</h2>
            <button
              type="button"
              onClick={onOpenPinned}
              className="text-xs font-medium text-[var(--edge-accent)] hover:underline"
            >
              See All
            </button>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {pinnedRegular.slice(0, 3).map((note) => (
              <NoteCard
                key={note.id}
                note={note}
                compact
                multiSelectMode={false}
                isSelected={false}
                onOpen={() => onOpenEditor('regular', note.id)}
                onToggleSelect={() => {}}
                onStartMultiSelect={() => {}}
                onTogglePin={() => onTogglePinRegular(note.id)}
                onDuplicate={() => onDuplicateRegular(note.id)}
                onShare={() => onShareNote(note)}
                onTrash={() => handleTrashRegular(note)}
              />
            ))}
          </div>
        </section>
      )}

      {/* Section B: My Notes (Regular Independent Notes) */}
      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-lg font-semibold text-[var(--edge-text)]">My Notes</h2>
            <p className="text-xs text-[var(--edge-muted)]">
              Standalone notes with independent titles, colors, and trash
            </p>
          </div>
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={onOpenAllNotes}
              className="text-xs font-medium text-[var(--edge-accent)] hover:underline whitespace-nowrap"
            >
              All Notes
            </button>
            <button
              type="button"
              onClick={onCreateRegularNote}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-[12px] bg-[var(--edge-accent)] text-[#101318] text-xs font-semibold hover:opacity-95 whitespace-nowrap"
            >
              <Plus className="w-4 h-4" />
              <span>New Note</span>
            </button>
          </div>
        </div>

        {activeRegular.length === 0 ? (
          <div className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-6 text-center space-y-2">
            <FilePlus2 className="w-7 h-7 text-[var(--edge-muted)] mx-auto" />
            <div className="text-sm font-medium text-[var(--edge-text)]">
              No regular notes yet
            </div>
            <p className="text-xs text-[var(--edge-muted)]">
              Create a standalone note for longer writing, checklists, or reference documents.
            </p>
          </div>
        ) : (
          <div
            className={
              settings.defaultView === 'GRID'
                ? 'grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3'
                : 'space-y-3'
            }
          >
            {activeRegular.slice(0, 9).map((note) => (
              <NoteCard
                key={note.id}
                note={note}
                compact={settings.compactCards}
                multiSelectMode={false}
                isSelected={false}
                onOpen={() => onOpenEditor('regular', note.id)}
                onToggleSelect={() => {}}
                onStartMultiSelect={() => {}}
                onTogglePin={() => onTogglePinRegular(note.id)}
                onDuplicate={() => onDuplicateRegular(note.id)}
                onShare={() => onShareNote(note)}
                onTrash={() => handleTrashRegular(note)}
              />
            ))}
          </div>
        )}
      </section>

      {confirmTarget && (
        <ConfirmModal
          title={
            confirmTarget.kind === 'quick' ? 'Delete quick entry?' : 'Move note to Trash?'
          }
          message={`"${confirmTarget.label}" will be ${
            confirmTarget.kind === 'quick'
              ? 'removed from its daily document.'
              : 'moved to Trash.'
          }`}
          confirmLabel={confirmTarget.kind === 'quick' ? 'Delete' : 'Move to Trash'}
          onConfirm={() => {
            if (confirmTarget.kind === 'quick') onDeleteQuick(confirmTarget.id);
            else onTrashRegular(confirmTarget.id);
            setConfirmTarget(null);
          }}
          onCancel={() => setConfirmTarget(null)}
        />
      )}
    </div>
  );
};

/* ---------------- 2. All Notes, Pinned, Recent, Trash Views ---------------- */

export const AllNotesView: React.FC<{
  notes: RegularNote[];
  settings: EdgeNoteSettings;
  onBack: () => void;
  onCreateNote: () => void;
  onOpenNote: (id: string) => void;
  onTogglePin: (id: string) => void;
  onDuplicate: (id: string) => void;
  onTrash: (id: string) => void;
  onBulkTrash: (ids: Set<string>) => void;
  onShareNote: (note: RegularNote) => void;
}> = ({
  notes,
  settings,
  onBack,
  onCreateNote,
  onOpenNote,
  onTogglePin,
  onDuplicate,
  onTrash,
  onBulkTrash,
  onShareNote,
}) => {
  const [query, setQuery] = useState('');
  const [viewMode, setViewMode] = useState(settings.defaultView);
  const [sortOption, setSortOption] = useState<SortOption>(settings.defaultSort);
  const [filter, setFilter] = useState<NoteFilter>('ALL');
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());
  const [confirmBulk, setConfirmBulk] = useState(false);

  const multiSelectMode = selectedIds.size > 0;

  const displayed = useMemo(() => {
    const q = query.trim().toLowerCase();
    const list = notes
      .filter((n) => !n.isTrashed)
      .filter((n) => {
        if (filter === 'PINNED' && !n.isPinned) return false;
        if (filter === 'UNPINNED' && n.isPinned) return false;
        if (!q) return true;
        return n.title.toLowerCase().includes(q) || n.content.toLowerCase().includes(q);
      });
    return sortRegularNotes(list, sortOption);
  }, [notes, query, filter, sortOption]);

  const toggleSelection = (id: string) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  return (
    <div className="space-y-4 pb-20">
      <div className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={multiSelectMode ? () => setSelectedIds(new Set()) : onBack}
            aria-label={multiSelectMode ? 'Cancel selection' : 'Back'}
            className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/5"
          >
            {multiSelectMode ? <X className="w-5 h-5" /> : <ArrowLeft className="w-5 h-5" />}
          </button>
          <h1 className="text-xl font-bold text-[var(--edge-text)]">
            {multiSelectMode ? `${selectedIds.size} selected` : 'All Notes'}
          </h1>
        </div>

        <div className="flex items-center gap-1.5">
          {multiSelectMode ? (
            <button
              type="button"
              onClick={() => {
                if (settings.confirmBeforeDelete) setConfirmBulk(true);
                else {
                  onBulkTrash(selectedIds);
                  setSelectedIds(new Set());
                }
              }}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-[12px] bg-[#EF5350] text-white text-xs font-medium"
            >
              <OpenTrashBinIcon className="w-4 h-4" />
              <span>Move to Trash</span>
            </button>
          ) : (
            <>
              <button
                type="button"
                onClick={() => setViewMode(viewMode === 'LIST' ? 'GRID' : 'LIST')}
                aria-label="Toggle Grid or List View"
                className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/5"
              >
                {viewMode === 'LIST' ? (
                  <LayoutGrid className="w-5 h-5" />
                ) : (
                  <List className="w-5 h-5" />
                )}
              </button>
              <select
                value={sortOption}
                onChange={(e) => setSortOption(e.target.value as SortOption)}
                aria-label="Sort notes"
                className="px-3 py-2 rounded-[12px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-xs text-[var(--edge-text)]"
              >
                <option value="RECENTLY_EDITED">Recently Edited</option>
                <option value="RECENTLY_CREATED">Recently Created</option>
                <option value="OLDEST_FIRST">Oldest First</option>
                <option value="ALPHA_ASC">Alphabetical A–Z</option>
                <option value="ALPHA_DESC">Alphabetical Z–A</option>
              </select>
              <button
                type="button"
                onClick={onCreateNote}
                className="inline-flex items-center gap-1.5 px-3 py-2 rounded-[12px] bg-[var(--edge-accent)] text-[#101318] text-xs font-semibold"
              >
                <Plus className="w-4 h-4" />
                <span>New</span>
              </button>
            </>
          )}
        </div>
      </div>

      <SearchInput value={query} onChange={setQuery} placeholder="Search all notes..." />

      <div className="flex items-center gap-2">
        {(['ALL', 'PINNED', 'UNPINNED'] as NoteFilter[]).map((f) => (
          <button
            key={f}
            type="button"
            onClick={() => setFilter(f)}
            className={`px-3 py-1.5 rounded-[12px] text-xs font-medium ${
              filter === f
                ? 'bg-[#27365F] text-white'
                : 'bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-[var(--edge-muted)]'
            }`}
          >
            {f === 'ALL' ? 'All Notes' : f === 'PINNED' ? 'Pinned' : 'Unpinned'}
          </button>
        ))}
      </div>

      {displayed.length === 0 ? (
        <div className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-10 text-center text-sm text-[var(--edge-muted)]">
          No notes match your filter.
        </div>
      ) : (
        <div
          className={
            viewMode === 'GRID'
              ? 'grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3'
              : 'space-y-3'
          }
        >
          {displayed.map((note) => (
            <NoteCard
              key={note.id}
              note={note}
              compact={settings.compactCards || viewMode === 'GRID'}
              multiSelectMode={multiSelectMode}
              isSelected={selectedIds.has(note.id)}
              onOpen={() => onOpenNote(note.id)}
              onToggleSelect={() => toggleSelection(note.id)}
              onStartMultiSelect={() => toggleSelection(note.id)}
              onTogglePin={() => onTogglePin(note.id)}
              onDuplicate={() => onDuplicate(note.id)}
              onShare={() => onShareNote(note)}
              onTrash={() => onTrash(note.id)}
            />
          ))}
        </div>
      )}

      {confirmBulk && (
        <ConfirmModal
          title={`Move ${selectedIds.size} notes to Trash?`}
          message="Selected notes can be restored anytime from Trash."
          confirmLabel="Move to Trash"
          onConfirm={() => {
            onBulkTrash(selectedIds);
            setSelectedIds(new Set());
            setConfirmBulk(false);
          }}
          onCancel={() => setConfirmBulk(false)}
        />
      )}
    </div>
  );
};

export const PinnedView: React.FC<{
  notes: RegularNote[];
  settings: EdgeNoteSettings;
  onOpenNote: (id: string) => void;
  onTogglePin: (id: string) => void;
  onDuplicate: (id: string) => void;
  onTrash: (id: string) => void;
  onShareNote: (note: RegularNote) => void;
}> = ({ notes, settings, onOpenNote, onTogglePin, onDuplicate, onTrash, onShareNote }) => {
  const [query, setQuery] = useState('');
  const [viewMode, setViewMode] = useState(settings.defaultView);
  const [sortOption, setSortOption] = useState<SortOption>(settings.defaultSort);

  const pinned = useMemo(() => {
    const q = query.trim().toLowerCase();
    return sortRegularNotes(
      notes.filter(
        (n) =>
          !n.isTrashed &&
          n.isPinned &&
          (!q || n.title.toLowerCase().includes(q) || n.content.toLowerCase().includes(q))
      ),
      sortOption
    );
  }, [notes, query, sortOption]);

  return (
    <div className="space-y-4 pb-20">
      <div className="flex items-center justify-between gap-3">
        <h1 className="text-2xl font-bold text-[var(--edge-text)]">Pinned Notes</h1>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => setViewMode(viewMode === 'LIST' ? 'GRID' : 'LIST')}
            aria-label="Toggle View"
            className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/5"
          >
            {viewMode === 'LIST' ? <LayoutGrid className="w-5 h-5" /> : <List className="w-5 h-5" />}
          </button>
          <select
            value={sortOption}
            onChange={(e) => setSortOption(e.target.value as SortOption)}
            aria-label="Sort pinned notes"
            className="px-3 py-2 rounded-[12px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-xs text-[var(--edge-text)]"
          >
            <option value="RECENTLY_EDITED">Recently Edited</option>
            <option value="RECENTLY_CREATED">Recently Created</option>
            <option value="ALPHA_ASC">A–Z</option>
          </select>
        </div>
      </div>

      <SearchInput value={query} onChange={setQuery} placeholder="Search pinned notes..." />

      {pinned.length === 0 ? (
        <div className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-10 text-center space-y-2">
          <Pin className="w-7 h-7 text-[var(--edge-muted)] mx-auto" />
          <div className="text-sm font-medium text-[var(--edge-text)]">No pinned notes</div>
          <p className="text-xs text-[var(--edge-muted)]">
            Pin notes to keep them easy to reach. Unpinning keeps notes in All Notes.
          </p>
        </div>
      ) : (
        <div
          className={
            viewMode === 'GRID'
              ? 'grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3'
              : 'space-y-3'
          }
        >
          {pinned.map((note) => (
            <NoteCard
              key={note.id}
              note={note}
              compact={settings.compactCards || viewMode === 'GRID'}
              multiSelectMode={false}
              isSelected={false}
              onOpen={() => onOpenNote(note.id)}
              onToggleSelect={() => {}}
              onStartMultiSelect={() => {}}
              onTogglePin={() => onTogglePin(note.id)}
              onDuplicate={() => onDuplicate(note.id)}
              onShare={() => onShareNote(note)}
              onTrash={() => onTrash(note.id)}
            />
          ))}
        </div>
      )}
    </div>
  );
};

export const RecentView: React.FC<{
  notes: RegularNote[];
  settings: EdgeNoteSettings;
  onOpenNote: (id: string) => void;
  onTogglePin: (id: string) => void;
  onDuplicate: (id: string) => void;
  onTrash: (id: string) => void;
  onShareNote: (note: RegularNote) => void;
}> = ({ notes, settings, onOpenNote, onTogglePin, onDuplicate, onTrash, onShareNote }) => {
  const [query, setQuery] = useState('');
  const [newestFirst, setNewestFirst] = useState(true);

  const grouped = useMemo(() => {
    const q = query.trim().toLowerCase();
    const list = notes
      .filter((n) => !n.isTrashed)
      .filter((n) => !q || n.title.toLowerCase().includes(q) || n.content.toLowerCase().includes(q))
      .sort((a, b) => (newestFirst ? b.updatedAt - a.updatedAt : a.updatedAt - b.updatedAt));

    const map = new Map<string, RegularNote[]>();
    for (const note of list) {
      const label = recentGroupLabel(note.updatedAt);
      const arr = map.get(label) || [];
      arr.push(note);
      map.set(label, arr);
    }
    return Array.from(map.entries());
  }, [notes, query, newestFirst]);

  return (
    <div className="space-y-4 pb-20">
      <div className="flex items-center justify-between gap-3">
        <h1 className="text-2xl font-bold text-[var(--edge-text)]">Recent Notes</h1>
        <button
          type="button"
          onClick={() => setNewestFirst((v) => !v)}
          className="inline-flex items-center gap-1.5 px-3 py-2 rounded-[12px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-xs font-medium text-[var(--edge-text)]"
        >
          <ArrowUpDown className="w-3.5 h-3.5" />
          <span>{newestFirst ? 'Newest First' : 'Oldest First'}</span>
        </button>
      </div>

      <SearchInput value={query} onChange={setQuery} placeholder="Search recent notes..." />

      {grouped.length === 0 ? (
        <div className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-10 text-center text-sm text-[var(--edge-muted)]">
          No recent notes yet.
        </div>
      ) : (
        <div className="space-y-5">
          {grouped.map(([group, items]) => (
            <div key={group} className="space-y-2.5">
              <h2 className="text-xs font-semibold text-[var(--edge-accent)]">{group}</h2>
              <div className="space-y-2.5">
                {items.map((note) => (
                  <NoteCard
                    key={note.id}
                    note={note}
                    compact={settings.compactCards}
                    multiSelectMode={false}
                    isSelected={false}
                    onOpen={() => onOpenNote(note.id)}
                    onToggleSelect={() => {}}
                    onStartMultiSelect={() => {}}
                    onTogglePin={() => onTogglePin(note.id)}
                    onDuplicate={() => onDuplicate(note.id)}
                    onShare={() => onShareNote(note)}
                    onTrash={() => onTrash(note.id)}
                  />
                ))}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

export const TrashView: React.FC<{
  notes: RegularNote[];
  onBack: () => void;
  onRestore: (id: string) => void;
  onDeletePermanent: (id: string) => void;
  onBulkDeletePermanent: (ids: Set<string>) => void;
  onEmptyTrash: () => void;
}> = ({ notes, onBack, onRestore, onDeletePermanent, onBulkDeletePermanent, onEmptyTrash }) => {
  const [confirmNote, setConfirmNote] = useState<RegularNote | null>(null);
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());
  const [confirmBulkDelete, setConfirmBulkDelete] = useState(false);
  const [confirmEmpty, setConfirmEmpty] = useState(false);

  const trashed = useMemo(
    () =>
      notes
        .filter((n) => n.isTrashed)
        .sort((a, b) => (b.trashedAt || 0) - (a.trashedAt || 0)),
    [notes]
  );

  const multiSelectMode = selectedIds.size > 0;

  const toggleSelect = (id: string) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  return (
    <div className="space-y-4 pb-20">
      <div className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={multiSelectMode ? () => setSelectedIds(new Set()) : onBack}
            aria-label={multiSelectMode ? 'Cancel selection' : 'Back'}
            className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/5"
          >
            {multiSelectMode ? <X className="w-5 h-5" /> : <ArrowLeft className="w-5 h-5" />}
          </button>
          <h1 className="text-xl font-bold text-[var(--edge-text)]">
            {multiSelectMode ? `${selectedIds.size} selected` : 'Trash'}
          </h1>
        </div>
        {multiSelectMode ? (
          <button
            type="button"
            onClick={() => setConfirmBulkDelete(true)}
            className="inline-flex items-center gap-1.5 px-3 py-2 rounded-[12px] text-xs font-medium bg-[#EF5350] text-white hover:opacity-90"
          >
            <Trash2 className="w-3.5 h-3.5" /> Delete Permanently
          </button>
        ) : (
          trashed.length > 0 && (
            <button
              type="button"
              onClick={() => setConfirmEmpty(true)}
              className="px-3 py-2 rounded-[12px] text-xs font-medium text-[var(--edge-error)] border border-[var(--edge-error)]/40 hover:bg-[#EF5350]/10"
            >
              Empty Trash
            </button>
          )
        )}
      </div>

      {trashed.length === 0 ? (
        <div className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-10 text-center space-y-2">
          <OpenTrashBinIcon className="w-8 h-8 text-[var(--edge-muted)] mx-auto" />
          <div className="text-sm font-medium text-[var(--edge-text)]">Trash is empty</div>
        </div>
      ) : (
        <div className="space-y-3">
          {trashed.map((note) => {
            const isSelected = selectedIds.has(note.id);
            return (
              <div
                key={note.id}
                className={`rounded-[16px] border p-4 space-y-3 transition-colors ${
                  isSelected
                    ? 'bg-[#27365F]/30 border-[var(--edge-accent)]'
                    : 'bg-[var(--edge-surface)] border-[var(--edge-divider)]'
                }`}
              >
                <div className="flex items-start gap-3">
                  <button
                    type="button"
                    onClick={() => toggleSelect(note.id)}
                    aria-label={`Select ${note.title || 'Untitled Note'}`}
                    className={`mt-0.5 w-5 h-5 rounded border flex items-center justify-center shrink-0 ${
                      isSelected
                        ? 'bg-[var(--edge-accent)] border-[var(--edge-accent)] text-[#101318]'
                        : 'border-[var(--edge-muted)]'
                    }`}
                  >
                    {isSelected && <Check className="w-3.5 h-3.5" />}
                  </button>
                  <div className="flex-1 min-w-0">
                    <h3 className="text-[15px] font-semibold text-[var(--edge-text)]">
                      {note.title || 'Untitled Note'}
                    </h3>
                    {note.content && (
                      <p className="text-sm text-[var(--edge-muted)] line-clamp-2 mt-1">
                        {note.content}
                      </p>
                    )}
                  </div>
                </div>
                <div className="flex justify-end gap-2">
                  <button
                    type="button"
                    onClick={() => onRestore(note.id)}
                    className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-[12px] text-xs font-medium text-[var(--edge-accent)] hover:bg-white/5"
                  >
                    <RotateCcw className="w-3.5 h-3.5" /> Restore
                  </button>
                  <button
                    type="button"
                    onClick={() => setConfirmNote(note)}
                    className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-[12px] text-xs font-medium text-[var(--edge-error)] hover:bg-white/5"
                  >
                    <Trash2 className="w-3.5 h-3.5" /> Delete Forever
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {confirmNote && (
        <ConfirmModal
          title="Permanently Delete Note?"
          message={`Are you sure you want to permanently delete "${confirmNote.title || 'Untitled Note'}"? This action cannot be undone.`}
          confirmLabel="Delete Permanently"
          onConfirm={() => {
            onDeletePermanent(confirmNote.id);
            setSelectedIds((prev) => {
              const next = new Set(prev);
              next.delete(confirmNote.id);
              return next;
            });
            setConfirmNote(null);
          }}
          onCancel={() => setConfirmNote(null)}
        />
      )}

      {confirmBulkDelete && (
        <ConfirmModal
          title={`Permanently Delete ${selectedIds.size} Notes?`}
          message="Are you sure you want to permanently delete the selected notes? This action cannot be undone."
          confirmLabel="Delete Permanently"
          onConfirm={() => {
            onBulkDeletePermanent(selectedIds);
            setSelectedIds(new Set());
            setConfirmBulkDelete(false);
          }}
          onCancel={() => setConfirmBulkDelete(false)}
        />
      )}

      {confirmEmpty && (
        <ConfirmModal
          title="Empty Trash?"
          message={`Are you sure you want to permanently delete all ${trashed.length} notes in Trash? This action cannot be undone.`}
          confirmLabel="Delete Permanently"
          onConfirm={() => {
            onEmptyTrash();
            setSelectedIds(new Set());
            setConfirmEmpty(false);
          }}
          onCancel={() => setConfirmEmpty(false)}
        />
      )}
    </div>
  );
};

/* ---------------- 3. Full Note Editor ---------------- */

export const FullNoteEditorView: React.FC<{
  kind: 'regular' | 'quick';
  noteId: string | null;
  regularNotes: RegularNote[];
  quickEntries: QuickNoteEntry[];
  settings: EdgeNoteSettings;
  onUpdateSettings: (patch: Partial<EdgeNoteSettings>) => void;
  onSaveRegular: (p: {
    id: string | null;
    title: string;
    content: string;
    contentHtml?: string;
    isPinned?: boolean;
    isFavorite?: boolean;
    color?: string;
  }) => RegularNote;
  onSaveQuick: (p: {
    entryId: string | null;
    title: string;
    content: string;
    isPinned?: boolean;
    color?: string;
  }) => QuickNoteEntry;
  onDuplicateRegular: (id: string) => void;
  onTrashRegular: (id: string) => void;
  onDeleteQuick: (id: string) => void;
  onBack: () => void;
  onNotify: (msg: string) => void;
}> = ({
  kind,
  noteId,
  regularNotes,
  quickEntries,
  settings,
  onUpdateSettings,
  onSaveRegular,
  onSaveQuick,
  onDuplicateRegular,
  onTrashRegular,
  onDeleteQuick,
  onBack,
  onNotify,
}) => {
  if (kind === 'regular') {
    const existingRegular = noteId ? regularNotes.find((n) => n.id === noteId) || null : null;
    return (
      <RichNoteEditor
        noteId={noteId}
        existing={existingRegular}
        settings={settings}
        onUpdateSettings={onUpdateSettings}
        onSaveRegular={onSaveRegular}
        onDuplicateRegular={onDuplicateRegular}
        onTrashRegular={onTrashRegular}
        onBack={onBack}
        onNotify={onNotify}
      />
    );
  }
  const existingQuick = noteId ? quickEntries.find((e) => e.id === noteId) || null : null;
  return (
    <QuickEntryEditorView
      noteId={noteId}
      existing={existingQuick}
      settings={settings}
      onSaveQuick={onSaveQuick}
      onDeleteQuick={onDeleteQuick}
      onBack={onBack}
      onNotify={onNotify}
    />
  );
};

const QuickEntryEditorView: React.FC<{
  noteId: string | null;
  existing: QuickNoteEntry | null;
  settings: EdgeNoteSettings;
  onSaveQuick: (p: {
    entryId: string | null;
    title: string;
    content: string;
    isPinned?: boolean;
    color?: string;
  }) => QuickNoteEntry;
  onDeleteQuick: (id: string) => void;
  onBack: () => void;
  onNotify: (msg: string) => void;
}> = ({ noteId, existing, settings, onSaveQuick, onDeleteQuick, onBack, onNotify }) => {
  const [activeId, setActiveId] = useState<string | null>(noteId);
  const [title, setTitle] = useState(existing?.title ?? '');
  const [content, setContent] = useState(existing?.content ?? '');
  const [isPinned, setIsPinned] = useState(existing?.isPinned ?? false);
  const [color, setColor] = useState(existing?.color ?? settings.defaultNoteColor);
  const [saveStatus, setSaveStatus] = useState<'Ready' | 'Editing...' | 'Saved'>('Ready');
  const [undoStack, setUndoStack] = useState<string[]>([]);
  const [showColorMenu, setShowColorMenu] = useState(false);
  const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);

  const persistNow = () => {
    if (!activeId && !title.trim() && !content.trim()) return;
    const saved = onSaveQuick({ entryId: activeId, title, content, isPinned, color });
    setActiveId(saved.id);
    setSaveStatus('Saved');
  };

  useEffect(() => {
    if (!settings.autoSave) return;
    if (!activeId && !title.trim() && !content.trim()) return;
    setSaveStatus('Editing...');
    const t = window.setTimeout(persistNow, settings.autoSaveIntervalMs);
    return () => window.clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [title, content, isPinned, color, settings.autoSave, settings.autoSaveIntervalMs]);

  return (
    <div
      style={{ backgroundColor: color ? color : 'var(--edge-surface)' }}
      className="rounded-[20px] border border-[var(--edge-divider)] overflow-hidden flex flex-col h-[calc(100vh-5.5rem)] lg:h-[calc(100vh-6rem)]"
    >
      {/* Top Toolbar */}
      <div className="shrink-0 px-3 py-2 border-b border-[var(--edge-divider)] flex items-center justify-between gap-2 bg-[var(--edge-surface)]">
        <div className="flex items-center gap-2 min-w-0">
          <button
            type="button"
            onClick={() => {
              persistNow();
              onBack();
            }}
            aria-label="Back"
            className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/5"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <div className="min-w-0">
            <div className="text-sm font-semibold text-[var(--edge-text)] truncate">
              Daily Quick Entry
            </div>
            <div
              className={`text-xs ${
                saveStatus === 'Saved' ? 'text-[var(--edge-success)]' : 'text-[var(--edge-muted)]'
              }`}
            >
              {saveStatus}
            </div>
          </div>
        </div>

        <div className="flex items-center">
          <button
            type="button"
            disabled={undoStack.length === 0}
            onClick={() => {
              const prev = undoStack[undoStack.length - 1];
              if (prev === undefined) return;
              setUndoStack((s) => s.slice(0, -1));
              setContent(prev);
            }}
            aria-label="Undo"
            className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)] disabled:opacity-30"
          >
            <Undo2 className="w-5 h-5" />
          </button>
          <button
            type="button"
            onClick={() => setIsPinned((v) => !v)}
            aria-label={isPinned ? 'Unpin' : 'Pin'}
            className={`w-11 h-11 rounded-xl flex items-center justify-center ${
              isPinned ? 'text-[var(--edge-accent)]' : 'text-[var(--edge-muted)]'
            }`}
          >
            <Pin className="w-5 h-5" />
          </button>
          <button
            type="button"
            onClick={() => {
              const text = `${title || 'Untitled Note'}\n\n${content}`;
              if (navigator.share) {
                navigator.share({ title: title || 'EdgeNote', text }).catch(() => {});
              } else {
                navigator.clipboard?.writeText(text);
                onNotify('Note copied for sharing');
              }
            }}
            aria-label="Share"
            className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)]"
          >
            <Share2 className="w-5 h-5" />
          </button>
          <button
            type="button"
            onClick={() => setShowColorMenu((v) => !v)}
            aria-label="Change Color"
            className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)]"
          >
            <Palette className="w-5 h-5" />
          </button>
          <button
            type="button"
            onClick={() => {
              navigator.clipboard?.writeText(content);
              onNotify('Copied all content');
            }}
            aria-label="Copy All"
            className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-text)]"
          >
            <Copy className="w-5 h-5" />
          </button>
          <button
            type="button"
            onClick={() => {
              persistNow();
              onNotify('Saved');
            }}
            aria-label="Save Note"
            className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-success)]"
          >
            <Save className="w-5 h-5" />
          </button>
          {activeId && (
            <button
              type="button"
              onClick={() => {
                if (settings.confirmBeforeDelete) setShowDeleteConfirm(true);
                else {
                  onDeleteQuick(activeId);
                  onBack();
                }
              }}
              aria-label="Delete"
              className="w-11 h-11 rounded-xl flex items-center justify-center text-[var(--edge-error)]"
            >
              <Trash2 className="w-5 h-5" />
            </button>
          )}
        </div>
      </div>

      {showColorMenu && (
        <div className="shrink-0 px-4 py-2.5 bg-[var(--edge-secondary)] border-b border-[var(--edge-divider)] flex items-center gap-2.5 overflow-x-auto">
          {NOTE_COLORS.map((c) => (
            <button
              key={c.label}
              type="button"
              onClick={() => {
                setColor(c.value);
                setShowColorMenu(false);
              }}
              style={{ backgroundColor: c.value || 'var(--edge-surface)' }}
              className={`w-7 h-7 rounded-full border shrink-0 ${
                color === c.value ? 'border-2 border-[var(--edge-accent)]' : 'border-[var(--edge-divider)]'
              }`}
              aria-label={c.label}
            />
          ))}
        </div>
      )}

      <div className="p-5 flex-1 min-h-0 flex flex-col gap-3">
        <input
          type="text"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          placeholder="Untitled Note"
          className="shrink-0 w-full bg-transparent text-2xl font-bold text-[var(--edge-text)] placeholder:text-[var(--edge-muted)] focus:outline-none"
        />
        {existing && (
          <div className="shrink-0 text-xs text-[var(--edge-muted)] font-mono-tabular">
            Created {formatFullDateTime(existing.createdAt)} · Edited{' '}
            {formatFullDateTime(existing.updatedAt)}
          </div>
        )}
        <div className="shrink-0 h-px bg-[var(--edge-divider)]" />
        <textarea
          value={content}
          onChange={(e) => {
            setUndoStack((prev) => [...prev.slice(-39), content]);
            setContent(e.target.value);
          }}
          placeholder="Start writing in Bangla or English..."
          className="w-full flex-1 min-h-[220px] pb-16 bg-transparent resize-none overflow-y-auto overscroll-contain text-[15px] leading-relaxed text-[var(--edge-text)] placeholder:text-[var(--edge-muted)] focus:outline-none"
        />
      </div>

      {showDeleteConfirm && activeId && (
        <ConfirmModal
          title="Permanently Delete Entry?"
          message="Are you sure you want to permanently delete this quick entry? This action cannot be undone."
          confirmLabel="Delete Permanently"
          onConfirm={() => {
            onDeleteQuick(activeId);
            setShowDeleteConfirm(false);
            onBack();
          }}
          onCancel={() => setShowDeleteConfirm(false)}
        />
      )}
    </div>
  );
};

/* ---------------- 4. Settings View (All 6 Categories + GitHub Actions APK Info) ---------------- */

export const SettingsView: React.FC<{
  settings: EdgeNoteSettings;
  onUpdateSettings: (patch: Partial<EdgeNoteSettings>) => void;
  onExportJson: () => string;
  onImportJson: (raw: string) => number;
  onClearAll: () => void;
  onNotify: (msg: string) => void;
}> = ({ settings, onUpdateSettings, onExportJson, onImportJson, onClearAll, onNotify }) => {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [confirmClear, setConfirmClear] = useState(false);

  const handleDownloadBackup = () => {
    const json = onExportJson();
    const blob = new Blob([json], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'EdgeNote_Backup.json';
    a.click();
    URL.revokeObjectURL(url);
    onNotify('Backup exported as EdgeNote_Backup.json');
  };

  const handleFileImport = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      try {
        const count = onImportJson(String(reader.result || ''));
        onNotify(`Imported ${count} items successfully`);
      } catch {
        onNotify('Invalid EdgeNote backup JSON file');
      }
    };
    reader.readAsText(file);
    e.target.value = '';
  };

  const Segmented = <T extends string | number>({
    label,
    options,
    value,
    onChange,
  }: {
    label: string;
    options: { label: string; value: T }[];
    value: T;
    onChange: (val: T) => void;
  }) => (
    <div className="py-3 space-y-2">
      <div className="text-sm font-medium text-[var(--edge-text)]">{label}</div>
      <div className="grid grid-flow-col auto-cols-fr gap-2">
        {options.map((opt) => (
          <button
            key={String(opt.value)}
            type="button"
            onClick={() => onChange(opt.value)}
            className={`py-2 px-3 rounded-[12px] text-xs font-medium border transition-colors ${
              opt.value === value
                ? 'bg-[#27365F] text-white border-[var(--edge-accent)]'
                : 'bg-[var(--edge-secondary)] text-[var(--edge-muted)] border-[var(--edge-divider)]'
            }`}
          >
            {opt.label}
          </button>
        ))}
      </div>
    </div>
  );

  const ToggleRow = ({
    label,
    desc,
    checked,
    onChange,
  }: {
    label: string;
    desc: string;
    checked: boolean;
    onChange: (v: boolean) => void;
  }) => (
    <button
      type="button"
      onClick={() => onChange(!checked)}
      className="w-full py-3 flex items-center justify-between gap-4 text-left"
    >
      <div>
        <div className="text-sm font-medium text-[var(--edge-text)]">{label}</div>
        <div className="text-xs text-[var(--edge-muted)]">{desc}</div>
      </div>
      <div
        className={`w-11 h-6 rounded-full p-0.5 transition-colors shrink-0 ${
          checked ? 'bg-[var(--edge-accent)]' : 'bg-[var(--edge-divider)]'
        }`}
      >
        <div
          className={`w-5 h-5 rounded-full bg-white transition-transform ${
            checked ? 'translate-x-5' : 'translate-x-0'
          }`}
        />
      </div>
    </button>
  );

  return (
    <div className="space-y-5 pb-24">
      <div>
        <h1 className="text-2xl font-bold text-[var(--edge-text)]">Settings</h1>
        <p className="text-xs text-[var(--edge-muted)] mt-0.5">
          Edge Handle, Quick Panel, Appearance, Notes, Backup & Android APK Build
        </p>
      </div>

      {/* 1. Edge Handle Settings */}
      <div className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-4 divide-y divide-[var(--edge-divider)]">
        <div className="pb-2.5 text-sm font-semibold text-[var(--edge-accent)]">
          Edge Handle Settings
        </div>
        <ToggleRow
          label="Enable Edge Handle"
          desc="Show the floating edge trigger on screen edge"
          checked={settings.handleEnabled}
          onChange={(v) => onUpdateSettings({ handleEnabled: v })}
        />
        <Segmented
          label="Handle Position"
          value={settings.handleSide}
          options={[
            { label: 'Left', value: 'LEFT' },
            { label: 'Right', value: 'RIGHT' },
          ]}
          onChange={(v) => onUpdateSettings({ handleSide: v })}
        />
        <Segmented
          label="Handle Size"
          value={settings.handleSize}
          options={[
            { label: 'Small', value: 'SMALL' },
            { label: 'Medium', value: 'MEDIUM' },
            { label: 'Large', value: 'LARGE' },
          ]}
          onChange={(v) => onUpdateSettings({ handleSize: v })}
        />
        <div className="py-3 space-y-2">
          <div className="flex justify-between text-sm">
            <span className="font-medium text-[var(--edge-text)]">Handle Opacity</span>
            <span className="font-mono-tabular text-[var(--edge-accent)]">
              {Math.round(settings.handleOpacity * 100)}%
            </span>
          </div>
          <input
            type="range"
            min={0.25}
            max={1}
            step={0.05}
            value={settings.handleOpacity}
            onChange={(e) => onUpdateSettings({ handleOpacity: Number(e.target.value) })}
            className="w-full accent-[var(--edge-accent)]"
          />
        </div>
        <div className="py-3 space-y-2">
          <div className="text-sm font-medium text-[var(--edge-text)]">Handle Color</div>
          <div className="flex items-center gap-3">
            {ACCENT_COLORS.map((c) => (
              <button
                key={c.value}
                type="button"
                aria-label={`Handle color ${c.label}`}
                onClick={() => onUpdateSettings({ handleColor: c.value })}
                style={{ backgroundColor: c.value }}
                className={`w-8 h-8 rounded-full border-2 ${
                  settings.handleColor === c.value ? 'border-white scale-110' : 'border-transparent'
                }`}
              />
            ))}
          </div>
        </div>
        <ToggleRow
          label="Lock Position"
          desc="Prevent vertical dragging of the edge handle"
          checked={settings.positionLocked}
          onChange={(v) => onUpdateSettings({ positionLocked: v })}
        />
        <button
          type="button"
          onClick={() => {
            onUpdateSettings({ handleEnabled: false });
            onNotify('Edge Handle hidden');
          }}
          className="w-full py-3 flex items-center justify-between text-sm font-medium text-[var(--edge-text)]"
        >
          <span>Hide Handle Now</span>
          <EyeOff className="w-4 h-4 text-[var(--edge-muted)]" />
        </button>
      </div>

      {/* 2. Quick Panel Settings */}
      <div className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-4 divide-y divide-[var(--edge-divider)]">
        <div className="pb-2.5 text-sm font-semibold text-[var(--edge-accent)]">
          Quick Panel Settings
        </div>
        <Segmented
          label="Panel Height"
          value={settings.panelHeightPercent}
          options={[
            { label: '40%', value: 40 },
            { label: '45%', value: 45 },
            { label: '50%', value: 50 },
          ]}
          onChange={(v) => onUpdateSettings({ panelHeightPercent: v })}
        />
        <ToggleRow
          label="Auto Focus"
          desc="Focus editor automatically when panel opens"
          checked={settings.autoFocus}
          onChange={(v) => onUpdateSettings({ autoFocus: v })}
        />
        <ToggleRow
          label="Auto Keyboard"
          desc="Open system keyboard on panel launch"
          checked={settings.autoKeyboard}
          onChange={(v) => onUpdateSettings({ autoKeyboard: v })}
        />
        <ToggleRow
          label="Auto-save"
          desc="Automatically save quick entries while typing"
          checked={settings.autoSave}
          onChange={(v) => onUpdateSettings({ autoSave: v })}
        />
        <ToggleRow
          label="Outside Tap to Minimize"
          desc="Minimize panel back to edge handle when tapping outside"
          checked={settings.outsideTapMinimize}
          onChange={(v) => onUpdateSettings({ outsideTapMinimize: v })}
        />
        <ToggleRow
          label="Swipe Down to Minimize"
          desc="Swipe down on panel header to minimize"
          checked={settings.swipeDownMinimize}
          onChange={(v) => onUpdateSettings({ swipeDownMinimize: v })}
        />
      </div>

      {/* 3. Appearance Settings */}
      <div className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-4 divide-y divide-[var(--edge-divider)]">
        <div className="pb-2.5 text-sm font-semibold text-[var(--edge-accent)]">
          Appearance Settings
        </div>
        <Segmented
          label="Theme"
          value={settings.themeMode}
          options={[
            { label: 'Dark', value: 'DARK' },
            { label: 'Light', value: 'LIGHT' },
            { label: 'System', value: 'SYSTEM' },
          ]}
          onChange={(v) => onUpdateSettings({ themeMode: v })}
        />
        <div className="py-3 space-y-2">
          <div className="text-sm font-medium text-[var(--edge-text)]">Accent Color</div>
          <div className="flex items-center gap-3">
            {ACCENT_COLORS.map((c) => (
              <button
                key={c.value}
                type="button"
                aria-label={`Accent ${c.label}`}
                onClick={() => onUpdateSettings({ accentColor: c.value })}
                style={{ backgroundColor: c.value }}
                className={`w-8 h-8 rounded-full border-2 ${
                  settings.accentColor === c.value ? 'border-white scale-110' : 'border-transparent'
                }`}
              />
            ))}
          </div>
        </div>
        <Segmented
          label="Font Size"
          value={settings.fontSizeScale}
          options={[
            { label: 'Small', value: 0.9 },
            { label: 'Medium', value: 1 },
            { label: 'Large', value: 1.15 },
          ]}
          onChange={(v) => onUpdateSettings({ fontSizeScale: v })}
        />
        <Segmented
          label="Note Card Style"
          value={settings.compactCards ? 'COMPACT' : 'STANDARD'}
          options={[
            { label: 'Standard', value: 'STANDARD' },
            { label: 'Compact', value: 'COMPACT' },
          ]}
          onChange={(v) => onUpdateSettings({ compactCards: v === 'COMPACT' })}
        />
        <Segmented
          label="Default View"
          value={settings.defaultView}
          options={[
            { label: 'List', value: 'LIST' },
            { label: 'Grid', value: 'GRID' },
          ]}
          onChange={(v) => onUpdateSettings({ defaultView: v })}
        />
      </div>

      {/* 4. Note Settings */}
      <div className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-4 divide-y divide-[var(--edge-divider)]">
        <div className="pb-2.5 text-sm font-semibold text-[var(--edge-accent)]">
          Note Settings
        </div>
        <Segmented
          label="Default Sorting"
          value={settings.defaultSort}
          options={[
            { label: 'Edited', value: 'RECENTLY_EDITED' },
            { label: 'Created', value: 'RECENTLY_CREATED' },
            { label: 'A–Z', value: 'ALPHA_ASC' },
          ]}
          onChange={(v) => onUpdateSettings({ defaultSort: v })}
        />
        <ToggleRow
          label="Confirm Before Delete"
          desc="Ask confirmation before deleting notes or entries"
          checked={settings.confirmBeforeDelete}
          onChange={(v) => onUpdateSettings({ confirmBeforeDelete: v })}
        />
        <Segmented
          label="Auto-save Interval"
          value={settings.autoSaveIntervalMs}
          options={[
            { label: 'Fast', value: 400 },
            { label: 'Normal', value: 650 },
            { label: 'Relaxed', value: 1200 },
          ]}
          onChange={(v) => onUpdateSettings({ autoSaveIntervalMs: v })}
        />
        <Segmented
          label="Trash Retention"
          value={settings.trashRetentionDays}
          options={[
            { label: '7 days', value: 7 },
            { label: '30 days', value: 30 },
            { label: '90 days', value: 90 },
          ]}
          onChange={(v) => onUpdateSettings({ trashRetentionDays: v })}
        />
      </div>

      {/* 5. Backup & Data */}
      <div className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-4 divide-y divide-[var(--edge-divider)]">
        <div className="pb-2.5 text-sm font-semibold text-[var(--edge-accent)]">
          Backup & Data
        </div>
        <button
          type="button"
          onClick={handleDownloadBackup}
          className="w-full py-3 flex items-center justify-between text-left"
        >
          <div>
            <div className="text-sm font-medium text-[var(--edge-text)]">Export / Backup Notes</div>
            <div className="text-xs text-[var(--edge-muted)]">Download Daily & Regular notes as JSON</div>
          </div>
          <Download className="w-4 h-4 text-[var(--edge-accent)]" />
        </button>
        <button
          type="button"
          onClick={() => fileInputRef.current?.click()}
          className="w-full py-3 flex items-center justify-between text-left"
        >
          <div>
            <div className="text-sm font-medium text-[var(--edge-text)]">Import / Restore Notes</div>
            <div className="text-xs text-[var(--edge-muted)]">Restore from an EdgeNote JSON backup</div>
          </div>
          <Upload className="w-4 h-4 text-[var(--edge-accent)]" />
        </button>
        <input
          ref={fileInputRef}
          type="file"
          accept="application/json"
          onChange={handleFileImport}
          className="hidden"
        />
        <button
          type="button"
          onClick={() => setConfirmClear(true)}
          className="w-full py-3 flex items-center justify-between text-left"
        >
          <div>
            <div className="text-sm font-medium text-[var(--edge-error)]">Clear All Data</div>
            <div className="text-xs text-[var(--edge-muted)]">Remove all daily entries, notes, and trash</div>
          </div>
          <Trash2 className="w-4 h-4 text-[var(--edge-error)]" />
        </button>
      </div>

      {/* 6. Permissions, Android APK Build & About */}
      <div className="rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-4 space-y-3">
        <div className="text-sm font-semibold text-[var(--edge-accent)]">
          Android APK Build & Permissions
        </div>
        <div className="flex items-start gap-3 text-xs text-[var(--edge-muted)] leading-relaxed">
          <Smartphone className="w-4 h-4 text-[var(--edge-accent)] shrink-0 mt-0.5" />
          <div>
            <div className="text-sm font-medium text-[var(--edge-text)]">
              GitHub Actions APK Builder Ready
            </div>
            Push this repository to GitHub and open the <strong>Actions</strong> tab to run{' '}
            <strong>Build EdgeNote Android APK</strong>. It compiles the native Kotlin + Compose +
            Room + FloatingService Android project and outputs{' '}
            <span className="font-mono-tabular text-[var(--edge-text)]">EdgeNote-debug-apk</span>.
          </div>
        </div>
        <div className="h-px bg-[var(--edge-divider)]" />
        <div className="flex items-start gap-3 text-xs text-[var(--edge-muted)] leading-relaxed">
          <ShieldCheck className="w-4 h-4 text-[var(--edge-success)] shrink-0 mt-0.5" />
          <div>
            <div className="text-sm font-medium text-[var(--edge-text)]">
              EdgeNote v1.0.0 · Privacy First
            </div>
            On Android, EdgeNote requests Display Over Other Apps, Notification, and Battery
            Optimization exemption solely to keep the Floating Edge Handle responsive. All notes are
            stored locally.
          </div>
        </div>
      </div>

      {confirmClear && (
        <ConfirmModal
          title="Clear All Data?"
          message="Are you sure you want to permanently clear all Daily Quick Notes, Regular Notes, and Trash? This action cannot be undone."
          confirmLabel="Delete Permanently"
          onConfirm={() => {
            onClearAll();
            setConfirmClear(false);
            onNotify('All data cleared');
          }}
          onCancel={() => setConfirmClear(false)}
        />
      )}
    </div>
  );
};
