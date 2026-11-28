import React, { useEffect, useState } from 'react';
import {
  AlarmClock,
  AlertTriangle,
  AudioLines,
  BatteryCharging,
  Bell,
  BellRing,
  Bluetooth,
  Brain,
  Camera,
  CheckCircle2,
  ChevronDown,
  ChevronRight,
  Contact,
  Cpu,
  ExternalLink,
  Eye,
  EyeOff,
  Heart,
  Layers,
  Loader2,
  Lock,
  MessageSquare,
  Mic,
  Paintbrush,
  Palette,
  Phone,
  PhoneOff,
  Play,
  Plus,
  Shield,
  ShieldCheck,
  Smile,
  Sparkles,
  Sun,
  Trash2,
  UserCheck,
  Volume2,
  Zap,
} from 'lucide-react';
import {
  EDGE_COLOR_PRESETS,
  ZOYA_AVATARS,
  ZOYA_MOODS,
  ZOYA_PERMISSIONS,
  ZOYA_THEMES,
  getAvatarById,
  getMoodById,
} from '../data/zoyaCatalogs';
import type {
  AppScreen,
  AutoReplyRule,
  EdgeStyle,
  ZoyaPersistentSettings,
  ZoyaTheme,
} from '../data/zoyaTypes';
import { getCuteVoicePreset, openWhatsAppShare, requestBrowserPermission } from '../services/zoyaAudioAndDevice';
import {
  EdgeLightingOverlay,
  ZoyaAvatarImage,
  ZoyaSubScreenTopBar,
  ZoyaWaveformStrip,
} from './ZoyaOrbAndEffects';

const ToggleRow: React.FC<{
  icon: React.ReactNode;
  title: string;
  subtitle: string;
  checked: boolean;
  theme: ZoyaTheme;
  onChange: (next: boolean) => void;
}> = ({ icon, title, subtitle, checked, theme, onChange }) => (
  <button
    type="button"
    onClick={() => onChange(!checked)}
    className="w-full flex items-center gap-3 p-3.5 rounded-2xl border text-left transition-colors cursor-pointer"
    style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
  >
    <span
      className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0"
      style={{ backgroundColor: theme.accent }}
    >
      {icon}
    </span>
    <div className="flex-1 min-w-0">
      <div className="text-sm font-semibold text-white truncate">{title}</div>
      <div className="text-xs text-white/60 truncate">{subtitle}</div>
    </div>
    <span
      className="w-12 h-7 rounded-full p-1 transition-colors flex items-center shrink-0"
      style={{ backgroundColor: checked ? '#10B981' : 'rgba(255,255,255,0.18)' }}
    >
      <span
        className="w-5 h-5 rounded-full bg-white shadow transition-transform"
        style={{ transform: checked ? 'translateX(20px)' : 'translateX(0px)' }}
      />
    </span>
  </button>
);

export const SettingsScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  onBack: () => void;
  onNavigate: (screen: AppScreen) => void;
}> = ({ state, theme, onBack, onNavigate }) => {
  const allowedCount = ZOYA_PERMISSIONS.filter((p) => state.permissionGrantedMap[p.id]).length;
  const activeMood = getMoodById(state.selectedMoodId);
  const kbUsed = Math.round((state.memories.reduce((a, m) => a + m.fact.length, 0) + 280) / 25) + 8;

  const entries: Array<{ title: string; subtitle: string; icon: React.ReactNode; target: AppScreen }> = [
    { title: 'Voice se Unlock / Lock', subtitle: 'PIN/pattern, secret word', icon: <Lock className="w-5 h-5" />, target: 'VOICE_LOCK' },
    { title: 'Call Assistant (v4.7)', subtitle: 'Naam + utha lo / kaat do', icon: <Phone className="w-5 h-5" />, target: 'CALL_ASSISTANT' },
    { title: 'Reminders (v4.7)', subtitle: `"8 baje yaad dilana" · ${state.reminders.length} items`, icon: <AlarmClock className="w-5 h-5" />, target: 'REMINDERS' },
    { title: 'Good Morning Briefing', subtitle: 'roz subah Zoya ki awaaz', icon: <Sun className="w-5 h-5" />, target: 'GOOD_MORNING' },
    { title: 'Awaaz, Speed & Overlay', subtitle: 'Voice, fast mode, orb', icon: <AudioLines className="w-5 h-5" />, target: 'VOICE_SPEED_OVERLAY' },
    { title: 'Persona & Mood', subtitle: `27 moods · ${activeMood.name}`, icon: <Heart className="w-5 h-5" />, target: 'PERSONA_MOOD' },
    { title: 'Themes (UI)', subtitle: `32 themes · ${theme.name}`, icon: <Palette className="w-5 h-5" />, target: 'THEMES' },
    { title: 'Avatar, 3D & Overlays', subtitle: '6 avatars, 3D, overlays', icon: <Smile className="w-5 h-5" />, target: 'AVATAR_3D' },
    { title: 'Edge Lighting Studio', subtitle: `5 styles · ${state.edgeStyle}`, icon: <Sparkles className="w-5 h-5" />, target: 'EDGE_LIGHTING' },
    { title: 'Message Announcer', subtitle: 'Zoya message padhti hai', icon: <BellRing className="w-5 h-5" />, target: 'MESSAGE_ANNOUNCER' },
    { title: 'Touch Guard (anti-theft)', subtitle: 'phone chhuye to alarm', icon: <Shield className="w-5 h-5" />, target: 'TOUCH_GUARD' },
    { title: 'Auto Reply', subtitle: 'WhatsApp, Telegram, Instagram, SMS', icon: <MessageSquare className="w-5 h-5" />, target: 'AUTO_REPLY' },
    { title: 'Whiteboard', subtitle: 'Drawing + AI drawing', icon: <Paintbrush className="w-5 h-5" />, target: 'WHITEBOARD' },
    { title: 'Permissions', subtitle: `${allowedCount}/12 allowed`, icon: <ShieldCheck className="w-5 h-5" />, target: 'PERMISSIONS' },
    {
      title: 'Gemini AI & models',
      subtitle: `${state.selectedModel} · ${state.geminiApiKey ? 'Key saved' : 'Add API key'}`,
      icon: <Cpu className="w-5 h-5" />,
      target: 'GEMINI_MODELS',
    },
    { title: 'Memory', subtitle: `${kbUsed} KB / 20 MB`, icon: <Brain className="w-5 h-5" />, target: 'MEMORY' },
    { title: 'Creator Links & License', subtitle: 'Suraj Boss · YouTube, IG, WA', icon: <UserCheck className="w-5 h-5" />, target: 'CREATOR_LINKS' },
  ];

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Settings" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-2.5">
        {entries.map((entry) => (
          <button
            key={entry.target}
            type="button"
            onClick={() => onNavigate(entry.target)}
            className="w-full flex items-center gap-3 p-3.5 rounded-2xl border text-left hover:brightness-110 transition-all cursor-pointer"
            style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
          >
            <span
              className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0"
              style={{ backgroundColor: theme.accent }}
            >
              {entry.icon}
            </span>
            <div className="flex-1 min-w-0">
              <div className="text-sm font-semibold text-white truncate">{entry.title}</div>
              <div className="text-xs text-white/55 truncate">{entry.subtitle}</div>
            </div>
            <ChevronRight className="w-5 h-5 text-white/45 shrink-0" />
          </button>
        ))}
      </div>
    </div>
  );
};

