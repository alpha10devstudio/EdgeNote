import React, { useEffect, useRef } from 'react';
import {
  AlignCenter,
  AlignJustify,
  AlignLeft,
  AlignRight,
  Ban,
  Check,
  CheckSquare,
  ChevronRight,
  Circle,
  FileText,
  List,
  ListOrdered,
  Quote,
  SlidersHorizontal,
  Square,
  Type,
} from 'lucide-react';

export type SmartPopupKind =
  | 'LISTS'
  | 'ALIGNMENT'
  | 'HEADING'
  | 'TEXT_COLOR'
  | 'HIGHLIGHT'
  | 'LINE_SPACING';

export type WebListStyleType =
  | 'none'
  | 'disc'
  | 'circle'
  | 'square'
  | 'decimal'
  | 'lower-alpha'
  | 'lower-roman'
  | 'checklist'
  | 'nested';

export type WebHeadingType = 'TITLE' | 'H1' | 'H2' | 'H3' | 'H4' | 'P' | 'BLOCKQUOTE';
export type WebAlignType = 'left' | 'center' | 'right' | 'justify';

export interface HighlightOption {
  label: string;
  bg: string;
  ink: string | null;
}

export const WEB_TEXT_PALETTE = [
  { label: 'Default', color: '' },
  { label: 'Lavender', color: '#A5B4FC' },
  { label: 'Sky', color: '#7DD3FC' },
  { label: 'Mint', color: '#6EE7B7' },
  { label: 'Amber', color: '#FCD34D' },
  { label: 'Coral', color: '#EF5350' },
  { label: 'Rose', color: '#F472B6' },
  { label: 'Slate', color: '#CBD5E1' },
  { label: 'Ink', color: '#101318' },
];

export const WEB_VIBRANT_HIGHLIGHTS: HighlightOption[] = [
  { label: 'None', bg: 'transparent', ink: null },
  { label: 'Yellow', bg: '#FEF08A', ink: '#101318' },
  { label: 'Orange', bg: '#FED7AA', ink: '#101318' },
  { label: 'Pink', bg: '#FBCFE8', ink: '#101318' },
  { label: 'Red', bg: '#FECACA', ink: '#101318' },
  { label: 'Green', bg: '#BBF7D0', ink: '#101318' },
  { label: 'Blue', bg: '#BFDBFE', ink: '#101318' },
  { label: 'Purple', bg: '#DDD6FE', ink: '#101318' },
  { label: 'Cyan', bg: '#A5F3FC', ink: '#101318' },
];

interface SmartToolPopupProps {
  kind: SmartPopupKind;
  anchorRect: DOMRect | null;
  preferAbove: boolean;
  activeList: WebListStyleType;
  activeAlign: WebAlignType;
  activeHeading: WebHeadingType;
  activeTextColor: string;
  activeHighlight: string;
  lineSpacing: number;
  onSelectList: (style: WebListStyleType) => void;
  onSelectAlign: (align: WebAlignType) => void;
  onSelectHeading: (heading: WebHeadingType) => void;
  onSelectTextColor: (color: string) => void;
  onSelectHighlight: (option: HighlightOption) => void;
  onChangeLineSpacing: (spacing: number, closeAfter?: boolean) => void;
  onClose: () => void;
}

