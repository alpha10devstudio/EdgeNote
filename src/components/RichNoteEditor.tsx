import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  AlignCenter,
  AlignJustify,
  AlignLeft,
  AlignRight,
  ArrowLeft,
  Bold,
  CalendarClock,
  Check,
  CheckSquare,
  ChevronDown,
  ChevronRight,
  Code2,
  Copy,
  Edit3,
  Eraser,
  FileDown,
  FileText,
  Files,
  Highlighter,
  Image as ImageIcon,
  IndentDecrease,
  IndentIncrease,
  Italic,
  Link2,
  List,
  ListOrdered,
  Minus,
  MoreVertical,
  Palette,
  Paperclip,
  Pin,
  Quote,
  Redo2,
  Search,
  Share2,
  SlidersHorizontal,
  Star,
  Strikethrough,
  Subscript,
  Superscript,
  Table2,
  Type,
  Underline,
  Undo2,
  X,
} from 'lucide-react';
import { EdgeNoteSettings, NOTE_COLORS, RegularNote } from '../types/edgenote';
import { exportNoteAsPdf, exportNoteAsTxt } from '../utils/noteExport';
import { OpenTrashBinIcon } from './BrandSplash';

type ToolTab =
  | 'Text Style'
  | 'Headings'
  | 'Appearance'
  | 'Lists'
  | 'Alignment'
  | 'Insert'
  | 'Editing';

const TOOL_TABS: ToolTab[] = [
  'Text Style',
  'Headings',
  'Appearance',
  'Lists',
  'Alignment',
  'Insert',
  'Editing',
];

const TEXT_PALETTE = [
  { label: 'Default', color: '#E4E8F0' },
  { label: 'Lavender', color: '#A5B4FC' },
  { label: 'Sky', color: '#7DD3FC' },
  { label: 'Mint', color: '#6EE7B7' },
  { label: 'Amber', color: '#FCD34D' },
  { label: 'Coral', color: '#EF5350' },
];

const HIGHLIGHT_PALETTE = [
  { label: 'None', color: 'transparent' },
  { label: 'Indigo', color: 'rgba(79,70,229,0.42)' },
  { label: 'Amber', color: 'rgba(245,158,11,0.38)' },
  { label: 'Mint', color: 'rgba(16,185,129,0.35)' },
  { label: 'Rose', color: 'rgba(239,68,68,0.35)' },
];

function escapeHtml(raw: string): string {
  return raw
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
}

function plainTextToHtml(raw: string): string {
  if (!raw.trim()) return '';
  return raw
    .split(/\n/)
    .map((line) => (line ? `<p>${escapeHtml(line)}</p>` : '<p><br></p>'))
    .join('');
}