export const PermissionsScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  onBack: () => void;
  onUpdatePerm: (id: string, allowed: boolean) => void;
}> = ({ state, theme, onBack, onUpdatePerm }) => {
  const allowedCount = ZOYA_PERMISSIONS.filter((p) => state.permissionGrantedMap[p.id]).length;
  const allOk = allowedCount === ZOYA_PERMISSIONS.length;

  const iconFor = (id: string) => {
    switch (id) {
      case 'mic': return <Mic className="w-5 h-5" />;
      case 'notifications': return <Bell className="w-5 h-5" />;
      case 'contacts_call_sms': return <Contact className="w-5 h-5" />;
      case 'camera': return <Camera className="w-5 h-5" />;
      case 'bluetooth': return <Bluetooth className="w-5 h-5" />;
      case 'battery': return <BatteryCharging className="w-5 h-5" />;
      case 'alarms': return <AlarmClock className="w-5 h-5" />;
      case 'overlay': return <Layers className="w-5 h-5" />;
      case 'full_screen_alarm': return <AlertTriangle className="w-5 h-5" />;
      case 'write_settings': return <Sun className="w-5 h-5" />;
      default: return <ShieldCheck className="w-5 h-5" />;
    }
  };

  const handleTap = async (id: string, browserApi?: 'microphone' | 'camera' | 'notifications') => {
    if (browserApi) {
      const ok = await requestBrowserPermission(browserApi);
      onUpdatePerm(id, ok);
    } else {
      onUpdatePerm(id, !state.permissionGrantedMap[id]);
    }
  };

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Permissions" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-2.5">
        <div
          className="rounded-2xl px-4 py-3 text-sm font-semibold border"
          style={{
            backgroundColor: allOk ? 'rgba(14, 58, 38, 0.85)' : theme.surface,
            borderColor: allOk ? 'rgba(16, 185, 129, 0.55)' : `${theme.accent}77`,
            color: allOk ? '#4ADE80' : '#FBBF24',
          }}
        >
          {allOk ? '12/12 allowed · sab theek' : `${allowedCount}/12 allowed · tap to fix`}
        </div>

        {ZOYA_PERMISSIONS.map((perm) => {
          const granted = Boolean(state.permissionGrantedMap[perm.id]);
          return (
            <button
              key={perm.id}
              type="button"
              onClick={() => handleTap(perm.id, perm.browserApi)}
              className="w-full flex items-center gap-3 p-3.5 rounded-2xl border text-left transition-colors cursor-pointer"
              style={{
                backgroundColor: theme.surface,
                borderColor: granted ? theme.surfaceBorder : theme.accent,
              }}
            >
              <span
                className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0"
                style={{ backgroundColor: theme.accent }}
              >
                {iconFor(perm.id)}
              </span>
              <div className="flex-1 min-w-0">
                <div className="text-sm font-semibold text-white truncate">{perm.title}</div>
                <div className="text-xs text-white/55 truncate">{perm.subtitle}</div>
              </div>
              {granted ? (
                <CheckCircle2 className="w-6 h-6 text-emerald-400 shrink-0" />
              ) : (
                <span
                  className="px-3 py-1 rounded-full text-xs font-bold text-white shrink-0"
                  style={{ backgroundColor: theme.accent }}
                >
                  Allow
                </span>
              )}
            </button>
          );
        })}
      </div>
    </div>
  );
};

export const PersonaMoodScreen: React.FC<{
  selectedMoodId: string;
  theme: ZoyaTheme;
  onBack: () => void;
  onSelectMood: (id: string) => void;
}> = ({ selectedMoodId, theme, onBack, onSelectMood }) => (
  <div className="flex flex-col h-full w-full max-w-3xl mx-auto">
    <ZoyaSubScreenTopBar title="Persona & Mood" onBack={onBack} />
    <div className="px-4 pt-3 pb-1 text-xs font-semibold" style={{ color: theme.accent }}>
      Girlfriend moods · 27
    </div>
    <div className="flex-1 overflow-y-auto p-4 grid grid-cols-3 sm:grid-cols-4 gap-2.5 content-start">
      {ZOYA_MOODS.map((mood) => {
        const selected = mood.id === selectedMoodId;
        return (
          <button
            key={mood.id}
            type="button"
            onClick={() => onSelectMood(mood.id)}
            className="min-h-[48px] flex items-center gap-2 px-3 py-2.5 rounded-xl border text-left transition-all cursor-pointer"
            style={{
              backgroundColor: selected ? `${theme.accent}3A` : theme.surface,
              borderColor: selected ? theme.accent : theme.surfaceBorder,
            }}
          >
            <span className="text-base shrink-0">{mood.emoji}</span>
            <span className="text-xs font-semibold text-white truncate">{mood.name}</span>
          </button>
        );
      })}
    </div>
  </div>
);

export const ThemesScreen: React.FC<{
  selectedThemeId: string;
  onBack: () => void;
  onSelectTheme: (id: string) => void;
}> = ({ selectedThemeId, onBack, onSelectTheme }) => (
  <div className="flex flex-col h-full w-full max-w-3xl mx-auto">
    <ZoyaSubScreenTopBar title="Themes (UI)" subtitle="32 themes · Live preview" onBack={onBack} />
    <div className="flex-1 overflow-y-auto p-4 grid grid-cols-2 sm:grid-cols-3 gap-3 content-start">
      {ZOYA_THEMES.map((item) => {
        const selected = item.id === selectedThemeId;
        return (
          <button
            key={item.id}
            type="button"
            onClick={() => onSelectTheme(item.id)}
            className="p-3.5 rounded-2xl border text-left transition-transform active:scale-95 cursor-pointer"
            style={{
              backgroundColor: item.surface,
              borderColor: selected ? item.accent : item.surfaceBorder,
            }}
          >
            <div className="flex items-center gap-2">
              <span
                className="w-6 h-6 rounded-full"
                style={{ background: `linear-gradient(135deg, ${item.bgTop}, ${item.accent})` }}
              />
              <span className="w-4 h-4 rounded-full" style={{ backgroundColor: item.accentSecondary }} />
              {selected && <CheckCircle2 className="w-4 h-4 ml-auto" style={{ color: item.accent }} />}
            </div>
            <div className="mt-3 text-sm font-bold text-white truncate">{item.name}</div>
          </button>
        );
      })}
    </div>
  </div>
);

export const Avatar3DScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  onBack: () => void;
  onSelectAvatar: (id: string) => void;
  onToggle3D: (val: boolean) => void;
  onToggleFloating: (val: boolean) => void;
}> = ({ state, theme, onBack, onSelectAvatar, onToggle3D, onToggleFloating }) => {
  const active = getAvatarById(state.selectedAvatarId);
  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Avatar, 3D & Overlays" subtitle="6 avatars · 3D orb · Floating overlay" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-5">
        <div className="flex flex-col items-center py-2">
          <div className="w-36 h-36 rounded-full overflow-hidden border-4 shadow-xl" style={{ borderColor: theme.accent }}>
            <ZoyaAvatarImage avatar={active} className="w-full h-full" />
          </div>
          <h2 className="mt-3 text-lg font-bold text-white">{active.name}</h2>
          <p className="text-xs text-white/60">{active.tagline}</p>
        </div>

        <div className="grid grid-cols-3 sm:grid-cols-6 gap-3">
          {ZOYA_AVATARS.map((av) => {
            const selected = av.id === state.selectedAvatarId;
            return (
              <button
                key={av.id}
                type="button"
                onClick={() => onSelectAvatar(av.id)}
                className="flex flex-col items-center gap-1.5 cursor-pointer"
              >
                <div
                  className="w-16 h-16 rounded-full overflow-hidden border-2 transition-transform"
                  style={{
                    borderColor: selected ? theme.accent : 'rgba(255,255,255,0.2)',
                    transform: selected ? 'scale(1.08)' : 'scale(1)',
                  }}
                >
                  <ZoyaAvatarImage avatar={av} className="w-full h-full" />
                </div>
                <span className="text-[11px] font-medium text-white truncate max-w-full">{av.name}</span>
              </button>
            );
          })}
        </div>

        <div className="space-y-2.5">
          <ToggleRow
            icon={<Sparkles className="w-5 h-5" />}
            title="3D Orb Animation"
            subtitle="Depth tilt & glowing halo pulse"
            checked={state.orb3DEnabled}
            theme={theme}
            onChange={onToggle3D}
          />
          <ToggleRow
            icon={<Layers className="w-5 h-5" />}
            title="Floating Orb Overlay"
            subtitle="Quick-access mini Zoya bubble across screens"
            checked={state.floatingOrbOverlay}
            theme={theme}
            onChange={onToggleFloating}
          />
        </div>
      </div>
    </div>
  );
};