export const SmartToolPopup: React.FC<SmartToolPopupProps> = ({
  kind,
  anchorRect,
  preferAbove,
  activeList,
  activeAlign,
  activeHeading,
  activeTextColor,
  activeHighlight,
  lineSpacing,
  onSelectList,
  onSelectAlign,
  onSelectHeading,
  onSelectTextColor,
  onSelectHighlight,
  onChangeLineSpacing,
  onClose,
}) => {
  const popupRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    const handleOutside = (e: PointerEvent) => {
      if (popupRef.current && !popupRef.current.contains(e.target as Node)) {
        onClose();
      }
    };
    const handleEsc = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('pointerdown', handleOutside);
    window.addEventListener('keydown', handleEsc);
    return () => {
      window.removeEventListener('pointerdown', handleOutside);
      window.removeEventListener('keydown', handleEsc);
    };
  }, [onClose]);

  const widthPx =
    kind === 'TEXT_COLOR' || kind === 'HIGHLIGHT' ? 248 : kind === 'LISTS' ? 228 : 208;
  const estHeightPx =
    kind === 'LISTS' ? 320 : kind === 'HEADING' ? 290 : kind === 'TEXT_COLOR' ? 210 : 196;

  const vw = typeof window !== 'undefined' ? window.innerWidth : 400;
  const vh = typeof window !== 'undefined' ? window.innerHeight : 800;
  const margin = 12;

  const left = anchorRect
    ? Math.max(margin, Math.min(vw - widthPx - margin, anchorRect.left + anchorRect.width / 2 - widthPx / 2))
    : Math.max(margin, (vw - widthPx) / 2);

  let top = anchorRect
    ? preferAbove
      ? anchorRect.top - estHeightPx - 8
      : anchorRect.bottom + 8
    : vh / 2 - estHeightPx / 2;

  if (top < margin) {
    top = anchorRect ? Math.min(vh - estHeightPx - margin, anchorRect.bottom + 8) : margin;
  }
  if (top + estHeightPx > vh - margin) {
    top = Math.max(margin, vh - estHeightPx - margin);
  }

  const OptionRow: React.FC<{
    icon: React.ReactNode;
    label: string;
    selected: boolean;
    onClick: () => void;
  }> = ({ icon, label, selected, onClick }) => (
    <button
      type="button"
      onMouseDown={(e) => e.preventDefault()}
      onClick={() => {
        onClick();
        onClose();
      }}
      className={`w-full px-2.5 py-2 rounded-[10px] text-xs font-medium flex items-center gap-2.5 transition-colors ${
        selected
          ? 'bg-[#27365F] text-white'
          : 'text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/10'
      }`}
    >
      <span className={selected ? 'text-white' : 'text-[var(--edge-accent)]'}>{icon}</span>
      <span className="flex-1 text-left truncate">{label}</span>
      {selected && <Check className="w-3.5 h-3.5 text-white shrink-0" />}
    </button>
  );

  return (
    <div
      ref={popupRef}
      style={{ top: `${top}px`, left: `${left}px`, width: `${widthPx}px` }}
      className="fixed z-[70] rounded-[16px] bg-[var(--edge-surface)] border border-[var(--edge-divider)] shadow-2xl p-2 space-y-0.5"
    >
      {kind === 'LISTS' && (
        <>
          <OptionRow icon={<List className="w-4 h-4" />} label="Disc Bullet (•)" selected={activeList === 'disc'} onClick={() => onSelectList('disc')} />
          <OptionRow icon={<Circle className="w-3.5 h-3.5" />} label="Circle Bullet (◦)" selected={activeList === 'circle'} onClick={() => onSelectList('circle')} />
          <OptionRow icon={<Square className="w-3.5 h-3.5" />} label="Square Bullet (▪)" selected={activeList === 'square'} onClick={() => onSelectList('square')} />
          <OptionRow icon={<ListOrdered className="w-4 h-4" />} label="Numbered (1, 2, 3)" selected={activeList === 'decimal'} onClick={() => onSelectList('decimal')} />
          <OptionRow icon={<ListOrdered className="w-4 h-4" />} label="Alphabetical (a, b, c)" selected={activeList === 'lower-alpha'} onClick={() => onSelectList('lower-alpha')} />
          <OptionRow icon={<ListOrdered className="w-4 h-4" />} label="Roman (i, ii, iii)" selected={activeList === 'lower-roman'} onClick={() => onSelectList('lower-roman')} />
          <OptionRow icon={<CheckSquare className="w-4 h-4" />} label="Checklist" selected={activeList === 'checklist'} onClick={() => onSelectList('checklist')} />
          <OptionRow icon={<ChevronRight className="w-4 h-4" />} label="Nested List" selected={activeList === 'nested'} onClick={() => onSelectList('nested')} />
        </>
      )}

      {kind === 'ALIGNMENT' && (
        <>
          <OptionRow icon={<AlignLeft className="w-4 h-4" />} label="Align Left" selected={activeAlign === 'left'} onClick={() => onSelectAlign('left')} />
          <OptionRow icon={<AlignCenter className="w-4 h-4" />} label="Center" selected={activeAlign === 'center'} onClick={() => onSelectAlign('center')} />
          <OptionRow icon={<AlignRight className="w-4 h-4" />} label="Align Right" selected={activeAlign === 'right'} onClick={() => onSelectAlign('right')} />
          <OptionRow icon={<AlignJustify className="w-4 h-4" />} label="Justify" selected={activeAlign === 'justify'} onClick={() => onSelectAlign('justify')} />
        </>
      )}

      {kind === 'HEADING' && (
        <>
          <OptionRow icon={<Type className="w-4 h-4" />} label="Title" selected={activeHeading === 'TITLE'} onClick={() => onSelectHeading('TITLE')} />
          <OptionRow icon={<Type className="w-4 h-4" />} label="Heading 1" selected={activeHeading === 'H1'} onClick={() => onSelectHeading('H1')} />
          <OptionRow icon={<Type className="w-4 h-4" />} label="Heading 2" selected={activeHeading === 'H2'} onClick={() => onSelectHeading('H2')} />
          <OptionRow icon={<Type className="w-4 h-4" />} label="Heading 3" selected={activeHeading === 'H3'} onClick={() => onSelectHeading('H3')} />
          <OptionRow icon={<Type className="w-4 h-4" />} label="Heading 4" selected={activeHeading === 'H4'} onClick={() => onSelectHeading('H4')} />
          <OptionRow icon={<FileText className="w-4 h-4" />} label="Normal Text" selected={activeHeading === 'P'} onClick={() => onSelectHeading('P')} />
          <OptionRow icon={<Quote className="w-4 h-4" />} label="Quote Block" selected={activeHeading === 'BLOCKQUOTE'} onClick={() => onSelectHeading('BLOCKQUOTE')} />
        </>
      )}

      {kind === 'TEXT_COLOR' && (
        <div className="p-1.5 space-y-2.5">
          <div className="text-[11px] font-medium text-[var(--edge-muted)]">Text Color</div>
          <div className="grid grid-cols-5 gap-2">
            {WEB_TEXT_PALETTE.map((c) => {
              const selected = activeTextColor.toLowerCase() === c.color.toLowerCase();
              return (
                <button
                  key={c.label}
                  type="button"
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => {
                    onSelectTextColor(c.color);
                    onClose();
                  }}
                  style={{ backgroundColor: c.color || 'var(--edge-text)' }}
                  aria-label={`Text ${c.label}`}
                  title={c.label}
                  className={`w-8 h-8 rounded-full border flex items-center justify-center ${
                    selected ? 'border-2 border-[var(--edge-accent)] scale-110' : 'border-[var(--edge-divider)]'
                  }`}
                >
                  {c.color === '' && <Ban className="w-3.5 h-3.5 text-[var(--edge-surface)]" />}
                </button>
              );
            })}
          </div>
          <div className="pt-2 border-t border-[var(--edge-divider)] flex items-center justify-between gap-2">
            <span className="text-xs text-[var(--edge-text)]">Custom Color</span>
            <label className="inline-flex items-center gap-2 px-2.5 py-1 rounded-lg bg-[var(--edge-secondary)] border border-[var(--edge-divider)] cursor-pointer text-xs text-[var(--edge-accent)]">
              <span>Pick</span>
              <input
                type="color"
                value={activeTextColor || '#A5B4FC'}
                onChange={(e) => onSelectTextColor(e.target.value)}
                className="w-5 h-5 rounded cursor-pointer border-0 bg-transparent p-0"
              />
            </label>
          </div>
        </div>
      )}

      {kind === 'HIGHLIGHT' && (
        <div className="p-1.5 space-y-2.5">
          <div className="text-[11px] font-medium text-[var(--edge-muted)]">Highlight Color</div>
          <div className="grid grid-cols-5 gap-2">
            {WEB_VIBRANT_HIGHLIGHTS.map((opt) => {
              const selected =
                opt.bg === 'transparent'
                  ? !activeHighlight || activeHighlight === 'transparent'
                  : activeHighlight.toLowerCase() === opt.bg.toLowerCase();
              return (
                <button
                  key={opt.label}
                  type="button"
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => {
                    onSelectHighlight(opt);
                    onClose();
                  }}
                  style={{
                    backgroundColor: opt.bg === 'transparent' ? 'var(--edge-secondary)' : opt.bg,
                  }}
                  aria-label={`Highlight ${opt.label}`}
                  title={opt.label}
                  className={`w-8 h-8 rounded-full border flex items-center justify-center ${
                    selected ? 'border-2 border-[var(--edge-accent)] scale-110' : 'border-[var(--edge-divider)]'
                  }`}
                >
                  {opt.bg === 'transparent' ? (
                    <Ban className="w-3.5 h-3.5 text-[var(--edge-muted)]" />
                  ) : (
                    selected && <Check className="w-3.5 h-3.5 text-[#101318]" />
                  )}
                </button>
              );
            })}
          </div>
        </div>
      )}

      {kind === 'LINE_SPACING' && (
        <div className="space-y-1">
          <OptionRow
            icon={<SlidersHorizontal className="w-4 h-4" />}
            label="Compact (1.15x)"
            selected={Math.abs(lineSpacing - 1.15) < 0.05}
            onClick={() => onChangeLineSpacing(1.15, true)}
          />
          <OptionRow
            icon={<SlidersHorizontal className="w-4 h-4" />}
            label="Normal (1.50x)"
            selected={Math.abs(lineSpacing - 1.5) < 0.05}
            onClick={() => onChangeLineSpacing(1.5, true)}
          />
          <OptionRow
            icon={<SlidersHorizontal className="w-4 h-4" />}
            label="Relaxed (1.85x)"
            selected={Math.abs(lineSpacing - 1.85) < 0.05}
            onClick={() => onChangeLineSpacing(1.85, true)}
          />
          <div className="px-2 pt-2 border-t border-[var(--edge-divider)] space-y-1">
            <div className="flex justify-between text-[11px] font-mono-tabular text-[var(--edge-muted)]">
              <span>Custom</span>
              <span className="text-[var(--edge-accent)]">{lineSpacing.toFixed(2)}x</span>
            </div>
            <input
              type="range"
              min={1.0}
              max={2.4}
              step={0.05}
              value={lineSpacing}
              onChange={(e) => onChangeLineSpacing(Number(e.target.value), false)}
              className="w-full accent-[var(--edge-accent)]"
            />
          </div>
        </div>
      )}
    </div>
  );
};
