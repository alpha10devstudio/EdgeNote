import React, { useEffect, useState } from 'react';

/**
 * EdgeNote Final Brand Symbol:
 * Lavender (#A5B4FC) rounded square with Deep Indigo (#171B36) Notebook + Pencil.
 */
export const EdgeNoteLogoSymbol: React.FC<{ className?: string }> = ({
  className = 'w-10 h-10',
}) => (
  <svg
    viewBox="0 0 108 108"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    className={className}
    aria-label="EdgeNote Logo"
  >
    <rect x="0" y="0" width="108" height="108" rx="26" fill="#A5B4FC" />
    {/* Notebook outline */}
    <path
      d="M72 60V79C72 83.4 68.4 87 64 87H34C29.6 87 26 83.4 26 79V29C26 24.6 29.6 21 34 21H64C68.4 21 72 24.6 72 29V34"
      stroke="#171B36"
      strokeWidth="7.5"
      strokeLinecap="round"
      strokeLinejoin="round"
    />
    {/* Spine */}
    <line
      x1="37"
      y1="23"
      x2="37"
      y2="85"
      stroke="#171B36"
      strokeWidth="6"
      strokeLinecap="round"
    />
    {/* Ruled lines */}
    <line x1="45" y1="39" x2="64" y2="39" stroke="#171B36" strokeWidth="5.8" strokeLinecap="round" />
    <line x1="45" y1="53" x2="58" y2="53" stroke="#171B36" strokeWidth="5.8" strokeLinecap="round" />
    <line x1="45" y1="67" x2="54" y2="67" stroke="#171B36" strokeWidth="5.8" strokeLinecap="round" />
    {/* Angled Pencil with flat knockout halo */}
    <g transform="rotate(-45 73 51)">
      <rect x="61.5" y="23.5" width="23" height="56" rx="8" fill="#A5B4FC" />
      <rect x="66" y="28" width="14" height="36" rx="4" fill="#171B36" />
      <path d="M66 63H80L73 76Z" fill="#171B36" />
    </g>
  </svg>
);

/**
 * Custom Open Trash Bin Icon:
 * Minimal rounded outline bin with tilted open lid and paper sheets peeking inside,
 * visually distinct from Permanent Delete.
 */
export const OpenTrashBinIcon: React.FC<{ className?: string }> = ({
  className = 'w-5 h-5',
}) => (
  <svg
    viewBox="0 0 24 24"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    className={className}
    aria-hidden="true"
  >
    {/* Tilted open lid */}
    <g transform="rotate(-22 6 6.5)">
      <line
        x1="4.2"
        y1="6.5"
        x2="19.2"
        y2="6.5"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinecap="round"
      />
      <path
        d="M9.4 6.5L10.1 4.1H13.5L14.2 6.5"
        stroke="currentColor"
        strokeWidth="1.7"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </g>
    {/* Paper shapes peeking out of bin */}
    <path
      d="M8.2 10L9 6.8L12.3 7.6L11.7 10"
      stroke="currentColor"
      strokeWidth="1.45"
      strokeLinecap="round"
      strokeLinejoin="round"
      opacity="0.85"
    />
    <path
      d="M12.5 10L13.7 6.7L16.8 8L15.9 10"
      stroke="currentColor"
      strokeWidth="1.45"
      strokeLinecap="round"
      strokeLinejoin="round"
      opacity="0.85"
    />
    {/* Open bin body */}
    <path
      d="M5.8 10H18.2L16.8 19.8C16.6 20.8 15.8 21.4 14.8 21.4H9.2C8.2 21.4 7.4 20.8 7.2 19.8L5.8 10Z"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
    />
    {/* Vertical ribs */}
    <line x1="10.4" y1="13" x2="10.6" y2="18.5" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" opacity="0.75" />
    <line x1="13.6" y1="13" x2="13.4" y2="18.5" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" opacity="0.75" />
  </svg>
);

/**
 * 5-Stage Hybrid Animated Splash Screen:
 * Stage 1: Edge Reveal
 * Stage 2: Notebook Awakens
 * Stage 3: Write & Reveal
 * Stage 4: Brand Reveal ("EdgeNote" + "Quick Notes. Always Within Reach.")
 * Stage 5: Workspace Loading Indicator ("Preparing your workspace...")
 */