export const EdgeLightingStudioScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  onBack: () => void;
  onUpdate: (patch: Partial<ZoyaPersistentSettings>) => void;
}> = ({ state, theme, onBack, onUpdate }) => {
  const styles: EdgeStyle[] = ['Neon', 'Rainbow', 'Pulse', 'Aurora', 'Ember'];
  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Edge Lighting Studio" subtitle="Screen ke kinaare chamkein" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-4">
        <div className="relative h-56 rounded-[28px] bg-[#0A0606] overflow-hidden flex flex-col items-center justify-between p-6">
          <EdgeLightingOverlay
            enabled={state.edgeLightingEnabled}
            style={state.edgeStyle}
            colorHex={state.edgeColorHex}
            speed={state.edgeSpeed}
            thickness={state.edgeThickness}
            contained={true}
          />
          <div className="text-3xl font-light text-white font-mono tabular-nums z-10">5:30</div>
          <div className="w-full max-w-xs rounded-2xl p-2.5 bg-[#1F1616]/90 border border-white/15 flex items-center gap-2.5 z-10">
            <span className="w-7 h-7 rounded-lg bg-emerald-500 flex items-center justify-center text-white shrink-0">
              <MessageSquare className="w-4 h-4" />
            </span>
            <div className="min-w-0">
              <div className="text-xs font-semibold text-white">WhatsApp · Ali</div>
              <div className="text-[11px] text-white/65 truncate">Bhai video kab aa rahi hai?</div>
            </div>
          </div>
          <div className="text-xs font-semibold text-white/75 z-10">
            {state.edgeStyle} · Edge Lighting Studio
          </div>
        </div>

        <ToggleRow
          icon={<Sparkles className="w-5 h-5" />}
          title="Edge Lighting Active"
          subtitle="Animated neon border around viewport"
          checked={state.edgeLightingEnabled}
          theme={theme}
          onChange={(v) => onUpdate({ edgeLightingEnabled: v })}
        />

        <div className="flex items-center gap-2 overflow-x-auto pb-1">
          {styles.map((s) => (
            <button
              key={s}
              type="button"
              onClick={() => onUpdate({ edgeStyle: s })}
              className="px-4 py-2 rounded-xl text-xs font-semibold text-white border whitespace-nowrap cursor-pointer"
              style={{
                backgroundColor: state.edgeStyle === s ? theme.accent : theme.surface,
                borderColor: state.edgeStyle === s ? 'rgba(255,255,255,0.35)' : theme.surfaceBorder,
              }}
            >
              {s}
            </button>
          ))}
        </div>

        <div className="rounded-2xl p-4 border space-y-4" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <div className="flex items-center justify-between gap-2">
            {EDGE_COLOR_PRESETS.map((hex) => (
              <button
                key={hex}
                type="button"
                onClick={() => onUpdate({ edgeColorHex: hex })}
                aria-label={`Color ${hex}`}
                className="w-9 h-9 rounded-full border-2 cursor-pointer"
                style={{
                  backgroundColor: hex,
                  borderColor: state.edgeColorHex === hex ? '#FFFFFF' : 'rgba(255,255,255,0.2)',
                }}
              />
            ))}
          </div>
          <div className="flex items-center gap-3 text-xs text-white/80">
            <span className="w-14">Speed</span>
            <input
              type="range"
              min={0.15}
              max={1}
              step={0.05}
              value={state.edgeSpeed}
              onChange={(e) => onUpdate({ edgeSpeed: Number(e.target.value) })}
              className="flex-1 accent-[#FF6A1A] cursor-pointer"
            />
          </div>
          <div className="flex items-center gap-3 text-xs text-white/80">
            <span className="w-14">Motai</span>
            <input
              type="range"
              min={0.15}
              max={1}
              step={0.05}
              value={state.edgeThickness}
              onChange={(e) => onUpdate({ edgeThickness: Number(e.target.value) })}
              className="flex-1 accent-[#FF6A1A] cursor-pointer"
            />
          </div>
        </div>
      </div>
    </div>
  );
};

