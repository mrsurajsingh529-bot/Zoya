import React, { useEffect, useRef, useState } from 'react';
import { ArrowLeft, Mic, Send, X } from 'lucide-react';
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
        className="relative flex items-center justify-center rounded-[36px] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white/60 transition-transform duration-200 active:scale-95 cursor-pointer"
        style={{ width: sizePx + 22, height: sizePx + 22 }}
        aria-label={`Interact with ${avatar.name}`}
      >
        <div
          className="absolute inset-0 rounded-[34px] pointer-events-none"
          style={{
            background: `linear-gradient(135deg, ${theme.accent}${isActive ? '55' : '30'}, ${theme.accentSecondary}24)`,
            boxShadow: `0 0 24px ${theme.glow}45`,
          }}
        />
        <div
          className="relative rounded-[30px] overflow-hidden border-[2.5px] transition-transform duration-300"
          style={{
            width: sizePx,
            height: sizePx,
            borderColor: theme.accent,
            backgroundColor: theme.surface,
            transform: isActive ? 'scale(1.03)' : 'scale(1)',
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
  lastReply?: string;
  onClick: () => void;
  onSendMessage?: (msg: string) => void;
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
  conversationSeconds = 0,
  lastReply = '',
  onClick,
  onSendMessage,
  onOpenChat,
  onToggleMic,
  onCloseOrb,
}) => {
  const btnRef = useRef<HTMLDivElement | null>(null);
  const [pos, setPos] = useState<{ x: number; y: number } | null>(null);
  const [isDragging, setIsDragging] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const [isExpanded, setIsExpanded] = useState(false);
  const [inlineText, setInlineText] = useState('');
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
    elW: 54,
    elH: 54,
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
      const elW = rect?.width || 54;
      const elH = rect?.height || 54;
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
        initial = clampPosition(window.innerWidth - elW - 10, window.innerHeight * 0.58, elW, elH);
      }
      setPos(initial);
    };

    initPosition();

    const handleResize = () => {
      const rect = btnRef.current?.getBoundingClientRect();
      const elW = rect?.width || 54;
      const elH = rect?.height || 54;
      setPos((prev) =>
        prev
          ? clampPosition(prev.x, prev.y, elW, elH)
          : clampPosition(window.innerWidth - elW - 10, window.innerHeight * 0.58, elW, elH)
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
      elW: rect.width || 54,
      elH: rect.height || 54,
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
    }, 480);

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

  const submitInline = () => {
    const clean = inlineText.trim();
    if (!clean) return;
    onSendMessage?.(clean);
    setInlineText('');
  };

  return (
    <>
      {isExpanded && (
        <div
          className="fixed left-1/2 -translate-x-1/2 bottom-24 z-50 w-[min(92vw,340px)] rounded-2xl border p-3 shadow-2xl backdrop-blur-md space-y-2.5"
          style={{
            backgroundColor: 'rgba(21, 11, 17, 0.96)',
            borderColor: 'rgba(255, 77, 166, 0.78)',
          }}
        >
          <div className="flex items-center gap-2">
            <div className="w-7 h-7 rounded-lg overflow-hidden shrink-0 border border-white/20">
              <ZoyaAvatarImage avatar={avatar} className="w-full h-full" />
            </div>
            <div className="min-w-0 flex-1">
              <div className="text-xs font-bold text-white truncate">
                {assistantName} • iPhone Siri Mode
              </div>
              <div className="text-[10px] text-[#F472B6] truncate">
                {isSpeaking ? 'Bol rahi hu...' : micOn ? 'Bolo, sun rahi hu...' : 'Ready • Type ya Mic dabao'}
              </div>
            </div>
            <button
              type="button"
              onClick={onClick}
              aria-label="Voice listen"
              className="p-1.5 rounded-lg bg-pink-500/20 hover:bg-pink-500/35 text-white cursor-pointer"
            >
              <Mic className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => setIsExpanded(false)}
              aria-label="Minimize overlay"
              className="p-1.5 rounded-lg bg-white/10 hover:bg-white/20 text-rose-300 cursor-pointer"
            >
              <X className="w-4 h-4" />
            </button>
          </div>

          {lastReply && (
            <div className="rounded-xl bg-white/10 px-2.5 py-2 text-xs text-pink-100 line-clamp-3">
              {lastReply}
            </div>
          )}

          <div className="flex items-center gap-2">
            <input
              type="text"
              value={inlineText}
              onChange={(e) => setInlineText(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  submitInline();
                }
              }}
              placeholder="Zoya ko likh kar bolo..."
              className="flex-1 min-w-0 rounded-xl bg-[#22131B] border border-pink-500/40 px-3 py-2 text-xs text-white placeholder:text-white/40 focus:outline-none focus:border-pink-400"
            />
            <button
              type="button"
              onClick={submitInline}
              aria-label="Send message"
              className="p-2 rounded-xl bg-[#FF4DA6] hover:bg-pink-500 text-white cursor-pointer shrink-0"
            >
              <Send className="w-4 h-4" />
            </button>
          </div>
        </div>
      )}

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
          setIsExpanded((prev) => !prev);
        }}
        role="button"
        tabIndex={0}
        aria-label={`Riya Style ${assistantName} Floating Dock — tap to type or speak`}
        className={`fixed z-50 w-[54px] h-[54px] flex items-center justify-center touch-none select-none ${
          isDragging ? 'cursor-grabbing' : 'transition-[left,top,transform,opacity] duration-250 cursor-grab'
        } ${pos ? '' : 'bottom-24 right-3'}`}
        style={{
          ...(pos ? { left: `${pos.x}px`, top: `${pos.y}px` } : {}),
          transform: isDragging
            ? 'scale(1.06)'
            : isSpeaking
              ? 'scale(1.04)'
              : isSleeping
                ? 'scale(0.86)'
                : 'scale(1)',
          opacity: isSleeping ? 0.58 : 1,
        }}
      >
        {/* 54px x 54px Riya-style rounded-square floating icon */}
        <div
          className="relative w-[54px] h-[54px] rounded-2xl overflow-hidden border-2 shrink-0 pointer-events-none transition-all duration-200"
          style={{
            backgroundColor: theme.surface,
            borderColor: isSpeaking ? '#FF6A1A' : micOn ? '#FF4DA6' : '#6B7280',
            boxShadow: isSpeaking
              ? '0 0 18px rgba(255, 106, 26, 0.72)'
              : micOn
                ? '0 0 16px rgba(255, 77, 166, 0.65), 0 6px 14px rgba(0, 0, 0, 0.5)'
                : '0 4px 10px rgba(0, 0, 0, 0.4)',
          }}
        >
          <ZoyaAvatarImage avatar={avatar} className="w-full h-full pointer-events-none" />
        </div>

        {/* Crisp 9px live status dot */}
        <span
          className="absolute top-0.5 right-0.5 w-2.5 h-2.5 rounded-full border border-white pointer-events-none shadow"
          style={{ backgroundColor: isSpeaking ? '#FF6A1A' : micOn ? '#10B981' : '#6B7280' }}
        />

        {/* Long-press / context menu */}
        {menuOpen && (
          <div
            onPointerDown={(e) => e.stopPropagation()}
            onClick={(e) => e.stopPropagation()}
            className={`absolute top-0 ${isOnLeft ? 'left-[62px]' : 'right-[62px]'} w-44 rounded-2xl border p-1.5 shadow-2xl backdrop-blur-md z-50`}
            style={{
              backgroundColor: 'rgba(22, 10, 15, 0.96)',
              borderColor: 'rgba(255, 77, 166, 0.6)',
            }}
          >
            <button
              type="button"
              onClick={() => {
                setMenuOpen(false);
                setIsExpanded(true);
              }}
              className="w-full text-left px-3 py-2 rounded-xl text-xs font-semibold text-white hover:bg-white/10 cursor-pointer"
            >
              ⌨️ Type / Talk Here
            </button>
            <div className="my-1 h-px bg-white/10" />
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
              {micOn ? '🎙️ Siri Mic OFF' : '🎙️ Siri Mic ON'}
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
              ✖ Hide Floating Icon
            </button>
          </div>
        )}
      </div>
    </>
  );
};
