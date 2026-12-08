import React, { useEffect, useRef, useState } from 'react';
import { ArrowLeft, X } from 'lucide-react';
import type { EdgeStyle, VoiceOverlayBanner, ZoyaAvatar, ZoyaTheme } from '../data/zoyaTypes';

export const ZoyaAvatarImage: React.FC<{
  avatar: ZoyaAvatar;
  className?: string;
}> = ({ avatar, className = '' }) => {
  const [failed, setFailed] = useState(false);

  if (failed) {
    return (
      <div
        className={`flex items-center justify-center bg-gradient-to-br from-[#FF6A1A] to-[#FF3D54] text-white font-bold select-none ${className}`}
      >
        {avatar.name.slice(0, 2).toUpperCase()}
      </div>
    );
  }

  return (
    <img
      src={avatar.imageSrc}
      alt={avatar.name}
      referrerPolicy="no-referrer"
      onError={() => setFailed(true)}
      className={`object-cover ${className}`}
    />
  );
};

export const ZoyaAvatarOrb: React.FC<{
  avatar: ZoyaAvatar;
  theme: ZoyaTheme;
  isActive: boolean;
  orb3DEnabled: boolean;
  showSideEqualizer?: boolean;
  sizePx?: number;
  onClick?: () => void;
}> = ({
  avatar,
  theme,
  isActive,
  orb3DEnabled,
  showSideEqualizer = true,
  sizePx = 168,
  onClick,
}) => {
  const leftHeights = [26, 48, 72, 92, 64, 38];
  const rightHeights = [38, 64, 92, 72, 48, 26];

  return (
    <div className="flex items-center justify-center gap-3 sm:gap-5 select-none">
      {showSideEqualizer && (
        <div className="flex items-center gap-1.5 h-32" aria-hidden="true">
          {leftHeights.map((h, i) => (
            <div
              key={i}
              className="w-1 rounded-full origin-center transition-transform"
              style={{
                height: `${h}%`,
                background: `linear-gradient(180deg, ${theme.accentSecondary}, ${theme.accent}, ${theme.accentSecondary})`,
                animation: `eqBar ${isActive ? 0.55 + i * 0.08 : 1.5 + i * 0.12}s ease-in-out infinite`,
                opacity: isActive ? 0.95 : 0.68,
              }}
            />
          ))}
        </div>
      )}

      <button
        type="button"
        onClick={onClick}
        className="relative flex items-center justify-center rounded-full focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white/60 transition-transform duration-200 active:scale-95 cursor-pointer"
        style={{ width: sizePx + 34, height: sizePx + 34 }}
        aria-label={`Interact with ${avatar.name}`}
      >
        {/* Radial glow aura */}
        <div
          className="absolute inset-0 rounded-full pointer-events-none"
          style={{
            background: `radial-gradient(circle, ${theme.accent}${isActive ? '66' : '38'} 0%, ${theme.accentSecondary}18 55%, transparent 72%)`,
            animation: 'orbPulse 2.6s ease-in-out infinite',
          }}
        />
        {/* Animated gradient halo ring */}
        <div
          className="absolute inset-2 rounded-full pointer-events-none"
          style={{
            border: `2px solid ${theme.accent}`,
            boxShadow: `0 0 28px ${theme.glow}55, inset 0 0 18px ${theme.accent}33`,
          }}
        />
        <div
          className="relative rounded-full overflow-hidden border-2 border-white/25 transition-transform duration-500"
          style={{
            width: sizePx,
            height: sizePx,
            transform: orb3DEnabled && isActive ? 'scale(1.03)' : 'scale(1)',
          }}
        >
          <ZoyaAvatarImage avatar={avatar} className="w-full h-full" />
        </div>
      </button>

      {showSideEqualizer && (
        <div className="flex items-center gap-1.5 h-32" aria-hidden="true">
          {rightHeights.map((h, i) => (
            <div
              key={i}
              className="w-1 rounded-full origin-center transition-transform"
              style={{
                height: `${h}%`,
                background: `linear-gradient(180deg, ${theme.accentSecondary}, ${theme.accent}, ${theme.accentSecondary})`,
                animation: `eqBar ${isActive ? 0.6 + i * 0.09 : 1.6 + i * 0.11}s ease-in-out infinite`,
                opacity: isActive ? 0.95 : 0.68,
              }}
            />
          ))}
        </div>
      )}
    </div>
  );
};

