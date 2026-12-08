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
 * 5-Stage Hybrid Animated Splash Screen (Extended Smooth Choreography):
 * Stage 1: Edge Reveal (0.00 -> 0.22)
 * Stage 2: Notebook Awakens (0.18 -> 0.48)
 * Stage 3: Sequential Writing Lines + Pencil Stroke (0.42 -> 0.72)
 * Stage 4: Brand Reveal ("EdgeNote" + "Quick Notes. Always Within Reach.") + Hold (0.60 -> 0.90)
 * Stage 5: Smooth Workspace Progress Indicator + Graceful Settle (0.12 -> 1.00)
 */
export const AnimatedSplashScreen: React.FC<{
  ready: boolean;
  onFinished: () => void;
}> = ({ ready, onFinished }) => {
  const [timeline, setTimeline] = useState(0);
  const [displayProgress, setDisplayProgress] = useState(0.06);
  const [exiting, setExiting] = useState(false);
  const onFinishedRef = React.useRef(onFinished);
  onFinishedRef.current = onFinished;

  const [reduceMotion] = useState(() =>
    typeof window !== 'undefined' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches
  );

  useEffect(() => {
    if (reduceMotion) {
      setTimeline(1);
      setDisplayProgress(1);
      const t = window.setTimeout(() => onFinishedRef.current(), 450);
      return () => window.clearTimeout(t);
    }

    const start = performance.now();
    const duration = 2600;
    let raf = 0;

    const easeInOutCubic = (t: number) =>
      t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;

    const tick = (now: number) => {
      const raw = Math.min(1, (now - start) / duration);
      setTimeline(raw);

      // Continuous smooth progress bar coupled cleanly to initialization readiness
      const targetCap = ready ? 1.0 : 0.88;
      const smoothP = easeInOutCubic(Math.min(1, raw / 0.92)) * targetCap;
      setDisplayProgress((prev) => Math.max(prev, Math.max(0.06, smoothP)));

      if (raw < 1) {
        raf = requestAnimationFrame(tick);
      }
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [reduceMotion, ready]);

  useEffect(() => {
    if (reduceMotion) return;
    if (timeline >= 1 && ready && displayProgress >= 0.99 && !exiting) {
      // Hold gracefully for brand comprehension, then smooth crossfade out
      const holdTimer = window.setTimeout(() => {
        setExiting(true);
      }, 280);
      return () => window.clearTimeout(holdTimer);
    }
  }, [timeline, ready, displayProgress, exiting, reduceMotion]);

  useEffect(() => {
    if (!exiting) return;
    const doneTimer = window.setTimeout(() => onFinishedRef.current(), 320);
    return () => window.clearTimeout(doneTimer);
  }, [exiting]);

  const smoothStep = (edge0: number, edge1: number, x: number) => {
    const t = Math.max(0, Math.min(1, (x - edge0) / (edge1 - edge0)));
    return t * t * (3 - 2 * t);
  };

  const edgeT = smoothStep(0.0, 0.22, timeline);
  const nbT = smoothStep(0.16, 0.45, timeline);
  const line1T = smoothStep(0.32, 0.48, timeline);
  const line2T = smoothStep(0.42, 0.58, timeline);
  const line3T = smoothStep(0.52, 0.70, timeline);
  const pencilT = smoothStep(0.48, 0.74, timeline);
  const brandAlpha = smoothStep(0.58, 0.78, timeline);
  const taglineAlpha = smoothStep(0.68, 0.85, timeline);
  const loaderAlpha = smoothStep(0.18, 0.40, timeline);

  const boxScale = edgeT < 0.48 ? 0.22 + edgeT * 0.45 : 0.436 + (edgeT - 0.48) * 1.0846;

  return (
    <div
      className={`fixed inset-0 z-[100] bg-[#101116] flex flex-col items-center justify-center px-6 select-none transition-opacity duration-300 ${
        exiting ? 'opacity-0 pointer-events-none' : 'opacity-100'
      }`}
    >
      <div className="flex flex-col items-center">
        {/* Stages 1–3 Visual */}
        <div
          style={{
            transform: `translateX(${(1 - edgeT) * 42}px) scale(${boxScale})`,
            opacity: Math.max(0.18, edgeT),
          }}
          className="w-28 h-28"
        >
          <svg viewBox="0 0 108 108" fill="none" xmlns="http://www.w3.org/2000/svg" className="w-full h-full">
            <rect x="0" y="0" width="108" height="108" rx={26 * Math.max(0.15, edgeT)} fill="#A5B4FC" />
            <g opacity={nbT}>
              <path
                d="M72 60V79C72 83.4 68.4 87 64 87H34C29.6 87 26 83.4 26 79V29C26 24.6 29.6 21 34 21H64C68.4 21 72 24.6 72 29V34"
                stroke="#171B36"
                strokeWidth="7.5"
                strokeLinecap="round"
                strokeLinejoin="round"
              />
              <line x1="37" y1="23" x2="37" y2={23 + 62 * nbT} stroke="#171B36" strokeWidth="6" strokeLinecap="round" />
              {line1T > 0 && (
                <line
                  x1="45"
                  y1="39"
                  x2={45 + 19 * line1T}
                  y2="39"
                  stroke="#171B36"
                  strokeWidth="5.8"
                  strokeLinecap="round"
                />
              )}
              {line2T > 0 && (
                <line
                  x1="45"
                  y1="53"
                  x2={45 + 13 * line2T}
                  y2="53"
                  stroke="#171B36"
                  strokeWidth="5.8"
                  strokeLinecap="round"
                />
              )}
            </g>
            {line3T > 0 && (
              <line
                x1="45"
                y1="67"
                x2={45 + 9 * line3T}
                y2="67"
                stroke="#171B36"
                strokeWidth="5.8"
                strokeLinecap="round"
              />
            )}
            <g
              opacity={pencilT}
              transform={`translate(${(1 - pencilT) * -12}, ${(1 - pencilT) * 8}) rotate(-45 73 51)`}
            >
              <rect x="61.5" y="23.5" width="23" height="56" rx="8" fill="#A5B4FC" />
              <rect x="66" y="28" width="14" height="36" rx="4" fill="#171B36" />
              <path d="M66 63H80L73 76Z" fill="#171B36" />
            </g>
          </svg>
        </div>

        {/* Stage 4: Brand Reveal */}
        <div className="mt-6 text-center">
          <div
            style={{
              opacity: brandAlpha,
              transform: `translateY(${(1 - brandAlpha) * 8}px)`,
            }}
            className="text-[32px] font-bold tracking-tight text-white"
          >
            EdgeNote
          </div>
          <div
            style={{
              opacity: taglineAlpha,
              transform: `translateY(${(1 - taglineAlpha) * 6}px)`,
            }}
            className="text-sm text-[#8993A3] mt-1.5"
          >
            Quick Notes. Always Within Reach.
          </div>
        </div>

        {/* Stage 5: Continuous Smooth Progress Indicator */}
        <div
          style={{ opacity: loaderAlpha }}
          className="mt-9 w-56 flex flex-col items-center gap-2.5"
        >
          <div className="w-full h-[3.5px] rounded-full bg-[#232B38] overflow-hidden">
            <div
              style={{ width: `${Math.round(displayProgress * 100)}%` }}
              className="h-full bg-[#A5B4FC] rounded-full"
            />
          </div>
          <div className="flex items-center justify-between w-full text-[11px] font-mono-tabular text-[#8993A3]">
            <span>Preparing your workspace...</span>
            <span>{Math.round(displayProgress * 100)}%</span>
          </div>
        </div>
      </div>
    </div>
  );
};
