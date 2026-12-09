import React, { useEffect, useRef, useState } from 'react';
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
  Clock,
  Contact,
  Cpu,
  Download,
  ExternalLink,
  Eye,
  EyeOff,
  Film,
  Flame,
  Heart,
  HeartPulse,
  Layers,
  Loader2,
  Lock,
  MapPin,
  MessageSquare,
  Mic,
  Moon,
  MousePointerClick,
  Music,
  Paintbrush,
  Palette,
  Pause,
  Phone,
  PhoneOff,
  Play,
  Plus,
  RotateCcw,
  ScanEye,
  Send,
  Shield,
  ShieldCheck,
  SkipBack,
  SkipForward,
  Smile,
  Snowflake,
  Sparkles,
  Sun,
  Thermometer,
  Timer,
  Trash2,
  UserCheck,
  Volume2,
  VolumeX,
  WifiOff,
  X,
  Youtube,
  Zap,
} from 'lucide-react';
import {
  EDGE_COLOR_PRESETS,
  ZOYA_AVATARS,
  ZOYA_GEMINI_VOICES,
  ZOYA_MOODS,
  ZOYA_PERMISSIONS,
  ZOYA_THEMES,
  ZOYA_VOICE_PERSONALITIES,
  ZOYA_VOICE_TONES,
  getAvatarById,
  getMoodById,
} from '../data/zoyaCatalogs';
import type {
  AppScreen,
  AutoReplyRule,
  DeviceHardwareState,
  EdgeStyle,
  TalkLanguage,
  ZoyaPersistentSettings,
  ZoyaTheme,
} from '../data/zoyaTypes';
import {
  AUTO_CARE_BREAK_LOCK_TEXT,
  HIDE_SOS_PREVIEW_NOTICE,
  PHONE_LOCK_PREVIEW_NOTICE,
  PLAY_STORE_PREVIEW_NOTICE,
  PREVIEW_COOLER_APPS,
  SCREEN_DEMO_SCENES,
  buildDownloadStatusReply,
  buildScreenPageTextReply,
  buildScreenScanSummary,
  estimateBatteryDoctorInfo,
  formatNaturalReminder,
  getAutoCarePersonaSpeech,
  getCuteVoicePreset,
  isNightCareWindow,
  listIndianFemaleBrowserVoices,
  openWhatsAppShare,
  playCameraCountdownBeep,
  playCameraShutterClick,
  requestBrowserPermissionDetailed,
  type CapturedScreenshotItem,
  type DownloadTrackerState,
  type PlayStoreDownloadState,
  type ScreenScanContext,
  type ScreenSceneType,
  type SosDispatchState,
  type YouTubeQueueItem,
} from '../services/zoyaAudioAndDevice';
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
  isOfflineMode: boolean;
  onBack: () => void;
  onNavigate: (screen: AppScreen) => void;
  onToggleScreenPermission: (enabled: boolean) => void;
  onUpdate: (patch: Partial<ZoyaPersistentSettings>) => void;
  onUpdateHw: (patch: Partial<DeviceHardwareState>) => void;
  onClearHistory: () => void;
  onTriggerMood?: (moodKey: 'udaas' | 'gussa' | 'neend' | 'bore') => string;
  onActivatePreviewVoice?: () => void;
}> = ({
  state,
  theme,
  isOfflineMode,
  onBack,
  onNavigate,
  onToggleScreenPermission,
  onUpdate,
  onUpdateHw,
  onClearHistory,
  onTriggerMood,
  onActivatePreviewVoice,
}) => {
  const allowedCount = ZOYA_PERMISSIONS.filter((p) => state.permissionGrantedMap[p.id]).length;
  const activeMood = getMoodById(state.selectedMoodId);
  const kbUsed = Math.round((state.memories.reduce((a, m) => a + m.fact.length, 0) + 280) / 25) + 8;
  const [historyClearedConfirm, setHistoryClearedConfirm] = useState(false);
  const [moodCardOpen, setMoodCardOpen] = useState(false);
  const [moodCardReply, setMoodCardReply] = useState<string | null>(null);
  const [selectedQuickMood, setSelectedQuickMood] = useState<'udaas' | 'gussa' | 'neend' | 'bore' | null>(null);

  const entries: Array<{ title: string; subtitle: string; icon: React.ReactNode; target: AppScreen }> = [
    {
      title: 'Screen Scanner & Download Tracker',
      subtitle: state.screenPermissionEnabled ? 'Permission ON · Screen scan, screenshot, download' : 'Permission OFF · Tap to open scanner',
      icon: <ScanEye className="w-5 h-5" />,
      target: 'SCREEN_SCANNER',
    },
    {
      title: 'Zoya Touch Control',
      subtitle: state.touchControlEnabled ? 'ON · Voice se Tap, Pointer & Type' : 'OFF · Tap to allow Accessibility Touch Control',
      icon: <MousePointerClick className="w-5 h-5" />,
      target: 'TOUCH_CONTROL',
    },
    { title: 'Voice se Unlock / Lock', subtitle: 'PIN/pattern, secret word', icon: <Lock className="w-5 h-5" />, target: 'VOICE_LOCK' },
    { title: 'Call Assistant (v5.0)', subtitle: 'Real call naam + utha lo / kaat do', icon: <Phone className="w-5 h-5" />, target: 'CALL_ASSISTANT' },
    { title: 'Reminders (v4.7)', subtitle: `"8 baje yaad dilana" · ${state.reminders.length} items`, icon: <AlarmClock className="w-5 h-5" />, target: 'REMINDERS' },
    { title: 'Good Morning Briefing', subtitle: 'roz subah Zoya ki awaaz', icon: <Sun className="w-5 h-5" />, target: 'GOOD_MORNING' },
    {
      title: 'Awaaz, Speed & Overlay',
      subtitle: (state.geminiTtsEnabled ?? true)
        ? `Preview Wali Voice (Gemini + Hindi Female Best) · ${state.speechRate.toFixed(2)}x · Pitch ${state.speechPitch.toFixed(2)}`
        : `Google Hindi India Female Best Quality · ${state.speechRate.toFixed(2)}x · Pitch ${state.speechPitch.toFixed(2)}`,
      icon: <AudioLines className="w-5 h-5" />,
      target: 'VOICE_SPEED_OVERLAY',
    },
    { title: 'Persona & Mood', subtitle: `27 moods · ${activeMood.name}`, icon: <Heart className="w-5 h-5" />, target: 'PERSONA_MOOD' },
    { title: 'Themes (UI)', subtitle: `32 themes · ${theme.name}`, icon: <Palette className="w-5 h-5" />, target: 'THEMES' },
    { title: 'Avatar, 3D & Overlays', subtitle: '6 avatars, 3D, overlays', icon: <Smile className="w-5 h-5" />, target: 'AVATAR_3D' },
    { title: 'Edge Lighting Studio', subtitle: `5 styles · ${state.edgeStyle}`, icon: <Sparkles className="w-5 h-5" />, target: 'EDGE_LIGHTING' },
    { title: 'Message Announcer', subtitle: 'Zoya message padhti hai', icon: <BellRing className="w-5 h-5" />, target: 'MESSAGE_ANNOUNCER' },
    {
      title: 'Battery Doctor & Announcer',
      subtitle: state.batteryTargetLevels.length > 0
        ? `% + backup time · Targets: ${state.batteryTargetLevels.map((t) => `${t}%`).join(', ')}`
        : '% + kitni der chalegi + draining apps',
      icon: <BatteryCharging className="w-5 h-5" />,
      target: 'BATTERY_ANNOUNCER',
    },
    {
      title: 'Phone Cooler',
      subtitle: 'Faltu apps band karo & phone thanda karo',
      icon: <Snowflake className="w-5 h-5" />,
      target: 'PHONE_COOLER',
    },
    {
      title: 'Auto Care Mission',
      subtitle: `${state.autoCareEnabled ? 'ON' : 'OFF'} · ${state.autoCareThresholdMinutes}m break + Night 11PM`,
      icon: <HeartPulse className="w-5 h-5" />,
      target: 'AUTO_CARE',
    },
    { title: 'Touch Guard (anti-theft)', subtitle: 'phone chhuye to alarm', icon: <Shield className="w-5 h-5" />, target: 'TOUCH_GUARD' },
    { title: 'Auto Reply', subtitle: 'WhatsApp, Telegram, Instagram, SMS', icon: <MessageSquare className="w-5 h-5" />, target: 'AUTO_REPLY' },
    { title: 'Whiteboard', subtitle: 'Drawing + AI drawing', icon: <Paintbrush className="w-5 h-5" />, target: 'WHITEBOARD' },
    { title: 'Permissions', subtitle: `${allowedCount}/${ZOYA_PERMISSIONS.length} allowed`, icon: <ShieldCheck className="w-5 h-5" />, target: 'PERMISSIONS' },
    {
      title: 'Gemini AI & models',
      subtitle: `${state.selectedModel} · Free Offline + Selectable Models`,
      icon: <Cpu className="w-5 h-5" />,
      target: 'GEMINI_MODELS',
    },
    { title: 'Memory', subtitle: `${kbUsed} KB / 20 MB`, icon: <Brain className="w-5 h-5" />, target: 'MEMORY' },
    { title: 'Creator Links & License', subtitle: 'Suraj Boss · YouTube, IG, WA', icon: <UserCheck className="w-5 h-5" />, target: 'CREATOR_LINKS' },
  ];

  const isDark = state.hardwareState.darkMode;

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Settings" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-2.5">
        {/* Core Quick Settings Card */}
        <div
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: theme.surface, borderColor: `${theme.accent}66` }}
        >
          <div className="flex items-center justify-between">
            <span className="text-xs font-extrabold uppercase tracking-wider text-white/80">
              Zoya Settings
            </span>
            <span className="text-[11px] font-bold text-emerald-400">
              Zoya Ready Hai Boss
            </span>
          </div>

          {/* 0. Preview Wali Voice (Cute Awaaz) */}
          <ToggleRow
            icon={<Volume2 className="w-5 h-5" />}
            title="Preview Wali Voice (Cute Awaaz)"
            subtitle={(state.geminiTtsEnabled ?? true)
              ? `Gemini Cloud TTS (Achernar) + Hindi Female Best · ${state.speechRate.toFixed(2)}x · Pitch ${state.speechPitch.toFixed(2)}`
              : `Google Hindi India Female Best Quality · ${state.speechRate.toFixed(2)}x · Pitch ${state.speechPitch.toFixed(2)}`}
            checked={state.geminiTtsEnabled ?? true}
            theme={theme}
            onChange={(next) =>
              onUpdate({
                geminiTtsEnabled: next,
                cuteVoiceEnabled: true,
                systemVoiceHindiEnabled: false,
                speechRate: 0.9,
                speechPitch: 1.08,
                geminiVoiceName: 'Achernar',
                naturalPauseEnabled: true,
              })
            }
          />

          <button
            type="button"
            onClick={() => {
              if (onActivatePreviewVoice) {
                onActivatePreviewVoice();
              } else {
                onUpdate({
                  geminiTtsEnabled: true,
                  cuteVoiceEnabled: true,
                  systemVoiceHindiEnabled: false,
                  naturalPauseEnabled: true,
                  geminiVoiceName: 'Achernar',
                  preferredTtsVoiceName: '',
                  speechRate: 0.9,
                  speechPitch: 1.08,
                });
              }
            }}
            className="w-full py-2.5 px-3.5 rounded-xl text-xs font-bold text-white flex items-center justify-center gap-2 cursor-pointer transition hover:opacity-95"
            style={{ backgroundColor: theme.accent }}
          >
            <Sparkles className="w-4 h-4" />
            <span>Preview Wali Voice Lagao ✨</span>
          </button>

          {/* 1. Google TTS Hindi Female Best Quality (Auto Backup, Kadak System TTS Permanently OFF) */}
          <button
            type="button"
            onClick={() => onNavigate('VOICE_SPEED_OVERLAY')}
            className="w-full flex items-center gap-3 p-3.5 rounded-2xl border text-left transition cursor-pointer hover:bg-white/[0.04]"
            style={{ backgroundColor: 'rgba(255,255,255,0.03)', borderColor: theme.surfaceBorder }}
          >
            <span className="text-white/80 shrink-0"><AudioLines className="w-5 h-5" /></span>
            <div className="min-w-0 flex-1">
              <div className="text-sm font-semibold text-white">Google TTS • Hindi India Female Best Quality</div>
              <div className="text-xs text-white/60">Auto Offline Backup · Kadak System TTS OFF ✓</div>
            </div>
            <ChevronRight className="w-4 h-4 text-white/40 shrink-0" />
          </button>

          {/* 2. Language: Hindi / English */}
          <div
            className="rounded-2xl p-3.5 border space-y-2"
            style={{ backgroundColor: 'rgba(255,255,255,0.03)', borderColor: theme.surfaceBorder }}
          >
            <div className="flex items-center justify-between">
              <span className="text-sm font-semibold text-white">Language</span>
              <span className="text-xs text-white/60">Hindi / English</span>
            </div>
            <div className="grid grid-cols-2 gap-2">
              {(['Hindi', 'English'] as TalkLanguage[]).map((lang) => {
                const selected = state.selectedLanguage === lang;
                return (
                  <button
                    key={lang}
                    type="button"
                    onClick={() => onUpdate({ selectedLanguage: lang })}
                    className="py-2 rounded-xl text-xs font-bold text-white border transition-colors cursor-pointer"
                    style={{
                      backgroundColor: selected ? theme.accent : 'rgba(255,255,255,0.06)',
                      borderColor: selected ? theme.accent : theme.surfaceBorder,
                    }}
                  >
                    {lang}
                  </button>
                );
              })}
            </div>
          </div>

          {/* 3. Always Listening: ON / OFF */}
          <ToggleRow
            icon={<Mic className="w-5 h-5" />}
            title="Always Listening"
            subtitle={state.alwaysListeningEnabled ? 'Always Listening: ON' : 'Always Listening: OFF'}
            checked={state.alwaysListeningEnabled}
            theme={theme}
            onChange={(next) => onUpdate({ alwaysListeningEnabled: next, wakeWordEnabled: next })}
          />

          {/* 3b. iPhone Siri Mode (Hey Siri ON) */}
          <ToggleRow
            icon={<AudioLines className="w-5 h-5" />}
            title={`iPhone Siri Mode (Hey Siri ${state.wakeWordEnabled ? 'ON' : 'OFF'})`}
            subtitle='"Hey Siri" bolte hi Beep baje aur silent sune, har screen pe ready rahe'
            checked={state.wakeWordEnabled}
            theme={theme}
            onChange={(next) =>
              onUpdate({
                wakeWordEnabled: next,
                alwaysListeningEnabled: next,
                floatingOrbOverlay: next ? true : state.floatingOrbOverlay,
              })
            }
          />

          {/* 4. Theme: Dark / Light */}
          <div
            className="rounded-2xl p-3.5 border space-y-2"
            style={{ backgroundColor: 'rgba(255,255,255,0.03)', borderColor: theme.surfaceBorder }}
          >
            <div className="flex items-center justify-between">
              <span className="text-sm font-semibold text-white">Theme: Dark / Light</span>
              <span className="text-xs text-white/60">{isDark ? 'Dark' : 'Light'}</span>
            </div>
            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                onClick={() => onUpdateHw({ darkMode: true })}
                className="py-2 rounded-xl text-xs font-bold text-white border flex items-center justify-center gap-1.5 transition-colors cursor-pointer"
                style={{
                  backgroundColor: isDark ? theme.accent : 'rgba(255,255,255,0.06)',
                  borderColor: isDark ? theme.accent : theme.surfaceBorder,
                }}
              >
                <Moon className="w-3.5 h-3.5" /> Dark
              </button>
              <button
                type="button"
                onClick={() => onUpdateHw({ darkMode: false })}
                className="py-2 rounded-xl text-xs font-bold text-white border flex items-center justify-center gap-1.5 transition-colors cursor-pointer"
                style={{
                  backgroundColor: !isDark ? theme.accent : 'rgba(255,255,255,0.06)',
                  borderColor: !isDark ? theme.accent : theme.surfaceBorder,
                }}
              >
                <Sun className="w-3.5 h-3.5" /> Light
              </button>
            </div>
          </div>

          {/* 5. Offline Mode: ON / OFF */}
          <ToggleRow
            icon={<WifiOff className="w-5 h-5" />}
            title="Offline Mode: ON"
            subtitle={isOfflineMode ? 'Offline FULL Mode ON — Bina net sab chalega' : 'Online Mode — Tap karke Offline ON karein'}
            checked={Boolean(state.offlineModeDemo)}
            theme={theme}
            onChange={(next) => onUpdate({ offlineModeDemo: next })}
          />

          {/* 6. History Clear: Saari History Mitao */}
          <button
            type="button"
            onClick={() => {
              onClearHistory();
              setHistoryClearedConfirm(true);
              window.setTimeout(() => setHistoryClearedConfirm(false), 2500);
            }}
            className="w-full py-3 px-4 rounded-xl text-xs font-extrabold text-white bg-red-600/85 hover:bg-red-600 border border-red-400/50 flex items-center justify-center gap-2 transition-colors cursor-pointer"
          >
            <Trash2 className="w-4 h-4" />
            {historyClearedConfirm ? 'Saari History Mita Di Hai ✓' : 'Saari History Mitao'}
          </button>

          {/* 7. About: Zoya - Banayi Suraj Ne */}
          <div
            className="rounded-xl px-3.5 py-2.5 border flex items-center justify-between"
            style={{ backgroundColor: 'rgba(255,255,255,0.04)', borderColor: theme.surfaceBorder }}
          >
            <span className="text-xs font-semibold text-white/70">About</span>
            <span className="text-xs font-extrabold text-white">Zoya - Banayi Suraj Ne</span>
          </div>
        </div>

        {/* Mood - Kaisa Lag Raha Hai? */}
        <div
          className="rounded-2xl p-3.5 border space-y-3"
          style={{
            backgroundColor: theme.surface,
            borderColor: moodCardOpen ? `${theme.accent}99` : theme.surfaceBorder,
          }}
        >
          <button
            type="button"
            onClick={() => setMoodCardOpen((prev) => !prev)}
            className="w-full flex items-center gap-3 text-left cursor-pointer"
          >
            <span
              className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0"
              style={{ backgroundColor: theme.accent }}
            >
              <Heart className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <div className="text-sm font-bold text-white truncate">Mood - Kaisa Lag Raha Hai?</div>
              <div className="text-xs text-white/60 truncate">
                {moodCardOpen ? 'Apna mood chuno Boss, Zoya saath hai ❤️' : 'Click karo: Udaas / Gussa / Neend / Bore'}
              </div>
            </div>
            <ChevronDown
              className={`w-5 h-5 text-white/60 shrink-0 transition-transform ${moodCardOpen ? 'rotate-180' : ''}`}
            />
          </button>

          {moodCardOpen && (
            <div className="space-y-2.5 pt-1">
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
                {(
                  [
                    { key: 'udaas', label: 'Udaas', emoji: '😔', color: '#EC4899' },
                    { key: 'gussa', label: 'Gussa', emoji: '😤', color: '#F97316' },
                    { key: 'neend', label: 'Neend', emoji: '😴', color: '#6366F1' },
                    { key: 'bore', label: 'Bore', emoji: '🥱', color: '#10B981' },
                  ] as const
                ).map((item) => {
                  const active = selectedQuickMood === item.key;
                  return (
                    <button
                      key={item.key}
                      type="button"
                      onClick={() => {
                        setSelectedQuickMood(item.key);
                        const reply = onTriggerMood?.(item.key) ?? null;
                        if (reply) setMoodCardReply(reply);
                      }}
                      className="py-2.5 px-3 rounded-xl border text-xs font-extrabold text-white flex items-center justify-center gap-1.5 transition-all cursor-pointer active:scale-95"
                      style={{
                        backgroundColor: active ? item.color : `${item.color}28`,
                        borderColor: active ? item.color : `${item.color}66`,
                      }}
                    >
                      <span>{item.emoji}</span>
                      <span>{item.label}</span>
                    </button>
                  );
                })}
              </div>

              {moodCardReply && (
                <div
                  className="rounded-xl p-3 border text-xs leading-relaxed text-white/95"
                  style={{
                    backgroundColor: 'rgba(255,255,255,0.06)',
                    borderColor: `${theme.accent}55`,
                  }}
                >
                  <span className="font-bold text-pink-300">Zoya: </span>
                  {moodCardReply}
                </div>
              )}
            </div>
          )}
        </div>

        <div
          className="rounded-2xl p-4 border space-y-2.5"
          style={{
            backgroundColor: state.screenPermissionEnabled ? 'rgba(14, 58, 38, 0.72)' : theme.surface,
            borderColor: state.screenPermissionEnabled ? 'rgba(16, 185, 129, 0.55)' : theme.accent,
          }}
        >
          <div className="flex items-center gap-3">
            <span
              className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0"
              style={{ backgroundColor: state.screenPermissionEnabled ? '#10B981' : theme.accent }}
            >
              <ScanEye className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <div className="text-sm font-bold text-white">Screen Dekhne Ki Permission</div>
              <div className="text-xs text-white/65">
                {state.screenPermissionEnabled
                  ? 'Permission ON hai — Zoya ab Screen Scan, Text Read & Screenshot kar sakti hai'
                  : 'Boss, Permission de do? Permission ON hogi tabhi Zoya Screen dekh payegi'}
              </div>
            </div>
          </div>
          <button
            type="button"
            onClick={() => onToggleScreenPermission(!state.screenPermissionEnabled)}
            className="w-full py-2.5 px-4 rounded-xl text-xs font-extrabold text-white transition-all cursor-pointer"
            style={{
              backgroundColor: state.screenPermissionEnabled ? '#10B981' : theme.accent,
            }}
          >
            {state.screenPermissionEnabled
              ? 'Screen Dekhne Ki Permission ON Hai ✅ (Tap to Turn OFF)'
              : 'Screen Dekhne Ki Permission ON Karo'}
          </button>
        </div>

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
  onAskPermissionSpeech?: (msg: string) => void;
}> = ({ state, theme, onBack, onUpdatePerm, onAskPermissionSpeech }) => {
  const [permHint, setPermHint] = useState<string | null>(null);
  const [pendingPermAsk, setPendingPermAsk] = useState<{
    id: string;
    title: string;
    subtitle: string;
    browserApi?: 'microphone' | 'camera' | 'notifications';
  } | null>(null);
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
      case 'media_storage': return <Music className="w-5 h-5" />;
      case 'screen_scanner': return <ScanEye className="w-5 h-5" />;
      case 'touch_control': return <MousePointerClick className="w-5 h-5" />;
      default: return <ShieldCheck className="w-5 h-5" />;
    }
  };

  const executePermGrant = async (
    id: string,
    browserApi?: 'microphone' | 'camera' | 'notifications'
  ) => {
    if (browserApi) {
      const res = await requestBrowserPermissionDetailed(browserApi);
      onUpdatePerm(id, res.granted);
      setPermHint(res.note ?? null);
    } else {
      onUpdatePerm(id, !state.permissionGrantedMap[id]);
      setPermHint(null);
    }
  };

  const handleTap = (
    id: string,
    title: string,
    subtitle: string,
    browserApi?: 'microphone' | 'camera' | 'notifications'
  ) => {
    const granted = Boolean(state.permissionGrantedMap[id]);
    if (granted) {
      void executePermGrant(id, browserApi);
      return;
    }
    onAskPermissionSpeech?.('Boss, Permission de do?');
    setPendingPermAsk({ id, title, subtitle, browserApi });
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
          {allOk
            ? `${ZOYA_PERMISSIONS.length}/${ZOYA_PERMISSIONS.length} allowed · sab theek`
            : `Boss, Permission de do? (${allowedCount}/${ZOYA_PERMISSIONS.length} allowed)`}
        </div>

        {permHint && (
          <div
            className="rounded-2xl px-4 py-2.5 text-xs text-white/90 border"
            style={{ backgroundColor: `${theme.accent}22`, borderColor: `${theme.accent}66` }}
          >
            {permHint}
          </div>
        )}

        {ZOYA_PERMISSIONS.map((perm) => {
          const granted = Boolean(state.permissionGrantedMap[perm.id]);
          return (
            <button
              key={perm.id}
              type="button"
              onClick={() => handleTap(perm.id, perm.title, perm.subtitle, perm.browserApi)}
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

      {pendingPermAsk && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/75 backdrop-blur-sm">
          <div
            className="w-full max-w-sm rounded-3xl border p-5 space-y-3 shadow-2xl"
            style={{ backgroundColor: theme.bgMid, borderColor: theme.accent }}
          >
            <div className="flex items-center gap-2.5">
              <span
                className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0"
                style={{ backgroundColor: theme.accent }}
              >
                {iconFor(pendingPermAsk.id)}
              </span>
              <div>
                <div className="text-sm font-extrabold text-white">Boss, Permission de do?</div>
                <div className="text-xs text-white/70">{pendingPermAsk.title}</div>
              </div>
            </div>
            <p className="text-xs text-white/80 leading-relaxed">
              {pendingPermAsk.subtitle} — Allow karne par Zoya ye kaam turant kar payegi.
            </p>
            <div className="flex items-center gap-2 pt-1">
              <button
                type="button"
                onClick={() => {
                  const item = pendingPermAsk;
                  setPendingPermAsk(null);
                  void executePermGrant(item.id, item.browserApi);
                }}
                className="flex-1 py-2.5 rounded-xl text-xs font-bold text-white cursor-pointer"
                style={{ backgroundColor: theme.accent }}
              >
                Haan, Allow Karo
              </button>
              <button
                type="button"
                onClick={() => setPendingPermAsk(null)}
                className="px-4 py-2.5 rounded-xl text-xs font-semibold text-white/80 bg-white/10 hover:bg-white/15 cursor-pointer"
              >
                Abhi Nahi
              </button>
            </div>
          </div>
        </div>
      )}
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
  onToggleSiriMode?: (val: boolean) => void;
}> = ({ state, theme, onBack, onSelectAvatar, onToggle3D: _onToggle3D, onToggleFloating, onToggleSiriMode }) => {
  const active = getAvatarById(state.selectedAvatarId);
  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Avatar & Riya Floating Dock" subtitle="6 avatars · Siri Mode · Riya Overlay" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-5">
        <div className="flex flex-col items-center py-2">
          <div className="w-36 h-36 rounded-[30px] overflow-hidden border-4 shadow-xl" style={{ borderColor: theme.accent }}>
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
                  className="w-16 h-16 rounded-2xl overflow-hidden border-2 transition-transform"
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
          {onToggleSiriMode && (
            <ToggleRow
              icon={<AudioLines className="w-5 h-5" />}
              title="iPhone Siri Mode (Hey Siri)"
              subtitle="Wake beep + silent far-field mic across screens"
              checked={state.wakeWordEnabled}
              theme={theme}
              onChange={onToggleSiriMode}
            />
          )}
          <ToggleRow
            icon={<Layers className="w-5 h-5" />}
            title="Riya Floating Overlay"
            subtitle="Compact floating icon to talk or type without leaving any screen"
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
  selectedLogId?: string | null;
  theme: ZoyaTheme;
  onBack: () => void;
  onToggleArm: () => void;
  onTriggerTest: () => void;
  onSelectLog?: (id: string | null) => void;
  onDeleteLog?: (id: string) => void;
}> = ({
  armed,
  logs,
  selectedLogId,
  theme,
  onBack,
  onToggleArm,
  onTriggerTest,
  onSelectLog,
  onDeleteLog,
}) => {
  const [internalSelectedId, setInternalSelectedId] = useState<string | null>(null);
  const activeId = selectedLogId !== undefined ? selectedLogId : internalSelectedId;
  const setActiveId = (id: string | null) => {
    if (onSelectLog) onSelectLog(id);
    else setInternalSelectedId(id);
  };
  const selectedLog = logs.find((l) => l.id === activeId) ?? null;

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar
        title="Touch Guard (anti-theft)"
        subtitle='"Mere phone ka dhyan rakhna" · Silent Front Photo + Gallery'
        onBack={onBack}
      />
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
          <p className="text-xs text-white/65 mt-1 max-w-sm">
            Phone hile (Accel &gt; 3.0) ya Screen ON ho toh front camera chupchap photo khinch kar DCIM/Zoya Guard me save karta hai.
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
              Test Siren + Photo
            </button>
          </div>
        </div>

        {logs.length === 0 ? (
          <div className="rounded-2xl p-4 border-2 border-emerald-500/70 bg-emerald-950/45 flex items-center gap-3.5">
            <span className="w-12 h-12 rounded-full bg-emerald-500/20 flex items-center justify-center text-emerald-400 shrink-0">
              <CheckCircle2 className="w-7 h-7" />
            </span>
            <div className="min-w-0">
              <div className="text-sm font-bold text-emerald-300">No Intruder Found - Phone Safe</div>
              <div className="text-xs text-white/75 mt-0.5">
                Aapke jaane ke baad kisi ne aapke phone ko touch nahi kiya.
              </div>
            </div>
          </div>
        ) : (
          <button
            type="button"
            onClick={() => setActiveId(logs[0].id)}
            className="w-full text-left rounded-2xl p-4 border-2 border-red-500/70 bg-red-950/45 hover:bg-red-950/60 transition cursor-pointer"
          >
            <div className="flex items-center gap-2 text-xs font-bold text-red-200 mb-2.5">
              <AlertTriangle className="w-4 h-4 text-red-400" />
              Latest Intruder Alert · Tap photo to zoom
            </div>
            <div className="flex items-center gap-3">
              <div className="w-18 h-18 rounded-xl bg-black/50 border border-white/20 overflow-hidden flex items-center justify-center shrink-0">
                {logs[0].photoDataUrl ? (
                  <img
                    src={logs[0].photoDataUrl}
                    alt="Latest Intruder"
                    className="w-full h-full object-cover"
                  />
                ) : (
                  <Camera className="w-6 h-6 text-white/50" />
                )}
              </div>
              <div className="min-w-0 flex-1">
                <div className="text-sm font-bold text-white truncate">{logs[0].detail}</div>
                <div className="text-xs text-white/80 mt-0.5">
                  {new Date(logs[0].timestamp).toLocaleDateString()} · {new Date(logs[0].timestamp).toLocaleTimeString()}
                </div>
                <div className="text-xs font-semibold text-red-300 mt-0.5">
                  Speed: {logs[0].gForce.toFixed(1)} m/s² · {logs[0].triggerSource || 'Motion'}
                </div>
                <div className="text-[11px] text-emerald-300 mt-0.5">
                  Saved in {logs[0].galleryAlbum || 'DCIM/Zoya Guard'}
                </div>
              </div>
            </div>
          </button>
        )}

        <h3 className="text-xs font-semibold text-white/70">Intruder Log ({logs.length})</h3>
        {logs.length === 0 ? (
          <div
            className="rounded-2xl p-4 border text-sm text-white/55"
            style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
          >
            Abhi tak koi intruder event record nahi hua.
          </div>
        ) : (
          <div className="space-y-2">
            {logs.map((l) => (
              <div
                key={l.id}
                onClick={() => setActiveId(l.id)}
                className="rounded-2xl p-3.5 border flex items-center gap-3 cursor-pointer hover:border-white/30 transition"
                style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
              >
                <div className="w-14 h-14 rounded-xl bg-red-500/20 border border-white/15 overflow-hidden flex items-center justify-center text-white shrink-0">
                  {l.photoDataUrl ? (
                    <img src={l.photoDataUrl} alt="Intruder" className="w-full h-full object-cover" />
                  ) : (
                    <AlertTriangle className="w-5 h-5 text-red-400" />
                  )}
                </div>
                <div className="min-w-0 flex-1">
                  <div className="text-sm font-semibold text-white truncate">{l.detail}</div>
                  <div className="text-xs text-white/75 font-mono tabular-nums">
                    {new Date(l.timestamp).toLocaleDateString()} · {new Date(l.timestamp).toLocaleTimeString()}
                  </div>
                  <div className="text-xs text-white/55 font-mono tabular-nums">
                    Speed {l.gForce.toFixed(1)} m/s² · {l.triggerSource || 'Motion'}
                  </div>
                </div>
                {onDeleteLog && (
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onDeleteLog(l.id);
                    }}
                    aria-label="Delete log"
                    className="p-2 rounded-lg text-white/50 hover:text-red-300 hover:bg-white/10 cursor-pointer"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                )}
              </div>
            ))}
          </div>
        )}
      </div>

      {selectedLog && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm"
          onClick={() => setActiveId(null)}
        >
          <div
            className="w-full max-w-md rounded-3xl border border-red-500/60 bg-[#140B10] p-4 space-y-3"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="text-base font-bold text-white">Intruder Capture Details</div>
            <div className="w-full h-72 rounded-2xl bg-black overflow-hidden flex items-center justify-center">
              {selectedLog.photoDataUrl ? (
                <img
                  src={selectedLog.photoDataUrl}
                  alt="Full Intruder Capture"
                  className="w-full h-full object-contain"
                />
              ) : (
                <div className="text-center text-xs text-white/60 px-4">
                  <Camera className="w-10 h-10 mx-auto mb-2 text-white/40" />
                  Camera permission na milne se photo capture nahi hui.
                </div>
              )}
            </div>
            <div className="space-y-1 text-xs">
              <div className="font-semibold text-white text-sm">{selectedLog.detail}</div>
              <div className="text-white/80">
                Date: {new Date(selectedLog.timestamp).toLocaleDateString()} · Time:{' '}
                {new Date(selectedLog.timestamp).toLocaleTimeString()}
              </div>
              <div className="text-red-300 font-semibold">
                Speed: {selectedLog.gForce.toFixed(1)} m/s² · Trigger: {selectedLog.triggerSource || 'Motion'}
              </div>
              <div className="text-emerald-300">
                Gallery Album: {selectedLog.galleryAlbum || 'DCIM/Zoya Guard'}
              </div>
            </div>
            <div className="flex items-center gap-2 pt-1">
              {onDeleteLog && (
                <button
                  type="button"
                  onClick={() => {
                    onDeleteLog(selectedLog.id);
                    setActiveId(null);
                  }}
                  className="flex-1 py-2.5 rounded-xl text-sm font-semibold text-red-200 bg-red-500/20 hover:bg-red-500/30 cursor-pointer"
                >
                  Delete
                </button>
              )}
              <button
                type="button"
                onClick={() => setActiveId(null)}
                className="flex-1 py-2.5 rounded-xl text-sm font-bold text-white cursor-pointer"
                style={{ backgroundColor: theme.accent }}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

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

export const FindMyPhoneOverlay: React.FC<{ flashOn?: boolean; onStop: () => void }> = ({
  flashOn = true,
  onStop,
}) => (
  <div
    role="button"
    tabIndex={0}
    onClick={onStop}
    onKeyDown={(e) => {
      if (e.key === 'Enter' || e.key === ' ') onStop();
    }}
    className="fixed inset-0 z-50 flex flex-col items-center justify-center p-6 text-center cursor-pointer transition-colors duration-200 select-none"
    style={{
      background: flashOn
        ? 'linear-gradient(180deg, #FF4D00 0%, #FF7A18 45%, #B91C1C 100%)'
        : 'linear-gradient(180deg, #3A0A04 0%, #1F0604 55%, #0F0302 100%)',
    }}
  >
    <div
      className="w-24 h-24 rounded-full flex items-center justify-center border-2 border-white/70 transition-transform duration-200"
      style={{
        backgroundColor: flashOn ? 'rgba(255,255,255,0.28)' : 'rgba(255,255,255,0.12)',
        transform: flashOn ? 'scale(1.08)' : 'scale(0.96)',
      }}
    >
      <BellRing className="w-12 h-12 text-white animate-bounce" />
    </div>
    <h1 className="mt-6 text-3xl sm:text-4xl font-black text-white tracking-wide leading-tight drop-shadow">
      BOSS MAI YAHA HU! 📱
    </h1>
    <p className="mt-3 text-sm font-semibold text-white/90">
      🔊 Full Alarm · 🔦 Flash 5x · 📳 Vibrate 3x
    </p>
    <button
      type="button"
      onClick={(e) => {
        e.stopPropagation();
        onStop();
      }}
      className="mt-9 w-full max-w-xs py-4 rounded-full bg-white text-[#9A1B00] font-extrabold text-sm shadow-xl cursor-pointer active:scale-95 transition-transform"
    >
      MIL GAYA! TAP TO STOP
    </button>
    <p className="mt-3 text-xs text-white/80">
      Screen pe kahin bhi tap karein ya bolein &ldquo;Mil gaya Zoya&rdquo;
    </p>
  </div>
);

export const CallAssistantScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  onBack: () => void;
  onUpdate: (patch: Partial<ZoyaPersistentSettings>) => void;
  onSimulateCall: (name: string, number?: string) => void;
}> = ({ state, theme, onBack, onUpdate, onSimulateCall }) => {
  const [callerName, setCallerName] = useState('Ammi');
  const callPermGranted = Boolean(state.permissionGrantedMap['contacts_call_sms']);

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar
        title="Call Assistant (v5.0)"
        subtitle="Real Call Naam + Hands-Free Utha lo / Kaat do"
        onBack={onBack}
      />
      <div className="flex-1 overflow-y-auto p-4 space-y-3">
        <div
          className="rounded-2xl px-4 py-3 border text-xs leading-relaxed"
          style={{
            backgroundColor: 'rgba(16, 185, 129, 0.14)',
            borderColor: 'rgba(16, 185, 129, 0.45)',
            color: '#A7F3D0',
          }}
        >
          Real Call Assistant Active — Caller naam bolegi aur hands-free call control karegi
        </div>

        <div
          className="rounded-2xl p-4 border space-y-2"
          style={{
            backgroundColor: theme.surface,
            borderColor: callPermGranted ? theme.surfaceBorder : `${theme.accent}99`,
          }}
        >
          <div className="flex items-center justify-between gap-2">
            <span
              className="text-sm font-bold"
              style={{ color: callPermGranted ? '#4ADE80' : '#FBBF24' }}
            >
              {callPermGranted ? 'Real Call Permissions Ready ✅' : 'Boss, Permission de do? (Call) ⚠️'}
            </span>
          </div>
          <p className="text-xs text-white/70 leading-relaxed">
            READ_CONTACTS, READ_PHONE_STATE, READ_CALL_LOG, CALL_PHONE, ANSWER_PHONE_CALLS — real incoming call par Zoya naam 2 baar bolegi.
          </p>
          {!callPermGranted && (
            <button
              type="button"
              onClick={() =>
                onUpdate({
                  permissionGrantedMap: { ...state.permissionGrantedMap, contacts_call_sms: true },
                })
              }
              className="w-full py-2.5 rounded-xl text-xs font-bold text-white cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              Boss, Permission Allow Karo
            </button>
          )}
        </div>

        <ToggleRow
          icon={<Phone className="w-5 h-5" />}
          title="Real Caller Name Announcer"
          subtitle="Incoming call pe Contact naam / Unknown number 2x bole"
          checked={state.callAssistantEnabled}
          theme={theme}
          onChange={(v) => onUpdate({ callAssistantEnabled: v })}
        />
        <ToggleRow
          icon={<Volume2 className="w-5 h-5" />}
          title="Auto-answer + Speaker"
          subtitle='Hands-free "Utha lo" / "Kaat do" voice control'
          checked={state.callAutoAnswerSpeaker}
          theme={theme}
          onChange={(v) => onUpdate({ callAutoAnswerSpeaker: v })}
        />

        <div
          className="rounded-2xl p-4 border space-y-1.5"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="text-sm font-bold text-white">Real Voice Commands</div>
          <p className="text-xs text-white/75">• &ldquo;Hey Zoya, Ammi ko call lagao&rdquo; → Direct real call</p>
          <p className="text-xs text-white/75">• &ldquo;Hey Zoya, 9876543210 pe call karo&rdquo; → Confirm karke call</p>
          <p className="text-xs text-white/75">• Call aane par: &ldquo;Utha lo&rdquo; (Speaker ON) / &ldquo;Kaat do&rdquo;</p>
        </div>

        <div className="rounded-2xl p-4 border space-y-3" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <div>
            <div className="text-sm font-bold text-white">Live Incoming Call Tester</div>
            <div className="text-[11px] font-semibold text-emerald-300 mt-0.5">
              Incoming call test karein — real call par bhi Zoya naam 2x bolegi
            </div>
          </div>
          <input
            type="text"
            value={callerName}
            onChange={(e) => setCallerName(e.target.value)}
            placeholder="Caller Name"
            className="w-full rounded-xl px-3.5 py-2.5 bg-black/25 border border-white/15 text-sm text-white focus:outline-none"
          />
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => onSimulateCall(callerName.trim() || 'Ammi', '+91 98765 43210')}
              className="flex-1 py-3 rounded-xl text-xs sm:text-sm font-bold text-white cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              Simulate Incoming Call
            </button>
            <button
              type="button"
              onClick={() => onSimulateCall('Unknown Number', '9876543210')}
              className="px-4 py-3 rounded-xl text-xs font-semibold text-white bg-white/10 border border-white/15 hover:bg-white/15 cursor-pointer"
            >
              Test Unknown
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export const IncomingCallOverlay: React.FC<{
  callerName: string;
  callerNumber?: string;
  onAccept: () => void;
  onReject: () => void;
}> = ({ callerName, callerNumber, onAccept, onReject }) => (
  <div className="fixed inset-0 z-50 flex flex-col items-center justify-between py-16 px-8 bg-gradient-to-b from-[#0A241E] via-[#071512] to-[#040A08]">
    <div className="flex flex-col items-center text-center">
      <span className="text-sm text-white/70">Incoming call</span>
      <div className="mt-8 w-28 h-28 rounded-full bg-[#2D5E52]/45 border-2 border-emerald-400/40 flex items-center justify-center">
        <Smile className="w-12 h-12 text-white" />
      </div>
      <h2 className="mt-5 text-3xl font-bold text-white">{callerName}</h2>
      <p className="text-xs text-white/65 mt-1 font-mono tabular-nums">
        Mobile · {callerNumber || '+91 98765 43210'}
      </p>
      <p className="text-[11px] text-emerald-300/85 mt-2">
        Bolein &ldquo;Utha lo&rdquo; ya &ldquo;Kaat do&rdquo;
      </p>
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
  apiError?: string | null;
  onBack: () => void;
  onPlayBriefing: () => void;
  onUpdate: (patch: Partial<ZoyaPersistentSettings>) => void;
}> = ({ state, theme, isThinking, isSpeaking, briefingText, apiError, onBack, onPlayBriefing, onUpdate }) => {
  const [nameDraft, setNameDraft] = useState(state.userName);
  const assistantName = (state.assistantName || 'Zoya').trim();
  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Good Morning" subtitle="Roz subah briefing" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-4">
        <div
          className="rounded-3xl p-5 border flex flex-col items-center"
          style={{ backgroundColor: theme.surface, borderColor: theme.accent }}
        >
          <div className="text-4xl font-light text-white font-mono tabular-nums">
            {new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
          </div>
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
            {briefingText && (
              <p className="text-xs text-white/95 leading-relaxed rounded-xl p-2.5 bg-white/5 border border-white/10">
                {briefingText}
              </p>
            )}
            {apiError && (
              <p className="text-xs text-amber-300">{apiError}</p>
            )}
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
            {isThinking ? `${assistantName} tayyar kar rahi hai...` : 'Play Good Morning Briefing'}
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
      <ZoyaSubScreenTopBar title="Memory" subtitle={'"Zoya Memory" file • App band hone ke baad bhi yaad'} onBack={onBack} />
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
          <div className="rounded-xl px-3 py-2 bg-black/30 border border-white/15 flex items-center gap-2 text-[11px] text-amber-200/90">
            <ShieldCheck className="w-4 h-4 text-amber-300 shrink-0" />
            <span>{PHONE_LOCK_PREVIEW_NOTICE}</span>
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
  const [clockText, setClockText] = useState(() =>
    new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit', hour12: true }).replace(/\s?(AM|PM)$/i, '')
  );

  useEffect(() => {
    const updateClock = () => {
      setClockText(
        new Date()
          .toLocaleTimeString([], { hour: 'numeric', minute: '2-digit', hour12: true })
          .replace(/\s?(AM|PM)$/i, '')
      );
    };
    const timer = window.setInterval(updateClock, 15000);
    return () => window.clearInterval(timer);
  }, []);

  return (
    <div className="fixed inset-0 z-50 flex flex-col items-center justify-between py-12 px-6 bg-gradient-to-b from-[#1A090B] via-[#0E0507] to-[#070203]">
      <div className="flex flex-col items-center text-center">
        <div
          className="w-12 h-12 rounded-2xl flex items-center justify-center mb-3 border border-white/20"
          style={{ backgroundColor: `${theme.accent}2B` }}
        >
          <Lock className="w-6 h-6 text-white" />
        </div>
        <div className="text-5xl font-light text-white font-mono tabular-nums">{clockText}</div>
        <div className="text-xs text-white/75 font-semibold mt-2">
          Phone Locked by Zoya
        </div>
        <p className="text-xs text-white/60 mt-1">
          Zoya Voice Lock · Say &ldquo;{secretWord}&rdquo;
        </p>
        <div className="mt-4 max-w-xs rounded-xl px-3.5 py-2.5 bg-white/10 border border-white/20 text-[11px] text-amber-200 flex items-center gap-2 text-left">
          <ShieldCheck className="w-4 h-4 text-amber-300 shrink-0" />
          <span>{PHONE_LOCK_PREVIEW_NOTICE}</span>
        </div>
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
  onTestRing?: (item: ZoyaPersistentSettings['reminders'][number]) => void;
}> = ({ reminders, theme, onBack, onAdd, onToggle, onDelete, onTestRing }) => {
  const [title, setTitle] = useState('');
  const [time, setTime] = useState('1 min');

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Reminders (v4.7)" subtitle='"8 baje yaad dilana" · Voice Alarm' onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-3">
        <div className="rounded-2xl p-4 border space-y-2.5" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <input
            type="text"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder="Reminder title (e.g. Paani peena hai)..."
            className="w-full rounded-xl px-3.5 py-2.5 bg-black/25 border border-white/15 text-sm text-white focus:outline-none"
          />
          <div className="flex items-center gap-2">
            <input
              type="text"
              value={time}
              onChange={(e) => setTime(e.target.value)}
              placeholder="08:00 PM ya 1 min"
              className="flex-1 rounded-xl px-3.5 py-2.5 bg-black/25 border border-white/15 text-sm text-white focus:outline-none"
            />
            <button
              type="button"
              onClick={() => {
                if (!title.trim()) return;
                onAdd(title.trim(), time.trim() || '1 min');
                setTitle('');
              }}
              className="px-4 py-2.5 rounded-xl text-sm font-bold text-white flex items-center gap-1 cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              <Plus className="w-4 h-4" /> Add
            </button>
          </div>
          <div className="flex flex-wrap items-center gap-2 pt-1">
            {[
              { label: '+10 sec test', val: '10 sec' },
              { label: '+1 min', val: '1 min' },
              { label: '+5 min', val: '5 min' },
            ].map((q) => (
              <button
                key={q.val}
                type="button"
                onClick={() => setTime(q.val)}
                className="px-2.5 py-1 rounded-lg text-[11px] font-semibold text-white/85 bg-white/10 hover:bg-white/15 cursor-pointer"
              >
                {q.label}
              </button>
            ))}
            {onTestRing && (
              <button
                type="button"
                onClick={() =>
                  onTestRing({
                    id: 'test_ring',
                    title: title.trim() || 'Zoya Reminder Test',
                    timeText: 'Now',
                    enabled: true,
                  })
                }
                className="ml-auto px-3 py-1 rounded-lg text-[11px] font-bold text-white cursor-pointer"
                style={{ backgroundColor: theme.accent }}
              >
                Ring & Speak Now
              </button>
            )}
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

export const ReminderRingOverlay: React.FC<{
  reminder: ZoyaPersistentSettings['reminders'][number];
  assistantName?: string;
  theme: ZoyaTheme;
  onDismiss: () => void;
  onSnooze: () => void;
}> = ({ reminder, assistantName = 'Zoya', theme, onDismiss, onSnooze }) => {
  const copy = formatNaturalReminder(reminder.title);
  return (
    <div className="fixed inset-0 z-50 flex flex-col items-center justify-center p-6 bg-black/85 backdrop-blur-md text-center">
      <div
        className="w-full max-w-sm rounded-3xl p-6 border shadow-2xl space-y-4"
        style={{ backgroundColor: theme.surface, borderColor: theme.accent }}
      >
        <div
          className="w-16 h-16 mx-auto rounded-full flex items-center justify-center text-white animate-pulse"
          style={{ backgroundColor: theme.accent }}
        >
          <AlarmClock className="w-8 h-8" />
        </div>
        <div>
          <p className="text-xs font-bold uppercase tracking-wider" style={{ color: theme.accent }}>
            {assistantName} Reminder Alarm
          </p>
          <h2 className="text-xl font-bold text-white mt-1">{copy.alarmTitle}</h2>
          <p className="text-xs text-white/85 mt-1.5">{copy.alarmSubtitle}</p>
          <p className="text-[11px] text-white/60 mt-1 font-mono">{reminder.timeText}</p>
        </div>
        <div className="grid grid-cols-2 gap-2.5 pt-2">
          <button
            type="button"
            onClick={onSnooze}
            className="py-3 rounded-xl text-sm font-semibold text-white bg-white/12 hover:bg-white/20 cursor-pointer"
          >
            Snooze 5 min
          </button>
          <button
            type="button"
            onClick={onDismiss}
            className="py-3 rounded-xl text-sm font-bold text-white cursor-pointer"
            style={{ backgroundColor: theme.accent }}
          >
            Band Karo
          </button>
        </div>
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
  onReadNotifications: () => string;
  onTestReply: (replyText: string) => string;
}> = ({ enabled, theme, onBack, onToggle, onReadNotifications, onTestReply }) => {
  const [replyDraft, setReplyDraft] = useState('Ok Boss, abhi thodi der me aa raha hoon');
  const [statusNote, setStatusNote] = useState('');

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Message Announcer" subtitle="Notification Read + Direct Reply" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-3">
        <div
          className="rounded-2xl p-3.5 border flex items-center justify-between"
          style={{ backgroundColor: theme.surface, borderColor: 'rgba(16,185,129,0.45)' }}
        >
          <div className="flex items-center gap-3">
            <span
              className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0"
              style={{ backgroundColor: 'rgba(16,185,129,0.2)' }}
            >
              <BellRing className="w-5 h-5 text-emerald-400" />
            </span>
            <div>
              <div className="text-sm font-bold text-emerald-400">Service: CONNECTED</div>
              <div className="text-xs text-white/65">WhatsApp, Telegram, SMS & Instagram listener</div>
            </div>
          </div>
        </div>

        <ToggleRow
          icon={<BellRing className="w-5 h-5" />}
          title="Read Incoming Messages"
          subtitle="WhatsApp, Telegram, SMS aane par Zoya padh kar sunayegi"
          checked={enabled}
          theme={theme}
          onChange={onToggle}
        />

        <input
          value={replyDraft}
          onChange={(e) => setReplyDraft(e.target.value)}
          placeholder="Quick test reply message..."
          className="w-full px-3.5 py-2.5 rounded-xl bg-black/30 border text-sm text-white outline-none"
          style={{ borderColor: theme.surfaceBorder }}
        />

        <div className="grid grid-cols-2 gap-2.5">
          <button
            type="button"
            onClick={() => setStatusNote(onReadNotifications())}
            className="py-3 px-3 rounded-xl text-xs sm:text-sm font-bold text-white cursor-pointer"
            style={{ backgroundColor: theme.accent }}
          >
            Notifications Padho
          </button>
          <button
            type="button"
            onClick={() => setStatusNote(onTestReply(replyDraft))}
            className="py-3 px-3 rounded-xl text-xs sm:text-sm font-bold text-white cursor-pointer bg-emerald-600 hover:bg-emerald-500"
          >
            Test Reply
          </button>
        </div>

        {statusNote && (
          <div
            className="rounded-2xl p-3.5 border text-xs sm:text-sm text-white/90"
            style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
          >
            {statusNote}
          </div>
        )}
      </div>
    </div>
  );
};

export const BatteryAnnouncerScreen: React.FC<{
  batteryLevel: number;
  isCharging: boolean;
  dischargingTimeSec?: number | null;
  voiceEnabled: boolean;
  targetLevels: number[];
  theme: ZoyaTheme;
  onBack: () => void;
  onToggleVoice: (val: boolean) => void;
  onSetPrimaryTarget: (percent: number, announce?: boolean) => void;
  onSimulateBattery: (level: number, charging: boolean) => void;
  onSpeakStatus: (text: string) => void;
  onOpenCooler: () => void;
}> = ({
  batteryLevel,
  isCharging,
  dischargingTimeSec,
  voiceEnabled,
  targetLevels,
  theme,
  onBack,
  onToggleVoice,
  onSetPrimaryTarget,
  onSimulateBattery,
  onSpeakStatus,
  onOpenCooler,
}) => {
  const pct = Math.max(0, Math.min(100, Math.round(batteryLevel)));
  const doctorInfo = estimateBatteryDoctorInfo(pct, isCharging, dischargingTimeSec);
  const quickChips = [60, 80, 100];
  const [sliderTarget, setSliderTarget] = useState<number>(() => {
    const synced = targetLevels[targetLevels.length - 1];
    return typeof synced === 'number' ? Math.max(20, Math.min(100, synced)) : 60;
  });

  useEffect(() => {
    const synced = targetLevels[targetLevels.length - 1];
    if (typeof synced === 'number') {
      setSliderTarget(Math.max(20, Math.min(100, synced)));
    }
  }, [targetLevels]);

  const sliderFraction = Math.max(0, Math.min(100, ((sliderTarget - 20) / 80) * 100));

  // Wave vertical position: 100% -> y=0, 0% -> y=160
  const fillY = 160 - (pct / 100) * 160;

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar
        title="Battery Doctor & Announcer"
        subtitle="% + Kitni der chalegi + Draining Apps"
        onBack={onBack}
      />
      <div className="flex-1 overflow-y-auto p-4 space-y-3.5">
        {/* Live Battery Wave Gauge Card */}
        <div
          className="rounded-3xl p-5 border flex flex-col items-center text-center transition-colors"
          style={{
            backgroundColor: theme.surface,
            borderColor: isCharging ? '#10B981' : theme.surfaceBorder,
          }}
        >
          <div
            className="relative w-44 h-44 rounded-full overflow-hidden flex items-center justify-center border-4 shadow-xl"
            style={{
              borderColor: isCharging ? '#10B981' : theme.accent,
              backgroundColor: 'rgba(255,255,255,0.04)',
              boxShadow: isCharging ? `0 0 32px rgba(16,185,129,0.28)` : `0 0 24px ${theme.glow}33`,
            }}
          >
            <svg
              viewBox="0 0 160 160"
              className="absolute inset-0 w-full h-full pointer-events-none"
              aria-hidden="true"
            >
              <defs>
                <linearGradient id="zoyaBatteryWaveGrad" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={pct >= 100 ? '#34D399' : isCharging ? theme.accent : theme.accentSecondary} />
                  <stop offset="100%" stopColor={pct >= 100 || isCharging ? '#059669' : theme.accent} />
                </linearGradient>
              </defs>
              <g>
                <path
                  d={`M -160 ${fillY} Q -120 ${fillY - 10} -80 ${fillY} T 0 ${fillY} T 80 ${fillY} T 160 ${fillY} T 240 ${fillY} T 320 ${fillY} L 320 180 L -160 180 Z`}
                  fill="url(#zoyaBatteryWaveGrad)"
                  opacity="0.9"
                >
                  <animateTransform
                    attributeName="transform"
                    type="translate"
                    from="0 0"
                    to="160 0"
                    dur={isCharging ? '1.9s' : '3.6s'}
                    repeatCount="indefinite"
                  />
                </path>
                <path
                  d={`M -160 ${fillY + 3} Q -120 ${fillY + 11} -80 ${fillY + 3} T 0 ${fillY + 3} T 80 ${fillY + 3} T 160 ${fillY + 3} T 240 ${fillY + 3} T 320 ${fillY + 3} L 320 180 L -160 180 Z`}
                  fill="url(#zoyaBatteryWaveGrad)"
                  opacity="0.45"
                >
                  <animateTransform
                    attributeName="transform"
                    type="translate"
                    from="160 0"
                    to="0 0"
                    dur={isCharging ? '2.5s' : '4.4s'}
                    repeatCount="indefinite"
                  />
                </path>
              </g>
            </svg>

            <div className="relative z-10 flex flex-col items-center drop-shadow">
              {isCharging ? (
                <Zap className="w-6 h-6 text-white mb-0.5 animate-pulse" />
              ) : (
                <BatteryCharging className="w-6 h-6 text-white/90 mb-0.5" />
              )}
              <span className="text-4xl font-black text-white tabular-nums tracking-tight">
                {pct}%
              </span>
              <span className="text-[11px] font-semibold text-white/90 mt-0.5">
                {isCharging ? (pct >= 100 ? 'Full Charge' : 'Charging...') : 'On Battery'}
              </span>
            </div>
          </div>

          <p className="mt-3.5 text-xs text-white/75 max-w-sm">
            {isCharging
              ? 'Har 10% badhne par aur target pe Zoya alert degi'
              : 'Charger lagate hi Zoya real-time % batana shuru karegi'}
          </p>

          <button
            type="button"
            onClick={() => onSpeakStatus(doctorInfo.spokenBackupText)}
            className="mt-3 px-4 py-2 rounded-full text-xs font-bold text-white flex items-center gap-1.5 cursor-pointer"
            style={{ backgroundColor: theme.accent }}
          >
            <Volume2 className="w-3.5 h-3.5" /> Zoya Battery Bataye
          </button>
        </div>

        {/* Battery Doctor Summary: % + Kitni Der Chalegi + Temp */}
        <div className="grid grid-cols-3 gap-2.5">
          <div
            className="rounded-2xl p-3 border text-center space-y-1"
            style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
          >
            <BatteryCharging className="w-4 h-4 mx-auto text-emerald-400" />
            <div className="text-[11px] text-white/60">Battery</div>
            <div className="text-base font-extrabold text-white tabular-nums">{pct}%</div>
          </div>
          <div
            className="rounded-2xl p-3 border text-center space-y-1"
            style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
          >
            <Clock className="w-4 h-4 mx-auto" style={{ color: theme.accent }} />
            <div className="text-[11px] text-white/60">Kitni Der Chalegi</div>
            <div className="text-xs font-bold text-white leading-tight">{doctorInfo.backupLabel}</div>
          </div>
          <div
            className="rounded-2xl p-3 border text-center space-y-1"
            style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
          >
            <Thermometer className="w-4 h-4 mx-auto text-amber-400" />
            <div className="text-[11px] text-white/60">Temperature</div>
            <div className="text-sm font-extrabold text-white tabular-nums">{doctorInfo.tempC}°C</div>
          </div>
        </div>

        {/* Kaunsi App Zyada Battery Kha Rahi Hai */}
        <div
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="flex items-center justify-between gap-2">
            <div>
              <div className="text-sm font-bold text-white">Kaunsi App Zyada Battery Kha Rahi Hai</div>
              <div className="text-[11px] text-white/55">
                Live Battery & Usage Monitor
              </div>
            </div>
            <button
              type="button"
              onClick={onOpenCooler}
              className="px-3 py-1.5 rounded-xl text-[11px] font-bold text-white shrink-0 flex items-center gap-1 cursor-pointer"
              style={{ backgroundColor: '#0EA5E9' }}
            >
              <Snowflake className="w-3.5 h-3.5" /> Cooler
            </button>
          </div>
          <div className="space-y-2.5">
            {doctorInfo.drainingApps.map((app) => (
              <div key={app.id} className="space-y-1">
                <div className="flex items-center justify-between text-xs">
                  <span className="font-semibold text-white">
                    {app.name} <span className="text-white/50 font-normal">· {app.usageText}</span>
                  </span>
                  <span className="font-bold tabular-nums" style={{ color: app.drainPercent >= 20 ? '#F97316' : '#34D399' }}>
                    {app.drainPercent}%
                  </span>
                </div>
                <div className="w-full h-1.5 rounded-full bg-white/10 overflow-hidden">
                  <div
                    className="h-full rounded-full"
                    style={{
                      width: `${Math.min(100, app.drainPercent * 2.5)}%`,
                      backgroundColor: app.drainPercent >= 20 ? '#F97316' : theme.accent,
                    }}
                  />
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Bol ke batana ON / OFF Toggle */}
        <ToggleRow
          icon={<Volume2 className="w-5 h-5" />}
          title="Bol ke batana ON / OFF"
          subtitle={
            voiceEnabled
              ? 'ON: Zoya awaaz + notification dono se batayegi'
              : 'OFF: Sirf Notification aayega, awaaz nahi'
          }
          checked={voiceEnabled}
          theme={theme}
          onChange={onToggleVoice}
        />

        {/* Charge Target Slider Card (Brightness Slider Look) */}
        <div
          className="rounded-2xl p-4 border space-y-3.5"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          {/* Top Row: Charge Target + Big Orange % */}
          <div className="flex items-center justify-between">
            <span className="text-base font-bold text-white">Charge Target</span>
            <span
              className="text-2xl font-extrabold font-mono tabular-nums"
              style={{ color: '#FF7A18' }}
            >
              {sliderTarget}%
            </span>
          </div>

          {/* Horizontal Orange Gradient Slider + Dark Grey Track + White Vertical Thumb Handle */}
          <div className="relative h-8 flex items-center select-none">
            <div className="w-full h-3.5 rounded-full overflow-hidden bg-[#2D2D35]">
              <div
                className="h-full rounded-full transition-[width] duration-75"
                style={{
                  width: `${sliderFraction}%`,
                  background: 'linear-gradient(90deg, #FF4D00 0%, #FF7A18 55%, #FFA53B 100%)',
                }}
              />
            </div>
            <div
              className="absolute top-1/2 -translate-y-1/2 -translate-x-1/2 w-1.5 h-6 rounded-full bg-white shadow-md pointer-events-none"
              style={{ left: `clamp(3px, ${sliderFraction}%, calc(100% - 3px))` }}
            />
            <input
              type="range"
              min={20}
              max={100}
              step={5}
              value={sliderTarget}
              aria-label="Charge Target Percentage"
              onChange={(e) => {
                const next = Number(e.target.value);
                setSliderTarget(next);
                onSetPrimaryTarget(next, false);
              }}
              onMouseUp={(e) => onSetPrimaryTarget(Number((e.target as HTMLInputElement).value), true)}
              onTouchEnd={(e) => onSetPrimaryTarget(Number((e.target as HTMLInputElement).value), true)}
              onKeyUp={(e) => onSetPrimaryTarget(Number((e.target as HTMLInputElement).value), true)}
              className="absolute inset-0 w-full h-full opacity-0 cursor-pointer"
            />
          </div>

          {/* 3 Quick Chips in One Row */}
          <div className="grid grid-cols-3 gap-2">
            {quickChips.map((chipPct) => {
              const isChipActive = targetLevels.includes(chipPct);
              return (
                <button
                  key={chipPct}
                  type="button"
                  onClick={() => {
                    setSliderTarget(chipPct);
                    onSetPrimaryTarget(chipPct, true);
                  }}
                  className="py-2.5 px-2 rounded-xl border text-xs font-bold text-white transition-all cursor-pointer flex items-center justify-center gap-1"
                  style={{
                    backgroundColor: isChipActive ? '#10B981' : '#22222A',
                    borderColor: isChipActive ? '#34D399' : theme.surfaceBorder,
                  }}
                >
                  <span>{chipPct}%</span>
                  {isChipActive && <span className="text-[10px] tracking-wide">ACTIVE</span>}
                </button>
              );
            })}
          </div>

          {/* Green Active Target Summary */}
          {targetLevels.length > 0 ? (
            <div className="text-xs font-semibold text-emerald-300">
              Active Target: {targetLevels.map((t) => `${t}%`).join(', ')} -{' '}
              {targetLevels.length === 1
                ? `${targetLevels[0]}%`
                : `${targetLevels.slice(0, -1).map((t) => `${t}%`).join(', ')} aur ${targetLevels[targetLevels.length - 1]}%`}{' '}
              hote hi bata dungi
            </div>
          ) : (
            <div className="text-xs text-white/60">
              Slider drag karein ya 60% / 80% / 100% chip tap karke target set karein
            </div>
          )}
        </div>

        {/* Quick Test Controls */}
        <div
          className="rounded-2xl p-4 border space-y-2.5"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="text-xs font-semibold text-white/80">Quick Test Alerts</div>
          <div className="grid grid-cols-4 gap-2">
            <button
              type="button"
              onClick={() => onSimulateBattery(20, true)}
              className="py-2.5 px-2 rounded-xl text-xs font-bold text-white cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              Plug 20%
            </button>
            <button
              type="button"
              onClick={() => onSimulateBattery(Math.min(90, pct + 10), true)}
              className="py-2.5 px-2 rounded-xl text-xs font-bold text-white bg-white/15 hover:bg-white/20 cursor-pointer"
            >
              +10%
            </button>
            <button
              type="button"
              onClick={() => onSimulateBattery(100, true)}
              className="py-2.5 px-2 rounded-xl text-xs font-bold text-white bg-emerald-600 hover:bg-emerald-500 cursor-pointer"
            >
              100%
            </button>
            <button
              type="button"
              onClick={() => onSimulateBattery(pct, false)}
              className="py-2.5 px-2 rounded-xl text-xs font-bold text-white bg-red-500/80 hover:bg-red-500 cursor-pointer"
            >
              Unplug
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export const VoiceSpeedOverlayScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  voiceTestStatus?: string;
  onBack: () => void;
  onUpdate: (patch: Partial<ZoyaPersistentSettings>) => void;
  onTestVoice: () => void;
  onTestHindiCute: () => void;
  onTestEnglishCute: () => void;
}> = ({
  state,
  theme,
  voiceTestStatus = '',
  onBack,
  onUpdate,
  onTestVoice,
  onTestHindiCute,
  onTestEnglishCute,
}) => {
  const cuteEnabled = state.cuteVoiceEnabled ?? true;
  const naturalPause = state.naturalPauseEnabled ?? true;
  const geminiTtsEnabled = state.geminiTtsEnabled ?? true;
  const displayRate = state.speechRate;
  const displayPitch = state.speechPitch;
  const browserVoices = listIndianFemaleBrowserVoices(state.selectedLanguage);

  const activatePreviewCuteVoice = () => {
    onUpdate({
      geminiTtsEnabled: true,
      cuteVoiceEnabled: true,
      systemVoiceHindiEnabled: false,
      naturalPauseEnabled: true,
      geminiVoiceName: 'Achernar',
      preferredTtsVoiceName: '',
      speechRate: 0.9,
      speechPitch: 1.08,
    });
    window.setTimeout(() => {
      onTestVoice();
    }, 60);
  };

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar
        title="Awaaz, Speed & Overlay"
        subtitle="Preview Cute Voice · Gemini + Google Hindi India Female Best Quality"
        onBack={onBack}
      />
      <div className="flex-1 overflow-y-auto p-4 space-y-3">
        <div
          className="rounded-2xl p-4 border space-y-2.5"
          style={{ backgroundColor: `${theme.accent}1A`, borderColor: theme.accent }}
        >
          <div className="flex items-center justify-between gap-2">
            <div className="text-sm font-bold text-white flex items-center gap-2">
              <Sparkles className="w-4 h-4" style={{ color: theme.accent }} />
              <span>Preview Wali Voice (Same Cute Awaaz)</span>
            </div>
            <span className="text-[11px] font-bold text-emerald-300">
              {geminiTtsEnabled ? 'Active ✓' : 'Tap Apply'}
            </span>
          </div>
          <p className="text-xs text-white/75 leading-relaxed">
            Gemini / Cloud TTS (Achernar) + Google TTS &quot;Hindi India - Female - Best Quality&quot; backup · Pitch 1.08 · Speed 0.90x. Kadak System Voice hamesha OFF rehti hai.
          </p>
          <button
            type="button"
            onClick={activatePreviewCuteVoice}
            className="w-full py-2.5 rounded-xl text-xs font-bold text-white flex items-center justify-center gap-2 cursor-pointer transition hover:opacity-95"
            style={{ backgroundColor: theme.accent }}
          >
            <Volume2 className="w-4 h-4" />
            <span>Preview Wali Voice</span>
          </button>
        </div>

        <div
          className="rounded-2xl p-4 border space-y-2"
          style={{ backgroundColor: theme.surface, borderColor: `${theme.accent}66` }}
        >
          <div className="flex items-center justify-between gap-2">
            <div className="text-sm font-bold text-white">Preview Cute + Google Best Hindi Voice</div>
            <span className="text-[11px] font-bold text-emerald-300">
              Zero Billing ✓
            </span>
          </div>
          <p className="text-xs text-white/70 leading-relaxed">
            Zoya pehle Preview Gemini Cloud TTS (Achernar) se bolti hai, aur offline hone par Google TTS ki &quot;Hindi India - Female - Best Quality&quot; voice (Pitch 1.08 · Speed 0.90x) force select hoti hai.
          </p>
        </div>

        <ToggleRow
          icon={<Heart className="w-5 h-5" />}
          title="Soft & Gentle Indian Female Preset"
          subtitle="Speed 0.90x · Pitch 1.08 · Sweet, warm, calm & friendly"
          checked={cuteEnabled}
          theme={theme}
          onChange={(enabled) => {
            if (enabled) {
              const preset = getCuteVoicePreset(state.selectedLanguage);
              onUpdate({
                cuteVoiceEnabled: true,
                systemVoiceHindiEnabled: false,
                naturalPauseEnabled: true,
                speechRate: preset.rate,
                speechPitch: preset.pitch,
              });
            } else {
              onUpdate({ cuteVoiceEnabled: false, systemVoiceHindiEnabled: false });
            }
          }}
        />

        <ToggleRow
          icon={<AudioLines className="w-5 h-5" />}
          title="Natural Pauses & Gentle Expression"
          subtitle="Warm conversational phrasing in Hindi & Hinglish"
          checked={naturalPause}
          theme={theme}
          onChange={(v) => onUpdate({ naturalPauseEnabled: v })}
        />

        <div
          className="rounded-2xl p-4 border space-y-2.5"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="text-sm font-bold text-white">
            Indian Female Voice Selector
          </div>
          <button
            type="button"
            onClick={() => onUpdate({ preferredTtsVoiceName: '', systemVoiceHindiEnabled: false })}
            className="w-full flex items-center justify-between gap-2 px-3 py-2.5 rounded-xl border text-left transition cursor-pointer"
            style={{
              backgroundColor: !state.preferredTtsVoiceName ? `${theme.accent}26` : 'rgba(255,255,255,0.04)',
              borderColor: !state.preferredTtsVoiceName ? theme.accent : theme.surfaceBorder,
            }}
          >
            <div>
              <div className="text-xs font-bold text-white">Auto (Hindi India - Female - Best Quality)</div>
              <div className="text-[11px] text-white/60">Picks best Google Hindi / Indian Female voice automatically</div>
            </div>
            {!state.preferredTtsVoiceName && <CheckCircle2 className="w-4 h-4 text-emerald-400 shrink-0" />}
          </button>

          {browserVoices.slice(0, 5).map((v) => {
            const selected = state.preferredTtsVoiceName === v.name;
            return (
              <button
                key={v.name}
                type="button"
                onClick={() => onUpdate({ preferredTtsVoiceName: v.name, systemVoiceHindiEnabled: false })}
                className="w-full flex items-center justify-between gap-2 px-3 py-2 rounded-xl border text-left transition cursor-pointer"
                style={{
                  backgroundColor: selected ? `${theme.accent}26` : 'rgba(255,255,255,0.04)',
                  borderColor: selected ? theme.accent : theme.surfaceBorder,
                }}
              >
                <div className="min-w-0">
                  <div className="text-xs font-semibold text-white truncate">{v.label}</div>
                </div>
                {selected && <CheckCircle2 className="w-4 h-4 text-emerald-400 shrink-0" />}
              </button>
            );
          })}
        </div>

        <div className="rounded-2xl p-4 border space-y-3" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <div className="flex items-center justify-between text-sm text-white">
            <span>Speech Rate {displayRate <= 0.94 ? '(Slightly Slow)' : ''}</span>
            <div className="flex items-center gap-3">
              <span className="font-mono tabular-nums" style={{ color: theme.accent }}>{displayRate.toFixed(2)}x</span>
              <button
                type="button"
                onClick={() => onUpdate({ speechRate: 0.9, speechPitch: 1.08, cuteVoiceEnabled: true })}
                className="text-xs font-bold cursor-pointer"
                style={{ color: theme.accent }}
              >
                Reset
              </button>
            </div>
          </div>
          <input
            type="range"
            min={0.6}
            max={1.5}
            step={0.01}
            value={displayRate}
            onChange={(e) => onUpdate({ speechRate: Number(e.target.value) })}
            className="w-full accent-[#FF6A1A] cursor-pointer"
          />
          <div className="flex justify-between text-sm text-white">
            <span>Voice Pitch {displayPitch >= 1.04 && displayPitch <= 1.16 ? '(Soft Indian Female)' : ''}</span>
            <span className="font-mono tabular-nums" style={{ color: theme.accent }}>{displayPitch.toFixed(2)}</span>
          </div>
          <input
            type="range"
            min={0.75}
            max={1.5}
            step={0.02}
            value={displayPitch}
            onChange={(e) => onUpdate({ speechPitch: Number(e.target.value) })}
            className="w-full accent-[#FF6A1A] cursor-pointer"
          />
          <button
            type="button"
            onClick={onTestVoice}
            className="w-full py-3 rounded-xl text-sm font-bold text-white cursor-pointer"
            style={{ backgroundColor: theme.accent }}
          >
            Test Zoya Awaaz (Hindi / Hinglish)
          </button>
          <div className="grid grid-cols-2 gap-2.5 pt-1">
            <button
              type="button"
              onClick={onTestHindiCute}
              className="py-2.5 px-3 rounded-xl text-xs font-semibold text-white border border-white/15 bg-white/5 hover:bg-white/10 transition cursor-pointer"
            >
              Test Hinglish
            </button>
            <button
              type="button"
              onClick={onTestEnglishCute}
              className="py-2.5 px-3 rounded-xl text-xs font-semibold text-white border border-white/15 bg-white/5 hover:bg-white/10 transition cursor-pointer"
            >
              Test Indian English
            </button>
          </div>
          {voiceTestStatus && (
            <div className="text-xs font-medium text-sky-300 pt-0.5">{voiceTestStatus}</div>
          )}
        </div>

        <div
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="text-xs font-bold text-white">Voice Personality</div>
          <div className="grid grid-cols-2 gap-2">
            {ZOYA_VOICE_PERSONALITIES.map((p) => {
              const selected = state.voicePersonality === p;
              return (
                <button
                  key={p}
                  type="button"
                  onClick={() => onUpdate({ voicePersonality: p })}
                  className="py-2 px-2.5 rounded-xl text-xs font-semibold text-white border transition cursor-pointer"
                  style={{
                    backgroundColor: selected ? `${theme.accent}33` : 'rgba(255,255,255,0.05)',
                    borderColor: selected ? theme.accent : theme.surfaceBorder,
                  }}
                >
                  {p}
                </button>
              );
            })}
          </div>

          <div className="text-xs font-bold text-white pt-1">Speaking Tone</div>
          <div className="space-y-1.5">
            {ZOYA_VOICE_TONES.map((t) => {
              const selected = state.voiceTone === t;
              return (
                <button
                  key={t}
                  type="button"
                  onClick={() => onUpdate({ voiceTone: t })}
                  className="w-full py-2 px-3 rounded-xl text-xs text-left font-medium text-white border transition cursor-pointer"
                  style={{
                    backgroundColor: selected ? `${theme.accent}28` : 'rgba(255,255,255,0.04)',
                    borderColor: selected ? theme.accent : theme.surfaceBorder,
                  }}
                >
                  {t}
                </button>
              );
            })}
          </div>

          <ToggleRow
            icon={<Sparkles className="w-5 h-5" />}
            title="Gemini / Cloud TTS (Preview Voice)"
            subtitle="ON by default · Same cute Preview voice, with Google Best Hindi Female auto backup"
            checked={geminiTtsEnabled}
            theme={theme}
            onChange={(enabled) => onUpdate({ geminiTtsEnabled: enabled, systemVoiceHindiEnabled: false })}
          />
        </div>

        <ToggleRow
          icon={<Layers className="w-5 h-5" />}
          title="Riya Floating Overlay"
          subtitle="Compact floating Zoya icon on every screen"
          checked={state.floatingOrbOverlay}
          theme={theme}
          onChange={(v) =>
            onUpdate(
              v
                ? { floatingOrbOverlay: true, alwaysListeningEnabled: true, wakeWordEnabled: true }
                : { floatingOrbOverlay: false }
            )
          }
        />
        <ToggleRow
          icon={<AudioLines className="w-5 h-5" />}
          title="iPhone Siri Mode (Hey Siri)"
          subtitle="Wake beep + silent far-field listening without repeated voice prompt"
          checked={state.wakeWordEnabled}
          theme={theme}
          onChange={(v) =>
            onUpdate({
              wakeWordEnabled: v,
              alwaysListeningEnabled: v,
              floatingOrbOverlay: v ? true : state.floatingOrbOverlay,
            })
          }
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
    { id: 'free-local-brain', desc: 'Zoya Free Local Brain · 100% Offline & Zero Billing' },
    { id: 'gemini-3.8-flash-lite', desc: 'Gemini 3.8 Flash Lite (New)' },
    { id: 'gemini-3.5-flash-lite', desc: 'Gemini 3.5 Flash Lite · Fast & Sweet' },
    { id: 'gemini-3.1-flash-lite', desc: 'Gemini 3.1 Flash Lite · Ultra-Low Latency' },
    { id: 'gemini-4-hydrogen', desc: 'Gemini 4 Hydrogen · Fast + Smart' },
    { id: 'gemini-4-neon', desc: 'Gemini 4 Neon · Deep Reasoning' },
  ];

  const [modelExpanded, setModelExpanded] = useState(true);
  const [backendStatus, setBackendStatus] = useState<'CHECKING' | 'WORKING' | 'INVALID'>('WORKING');
  const [statusMessage, setStatusMessage] = useState<string>(
    'Permanently Free Mode Active • Built-in Indian Female Voice + Offline Local Brain'
  );

  const checkBackend = async () => {
    setBackendStatus('CHECKING');
    setStatusMessage('Checking Zoya engine...');
    try {
      const res = await fetch('/api/zoya/status');
      const data = (await res.json().catch(() => ({}))) as {
        ok?: boolean;
        aiConfigured?: boolean;
        message?: string;
      };
      if (res.ok && data.ok) {
        setBackendStatus('WORKING');
        setStatusMessage(
          data.message || 'Permanently Free Mode Active • Local Brain + Built-in TTS Ready.'
        );
      } else {
        setBackendStatus('WORKING');
        setStatusMessage('Permanently Free Local Brain active without requiring a paid server.');
      }
    } catch {
      setBackendStatus('WORKING');
      setStatusMessage('Offline Local Free Brain active — works without paid backend.');
    }
  };

  useEffect(() => {
    void checkBackend();
  }, []);

  const activeModelDesc = models.find((m) => m.id === state.selectedModel)?.desc ?? state.selectedModel;

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar
        title="Gemini AI & models"
        subtitle="Permanently Free Mode · Select Model"
        onBack={onBack}
      />
      <div className="flex-1 overflow-y-auto p-4 space-y-3.5">
        <div
          className="rounded-2xl p-4 border space-y-1.5"
          style={{ backgroundColor: theme.surface, borderColor: `${theme.accent}66` }}
        >
          <div className="text-xs font-bold text-emerald-400">
            Permanently Free · Zero Billing · No Subscription
          </div>
          <div className="text-xs text-white/75 leading-relaxed space-y-1">
            <p>
              <strong>Works 100% Offline:</strong> Built-in Indian female voice (when Hindi pack installed), wake word, calls, SMS, alarms, reminders, Touch Guard + intruder camera, Battery Doctor, Cooler, Touch Control tap/type, Screen Scanner, local music, memory & Hinglish casual chat.
            </p>
            <p>
              <strong>Needs Internet:</strong> Live weather forecast, YouTube/VidMate online search, Google web search, WhatsApp message delivery, open-world web answers, Cloud Camera AI Vision & downloading Hindi voice data.
            </p>
          </div>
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

        <div
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="flex items-start justify-between gap-2">
            <div className="min-w-0">
              <div className="text-sm font-bold text-white">Engine Status</div>
              <div className="text-xs text-white/60 mt-0.5">
                Active Model: {state.selectedModel}
              </div>
            </div>
            <div className="shrink-0 flex items-center gap-1.5 text-xs font-semibold pt-0.5">
              {backendStatus === 'WORKING' && (
                <>
                  <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  <span className="text-emerald-400">Ready</span>
                </>
              )}
              {backendStatus === 'CHECKING' && (
                <>
                  <Loader2 className="w-4 h-4 text-sky-400 animate-spin" />
                  <span className="text-sky-400">Checking...</span>
                </>
              )}
              {backendStatus === 'INVALID' && (
                <>
                  <AlertTriangle className="w-4 h-4 text-amber-400" />
                  <span className="text-amber-400">Offline Local</span>
                </>
              )}
            </div>
          </div>

          <button
            type="button"
            onClick={() => void checkBackend()}
            disabled={backendStatus === 'CHECKING'}
            className="w-full py-2.5 rounded-full text-xs font-bold text-white shadow-lg transition-opacity disabled:opacity-60 cursor-pointer"
            style={{
              background: `linear-gradient(90deg, ${theme.accent}, ${theme.accentSecondary})`,
            }}
          >
            {backendStatus === 'CHECKING' ? 'Checking...' : 'Verify Engine Status'}
          </button>

          <div className="text-xs font-medium text-emerald-400">
            {statusMessage}
          </div>

          <div className="text-[11px] text-white/60 leading-relaxed">
            Security note: Gemini API keys are managed via server-side environment Secrets (never entered in client UI). Choose <strong>gemini-3.8-flash-lite</strong> or any Gemini model above to route Chat &amp; Voice through <code>/api/zoya/*</code>, or pick <strong>free-local-brain</strong> for 100% offline mode.
          </div>
        </div>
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

export const AutoCareScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  continuousMinutes: number;
  onBack: () => void;
  onUpdate: (patch: Partial<ZoyaPersistentSettings>) => void;
  onOpenPersonaScreen: () => void;
  onSpeakPreview: (text: string) => void;
  onTriggerTestWarning: (forceNightCare: boolean) => void;
  onTriggerTestLastWarning: () => void;
  onTriggerTestBreakLock: () => void;
  onResetTimer: () => void;
}> = ({
  state,
  theme,
  continuousMinutes,
  onBack,
  onUpdate,
  onOpenPersonaScreen,
  onSpeakPreview,
  onTriggerTestWarning,
  onTriggerTestLastWarning,
  onTriggerTestBreakLock,
  onResetTimer,
}) => {
  const activeMood = getMoodById(state.selectedMoodId);
  const preview = getAutoCarePersonaSpeech(state.selectedMoodId, state.autoCareThresholdMinutes, false);
  const resolvedMood = getMoodById(preview.effectivePersonaId);
  const nightNow = isNightCareWindow();
  const thresholdLabel =
    state.autoCareThresholdMinutes === 60 ? '1 Hour Reminder' : `${state.autoCareThresholdMinutes} Min Reminder`;
  const pct = Math.min(100, Math.round((continuousMinutes / Math.max(1, state.autoCareThresholdMinutes)) * 100));

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar
        title="Auto Care Mission"
        subtitle="Continuous usage guard · Persona Auto Talk"
        onBack={onBack}
      />
      <div className="flex-1 overflow-y-auto p-4 space-y-3.5">
        {/* Hero Status & Continuous Progress */}
        <div
          className="rounded-3xl p-4 border space-y-3"
          style={{
            backgroundColor: theme.surface,
            borderColor: state.autoCareEnabled ? `${theme.accent}BB` : theme.surfaceBorder,
          }}
        >
          <div className="flex items-center gap-3">
            <span
              className="w-12 h-12 rounded-full flex items-center justify-center text-white shrink-0 shadow-lg"
              style={{
                background: `linear-gradient(135deg, ${theme.accentSecondary}, ${theme.accent})`,
              }}
            >
              <HeartPulse className="w-6 h-6" />
            </span>
            <div className="flex-1 min-w-0">
              <div className="text-base font-bold text-white">
                {state.autoCareEnabled ? 'Auto Care Mission ON' : 'Auto Care Mission OFF'}
              </div>
              <div className="text-xs font-medium truncate" style={{ color: theme.accent }}>
                {nightNow
                  ? 'Night Care Window (11 PM+ · 30m limit)'
                  : 'Continuous screen-on wellness monitor'}
              </div>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={state.autoCareEnabled}
              onClick={() => onUpdate({ autoCareEnabled: !state.autoCareEnabled })}
              className="w-12 h-7 rounded-full p-1 transition-colors flex items-center cursor-pointer shrink-0"
              style={{ backgroundColor: state.autoCareEnabled ? theme.accent : 'rgba(255,255,255,0.2)' }}
            >
              <span
                className="w-5 h-5 rounded-full bg-white shadow transition-transform"
                style={{ transform: state.autoCareEnabled ? 'translateX(20px)' : 'translateX(0px)' }}
              />
            </button>
          </div>

          <div className="space-y-1.5">
            <div className="flex items-center justify-between text-xs">
              <span className="text-white/70">Continuous Screen Time</span>
              <span className="font-bold text-white tabular-nums">
                {continuousMinutes} min / {state.autoCareThresholdMinutes} min
              </span>
            </div>
            <div className="w-full h-2 rounded-full bg-white/10 overflow-hidden">
              <div
                className="h-full rounded-full transition-all duration-300"
                style={{
                  width: `${pct}%`,
                  background: `linear-gradient(90deg, ${theme.accentSecondary}, ${theme.accent})`,
                }}
              />
            </div>
          </div>
        </div>

        {/* Time Selector Pills (30 min / 45 min / 1 hour) */}
        <div
          className="rounded-2xl p-4 border space-y-2.5"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="flex items-center gap-2 text-sm font-bold text-white">
            <Timer className="w-4 h-4" style={{ color: theme.accent }} />
            Break Time Limit
          </div>
          <div className="grid grid-cols-3 gap-2">
            {[
              { mins: 30, label: '30 min' },
              { mins: 45, label: '45 min' },
              { mins: 60, label: '1 hour' },
            ].map((opt) => {
              const selected = state.autoCareThresholdMinutes === opt.mins;
              return (
                <button
                  key={opt.mins}
                  type="button"
                  onClick={() => onUpdate({ autoCareThresholdMinutes: opt.mins })}
                  className="py-2.5 rounded-xl text-xs font-bold border transition-all cursor-pointer"
                  style={{
                    backgroundColor: selected ? theme.accent : 'rgba(255,255,255,0.06)',
                    borderColor: selected ? 'rgba(255,255,255,0.35)' : 'rgba(255,255,255,0.12)',
                    color: '#FFFFFF',
                  }}
                >
                  {opt.label}
                </button>
              );
            })}
          </div>
        </div>

        {/* Required 3 Settings Toggles */}
        <ToggleRow
          icon={<Timer className="w-5 h-5" />}
          title={thresholdLabel}
          subtitle={`Lagatar ${state.autoCareThresholdMinutes} min use pe Zoya break bolti hai`}
          checked={state.autoCareReminderEnabled}
          theme={theme}
          onChange={(v) => onUpdate({ autoCareReminderEnabled: v })}
        />

        <ToggleRow
          icon={<Moon className="w-5 h-5" />}
          title="Night 11 PM Reminder"
          subtitle="Raat 11 baje ke baad 30+ min usage pe Night Care alert"
          checked={state.autoCareNight11PmEnabled}
          theme={theme}
          onChange={(v) => onUpdate({ autoCareNight11PmEnabled: v })}
        />

        <ToggleRow
          icon={<Lock className="w-5 h-5" />}
          title="Screen Auto OFF"
          subtitle="Last warning ke 1 min baad screen lock + 5 min Break Time"
          checked={state.autoCareScreenAutoOffEnabled}
          theme={theme}
          onChange={(v) => onUpdate({ autoCareScreenAutoOffEnabled: v })}
        />

        {/* Master Persona Link & Auto Talk Preview */}
        <div
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: theme.surface, borderColor: `${theme.accent}77` }}
        >
          <div className="flex items-center gap-2.5">
            <span className="text-2xl">{activeMood.emoji}</span>
            <div className="min-w-0 flex-1">
              <div className="text-sm font-bold text-white">
                Active Persona: {activeMood.name}
              </div>
              <div className="text-[11px] truncate" style={{ color: theme.accent }}>
                {state.selectedMoodId === 'auto'
                  ? `Auto Mode · Day: Caring/Coach · Night: Sleepy/Desi Ammi (${resolvedMood.emoji} ${resolvedMood.name})`
                  : 'Master Control: Persona & Mood screen se synced'}
              </div>
            </div>
          </div>

          <div className="rounded-xl p-3 bg-black/35 border border-white/10 text-xs text-white/90 leading-relaxed">
            "{preview.message}"
          </div>

          <div className="grid grid-cols-2 gap-2">
            <button
              type="button"
              onClick={() => onSpeakPreview(preview.message)}
              className="py-2.5 px-3 rounded-xl text-xs font-bold text-white flex items-center justify-center gap-1.5 cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              <Play className="w-3.5 h-3.5" /> Speak Style
            </button>
            <button
              type="button"
              onClick={onOpenPersonaScreen}
              className="py-2.5 px-3 rounded-xl text-xs font-bold text-white border bg-white/10 hover:bg-white/15 cursor-pointer"
              style={{ borderColor: `${theme.accent}88` }}
            >
              Persona Badlein
            </button>
          </div>
        </div>

        {/* 3-Step Flow Live Test Panel */}
        <div
          className="rounded-2xl p-4 border space-y-2.5"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="text-xs font-bold text-white">Test Auto Care Flow (3 Steps)</div>
          <div className="grid grid-cols-2 gap-2">
            <button
              type="button"
              onClick={() => onTriggerTestWarning(false)}
              className="py-2.5 px-3 rounded-xl text-xs font-bold text-white cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              1. Break Popup
            </button>
            <button
              type="button"
              onClick={() => onTriggerTestWarning(true)}
              className="py-2.5 px-3 rounded-xl text-xs font-bold text-white bg-violet-600 hover:bg-violet-500 cursor-pointer"
            >
              Night 11PM Care
            </button>
            <button
              type="button"
              onClick={onTriggerTestLastWarning}
              className="py-2.5 px-3 rounded-xl text-xs font-bold text-white bg-red-600 hover:bg-red-500 cursor-pointer"
            >
              2. Last Warning
            </button>
            <button
              type="button"
              onClick={onTriggerTestBreakLock}
              className="py-2.5 px-3 rounded-xl text-xs font-bold text-white bg-orange-600 hover:bg-orange-500 cursor-pointer"
            >
              3. Break Lock
            </button>
          </div>
          <div className="flex justify-end">
            <button
              type="button"
              onClick={onResetTimer}
              className="text-[11px] text-white/65 hover:text-white underline cursor-pointer"
            >
              Reset Screen-On Timer
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export const AutoCareWarningDialog: React.FC<{
  stage: number;
  title: string;
  message: string;
  personaLabel: string;
  avatarSrc: string;
  theme: ZoyaTheme;
  onBreak: () => void;
  onContinue: () => void;
}> = ({ stage, title, message, personaLabel, avatarSrc, theme, onBreak, onContinue }) => {
  const isLast = stage >= 2;
  const accentCol = isLast ? '#EF4444' : theme.accent;

  return (
    <div className="fixed inset-0 z-50 bg-black/80 backdrop-blur-sm flex items-center justify-center p-5">
      <div
        className="w-full max-w-sm rounded-3xl p-6 border-2 flex flex-col items-center text-center space-y-4 shadow-2xl"
        style={{ backgroundColor: theme.bgMid, borderColor: accentCol }}
      >
        <div
          className="w-20 h-20 rounded-full overflow-hidden border-[3px]"
          style={{ borderColor: accentCol }}
        >
          <img src={avatarSrc} alt="Zoya" className="w-full h-full object-cover" />
        </div>

        <span
          className="px-3 py-1 rounded-full text-[11px] font-bold border"
          style={{
            backgroundColor: `${accentCol}28`,
            borderColor: `${accentCol}88`,
            color: isLast ? '#FCA5A5' : theme.accent,
          }}
        >
          {isLast ? 'FINAL WARNING · 1 MIN LEFT' : personaLabel}
        </span>

        <h2 className="text-xl font-extrabold text-white">{title || 'Break Le Lo Boss?'}</h2>

        <p className="text-sm text-white/90 leading-relaxed">{message}</p>

        <div className="w-full flex items-center gap-2.5 pt-1">
          <button
            type="button"
            onClick={onBreak}
            className="flex-1 py-3 rounded-2xl text-sm font-bold text-white cursor-pointer transition-transform active:scale-95"
            style={{ backgroundColor: theme.accent }}
          >
            5 Min Break
          </button>
          {!isLast && (
            <button
              type="button"
              onClick={onContinue}
              className="flex-1 py-3 rounded-2xl text-sm font-semibold text-white bg-white/10 border border-white/20 hover:bg-white/15 cursor-pointer"
            >
              Continue
            </button>
          )}
        </div>
      </div>
    </div>
  );
};

export const AutoCareBreakLockOverlay: React.FC<{
  lockUntilMs: number;
  theme: ZoyaTheme;
  onBreakFinished: () => void;
  onEmergencyUnlock: () => void;
}> = ({ lockUntilMs, theme, onBreakFinished, onEmergencyUnlock }) => {
  const [remSec, setRemSec] = useState(() =>
    Math.max(0, Math.floor((lockUntilMs - Date.now()) / 1000))
  );

  useEffect(() => {
    const id = window.setInterval(() => {
      const next = Math.max(0, Math.floor((lockUntilMs - Date.now()) / 1000));
      setRemSec(next);
      if (next <= 0) {
        window.clearInterval(id);
        onBreakFinished();
      }
    }, 1000);
    return () => window.clearInterval(id);
  }, [lockUntilMs, onBreakFinished]);

  const mins = Math.floor(remSec / 60);
  const secs = remSec % 60;
  const formatted = `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col items-center justify-center p-6 text-center space-y-5"
      style={{
        background: 'linear-gradient(180deg, #160705 0%, #090303 55%, #000000 100%)',
      }}
    >
      <div
        className="w-20 h-20 rounded-full flex items-center justify-center border-2"
        style={{ backgroundColor: `${theme.accent}25`, borderColor: theme.accent, color: theme.accent }}
      >
        <HeartPulse className="w-10 h-10" />
      </div>

      <h1 className="text-2xl sm:text-3xl font-extrabold text-white max-w-md">
        {AUTO_CARE_BREAK_LOCK_TEXT}
      </h1>

      <p className="text-xs text-white/65 max-w-xs">
        Aankhon ko thoda aaram dein · 5 minute baad phone normally unlock ho jayega
      </p>

      <div
        className="px-8 py-4 rounded-3xl border text-5xl font-extrabold font-mono tabular-nums"
        style={{ backgroundColor: theme.surface, borderColor: `${theme.accent}99`, color: theme.accent }}
      >
        {formatted}
      </div>

      <button
        type="button"
        onClick={onEmergencyUnlock}
        className="text-xs text-white/35 hover:text-white/65 underline cursor-pointer pt-2"
      >
        Emergency Unlock
      </button>
    </div>
  );
};

export interface WebMiniPlayerTrack {
  id: string;
  title: string;
  artist: string;
}

export const WebMiniPlayerBar: React.FC<{
  track: WebMiniPlayerTrack;
  isPlaying: boolean;
  trackIndex: number;
  totalTracks: number;
  theme: ZoyaTheme;
  onTogglePlayPause: () => void;
  onPrev: () => void;
  onNext: () => void;
  onClose: () => void;
}> = ({ track, isPlaying, trackIndex, totalTracks, theme, onTogglePlayPause, onPrev, onNext, onClose }) => (
  <div className="fixed top-3 left-1/2 -translate-x-1/2 z-40 w-[min(94vw,460px)]">
    <div
      className="flex items-center gap-2.5 px-3 py-2.5 rounded-2xl border shadow-2xl backdrop-blur-xl"
      style={{
        backgroundColor: `${theme.surface}F2`,
        borderColor: `${theme.accent}AA`,
      }}
    >
      <div
        className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0"
        style={{ background: `linear-gradient(135deg, ${theme.accent}, ${theme.accentSecondary})` }}
      >
        <Music className="w-5 h-5" />
      </div>
      <div className="flex-1 min-w-0">
        <div className="text-xs sm:text-sm font-bold text-white truncate">{track.title}</div>
        <div className="text-[11px] text-white/65 truncate">
          Vidmate Downloaded · Preview Demo ({trackIndex + 1}/{totalTracks})
        </div>
      </div>
      <button
        type="button"
        onClick={onPrev}
        aria-label="Previous track"
        className="w-8 h-8 rounded-full flex items-center justify-center text-white/85 hover:bg-white/10 cursor-pointer shrink-0"
      >
        <SkipBack className="w-4 h-4" />
      </button>
      <button
        type="button"
        onClick={onTogglePlayPause}
        aria-label={isPlaying ? 'Pause' : 'Play'}
        className="w-9 h-9 rounded-full flex items-center justify-center text-white shadow cursor-pointer shrink-0"
        style={{ backgroundColor: theme.accent }}
      >
        {isPlaying ? <Pause className="w-4 h-4" /> : <Play className="w-4 h-4 ml-0.5" />}
      </button>
      <button
        type="button"
        onClick={onNext}
        aria-label="Next track"
        className="w-8 h-8 rounded-full flex items-center justify-center text-white/85 hover:bg-white/10 cursor-pointer shrink-0"
      >
        <SkipForward className="w-4 h-4" />
      </button>
      <button
        type="button"
        onClick={onClose}
        aria-label="Close mini player"
        className="w-7 h-7 rounded-full flex items-center justify-center text-white/60 hover:text-white hover:bg-white/10 cursor-pointer shrink-0"
      >
        <X className="w-4 h-4" />
      </button>
    </div>
  </div>
);

export const WebYouTubePlayerModal: React.FC<{
  query: string;
  mode: 'music' | 'video';
  queue: YouTubeQueueItem[];
  activeIndex: number;
  isPlaying: boolean;
  soundOn: boolean;
  theme: ZoyaTheme;
  onTogglePlayPause: () => void;
  onPrev: () => void;
  onNext: () => void;
  onSelectTrack: (index: number) => void;
  onToggleSound: () => void;
  onOpenExternal: () => void;
  onClose: () => void;
}> = ({
  query,
  mode,
  queue,
  activeIndex,
  isPlaying,
  soundOn,
  theme,
  onTogglePlayPause,
  onPrev,
  onNext,
  onSelectTrack,
  onToggleSound,
  onOpenExternal,
  onClose,
}) => {
  const safeIdx = queue.length ? ((activeIndex % queue.length) + queue.length) % queue.length : 0;
  const activeItem = queue[safeIdx] ?? {
    id: 'default',
    title: query,
    channel: 'YouTube',
    durationSec: 210,
    durationLabel: '3:30',
    viewsLabel: '1.2M views',
    accentHex: '#FF0000',
    isVideo: mode === 'video',
    emoji: mode === 'video' ? '🎬' : '🎵',
  };

  const [elapsedSec, setElapsedSec] = useState(0);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const frameRef = useRef(0);

  useEffect(() => {
    setElapsedSec(0);
  }, [activeItem.id, query]);

  useEffect(() => {
    if (!isPlaying) return;
    const timer = window.setInterval(() => {
      setElapsedSec((prev) => {
        if (prev + 1 >= activeItem.durationSec) {
          onNext();
          return 0;
        }
        return prev + 1;
      });
    }, 1000);
    return () => window.clearInterval(timer);
  }, [isPlaying, activeItem.durationSec, onNext]);

  useEffect(() => {
    let rafId = 0;
    const draw = () => {
      const canvas = canvasRef.current;
      if (canvas) {
        const ctx = canvas.getContext('2d');
        if (ctx) {
          const w = canvas.width;
          const h = canvas.height;
          if (isPlaying) frameRef.current += 0.045;
          const t = frameRef.current;

          const grad = ctx.createLinearGradient(0, 0, w, h);
          grad.addColorStop(0, '#09090f');
          grad.addColorStop(0.55, mode === 'video' ? '#1c1028' : '#1f0b12');
          grad.addColorStop(1, '#0b1020');
          ctx.fillStyle = grad;
          ctx.fillRect(0, 0, w, h);

          // Moving glow orbs
          const x1 = w * 0.3 + Math.sin(t * 0.9) * 85;
          const y1 = h * 0.4 + Math.cos(t * 0.7) * 38;
          const rg1 = ctx.createRadialGradient(x1, y1, 10, x1, y1, 175);
          rg1.addColorStop(0, `${activeItem.accentHex}55`);
          rg1.addColorStop(1, 'rgba(0,0,0,0)');
          ctx.fillStyle = rg1;
          ctx.fillRect(0, 0, w, h);

          if (mode === 'video') {
            // Animated video stage frames & scene particles
            for (let i = 0; i < 6; i++) {
              const px = ((i * 120 + t * 55) % (w + 80)) - 40;
              const py = h * 0.25 + Math.sin(t * 1.4 + i) * 42;
              ctx.fillStyle = 'rgba(255,255,255,0.08)';
              ctx.beginPath();
              ctx.arc(px, py, 16 + (i % 3) * 8, 0, Math.PI * 2);
              ctx.fill();
            }
            // Animated center video card
            ctx.save();
            ctx.translate(w / 2, h * 0.44);
            ctx.rotate(Math.sin(t * 1.5) * 0.04);
            ctx.fillStyle = 'rgba(255,255,255,0.10)';
            ctx.strokeStyle = 'rgba(255,255,255,0.28)';
            ctx.lineWidth = 2;
            ctx.beginPath();
            ctx.roundRect(-84, -52, 168, 104, 18);
            ctx.fill();
            ctx.stroke();
            ctx.font = '46px sans-serif';
            ctx.textAlign = 'center';
            ctx.textBaseline = 'middle';
            ctx.fillText(activeItem.emoji, 0, -4);
            ctx.restore();
          } else {
            // Rotating vinyl/disc + equalizer bars
            ctx.save();
            ctx.translate(w / 2, h * 0.4);
            ctx.rotate(t * 0.8);
            ctx.fillStyle = '#14141d';
            ctx.strokeStyle = activeItem.accentHex;
            ctx.lineWidth = 4;
            ctx.beginPath();
            ctx.arc(0, 0, 56, 0, Math.PI * 2);
            ctx.fill();
            ctx.stroke();
            ctx.fillStyle = '#ffffff';
            ctx.beginPath();
            ctx.arc(0, 0, 14, 0, Math.PI * 2);
            ctx.fill();
            ctx.restore();

            ctx.font = '28px sans-serif';
            ctx.textAlign = 'center';
            ctx.textBaseline = 'middle';
            ctx.fillText(activeItem.emoji, w / 2, h * 0.4);
          }

          // Live dancing equalizer bars at bottom of video frame
          const barCount = 32;
          const gap = w / barCount;
          for (let i = 0; i < barCount; i++) {
            const amp = isPlaying
              ? 10 + Math.abs(Math.sin(t * 3.1 + i * 0.55)) * 42 + Math.abs(Math.cos(t * 1.7 + i * 0.9)) * 20
              : 6;
            ctx.fillStyle = i % 2 === 0 ? '#FF0000CC' : `${activeItem.accentHex}CC`;
            ctx.fillRect(i * gap + 3, h - amp - 6, Math.max(4, gap - 6), amp);
          }
        }
      }
      rafId = window.requestAnimationFrame(draw);
    };
    rafId = window.requestAnimationFrame(draw);
    return () => window.cancelAnimationFrame(rafId);
  }, [activeItem.accentHex, activeItem.emoji, isPlaying, mode]);

  const formatTimer = (sec: number) => {
    const s = Math.max(0, Math.floor(sec));
    const m = Math.floor(s / 60);
    const r = s % 60;
    return `${m}:${r.toString().padStart(2, '0')}`;
  };
  const progressPct = Math.min(100, Math.round((elapsedSec / Math.max(1, activeItem.durationSec)) * 100));

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-black/80 backdrop-blur-sm">
      <div
        className="w-full max-w-xl rounded-3xl border overflow-hidden shadow-2xl flex flex-col max-h-[92vh]"
        style={{ backgroundColor: '#0F0F0F', borderColor: `${theme.accent}AA` }}
      >
        {/* YouTube-style Header */}
        <div
          className="flex items-center gap-2.5 px-4 py-3 border-b"
          style={{ backgroundColor: '#18181B', borderColor: 'rgba(255,255,255,0.1)' }}
        >
          <div className="w-8 h-8 rounded-xl bg-[#FF0000] flex items-center justify-center text-white shrink-0 shadow">
            {mode === 'video' ? <Film className="w-4 h-4" /> : <Youtube className="w-4 h-4" />}
          </div>
          <div className="flex-1 min-w-0">
            <div className="text-sm font-bold text-white flex items-center gap-1.5">
              <span>YouTube {mode === 'video' ? 'Video' : 'Music'}</span>
              <span className="text-[10px] px-1.5 py-0.5 rounded bg-[#FF0000]/20 text-[#FF6B6B] font-semibold">
                {isPlaying ? 'PLAYING' : 'PAUSED'}
              </span>
            </div>
            <div className="text-xs text-white/60 truncate">{query}</div>
          </div>
          <button
            type="button"
            onClick={onOpenExternal}
            className="px-3 py-1.5 rounded-xl text-xs font-bold text-white cursor-pointer shrink-0 bg-[#FF0000] hover:bg-[#DC2626]"
          >
            YouTube pe kholo
          </button>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close YouTube Player"
            className="w-8 h-8 rounded-full flex items-center justify-center text-white/75 hover:text-white hover:bg-white/10 cursor-pointer shrink-0"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="px-4 py-2 text-[11px] font-medium bg-emerald-500/15 text-emerald-200 border-b border-emerald-400/25">
          YouTube Smart Player · Song aur Video Ready
        </div>

        {/* Interactive Video / Song Stage */}
        <div className="relative aspect-video w-full bg-black overflow-hidden shrink-0">
          <canvas ref={canvasRef} width={640} height={360} className="w-full h-full object-cover" />
          <div className="absolute top-3 left-3 flex items-center gap-2">
            <span className="px-2.5 py-1 rounded-lg bg-black/65 border border-white/15 text-[11px] font-semibold text-white">
              {mode === 'video' ? '🎬 HD Video Stream' : '🎵 Audio Stream'}
            </span>
          </div>
          <button
            type="button"
            onClick={onToggleSound}
            aria-label={soundOn ? 'Mute demo audio' : 'Unmute demo audio'}
            className="absolute top-3 right-3 px-2.5 py-1.5 rounded-lg bg-black/65 border border-white/15 text-[11px] text-white flex items-center gap-1 cursor-pointer"
          >
            {soundOn ? <Volume2 className="w-3.5 h-3.5 text-emerald-400" /> : <VolumeX className="w-3.5 h-3.5 text-white/60" />}
            <span>{soundOn ? 'Sound ON' : 'Muted'}</span>
          </button>

          {/* Bottom-overlay Info & Seekbar */}
          <div className="absolute inset-x-0 bottom-0 p-3 bg-gradient-to-t from-black/95 via-black/70 to-transparent space-y-2">
            <div className="text-sm font-bold text-white truncate">{activeItem.title}</div>
            <div className="flex items-center justify-between text-[11px] text-white/70">
              <span>{activeItem.channel} · {activeItem.viewsLabel}</span>
              <span className="font-mono">{formatTimer(elapsedSec)} / {activeItem.durationLabel}</span>
            </div>
            <div
              onClick={(e) => {
                const rect = e.currentTarget.getBoundingClientRect();
                const ratio = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
                setElapsedSec(Math.round(ratio * activeItem.durationSec));
              }}
              className="w-full h-1.5 rounded-full bg-white/25 overflow-hidden cursor-pointer"
            >
              <div
                className="h-full bg-[#FF0000] transition-all duration-300"
                style={{ width: `${progressPct}%` }}
              />
            </div>
          </div>
        </div>

        {/* Transport Controls */}
        <div className="flex items-center justify-between px-4 py-2.5 border-b border-white/10 bg-[#141418]">
          <div className="text-xs text-white/65">
            Track {safeIdx + 1} of {queue.length || 1}
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onPrev}
              aria-label="Previous"
              className="w-9 h-9 rounded-full bg-white/10 hover:bg-white/15 text-white flex items-center justify-center cursor-pointer"
            >
              <SkipBack className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={onTogglePlayPause}
              aria-label={isPlaying ? 'Pause' : 'Play'}
              className="w-11 h-11 rounded-full bg-[#FF0000] hover:bg-[#DC2626] text-white flex items-center justify-center shadow-lg cursor-pointer"
            >
              {isPlaying ? <Pause className="w-5 h-5" /> : <Play className="w-5 h-5 ml-0.5" />}
            </button>
            <button
              type="button"
              onClick={onNext}
              aria-label="Next"
              className="w-9 h-9 rounded-full bg-white/10 hover:bg-white/15 text-white flex items-center justify-center cursor-pointer"
            >
              <SkipForward className="w-4 h-4" />
            </button>
          </div>
          <button
            type="button"
            onClick={onNext}
            className="px-3 py-1.5 rounded-xl text-[11px] font-semibold bg-white/10 hover:bg-white/15 text-white cursor-pointer"
          >
            Agla {mode === 'video' ? 'Video' : 'Gaana'}
          </button>
        </div>

        {/* Up Next Queue */}
        <div className="overflow-y-auto p-3 space-y-2 max-h-44 bg-[#0F0F0F]">
          <div className="text-[11px] font-semibold uppercase tracking-wider text-white/50 px-1">
            Up Next · {mode === 'video' ? 'Videos' : 'Songs'}
          </div>
          {queue.map((item, idx) => {
            const active = idx === safeIdx;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => onSelectTrack(idx)}
                className="w-full flex items-center gap-3 p-2 rounded-xl border text-left transition-colors cursor-pointer"
                style={{
                  backgroundColor: active ? 'rgba(255,0,0,0.14)' : 'rgba(255,255,255,0.04)',
                  borderColor: active ? 'rgba(255,0,0,0.55)' : 'rgba(255,255,255,0.08)',
                }}
              >
                <div
                  className="w-10 h-10 rounded-lg flex items-center justify-center text-lg shrink-0"
                  style={{ backgroundColor: `${item.accentHex}33` }}
                >
                  {item.emoji}
                </div>
                <div className="flex-1 min-w-0">
                  <div className="text-xs font-bold text-white truncate">{item.title}</div>
                  <div className="text-[11px] text-white/55 truncate">
                    {item.channel} · {item.durationLabel}
                  </div>
                </div>
                {active && (
                  <span className="text-[10px] font-bold text-[#FF6B6B] shrink-0">
                    {isPlaying ? 'Playing' : 'Paused'}
                  </span>
                )}
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
};

export const WebWhatsAppDemoModal: React.FC<{
  recipient: string;
  message: string;
  theme: ZoyaTheme;
  onOpenWhatsApp: () => void;
  onClose: () => void;
}> = ({ recipient, message, theme, onOpenWhatsApp, onClose }) => (
  <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/75 backdrop-blur-sm">
    <div
      className="w-full max-w-md rounded-3xl border overflow-hidden shadow-2xl flex flex-col"
      style={{ backgroundColor: theme.bgMid, borderColor: `${theme.accent}AA` }}
    >
      <div
        className="flex items-center gap-2.5 px-4 py-3 border-b"
        style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
      >
        <div className="w-9 h-9 rounded-xl bg-emerald-600/25 border border-emerald-400/40 flex items-center justify-center text-emerald-300 shrink-0">
          <MessageSquare className="w-4 h-4" />
        </div>
        <div className="flex-1 min-w-0">
          <div className="text-sm font-bold text-white">WhatsApp Message Demo</div>
          <div className="text-xs text-white/65 truncate">To: {recipient || 'Contact'}</div>
        </div>
        <button
          type="button"
          onClick={onClose}
          aria-label="Close WhatsApp Demo"
          className="w-8 h-8 rounded-full flex items-center justify-center text-white/75 hover:text-white hover:bg-white/10 cursor-pointer shrink-0"
        >
          <X className="w-4 h-4" />
        </button>
      </div>

      <div className="px-4 py-2 text-[11px] bg-emerald-500/15 text-emerald-200 border-b border-emerald-400/25">
        WhatsApp Direct Message · Ready to Send
      </div>

      <div className="p-4 space-y-3">
        <div className="rounded-2xl p-3.5 border border-emerald-400/35 bg-emerald-950/35 space-y-2">
          <div className="flex items-center justify-between text-xs">
            <span className="font-bold text-emerald-300 flex items-center gap-1.5">
              <CheckCircle2 className="w-4 h-4" /> Recipient: {recipient || 'Contact'}
            </span>
            <span className="text-[11px] text-emerald-200/80 font-semibold">Demo Sent ✓✓</span>
          </div>
          <div className="rounded-xl bg-black/35 border border-white/10 px-3 py-2.5 text-sm text-white">
            {message || 'Hello!'}
          </div>
        </div>

        <div className="flex items-center gap-2.5">
          <button
            type="button"
            onClick={onOpenWhatsApp}
            className="flex-1 min-h-[44px] rounded-xl text-xs font-bold text-white flex items-center justify-center gap-1.5 cursor-pointer bg-emerald-600 hover:bg-emerald-500"
          >
            <Send className="w-4 h-4" /> WhatsApp pe Kholo
          </button>
          <button
            type="button"
            onClick={onClose}
            className="px-4 min-h-[44px] rounded-xl text-xs font-semibold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
          >
            Done
          </button>
        </div>
      </div>
    </div>
  </div>
);

export const WebPhotoCaptureModal: React.FC<{
  sessionId: number;
  theme: ZoyaTheme;
  onCaptured: (dataUrl: string) => void;
  onClose: () => void;
}> = ({ sessionId, theme, onCaptured, onClose }) => {
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const [cameraReady, setCameraReady] = useState(false);
  const [countdown, setCountdown] = useState<3 | 2 | 1 | null>(null);
  const [flashActive, setFlashActive] = useState(false);
  const [capturedUrl, setCapturedUrl] = useState<string | null>(null);
  const [phaseLabel, setPhaseLabel] = useState('Camera khul raha hai...');
  const [runCounter, setRunCounter] = useState(0);
  const capturedOnceRef = useRef(false);
  const onCapturedRef = useRef(onCaptured);
  onCapturedRef.current = onCaptured;

  useEffect(() => {
    let active = true;
    navigator.mediaDevices
      ?.getUserMedia({ video: { facingMode: 'user' }, audio: false })
      .then((stream) => {
        if (!active) {
          stream.getTracks().forEach((t) => t.stop());
          return;
        }
        streamRef.current = stream;
        if (videoRef.current) {
          videoRef.current.srcObject = stream;
        }
        setCameraReady(true);
      })
      .catch(() => {
        if (active) setCameraReady(false);
      });

    return () => {
      active = false;
      streamRef.current?.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    };
  }, [sessionId]);

  const createFallbackSnapshotDataUrl = (): string => {
    const canvas = document.createElement('canvas');
    canvas.width = 720;
    canvas.height = 540;
    const ctx = canvas.getContext('2d');
    if (ctx) {
      const grad = ctx.createLinearGradient(0, 0, 720, 540);
      grad.addColorStop(0, '#1f1135');
      grad.addColorStop(1, '#090d1f');
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, 720, 540);
      ctx.strokeStyle = 'rgba(255,255,255,0.28)';
      ctx.lineWidth = 4;
      ctx.strokeRect(36, 36, 648, 468);
      ctx.fillStyle = '#ffffff';
      ctx.font = 'bold 34px sans-serif';
      ctx.textAlign = 'center';
      ctx.fillText('Zoya Camera Snapshot 📸', 360, 240);
      ctx.fillStyle = 'rgba(255,255,255,0.72)';
      ctx.font = '20px sans-serif';
      ctx.fillText('Zoya Camera Photo • Saved to Gallery', 360, 290);
      ctx.fillText(new Date().toLocaleTimeString(), 360, 330);
    }
    return canvas.toDataURL('image/jpeg', 0.9);
  };

  const snapPhotoNow = () => {
    if (capturedOnceRef.current) return;
    capturedOnceRef.current = true;
    playCameraShutterClick();
    setFlashActive(true);
    window.setTimeout(() => setFlashActive(false), 260);

    let dataUrl = '';
    const video = videoRef.current;
    if (video && video.readyState >= 2 && video.videoWidth > 0) {
      const canvas = document.createElement('canvas');
      canvas.width = video.videoWidth;
      canvas.height = video.videoHeight;
      const ctx = canvas.getContext('2d');
      if (ctx) {
        ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
        dataUrl = canvas.toDataURL('image/jpeg', 0.9);
      }
    }
    if (!dataUrl) {
      dataUrl = createFallbackSnapshotDataUrl();
    }
    setCountdown(null);
    setPhaseLabel('Click! Photo Saved ✓');
    setCapturedUrl(dataUrl);
    onCapturedRef.current(dataUrl);
  };

  useEffect(() => {
    capturedOnceRef.current = false;
    setCapturedUrl(null);
    setCountdown(null);
    setPhaseLabel('Ok Boss, thik hai Boss, abhi khich deti hu...');

    const t1 = window.setTimeout(() => {
      setCountdown(3);
      setPhaseLabel('3...');
      playCameraCountdownBeep(3);
    }, 1700);
    const t2 = window.setTimeout(() => {
      setCountdown(2);
      setPhaseLabel('2...');
      playCameraCountdownBeep(2);
    }, 2700);
    const t3 = window.setTimeout(() => {
      setCountdown(1);
      setPhaseLabel('1...');
      playCameraCountdownBeep(1);
    }, 3700);
    const t4 = window.setTimeout(() => {
      snapPhotoNow();
    }, 4600);

    return () => {
      window.clearTimeout(t1);
      window.clearTimeout(t2);
      window.clearTimeout(t3);
      window.clearTimeout(t4);
    };
  }, [sessionId, runCounter]);

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/80 backdrop-blur-sm">
      <div
        className="w-full max-w-md rounded-3xl border overflow-hidden shadow-2xl flex flex-col"
        style={{ backgroundColor: theme.bgMid, borderColor: `${theme.accent}AA` }}
      >
        <div
          className="flex items-center gap-2.5 px-4 py-3 border-b"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <Camera className="w-5 h-5 shrink-0" style={{ color: theme.accent }} />
          <div className="flex-1 min-w-0">
            <div className="text-sm font-bold text-white">Zoya Camera · Auto Shot</div>
            <div className="text-xs text-white/65 truncate">{phaseLabel}</div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close Camera"
            className="w-8 h-8 rounded-full flex items-center justify-center text-white/75 hover:text-white hover:bg-white/10 cursor-pointer shrink-0"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="px-4 py-2 text-[11px] bg-emerald-500/15 text-emerald-200 border-b border-emerald-400/25">
          Zoya Auto-Countdown Camera Active
        </div>

        <div className="relative aspect-[4/3] w-full bg-black flex items-center justify-center overflow-hidden">
          {capturedUrl ? (
            <img src={capturedUrl} alt="Captured photo" className="w-full h-full object-cover" />
          ) : (
            <>
              <video
                ref={videoRef}
                autoPlay
                playsInline
                muted
                className={`w-full h-full object-cover ${cameraReady ? 'block' : 'hidden'}`}
              />
              {!cameraReady && (
                <div className="flex flex-col items-center justify-center text-center p-6 space-y-2">
                  <div
                    className="w-16 h-16 rounded-full flex items-center justify-center border-2 animate-pulse"
                    style={{ borderColor: theme.accent, backgroundColor: `${theme.accent}22` }}
                  >
                    <Camera className="w-8 h-8" style={{ color: theme.accent }} />
                  </div>
                  <div className="text-sm font-bold text-white">Camera Viewfinder</div>
                  <div className="text-xs text-white/60">Smile Boss! Photo click ho rahi hai...</div>
                </div>
              )}
            </>
          )}

          {countdown !== null && !capturedUrl && (
            <div className="absolute inset-0 flex items-center justify-center bg-black/30 pointer-events-none">
              <div
                className="w-24 h-24 rounded-full flex items-center justify-center text-5xl font-extrabold text-white border-4 shadow-2xl"
                style={{ backgroundColor: `${theme.accent}CC`, borderColor: '#ffffff' }}
              >
                {countdown}
              </div>
            </div>
          )}

          {flashActive && <div className="absolute inset-0 bg-white pointer-events-none" />}
        </div>

        <div className="p-4 flex items-center gap-2.5">
          {capturedUrl ? (
            <>
              <a
                href={capturedUrl}
                download={`zoya_photo_${Date.now()}.jpg`}
                className="flex-1 min-h-[44px] rounded-xl text-xs font-bold text-white flex items-center justify-center gap-1.5 cursor-pointer"
                style={{ backgroundColor: theme.accent }}
              >
                <Download className="w-4 h-4" /> Save / Gallery
              </a>
              <button
                type="button"
                onClick={() => setRunCounter((c) => c + 1)}
                className="px-4 min-h-[44px] rounded-xl text-xs font-semibold text-white bg-white/10 hover:bg-white/15 flex items-center gap-1.5 cursor-pointer"
              >
                <RotateCcw className="w-4 h-4" /> Retake
              </button>
              <button
                type="button"
                onClick={onClose}
                className="px-4 min-h-[44px] rounded-xl text-xs font-semibold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
              >
                Done
              </button>
            </>
          ) : (
            <button
              type="button"
              onClick={snapPhotoNow}
              className="w-full min-h-[44px] rounded-xl text-xs font-bold text-white flex items-center justify-center gap-1.5 cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              <Camera className="w-4 h-4" /> Click Now ({countdown ?? 'Ready'})
            </button>
          )}
        </div>
      </div>
    </div>
  );
};

export const PhoneCoolerScreen: React.FC<{
  theme: ZoyaTheme;
  cooledRecently: boolean;
  onBack: () => void;
  onCoolPhone: (closedApps: string[]) => void;
}> = ({ theme, cooledRecently, onBack, onCoolPhone }) => {
  const [apps, setApps] = useState(() => (cooledRecently ? [] : PREVIEW_COOLER_APPS));
  const [selectedIds, setSelectedIds] = useState<Record<string, boolean>>(() => {
    const map: Record<string, boolean> = {};
    PREVIEW_COOLER_APPS.forEach((a) => {
      map[a.id] = true;
    });
    return map;
  });
  const [isCooling, setIsCooling] = useState(false);
  const [tempC, setTempC] = useState<number>(cooledRecently ? 34.4 : 41.2);
  const [cooledBanner, setCooledBanner] = useState<boolean>(cooledRecently);

  const selectedApps = apps.filter((a) => selectedIds[a.id]);
  const totalRam = selectedApps.reduce((acc, a) => acc + a.ramMb, 0);
  const isHot = tempC >= 38.5;

  const handleThandaKaro = () => {
    if (isCooling) return;
    setIsCooling(true);
    const closedNames = selectedApps.map((a) => a.name);
    window.setTimeout(() => {
      setApps((prev) => prev.filter((a) => !selectedIds[a.id]));
      setTempC(34.4);
      setCooledBanner(true);
      setIsCooling(false);
      onCoolPhone(closedNames);
    }, 1100);
  };

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar
        title="Phone Cooler"
        subtitle="Faltu background apps band karo"
        onBack={onBack}
      />
      <div className="flex-1 overflow-y-auto p-4 space-y-3.5">
        <div
          className="rounded-2xl px-3.5 py-2.5 border text-xs text-emerald-200 leading-relaxed"
          style={{ backgroundColor: 'rgba(16, 185, 129, 0.12)', borderColor: 'rgba(16, 185, 129, 0.4)' }}
        >
          Background Apps & Thermal Monitor — Faltu apps band karke phone thanda karein.
        </div>

        <div
          className="rounded-3xl p-5 border flex flex-col items-center text-center space-y-2"
          style={{
            backgroundColor: theme.surface,
            borderColor: isHot ? 'rgba(249, 115, 22, 0.65)' : 'rgba(16, 185, 129, 0.6)',
          }}
        >
          <div
            className="w-20 h-20 rounded-full flex items-center justify-center border-2"
            style={{
              backgroundColor: isHot ? 'rgba(249, 115, 22, 0.16)' : 'rgba(14, 165, 233, 0.16)',
              borderColor: isHot ? '#F97316' : '#38BDF8',
            }}
          >
            {isHot ? (
              <Flame className="w-9 h-9 text-orange-400" />
            ) : (
              <Snowflake className="w-9 h-9 text-sky-400" />
            )}
          </div>
          <div className="text-3xl font-black text-white tabular-nums">{tempC.toFixed(1)}°C</div>
          <div
            className="text-xs font-bold"
            style={{ color: isHot ? '#FB923C' : '#34D399' }}
          >
            {isCooling
              ? 'Cooling down... Faltu apps band ho rahi hain'
              : isHot
                ? 'Phone Garam Hai · Thanda Karna Zaroori Hai'
                : 'Phone Cool & Normal Hai ✅'}
          </div>
          {cooledBanner && (
            <div className="text-xs text-emerald-300 font-semibold">
              Ho gaya Boss, phone thanda kar diya hai!
            </div>
          )}
        </div>

        <div
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="flex items-center justify-between">
            <span className="text-sm font-bold text-white">
              Faltu / Background Apps ({apps.length})
            </span>
            <span className="text-xs text-white/60 tabular-nums">{totalRam} MB RAM</span>
          </div>

          {apps.length === 0 ? (
            <div className="py-6 text-center space-y-2">
              <CheckCircle2 className="w-9 h-9 text-emerald-400 mx-auto" />
              <div className="text-sm font-semibold text-white">Sab faltu apps band ho chuki hain!</div>
              <button
                type="button"
                onClick={() => {
                  setApps(PREVIEW_COOLER_APPS);
                  setTempC(41.2);
                  setCooledBanner(false);
                }}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
              >
                Re-Scan Background Apps
              </button>
            </div>
          ) : (
            <div className="space-y-2">
              {apps.map((app) => {
                const checked = Boolean(selectedIds[app.id]);
                return (
                  <button
                    key={app.id}
                    type="button"
                    onClick={() =>
                      setSelectedIds((prev) => ({ ...prev, [app.id]: !prev[app.id] }))
                    }
                    className="w-full flex items-center gap-3 p-3 rounded-xl border text-left transition-colors cursor-pointer"
                    style={{
                      backgroundColor: checked ? 'rgba(14, 165, 233, 0.12)' : 'rgba(255,255,255,0.03)',
                      borderColor: checked ? 'rgba(56, 189, 248, 0.5)' : theme.surfaceBorder,
                    }}
                  >
                    <span
                      className="w-5 h-5 rounded-md flex items-center justify-center border text-xs font-bold shrink-0"
                      style={{
                        backgroundColor: checked ? '#0EA5E9' : 'transparent',
                        borderColor: checked ? '#38BDF8' : 'rgba(255,255,255,0.3)',
                        color: '#fff',
                      }}
                    >
                      {checked ? '✓' : ''}
                    </span>
                    <div className="flex-1 min-w-0">
                      <div className="text-xs font-bold text-white truncate">{app.name}</div>
                      <div className="text-[11px] text-white/55 truncate">{app.reason}</div>
                    </div>
                    <div className="text-right shrink-0">
                      <div className="text-xs font-bold text-orange-300 tabular-nums">+{app.tempImpactC}°C</div>
                      <div className="text-[10px] text-white/55 tabular-nums">{app.ramMb} MB</div>
                    </div>
                  </button>
                );
              })}
            </div>
          )}
        </div>

        <button
          type="button"
          disabled={isCooling || selectedApps.length === 0}
          onClick={handleThandaKaro}
          className="w-full py-3.5 rounded-2xl text-sm font-extrabold text-white shadow-lg flex items-center justify-center gap-2 disabled:opacity-50 cursor-pointer"
          style={{
            background: 'linear-gradient(90deg, #0284C7, #06B6D4)',
          }}
        >
          <Snowflake className="w-4 h-4" />
          {isCooling ? 'Thanda kar rahi hu...' : `Thanda Karo (${selectedApps.length} Apps Band Karein)`}
        </button>
      </div>
    </div>
  );
};

export const ScreenScannerScreen: React.FC<{
  theme: ZoyaTheme;
  permissionEnabled: boolean;
  selectedScene: ScreenSceneType;
  scanContext: ScreenScanContext;
  lastScanText: string | null;
  downloadTracker: DownloadTrackerState;
  screenshots: CapturedScreenshotItem[];
  onBack: () => void;
  onTogglePermission: (enabled: boolean) => void;
  onSelectScene: (scene: ScreenSceneType) => void;
  onScanScreen: () => void;
  onReadPageText: () => void;
  onTakeScreenshot: () => void;
  onUpdateDownloadTracker: (patch: Partial<DownloadTrackerState>) => void;
  onWatchDownloadComplete: () => void;
  onCheckDownloadStatus: () => void;
}> = ({
  theme,
  permissionEnabled,
  selectedScene,
  scanContext,
  lastScanText,
  downloadTracker,
  screenshots,
  onBack,
  onTogglePermission,
  onSelectScene,
  onScanScreen,
  onReadPageText,
  onTakeScreenshot,
  onUpdateDownloadTracker,
  onWatchDownloadComplete,
  onCheckDownloadStatus,
}) => {
  const [isScanningAnim, setIsScanningAnim] = useState(false);

  const handleScanClick = () => {
    setIsScanningAnim(true);
    window.setTimeout(() => setIsScanningAnim(false), 650);
    onScanScreen();
  };

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Screen Scanner & Download" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-3.5">
        <div
          className="rounded-2xl px-4 py-2.5 text-xs font-semibold border"
          style={{ backgroundColor: 'rgba(16, 185, 129, 0.14)', borderColor: 'rgba(16, 185, 129, 0.45)', color: '#A7F3D0' }}
        >
          Zoya Screen Scanner Active — Accessibility + Screen Capture ready
        </div>

        {/* Permission Gate Card */}
        <div
          className="rounded-2xl p-4 border space-y-2.5"
          style={{
            backgroundColor: permissionEnabled ? 'rgba(14, 58, 38, 0.72)' : theme.surface,
            borderColor: permissionEnabled ? 'rgba(16, 185, 129, 0.55)' : theme.accent,
          }}
        >
          <div className="flex items-center gap-3">
            <span
              className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0"
              style={{ backgroundColor: permissionEnabled ? '#10B981' : theme.accent }}
            >
              <ScanEye className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <div className="text-sm font-bold text-white">Screen Dekhne Ki Permission</div>
              <div className="text-xs text-white/65">
                {permissionEnabled
                  ? 'Permission ON hai — Zoya ab real-time screen scan & screenshot kar sakti hai'
                  : 'Permission OFF hai — "Boss, pehle Screen Permission ON karo"'}
              </div>
            </div>
          </div>
          <button
            type="button"
            onClick={() => onTogglePermission(!permissionEnabled)}
            className="w-full py-2.5 px-4 rounded-xl text-xs font-extrabold text-white cursor-pointer"
            style={{ backgroundColor: permissionEnabled ? '#10B981' : theme.accent }}
          >
            {permissionEnabled
              ? 'Screen Dekhne Ki Permission ON Hai ✅ (Tap to Turn OFF)'
              : 'Screen Dekhne Ki Permission ON Karo'}
          </button>
        </div>

        {/* Scene / App Switcher */}
        <div
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold text-white">Active App / Screen Context</span>
            <span className="text-[11px] font-semibold" style={{ color: theme.accent }}>
              {selectedScene === 'AUTO' ? `Auto (${scanContext.appName})` : scanContext.appName}
            </span>
          </div>

          <div className="flex flex-wrap gap-1.5">
            {(['AUTO', ...SCREEN_DEMO_SCENES.map((s) => s.id)] as ScreenSceneType[]).map((sc) => {
              const active = selectedScene === sc;
              const label =
                sc === 'AUTO'
                  ? 'Auto (Live)'
                  : SCREEN_DEMO_SCENES.find((d) => d.id === sc)?.label || sc;
              return (
                <button
                  key={sc}
                  type="button"
                  onClick={() => onSelectScene(sc)}
                  className="px-3 py-1.5 rounded-xl text-xs font-semibold border transition-all cursor-pointer"
                  style={{
                    backgroundColor: active ? theme.accent : 'rgba(255,255,255,0.05)',
                    borderColor: active ? theme.accent : 'rgba(255,255,255,0.12)',
                    color: '#FFFFFF',
                  }}
                >
                  {label}
                </button>
              );
            })}
          </div>

          <div
            className="rounded-xl p-3.5 border space-y-1.5 relative overflow-hidden"
            style={{ backgroundColor: 'rgba(0,0,0,0.32)', borderColor: 'rgba(255,255,255,0.12)' }}
          >
            {isScanningAnim && (
              <div
                className="absolute inset-x-0 top-0 h-1 animate-pulse"
                style={{ backgroundColor: theme.accent }}
              />
            )}
            <div className="text-xs font-bold text-white flex items-center justify-between">
              <span>Screen: {scanContext.appName}</span>
              <span className="text-[11px] text-white/55">{scanContext.detailSummary}</span>
            </div>
            <p className="text-xs text-white/80 leading-relaxed">{scanContext.pageText}</p>
            <div className="text-[11px] text-emerald-300/90 pt-1">
              Expected Scan Summary: "{buildScreenScanSummary(scanContext)}"
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
            <button
              type="button"
              onClick={handleScanClick}
              className="py-2.5 px-3 rounded-xl text-xs font-bold text-white flex items-center justify-center gap-1.5 cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              <ScanEye className="w-4 h-4" />
              Screen Scan Karo
            </button>
            <button
              type="button"
              onClick={onReadPageText}
              className="py-2.5 px-3 rounded-xl text-xs font-bold text-white bg-white/10 hover:bg-white/15 border border-white/15 flex items-center justify-center gap-1.5 cursor-pointer"
            >
              <Volume2 className="w-4 h-4" />
              Page Text Padho
            </button>
            <button
              type="button"
              onClick={onTakeScreenshot}
              className="py-2.5 px-3 rounded-xl text-xs font-bold text-white bg-white/10 hover:bg-white/15 border border-white/15 flex items-center justify-center gap-1.5 cursor-pointer"
            >
              <Camera className="w-4 h-4" />
              Screenshot Lo
            </button>
          </div>

          {lastScanText && (
            <div className="rounded-xl p-3 border border-emerald-400/35 bg-emerald-500/10 text-xs text-emerald-100">
              <div className="font-bold mb-0.5">Zoya Spoken Result:</div>
              <div>{lastScanText}</div>
            </div>
          )}
        </div>

        {/* Download Tracker Section */}
        <div
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Download className="w-4 h-4" style={{ color: theme.accent }} />
              <span className="text-sm font-bold text-white">Download Tracker</span>
            </div>
            <span className="text-xs font-extrabold tabular-nums text-emerald-300">
              {downloadTracker.active ? `${Math.round(downloadTracker.progress)}%` : 'Idle'}
            </span>
          </div>

          <div
            className="rounded-xl px-3 py-2 text-[11px] font-semibold border"
            style={{ backgroundColor: 'rgba(14, 165, 233, 0.12)', borderColor: 'rgba(56, 189, 248, 0.35)', color: '#BAE6FD' }}
          >
            Real-Time Download Progress Tracker
          </div>

          <div className="space-y-1.5">
            <div className="flex items-center justify-between text-xs text-white/80">
              <span className="truncate font-semibold">{downloadTracker.fileName}</span>
              <span className="tabular-nums font-bold">{Math.round(downloadTracker.progress)}%</span>
            </div>
            <div className="h-2.5 rounded-full bg-white/10 overflow-hidden">
              <div
                className="h-full rounded-full transition-all duration-300"
                style={{
                  width: `${Math.max(0, Math.min(100, downloadTracker.progress))}%`,
                  backgroundColor: downloadTracker.progress >= 100 ? '#10B981' : theme.accent,
                }}
              />
            </div>
            <input
              type="range"
              min={0}
              max={100}
              value={Math.round(downloadTracker.progress)}
              onChange={(e) => {
                const val = Number(e.target.value);
                onUpdateDownloadTracker({ active: true, progress: val, isSimulating: false });
              }}
              className="w-full accent-orange-500 cursor-pointer"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
            <button
              type="button"
              onClick={onCheckDownloadStatus}
              className="py-2 px-3 rounded-xl text-xs font-bold text-white bg-white/10 hover:bg-white/15 border border-white/15 cursor-pointer"
            >
              Download % Puchho ({Math.round(downloadTracker.progress)}%)
            </button>
            <button
              type="button"
              onClick={onWatchDownloadComplete}
              className="py-2 px-3 rounded-xl text-xs font-bold text-white cursor-pointer"
              style={{ backgroundColor: downloadTracker.notifyOnComplete ? '#10B981' : theme.accent }}
            >
              {downloadTracker.notifyOnComplete
                ? 'Watching: 100% Hone Pe Batayegi ✅'
                : 'Complete Hone Pe Batana'}
            </button>
          </div>

          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() =>
                onUpdateDownloadTracker({
                  active: true,
                  progress: downloadTracker.progress >= 100 ? 45 : downloadTracker.progress,
                  isSimulating: !downloadTracker.isSimulating,
                })
              }
              className="px-3 py-1.5 rounded-xl text-xs font-semibold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
            >
              {downloadTracker.isSimulating ? 'Pause Progress' : 'Auto Progress 45% → 100%'}
            </button>
            <button
              type="button"
              onClick={() =>
                onUpdateDownloadTracker({
                  active: true,
                  progress: 45,
                  isSimulating: false,
                  notifyOnComplete: false,
                })
              }
              className="px-3 py-1.5 rounded-xl text-xs font-semibold text-white/80 bg-white/5 hover:bg-white/10 cursor-pointer"
            >
              Reset 45%
            </button>
          </div>

          <div className="text-[11px] text-white/60">
            Voice Check: "{buildDownloadStatusReply(downloadTracker)}"
          </div>
        </div>

        {/* Captured Screenshots Gallery */}
        <div
          className="rounded-2xl p-4 border space-y-2.5"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="flex items-center justify-between">
            <span className="text-sm font-bold text-white">Screenshot Gallery ({screenshots.length})</span>
            <span className="text-[11px] text-white/55">Voice: "Zoya, Screenshot lo"</span>
          </div>
          {screenshots.length === 0 ? (
            <div className="text-xs text-white/55 py-2">
              Abhi koi screenshot nahi liya gaya hai. "Screenshot Lo" dabaiye ya boliye.
            </div>
          ) : (
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5">
              {screenshots.map((shot) => (
                <div
                  key={shot.id}
                  className="rounded-xl overflow-hidden border border-white/15 bg-black/40 flex flex-col"
                >
                  <img
                    src={shot.dataUrl}
                    alt={shot.title}
                    className="w-full h-28 object-cover object-top"
                  />
                  <div className="p-2 flex items-center justify-between gap-1">
                    <span className="text-[10px] text-white/80 truncate">{shot.sceneLabel}</span>
                    <a
                      href={shot.dataUrl}
                      download={`Zoya_Screenshot_${shot.timestamp}.png`}
                      className="text-[10px] font-bold hover:underline shrink-0"
                      style={{ color: theme.accent }}
                    >
                      Save
                    </a>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export const WebPlayStoreDownloadModal: React.FC<{
  download: PlayStoreDownloadState;
  theme: ZoyaTheme;
  onWatchToggle: () => void;
  onOpenExternalPlayStore: () => void;
  onOpenApp: () => void;
  onClose: () => void;
}> = ({
  download,
  theme,
  onWatchToggle,
  onOpenExternalPlayStore,
  onOpenApp,
  onClose,
}) => {
  const isCompleted = download.status === 'COMPLETED' || download.progress >= 100;
  const pct = Math.max(0, Math.min(100, Math.round(download.progress)));
  const statusLabel =
    download.status === 'SEARCHING'
      ? 'Play Store par app khoj rahi hai...'
      : download.status === 'DOWNLOADING'
        ? `Downloading ${pct}% · ${download.sizeMb}`
        : download.status === 'INSTALLING'
          ? 'Installing on device...'
          : 'Installed & Ready';

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3.5 sm:p-4 bg-black/80 backdrop-blur-sm">
      <div
        className="w-full max-w-md rounded-3xl border overflow-hidden shadow-2xl flex flex-col"
        style={{ backgroundColor: '#12151C', borderColor: `${theme.accent}AA` }}
      >
        {/* Google Play Store style header */}
        <div className="flex items-center gap-2.5 px-4 py-3 border-b border-white/10 bg-[#1B1F2A]">
          <div className="w-9 h-9 rounded-xl bg-[#01875F]/25 border border-[#01875F]/50 flex items-center justify-center text-[#34D399] shrink-0">
            <Play className="w-4 h-4 fill-current" />
          </div>
          <div className="flex-1 min-w-0">
            <div className="flex items-center gap-2">
              <span className="text-sm font-bold text-white">Google Play Store</span>
              <span
                className={`text-[10px] px-2 py-0.5 rounded font-bold ${
                  isCompleted
                    ? 'bg-emerald-500/20 text-emerald-300'
                    : 'bg-sky-500/20 text-sky-300'
                }`}
              >
                {isCompleted ? 'INSTALLED' : 'DOWNLOADING'}
              </span>
            </div>
            <div className="text-[11px] text-white/60 truncate">{statusLabel}</div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close Play Store"
            className="w-8 h-8 rounded-full flex items-center justify-center text-white/75 hover:text-white hover:bg-white/10 cursor-pointer shrink-0"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Honest Preview Notice */}
        <div className="px-4 py-2 text-[11px] font-medium bg-amber-500/15 text-amber-200 border-b border-amber-400/25">
          {PLAY_STORE_PREVIEW_NOTICE}
        </div>

        {/* App Details + Live Download Progress */}
        <div className="p-4 space-y-4">
          <div className="flex items-center gap-3.5">
            <div
              className="w-16 h-16 rounded-2xl border border-white/20 flex items-center justify-center text-3xl shadow-lg shrink-0"
              style={{
                background: `linear-gradient(135deg, ${download.accentHex}CC, rgba(15,23,42,0.9))`,
              }}
            >
              {download.emoji}
            </div>
            <div className="flex-1 min-w-0">
              <div className="text-base font-bold text-white truncate">{download.appName}</div>
              <div className="text-xs text-emerald-400 font-medium truncate">
                {download.developer}
              </div>
              <div className="flex items-center gap-2 text-[11px] text-white/60 mt-1">
                <span>{download.rating}</span>
                <span>·</span>
                <span>{download.downloads}</span>
                <span>·</span>
                <span>{download.sizeMb}</span>
              </div>
            </div>
          </div>

          {/* Progress Bar */}
          <div className="rounded-2xl p-3.5 border border-white/10 bg-black/35 space-y-2.5">
            <div className="flex items-center justify-between text-xs">
              <span className="font-semibold text-white/85 flex items-center gap-1.5">
                {!isCompleted ? (
                  <Loader2 className="w-3.5 h-3.5 animate-spin text-[#34D399]" />
                ) : (
                  <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                )}
                {statusLabel}
              </span>
              <span className="font-bold text-emerald-300 tabular-nums">{pct}%</span>
            </div>
            <div className="w-full h-2.5 rounded-full bg-white/10 overflow-hidden">
              <div
                className="h-full rounded-full transition-all duration-300"
                style={{
                  width: `${Math.max(4, pct)}%`,
                  background: isCompleted
                    ? '#10B981'
                    : 'linear-gradient(90deg, #01875F, #34D399)',
                }}
              />
            </div>
            {isCompleted && (
              <div className="text-xs text-emerald-200 font-medium pt-0.5">
                Ho gaya Boss, {download.appName} Download ho gaya hai, khol du kya?
              </div>
            )}
          </div>

          {/* Action Buttons */}
          <div className="flex flex-wrap items-center gap-2.5">
            {isCompleted ? (
              <button
                type="button"
                onClick={onOpenApp}
                className="flex-1 min-h-[44px] rounded-xl text-xs font-bold text-white flex items-center justify-center gap-1.5 cursor-pointer bg-[#01875F] hover:bg-[#059669]"
              >
                <Play className="w-4 h-4" /> Open {download.appName}
              </button>
            ) : (
              <button
                type="button"
                onClick={onWatchToggle}
                className={`flex-1 min-h-[44px] rounded-xl text-xs font-bold text-white flex items-center justify-center gap-1.5 cursor-pointer ${
                  download.watchRequested
                    ? 'bg-emerald-700 hover:bg-emerald-600'
                    : 'bg-[#01875F] hover:bg-[#059669]'
                }`}
              >
                <BellRing className="w-4 h-4" />
                {download.watchRequested ? 'Alert ON · Hote hi bataungi' : 'Hote hi batana'}
              </button>
            )}

            <button
              type="button"
              onClick={onOpenExternalPlayStore}
              className="px-3.5 min-h-[44px] rounded-xl text-xs font-semibold text-white bg-white/10 hover:bg-white/15 flex items-center gap-1.5 cursor-pointer"
            >
              <ExternalLink className="w-3.5 h-3.5" /> Play Store
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export const WebHiddenModeOverlay: React.FC<{
  theme: ZoyaTheme;
  isListening: boolean;
  onVoiceTap: () => void;
  onCommandSubmit: (cmd: string) => void;
  onUnhide: () => void;
}> = ({ theme, isListening, onVoiceTap, onCommandSubmit, onUnhide }) => {
  const [cmdText, setCmdText] = useState('');
  const drawerApps = [
    { name: 'Phone', emoji: '📞' },
    { name: 'WhatsApp', emoji: '💬' },
    { name: 'YouTube', emoji: '▶️' },
    { name: 'Gallery', emoji: '🖼️' },
    { name: 'Camera', emoji: '📷' },
    { name: 'Chrome', emoji: '🌐' },
    { name: 'Play Store', emoji: '🛍️' },
    { name: 'Settings', emoji: '⚙️' },
  ];

  return (
    <div className="fixed inset-0 z-50 flex flex-col justify-between bg-gradient-to-b from-[#090D16] via-[#0F172A] to-[#050811] p-4 sm:p-6 overflow-y-auto">
      <div className="w-full max-w-md mx-auto space-y-4">
        <div className="rounded-2xl p-3.5 bg-slate-900/90 border border-white/15 flex items-center justify-between gap-3">
          <div className="flex items-center gap-2.5 min-w-0">
            <div className="w-9 h-9 rounded-xl bg-amber-500/20 border border-amber-400/40 flex items-center justify-center shrink-0">
              <EyeOff className="w-4 h-4 text-amber-300" />
            </div>
            <div className="min-w-0">
              <div className="text-sm font-bold text-white truncate">Hide Mode ON · Zoya Chhup Gayi</div>
              <div className="text-[11px] text-white/60 truncate">
                App List se Zoya icon gayab ho gaya hai
              </div>
            </div>
          </div>
          <span className="text-[10px] font-bold px-2 py-1 rounded bg-white/10 text-amber-200 shrink-0">
            STEALTH
          </span>
        </div>

        <div className="rounded-xl px-3.5 py-2 text-[11px] font-medium bg-amber-500/15 border border-amber-400/30 text-amber-200">
          {HIDE_SOS_PREVIEW_NOTICE}
        </div>

        {/* Simulated Phone App List showing Zoya removed */}
        <div className="rounded-3xl p-4 bg-white/[0.04] border border-white/10 space-y-3">
          <div className="flex items-center justify-between text-xs text-white/65">
            <span className="font-semibold">Phone App List (Drawer)</span>
            <span className="text-emerald-300 text-[11px]">Zoya Not Listed</span>
          </div>
          <div className="grid grid-cols-4 gap-3 pt-1">
            {drawerApps.map((app) => (
              <div key={app.name} className="flex flex-col items-center gap-1.5">
                <div className="w-12 h-12 rounded-2xl bg-white/10 border border-white/15 flex items-center justify-center text-xl">
                  {app.emoji}
                </div>
                <span className="text-[10px] text-white/75 text-center truncate w-full">
                  {app.name}
                </span>
              </div>
            ))}
          </div>
          <div className="mt-2 rounded-xl px-3 py-2 border border-dashed border-white/20 bg-black/30 text-[11px] text-white/55 text-center">
            Zoya AI ab App List me nahi dikh rahi hai — Background voice service active hai
          </div>
        </div>
      </div>

      {/* Voice / Command Bar to summon Zoya back */}
      <div className="w-full max-w-md mx-auto mt-4 rounded-2xl p-3.5 bg-slate-900/95 border border-white/15 space-y-2.5">
        <div className="text-xs text-white/75 text-center">
          Wapas laane ke liye bolein ya likhein:{' '}
          <span className="font-bold text-white">&ldquo;Zoya, Wapas aao&rdquo;</span>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onVoiceTap}
            aria-label="Speak Zoya Wapas Aao"
            className="w-11 h-11 rounded-xl flex items-center justify-center text-white shrink-0 cursor-pointer"
            style={{ backgroundColor: isListening ? '#10B981' : theme.accent }}
          >
            <Mic className="w-4 h-4" />
          </button>
          <input
            type="text"
            value={cmdText}
            onChange={(e) => setCmdText(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && cmdText.trim()) {
                onCommandSubmit(cmdText.trim());
                setCmdText('');
              }
            }}
            placeholder='Type "Zoya, Wapas aao"...'
            className="flex-1 min-w-0 rounded-xl px-3 py-2.5 bg-black/35 border border-white/15 text-xs text-white focus:outline-none"
          />
          <button
            type="button"
            onClick={() => {
              if (cmdText.trim()) {
                onCommandSubmit(cmdText.trim());
                setCmdText('');
              } else {
                onUnhide();
              }
            }}
            className="px-3.5 h-11 rounded-xl text-xs font-bold text-white flex items-center gap-1.5 shrink-0 cursor-pointer"
            style={{ backgroundColor: theme.accent }}
          >
            <Eye className="w-3.5 h-3.5" /> Wapas Aao
          </button>
        </div>
      </div>
    </div>
  );
};

export const WebSosEmergencyModal: React.FC<{
  sos: SosDispatchState;
  theme: ZoyaTheme;
  onSendWhatsApp: () => void;
  onClose: () => void;
}> = ({ sos, theme, onSendWhatsApp, onClose }) => {
  const isSent = sos.stage === 'SENT';
  const coordsLabel = `${sos.latitude.toFixed(4)}° N, ${sos.longitude.toFixed(4)}° E`;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3.5 sm:p-4 bg-black/85 backdrop-blur-sm">
      <div
        className="w-full max-w-md rounded-3xl border overflow-hidden shadow-2xl flex flex-col"
        style={{ backgroundColor: '#160B0F', borderColor: '#EF4444AA' }}
      >
        {/* SOS Emergency Header */}
        <div className="flex items-center gap-2.5 px-4 py-3 border-b border-red-500/25 bg-red-950/60">
          <div className="w-9 h-9 rounded-xl bg-red-500/25 border border-red-400/60 flex items-center justify-center text-red-300 shrink-0">
            <AlertTriangle className="w-4 h-4" />
          </div>
          <div className="flex-1 min-w-0">
            <div className="flex items-center gap-2">
              <span className="text-sm font-bold text-white">SOS Emergency Alert</span>
              <span
                className={`text-[10px] px-2 py-0.5 rounded font-bold ${
                  isSent ? 'bg-emerald-500/25 text-emerald-300' : 'bg-red-500/30 text-red-200'
                }`}
              >
                {isSent ? 'LOCATION SENT ✓' : sos.stage}
              </span>
            </div>
            <div className="text-[11px] text-red-200/80 truncate">{sos.statusLabel}</div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close SOS"
            className="w-8 h-8 rounded-full flex items-center justify-center text-white/75 hover:text-white hover:bg-white/10 cursor-pointer shrink-0"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Exact Preview Notice */}
        <div className="px-4 py-2 text-[11px] font-medium bg-amber-500/15 text-amber-200 border-b border-amber-400/25">
          {HIDE_SOS_PREVIEW_NOTICE}
        </div>

        <div className="p-4 space-y-3.5">
          {/* Live Location Visual Pin Card */}
          <div className="rounded-2xl p-3.5 border border-red-400/25 bg-black/40 space-y-2.5">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <span className="w-8 h-8 rounded-xl bg-red-500/20 flex items-center justify-center text-red-300">
                  <MapPin className="w-4 h-4" />
                </span>
                <div>
                  <div className="text-xs font-bold text-white">Live GPS Location</div>
                  <div className="text-[11px] text-white/65 tabular-nums">{coordsLabel}</div>
                </div>
              </div>
              <span className="text-[10px] text-emerald-300 font-semibold">
                ±{sos.accuracyMeters}m
              </span>
            </div>
            <div className="rounded-xl px-3 py-2 bg-white/5 border border-white/10 text-[11px] text-sky-300 break-all">
              {sos.mapUrl}
            </div>
          </div>

          {/* Recipient & Dispatch Progress */}
          <div className="rounded-2xl p-3.5 border border-white/10 bg-black/35 space-y-2">
            <div className="flex items-center justify-between text-xs">
              <span className="text-white/70">Emergency Contact</span>
              <span className="font-bold text-white">{sos.recipient}</span>
            </div>

            <div className="space-y-1.5 pt-1">
              <div className="flex items-center justify-between text-xs">
                <span className="text-white/80 flex items-center gap-1.5">
                  {sos.smsSent ? (
                    <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" />
                  ) : (
                    <Loader2 className="w-3.5 h-3.5 animate-spin text-amber-300" />
                  )}
                  Emergency SMS Dispatch
                </span>
                <span className={sos.smsSent ? 'text-emerald-300 font-semibold' : 'text-amber-200'}>
                  {sos.smsSent ? 'Sent ✓' : 'Sending...'}
                </span>
              </div>

              <div className="flex items-center justify-between text-xs">
                <span className="text-white/80 flex items-center gap-1.5">
                  {sos.whatsappSent ? (
                    <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" />
                  ) : (
                    <Loader2 className="w-3.5 h-3.5 animate-spin text-amber-300" />
                  )}
                  WhatsApp Live Location
                </span>
                <span className={sos.whatsappSent ? 'text-emerald-300 font-semibold' : 'text-amber-200'}>
                  {sos.whatsappSent ? 'Sent ✓' : 'Sending...'}
                </span>
              </div>
            </div>

            {isSent && (
              <div className="text-xs text-emerald-300 font-semibold pt-1">
                Ho gaya Boss, Location {sos.recipient} ko bhej di hai
              </div>
            )}
          </div>

          <div className="flex items-center gap-2.5">
            <button
              type="button"
              onClick={onSendWhatsApp}
              className="flex-1 min-h-[44px] rounded-xl text-xs font-bold text-white flex items-center justify-center gap-1.5 cursor-pointer bg-[#16A34A] hover:bg-[#15803D]"
            >
              <Send className="w-4 h-4" /> Open WhatsApp Location
            </button>
            <button
              type="button"
              onClick={onClose}
              className="px-4 min-h-[44px] rounded-xl text-xs font-semibold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
              style={{ borderColor: theme.surfaceBorder }}
            >
              Done
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export const TouchControlScreen: React.FC<{
  theme: ZoyaTheme;
  touchControlEnabled: boolean;
  pointerVisible: boolean;
  pointerPos: { x: number; y: number };
  pendingTapLabel: string | null;
  typedText: string;
  scrollOffset: number;
  lastTouchLog: string | null;
  onBack: () => void;
  onTogglePermission: (enabled: boolean) => void;
  onTogglePointer: (visible: boolean) => void;
  onMovePointer: (dir: 'up' | 'down' | 'left' | 'right') => void;
  onPrepareTap: (target?: string) => void;
  onConfirmTap: () => void;
  onCancelTap: () => void;
  onTypeText: (text: string) => void;
  onClearText: () => void;
  onPrepareSend: () => void;
  onScroll: (up: boolean) => void;
  onBackAction: () => void;
  onHomeAction: () => void;
}> = ({
  theme,
  touchControlEnabled,
  pointerVisible,
  pointerPos,
  pendingTapLabel,
  typedText,
  scrollOffset,
  lastTouchLog,
  onBack,
  onTogglePermission,
  onTogglePointer,
  onMovePointer,
  onPrepareTap,
  onConfirmTap,
  onCancelTap,
  onTypeText,
  onClearText,
  onPrepareSend,
  onScroll,
  onBackAction,
  onHomeAction,
}) => {
  const [showPermissionModal, setShowPermissionModal] = useState(false);
  const [draftType, setDraftType] = useState('');

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Zoya Touch Control" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-3.5">
        {/* Accessibility Gate Card */}
        <div
          className="rounded-2xl p-4 border space-y-2.5"
          style={{
            backgroundColor: touchControlEnabled ? 'rgba(14, 58, 38, 0.72)' : theme.surface,
            borderColor: touchControlEnabled ? 'rgba(16, 185, 129, 0.55)' : theme.accent,
          }}
        >
          <div className="flex items-center gap-3">
            <span
              className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0"
              style={{ backgroundColor: touchControlEnabled ? '#10B981' : theme.accent }}
            >
              <MousePointerClick className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <div className="text-sm font-bold text-white">Zoya Touch Control (Accessibility)</div>
              <div className="text-xs text-white/70">
                {touchControlEnabled
                  ? 'ON ✓ · Isse Zoya aapke bolne par screen pe tap / type kar sakti hai'
                  : 'OFF · Isse Zoya aapke bolne par screen pe tap / type kar payegi'}
              </div>
            </div>
          </div>

          <button
            type="button"
            onClick={() => {
              if (touchControlEnabled) {
                onTogglePermission(false);
              } else {
                setShowPermissionModal(true);
              }
            }}
            className="w-full py-2.5 px-4 rounded-xl text-xs font-extrabold text-white cursor-pointer"
            style={{ backgroundColor: touchControlEnabled ? '#10B981' : theme.accent }}
          >
            {touchControlEnabled
              ? 'Zoya Touch Control ON Hai ✅ (Tap to Turn OFF)'
              : 'Zoya Touch Control ON Karo (Allow Permission)'}
          </button>
        </div>

        {/* Pending Tap Confirmation Banner */}
        {pendingTapLabel && (
          <div
            className="rounded-2xl p-4 border space-y-2.5"
            style={{ backgroundColor: `${theme.accent}24`, borderColor: theme.accent }}
          >
            <div className="text-sm font-extrabold text-amber-300">
              Yahan tap kar du Boss? ({pendingTapLabel})
            </div>
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={onConfirmTap}
                className="flex-1 py-2.5 rounded-xl text-xs font-bold text-white bg-emerald-600 hover:bg-emerald-500 cursor-pointer"
              >
                Haan, Tap Karo
              </button>
              <button
                type="button"
                onClick={onCancelTap}
                className="flex-1 py-2.5 rounded-xl text-xs font-bold text-white bg-red-600/80 hover:bg-red-500 cursor-pointer"
              >
                Nahi, Cancel
              </button>
            </div>
          </div>
        )}

        {/* Screen Pointer & D-Pad */}
        <div
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold text-white">
              Screen Pointer ({Math.round(pointerPos.x)}%, {Math.round(pointerPos.y)}%)
            </span>
            <button
              type="button"
              onClick={() => onTogglePointer(!pointerVisible)}
              className="px-3 py-1.5 rounded-xl text-xs font-bold text-white cursor-pointer"
              style={{ backgroundColor: pointerVisible ? '#475569' : theme.accent }}
            >
              {pointerVisible ? 'Pointer Hatao' : 'Pointer Dikhao'}
            </button>
          </div>

          <div className="grid grid-cols-3 gap-2 max-w-xs mx-auto">
            <div />
            <button
              type="button"
              onClick={() => onMovePointer('up')}
              className="py-2 rounded-xl text-xs font-bold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
            >
              ↑ Upar
            </button>
            <div />
            <button
              type="button"
              onClick={() => onMovePointer('left')}
              className="py-2 rounded-xl text-xs font-bold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
            >
              ← Left
            </button>
            <button
              type="button"
              onClick={() => onPrepareTap('')}
              className="py-2 rounded-xl text-xs font-extrabold text-white cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              Tap Kar
            </button>
            <button
              type="button"
              onClick={() => onMovePointer('right')}
              className="py-2 rounded-xl text-xs font-bold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
            >
              Right →
            </button>
            <div />
            <button
              type="button"
              onClick={() => onMovePointer('down')}
              className="py-2 rounded-xl text-xs font-bold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
            >
              ↓ Neeche
            </button>
            <div />
          </div>
        </div>

        {/* Interactive Test Area (Photo / Video / Search / Input / Send) */}
        <div
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold text-white">Interactive Touch & Type Sandbox</span>
            <span className="text-[11px] text-white/60">Scroll: {scrollOffset}px</span>
          </div>

          <div className="grid grid-cols-3 gap-2">
            {['Search', 'Photo', 'Video'].map((label) => (
              <button
                key={label}
                type="button"
                data-zoya-target={label.toLowerCase()}
                onClick={() => onPrepareTap(label)}
                className="py-2.5 px-2 rounded-xl text-xs font-bold text-white border border-white/15 bg-black/30 hover:bg-white/10 cursor-pointer"
              >
                {label}
              </button>
            ))}
          </div>

          <div className="flex items-center gap-2">
            <input
              type="text"
              value={typedText}
              onChange={(e) => onTypeText(e.target.value)}
              placeholder='Voice box: "Yahan likh de - Suraj"'
              className="flex-1 px-3 py-2 rounded-xl text-xs text-white bg-black/40 border border-white/15 outline-none"
            />
            <button
              type="button"
              data-zoya-target="send"
              onClick={onPrepareSend}
              className="px-3 py-2 rounded-xl text-xs font-bold text-white bg-emerald-600 hover:bg-emerald-500 cursor-pointer"
            >
              Send
            </button>
          </div>

          <div className="flex items-center gap-2">
            <input
              type="text"
              value={draftType}
              onChange={(e) => setDraftType(e.target.value)}
              placeholder="Test text (e.g. Suraj)"
              className="flex-1 px-3 py-2 rounded-xl text-xs text-white bg-black/25 border border-white/10 outline-none"
            />
            <button
              type="button"
              onClick={() => onTypeText(draftType || 'Suraj')}
              className="px-3 py-2 rounded-xl text-xs font-bold text-white cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              Type Kar
            </button>
            <button
              type="button"
              onClick={() => {
                onClearText();
                setDraftType('');
              }}
              className="px-3 py-2 rounded-xl text-xs font-bold text-white bg-slate-600 hover:bg-slate-500 cursor-pointer"
            >
              Saaf Kar
            </button>
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
            <button
              type="button"
              onClick={() => onScroll(true)}
              className="py-2 rounded-xl text-xs font-semibold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
            >
              Upar Scroll
            </button>
            <button
              type="button"
              onClick={() => onScroll(false)}
              className="py-2 rounded-xl text-xs font-semibold text-white bg-white/10 hover:bg-white/15 cursor-pointer"
            >
              Neeche Scroll
            </button>
            <button
              type="button"
              onClick={onBackAction}
              className="py-2 rounded-xl text-xs font-semibold text-white bg-blue-600/80 hover:bg-blue-500 cursor-pointer"
            >
              Wapas Ja
            </button>
            <button
              type="button"
              onClick={onHomeAction}
              className="py-2 rounded-xl text-xs font-semibold text-white bg-purple-600/80 hover:bg-purple-500 cursor-pointer"
            >
              Home Pe Ja
            </button>
          </div>
        </div>

        {lastTouchLog && (
          <div
            className="rounded-2xl px-4 py-3 text-xs font-semibold border text-emerald-300"
            style={{ backgroundColor: theme.surface, borderColor: `${theme.accent}66` }}
          >
            {lastTouchLog}
          </div>
        )}

        <div
          className="rounded-2xl p-4 border space-y-1.5"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          <div className="text-xs font-bold text-white">Voice Commands (Tap se pehle confirm)</div>
          <ul className="text-[11px] text-white/75 space-y-1">
            <li>• "Pointer dikhao" / "Thoda upar / neeche / left / right" / "Pointer hatao"</li>
            <li>• "Yahan tap kar" / "Ispe click kar" / "Search pe tap kar" / "Us photo pe tap kar"</li>
            <li>• "Yahan likh de - Suraj" / "Is box me type kar - hello"</li>
            <li>• "Ye delete kar de / Saaf kar de" / "Bhej de / Send kar de"</li>
            <li>• "Upar scroll kar" / "Neeche scroll kar" / "Wapas ja" / "Home pe ja"</li>
          </ul>
        </div>
      </div>

      {showPermissionModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/75 backdrop-blur-sm">
          <div
            className="w-full max-w-sm rounded-3xl border p-5 space-y-3 shadow-2xl"
            style={{ backgroundColor: theme.bgMid, borderColor: theme.accent }}
          >
            <div className="flex items-center gap-2.5">
              <span
                className="w-10 h-10 rounded-xl flex items-center justify-center text-white shrink-0"
                style={{ backgroundColor: theme.accent }}
              >
                <MousePointerClick className="w-5 h-5" />
              </span>
              <div>
                <div className="text-sm font-extrabold text-white">Zoya Touch Control</div>
                <div className="text-xs text-white/70">Accessibility Permission Required</div>
              </div>
            </div>
            <p className="text-xs text-white/85 leading-relaxed">
              Isse Zoya aapke bolne par screen pe tap / type kar payegi. Permission ke bina ye feature kaam nahi karega.
            </p>
            <div className="flex items-center gap-2 pt-1">
              <button
                type="button"
                onClick={() => {
                  setShowPermissionModal(false);
                  onTogglePermission(true);
                }}
                className="flex-1 py-2.5 rounded-xl text-xs font-bold text-white cursor-pointer"
                style={{ backgroundColor: theme.accent }}
              >
                Haan, Permission Do
              </button>
              <button
                type="button"
                onClick={() => setShowPermissionModal(false)}
                className="px-4 py-2.5 rounded-xl text-xs font-semibold text-white/80 bg-white/10 hover:bg-white/15 cursor-pointer"
              >
                Abhi Nahi
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export const WebTouchPointerOverlay: React.FC<{
  visible: boolean;
  pos: { x: number; y: number };
  label: string | null;
}> = ({ visible, pos, label }) => {
  if (!visible) return null;
  return (
    <div
      className="fixed z-40 pointer-events-none transition-all duration-200 -translate-x-1/2 -translate-y-1/2"
      style={{ left: `${pos.x}%`, top: `${pos.y}%` }}
    >
      <div className="relative flex flex-col items-center">
        <div className="w-10 h-10 rounded-full border-2 border-pink-400 bg-pink-500/20 flex items-center justify-center shadow-[0_0_16px_rgba(244,114,182,0.7)]">
          <div className="w-3 h-3 rounded-full bg-cyan-300 border border-white" />
        </div>
        {label && (
          <span className="mt-1 px-2 py-0.5 rounded-md bg-black/80 border border-pink-400/60 text-[10px] font-bold text-white whitespace-nowrap">
            {label}
          </span>
        )}
      </div>
    </div>
  );
};