export const TouchGuardScreen: React.FC<{
  armed: boolean;
  logs: ZoyaPersistentSettings['intruderLogs'];
  theme: ZoyaTheme;
  onBack: () => void;
  onToggleArm: () => void;
  onTriggerTest: () => void;
}> = ({ armed, logs, theme, onBack, onToggleArm, onTriggerTest }) => (
  <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
    <ZoyaSubScreenTopBar title="Touch Guard (anti-theft)" subtitle="Anti-theft: siren + motion sensor + log" onBack={onBack} />
    <div className="flex-1 overflow-y-auto p-4 space-y-4">
      <div
        className="rounded-2xl p-6 border flex flex-col items-center text-center"
        style={{ backgroundColor: theme.surface, borderColor: armed ? '#EF4444' : theme.surfaceBorder }}
      >
        <div
          className="w-20 h-20 rounded-full flex items-center justify-center border-2"
          style={{
            backgroundColor: armed ? 'rgba(239,68,68,0.2)' : `${theme.accent}24`,
            borderColor: armed ? '#EF4444' : theme.accent,
          }}
        >
          <Shield className="w-9 h-9" style={{ color: armed ? '#EF4444' : theme.accent }} />
        </div>
        <h2 className="mt-3 text-lg font-bold text-white">
          {armed ? 'TOUCH GUARD ARMED' : 'Touch Guard Ready'}
        </h2>
        <p className="text-xs text-white/65 mt-1 max-w-xs">
          Phone ko koi uthaye ya hilaye toh tez siren bajta hai aur intruder log record hota hai.
        </p>
        <div className="flex items-center gap-3 mt-4">
          <button
            type="button"
            onClick={onToggleArm}
            className="px-5 py-2.5 rounded-xl text-sm font-bold text-white cursor-pointer"
            style={{ backgroundColor: armed ? '#EF4444' : theme.accent }}
          >
            {armed ? 'Disarm Guard' : 'Arm Touch Guard'}
          </button>
          <button
            type="button"
            onClick={onTriggerTest}
            className="px-5 py-2.5 rounded-xl text-sm font-semibold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
          >
            Test Siren
          </button>
        </div>
      </div>

      <h3 className="text-xs font-semibold text-white/70">Intruder Log ({logs.length})</h3>
      {logs.length === 0 ? (
        <div className="rounded-2xl p-4 border text-sm text-white/55" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          Abhi tak koi intruder event record nahi hua.
        </div>
      ) : (
        <div className="space-y-2">
          {logs.map((l) => (
            <div
              key={l.id}
              className="rounded-2xl p-3.5 border flex items-center gap-3"
              style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
            >
              <span className="w-9 h-9 rounded-xl bg-red-500 flex items-center justify-center text-white shrink-0">
                <AlertTriangle className="w-4 h-4" />
              </span>
              <div className="min-w-0">
                <div className="text-sm font-semibold text-white truncate">{l.detail}</div>
                <div className="text-xs text-white/55 font-mono tabular-nums">
                  {new Date(l.timestamp).toLocaleString()} · {l.gForce.toFixed(1)} m/s²
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  </div>
);

export const TouchGuardAlarmOverlay: React.FC<{ onStop: () => void }> = ({ onStop }) => (
  <div className="fixed inset-0 z-50 flex flex-col items-center justify-center p-6 text-center bg-gradient-to-b from-[#5A0606] via-[#280303] to-[#140101]">
    <AlertTriangle className="w-20 h-20 text-red-500 animate-bounce" />
    <h1 className="mt-4 text-4xl font-black text-red-500 tracking-wide">ALARM!</h1>
    <p className="mt-2 text-sm text-white/80">Siren · Motion Detected · Intruder Logged</p>
    <button
      type="button"
      onClick={onStop}
      className="mt-10 w-full max-w-xs py-3.5 rounded-full bg-white text-[#5A0606] font-bold text-sm cursor-pointer"
    >
      STOP SIREN &amp; UNLOCK
    </button>
  </div>
);

export const CallAssistantScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  onBack: () => void;
  onUpdate: (patch: Partial<ZoyaPersistentSettings>) => void;
  onSimulateCall: (name: string) => void;
}> = ({ state, theme, onBack, onUpdate, onSimulateCall }) => {
  const [callerName, setCallerName] = useState('Ammi');
  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Call Assistant (v4.7)" subtitle="Naam bole, utha lo / kaat do" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-3">
        <ToggleRow
          icon={<Phone className="w-5 h-5" />}
          title="Caller Name Announcer"
          subtitle="Caller ka naam Zoya ki awaaz mein"
          checked={state.callAssistantEnabled}
          theme={theme}
          onChange={(v) => onUpdate({ callAssistantEnabled: v })}
        />
        <ToggleRow
          icon={<Volume2 className="w-5 h-5" />}
          title="Auto-answer + Speaker"
          subtitle='Hands-free "Utha lo" / "Kaat do"'
          checked={state.callAutoAnswerSpeaker}
          theme={theme}
          onChange={(v) => onUpdate({ callAutoAnswerSpeaker: v })}
        />
        <div className="rounded-2xl p-4 border space-y-3" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <div className="text-sm font-bold text-white">Live Incoming Call Simulator</div>
          <input
            type="text"
            value={callerName}
            onChange={(e) => setCallerName(e.target.value)}
            placeholder="Caller Name"
            className="w-full rounded-xl px-3.5 py-2.5 bg-black/25 border border-white/15 text-sm text-white focus:outline-none"
          />
          <button
            type="button"
            onClick={() => onSimulateCall(callerName.trim() || 'Ammi')}
            className="w-full py-3 rounded-xl text-sm font-bold text-white cursor-pointer"
            style={{ backgroundColor: theme.accent }}
          >
            Simulate Incoming Call
          </button>
        </div>
      </div>
    </div>
  );
};

export const IncomingCallOverlay: React.FC<{
  callerName: string;
  onAccept: () => void;
  onReject: () => void;
}> = ({ callerName, onAccept, onReject }) => (
  <div className="fixed inset-0 z-50 flex flex-col items-center justify-between py-16 px-8 bg-gradient-to-b from-[#0A241E] via-[#071512] to-[#040A08]">
    <div className="flex flex-col items-center">
      <span className="text-sm text-white/70">Incoming call</span>
      <div className="mt-8 w-28 h-28 rounded-full bg-[#2D5E52]/45 border-2 border-emerald-400/40 flex items-center justify-center">
        <Smile className="w-12 h-12 text-white" />
      </div>
      <h2 className="mt-5 text-3xl font-bold text-white">{callerName}</h2>
      <p className="text-xs text-white/65 mt-1 font-mono tabular-nums">Mobile · +92 300 4829104</p>
    </div>

    <div className="flex items-center justify-evenly w-full max-w-xs">
      <div className="flex flex-col items-center gap-2">
        <button
          type="button"
          onClick={onReject}
          className="w-16 h-16 rounded-full bg-red-500 flex items-center justify-center text-white shadow-xl cursor-pointer"
          aria-label="Kaat do"
        >
          <PhoneOff className="w-7 h-7" />
        </button>
        <span className="text-xs text-white">Kaat do</span>
      </div>
      <div className="flex flex-col items-center gap-2">
        <button
          type="button"
          onClick={onAccept}
          className="w-16 h-16 rounded-full bg-emerald-500 flex items-center justify-center text-white shadow-xl cursor-pointer"
          aria-label="Utha lo"
        >
          <Phone className="w-7 h-7" />
        </button>
        <span className="text-xs text-white">Utha lo</span>
      </div>
    </div>
  </div>
);

export const GoodMorningScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  isThinking: boolean;
  isSpeaking: boolean;
  briefingText: string | null;
  onBack: () => void;
  onPlayBriefing: () => void;
  onUpdate: (patch: Partial<ZoyaPersistentSettings>) => void;
}> = ({ state, theme, isThinking, isSpeaking, briefingText, onBack, onPlayBriefing, onUpdate }) => {
  const [nameDraft, setNameDraft] = useState(state.userName);
  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Good Morning" subtitle="Roz subah briefing" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-4">
        <div
          className="rounded-3xl p-5 border flex flex-col items-center"
          style={{ backgroundColor: theme.surface, borderColor: theme.accent }}
        >
          <div className="text-4xl font-light text-white font-mono tabular-nums">5:30</div>
          <div className="text-xs text-white/60 mt-1">Morning Briefing Preview</div>

          <div
            className="w-full mt-4 rounded-2xl p-4 bg-[#1A0D0B] border space-y-3"
            style={{ borderColor: `${theme.accent}66` }}
          >
            <div className="flex items-center gap-3">
              <Sun className="w-6 h-6 text-amber-400 shrink-0" />
              <div>
                <div className="text-sm font-bold text-white">Good Morning, {state.userName}</div>
                <div className="text-xs text-white/60">
                  Active Reminders: {state.reminders.filter((r) => r.enabled).length}
                </div>
              </div>
            </div>
            <div className="flex items-center justify-between px-3 py-2 rounded-xl text-xs" style={{ backgroundColor: theme.surface }}>
              <span className="text-white/75">Mausam</span>
              <span className="font-semibold text-white">24°C, saaf</span>
            </div>
            {briefingText && <p className="text-xs text-white/90">{briefingText}</p>}
            <ZoyaWaveformStrip color={theme.accent} isAnimating={isSpeaking} />
          </div>

          <button
            type="button"
            disabled={isThinking}
            onClick={onPlayBriefing}
            className="mt-4 w-full py-3 rounded-xl text-sm font-bold text-white flex items-center justify-center gap-2 cursor-pointer disabled:opacity-60"
            style={{ backgroundColor: theme.accent }}
          >
            <Play className="w-4 h-4" />
            {isThinking ? 'Preparing briefing...' : 'Play Good Morning Briefing'}
          </button>
        </div>

        <ToggleRow
          icon={<Sun className="w-5 h-5" />}
          title="Daily Morning Briefing"
          subtitle="Roz subah Zoya ki awaaz mein update"
          checked={state.goodMorningEnabled}
          theme={theme}
          onChange={(v) => onUpdate({ goodMorningEnabled: v })}
        />

        <div className="rounded-2xl p-4 border space-y-2" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <div className="text-sm font-semibold text-white">Aapka Naam</div>
          <div className="flex items-center gap-2">
            <input
              type="text"
              value={nameDraft}
              onChange={(e) => setNameDraft(e.target.value)}
              className="flex-1 rounded-xl px-3.5 py-2.5 bg-black/25 border border-white/15 text-sm text-white focus:outline-none"
            />
            <button
              type="button"
              onClick={() => nameDraft.trim() && onUpdate({ userName: nameDraft.trim() })}
              className="px-4 py-2.5 rounded-xl text-sm font-bold text-white cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              Save
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export const MemoryScreen: React.FC<{
  memories: ZoyaPersistentSettings['memories'];
  theme: ZoyaTheme;
  onBack: () => void;
  onAdd: (fact: string) => void;
  onDelete: (id: string) => void;
}> = ({ memories, theme, onBack, onAdd, onDelete }) => {
  const [draft, setDraft] = useState('');
  const kbUsed = Math.round((memories.reduce((a, m) => a + m.fact.length, 0) + 280) / 25) + 8;

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Memory" subtitle="Har baat yaad, 20 MB tak" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-3">
        <div className="rounded-2xl p-4 border" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <div className="flex items-center justify-between text-sm">
            <span className="font-bold text-white font-mono tabular-nums">{kbUsed} KB / 20 MB</span>
            <span className="text-xs font-semibold" style={{ color: theme.accent }}>Zoya ko yaad hai</span>
          </div>
          <div className="mt-2 h-1.5 w-full rounded-full bg-white/15 overflow-hidden">
            <div
              className="h-full rounded-full"
              style={{ width: `${Math.min(100, Math.max(6, (kbUsed / 200) * 100))}%`, backgroundColor: theme.accent }}
            />
          </div>
        </div>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (!draft.trim()) return;
            onAdd(draft.trim());
            setDraft('');
          }}
          className="flex items-center gap-2"
        >
          <input
            type="text"
            value={draft}
            onChange={(e) => setDraft(e.target.value)}
            placeholder="Nayi baat yaad karwayein..."
            className="flex-1 rounded-xl px-3.5 py-2.5 bg-black/25 border border-white/15 text-sm text-white focus:outline-none"
          />
          <button
            type="submit"
            className="px-4 py-2.5 rounded-xl text-sm font-bold text-white cursor-pointer"
            style={{ backgroundColor: theme.accent }}
          >
            Add
          </button>
        </form>

        <div className="space-y-2">
          {memories.map((m) => (
            <div
              key={m.id}
              className="rounded-2xl p-3.5 border flex items-center gap-3"
              style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
            >
              <span
                className="w-9 h-9 rounded-xl flex items-center justify-center text-white shrink-0"
                style={{ backgroundColor: theme.accent }}
              >
                <Brain className="w-4 h-4" />
              </span>
              <span className="flex-1 text-sm text-white">{m.fact}</span>
              <button
                type="button"
                onClick={() => onDelete(m.id)}
                aria-label="Delete memory"
                className="min-h-[36px] min-w-[36px] flex items-center justify-center text-white/55 hover:text-white cursor-pointer"
              >
                <Trash2 className="w-4 h-4" />
              </button>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};

export const VoiceLockScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  onBack: () => void;
  onUpdate: (patch: Partial<ZoyaPersistentSettings>) => void;
  onLockNow: () => void;
}> = ({ state, theme, onBack, onUpdate, onLockNow }) => {
  const [pin, setPin] = useState(state.voiceLockPin);
  const [secret, setSecret] = useState(state.voiceLockSecretWord);

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Voice se Unlock / Lock" subtitle="PIN/pattern, secret word" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-3">
        <ToggleRow
          icon={<Lock className="w-5 h-5" />}
          title="Voice Lock Enabled"
          subtitle="Secret word ya PIN se unlock"
          checked={state.voiceLockEnabled}
          theme={theme}
          onChange={(v) => onUpdate({ voiceLockEnabled: v })}
        />
        <div className="rounded-2xl p-4 border space-y-3" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <div>
            <label className="text-xs text-white/65 block mb-1">Backup PIN</label>
            <input
              type="text"
              maxLength={6}
              value={pin}
              onChange={(e) => setPin(e.target.value)}
              className="w-full rounded-xl px-3.5 py-2.5 bg-black/25 border border-white/15 text-sm text-white focus:outline-none"
            />
          </div>
          <div>
            <label className="text-xs text-white/65 block mb-1">Secret Voice Word</label>
            <input
              type="text"
              value={secret}
              onChange={(e) => setSecret(e.target.value)}
              className="w-full rounded-xl px-3.5 py-2.5 bg-black/25 border border-white/15 text-sm text-white focus:outline-none"
            />
          </div>
          <div className="grid grid-cols-2 gap-2.5 pt-1">
            <button
              type="button"
              onClick={() => onUpdate({ voiceLockPin: pin || '4747', voiceLockSecretWord: secret || 'Khul ja Zoya' })}
              className="py-2.5 rounded-xl text-sm font-bold text-white cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              Save Config
            </button>
            <button
              type="button"
              onClick={onLockNow}
              className="py-2.5 rounded-xl text-sm font-semibold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
            >
              Lock Now
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export const PhoneLockOverlay: React.FC<{
  pin: string;
  secretWord: string;
  theme: ZoyaTheme;
  onUnlock: () => void;
  onVoiceUnlockAttempt: () => void;
}> = ({ pin, secretWord, theme, onUnlock, onVoiceUnlockAttempt }) => {
  const [entry, setEntry] = useState('');
  const [err, setErr] = useState(false);

  return (
    <div className="fixed inset-0 z-50 flex flex-col items-center justify-between py-14 px-6 bg-gradient-to-b from-[#1A090B] via-[#0E0507] to-[#070203]">
      <div className="flex flex-col items-center text-center">
        <Lock className="w-7 h-7 text-white mb-3" />
        <div className="text-5xl font-light text-white font-mono tabular-nums">5:30</div>
        <p className="text-xs text-white/65 mt-2">
          Zoya Voice Lock · Say &ldquo;{secretWord}&rdquo;
        </p>
      </div>

      <div className="w-full max-w-xs space-y-3">
        <input
          type="password"
          value={entry}
          onChange={(e) => {
            const v = e.target.value;
            setEntry(v);
            setErr(false);
            if (v === pin) onUnlock();
          }}
          placeholder={`Enter PIN (default ${pin})`}
          className="w-full rounded-xl px-4 py-3 bg-white/10 border border-white/20 text-center text-white focus:outline-none"
        />
        {err && <p className="text-xs text-red-400 text-center">PIN match nahi hua</p>}
        <div className="grid grid-cols-2 gap-2.5">
          <button
            type="button"
            onClick={onVoiceUnlockAttempt}
            className="py-3 rounded-xl text-sm font-bold text-white flex items-center justify-center gap-1.5 cursor-pointer"
            style={{ backgroundColor: theme.accent }}
          >
            <Mic className="w-4 h-4" /> Voice Unlock
          </button>
          <button
            type="button"
            onClick={() => (entry === pin ? onUnlock() : setErr(true))}
            className="py-3 rounded-xl text-sm font-semibold text-white bg-white/15 cursor-pointer"
          >
            Unlock
          </button>
        </div>
      </div>
    </div>
  );
};

export const RemindersScreen: React.FC<{
  reminders: ZoyaPersistentSettings['reminders'];
  theme: ZoyaTheme;
  onBack: () => void;
  onAdd: (title: string, time: string) => void;
  onToggle: (id: string) => void;
  onDelete: (id: string) => void;
}> = ({ reminders, theme, onBack, onAdd, onToggle, onDelete }) => {
  const [title, setTitle] = useState('');
  const [time, setTime] = useState('08:00 PM');

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Reminders (v4.7)" subtitle='"8 baje yaad dilana"' onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-3">
        <div className="rounded-2xl p-4 border space-y-2.5" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <input
            type="text"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder="Reminder title..."
            className="w-full rounded-xl px-3.5 py-2.5 bg-black/25 border border-white/15 text-sm text-white focus:outline-none"
          />
          <div className="flex items-center gap-2">
            <input
              type="text"
              value={time}
              onChange={(e) => setTime(e.target.value)}
              placeholder="08:00 PM"
              className="flex-1 rounded-xl px-3.5 py-2.5 bg-black/25 border border-white/15 text-sm text-white focus:outline-none"
            />
            <button
              type="button"
              onClick={() => {
                if (!title.trim()) return;
                onAdd(title.trim(), time.trim() || '08:00 PM');
                setTitle('');
              }}
              className="px-4 py-2.5 rounded-xl text-sm font-bold text-white flex items-center gap-1 cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              <Plus className="w-4 h-4" /> Add
            </button>
          </div>
        </div>

        {reminders.map((r) => (
          <div
            key={r.id}
            className="rounded-2xl p-3.5 border flex items-center gap-3"
            style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
          >
            <span className="w-9 h-9 rounded-xl flex items-center justify-center text-white shrink-0" style={{ backgroundColor: theme.accent }}>
              <AlarmClock className="w-4 h-4" />
            </span>
            <div className="flex-1 min-w-0">
              <div className="text-sm font-semibold text-white truncate">{r.title}</div>
              <div className="text-xs font-mono" style={{ color: theme.accent }}>{r.timeText}</div>
            </div>
            <button
              type="button"
              onClick={() => onToggle(r.id)}
              className="w-11 h-6 rounded-full p-0.5 transition-colors flex items-center cursor-pointer"
              style={{ backgroundColor: r.enabled ? '#10B981' : 'rgba(255,255,255,0.2)' }}
              aria-label="Toggle reminder"
            >
              <span
                className="w-5 h-5 rounded-full bg-white transition-transform"
                style={{ transform: r.enabled ? 'translateX(20px)' : 'translateX(0px)' }}
              />
            </button>
            <button
              type="button"
              onClick={() => onDelete(r.id)}
              className="text-white/55 hover:text-white cursor-pointer"
              aria-label="Delete reminder"
            >
              <Trash2 className="w-4 h-4" />
            </button>
          </div>
        ))}
      </div>
    </div>
  );
};

export const AutoReplyScreen: React.FC<{
  rules: AutoReplyRule[];
  theme: ZoyaTheme;
  onBack: () => void;
  onUpdateRule: (appName: string, enabled: boolean, template: string) => void;
}> = ({ rules, theme, onBack, onUpdateRule }) => (
  <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
    <ZoyaSubScreenTopBar title="Auto Reply" subtitle="WhatsApp, Telegram, Instagram, SMS" onBack={onBack} />
    <div className="flex-1 overflow-y-auto p-4 space-y-3">
      {rules.map((rule) => (
        <div
          key={rule.appName}
          className="rounded-2xl p-4 border space-y-2.5"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="flex items-center justify-between">
            <span className="text-sm font-bold text-white">{rule.appName}</span>
            <button
              type="button"
              onClick={() => onUpdateRule(rule.appName, !rule.enabled, rule.template)}
              className="w-11 h-6 rounded-full p-0.5 flex items-center cursor-pointer"
              style={{ backgroundColor: rule.enabled ? '#10B981' : 'rgba(255,255,255,0.2)' }}
            >
              <span
                className="w-5 h-5 rounded-full bg-white transition-transform"
                style={{ transform: rule.enabled ? 'translateX(20px)' : 'translateX(0px)' }}
              />
            </button>
          </div>
          <input
            type="text"
            value={rule.template}
            onChange={(e) => onUpdateRule(rule.appName, rule.enabled, e.target.value)}
            className="w-full rounded-xl px-3 py-2 bg-black/25 border border-white/15 text-xs text-white focus:outline-none"
          />
        </div>
      ))}
    </div>
  </div>
);

export const MessageAnnouncerScreen: React.FC<{
  enabled: boolean;
  theme: ZoyaTheme;
  onBack: () => void;
  onToggle: (val: boolean) => void;
  onTest: () => void;
}> = ({ enabled, theme, onBack, onToggle, onTest }) => (
  <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
    <ZoyaSubScreenTopBar title="Message Announcer" subtitle="Zoya message padhti hai" onBack={onBack} />
    <div className="p-4 space-y-3">
      <ToggleRow
        icon={<BellRing className="w-5 h-5" />}
        title="Read Incoming Messages"
        subtitle="WhatsApp aur SMS aane par Zoya padh kar sunayegi"
        checked={enabled}
        theme={theme}
        onChange={onToggle}
      />
      <button
        type="button"
        onClick={onTest}
        className="w-full py-3 rounded-xl text-sm font-bold text-white cursor-pointer"
        style={{ backgroundColor: theme.accent }}
      >
        Test Message Announcement
      </button>
    </div>
  </div>
);

export const VoiceSpeedOverlayScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  onBack: () => void;
  onUpdate: (patch: Partial<ZoyaPersistentSettings>) => void;
  onTestVoice: () => void;
  onTestHindiCute: () => void;
  onTestEnglishCute: () => void;
}> = ({ state, theme, onBack, onUpdate, onTestVoice, onTestHindiCute, onTestEnglishCute }) => {
  const cuteEnabled = state.cuteVoiceEnabled ?? true;
  const naturalPause = state.naturalPauseEnabled ?? true;
  const activePreset = getCuteVoicePreset(state.selectedLanguage);
  const displayRate = cuteEnabled ? activePreset.rate : state.speechRate;
  const displayPitch = cuteEnabled ? activePreset.pitch : state.speechPitch;

  const [elKeyInput, setElKeyInput] = useState(state.elevenLabsApiKey ?? '');
  const [elVoiceIdInput, setElVoiceIdInput] = useState(state.elevenLabsVoiceId || '21m00Tcm4TlvDq8ikWAM');
  const [showElKey, setShowElKey] = useState(false);
  const [elStatus, setElStatus] = useState<'UNSET' | 'CHECKING' | 'WORKING' | 'INVALID'>(
    state.elevenLabsApiKey?.trim() ? 'WORKING' : 'UNSET'
  );
  const [elStatusMsg, setElStatusMsg] = useState(
    state.elevenLabsApiKey?.trim() ? 'Working • Saved on this device.' : 'Optional • Browser Hindi Female voice active.'
  );

  useEffect(() => {
    if (!elKeyInput && state.elevenLabsApiKey) {
      setElKeyInput(state.elevenLabsApiKey);
      setElStatus('WORKING');
      setElStatusMsg('Working • Saved on this device.');
    }
  }, [state.elevenLabsApiKey]);

  const handleSaveElevenKey = async () => {
    const trimmed = elKeyInput.trim();
    const voiceId = elVoiceIdInput.trim() || '21m00Tcm4TlvDq8ikWAM';
    setElKeyInput(trimmed);
    setElVoiceIdInput(voiceId);
    onUpdate({ elevenLabsApiKey: trimmed, elevenLabsVoiceId: voiceId });

    if (!trimmed) {
      setElStatus('UNSET');
      setElStatusMsg('Optional • Browser Hindi Female voice active.');
      return;
    }

    setElStatus('CHECKING');
    setElStatusMsg('Checking ElevenLabs API key...');
    try {
      const res = await fetch('/api/zoya/verify-elevenlabs-key', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ apiKey: trimmed }),
      });
      const data = await res.json();
      if (res.ok && data.ok) {
        setElStatus('WORKING');
        setElStatusMsg(data.message || 'Working • Connected to ElevenLabs.');
      } else {
        setElStatus('INVALID');
        setElStatusMsg(data.error || 'Key verification failed.');
      }
    } catch {
      setElStatus('INVALID');
      setElStatusMsg('Unable to verify ElevenLabs key right now.');
    }
  };

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Awaaz, Speed & Overlay" subtitle="Natural female voice & pauses" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-3">
        <ToggleRow
          icon={<Heart className="w-5 h-5" />}
          title="Natural Hindi Female Voice"
          subtitle="Real human tone · Hindi: 1.06 pitch, 0.88x (no robot)"
          checked={cuteEnabled}
          theme={theme}
          onChange={(enabled) => {
            if (enabled) {
              const preset = getCuteVoicePreset(state.selectedLanguage);
              onUpdate({
                cuteVoiceEnabled: true,
                speechRate: preset.rate,
                speechPitch: preset.pitch,
              });
            } else {
              onUpdate({ cuteVoiceEnabled: false });
            }
          }}
        />

        <ToggleRow
          icon={<AudioLines className="w-5 h-5" />}
          title="Natural Sentence Pauses"
          subtitle="Har sentence ke baad halka sa ruk kar bolegi"
          checked={naturalPause}
          theme={theme}
          onChange={(v) => onUpdate({ naturalPauseEnabled: v })}
        />

        <div className="rounded-2xl p-4 border space-y-3" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <div className="flex justify-between text-sm text-white">
            <span>Voice Speed</span>
            <span className="font-mono tabular-nums" style={{ color: theme.accent }}>{displayRate.toFixed(2)}x</span>
          </div>
          <input
            type="range"
            min={0.7}
            max={1.4}
            step={0.02}
            value={displayRate}
            onChange={(e) => onUpdate({ cuteVoiceEnabled: false, speechRate: Number(e.target.value) })}
            className="w-full accent-[#FF6A1A] cursor-pointer"
          />
          <div className="flex justify-between text-sm text-white">
            <span>Voice Pitch</span>
            <span className="font-mono tabular-nums" style={{ color: theme.accent }}>{displayPitch.toFixed(2)}</span>
          </div>
          <input
            type="range"
            min={0.8}
            max={1.35}
            step={0.02}
            value={displayPitch}
            onChange={(e) => onUpdate({ cuteVoiceEnabled: false, speechPitch: Number(e.target.value) })}
            className="w-full accent-[#FF6A1A] cursor-pointer"
          />
          <button
            type="button"
            onClick={onTestVoice}
            className="w-full py-3 rounded-xl text-sm font-bold text-white cursor-pointer"
            style={{ backgroundColor: theme.accent }}
          >
            Test Zoya Awaaz
          </button>
          <div className="grid grid-cols-2 gap-2.5 pt-1">
            <button
              type="button"
              onClick={onTestHindiCute}
              className="py-2.5 px-3 rounded-xl text-xs font-semibold text-white border border-white/15 bg-white/5 hover:bg-white/10 transition cursor-pointer"
            >
              Test Hindi Natural
            </button>
            <button
              type="button"
              onClick={onTestEnglishCute}
              className="py-2.5 px-3 rounded-xl text-xs font-semibold text-white border border-white/15 bg-white/5 hover:bg-white/10 transition cursor-pointer"
            >
              Test English Natural
            </button>
          </div>
        </div>

        {/* Optional ElevenLabs Ultra-Natural AI Voice Card */}
        <div
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="flex items-start justify-between gap-2">
            <div className="min-w-0">
              <div className="text-sm font-bold text-white">Voice - ElevenLabs key (optional)</div>
              <div className="text-xs text-white/60 mt-0.5">
                Ultra-realistic human AI voice · falls back to browser Hindi Female voice
              </div>
            </div>
            <div className="shrink-0 flex items-center gap-1.5 text-xs font-semibold pt-0.5">
              {elStatus === 'WORKING' && (
                <>
                  <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  <span className="text-emerald-400">Working</span>
                </>
              )}
              {elStatus === 'CHECKING' && (
                <>
                  <Loader2 className="w-4 h-4 text-sky-400 animate-spin" />
                  <span className="text-sky-400">Checking...</span>
                </>
              )}
              {elStatus === 'INVALID' && (
                <>
                  <AlertTriangle className="w-4 h-4 text-amber-400" />
                  <span className="text-amber-400">Not working</span>
                </>
              )}
              {elStatus === 'UNSET' && (
                <>
                  <AlertTriangle className="w-4 h-4 text-amber-400" />
                  <span className="text-amber-400">Add a key</span>
                </>
              )}
            </div>
          </div>

          <div className="relative">
            <input
              type={showElKey ? 'text' : 'password'}
              value={elKeyInput}
              onChange={(e) => setElKeyInput(e.target.value)}
              placeholder="Paste your ElevenLabs API key"
              autoComplete="off"
              spellCheck={false}
              className="w-full rounded-xl px-3.5 py-2.5 pr-11 text-sm text-white placeholder-white/40 bg-black/35 border focus:outline-none"
              style={{ borderColor: elStatus === 'WORKING' ? 'rgba(52, 211, 153, 0.5)' : theme.surfaceBorder }}
            />
            <button
              type="button"
              onClick={() => setShowElKey((v) => !v)}
              aria-label={showElKey ? 'Hide ElevenLabs key' : 'Show ElevenLabs key'}
              className="absolute right-2.5 top-1/2 -translate-y-1/2 p-1.5 text-white/55 hover:text-white cursor-pointer"
            >
              {showElKey ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
            </button>
          </div>

          <div className="flex items-center gap-2">
            <span className="text-xs text-white/55 shrink-0">Voice ID:</span>
            <input
              type="text"
              value={elVoiceIdInput}
              onChange={(e) => setElVoiceIdInput(e.target.value)}
              placeholder="21m00Tcm4TlvDq8ikWAM"
              className="flex-1 rounded-lg px-2.5 py-1.5 text-xs font-mono text-white/90 bg-black/30 border border-white/10 focus:outline-none"
            />
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={handleSaveElevenKey}
              disabled={elStatus === 'CHECKING'}
              className="flex-1 py-2.5 rounded-xl text-sm font-bold text-white cursor-pointer disabled:opacity-60"
              style={{
                background: `linear-gradient(90deg, ${theme.accent}, ${theme.glow})`,
              }}
            >
              {elStatus === 'CHECKING' ? 'Verifying...' : 'Save ElevenLabs key'}
            </button>
            {elKeyInput && (
              <button
                type="button"
                onClick={() => {
                  setElKeyInput('');
                  onUpdate({ elevenLabsApiKey: '' });
                  setElStatus('UNSET');
                  setElStatusMsg('Optional • Browser Hindi Female voice active.');
                }}
                className="px-3.5 py-2.5 rounded-xl text-xs font-semibold text-white/75 border border-white/15 bg-white/5 hover:bg-white/10 cursor-pointer"
              >
                Clear
              </button>
            )}
          </div>

          <p className={`text-xs ${elStatus === 'WORKING' ? 'text-emerald-400' : elStatus === 'INVALID' ? 'text-amber-300' : 'text-white/60'}`}>
            {elStatusMsg}
          </p>

          <a
            href="https://elevenlabs.io/app/settings/api-keys"
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center gap-1.5 text-xs font-semibold hover:underline"
            style={{ color: theme.accent }}
          >
            Get an ElevenLabs API key
            <ExternalLink className="w-3.5 h-3.5" />
          </a>
        </div>

        <ToggleRow
          icon={<Layers className="w-5 h-5" />}
          title="Floating Orb Overlay"
          subtitle="Quick-access floating Zoya button"
          checked={state.floatingOrbOverlay}
          theme={theme}
          onChange={(v) => onUpdate({ floatingOrbOverlay: v })}
        />
        <ToggleRow
          icon={<Sparkles className="w-5 h-5" />}
          title="3D Avatar Orb"
          subtitle="Animated depth and halo pulse"
          checked={state.orb3DEnabled}
          theme={theme}
          onChange={(v) => onUpdate({ orb3DEnabled: v })}
        />
      </div>
    </div>
  );
};