export const ZoyaWaveformStrip: React.FC<{
  color: string;
  isAnimating: boolean;
  className?: string;
}> = ({ color, isAnimating, className = '' }) => {
  const bars = 28;
  return (
    <div className={`flex items-center justify-center gap-1 h-8 ${className}`} aria-hidden="true">
      {Array.from({ length: bars }).map((_, idx) => {
        const dist = Math.abs(idx - bars / 2) / (bars / 2);
        const heightPct = Math.max(20, Math.round((1 - dist * 0.72) * 100));
        return (
          <div
            key={idx}
            className="w-1 rounded-full origin-center"
            style={{
              height: `${heightPct}%`,
              backgroundColor: color,
              animation: `eqBar ${isAnimating ? 0.45 + (idx % 5) * 0.1 : 1.7 + (idx % 4) * 0.2}s ease-in-out infinite`,
              opacity: isAnimating ? 0.95 : 0.6,
            }}
          />
        );
      })}
    </div>
  );
};

export const EdgeLightingOverlay: React.FC<{
  enabled: boolean;
  style: EdgeStyle;
  colorHex: string;
  speed: number;
  thickness: number;
  contained?: boolean;
}> = ({ enabled, style, colorHex, speed, thickness, contained = false }) => {
  if (!enabled) return null;

  const borderPx = Math.round(2 + thickness * 6);
  const durationSec = Math.max(1.2, (1.4 - speed) * 4.5).toFixed(1);

  const gradient =
    style === 'Rainbow'
      ? 'linear-gradient(135deg, #FF2A6D, #FF8A00, #FACC15, #22C55E, #00E5FF, #A855F7, #FF2A6D)'
      : style === 'Aurora'
      ? 'linear-gradient(135deg, #22C55E, #00E5FF, #A855F7, #22C55E)'
      : style === 'Ember'
      ? 'linear-gradient(135deg, #FF3D54, #FF6A1A, #FBBF24, #FF3D54)'
      : style === 'Pulse'
      ? `linear-gradient(135deg, ${colorHex}, ${colorHex}88, ${colorHex})`
      : `linear-gradient(135deg, #FF2A6D, ${colorHex}, #00E5FF, #FF2A6D)`;

  return (
    <div
      className={`${contained ? 'absolute inset-0 rounded-[26px]' : 'fixed inset-0'} pointer-events-none z-40`}
      style={{
        padding: `${borderPx}px`,
        background: gradient,
        WebkitMask: 'linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0)',
        WebkitMaskComposite: 'xor',
        maskComposite: 'exclude',
        animation: `edgeRotate ${durationSec}s linear infinite`,
        boxShadow: `inset 0 0 ${14 + thickness * 18}px ${colorHex}88`,
      }}
    />
  );
};

export const ZoyaSubScreenTopBar: React.FC<{
  title: string;
  subtitle?: string;
  onBack: () => void;
  trailing?: React.ReactNode;
}> = ({ title, subtitle = 'v4.7 • by Suraj Boss', onBack, trailing }) => {
  return (
    <header className="zoya-topbar flex items-center gap-3 px-4 py-3 border-b border-white/10 shrink-0">
      <button
        type="button"
        onClick={onBack}
        aria-label="Go back"
        className="zoya-topbar-back min-h-[44px] min-w-[44px] flex items-center justify-center rounded-xl bg-white/5 hover:bg-white/10 text-white transition-colors cursor-pointer"
      >
        <ArrowLeft className="w-5 h-5" />
      </button>
      <div className="min-w-0 flex-1">
        <h1 className="text-lg font-bold text-white truncate">{title}</h1>
        <p className="text-xs text-white/55 truncate">{subtitle}</p>
      </div>
      {trailing && <div className="shrink-0">{trailing}</div>}
    </header>
  );
};