export const RichNoteEditor: React.FC<{
  noteId: string | null;
  existing: RegularNote | null;
  settings: EdgeNoteSettings;
  onSaveRegular: (p: {
    id: string | null;
    title: string;
    content: string;
    contentHtml?: string;
    isPinned?: boolean;
    isFavorite?: boolean;
    color?: string;
  }) => RegularNote;
  onDuplicateRegular: (id: string) => void;
  onTrashRegular: (id: string) => void;
  onBack: () => void;
  onNotify: (msg: string) => void;
}> = ({
  noteId,
  existing,
  settings,
  onSaveRegular,
  onDuplicateRegular,
  onTrashRegular,
  onBack,
  onNotify,
}) => {
  const editorRef = useRef<HTMLDivElement | null>(null);
  const imageInputRef = useRef<HTMLInputElement | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const [activeId, setActiveId] = useState<string | null>(noteId);
  const [title, setTitle] = useState(existing?.title ?? '');
  const [isTitleCommitted, setIsTitleCommitted] = useState(Boolean(noteId && existing?.title));
  const [plainContent, setPlainContent] = useState(existing?.content ?? '');
  const [htmlContent, setHtmlContent] = useState(
    existing?.contentHtml || plainTextToHtml(existing?.content ?? '')
  );
  const [isPinned, setIsPinned] = useState(existing?.isPinned ?? false);
  const [isFavorite, setIsFavorite] = useState(existing?.isFavorite ?? false);
  const [color, setColor] = useState(existing?.color ?? settings.defaultNoteColor);
  const [saveStatus, setSaveStatus] = useState<'Ready' | 'Editing...' | 'Saved' | 'Save failed'>('Ready');

  // Undo / Redo HTML snapshots
  const [undoStack, setUndoStack] = useState<string[]>([]);
  const [redoStack, setRedoStack] = useState<string[]>([]);

  // Active formatting indicators
  const [activeFormats, setActiveFormats] = useState<Record<string, boolean>>({});
  const [lineSpacing, setLineSpacing] = useState<number>(1.6);
  const [paraSpacing, setParaSpacing] = useState<number>(8);

  // Panels & Modals
  const [showAllTools, setShowAllTools] = useState(false);
  const [activeTab, setActiveTab] = useState<ToolTab>('Text Style');
  const [showColorMenu, setShowColorMenu] = useState(false);
  const [showMoreMenu, setShowMoreMenu] = useState(false);
  const [showRenameModal, setShowRenameModal] = useState(false);
  const [renameDraft, setRenameDraft] = useState(existing?.title ?? '');
  const [showFindReplace, setShowFindReplace] = useState(false);
  const [findQuery, setFindQuery] = useState('');
  const [replaceQuery, setReplaceQuery] = useState('');
  const [findIndex, setFindIndex] = useState(0);
  const [showLinkModal, setShowLinkModal] = useState(false);
  const [linkText, setLinkText] = useState('');
  const [linkUrl, setLinkUrl] = useState('https://');
  const [showTableModal, setShowTableModal] = useState(false);
  const [tableRows, setTableRows] = useState(3);
  const [tableCols, setTableCols] = useState(3);
  const [showTrashConfirm, setShowTrashConfirm] = useState(false);

  const hydratedNoteIdRef = useRef<string | null | undefined>(undefined);

  // Hydrate contentEditable DOM when opening a note
  useEffect(() => {
    if (hydratedNoteIdRef.current === noteId) return;
    hydratedNoteIdRef.current = noteId;
    if (editorRef.current) {
      const initialHtml = existing?.contentHtml || plainTextToHtml(existing?.content ?? '');
      editorRef.current.innerHTML = initialHtml;
    }
  }, [noteId, existing]);

  const wordCount = useMemo(() => {
    const trimmed = plainContent.trim();
    return trimmed ? trimmed.split(/\s+/).length : 0;
  }, [plainContent]);
  const charCount = plainContent.length;

  const findMatchesCount = useMemo(() => {
    if (!findQuery.trim()) return 0;
    const escaped = findQuery.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    return (plainContent.match(new RegExp(escaped, 'gi')) || []).length;
  }, [findQuery, plainContent]);

  const syncFromDom = (recordHistory = true) => {
    const el = editorRef.current;
    if (!el) return;
    const nextHtml = el.innerHTML;
    const nextPlain = el.innerText.replace(/\u00A0/g, ' ').trimEnd();
    if (recordHistory && nextHtml !== htmlContent) {
      setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
      setRedoStack([]);
    }
    setHtmlContent(nextHtml);
    setPlainContent(nextPlain);
  };

  const refreshActiveFormats = () => {
    try {
      setActiveFormats({
        bold: document.queryCommandState('bold'),
        italic: document.queryCommandState('italic'),
        underline: document.queryCommandState('underline'),
        strikeThrough: document.queryCommandState('strikeThrough'),
        superscript: document.queryCommandState('superscript'),
        subscript: document.queryCommandState('subscript'),
        insertUnorderedList: document.queryCommandState('insertUnorderedList'),
        insertOrderedList: document.queryCommandState('insertOrderedList'),
        justifyLeft: document.queryCommandState('justifyLeft'),
        justifyCenter: document.queryCommandState('justifyCenter'),
        justifyRight: document.queryCommandState('justifyRight'),
        justifyFull: document.queryCommandState('justifyFull'),
      });
    } catch {
      // Ignore outside document selection
    }
  };

  const runExec = (cmd: string, value?: string) => {
    editorRef.current?.focus();
    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
    setRedoStack([]);
    document.execCommand(cmd, false, value);
    syncFromDom(false);
    refreshActiveFormats();
  };

  const insertHtmlAtCursor = (snippet: string) => {
    editorRef.current?.focus();
    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
    setRedoStack([]);
    const ok = document.execCommand('insertHTML', false, snippet);
    if (!ok && editorRef.current) {
      editorRef.current.innerHTML += snippet;
    }
    syncFromDom(false);
  };

  const handleUndo = () => {
    const prev = undoStack[undoStack.length - 1];
    if (prev === undefined || !editorRef.current) return;
    setRedoStack((r) => [...r.slice(-49), htmlContent]);
    setUndoStack((u) => u.slice(0, -1));
    editorRef.current.innerHTML = prev;
    syncFromDom(false);
  };

  const handleRedo = () => {
    const next = redoStack[redoStack.length - 1];
    if (next === undefined || !editorRef.current) return;
    setUndoStack((u) => [...u.slice(-49), htmlContent]);
    setRedoStack((r) => r.slice(0, -1));
    editorRef.current.innerHTML = next;
    syncFromDom(false);
  };

  const persistNow = () => {
    if (!activeId && !title.trim() && !plainContent.trim()) return;
    try {
      const saved = onSaveRegular({
        id: activeId,
        title,
        content: plainContent,
        contentHtml: htmlContent,
        isPinned,
        isFavorite,
        color,
      });
      setActiveId(saved.id);
      if (title.trim()) setIsTitleCommitted(true);
      setSaveStatus('Saved');
    } catch {
      setSaveStatus('Save failed');
    }
  };

  useEffect(() => {
    if (!settings.autoSave) return;
    if (!activeId && !title.trim() && !plainContent.trim()) return;
    setSaveStatus('Editing...');
    const timer = window.setTimeout(persistNow, settings.autoSaveIntervalMs);
    return () => window.clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [title, plainContent, htmlContent, isPinned, isFavorite, color, settings.autoSave, settings.autoSaveIntervalMs]);

  const handleInsertChecklist = () => {
    const rowHtml = `<div data-edge-check="true" style="display:flex;align-items:flex-start;gap:8px;margin:4px 0;"><input type="checkbox" style="margin-top:4px;accent-color:#A5B4FC;cursor:pointer;" /><span>Task item</span></div>`;
    insertHtmlAtCursor(rowHtml);
  };

  const handleInsertNestedList = () => {
    const nested = `<ul style="margin-left:22px;list-style-type:circle;"><li>Nested item</li></ul>`;
    insertHtmlAtCursor(nested);
  };

  const handleClearFormatting = () => {
    editorRef.current?.focus();
    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
    document.execCommand('removeFormat');
    document.execCommand('formatBlock', false, 'P');
    syncFromDom(false);
    refreshActiveFormats();
  };

  const handleReplaceOne = () => {
    if (!findQuery.trim() || !editorRef.current) return;
    const escaped = findQuery.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const regex = new RegExp(escaped, 'i');
    const nextHtml = editorRef.current.innerHTML.replace(regex, escapeHtml(replaceQuery));
    if (nextHtml !== editorRef.current.innerHTML) {
      setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
      editorRef.current.innerHTML = nextHtml;
      syncFromDom(false);
      onNotify('Replaced next match');
    }
  };

  const handleReplaceAll = () => {
    if (!findQuery.trim() || !editorRef.current) return;
    const escaped = findQuery.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const regex = new RegExp(escaped, 'gi');
    const nextHtml = editorRef.current.innerHTML.replace(regex, escapeHtml(replaceQuery));
    if (nextHtml !== editorRef.current.innerHTML) {
      setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
      editorRef.current.innerHTML = nextHtml;
      syncFromDom(false);
      onNotify('Replaced all matches');
    }
  };

  const handleEditorClick = (e: React.MouseEvent<HTMLDivElement>) => {
    const target = e.target as HTMLElement;
    if (target.tagName === 'INPUT' && (target as HTMLInputElement).type === 'checkbox') {
      const cb = target as HTMLInputElement;
      if (cb.checked) cb.setAttribute('checked', 'checked');
      else cb.removeAttribute('checked');
      const sibling = cb.nextElementSibling as HTMLElement | null;
      if (sibling) {
        sibling.style.textDecoration = cb.checked ? 'line-through' : 'none';
        sibling.style.opacity = cb.checked ? '0.6' : '1';
      }
      syncFromDom(true);
    }
    refreshActiveFormats();
  };

  const ToolbarBtn: React.FC<{
    icon: React.ReactNode;
    label: string;
    active?: boolean;
    disabled?: boolean;
    onClick: () => void;
  }> = ({ icon, label, active, disabled, onClick }) => (
    <button
      type="button"
      disabled={disabled}
      onMouseDown={(e) => e.preventDefault()}
      onClick={onClick}
      aria-label={label}
      title={label}
      className={`w-9 h-9 shrink-0 rounded-[10px] flex items-center justify-center transition-colors disabled:opacity-30 ${
        active
          ? 'bg-[#27365F] text-white'
          : 'text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/10'
      }`}
    >
      {icon}
    </button>
  );

  const ToolTile: React.FC<{
    icon: React.ReactNode;
    label: string;
    active?: boolean;
    onClick: () => void;
  }> = ({ icon, label, active, onClick }) => (
    <button
      type="button"
      onMouseDown={(e) => e.preventDefault()}
      onClick={onClick}
      className={`px-3 py-2.5 rounded-[12px] border text-xs font-medium flex items-center gap-2 transition-colors ${
        active
          ? 'bg-[#27365F] text-white border-[var(--edge-accent)]'
          : 'bg-[var(--edge-secondary)] text-[var(--edge-text)] border-[var(--edge-divider)] hover:border-[var(--edge-accent)]'
      }`}
    >
      <span className="text-[var(--edge-accent)] shrink-0">{icon}</span>
      <span className="truncate">{label}</span>
    </button>
  );

  return (
    <div
      style={{ backgroundColor: color || 'var(--edge-surface)' }}
      className="rounded-[20px] border border-[var(--edge-divider)] overflow-hidden flex flex-col min-h-[78vh]"
    >
      {/* Dynamic App Bar */}
      <div className="px-2.5 py-2 border-b border-[var(--edge-divider)] flex items-center justify-between gap-2 bg-[var(--edge-surface)]">
        <div className="flex items-center gap-1.5 min-w-0 flex-1">
          <button
            type="button"
            onClick={() => {
              persistNow();
              onBack();
            }}
            aria-label="Back"
            className="w-10 h-10 shrink-0 rounded-xl flex items-center justify-center text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/5"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>

          {/* App Bar Title — clickable for Rename once title is committed */}
          <button
            type="button"
            disabled={!isTitleCommitted && !title.trim()}
            onClick={() => {
              setRenameDraft(title || 'Untitled Note');
              setShowRenameModal(true);
            }}
            className="min-w-0 text-left px-2 py-1 rounded-[10px] hover:bg-black/5 dark:hover:bg-white/5 disabled:hover:bg-transparent transition-colors"
          >
            <div className="flex items-center gap-1.5">
              <span className="text-sm font-semibold text-[var(--edge-text)] truncate">
                {isTitleCommitted ? title.trim() || 'Untitled Note' : 'New Note'}
              </span>
              {isTitleCommitted && (
                <Edit3 className="w-3.5 h-3.5 text-[var(--edge-muted)] shrink-0" />
              )}
            </div>
            <div className="text-[11px] font-mono-tabular flex items-center gap-1.5 text-[var(--edge-muted)]">
              <span>{wordCount} words</span>
              <span>·</span>
              <span>{charCount} chars</span>
              <span>·</span>
              <span
                className={
                  saveStatus === 'Saved'
                    ? 'text-[var(--edge-success)]'
                    : saveStatus === 'Save failed'
                      ? 'text-[var(--edge-error)]'
                      : ''
                }
              >
                {saveStatus}
              </span>
            </div>
          </button>
        </div>

        {/* Action Strip */}
        <div className="flex items-center shrink-0">
          <button
            type="button"
            onClick={() => setIsFavorite((v) => !v)}
            aria-label={isFavorite ? 'Remove favorite' : 'Favorite note'}
            className={`w-10 h-10 rounded-xl flex items-center justify-center ${
              isFavorite ? 'text-[#FCD34D]' : 'text-[var(--edge-muted)]'
            }`}
          >
            <Star className={`w-4 h-4 ${isFavorite ? 'fill-[#FCD34D]' : ''}`} />
          </button>
          <button
            type="button"
            onClick={() => setIsPinned((v) => !v)}
            aria-label={isPinned ? 'Unpin' : 'Pin'}
            className={`w-10 h-10 rounded-xl flex items-center justify-center ${
              isPinned ? 'text-[var(--edge-accent)]' : 'text-[var(--edge-muted)]'
            }`}
          >
            <Pin className="w-4 h-4" />
          </button>
          <button
            type="button"
            onClick={() => {
              const payload = `${title || 'Untitled Note'}\n\n${plainContent}`;
              if (navigator.share) {
                navigator.share({ title: title || 'EdgeNote', text: payload }).catch(() => {});
              } else {
                navigator.clipboard?.writeText(payload);
                onNotify('Note copied for sharing');
              }
            }}
            aria-label="Share note"
            className="w-10 h-10 rounded-xl flex items-center justify-center text-[var(--edge-text)]"
          >
            <Share2 className="w-4 h-4" />
          </button>

          <div className="relative">
            <button
              type="button"
              onClick={() => setShowMoreMenu((v) => !v)}
              aria-label="More options"
              className="w-10 h-10 rounded-xl flex items-center justify-center text-[var(--edge-text)]"
            >
              <MoreVertical className="w-4 h-4" />
            </button>
            {showMoreMenu && (
              <div
                onMouseLeave={() => setShowMoreMenu(false)}
                className="absolute right-0 top-10 z-40 w-48 rounded-[14px] bg-[var(--edge-secondary)] border border-[var(--edge-divider)] shadow-xl py-1"
              >
                <button
                  type="button"
                  onClick={() => {
                    setShowMoreMenu(false);
                    setRenameDraft(title || 'Untitled Note');
                    setShowRenameModal(true);
                  }}
                  className="w-full px-3 py-2 text-left text-xs text-[var(--edge-text)] hover:bg-white/5 flex items-center gap-2.5"
                >
                  <Edit3 className="w-4 h-4" /> Rename Title
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setShowMoreMenu(false);
                    setShowFindReplace((v) => !v);
                  }}
                  className="w-full px-3 py-2 text-left text-xs text-[var(--edge-text)] hover:bg-white/5 flex items-center gap-2.5"
                >
                  <Search className="w-4 h-4" /> Find & Replace
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setShowMoreMenu(false);
                    setShowColorMenu((v) => !v);
                  }}
                  className="w-full px-3 py-2 text-left text-xs text-[var(--edge-text)] hover:bg-white/5 flex items-center gap-2.5"
                >
                  <Palette className="w-4 h-4 text-[var(--edge-accent)]" /> Note Color
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setShowMoreMenu(false);
                    exportNoteAsPdf(title, plainContent);
                    onNotify('PDF exported');
                  }}
                  className="w-full px-3 py-2 text-left text-xs text-[var(--edge-text)] hover:bg-white/5 flex items-center gap-2.5"
                >
                  <FileDown className="w-4 h-4" /> Export as PDF
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setShowMoreMenu(false);
                    exportNoteAsTxt(title, plainContent);
                    onNotify('TXT exported');
                  }}
                  className="w-full px-3 py-2 text-left text-xs text-[var(--edge-text)] hover:bg-white/5 flex items-center gap-2.5"
                >
                  <FileText className="w-4 h-4" /> Export as TXT
                </button>
                {activeId && (
                  <>
                    <button
                      type="button"
                      onClick={() => {
                        setShowMoreMenu(false);
                        onDuplicateRegular(activeId);
                        onNotify('Note duplicated');
                      }}
                      className="w-full px-3 py-2 text-left text-xs text-[var(--edge-text)] hover:bg-white/5 flex items-center gap-2.5"
                    >
                      <Files className="w-4 h-4" /> Duplicate
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setShowMoreMenu(false);
                        if (settings.confirmBeforeDelete) setShowTrashConfirm(true);
                        else {
                          onTrashRegular(activeId);
                          onBack();
                        }
                      }}
                      className="w-full px-3 py-2 text-left text-xs text-[var(--edge-error)] hover:bg-white/5 flex items-center gap-2.5"
                    >
                      <OpenTrashBinIcon className="w-4 h-4" /> Move to Trash
                    </button>
                  </>
                )}
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Find & Replace Bar */}
      {showFindReplace && (
        <div className="px-4 py-2.5 bg-[var(--edge-secondary)] border-b border-[var(--edge-divider)] space-y-2">
          <div className="flex items-center gap-2">
            <input
              type="text"
              value={findQuery}
              onChange={(e) => {
                setFindQuery(e.target.value);
                setFindIndex(0);
              }}
              placeholder="Find in note..."
              className="flex-1 px-3 py-1.5 rounded-[10px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-xs text-[var(--edge-text)] focus:outline-none focus:border-[var(--edge-accent)]"
            />
            <span className="text-xs font-mono-tabular text-[var(--edge-muted)]">
              {findMatchesCount === 0 ? '0' : `${(findIndex % findMatchesCount) + 1}/${findMatchesCount}`}
            </span>
            <button
              type="button"
              onClick={() => {
                if (findMatchesCount > 0) setFindIndex((i) => (i + 1) % findMatchesCount);
              }}
              aria-label="Next match"
              className="w-8 h-8 rounded-lg flex items-center justify-center text-[var(--edge-text)] hover:bg-white/5"
            >
              <ChevronDown className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => setShowFindReplace(false)}
              aria-label="Close find"
              className="w-8 h-8 rounded-lg flex items-center justify-center text-[var(--edge-muted)]"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
          <div className="flex items-center gap-2">
            <input
              type="text"
              value={replaceQuery}
              onChange={(e) => setReplaceQuery(e.target.value)}
              placeholder="Replace with..."
              className="flex-1 px-3 py-1.5 rounded-[10px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-xs text-[var(--edge-text)] focus:outline-none focus:border-[var(--edge-accent)]"
            />
            <button
              type="button"
              onClick={handleReplaceOne}
              className="px-3 py-1.5 rounded-[10px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-xs font-medium text-[var(--edge-accent)]"
            >
              Replace
            </button>
            <button
              type="button"
              onClick={handleReplaceAll}
              className="px-3 py-1.5 rounded-[10px] bg-[#27365F] text-white text-xs font-medium"
            >
              All
            </button>
          </div>
        </div>
      )}

      {/* Note Color Palette */}
      {showColorMenu && (
        <div className="px-4 py-2.5 bg-[var(--edge-secondary)] border-b border-[var(--edge-divider)] flex items-center gap-2.5 overflow-x-auto">
          {NOTE_COLORS.map((c) => (
            <button
              key={c.label}
              type="button"
              onClick={() => {
                setColor(c.value);
                setShowColorMenu(false);
              }}
              style={{ backgroundColor: c.value || 'var(--edge-surface)' }}
              className={`w-7 h-7 rounded-full border ${
                color === c.value ? 'border-2 border-[var(--edge-accent)]' : 'border-[var(--edge-divider)]'
              }`}
              aria-label={c.label}
            />
          ))}
        </div>
      )}

      {/* Writing Area */}
      <div className="p-5 flex-1 flex flex-col gap-3 overflow-y-auto">
        {/* Dynamic Title System: Visible inside body only for new/uncommitted note */}
        {!isTitleCommitted && (
          <div className="pb-2.5 border-b border-[var(--edge-divider)] flex items-center gap-2">
            <input
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter' && title.trim()) {
                  e.preventDefault();
                  setIsTitleCommitted(true);
                  persistNow();
                }
              }}
              placeholder="Note title..."
              className="w-full bg-transparent text-2xl font-bold text-[var(--edge-text)] placeholder:text-[var(--edge-muted)] focus:outline-none"
            />
            {title.trim() && (
              <button
                type="button"
                onClick={() => {
                  setIsTitleCommitted(true);
                  persistNow();
                }}
                aria-label="Save title"
                className="w-9 h-9 rounded-xl flex items-center justify-center bg-[#4CAF82]/15 text-[#4CAF82] shrink-0"
              >
                <Check className="w-4 h-4" />
              </button>
            )}
          </div>
        )}

        {/* Rich Content Surface */}
        <div
          ref={editorRef}
          contentEditable
          suppressContentEditableWarning
          onInput={() => {
            syncFromDom(true);
            refreshActiveFormats();
          }}
          onKeyUp={refreshActiveFormats}
          onClick={handleEditorClick}
          data-placeholder="Write your rich note in Bangla or English..."
          style={{
            lineHeight: lineSpacing,
            '--edge-para-gap': `${paraSpacing}px`,
          } as React.CSSProperties}
          className="flex-1 min-h-[320px] outline-none text-[15px] text-[var(--edge-text)] empty:before:content-[attr(data-placeholder)] empty:before:text-[var(--edge-muted)] [&_h1]:text-2xl [&_h1]:font-bold [&_h1]:my-2 [&_h2]:text-xl [&_h2]:font-semibold [&_h2]:my-1.5 [&_h3]:text-lg [&_h3]:font-semibold [&_h3]:my-1 [&_h4]:text-base [&_h4]:font-semibold [&_blockquote]:border-l-2 [&_blockquote]:border-[#A5B4FC] [&_blockquote]:pl-3 [&_blockquote]:italic [&_blockquote]:text-[var(--edge-muted)] [&_ul]:list-disc [&_ul]:pl-6 [&_ol]:list-decimal [&_ol]:pl-6 [&_a]:text-[#A5B4FC] [&_a]:underline [&_pre]:bg-[#101318] [&_pre]:p-3 [&_pre]:rounded-xl [&_pre]:font-mono [&_pre]:text-xs [&_table]:w-full [&_table]:border-collapse [&_td]:border [&_td]:border-[var(--edge-divider)] [&_td]:p-2 [&_th]:border [&_th]:border-[var(--edge-divider)] [&_th]:p-2 [&_img]:max-w-full [&_img]:rounded-xl [&_img]:my-2"
        />
      </div>

      {/* Expandable 7-Category Formatting Drawer */}
      {showAllTools && (
        <div className="border-t border-[var(--edge-divider)] bg-[var(--edge-surface)] p-3 space-y-3">
          <div className="flex items-center gap-1.5 overflow-x-auto pb-1">
            {TOOL_TABS.map((tab) => (
              <button
                key={tab}
                type="button"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => setActiveTab(tab)}
                className={`px-3 py-1.5 rounded-[10px] text-xs font-medium whitespace-nowrap ${
                  activeTab === tab
                    ? 'bg-[#27365F] text-white'
                    : 'bg-[var(--edge-secondary)] text-[var(--edge-muted)] border border-[var(--edge-divider)]'
                }`}
              >
                {tab}
              </button>
            ))}
          </div>

          {activeTab === 'Text Style' && (
            <div className="grid grid-cols-3 sm:grid-cols-6 gap-2">
              <ToolTile icon={<Bold className="w-3.5 h-3.5" />} label="Bold" active={activeFormats.bold} onClick={() => runExec('bold')} />
              <ToolTile icon={<Italic className="w-3.5 h-3.5" />} label="Italic" active={activeFormats.italic} onClick={() => runExec('italic')} />
              <ToolTile icon={<Underline className="w-3.5 h-3.5" />} label="Underline" active={activeFormats.underline} onClick={() => runExec('underline')} />
              <ToolTile icon={<Strikethrough className="w-3.5 h-3.5" />} label="Strike" active={activeFormats.strikeThrough} onClick={() => runExec('strikeThrough')} />
              <ToolTile icon={<Superscript className="w-3.5 h-3.5" />} label="Superscript" active={activeFormats.superscript} onClick={() => runExec('superscript')} />
              <ToolTile icon={<Subscript className="w-3.5 h-3.5" />} label="Subscript" active={activeFormats.subscript} onClick={() => runExec('subscript')} />
            </div>
          )}

          {activeTab === 'Headings' && (
            <div className="grid grid-cols-3 sm:grid-cols-4 gap-2">
              <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Title" onClick={() => runExec('formatBlock', 'H1')} />
              <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Heading 1" onClick={() => runExec('formatBlock', 'H1')} />
              <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Heading 2" onClick={() => runExec('formatBlock', 'H2')} />
              <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Heading 3" onClick={() => runExec('formatBlock', 'H3')} />
              <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Heading 4" onClick={() => runExec('formatBlock', 'H4')} />
              <ToolTile icon={<FileText className="w-3.5 h-3.5" />} label="Normal" onClick={() => runExec('formatBlock', 'P')} />
              <ToolTile icon={<Quote className="w-3.5 h-3.5" />} label="Quote" onClick={() => runExec('formatBlock', 'BLOCKQUOTE')} />
            </div>
          )}

          {activeTab === 'Appearance' && (
            <div className="space-y-2.5">
              <div className="flex flex-wrap items-center gap-2">
                <span className="text-xs text-[var(--edge-muted)] mr-1">Text:</span>
                {TEXT_PALETTE.map((c) => (
                  <button
                    key={c.label}
                    type="button"
                    onMouseDown={(e) => e.preventDefault()}
                    onClick={() => runExec('foreColor', c.color)}
                    style={{ backgroundColor: c.color }}
                    aria-label={`Text ${c.label}`}
                    className="w-6 h-6 rounded-full border border-[var(--edge-divider)]"
                  />
                ))}
                <span className="text-xs text-[var(--edge-muted)] ml-3 mr-1">Highlight:</span>
                {HIGHLIGHT_PALETTE.map((c) => (
                  <button
                    key={c.label}
                    type="button"
                    onMouseDown={(e) => e.preventDefault()}
                    onClick={() => runExec('hiliteColor', c.color)}
                    style={{ backgroundColor: c.color === 'transparent' ? 'var(--edge-secondary)' : c.color }}
                    aria-label={`Highlight ${c.label}`}
                    className="w-6 h-6 rounded-full border border-[var(--edge-divider)]"
                  />
                ))}
              </div>
              <div className="grid grid-cols-3 sm:grid-cols-6 gap-2">
                <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Small" onClick={() => runExec('fontSize', '2')} />
                <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Normal" onClick={() => runExec('fontSize', '3')} />
                <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Large" onClick={() => runExec('fontSize', '5')} />
                <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Sans" onClick={() => runExec('fontName', 'sans-serif')} />
                <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Serif" onClick={() => runExec('fontName', 'Georgia, serif')} />
                <ToolTile icon={<Eraser className="w-3.5 h-3.5" />} label="Clear Format" onClick={handleClearFormatting} />
              </div>
            </div>
          )}

          {activeTab === 'Lists' && (
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
              <ToolTile icon={<List className="w-3.5 h-3.5" />} label="Bullet List" active={activeFormats.insertUnorderedList} onClick={() => runExec('insertUnorderedList')} />
              <ToolTile icon={<ListOrdered className="w-3.5 h-3.5" />} label="Numbered List" active={activeFormats.insertOrderedList} onClick={() => runExec('insertOrderedList')} />
              <ToolTile icon={<CheckSquare className="w-3.5 h-3.5" />} label="Checklist" onClick={handleInsertChecklist} />
              <ToolTile icon={<ChevronRight className="w-3.5 h-3.5" />} label="Nested List" onClick={handleInsertNestedList} />
            </div>
          )}

          {activeTab === 'Alignment' && (
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
              <ToolTile icon={<AlignLeft className="w-3.5 h-3.5" />} label="Align Left" active={activeFormats.justifyLeft} onClick={() => runExec('justifyLeft')} />
              <ToolTile icon={<AlignCenter className="w-3.5 h-3.5" />} label="Center" active={activeFormats.justifyCenter} onClick={() => runExec('justifyCenter')} />
              <ToolTile icon={<AlignRight className="w-3.5 h-3.5" />} label="Align Right" active={activeFormats.justifyRight} onClick={() => runExec('justifyRight')} />
              <ToolTile icon={<AlignJustify className="w-3.5 h-3.5" />} label="Justify" active={activeFormats.justifyFull} onClick={() => runExec('justifyFull')} />
              <ToolTile icon={<IndentIncrease className="w-3.5 h-3.5" />} label="Indent +" onClick={() => runExec('indent')} />
              <ToolTile icon={<IndentDecrease className="w-3.5 h-3.5" />} label="Indent -" onClick={() => runExec('outdent')} />
              <ToolTile
                icon={<SlidersHorizontal className="w-3.5 h-3.5" />}
                label={`Line ${lineSpacing}x`}
                onClick={() => setLineSpacing((v) => (v === 1.3 ? 1.6 : v === 1.6 ? 1.9 : 1.3))}
              />
              <ToolTile
                icon={<SlidersHorizontal className="w-3.5 h-3.5" />}
                label={`Para ${paraSpacing}px`}
                onClick={() => setParaSpacing((v) => (v === 4 ? 8 : v === 8 ? 14 : 4))}
              />
            </div>
          )}

          {activeTab === 'Insert' && (
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
              <ToolTile icon={<ImageIcon className="w-3.5 h-3.5" />} label="Image" onClick={() => imageInputRef.current?.click()} />
              <ToolTile icon={<Link2 className="w-3.5 h-3.5" />} label="Hyperlink" onClick={() => setShowLinkModal(true)} />
              <ToolTile icon={<Table2 className="w-3.5 h-3.5" />} label="Table" onClick={() => setShowTableModal(true)} />
              <ToolTile icon={<Minus className="w-3.5 h-3.5" />} label="Divider" onClick={() => insertHtmlAtCursor('<hr style="border-color:#303641;margin:12px 0;" />')} />
              <ToolTile icon={<Quote className="w-3.5 h-3.5" />} label="Quote Block" onClick={() => runExec('formatBlock', 'BLOCKQUOTE')} />
              <ToolTile icon={<Code2 className="w-3.5 h-3.5" />} label="Code Block" onClick={() => insertHtmlAtCursor('<pre><code>// code block</code></pre><p><br></p>')} />
              <ToolTile icon={<Paperclip className="w-3.5 h-3.5" />} label="Attachment" onClick={() => fileInputRef.current?.click()} />
              <ToolTile
                icon={<CalendarClock className="w-3.5 h-3.5" />}
                label="Date & Time"
                onClick={() =>
                  insertHtmlAtCursor(
                    `<span>${new Date().toLocaleString(undefined, { month: 'short', day: 'numeric', year: 'numeric', hour: 'numeric', minute: '2-digit' })}</span> `
                  )
                }
              />
            </div>
          )}

          {activeTab === 'Editing' && (
            <div className="grid grid-cols-3 sm:grid-cols-6 gap-2">
              <ToolTile icon={<Undo2 className="w-3.5 h-3.5" />} label="Undo" onClick={handleUndo} />
              <ToolTile icon={<Redo2 className="w-3.5 h-3.5" />} label="Redo" onClick={handleRedo} />
              <ToolTile icon={<Search className="w-3.5 h-3.5" />} label="Find/Replace" onClick={() => setShowFindReplace(true)} />
              <ToolTile icon={<Check className="w-3.5 h-3.5" />} label="Select All" onClick={() => runExec('selectAll')} />
              <ToolTile
                icon={<Copy className="w-3.5 h-3.5" />}
                label="Copy"
                onClick={() => {
                  const sel = window.getSelection()?.toString();
                  navigator.clipboard?.writeText(sel || plainContent);
                  onNotify('Copied to clipboard');
                }}
              />
              <ToolTile
                icon={<FileText className="w-3.5 h-3.5" />}
                label="Paste"
                onClick={async () => {
                  try {
                    const txt = await navigator.clipboard.readText();
                    if (txt) insertHtmlAtCursor(escapeHtml(txt));
                  } catch {
                    onNotify('Use keyboard paste (Ctrl/Cmd+V)');
                  }
                }}
              />
            </div>
          )}
        </div>
      )}

      {/* Compact Single-Row Horizontal Formatting Ribbon */}
      <div className="border-t border-[var(--edge-divider)] bg-[var(--edge-surface)] px-2 py-1.5 flex items-center gap-1 overflow-x-auto">
        <ToolbarBtn icon={<Undo2 className="w-4 h-4" />} label="Undo" disabled={undoStack.length === 0} onClick={handleUndo} />
        <ToolbarBtn icon={<Redo2 className="w-4 h-4" />} label="Redo" disabled={redoStack.length === 0} onClick={handleRedo} />
        <div className="w-px h-5 bg-[var(--edge-divider)] mx-0.5 shrink-0" />
        <ToolbarBtn icon={<Bold className="w-4 h-4" />} label="Bold" active={activeFormats.bold} onClick={() => runExec('bold')} />
        <ToolbarBtn icon={<Italic className="w-4 h-4" />} label="Italic" active={activeFormats.italic} onClick={() => runExec('italic')} />
        <ToolbarBtn icon={<Underline className="w-4 h-4" />} label="Underline" active={activeFormats.underline} onClick={() => runExec('underline')} />
        <ToolbarBtn icon={<Strikethrough className="w-4 h-4" />} label="Strikethrough" active={activeFormats.strikeThrough} onClick={() => runExec('strikeThrough')} />
        <ToolbarBtn icon={<Type className="w-4 h-4" />} label="Heading" onClick={() => runExec('formatBlock', 'H2')} />
        <ToolbarBtn icon={<List className="w-4 h-4" />} label="Bullet List" active={activeFormats.insertUnorderedList} onClick={() => runExec('insertUnorderedList')} />
        <ToolbarBtn icon={<CheckSquare className="w-4 h-4" />} label="Checklist" onClick={handleInsertChecklist} />
        <ToolbarBtn
          icon={<Highlighter className="w-4 h-4" />}
          label="Highlight"
          onClick={() => runExec('hiliteColor', 'rgba(79,70,229,0.42)')}
        />
        <div className="flex-1" />
        <button
          type="button"
          onMouseDown={(e) => e.preventDefault()}
          onClick={() => setShowAllTools((v) => !v)}
          className={`px-2.5 h-9 rounded-[10px] text-xs font-medium flex items-center gap-1.5 shrink-0 transition-colors ${
            showAllTools
              ? 'bg-[#27365F] text-white'
              : 'bg-[var(--edge-secondary)] text-[var(--edge-accent)] border border-[var(--edge-divider)]'
          }`}
        >
          <SlidersHorizontal className="w-3.5 h-3.5" />
          <span>Tools</span>
        </button>
      </div>

      {/* Hidden File Pickers */}
      <input
        ref={imageInputRef}
        type="file"
        accept="image/*"
        className="hidden"
        onChange={(e) => {
          const file = e.target.files?.[0];
          if (!file) return;
          const reader = new FileReader();
          reader.onload = () => {
            insertHtmlAtCursor(`<img src="${String(reader.result)}" alt="${escapeHtml(file.name)}" />`);
          };
          reader.readAsDataURL(file);
          e.target.value = '';
        }}
      />
      <input
        ref={fileInputRef}
        type="file"
        className="hidden"
        onChange={(e) => {
          const file = e.target.files?.[0];
          if (!file) return;
          insertHtmlAtCursor(
            `<span style="display:inline-flex;align-items:center;padding:2px 8px;border-radius:8px;background:#232B38;color:#A5B4FC;font-size:12px;">[Attachment: ${escapeHtml(file.name)}]</span> `
          );
          e.target.value = '';
        }}
      />

      {/* Rename Modal */}
      {showRenameModal && (
        <div className="fixed inset-0 z-50 bg-black/55 flex items-center justify-center p-4" onClick={() => setShowRenameModal(false)}>
          <div onClick={(e) => e.stopPropagation()} className="w-full max-w-sm rounded-[18px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-5 space-y-4">
            <h3 className="text-base font-semibold text-[var(--edge-text)]">Rename Note</h3>
            <input
              type="text"
              value={renameDraft}
              onChange={(e) => setRenameDraft(e.target.value)}
              placeholder="Note title..."
              autoFocus
              className="w-full px-3.5 py-2.5 rounded-[12px] bg-[var(--edge-secondary)] border border-[var(--edge-divider)] text-sm text-[var(--edge-text)] focus:outline-none focus:border-[var(--edge-accent)]"
            />
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setShowRenameModal(false)} className="px-4 py-2 rounded-[12px] text-sm text-[var(--edge-muted)]">
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  const next = renameDraft.trim() || 'Untitled Note';
                  setTitle(next);
                  setIsTitleCommitted(true);
                  setShowRenameModal(false);
                }}
                className="px-4 py-2 rounded-[12px] text-sm font-medium bg-[var(--edge-accent)] text-[#101318]"
              >
                Save
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Insert Hyperlink Modal */}
      {showLinkModal && (
        <div className="fixed inset-0 z-50 bg-black/55 flex items-center justify-center p-4" onClick={() => setShowLinkModal(false)}>
          <div onClick={(e) => e.stopPropagation()} className="w-full max-w-sm rounded-[18px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-5 space-y-3">
            <h3 className="text-base font-semibold text-[var(--edge-text)]">Insert Hyperlink</h3>
            <input
              type="text"
              value={linkText}
              onChange={(e) => setLinkText(e.target.value)}
              placeholder="Display text"
              className="w-full px-3 py-2 rounded-[12px] bg-[var(--edge-secondary)] border border-[var(--edge-divider)] text-sm text-[var(--edge-text)]"
            />
            <input
              type="url"
              value={linkUrl}
              onChange={(e) => setLinkUrl(e.target.value)}
              placeholder="https://example.com"
              className="w-full px-3 py-2 rounded-[12px] bg-[var(--edge-secondary)] border border-[var(--edge-divider)] text-sm text-[var(--edge-text)]"
            />
            <div className="flex justify-end gap-2 pt-1">
              <button type="button" onClick={() => setShowLinkModal(false)} className="px-4 py-2 rounded-[12px] text-sm text-[var(--edge-muted)]">
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  if (linkUrl.trim()) {
                    insertHtmlAtCursor(`<a href="${escapeHtml(linkUrl.trim())}" target="_blank" rel="noopener noreferrer">${escapeHtml(linkText.trim() || linkUrl.trim())}</a> `);
                  }
                  setLinkText('');
                  setLinkUrl('https://');
                  setShowLinkModal(false);
                }}
                className="px-4 py-2 rounded-[12px] text-sm font-medium bg-[var(--edge-accent)] text-[#101318]"
              >
                Insert
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Insert Table Modal */}
      {showTableModal && (
        <div className="fixed inset-0 z-50 bg-black/55 flex items-center justify-center p-4" onClick={() => setShowTableModal(false)}>
          <div onClick={(e) => e.stopPropagation()} className="w-full max-w-sm rounded-[18px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-5 space-y-4">
            <h3 className="text-base font-semibold text-[var(--edge-text)]">Insert Table</h3>
            <div className="grid grid-cols-2 gap-3 text-sm">
              <label className="space-y-1">
                <span className="text-xs text-[var(--edge-muted)]">Rows</span>
                <input
                  type="number"
                  min={2}
                  max={8}
                  value={tableRows}
                  onChange={(e) => setTableRows(Math.max(2, Math.min(8, Number(e.target.value) || 2)))}
                  className="w-full px-3 py-2 rounded-[10px] bg-[var(--edge-secondary)] border border-[var(--edge-divider)] text-[var(--edge-text)]"
                />
              </label>
              <label className="space-y-1">
                <span className="text-xs text-[var(--edge-muted)]">Columns</span>
                <input
                  type="number"
                  min={2}
                  max={6}
                  value={tableCols}
                  onChange={(e) => setTableCols(Math.max(2, Math.min(6, Number(e.target.value) || 2)))}
                  className="w-full px-3 py-2 rounded-[10px] bg-[var(--edge-secondary)] border border-[var(--edge-divider)] text-[var(--edge-text)]"
                />
              </label>
            </div>
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setShowTableModal(false)} className="px-4 py-2 rounded-[12px] text-sm text-[var(--edge-muted)]">
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  const headerCells = Array.from({ length: tableCols }, (_, i) => `<th>Col ${i + 1}</th>`).join('');
                  const bodyRows = Array.from(
                    { length: Math.max(1, tableRows - 1) },
                    () => `<tr>${Array.from({ length: tableCols }, () => '<td> </td>').join('')}</tr>`
                  ).join('');
                  insertHtmlAtCursor(`<table><thead><tr>${headerCells}</tr></thead><tbody>${bodyRows}</tbody></table><p><br></p>`);
                  setShowTableModal(false);
                }}
                className="px-4 py-2 rounded-[12px] text-sm font-medium bg-[var(--edge-accent)] text-[#101318]"
              >
                Insert
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Move to Trash Confirmation */}
      {showTrashConfirm && activeId && (
        <div className="fixed inset-0 z-50 bg-black/55 flex items-center justify-center p-4" onClick={() => setShowTrashConfirm(false)}>
          <div onClick={(e) => e.stopPropagation()} className="w-full max-w-sm rounded-[18px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] p-5 shadow-2xl space-y-4">
            <h3 className="text-base font-semibold text-[var(--edge-text)]">Move Note to Trash?</h3>
            <p className="text-sm text-[var(--edge-muted)]">
              &ldquo;{title || 'Untitled Note'}&rdquo; will be moved to Trash. You can restore it later.
            </p>
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setShowTrashConfirm(false)} className="px-4 py-2 rounded-[12px] text-sm font-medium text-[var(--edge-muted)]">
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  onTrashRegular(activeId);
                  setShowTrashConfirm(false);
                  onBack();
                }}
                className="px-4 py-2 rounded-[12px] text-sm font-medium bg-[#EF5350] text-white"
              >
                Move to Trash
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