export const AnimatedSplashScreen: React.FC<{
  ready: boolean;
  onFinished: () => void;
}> = ({ ready, onFinished }) => {
  const [progress, setProgress] = useState(0);
  const onFinishedRef = React.useRef(onFinished);
  onFinishedRef.current = onFinished;

  const [reduceMotion] = useState(() =>
    typeof window !== 'undefined' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches
  );

  useEffect(() => {
    if (reduceMotion) {
      setProgress(1);
      const t = window.setTimeout(() => onFinishedRef.current(), 320);
      return () => window.clearTimeout(t);
    }

    const start = performance.now();
    const duration = 1350;
    let raf = 0;

    const tick = (now: number) => {
      const raw = Math.min(1, (now - start) / duration);
      // FastOutSlowIn cubic-like easing
      const eased = 1 - Math.pow(1 - raw, 3);
      setProgress(eased);
      if (raw < 1) {
        raf = requestAnimationFrame(tick);
      }
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [reduceMotion]);

  useEffect(() => {
    if (progress >= 1 && ready) {
      const doneTimer = window.setTimeout(() => onFinishedRef.current(), 180);
      return () => window.clearTimeout(doneTimer);
    }
  }, [progress, ready]);

  const edgeT = Math.min(1, progress / 0.25);
  const nbT = Math.max(0, Math.min(1, (progress - 0.18) / 0.3));
  const writeT = Math.max(0, Math.min(1, (progress - 0.42) / 0.32));
  const brandAlpha = Math.max(0, Math.min(1, (progress - 0.62) / 0.25));
  const loaderAlpha = Math.max(0, Math.min(1, (progress - 0.74) / 0.26));

  const boxScale = edgeT < 0.5 ? 0.18 + edgeT * 0.4 : 0.38 + (edgeT - 0.5) * 1.24;

  return (
    <div className="fixed inset-0 z-[100] bg-[#101116] flex flex-col items-center justify-center px-6 select-none">
      <div className="flex flex-col items-center">
        {/* Stages 1–3 Visual */}
        <div
          style={{
            transform: `translateX(${(1 - edgeT) * 44}px) scale(${boxScale})`,
            opacity: Math.max(0.2, edgeT),
          }}
          className="w-28 h-28"
        >
          <svg viewBox="0 0 108 108" fill="none" xmlns="http://www.w3.org/2000/svg" className="w-full h-full">
            <rect x="0" y="0" width="108" height="108" rx={26 * edgeT} fill="#A5B4FC" />
            <g opacity={nbT}>
              <path
                d="M72 60V79C72 83.4 68.4 87 64 87H34C29.6 87 26 83.4 26 79V29C26 24.6 29.6 21 34 21H64C68.4 21 72 24.6 72 29V34"
                stroke="#171B36"
                strokeWidth="7.5"
                strokeLinecap="round"
                strokeLinejoin="round"
              />
              <line x1="37" y1="23" x2="37" y2={23 + 62 * nbT} stroke="#171B36" strokeWidth="6" strokeLinecap="round" />
              <line
                x1="45"
                y1="39"
                x2={45 + 19 * Math.min(1, nbT * 1.4)}
                y2="39"
                stroke="#171B36"
                strokeWidth="5.8"
                strokeLinecap="round"
              />
              <line
                x1="45"
                y1="53"
                x2={45 + 13 * Math.max(0, Math.min(1, (nbT - 0.25) * 1.5))}
                y2="53"
                stroke="#171B36"
                strokeWidth="5.8"
                strokeLinecap="round"
              />
            </g>
            <g opacity={writeT}>
              <line
                x1="45"
                y1="67"
                x2={45 + 9 * writeT}
                y2="67"
                stroke="#171B36"
                strokeWidth="5.8"
                strokeLinecap="round"
              />
              <g transform={`translate(${(1 - writeT) * -10}, ${(1 - writeT) * 6}) rotate(-45 73 51)`}>
                <rect x="61.5" y="23.5" width="23" height="56" rx="8" fill="#A5B4FC" />
                <rect x="66" y="28" width="14" height="36" rx="4" fill="#171B36" />
                <path d="M66 63H80L73 76Z" fill="#171B36" />
              </g>
            </g>
          </svg>
        </div>

        {/* Stage 4: Brand Reveal */}
        <div
          style={{
            opacity: brandAlpha,
            transform: `translateY(${(1 - brandAlpha) * 8}px)`,
          }}
          className="mt-6 text-center"
        >
          <div className="text-[30px] font-bold tracking-tight text-white">EdgeNote</div>
          <div className="text-sm text-[#8993A3] mt-1">
            Quick Notes. Always Within Reach.
          </div>
        </div>

        {/* Stage 5: Progress Indicator */}
        <div
          style={{ opacity: loaderAlpha }}
          className="mt-9 w-52 flex flex-col items-center gap-2.5"
        >
          <div className="w-full h-[3px] rounded-full bg-[#232B38] overflow-hidden">
            <div
              style={{ width: `${Math.round(Math.max(12, progress * 100))}%` }}
              className="h-full bg-[#A5B4FC] transition-[width] duration-75 rounded-full"
            />
          </div>
          <span className="text-xs text-[#8993A3]">Preparing your workspace...</span>
        </div>
      </div>
    </div>
  );
};