export const ZoyaVoiceBanner: React.FC<{
  banner: VoiceOverlayBanner | null;
  avatar: ZoyaAvatar;
  theme: ZoyaTheme;
  isSpeaking?: boolean;
  onDismiss: () => void;
}> = ({ banner, avatar, theme, isSpeaking = true, onDismiss }) => {
  const [renderedBanner, setRenderedBanner] = useState<VoiceOverlayBanner | null>(banner);
  const [visible, setVisible] = useState(Boolean(banner));

  useEffect(() => {
    if (banner) {
      setRenderedBanner(banner);
      const raf = window.requestAnimationFrame(() => setVisible(true));
      return () => window.cancelAnimationFrame(raf);
    }
    setVisible(false);
    const hideTimer = window.setTimeout(() => {
      setRenderedBanner(null);
    }, 300);
    return () => window.clearTimeout(hideTimer);
  }, [banner]);

  if (!renderedBanner) return null;

  return (
    <div
      onClick={onDismiss}
      role="button"
      tabIndex={0}
      aria-label="Zoya reply bar — tap to hide"
      onKeyDown={(e) => {
        if (e.key === 'Enter' || e.key === ' ' || e.key === 'Escape') {
          e.preventDefault();
          onDismiss();
        }
      }}
      className={`fixed bottom-4 left-1/2 -translate-x-1/2 z-50 w-[min(92vw,440px)] rounded-2xl p-3.5 shadow-2xl border backdrop-blur-md cursor-pointer transition-all duration-300 ease-out ${
        visible ? 'translate-y-0 opacity-100' : 'translate-y-[120%] opacity-0 pointer-events-none'
      }`}
      style={{
        backgroundColor: 'rgba(22, 11, 9, 0.96)',
        borderColor: `${theme.accent}99`,
      }}
    >
      <div className="flex items-center gap-3">
        <div className="w-10 h-10 rounded-full overflow-hidden border-2 shrink-0" style={{ borderColor: theme.accent }}>
          <ZoyaAvatarImage avatar={avatar} className="w-full h-full" />
        </div>
        <span className="font-bold text-sm text-white shrink-0">Zoya</span>
        <ZoyaWaveformStrip color={theme.accent} isAnimating={isSpeaking} className="flex-1" />
        <button
          type="button"
          onClick={(e) => {
            e.stopPropagation();
            onDismiss();
          }}
          aria-label="Close voice overlay"
          className="min-h-[36px] min-w-[36px] flex items-center justify-center rounded-lg text-white/60 hover:text-white cursor-pointer"
        >
          <X className="w-4 h-4" />
        </button>
      </div>
      <p className="text-xs text-white/60 mt-2 truncate">&ldquo;{renderedBanner.userCommand}&rdquo;</p>
      <p className="text-sm font-semibold text-white mt-0.5">{renderedBanner.zoyaReply}</p>
    </div>
  );
};

const ORB_POS_STORAGE_KEY = 'zoya_floating_orb_pos_v1';