export const GeminiModelsScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  onBack: () => void;
  onUpdate: (patch: Partial<ZoyaPersistentSettings>) => void;
}> = ({ state, theme, onBack, onUpdate }) => {
  const models = [
    { id: 'gemini-4-hydrogen', desc: 'Gemini 4 Hydrogen · Fast + Smart' },
    { id: 'gemini-3.1-flash-lite', desc: 'Gemini 3.1 Flash Lite · Ultra-Low Latency' },
  ];

  const [apiKeyInput, setApiKeyInput] = useState(state.geminiApiKey);
  const [showKey, setShowKey] = useState(false);
  const [modelExpanded, setModelExpanded] = useState(false);
  const [keyStatus, setKeyStatus] = useState<'UNSET' | 'CHECKING' | 'WORKING' | 'INVALID'>(
    state.geminiApiKey ? 'WORKING' : 'UNSET'
  );
  const [statusMessage, setStatusMessage] = useState<string>(
    state.geminiApiKey ? 'Working • Saved on this device.' : 'No key to check.'
  );

  useEffect(() => {
    if (!apiKeyInput && state.geminiApiKey) {
      setApiKeyInput(state.geminiApiKey);
      setKeyStatus('WORKING');
      setStatusMessage('Working • Saved on this device.');
    }
  }, [state.geminiApiKey]);

  const handleSaveKey = async () => {
    const trimmed = apiKeyInput.trim();
    setApiKeyInput(trimmed);
    onUpdate({ geminiApiKey: trimmed });

    if (!trimmed) {
      setKeyStatus('UNSET');
      setStatusMessage('No key to check.');
      return;
    }

    setKeyStatus('CHECKING');
    setStatusMessage('Checking Gemini API key...');

    try {
      const res = await fetch('/api/zoya/verify-key', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ apiKey: trimmed }),
      });
      const data = await res.json();
      if (res.ok && data.ok) {
        setKeyStatus('WORKING');
        setStatusMessage(data.message || 'Working • Connected to Gemini.');
      } else {
        setKeyStatus('INVALID');
        setStatusMessage(data.error || 'Key verification failed.');
      }
    } catch {
      setKeyStatus('INVALID');
      setStatusMessage('Unable to verify key right now.');
    }
  };

  const handleClearKey = () => {
    setApiKeyInput('');
    onUpdate({ geminiApiKey: '' });
    setKeyStatus('UNSET');
    setStatusMessage('No key to check.');
  };

  const activeModelDesc = models.find((m) => m.id === state.selectedModel)?.desc ?? state.selectedModel;

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar
        title="Gemini AI & models"
        subtitle={`v4.7 · by ${state.userName || 'Suraj Boss'}`}
        onBack={onBack}
      />
      <div className="flex-1 overflow-y-auto p-4 space-y-3.5">
        <p className="text-xs text-white/65 px-0.5 leading-relaxed">
          Zoya talks and chats through your own Gemini key. Stored only on this device.
        </p>

        {/* LIA-style Gemini API Key Card */}
        <div
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="flex items-start justify-between gap-2">
            <div className="min-w-0">
              <div className="text-base font-bold text-white">Gemini API key</div>
              <div className="text-xs text-white/60 mt-0.5">
                Powers live voice & AI replies · aistudio.google.com se free key
              </div>
            </div>
            <div className="shrink-0 flex items-center gap-1.5 text-xs font-semibold pt-0.5">
              {keyStatus === 'WORKING' && (
                <>
                  <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  <span className="text-emerald-400">Working</span>
                </>
              )}
              {keyStatus === 'CHECKING' && (
                <>
                  <Loader2 className="w-4 h-4 text-sky-400 animate-spin" />
                  <span className="text-sky-400">Checking...</span>
                </>
              )}
              {keyStatus === 'INVALID' && (
                <>
                  <AlertTriangle className="w-4 h-4 text-amber-400" />
                  <span className="text-amber-400">Not working</span>
                </>
              )}
              {keyStatus === 'UNSET' && (
                <>
                  <AlertTriangle className="w-4 h-4 text-amber-400" />
                  <span className="text-amber-400">Add a key</span>
                </>
              )}
            </div>
          </div>

          <div className="relative">
            <input
              type={showKey ? 'text' : 'password'}
              value={apiKeyInput}
              onChange={(e) => setApiKeyInput(e.target.value)}
              placeholder="Paste your Gemini API key (Key yahan paste karo)"
              autoComplete="off"
              spellCheck={false}
              className="w-full rounded-2xl bg-black/35 border px-4 py-3 pr-11 text-sm text-white placeholder:text-white/40 outline-none transition-colors"
              style={{ borderColor: theme.surfaceBorder }}
            />
            <button
              type="button"
              onClick={() => setShowKey((prev) => !prev)}
              aria-label={showKey ? 'Hide API key' : 'Show API key'}
              className="absolute right-3 top-1/2 -translate-y-1/2 text-white/60 hover:text-white p-1 cursor-pointer"
            >
              {showKey ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
            </button>
          </div>

          <div className="flex items-center gap-2.5">
            <button
              type="button"
              onClick={handleSaveKey}
              disabled={keyStatus === 'CHECKING'}
              className="flex-1 py-3 rounded-full text-sm font-bold text-white shadow-lg transition-opacity disabled:opacity-60 cursor-pointer"
              style={{
                background: `linear-gradient(90deg, ${theme.accent}, ${theme.accentSecondary})`,
              }}
            >
              {keyStatus === 'CHECKING' ? 'Checking...' : 'Save Gemini key'}
            </button>
            {state.geminiApiKey && (
              <button
                type="button"
                onClick={handleClearKey}
                className="px-4 py-3 rounded-full text-xs font-semibold text-white/80 border border-white/20 hover:bg-white/5 cursor-pointer"
              >
                Clear
              </button>
            )}
          </div>

          <div
            className="text-xs font-medium"
            style={{
              color:
                keyStatus === 'WORKING'
                  ? '#4ADE80'
                  : keyStatus === 'CHECKING'
                  ? '#60A5FA'
                  : '#FBBF24',
            }}
          >
            {statusMessage}
          </div>

          <a
            href="https://aistudio.google.com/apikey"
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center gap-1.5 text-xs font-semibold hover:underline"
            style={{ color: theme.accent }}
          >
            <span>Get a free key at Google AI Studio</span>
            <ExternalLink className="w-3.5 h-3.5" />
          </a>
        </div>

        {/* Expandable Model Selector Row */}
        <button
          type="button"
          onClick={() => setModelExpanded((prev) => !prev)}
          className="w-full flex items-center gap-3 p-3.5 rounded-2xl border text-left transition-colors cursor-pointer"
          style={{
            backgroundColor: theme.surface,
            borderColor: modelExpanded ? theme.accent : theme.surfaceBorder,
          }}
        >
          <span
            className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0"
            style={{ backgroundColor: theme.accent }}
          >
            <Cpu className="w-5 h-5" />
          </span>
          <div className="flex-1 min-w-0">
            <div className="text-sm font-bold text-white truncate">Model</div>
            <div className="text-xs text-white/60 truncate">{activeModelDesc}</div>
          </div>
          {modelExpanded ? (
            <ChevronDown className="w-5 h-5 text-white/60 shrink-0" />
          ) : (
            <ChevronRight className="w-5 h-5 text-white/60 shrink-0" />
          )}
        </button>

        {modelExpanded && (
          <div className="space-y-2 pl-2">
            {models.map((m) => {
              const selected = state.selectedModel === m.id;
              return (
                <button
                  key={m.id}
                  type="button"
                  onClick={() => {
                    onUpdate({ selectedModel: m.id });
                    setModelExpanded(false);
                  }}
                  className="w-full flex items-center gap-3 p-3.5 rounded-2xl border text-left cursor-pointer"
                  style={{
                    backgroundColor: theme.surface,
                    borderColor: selected ? theme.accent : theme.surfaceBorder,
                  }}
                >
                  <div className="flex-1 min-w-0">
                    <div className="text-sm font-bold text-white truncate">{m.id}</div>
                    <div className="text-xs text-white/60 truncate">{m.desc}</div>
                  </div>
                  {selected && <CheckCircle2 className="w-5 h-5 text-emerald-400 shrink-0" />}
                </button>
              );
            })}
          </div>
        )}

        <ToggleRow
          icon={<Zap className="w-5 h-5" />}
          title="Fast mode"
          subtitle="Jaldi jawab"
          checked={state.fastMode}
          theme={theme}
          onChange={(v) => onUpdate({ fastMode: v })}
        />
      </div>
    </div>
  );
};

