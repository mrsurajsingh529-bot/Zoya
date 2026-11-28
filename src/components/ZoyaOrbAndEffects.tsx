import React, { useState } from 'react';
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
    <header className="flex items-center gap-3 px-4 py-3 border-b border-white/10 shrink-0">
      <button
        type="button"
        onClick={onBack}
        aria-label="Go back"
        className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-xl bg-white/5 hover:bg-white/10 text-white transition-colors cursor-pointer"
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
  banner: VoiceOverlayBanner;
  avatar: ZoyaAvatar;
  theme: ZoyaTheme;
  onDismiss: () => void;
}> = ({ banner, avatar, theme, onDismiss }) => {
  return (
    <div
      className="fixed bottom-4 left-1/2 -translate-x-1/2 z-50 w-[min(92vw,440px)] rounded-2xl p-3.5 shadow-2xl border backdrop-blur-md"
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
        <ZoyaWaveformStrip color={theme.accent} isAnimating={true} className="flex-1" />
        <button
          type="button"
          onClick={onDismiss}
          aria-label="Close voice overlay"
          className="min-h-[36px] min-w-[36px] flex items-center justify-center rounded-lg text-white/60 hover:text-white cursor-pointer"
        >
          <X className="w-4 h-4" />
        </button>
      </div>
      <p className="text-xs text-white/60 mt-2 truncate">&ldquo;{banner.userCommand}&rdquo;</p>
      <p className="text-sm font-semibold text-white mt-0.5">{banner.zoyaReply}</p>
    </div>
  );
};

export const FloatingOrbBubble: React.FC<{
  avatar: ZoyaAvatar;
  theme: ZoyaTheme;
  onClick: () => void;
}> = ({ avatar, theme, onClick }) => {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-label="Open Zoya Live Talk"
      className="fixed bottom-24 right-5 z-40 w-14 h-14 rounded-full overflow-hidden shadow-2xl border-2 transition-transform hover:scale-105 active:scale-95 cursor-pointer"
      style={{
        borderColor: theme.accent,
        boxShadow: `0 0 22px ${theme.glow}80`,
      }}
    >
      <ZoyaAvatarImage avatar={avatar} className="w-full h-full" />
    </button>
  );
};