export const FloatingOrbBubble: React.FC<{
  avatar: ZoyaAvatar;
  theme: ZoyaTheme;
  assistantName?: string;
  alwaysListening?: boolean;
  isSpeaking?: boolean;
  isListening?: boolean;
  orb3DEnabled?: boolean;
  conversationSeconds?: number;
  onClick: () => void;
  onOpenChat?: () => void;
  onToggleMic?: () => void;
  onCloseOrb?: () => void;
}> = ({
  avatar,
  theme,
  assistantName = 'Zoya',
  alwaysListening = true,
  isSpeaking = false,
  isListening = false,
  orb3DEnabled = true,
  conversationSeconds = 0,
  onClick,
  onOpenChat,
  onToggleMic,
  onCloseOrb,
}) => {
  const btnRef = useRef<HTMLDivElement | null>(null);
  const [pos, setPos] = useState<{ x: number; y: number } | null>(null);
  const [isDragging, setIsDragging] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const suppressClickRef = useRef(false);
  const longPressTimerRef = useRef<number | null>(null);
  const longPressFiredRef = useRef(false);
  const dragRef = useRef<{
    active: boolean;
    moved: boolean;
    pointerId: number;
    startX: number;
    startY: number;
    origX: number;
    origY: number;
    elW: number;
    elH: number;
  }>({
    active: false,
    moved: false,
    pointerId: -1,
    startX: 0,
    startY: 0,
    origX: 0,
    origY: 0,
    elW: 76,
    elH: 76,
  });

  const clampPosition = (x: number, y: number, elW: number, elH: number) => {
    const pad = 8;
    const maxX = Math.max(pad, window.innerWidth - elW - pad);
    const maxY = Math.max(pad, window.innerHeight - elH - pad);
    return {
      x: Math.min(Math.max(pad, x), maxX),
      y: Math.min(Math.max(pad, y), maxY),
    };
  };

  useEffect(() => {
    const initPosition = () => {
      const rect = btnRef.current?.getBoundingClientRect();
      const elW = rect?.width || 76;
      const elH = rect?.height || 76;
      let initial: { x: number; y: number } | null = null;
      try {
        const saved = localStorage.getItem(ORB_POS_STORAGE_KEY);
        if (saved) {
          const parsed = JSON.parse(saved) as { x?: number; y?: number };
          if (typeof parsed.x === 'number' && typeof parsed.y === 'number') {
            initial = clampPosition(parsed.x, parsed.y, elW, elH);
          }
        }
      } catch {
        // ignore storage errors
      }
      if (!initial) {
        initial = clampPosition(window.innerWidth - elW - 10, window.innerHeight * 0.64, elW, elH);
      }
      setPos(initial);
    };

    initPosition();

    const handleResize = () => {
      const rect = btnRef.current?.getBoundingClientRect();
      const elW = rect?.width || 76;
      const elH = rect?.height || 76;
      setPos((prev) =>
        prev
          ? clampPosition(prev.x, prev.y, elW, elH)
          : clampPosition(window.innerWidth - elW - 10, window.innerHeight * 0.64, elW, elH)
      );
    };

    window.addEventListener('resize', handleResize);
    return () => {
      window.removeEventListener('resize', handleResize);
      if (longPressTimerRef.current !== null) {
        window.clearTimeout(longPressTimerRef.current);
      }
    };
  }, []);

  const clearLongPress = () => {
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
  };

  const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    const rect = e.currentTarget.getBoundingClientRect();
    const curX = pos?.x ?? rect.left;
    const curY = pos?.y ?? rect.top;

    dragRef.current = {
      active: true,
      moved: false,
      pointerId: e.pointerId,
      startX: e.clientX,
      startY: e.clientY,
      origX: curX,
      origY: curY,
      elW: rect.width || 76,
      elH: rect.height || 76,
    };
    suppressClickRef.current = false;
    longPressFiredRef.current = false;
    setIsDragging(true);

    clearLongPress();
    longPressTimerRef.current = window.setTimeout(() => {
      longPressTimerRef.current = null;
      if (!dragRef.current.moved) {
        longPressFiredRef.current = true;
        suppressClickRef.current = true;
        setMenuOpen(true);
      }
    }, 520);

    try {
      e.currentTarget.setPointerCapture(e.pointerId);
    } catch {
      // ignore
    }
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const d = dragRef.current;
    if (!d.active || e.pointerId !== d.pointerId) return;

    const dx = e.clientX - d.startX;
    const dy = e.clientY - d.startY;
    if (!d.moved && Math.hypot(dx, dy) > 6) {
      d.moved = true;
      clearLongPress();
      setMenuOpen(false);
    }
    if (!d.moved) return;

    const clamped = clampPosition(d.origX + dx, d.origY + dy, d.elW, d.elH);
    setPos(clamped);
  };

  const finishDrag = (e: React.PointerEvent<HTMLDivElement>) => {
    clearLongPress();
    const d = dragRef.current;
    if (!d.active || e.pointerId !== d.pointerId) return;

    d.active = false;
    setIsDragging(false);
    try {
      if (e.currentTarget.hasPointerCapture(e.pointerId)) {
        e.currentTarget.releasePointerCapture(e.pointerId);
      }
    } catch {
      // ignore
    }

    if (d.moved) {
      suppressClickRef.current = true;
      const dx = e.clientX - d.startX;
      const dy = e.clientY - d.startY;
      const clamped = clampPosition(d.origX + dx, d.origY + dy, d.elW, d.elH);
      // Stick to nearest horizontal screen edge
      const pad = 8;
      const maxX = Math.max(pad, window.innerWidth - d.elW - pad);
      const snappedX = clamped.x + d.elW / 2 < window.innerWidth / 2 ? pad : maxX;
      const finalPos = { x: snappedX, y: clamped.y };
      setPos(finalPos);
      try {
        localStorage.setItem(ORB_POS_STORAGE_KEY, JSON.stringify(finalPos));
      } catch {
        // ignore
      }
      window.setTimeout(() => {
        suppressClickRef.current = false;
      }, 120);
    }
  };

  const micOn = alwaysListening || conversationSeconds > 0 || isListening;
  const isSleeping = !isSpeaking && !micOn;
  const isOnLeft = pos ? pos.x < window.innerWidth / 2 : false;

  return (
    <div
      ref={btnRef}
      onPointerDown={handlePointerDown}
      onPointerMove={handlePointerMove}
      onPointerUp={finishDrag}
      onPointerCancel={finishDrag}
      onContextMenu={(e) => {
        e.preventDefault();
        setMenuOpen((prev) => !prev);
      }}
      onClick={(e) => {
        if (suppressClickRef.current || longPressFiredRef.current) {
          e.preventDefault();
          suppressClickRef.current = false;
          longPressFiredRef.current = false;
          return;
        }
        if (menuOpen) {
          setMenuOpen(false);
          return;
        }
        onClick();
      }}
      role="button"
      tabIndex={0}
      aria-label={`Floating ${assistantName} Orb — tap to speak or long press for options`}
      className={`fixed z-50 w-[84px] h-[84px] flex items-center justify-center touch-none select-none ${
        isDragging ? 'cursor-grabbing' : 'transition-[left,top,transform,opacity] duration-250 cursor-grab'
      } ${pos ? '' : 'bottom-24 right-3'}`}
      style={{
        ...(pos ? { left: `${pos.x}px`, top: `${pos.y}px` } : {}),
        transform: isDragging
          ? 'scale(1.06)'
          : isSpeaking
            ? 'scale(1.04)'
            : isSleeping
              ? 'scale(0.78)'
              : 'scale(1)',
        opacity: isSleeping ? 0.48 : 1,
      }}
    >
      {/* Orange-Pink moving wave rings when Zoya speaks */}
      {isSpeaking && (
        <>
          <span
            className="absolute inset-1 rounded-full pointer-events-none"
            style={{
              border: '3px solid transparent',
              background:
                'conic-gradient(from 0deg, #FF6A1A, #FF4DA6, #FF8A00, #FF2A85, #FF6A1A) border-box',
              WebkitMask: 'linear-gradient(#fff 0 0) padding-box, linear-gradient(#fff 0 0)',
              WebkitMaskComposite: 'xor',
              maskComposite: 'exclude',
              animation: 'orbWaveSpin 1.1s linear infinite, orbOrangePinkWave 0.9s ease-out infinite',
            }}
          />
          <span
            className="absolute inset-0 rounded-full pointer-events-none"
            style={{
              background:
                'radial-gradient(circle, rgba(255,106,26,0.5) 0%, rgba(255,77,166,0.34) 52%, transparent 74%)',
              animation: 'orbOrangePinkWave 1.15s ease-out infinite',
            }}
          />
        </>
      )}

      {/* Pink outer breathing pulse when listening */}
      {!isSpeaking && micOn && (
        <span
          className="absolute inset-1 rounded-full pointer-events-none"
          style={{
            background: 'radial-gradient(circle, rgba(255,77,166,0.56) 0%, rgba(236,72,153,0.22) 55%, transparent 74%)',
            animation: 'orbPulse 1.85s ease-in-out infinite',
          }}
        />
      )}

      {/* 65px x 65px round Zoya avatar orb */}
      <div
        className="relative w-[65px] h-[65px] rounded-full overflow-hidden border-[3px] shrink-0 pointer-events-none transition-all duration-300"
        style={{
          backgroundColor: theme.surface,
          borderColor: isSpeaking ? '#FF6A1A' : micOn ? '#FF4DA6' : '#6B7280',
          boxShadow: isSpeaking
            ? '0 0 22px rgba(255, 106, 26, 0.78), 0 0 34px rgba(255, 77, 166, 0.55)'
            : micOn
              ? '0 0 18px rgba(255, 77, 166, 0.72), 0 8px 20px rgba(0, 0, 0, 0.55)'
              : '0 4px 10px rgba(0, 0, 0, 0.4)',
          transform: !isSleeping && orb3DEnabled ? 'perspective(260px) rotateY(4deg) scale(1.02)' : 'scale(1)',
        }}
      >
        <ZoyaAvatarImage avatar={avatar} className="w-full h-full pointer-events-none" />
      </div>

      {/* Live status dot (orange when speaking, green when listening, grey when sleeping) */}
      <span
        className="absolute top-2 right-2 w-3.5 h-3.5 rounded-full border-2 border-white pointer-events-none shadow"
        style={{ backgroundColor: isSpeaking ? '#FF6A1A' : micOn ? '#10B981' : '#6B7280' }}
      />

      {/* Long-press / context menu */}
      {menuOpen && (
        <div
          onPointerDown={(e) => e.stopPropagation()}
          onClick={(e) => e.stopPropagation()}
          className={`absolute top-0 ${isOnLeft ? 'left-[86px]' : 'right-[86px]'} w-40 rounded-2xl border p-1.5 shadow-2xl backdrop-blur-md z-50`}
          style={{
            backgroundColor: 'rgba(22, 10, 15, 0.96)',
            borderColor: 'rgba(255, 77, 166, 0.6)',
          }}
        >
          {onOpenChat && (
            <>
              <button
                type="button"
                onClick={() => {
                  setMenuOpen(false);
                  onOpenChat();
                }}
                className="w-full text-left px-3 py-2 rounded-xl text-xs font-semibold text-white hover:bg-white/10 cursor-pointer"
              >
                💬 Open Zoya
              </button>
              <div className="my-1 h-px bg-white/10" />
            </>
          )}
          <button
            type="button"
            onClick={() => {
              setMenuOpen(false);
              onToggleMic?.();
            }}
            className="w-full text-left px-3 py-2 rounded-xl text-xs font-semibold text-white hover:bg-white/10 cursor-pointer"
          >
            {micOn ? '🎙️ Mic OFF' : '🎙️ Mic ON'}
          </button>
          <div className="my-1 h-px bg-white/10" />
          <button
            type="button"
            onClick={() => {
              setMenuOpen(false);
              onCloseOrb?.();
            }}
            className="w-full text-left px-3 py-2 rounded-xl text-xs font-semibold text-rose-400 hover:bg-white/10 cursor-pointer"
          >
            ✖ Close Orb
          </button>
        </div>
      )}
    </div>
  );
};
