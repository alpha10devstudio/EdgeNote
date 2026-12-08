import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlignCenter,
  AlignJustify,
  AlignLeft,
  AlignRight,
  ArrowLeft,
  ArrowUpDown,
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
  GripVertical,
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
  Trash2,
  Type,
  Underline,
  Undo2,
  X,
} from 'lucide-react';
import { EdgeNoteSettings, NOTE_COLORS, RegularNote } from '../types/edgenote';
import { exportNoteAsPdf, exportNoteAsTxt } from '../utils/noteExport';
import { OpenTrashBinIcon } from './BrandSplash';
import {
  HighlightOption,
  SmartPopupKind,
  SmartToolPopup,
  WEB_TEXT_PALETTE,
  WEB_VIBRANT_HIGHLIGHTS,
  WebAlignType,
  WebHeadingType,
  WebListStyleType,
} from './SmartToolPopup';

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

function rgbToHex(rgb: string): string {
  if (!rgb) return '';
  if (rgb.startsWith('#')) return rgb.toUpperCase();
  const m = rgb.match(/^rgba?\((\d+),\s*(\d+),\s*(\d+)/i);
  if (!m) return '';
  const r = Number(m[1]).toString(16).padStart(2, '0');
  const g = Number(m[2]).toString(16).padStart(2, '0');
  const b = Number(m[3]).toString(16).padStart(2, '0');
  return `#${r}${g}${b}`.toUpperCase();
}

export const RichNoteEditor: React.FC<{
  noteId: string | null;
  existing: RegularNote | null;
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
  onDuplicateRegular: (id: string) => void;
  onTrashRegular: (id: string) => void;
  onBack: () => void;
  onNotify: (msg: string) => void;
}> = ({
  noteId,
  existing,
  settings,
  onUpdateSettings,
  onSaveRegular,
  onDuplicateRegular,
  onTrashRegular,
  onBack,
  onNotify,
}) => {
  const editorRef = useRef<HTMLDivElement | null>(null);
  const scrollAreaRef = useRef<HTMLDivElement | null>(null);
  const imageInputRef = useRef<HTMLInputElement | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const savedRangeRef = useRef<Range | null>(null);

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

  // Live synced formatting states
  const [activeFormats, setActiveFormats] = useState<Record<string, boolean>>({});
  const [mixedFormats, setMixedFormats] = useState<Record<string, boolean>>({});
  const [activeHeading, setActiveHeading] = useState<WebHeadingType>('P');
  const [activeListStyle, setActiveListStyle] = useState<WebListStyleType>('none');
  const [activeAlign, setActiveAlign] = useState<WebAlignType>('left');
  const [activeTextColor, setActiveTextColor] = useState<string>('');
  const [activeHighlight, setActiveHighlight] = useState<string>('');
  const [lineSpacing, setLineSpacing] = useState<number>(1.5);
  const [paraSpacing, setParaSpacing] = useState<number>(8);

  // Smart Popups & Draggable Ribbon
  const [openPopup, setOpenPopup] = useState<{ kind: SmartPopupKind; rect: DOMRect | null } | null>(null);
  const [isDraggingRibbon, setIsDraggingRibbon] = useState(false);
  const [ribbonDragOffset, setRibbonDragOffset] = useState(0);
  const ribbonDragStartY = useRef<number | null>(null);

  // Interactive Table & Image Selection Overlays
  const [focusedTableEl, setFocusedTableEl] = useState<HTMLTableElement | null>(null);
  const [selectedImgEl, setSelectedImgEl] = useState<HTMLImageElement | null>(null);
  const [imgOverlayBox, setImgOverlayBox] = useState<{
    top: number;
    left: number;
    width: number;
    height: number;
    align: 'left' | 'center' | 'right';
    pct: number;
  } | null>(null);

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

  const syncFromDom = useCallback(
    (recordHistory = true) => {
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
    },
    [htmlContent]
  );

  const saveSelectionRange = () => {
    const sel = window.getSelection();
    if (!sel || sel.rangeCount === 0 || !editorRef.current) return;
    const range = sel.getRangeAt(0);
    if (editorRef.current.contains(range.commonAncestorContainer)) {
      savedRangeRef.current = range.cloneRange();
    }
  };

  const restoreSelectionRange = () => {
    const range = savedRangeRef.current;
    if (!range) return;
    const sel = window.getSelection();
    if (sel) {
      sel.removeAllRanges();
      sel.addRange(range);
    }
  };

  const refreshActiveFormats = useCallback(() => {
    const el = editorRef.current;
    const sel = window.getSelection();
    if (!el || !sel || sel.rangeCount === 0) return;
    const range = sel.getRangeAt(0);
    if (!el.contains(range.commonAncestorContainer)) return;

    savedRangeRef.current = range.cloneRange();

    try {
      const baseInline: Record<string, boolean> = {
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
      };

      // Detect mixed formatting across selected text nodes
      const nextMixed: Record<string, boolean> = {};
      if (!range.collapsed) {
        const walker = document.createTreeWalker(
          range.commonAncestorContainer.nodeType === Node.TEXT_NODE
            ? range.commonAncestorContainer.parentElement || el
            : range.commonAncestorContainer,
          NodeFilter.SHOW_TEXT
        );
        const tagsSeen = { bold: new Set<boolean>(), italic: new Set<boolean>(), underline: new Set<boolean>(), strike: new Set<boolean>() };
        let node: Node | null;
        while ((node = walker.nextNode())) {
          if (!range.intersectsNode(node) || !(node.textContent || '').trim()) continue;
          let curr: HTMLElement | null = node.parentElement;
          let isB = false;
          let isI = false;
          let isU = false;
          let isS = false;
          while (curr && curr !== el) {
            const tag = curr.tagName;
            const cs = window.getComputedStyle(curr);
            if (tag === 'B' || tag === 'STRONG' || Number(cs.fontWeight) >= 600) isB = true;
            if (tag === 'I' || tag === 'EM' || cs.fontStyle === 'italic') isI = true;
            if (tag === 'U' || cs.textDecorationLine.includes('underline')) isU = true;
            if (tag === 'S' || tag === 'STRIKE' || tag === 'DEL' || cs.textDecorationLine.includes('line-through')) isS = true;
            curr = curr.parentElement;
          }
          tagsSeen.bold.add(isB);
          tagsSeen.italic.add(isI);
          tagsSeen.underline.add(isU);
          tagsSeen.strike.add(isS);
        }
        if (tagsSeen.bold.size > 1) { nextMixed.bold = true; baseInline.bold = false; }
        if (tagsSeen.italic.size > 1) { nextMixed.italic = true; baseInline.italic = false; }
        if (tagsSeen.underline.size > 1) { nextMixed.underline = true; baseInline.underline = false; }
        if (tagsSeen.strike.size > 1) { nextMixed.strikeThrough = true; baseInline.strikeThrough = false; }
      }
      setMixedFormats(nextMixed);
      setActiveFormats(baseInline);

      // Inspect ancestor elements for Heading, Alignment, List Style, Color, Highlight
      const anchorEl =
        range.startContainer.nodeType === Node.TEXT_NODE
          ? range.startContainer.parentElement
          : (range.startContainer as HTMLElement);

      let foundTable: HTMLTableElement | null = null;
      let detectedH: WebHeadingType = 'P';
      let detectedList: WebListStyleType = 'none';
      let detectedAlign: WebAlignType = baseInline.justifyCenter
        ? 'center'
        : baseInline.justifyRight
          ? 'right'
          : baseInline.justifyFull
            ? 'justify'
            : 'left';
      let detectedTextColor = '';
      let detectedHl = '';

      let curr: HTMLElement | null = anchorEl;
      while (curr && curr !== el) {
        const tag = curr.tagName;
        if (!foundTable && tag === 'TABLE') foundTable = curr as HTMLTableElement;
        if (detectedH === 'P') {
          if (tag === 'H1') detectedH = curr.dataset.edgeTitle === '1' ? 'TITLE' : 'H1';
          else if (tag === 'H2') detectedH = 'H2';
          else if (tag === 'H3') detectedH = 'H3';
          else if (tag === 'H4') detectedH = 'H4';
          else if (tag === 'BLOCKQUOTE') detectedH = 'BLOCKQUOTE';
        }
        if (detectedList === 'none') {
          if (curr.dataset.edgeCheck === 'true') detectedList = 'checklist';
          else if (tag === 'UL') {
            const lst = curr.style.listStyleType || 'disc';
            if (curr.style.marginLeft && parseInt(curr.style.marginLeft, 10) >= 16) detectedList = 'nested';
            else if (lst === 'circle') detectedList = 'circle';
            else if (lst === 'square') detectedList = 'square';
            else detectedList = 'disc';
          } else if (tag === 'OL') {
            const lst = curr.style.listStyleType || 'decimal';
            if (lst === 'lower-alpha') detectedList = 'lower-alpha';
            else if (lst === 'lower-roman') detectedList = 'lower-roman';
            else detectedList = 'decimal';
          }
        }
        if (curr.style.textAlign) {
          const ta = curr.style.textAlign.toLowerCase();
          if (ta === 'center' || ta === 'right' || ta === 'justify' || ta === 'left') {
            detectedAlign = ta as WebAlignType;
          }
        }
        if (!detectedHl && curr.style.backgroundColor && curr.style.backgroundColor !== 'transparent' && curr.style.backgroundColor !== 'rgba(0, 0, 0, 0)') {
          detectedHl = rgbToHex(curr.style.backgroundColor) || curr.style.backgroundColor;
        }
        if (!detectedTextColor && curr.style.color) {
          const hex = rgbToHex(curr.style.color);
          if (hex && hex !== '#101318') detectedTextColor = hex;
        }
        curr = curr.parentElement;
      }

      setFocusedTableEl(foundTable);
      setActiveHeading(detectedH);
      setActiveListStyle(detectedList);
      setActiveAlign(detectedAlign);
      setActiveTextColor(detectedTextColor);
      setActiveHighlight(detectedHl);
    } catch {
      // Ignore outside document selection
    }
  }, []);

  useEffect(() => {
    const onSelectionChange = () => refreshActiveFormats();
    document.addEventListener('selectionchange', onSelectionChange);
    return () => document.removeEventListener('selectionchange', onSelectionChange);
  }, [refreshActiveFormats]);

  // Update Image Resize Overlay Bounding Box on Scroll / Window Resize / DOM Change
  const refreshImageOverlay = useCallback(() => {
    if (!selectedImgEl || !scrollAreaRef.current || !editorRef.current?.contains(selectedImgEl)) {
      setImgOverlayBox(null);
      return;
    }
    const scrollRect = scrollAreaRef.current.getBoundingClientRect();
    const imgRect = selectedImgEl.getBoundingClientRect();
    const editorWidth = editorRef.current.clientWidth || 320;
    const alignAttr = (selectedImgEl.dataset.align as 'left' | 'center' | 'right') || 'center';
    const pct = Math.round((imgRect.width / editorWidth) * 100);
    setImgOverlayBox({
      top: imgRect.top - scrollRect.top + scrollAreaRef.current.scrollTop,
      left: imgRect.left - scrollRect.left + scrollAreaRef.current.scrollLeft,
      width: imgRect.width,
      height: imgRect.height,
      align: alignAttr,
      pct: Math.max(15, Math.min(100, pct)),
    });
  }, [selectedImgEl]);

  useEffect(() => {
    refreshImageOverlay();
    window.addEventListener('resize', refreshImageOverlay);
    return () => window.removeEventListener('resize', refreshImageOverlay);
  }, [refreshImageOverlay, htmlContent]);

  const runExec = (cmd: string, value?: string) => {
    editorRef.current?.focus();
    restoreSelectionRange();
    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
    setRedoStack([]);
    document.execCommand(cmd, false, value);
    syncFromDom(false);
    refreshActiveFormats();
  };

  const insertHtmlAtCursor = (snippet: string) => {
    editorRef.current?.focus();
    restoreSelectionRange();
    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
    setRedoStack([]);
    const ok = document.execCommand('insertHTML', false, snippet);
    if (!ok && editorRef.current) {
      editorRef.current.innerHTML += snippet;
    }
    syncFromDom(false);
    refreshActiveFormats();
  };

  const handleApplyHeading = (h: WebHeadingType) => {
    editorRef.current?.focus();
    restoreSelectionRange();
    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
    const target: WebHeadingType = activeHeading === h && h !== 'P' ? 'P' : h;
    const blockTag = target === 'TITLE' ? 'H1' : target;
    document.execCommand('formatBlock', false, blockTag);
    const sel = window.getSelection();
    const anchorEl =
      sel && sel.rangeCount > 0
        ? (sel.getRangeAt(0).startContainer.nodeType === Node.TEXT_NODE
            ? sel.getRangeAt(0).startContainer.parentElement
            : (sel.getRangeAt(0).startContainer as HTMLElement))?.closest('h1,h2,h3,h4,p,blockquote') as HTMLElement | null
        : null;
    if (anchorEl) {
      if (target === 'TITLE') {
        anchorEl.dataset.edgeTitle = '1';
        anchorEl.style.fontSize = '1.75rem';
      } else {
        delete anchorEl.dataset.edgeTitle;
        anchorEl.style.fontSize = '';
      }
    }
    syncFromDom(false);
    refreshActiveFormats();
  };

  const handleApplyListStyle = (style: WebListStyleType) => {
    editorRef.current?.focus();
    restoreSelectionRange();
    if (style === 'checklist') {
      insertHtmlAtCursor(
        `<div data-edge-check="true" style="display:flex;align-items:flex-start;gap:8px;margin:4px 0;"><input type="checkbox" style="margin-top:4px;accent-color:#A5B4FC;cursor:pointer;" /><span>Task item</span></div>`
      );
      return;
    }
    if (style === 'nested') {
      insertHtmlAtCursor(`<ul style="margin-left:22px;list-style-type:circle;"><li>Nested item</li></ul>`);
      return;
    }

    // Toggle off if selecting active list style
    if (activeListStyle === style) {
      if (style === 'decimal' || style === 'lower-alpha' || style === 'lower-roman') {
        runExec('insertOrderedList');
      } else {
        runExec('insertUnorderedList');
      }
      return;
    }

    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
    const isOrdered = style === 'decimal' || style === 'lower-alpha' || style === 'lower-roman';
    if (isOrdered) {
      if (!activeFormats.insertOrderedList) document.execCommand('insertOrderedList');
    } else {
      if (!activeFormats.insertUnorderedList) document.execCommand('insertUnorderedList');
    }

    const sel = window.getSelection();
    if (sel && sel.rangeCount > 0) {
      const node = sel.getRangeAt(0).startContainer;
      const listEl = (node.nodeType === Node.TEXT_NODE ? node.parentElement : (node as HTMLElement))?.closest('ul,ol') as HTMLElement | null;
      if (listEl) {
        listEl.style.listStyleType = style;
      }
    }
    syncFromDom(false);
    refreshActiveFormats();
  };

  const handleApplyAlign = (align: WebAlignType) => {
    const target: WebAlignType = activeAlign === align && align !== 'left' ? 'left' : align;
    const cmd =
      target === 'center'
        ? 'justifyCenter'
        : target === 'right'
          ? 'justifyRight'
          : target === 'justify'
            ? 'justifyFull'
            : 'justifyLeft';
    runExec(cmd);
  };

  const handleApplyTextColor = (hex: string) => {
    editorRef.current?.focus();
    restoreSelectionRange();
    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
    if (!hex) {
      document.execCommand('foreColor', false, 'inherit');
    } else {
      document.execCommand('foreColor', false, hex);
    }
    syncFromDom(false);
    refreshActiveFormats();
  };

  const handleApplyHighlight = (opt: HighlightOption) => {
    editorRef.current?.focus();
    restoreSelectionRange();
    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);

    const toggleOff =
      opt.bg === 'transparent' ||
      (activeHighlight && activeHighlight.toLowerCase() === opt.bg.toLowerCase());

    if (toggleOff) {
      document.execCommand('hiliteColor', false, 'transparent');
      document.execCommand('foreColor', false, 'inherit');
    } else {
      document.execCommand('hiliteColor', false, opt.bg);
      if (opt.ink) {
        document.execCommand('foreColor', false, opt.ink);
      }
    }
    syncFromDom(false);
    refreshActiveFormats();
  };

  const handleClearFormatting = () => {
    editorRef.current?.focus();
    restoreSelectionRange();
    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
    document.execCommand('removeFormat');
    document.execCommand('hiliteColor', false, 'transparent');
    document.execCommand('foreColor', false, 'inherit');
    document.execCommand('formatBlock', false, 'P');
    if (document.queryCommandState('insertUnorderedList')) document.execCommand('insertUnorderedList');
    if (document.queryCommandState('insertOrderedList')) document.execCommand('insertOrderedList');
    document.execCommand('justifyLeft');
    syncFromDom(false);
    refreshActiveFormats();
  };

  const handleInsertTable = (rows: number, cols: number) => {
    const headerCells = Array.from({ length: cols }, (_, i) => `<th>Col ${i + 1}</th>`).join('');
    const bodyRows = Array.from(
      { length: Math.max(1, rows - 1) },
      () => `<tr>${Array.from({ length: cols }, () => '<td><br></td>').join('')}</tr>`
    ).join('');
    insertHtmlAtCursor(
      `<div data-edge-table-wrap="1" style="overflow-x:auto;margin:10px 0;"><table data-edge-table="1"><thead><tr>${headerCells}</tr></thead><tbody>${bodyRows}</tbody></table></div><p><br></p>`
    );
  };

  // Interactive Table Row/Column Mutations
  const mutateFocusedTable = (action: 'addRow' | 'delRow' | 'addCol' | 'delCol' | 'remove') => {
    if (!focusedTableEl) return;
    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
    if (action === 'remove') {
      const wrap = focusedTableEl.closest('[data-edge-table-wrap="1"]') || focusedTableEl;
      wrap.remove();
      setFocusedTableEl(null);
      syncFromDom(false);
      return;
    }
    const rows = Array.from(focusedTableEl.rows);
    const colCount = rows[0]?.cells.length || 2;
    if (action === 'addRow') {
      const tbody = focusedTableEl.tBodies[0] || focusedTableEl;
      const tr = tbody.insertRow();
      for (let i = 0; i < colCount; i++) {
        const td = tr.insertCell();
        td.innerHTML = '<br>';
      }
    } else if (action === 'delRow') {
      if (rows.length > 1) {
        const lastRow = rows[rows.length - 1];
        lastRow.remove();
      }
    } else if (action === 'addCol') {
      rows.forEach((row, rIdx) => {
        const cell = rIdx === 0 ? document.createElement('th') : document.createElement('td');
        cell.innerHTML = rIdx === 0 ? `Col ${row.cells.length + 1}` : '<br>';
        row.appendChild(cell);
      });
    } else if (action === 'delCol' && colCount > 1) {
      rows.forEach((row) => {
        if (row.cells.length > 1) row.deleteCell(row.cells.length - 1);
      });
    }
    syncFromDom(false);
  };

  const handleImageCornerResizeStart = (
    e: React.PointerEvent<HTMLDivElement>,
    dirX: 1 | -1
  ) => {
    e.preventDefault();
    e.stopPropagation();
    if (!selectedImgEl || !editorRef.current) return;
    const startX = e.clientX;
    const startWidth = selectedImgEl.getBoundingClientRect().width;
    const maxWidth = editorRef.current.clientWidth || 360;
    const natRatio =
      selectedImgEl.naturalWidth > 0 && selectedImgEl.naturalHeight > 0
        ? selectedImgEl.naturalWidth / selectedImgEl.naturalHeight
        : startWidth / Math.max(40, selectedImgEl.getBoundingClientRect().height);

    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);

    const onMove = (ev: PointerEvent) => {
      const dx = (ev.clientX - startX) * dirX;
      const nextWidth = Math.max(80, Math.min(maxWidth, startWidth + dx));
      const nextPct = Math.round((nextWidth / maxWidth) * 100);
      selectedImgEl.style.width = `${nextPct}%`;
      selectedImgEl.style.height = 'auto';
      selectedImgEl.style.aspectRatio = String(natRatio);
      selectedImgEl.dataset.w = String(nextPct);
      refreshImageOverlay();
    };

    const onUp = () => {
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
      syncFromDom(false);
      refreshImageOverlay();
    };

    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
  };

  const handleSetImageAlign = (align: 'left' | 'center' | 'right') => {
    if (!selectedImgEl) return;
    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
    selectedImgEl.dataset.align = align;
    selectedImgEl.style.display = 'block';
    if (align === 'left') {
      selectedImgEl.style.marginLeft = '0';
      selectedImgEl.style.marginRight = 'auto';
    } else if (align === 'right') {
      selectedImgEl.style.marginLeft = 'auto';
      selectedImgEl.style.marginRight = '0';
    } else {
      selectedImgEl.style.marginLeft = 'auto';
      selectedImgEl.style.marginRight = 'auto';
    }
    syncFromDom(false);
    refreshImageOverlay();
  };

  const handleDeleteSelectedImage = () => {
    if (!selectedImgEl) return;
    setUndoStack((prev) => [...prev.slice(-49), htmlContent]);
    selectedImgEl.remove();
    setSelectedImgEl(null);
    setImgOverlayBox(null);
    syncFromDom(false);
  };

  const handleUndo = () => {
    const prev = undoStack[undoStack.length - 1];
    if (prev === undefined || !editorRef.current) return;
    setRedoStack((r) => [...r.slice(-49), htmlContent]);
    setUndoStack((u) => u.slice(0, -1));
    editorRef.current.innerHTML = prev;
    syncFromDom(false);
    refreshActiveFormats();
  };

  const handleRedo = () => {
    const next = redoStack[redoStack.length - 1];
    if (next === undefined || !editorRef.current) return;
    setUndoStack((u) => [...u.slice(-49), htmlContent]);
    setRedoStack((r) => r.slice(0, -1));
    editorRef.current.innerHTML = next;
    syncFromDom(false);
    refreshActiveFormats();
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
    if (target.tagName === 'IMG') {
      setSelectedImgEl(target as HTMLImageElement);
      setFocusedTableEl(null);
      return;
    } else {
      setSelectedImgEl(null);
    }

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

  // Drag Handle logic for TOP <-> BOTTOM Formatting Ribbon
  const handleRibbonGripPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    e.currentTarget.setPointerCapture(e.pointerId);
    ribbonDragStartY.current = e.clientY;
    setIsDraggingRibbon(true);
    setRibbonDragOffset(0);
  };

  const handleRibbonGripPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (ribbonDragStartY.current === null) return;
    const dy = e.clientY - ribbonDragStartY.current;
    setRibbonDragOffset(Math.max(-90, Math.min(90, dy)));
  };

  const handleRibbonGripPointerUp = (e: React.PointerEvent<HTMLDivElement>) => {
    if (ribbonDragStartY.current === null) return;
    const dy = e.clientY - ribbonDragStartY.current;
    ribbonDragStartY.current = null;
    setIsDraggingRibbon(false);
    setRibbonDragOffset(0);

    if (Math.abs(dy) < 6) {
      // Quick tap on grip toggles position smoothly
      const next = settings.ribbonPosition === 'BOTTOM' ? 'TOP' : 'BOTTOM';
      onUpdateSettings({ ribbonPosition: next });
      onNotify(`Formatting ribbon moved to ${next === 'TOP' ? 'Top' : 'Bottom'}`);
    } else if (settings.ribbonPosition === 'BOTTOM' && dy < -44) {
      onUpdateSettings({ ribbonPosition: 'TOP' });
      onNotify('Formatting ribbon docked at Top');
    } else if (settings.ribbonPosition === 'TOP' && dy > 44) {
      onUpdateSettings({ ribbonPosition: 'BOTTOM' });
      onNotify('Formatting ribbon docked at Bottom');
    }
  };

  const openAnchoredPopup = (kind: SmartPopupKind, e: React.MouseEvent<HTMLButtonElement>) => {
    saveSelectionRange();
    const rect = e.currentTarget.getBoundingClientRect();
    setOpenPopup((curr) => (curr?.kind === kind ? null : { kind, rect }));
  };

  const ToolbarBtn: React.FC<{
    icon: React.ReactNode;
    label: string;
    active?: boolean;
    mixed?: boolean;
    disabled?: boolean;
    swatchColor?: string;
    onClick: (e: React.MouseEvent<HTMLButtonElement>) => void;
  }> = ({ icon, label, active, mixed, disabled, swatchColor, onClick }) => (
    <button
      type="button"
      disabled={disabled}
      onMouseDown={(e) => {
        e.preventDefault();
        saveSelectionRange();
      }}
      onClick={onClick}
      aria-label={label}
      title={label}
      className={`relative w-9 h-9 shrink-0 rounded-[10px] flex items-center justify-center transition-colors disabled:opacity-30 ${
        active
          ? 'bg-[#27365F] text-white'
          : mixed
            ? 'bg-[#27365F]/45 text-white'
            : 'text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/10'
      }`}
    >
      <span style={swatchColor ? { color: swatchColor } : undefined}>{icon}</span>
      {mixed && !active && (
        <span className="absolute top-1 right-1 w-1.5 h-1.5 rounded-full bg-[var(--edge-accent)]" />
      )}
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
      onMouseDown={(e) => {
        e.preventDefault();
        saveSelectionRange();
      }}
      onClick={onClick}
      className={`px-3 py-2.5 rounded-[12px] border text-xs font-medium flex items-center gap-2 transition-colors ${
        active
          ? 'bg-[#27365F] text-white border-[var(--edge-accent)]'
          : 'bg-[var(--edge-secondary)] text-[var(--edge-text)] border-[var(--edge-divider)] hover:border-[var(--edge-accent)]'
      }`}
    >
      <span className={active ? 'text-white shrink-0' : 'text-[var(--edge-accent)] shrink-0'}>{icon}</span>
      <span className="truncate">{label}</span>
    </button>
  );

  const formattingRibbon = (
    <div
      style={{
        transform: isDraggingRibbon ? `translateY(${ribbonDragOffset}px)` : 'translateY(0px)',
      }}
      className={`${
        settings.ribbonPosition === 'TOP' ? 'border-b' : 'border-t'
      } border-[var(--edge-divider)] bg-[var(--edge-surface)] px-1.5 py-1.5 flex items-center gap-1 transition-transform ${
        isDraggingRibbon ? 'duration-0 ring-1 ring-[var(--edge-accent)]/60 z-30' : 'duration-200'
      }`}
    >
      {/* Drag Handle Grip */}
      <div
        role="button"
        tabIndex={0}
        onPointerDown={handleRibbonGripPointerDown}
        onPointerMove={handleRibbonGripPointerMove}
        onPointerUp={handleRibbonGripPointerUp}
        onPointerCancel={handleRibbonGripPointerUp}
        title="Drag up/down or tap to move Formatting Ribbon between Top and Bottom"
        aria-label="Drag Formatting Ribbon"
        className="w-7 h-9 shrink-0 rounded-[8px] flex items-center justify-center text-[var(--edge-muted)] hover:text-[var(--edge-accent)] hover:bg-white/5 cursor-grab active:cursor-grabbing touch-none select-none"
      >
        <GripVertical className="w-4 h-4" />
      </div>

      <div className="flex-1 min-w-0 flex items-center gap-1 overflow-x-auto">
        <ToolbarBtn icon={<Undo2 className="w-4 h-4" />} label="Undo" disabled={undoStack.length === 0} onClick={handleUndo} />
        <ToolbarBtn icon={<Redo2 className="w-4 h-4" />} label="Redo" disabled={redoStack.length === 0} onClick={handleRedo} />
        <div className="w-px h-5 bg-[var(--edge-divider)] mx-0.5 shrink-0" />

        <ToolbarBtn
          icon={<Bold className="w-4 h-4" />}
          label="Bold"
          active={activeFormats.bold}
          mixed={mixedFormats.bold}
          onClick={() => runExec('bold')}
        />
        <ToolbarBtn
          icon={<Italic className="w-4 h-4" />}
          label="Italic"
          active={activeFormats.italic}
          mixed={mixedFormats.italic}
          onClick={() => runExec('italic')}
        />
        <ToolbarBtn
          icon={<Underline className="w-4 h-4" />}
          label="Underline"
          active={activeFormats.underline}
          mixed={mixedFormats.underline}
          onClick={() => runExec('underline')}
        />
        <ToolbarBtn
          icon={<Strikethrough className="w-4 h-4" />}
          label="Strikethrough"
          active={activeFormats.strikeThrough}
          mixed={mixedFormats.strikeThrough}
          onClick={() => runExec('strikeThrough')}
        />

        <div className="w-px h-5 bg-[var(--edge-divider)] mx-0.5 shrink-0" />

        <ToolbarBtn
          icon={<Type className="w-4 h-4" />}
          label="Headings"
          active={activeHeading !== 'P'}
          onClick={(e) => openAnchoredPopup('HEADING', e)}
        />
        <ToolbarBtn
          icon={<List className="w-4 h-4" />}
          label="Lists"
          active={activeListStyle !== 'none'}
          onClick={(e) => openAnchoredPopup('LISTS', e)}
        />
        <ToolbarBtn
          icon={
            activeAlign === 'center' ? (
              <AlignCenter className="w-4 h-4" />
            ) : activeAlign === 'right' ? (
              <AlignRight className="w-4 h-4" />
            ) : activeAlign === 'justify' ? (
              <AlignJustify className="w-4 h-4" />
            ) : (
              <AlignLeft className="w-4 h-4" />
            )
          }
          label="Alignment"
          active={activeAlign !== 'left'}
          onClick={(e) => openAnchoredPopup('ALIGNMENT', e)}
        />
        <ToolbarBtn
          icon={<Palette className="w-4 h-4" />}
          label="Text Color"
          active={Boolean(activeTextColor)}
          swatchColor={activeTextColor || undefined}
          onClick={(e) => openAnchoredPopup('TEXT_COLOR', e)}
        />
        <ToolbarBtn
          icon={<Highlighter className="w-4 h-4" />}
          label="Highlight Color"
          active={Boolean(activeHighlight)}
          swatchColor={activeHighlight || undefined}
          onClick={(e) => openAnchoredPopup('HIGHLIGHT', e)}
        />
        <ToolbarBtn
          icon={<SlidersHorizontal className="w-4 h-4" />}
          label="Line Spacing"
          active={Math.abs(lineSpacing - 1.5) > 0.05}
          onClick={(e) => openAnchoredPopup('LINE_SPACING', e)}
        />
        <ToolbarBtn icon={<Table2 className="w-4 h-4" />} label="Insert Table" onClick={() => setShowTableModal(true)} />
        <ToolbarBtn icon={<ImageIcon className="w-4 h-4" />} label="Insert Image" onClick={() => imageInputRef.current?.click()} />
        <ToolbarBtn icon={<Eraser className="w-4 h-4" />} label="Clear Formatting" onClick={handleClearFormatting} />
      </div>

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
        <span className="hidden sm:inline">Tools</span>
      </button>
    </div>
  );

  return (
    <div
      style={{ backgroundColor: color || 'var(--edge-surface)' }}
      className="rounded-[20px] border border-[var(--edge-divider)] overflow-hidden flex flex-col h-[calc(100vh-5.5rem)] lg:h-[calc(100vh-6rem)]"
    >
      {/* Dynamic App Bar */}
      <div className="px-2.5 py-2 border-b border-[var(--edge-divider)] flex items-center justify-between gap-2 bg-[var(--edge-surface)] shrink-0">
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
                className="absolute right-0 top-10 z-40 w-52 rounded-[14px] bg-[var(--edge-secondary)] border border-[var(--edge-divider)] shadow-xl py-1"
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
                    const next = settings.ribbonPosition === 'BOTTOM' ? 'TOP' : 'BOTTOM';
                    onUpdateSettings({ ribbonPosition: next });
                    onNotify(`Formatting ribbon moved to ${next === 'TOP' ? 'Top' : 'Bottom'}`);
                  }}
                  className="w-full px-3 py-2 text-left text-xs text-[var(--edge-text)] hover:bg-white/5 flex items-center gap-2.5"
                >
                  <ArrowUpDown className="w-4 h-4 text-[var(--edge-accent)]" />
                  {settings.ribbonPosition === 'BOTTOM' ? 'Move Ribbon to Top' : 'Move Ribbon to Bottom'}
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
        <div className="px-4 py-2.5 bg-[var(--edge-secondary)] border-b border-[var(--edge-divider)] space-y-2 shrink-0">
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
        <div className="px-4 py-2.5 bg-[var(--edge-secondary)] border-b border-[var(--edge-divider)] flex items-center gap-2.5 overflow-x-auto shrink-0">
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

      {/* Dock Formatting Ribbon at TOP when configured */}
      {settings.ribbonPosition === 'TOP' && formattingRibbon}

      {/* Contextual Grid Table Bar when a table cell is focused */}
      {focusedTableEl && (
        <div className="px-3 py-1.5 bg-[var(--edge-secondary)] border-b border-[var(--edge-divider)] flex items-center gap-1.5 overflow-x-auto shrink-0">
          <span className="text-[11px] font-medium text-[var(--edge-muted)] mr-1">Table:</span>
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => mutateFocusedTable('addRow')}
            className="px-2.5 py-1 rounded-lg bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-xs text-[var(--edge-accent)] hover:border-[var(--edge-accent)] whitespace-nowrap"
          >
            + Row
          </button>
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => mutateFocusedTable('delRow')}
            className="px-2.5 py-1 rounded-lg bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-xs text-[var(--edge-text)] whitespace-nowrap"
          >
            - Row
          </button>
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => mutateFocusedTable('addCol')}
            className="px-2.5 py-1 rounded-lg bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-xs text-[var(--edge-accent)] hover:border-[var(--edge-accent)] whitespace-nowrap"
          >
            + Col
          </button>
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => mutateFocusedTable('delCol')}
            className="px-2.5 py-1 rounded-lg bg-[var(--edge-surface)] border border-[var(--edge-divider)] text-xs text-[var(--edge-text)] whitespace-nowrap"
          >
            - Col
          </button>
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => mutateFocusedTable('remove')}
            className="px-2.5 py-1 rounded-lg bg-[var(--edge-surface)] border border-[var(--edge-error)]/40 text-xs text-[var(--edge-error)] whitespace-nowrap"
          >
            Remove Table
          </button>
        </div>
      )}

      {/* Unified Smooth Scrollable Writing Area */}
      <div
        ref={scrollAreaRef}
        onScroll={refreshImageOverlay}
        className="relative p-5 pb-24 flex-1 min-h-0 flex flex-col gap-3 overflow-y-auto overscroll-contain"
      >
        {!isTitleCommitted && (
          <div className="pb-2.5 border-b border-[var(--edge-divider)] flex items-center gap-2 shrink-0">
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
          onMouseUp={refreshActiveFormats}
          onClick={handleEditorClick}
          data-placeholder="Write your rich note in Bangla or English..."
          style={{
            lineHeight: lineSpacing,
            '--edge-para-gap': `${paraSpacing}px`,
          } as React.CSSProperties}
          className="flex-1 min-h-[260px] outline-none text-[15px] text-[var(--edge-text)] empty:before:content-[attr(data-placeholder)] empty:before:text-[var(--edge-muted)] [&_p]:mb-[var(--edge-para-gap)] [&_h1]:text-2xl [&_h1]:font-bold [&_h1]:my-2 [&_h2]:text-xl [&_h2]:font-semibold [&_h2]:my-1.5 [&_h3]:text-lg [&_h3]:font-semibold [&_h3]:my-1 [&_h4]:text-base [&_h4]:font-semibold [&_blockquote]:border-l-2 [&_blockquote]:border-[#A5B4FC] [&_blockquote]:pl-3 [&_blockquote]:italic [&_blockquote]:text-[var(--edge-muted)] [&_ul]:list-disc [&_ul]:pl-6 [&_ol]:list-decimal [&_ol]:pl-6 [&_a]:text-[#A5B4FC] [&_a]:underline [&_pre]:bg-[#101318] [&_pre]:p-3 [&_pre]:rounded-xl [&_pre]:font-mono [&_pre]:text-xs [&_table]:w-full [&_table]:min-w-[320px] [&_table]:border-collapse [&_table]:border [&_table]:border-[#303641] [&_th]:border [&_th]:border-[#303641] [&_th]:bg-[#232B38]/70 [&_th]:font-semibold [&_th]:p-2 [&_th]:text-left [&_td]:border [&_td]:border-[#303641] [&_td]:p-2 [&_td]:align-top [&_img]:max-w-full [&_img]:rounded-xl [&_img]:my-2 [&_img]:cursor-pointer"
        />

        {/* Selected Image Corner Resize Handles & Alignment Bar Overlay */}
        {imgOverlayBox && (
          <div
            style={{
              top: `${imgOverlayBox.top}px`,
              left: `${imgOverlayBox.left}px`,
              width: `${imgOverlayBox.width}px`,
              height: `${imgOverlayBox.height}px`,
            }}
            className="absolute z-20 pointer-events-none border-2 border-[var(--edge-accent)] rounded-xl"
          >
            {/* Contextual Image Controls Bar */}
            <div
              onClick={(e) => e.stopPropagation()}
              className="pointer-events-auto absolute -top-11 left-1/2 -translate-x-1/2 flex items-center gap-1 px-2 py-1 rounded-xl bg-[var(--edge-surface)] border border-[var(--edge-divider)] shadow-xl whitespace-nowrap"
            >
              <span className="text-[11px] font-mono-tabular text-[var(--edge-accent)] px-1">
                {imgOverlayBox.pct}%
              </span>
              <button
                type="button"
                onClick={() => handleSetImageAlign('left')}
                aria-label="Align image left"
                className={`w-7 h-7 rounded-lg flex items-center justify-center ${
                  imgOverlayBox.align === 'left' ? 'bg-[#27365F] text-white' : 'text-[var(--edge-text)]'
                }`}
              >
                <AlignLeft className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={() => handleSetImageAlign('center')}
                aria-label="Align image center"
                className={`w-7 h-7 rounded-lg flex items-center justify-center ${
                  imgOverlayBox.align === 'center' ? 'bg-[#27365F] text-white' : 'text-[var(--edge-text)]'
                }`}
              >
                <AlignCenter className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={() => handleSetImageAlign('right')}
                aria-label="Align image right"
                className={`w-7 h-7 rounded-lg flex items-center justify-center ${
                  imgOverlayBox.align === 'right' ? 'bg-[#27365F] text-white' : 'text-[var(--edge-text)]'
                }`}
              >
                <AlignRight className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={handleDeleteSelectedImage}
                aria-label="Delete image"
                className="w-7 h-7 rounded-lg flex items-center justify-center text-[var(--edge-error)]"
              >
                <Trash2 className="w-3.5 h-3.5" />
              </button>
            </div>

            {/* 4 Touch-Friendly Corner Resize Handles (Proportional Aspect-Ratio Locked) */}
            {(
              [
                { pos: '-top-3 -left-3 cursor-nwse-resize', dir: -1 },
                { pos: '-top-3 -right-3 cursor-nesw-resize', dir: 1 },
                { pos: '-bottom-3 -left-3 cursor-nesw-resize', dir: -1 },
                { pos: '-bottom-3 -right-3 cursor-nwse-resize', dir: 1 },
              ] as const
            ).map((h, i) => (
              <div
                key={i}
                onPointerDown={(e) => handleImageCornerResizeStart(e, h.dir)}
                className={`pointer-events-auto touch-none absolute ${h.pos} w-7 h-7 flex items-center justify-center`}
              >
                <span className="w-3.5 h-3.5 rounded-full bg-[var(--edge-accent)] border-2 border-[#101318] shadow" />
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Expandable 7-Category Formatting Drawer */}
      {showAllTools && (
        <div className="border-t border-[var(--edge-divider)] bg-[var(--edge-surface)] p-3 space-y-3 shrink-0 max-h-[42vh] overflow-y-auto">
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
              <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Title" active={activeHeading === 'TITLE'} onClick={() => handleApplyHeading('TITLE')} />
              <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Heading 1" active={activeHeading === 'H1'} onClick={() => handleApplyHeading('H1')} />
              <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Heading 2" active={activeHeading === 'H2'} onClick={() => handleApplyHeading('H2')} />
              <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Heading 3" active={activeHeading === 'H3'} onClick={() => handleApplyHeading('H3')} />
              <ToolTile icon={<Type className="w-3.5 h-3.5" />} label="Heading 4" active={activeHeading === 'H4'} onClick={() => handleApplyHeading('H4')} />
              <ToolTile icon={<FileText className="w-3.5 h-3.5" />} label="Normal" active={activeHeading === 'P'} onClick={() => handleApplyHeading('P')} />
              <ToolTile icon={<Quote className="w-3.5 h-3.5" />} label="Quote" active={activeHeading === 'BLOCKQUOTE'} onClick={() => handleApplyHeading('BLOCKQUOTE')} />
            </div>
          )}

          {activeTab === 'Appearance' && (
            <div className="space-y-2.5">
              <div className="flex flex-wrap items-center gap-2">
                <span className="text-xs text-[var(--edge-muted)] mr-1">Text:</span>
                {WEB_TEXT_PALETTE.map((c) => (
                  <button
                    key={c.label}
                    type="button"
                    onMouseDown={(e) => e.preventDefault()}
                    onClick={() => handleApplyTextColor(c.color)}
                    style={{ backgroundColor: c.color || 'var(--edge-text)' }}
                    aria-label={`Text ${c.label}`}
                    className={`w-6 h-6 rounded-full border ${
                      activeTextColor.toLowerCase() === c.color.toLowerCase()
                        ? 'border-2 border-[var(--edge-accent)] scale-110'
                        : 'border-[var(--edge-divider)]'
                    }`}
                  />
                ))}
                <span className="text-xs text-[var(--edge-muted)] ml-2 mr-1">Highlight:</span>
                {WEB_VIBRANT_HIGHLIGHTS.map((c) => (
                  <button
                    key={c.label}
                    type="button"
                    onMouseDown={(e) => e.preventDefault()}
                    onClick={() => handleApplyHighlight(c)}
                    style={{ backgroundColor: c.bg === 'transparent' ? 'var(--edge-secondary)' : c.bg }}
                    aria-label={`Highlight ${c.label}`}
                    className={`w-6 h-6 rounded-full border ${
                      activeHighlight.toLowerCase() === c.bg.toLowerCase()
                        ? 'border-2 border-[var(--edge-accent)] scale-110'
                        : 'border-[var(--edge-divider)]'
                    }`}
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
              <ToolTile icon={<List className="w-3.5 h-3.5" />} label="Disc Bullet" active={activeListStyle === 'disc'} onClick={() => handleApplyListStyle('disc')} />
              <ToolTile icon={<List className="w-3.5 h-3.5" />} label="Circle Bullet" active={activeListStyle === 'circle'} onClick={() => handleApplyListStyle('circle')} />
              <ToolTile icon={<List className="w-3.5 h-3.5" />} label="Square Bullet" active={activeListStyle === 'square'} onClick={() => handleApplyListStyle('square')} />
              <ToolTile icon={<ListOrdered className="w-3.5 h-3.5" />} label="Numbered" active={activeListStyle === 'decimal'} onClick={() => handleApplyListStyle('decimal')} />
              <ToolTile icon={<ListOrdered className="w-3.5 h-3.5" />} label="Alpha (a,b,c)" active={activeListStyle === 'lower-alpha'} onClick={() => handleApplyListStyle('lower-alpha')} />
              <ToolTile icon={<ListOrdered className="w-3.5 h-3.5" />} label="Roman (i,ii)" active={activeListStyle === 'lower-roman'} onClick={() => handleApplyListStyle('lower-roman')} />
              <ToolTile icon={<CheckSquare className="w-3.5 h-3.5" />} label="Checklist" active={activeListStyle === 'checklist'} onClick={() => handleApplyListStyle('checklist')} />
              <ToolTile icon={<ChevronRight className="w-3.5 h-3.5" />} label="Nested List" active={activeListStyle === 'nested'} onClick={() => handleApplyListStyle('nested')} />
            </div>
          )}

          {activeTab === 'Alignment' && (
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
              <ToolTile icon={<AlignLeft className="w-3.5 h-3.5" />} label="Align Left" active={activeAlign === 'left'} onClick={() => handleApplyAlign('left')} />
              <ToolTile icon={<AlignCenter className="w-3.5 h-3.5" />} label="Center" active={activeAlign === 'center'} onClick={() => handleApplyAlign('center')} />
              <ToolTile icon={<AlignRight className="w-3.5 h-3.5" />} label="Align Right" active={activeAlign === 'right'} onClick={() => handleApplyAlign('right')} />
              <ToolTile icon={<AlignJustify className="w-3.5 h-3.5" />} label="Justify" active={activeAlign === 'justify'} onClick={() => handleApplyAlign('justify')} />
              <ToolTile icon={<IndentIncrease className="w-3.5 h-3.5" />} label="Indent +" onClick={() => runExec('indent')} />
              <ToolTile icon={<IndentDecrease className="w-3.5 h-3.5" />} label="Indent -" onClick={() => runExec('outdent')} />
              <ToolTile
                icon={<SlidersHorizontal className="w-3.5 h-3.5" />}
                label={`Line ${lineSpacing.toFixed(2)}x`}
                onClick={() => setLineSpacing((v) => (v === 1.15 ? 1.5 : v === 1.5 ? 1.85 : 1.15))}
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
              <ToolTile icon={<Quote className="w-3.5 h-3.5" />} label="Quote Block" onClick={() => handleApplyHeading('BLOCKQUOTE')} />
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

      {/* Dock Formatting Ribbon at BOTTOM when configured */}
      {settings.ribbonPosition === 'BOTTOM' && formattingRibbon}

      {/* Smart Anchor Popup */}
      {openPopup && (
        <SmartToolPopup
          kind={openPopup.kind}
          anchorRect={openPopup.rect}
          preferAbove={settings.ribbonPosition === 'BOTTOM'}
          activeList={activeListStyle}
          activeAlign={activeAlign}
          activeHeading={activeHeading}
          activeTextColor={activeTextColor}
          activeHighlight={activeHighlight}
          lineSpacing={lineSpacing}
          onSelectList={handleApplyListStyle}
          onSelectAlign={handleApplyAlign}
          onSelectHeading={handleApplyHeading}
          onSelectTextColor={handleApplyTextColor}
          onSelectHighlight={handleApplyHighlight}
          onChangeLineSpacing={(s) => setLineSpacing(s)}
          onClose={() => setOpenPopup(null)}
        />
      )}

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
            insertHtmlAtCursor(
              `<img src="${String(reader.result)}" alt="${escapeHtml(file.name)}" data-align="center" data-w="85" style="width:85%;height:auto;display:block;margin-left:auto;margin-right:auto;" /><p><br></p>`
            );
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
            <h3 className="text-base font-semibold text-[var(--edge-text)]">Insert Grid Table</h3>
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
                  handleInsertTable(tableRows, tableCols);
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