export const CreatorLinksScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  onBack: () => void;
  onOpenChatHistory: () => void;
  onUpdate: (patch: Partial<ZoyaPersistentSettings>) => void;
}> = ({ state, theme, onBack, onOpenChatHistory, onUpdate }) => {
  const avatar = getAvatarById(state.selectedAvatarId);
  const currentBoss = state.userName || 'Suraj Boss';
  const currentChar = state.assistantName || 'Zoya';
  const [bossDraft, setBossDraft] = useState(currentBoss);
  const [charDraft, setCharDraft] = useState(currentChar);
  const [savedFlag, setSavedFlag] = useState(false);

  useEffect(() => {
    setBossDraft(currentBoss);
  }, [currentBoss]);

  useEffect(() => {
    setCharDraft(currentChar);
  }, [currentChar]);

  const handleSaveNames = (e: React.FormEvent) => {
    e.preventDefault();
    const cleanBoss = bossDraft.trim() || 'Suraj Boss';
    const cleanChar = charDraft.trim() || 'Zoya';
    setBossDraft(cleanBoss);
    setCharDraft(cleanChar);
    onUpdate({
      userName: cleanBoss,
      assistantName: cleanChar,
    });
    setSavedFlag(true);
    window.setTimeout(() => setSavedFlag(false), 2200);
  };

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Creator Links" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-6 flex flex-col items-center">
        <div className="w-24 h-24 rounded-full overflow-hidden border-2" style={{ borderColor: theme.accent }}>
          <ZoyaAvatarImage avatar={avatar} className="w-full h-full" />
        </div>
        <h2 className="mt-3 text-xl font-bold text-white">{currentBoss}</h2>
        <p className="text-xs text-white/60">Creator · {currentChar} AI v4.7</p>

        <div className="w-full max-w-sm mt-6 space-y-2.5">
          {[
            { label: 'YouTube', color: '#E11D48', href: 'https://www.youtube.com' },
            { label: 'Instagram', color: '#D946EF', href: 'https://www.instagram.com' },
            { label: 'Telegram', color: '#0EA5E9', href: 'https://t.me' },
          ].map((btn) => (
            <a
              key={btn.label}
              href={btn.href}
              target="_blank"
              rel="noopener noreferrer"
              className="block w-full py-3 rounded-xl text-center text-sm font-bold text-white transition-opacity hover:opacity-90"
              style={{ backgroundColor: btn.color }}
            >
              {btn.label}
            </a>
          ))}
          <button
            type="button"
            onClick={() => openWhatsAppShare(`Assalamualaikum! Checking out ${currentChar} AI v4.7`)}
            className="w-full py-3 rounded-xl text-center text-sm font-bold text-white bg-emerald-500 hover:opacity-90 cursor-pointer"
          >
            WhatsApp
          </button>

          <button
            type="button"
            onClick={onOpenChatHistory}
            className="w-full mt-4 p-4 rounded-2xl border flex items-center gap-3 text-left cursor-pointer"
            style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
          >
            <span className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0" style={{ backgroundColor: theme.accent }}>
              <ShieldCheck className="w-5 h-5" />
            </span>
            <div>
              <div className="text-sm font-bold text-white">License Active · Pro Edition</div>
              <div className="text-xs text-white/60">Tap to open Chat History ({state.chatMessages.length} msgs)</div>
            </div>
          </button>

          {/* Boss & Character Name Customization Card */}
          <form
            onSubmit={handleSaveNames}
            className="w-full mt-3 p-4 rounded-2xl border space-y-3"
            style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
          >
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2.5 min-w-0">
                <span
                  className="w-9 h-9 rounded-xl flex items-center justify-center text-white shrink-0"
                  style={{ backgroundColor: theme.accent }}
                >
                  <UserCheck className="w-4 h-4" />
                </span>
                <div className="min-w-0">
                  <div className="text-sm font-bold text-white">Name Settings</div>
                  <div className="text-[11px] text-white/60">Boss aur Character ka naam badlein</div>
                </div>
              </div>
              {savedFlag && (
                <span className="inline-flex items-center gap-1 text-xs font-semibold text-emerald-400 shrink-0">
                  <CheckCircle2 className="w-3.5 h-3.5" />
                  Saved
                </span>
              )}
            </div>

            <div className="space-y-2.5">
              <div>
                <label className="block text-xs font-semibold text-white/75 mb-1">
                  Boss Name (Aapka Naam)
                </label>
                <input
                  type="text"
                  value={bossDraft}
                  onChange={(e) => setBossDraft(e.target.value)}
                  placeholder="Suraj Boss"
                  maxLength={40}
                  className="w-full rounded-xl bg-black/35 border px-3.5 py-2.5 text-sm text-white placeholder:text-white/40 outline-none focus:border-white/40"
                  style={{ borderColor: theme.surfaceBorder }}
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-white/75 mb-1">
                  Character Name (AI Naam)
                </label>
                <input
                  type="text"
                  value={charDraft}
                  onChange={(e) => setCharDraft(e.target.value)}
                  placeholder="Zoya"
                  maxLength={40}
                  className="w-full rounded-xl bg-black/35 border px-3.5 py-2.5 text-sm text-white placeholder:text-white/40 outline-none focus:border-white/40"
                  style={{ borderColor: theme.surfaceBorder }}
                />
              </div>
            </div>

            <div className="flex items-center gap-2 pt-0.5">
              <button
                type="submit"
                className="flex-1 py-2.5 rounded-xl text-sm font-bold text-white cursor-pointer transition-opacity hover:opacity-95"
                style={{
                  background: `linear-gradient(90deg, ${theme.accent}, ${theme.glow})`,
                }}
              >
                Save Names
              </button>
              <button
                type="button"
                onClick={() => {
                  setBossDraft('Suraj Boss');
                  setCharDraft('Zoya');
                  onUpdate({ userName: 'Suraj Boss', assistantName: 'Zoya' });
                  setSavedFlag(true);
                  window.setTimeout(() => setSavedFlag(false), 2200);
                }}
                className="px-3.5 py-2.5 rounded-xl text-xs font-semibold text-white/75 border border-white/15 bg-white/5 hover:bg-white/10 cursor-pointer"
              >
                Reset
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
};
