import React, { useEffect, useRef, useState } from 'react';
import {
  BellRing,
  Brain,
  ChevronRight,
  Flashlight,
  Heart,
  Palette,
  Phone,
  Shield,
  Sparkles,
} from 'lucide-react';
import {
  DEFAULT_PERSISTENT_STATE,
  ZOYA_MOODS,
  getAvatarById,
  getMoodById,
  getThemeById,
} from './data/zoyaCatalogs';
import type {
  AppScreen,
  ChatMessage,
  DeviceHardwareState,
  VoiceOverlayBanner,
  ZoyaPersistentSettings,
} from './data/zoyaTypes';
import {
  openExternalLink,
  openWhatsAppShare,
  speakCute,
  speakZoya,
  startVoiceRecognition,
  startWebSiren,
  stopVoiceRecognition,
  stopWebSiren,
  stopZoyaSpeech,
} from './services/zoyaAudioAndDevice';
import {
  EdgeLightingOverlay,
  FloatingOrbBubble,
  ZoyaVoiceBanner,
} from './components/ZoyaOrbAndEffects';
import {
  ChatHistoryScreen,
  DeviceControlsScreen,
  DrawerSidebar,
  HomeScreen,
  LiveCameraScreen,
  LiveTalkScreen,
  WhiteboardScreen,
} from './components/ZoyaScreens';
import {
  AutoReplyScreen,
  Avatar3DScreen,
  CallAssistantScreen,
  CreatorLinksScreen,
  EdgeLightingStudioScreen,
  GeminiModelsScreen,
  GoodMorningScreen,
  IncomingCallOverlay,
  MemoryScreen,
  MessageAnnouncerScreen,
  PermissionsScreen,
  PersonaMoodScreen,
  PhoneLockOverlay,
  RemindersScreen,
  SettingsScreen,
  ThemesScreen,
  TouchGuardAlarmOverlay,
  TouchGuardScreen,
  VoiceLockScreen,
  VoiceSpeedOverlayScreen,
} from './components/ZoyaSettingsScreens';

const STORAGE_KEY = 'zoya_ai_v47_state';

function loadInitialSettings(): ZoyaPersistentSettings {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return DEFAULT_PERSISTENT_STATE;
    const parsed = JSON.parse(raw) as Partial<ZoyaPersistentSettings>;
    const migratedUserName =
      !parsed.userName || parsed.userName === 'Rehan' || parsed.userName === 'Rehan Malik'
        ? 'Suraj Boss'
        : parsed.userName;
    const migratedMemories = Array.isArray(parsed.memories)
      ? parsed.memories.map((m) =>
          m.id === 'm1' && (m.fact === 'Naam: Rehan Malik' || m.fact === 'Naam: Rehan')
            ? { ...m, fact: 'Naam: Suraj Boss' }
            : m
        )
      : DEFAULT_PERSISTENT_STATE.memories;
    return {
      ...DEFAULT_PERSISTENT_STATE,
      ...parsed,
      userName: migratedUserName,
      assistantName: parsed.assistantName?.trim() || 'Zoya',
      memories: migratedMemories,
      cuteVoiceEnabled: parsed.cuteVoiceEnabled ?? true,
      naturalPauseEnabled: parsed.naturalPauseEnabled ?? true,
      hardwareState: {
        ...DEFAULT_PERSISTENT_STATE.hardwareState,
        ...(parsed.hardwareState ?? {}),
      },
      permissionGrantedMap: {
        ...DEFAULT_PERSISTENT_STATE.permissionGrantedMap,
        ...(parsed.permissionGrantedMap ?? {}),
      },
    };
  } catch {
    return DEFAULT_PERSISTENT_STATE;
  }
}

export default function App() {
  const [settings, setSettings] = useState<ZoyaPersistentSettings>(loadInitialSettings);
  const [screen, setScreen] = useState<AppScreen>('HOME');
  const backStackRef = useRef<AppScreen[]>([]);
  const [drawerOpen, setDrawerOpen] = useState(false);

  const [isListening, setIsListening] = useState(false);
  const [isThinking, setIsThinking] = useState(false);
  const [isSpeaking, setIsSpeaking] = useState(false);
  const [lastTranscript, setLastTranscript] = useState('');
  const [lastReply, setLastReply] = useState('');
  const [apiError, setApiError] = useState<string | null>(null);
  const [briefingText, setBriefingText] = useState<string | null>(null);

  const [touchGuardArmed, setTouchGuardArmed] = useState(false);
  const [touchGuardAlarm, setTouchGuardAlarm] = useState(false);
  const [incomingCall, setIncomingCall] = useState<{ active: boolean; name: string }>({
    active: false,
    name: 'Ammi',
  });
  const [isPhoneLocked, setIsPhoneLocked] = useState(false);
  const [voiceBanner, setVoiceBanner] = useState<VoiceOverlayBanner | null>(null);

  const theme = getThemeById(settings.selectedThemeId);
  const avatar = getAvatarById(settings.selectedAvatarId);
  const mood = getMoodById(settings.selectedMoodId);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(settings));
    } catch {
      // ignore storage quota
    }
  }, [settings]);

  // Accelerometer Touch Guard support on mobile browsers
  useEffect(() => {
    if (!touchGuardArmed) return;
    const handler = (ev: DeviceMotionEvent) => {
      const acc = ev.acceleration;
      if (!acc) return;
      const mag = Math.sqrt((acc.x ?? 0) ** 2 + (acc.y ?? 0) ** 2 + (acc.z ?? 0) ** 2);
      if (mag > 4.2) {
        triggerTouchGuardAlarm(mag);
      }
    };
    window.addEventListener('devicemotion', handler);
    return () => window.removeEventListener('devicemotion', handler);
  }, [touchGuardArmed]);

  const updateSettings = (patch: Partial<ZoyaPersistentSettings>) => {
    setSettings((prev) => ({ ...prev, ...patch }));
  };

  const updateHw = (patch: Partial<DeviceHardwareState>) => {
    setSettings((prev) => ({
      ...prev,
      hardwareState: { ...prev.hardwareState, ...patch },
    }));
  };

  const navigateTo = (next: AppScreen) => {
    if (next === screen) return;
    backStackRef.current.push(screen);
    setScreen(next);
    setApiError(null);
  };

  const navigateBack = () => {
    const prev = backStackRef.current.pop() ?? 'HOME';
    setScreen(prev);
    setApiError(null);
  };

  const speak = (text: string) => {
    speakZoya(
      text,
      settings.selectedLanguage,
      settings.speechRate,
      settings.speechPitch,
      () => setIsSpeaking(true),
      () => setIsSpeaking(false),
      settings.cuteVoiceEnabled ?? true,
      {
        naturalPause: settings.naturalPauseEnabled ?? true,
      }
    );
  };

  const triggerTouchGuardAlarm = (gForce = 4.9) => {
    setTouchGuardAlarm(true);
    startWebSiren();
    setSettings((prev) => ({
      ...prev,
      intruderLogs: [
        {
          id: `intr_${Date.now()}`,
          timestamp: Date.now(),
          detail: 'Phone movement detected (Touch Guard)',
          gForce,
        },
        ...prev.intruderLogs,
      ].slice(0, 30),
    }));
  };

  const stopTouchGuardAlarm = () => {
    stopWebSiren();
    setTouchGuardAlarm(false);
    setTouchGuardArmed(false);
  };

  const executeDeviceAction = (action: string, userCmd: string): string => {
    if (action === 'torch_on') {
      updateHw({ torchEnabled: true });
      return 'Torch on kar di.';
    }
    if (action === 'torch_off') {
      updateHw({ torchEnabled: false });
      return 'Torch band kar di.';
    }
    if (action === 'bluetooth_on') {
      updateHw({ bluetoothEnabled: true });
      return 'Bluetooth on kar diya.';
    }
    if (action === 'bluetooth_off') {
      updateHw({ bluetoothEnabled: false });
      return 'Bluetooth band kar diya.';
    }
    if (action === 'wifi_on' || action === 'wifi_off') {
      const on = action === 'wifi_on';
      updateHw({ wifiEnabled: on });
      return on ? 'Wi-Fi on kar diya.' : 'Wi-Fi band kar diya.';
    }
    if (action === 'brightness_full') {
      updateHw({ brightness: 1 });
      return 'Brightness full kar di hai!';
    }
    if (action === 'brightness_low') {
      updateHw({ brightness: 0.35 });
      return 'Brightness kam kar di hai.';
    }
    if (action === 'lock_phone') {
      setTimeout(() => setIsPhoneLocked(true), 450);
      return 'Lock kar diya. Bye jaan!';
    }
    if (action === 'touch_guard_on') {
      setTouchGuardArmed(true);
      return 'Touch Guard active kar diya.';
    }
    if (action === 'touch_guard_off') {
      stopTouchGuardAlarm();
      return 'Touch Guard band kar diya.';
    }
    if (action === 'edge_lighting_on') {
      updateSettings({ edgeLightingEnabled: true });
      return 'Edge lighting on kar di.';
    }
    if (action === 'edge_lighting_off') {
      updateSettings({ edgeLightingEnabled: false });
      return 'Edge lighting off kar di.';
    }
    if (action === 'open_camera' || action === 'open_live_camera') {
      navigateTo('LIVE_CAMERA');
      return 'Ho gaya Boss, Camera khol diya!';
    }
    if (action === 'open_whiteboard') {
      navigateTo('WHITEBOARD');
      return 'Ho gaya Boss, Whiteboard khol diya!';
    }
    if (action.startsWith('open_app:')) {
      const appName = action.slice('open_app:'.length).trim();
      const key = appName.toLowerCase();
      const webMap: Record<string, { label: string; url: string }> = {
        youtube: { label: 'YouTube', url: 'https://www.youtube.com' },
        yt: { label: 'YouTube', url: 'https://www.youtube.com' },
        'youtube music': { label: 'YouTube Music', url: 'https://music.youtube.com' },
        instagram: { label: 'Instagram', url: 'https://www.instagram.com' },
        insta: { label: 'Instagram', url: 'https://www.instagram.com' },
        whatsapp: { label: 'WhatsApp', url: 'https://wa.me/' },
        chrome: { label: 'Chrome', url: 'https://www.google.com' },
        maps: { label: 'Google Maps', url: 'https://maps.google.com' },
        'google maps': { label: 'Google Maps', url: 'https://maps.google.com' },
        'play store': { label: 'Play Store', url: 'https://play.google.com/store' },
        playstore: { label: 'Play Store', url: 'https://play.google.com/store' },
        gmail: { label: 'Gmail', url: 'https://mail.google.com' },
        facebook: { label: 'Facebook', url: 'https://www.facebook.com' },
        spotify: { label: 'Spotify', url: 'https://open.spotify.com' },
        telegram: { label: 'Telegram', url: 'https://t.me' },
      };
      if (key === 'settings' || key === 'setting') {
        navigateTo('SETTINGS');
        return 'Ho gaya Boss, Settings khol di!';
      }
      if (key === 'camera') {
        navigateTo('LIVE_CAMERA');
        return 'Ho gaya Boss, Camera khol diya!';
      }
      const target = webMap[key];
      if (target) {
        openExternalLink(target.url);
        return `Ho gaya Boss, ${target.label} khol diya!`;
      }
      openExternalLink(`https://www.google.com/search?q=${encodeURIComponent(appName)}`);
      return `Ho gaya Boss, ${appName} khol diya!`;
    }
    if (action.startsWith('youtube_search:')) {
      const q = action.slice('youtube_search:'.length).trim();
      openExternalLink(`https://www.youtube.com/results?search_query=${encodeURIComponent(q)}`);
      return `Ho gaya Boss, YouTube par ${q} chala diya!`;
    }
    if (action.startsWith('play_music:')) {
      const q = action.slice('play_music:'.length).trim();
      const url = q
        ? `https://music.youtube.com/search?q=${encodeURIComponent(q)}`
        : 'https://open.spotify.com';
      openExternalLink(url);
      return q ? `Ho gaya Boss, ${q} chala diya!` : 'Ho gaya Boss, Music khol diya!';
    }
    if (action.startsWith('google_search:')) {
      const q = action.slice('google_search:'.length).trim();
      openExternalLink(`https://www.google.com/search?q=${encodeURIComponent(q)}`);
      return `Ho gaya Boss, Google par ${q} search kar diya!`;
    }
    if (action.startsWith('alarm:')) {
      const parts = action.slice('alarm:'.length).split(':');
      const time = parts[0]?.trim() || '07:00 AM';
      const title = parts.slice(1).join(':').trim() || 'Zoya Alarm';
      setSettings((prev) => ({
        ...prev,
        reminders: [{ id: `r_${Date.now()}`, title, timeText: time, enabled: true }, ...prev.reminders],
      }));
      return `Ho gaya Boss, ${time} ke liye alarm reminder set kar diya!`;
    }
    if (action.startsWith('call:')) {
      const target = action.slice('call:'.length).trim();
      const digits = target.replace(/[^+\d]/g, '');
      if (digits.length >= 5) {
        openExternalLink(`tel:${encodeURIComponent(digits)}`);
      }
      return `Ho gaya Boss, ${target} ko call action trigger kar diya!`;
    }
    if (action.startsWith('whatsapp:')) {
      const parts = action.split(':');
      const recipient = parts[1]?.trim() || '';
      const msg = parts.slice(2).join(':').trim() || userCmd;
      const digits = recipient.replace(/\D/g, '');
      if (digits.length >= 7) {
        const waDigits = digits.length === 10 ? `91${digits}` : digits;
        openExternalLink(`https://wa.me/${waDigits}?text=${encodeURIComponent(msg)}`);
      } else {
        openWhatsAppShare(msg);
      }
      return `Ho gaya Boss, WhatsApp open kar diya!`;
    }
    if (action.startsWith('reminder:')) {
      const parts = action.split(':');
      const time = parts[1]?.trim() || '08:00 PM';
      const title = parts.slice(2).join(':').trim() || 'Reminder';
      setSettings((prev) => ({
        ...prev,
        reminders: [{ id: `r_${Date.now()}`, title, timeText: time, enabled: true }, ...prev.reminders],
      }));
      return `Ho gaya Boss, ${time} ke liye reminder set kar diya: ${title}`;
    }
    return 'Ho gaya Boss!';
  };

  const detectWebActionCommand = (input: string): string | null => {
    const raw = input.trim();
    const lower = raw.toLowerCase();
    if (lower.includes('youtube') && /\b(chalao|bajao|lagao|play|search|pe|par)\b/i.test(lower)) {
      const q = raw
        .replace(/\b(youtube|yt|pe|par|on|chalao|bajao|lagao|play|search|karo|kar|do|song|video|gaana|please|zara)\b/gi, ' ')
        .replace(/\s+/g, ' ')
        .trim();
      if (q) return `youtube_search:${q}`;
    }
    if (lower.includes('google') && /\b(search|pe|par|karo)\b/i.test(lower)) {
      const q = raw
        .replace(/\b(google|pe|par|on|search|karo|kar|do|please|zara|for|about)\b/gi, ' ')
        .replace(/\s+/g, ' ')
        .trim();
      if (q) return `google_search:${q}`;
    }
    if (/\b(gaana bajao|gana bajao|play music|music chalao|song chalao|song bajao)\b/i.test(lower)) {
      return 'play_music:';
    }
    const apps = [
      'youtube music', 'yt music', 'play store', 'playstore', 'google maps',
      'youtube', 'instagram', 'insta', 'whatsapp', 'chrome', 'maps',
      'camera', 'gallery', 'photos', 'settings', 'setting', 'gmail', 'facebook', 'spotify', 'telegram',
    ];
    const hasOpen = /\b(open|kholo|khol|chalao|launch|start)\b/i.test(lower);
    const matched = apps.find((a) => new RegExp(`\\b${a}\\b`, 'i').test(lower));
    if (matched && (hasOpen || lower === matched)) {
      return `open_app:${matched}`;
    }
    return null;
  };

  const sendMessage = async (text: string) => {
    const clean = text.trim();
    if (!clean) return;

    const userMsg: ChatMessage = {
      id: `u_${Date.now()}`,
      isUser: true,
      text: clean,
      timestamp: Date.now(),
      moodName: mood.name,
    };

    setSettings((prev) => ({ ...prev, chatMessages: [...prev.chatMessages, userMsg].slice(-60) }));
    setIsThinking(true);
    setApiError(null);
    setLastTranscript(clean);

    const immediateAction = detectWebActionCommand(clean);
    if (immediateAction) {
      const actionReply = executeDeviceAction(immediateAction, clean);
      setVoiceBanner({ userCommand: clean, zoyaReply: actionReply });
      const aiMsg: ChatMessage = {
        id: `a_${Date.now()}`,
        isUser: false,
        text: actionReply,
        timestamp: Date.now(),
        moodName: mood.name,
        actionBadge: immediateAction,
      };
      setSettings((prev) => ({ ...prev, chatMessages: [...prev.chatMessages, aiMsg].slice(-60) }));
      setLastReply(actionReply);
      setIsThinking(false);
      speak(actionReply);
      return;
    }

    try {
      const headers: Record<string, string> = { 'Content-Type': 'application/json' };
      if (settings.geminiApiKey.trim()) {
        headers['x-gemini-api-key'] = settings.geminiApiKey.trim();
      }
      const res = await fetch('/api/zoya/chat', {
        method: 'POST',
        headers,
        body: JSON.stringify({
          userText: clean,
          userName: settings.userName,
          assistantName: settings.assistantName || 'Zoya',
          moodName: mood.name,
          moodEmoji: mood.emoji,
          moodBehavior: mood.systemBehavior,
          language: settings.selectedLanguage,
          memories: settings.memories,
          history: settings.chatMessages,
          model: settings.selectedModel,
          fastMode: settings.fastMode,
        }),
      });
      const data = await res.json();
      if (!res.ok || data.error) {
        throw new Error(data.error || 'Gemini API request failed.');
      }

      let replyText: string = data.reply || '';
      const actionTag: string | null = data.action || detectWebActionCommand(clean);
      if (actionTag) {
        const actionMsg = executeDeviceAction(actionTag, clean);
        replyText = actionMsg || replyText;
        setVoiceBanner({ userCommand: clean, zoyaReply: replyText });
      }
      if (data.memoryToSave) {
        setSettings((prev) => ({
          ...prev,
          memories: [{ id: `m_${Date.now()}`, fact: data.memoryToSave, createdAt: Date.now() }, ...prev.memories],
        }));
      }

      const aiMsg: ChatMessage = {
        id: `a_${Date.now()}`,
        isUser: false,
        text: replyText,
        timestamp: Date.now(),
        moodName: mood.name,
        actionBadge: actionTag,
      };

      setSettings((prev) => ({ ...prev, chatMessages: [...prev.chatMessages, aiMsg].slice(-60) }));
      setLastReply(replyText);
      speak(replyText);
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Unable to reach Zoya AI server.';
      setApiError(msg);
    } finally {
      setIsThinking(false);
    }
  };

  const toggleVoiceCapture = () => {
    if (isListening) {
      stopVoiceRecognition();
      setIsListening(false);
      return;
    }
    stopZoyaSpeech();
    setApiError(null);
    setIsListening(true);
    setLastTranscript('Sun rahi hoon...');
    startVoiceRecognition(
      settings.selectedLanguage,
      (partial) => setLastTranscript(partial),
      (spoken) => {
        setIsListening(false);
        setLastTranscript(spoken);
        if (isPhoneLocked) {
          if (
            spoken.toLowerCase().includes(settings.voiceLockSecretWord.toLowerCase()) ||
            spoken.includes(settings.voiceLockPin)
          ) {
            setIsPhoneLocked(false);
            speak(`Welcome back ${settings.userName}!`);
          } else {
            speak('Secret word match nahi hua.');
          }
        } else {
          sendMessage(spoken);
        }
      },
      (err) => {
        setIsListening(false);
        setApiError(err);
      }
    );
  };

  const analyzeImage = async (dataUrl: string, prompt: string): Promise<string> => {
    setIsThinking(true);
    setApiError(null);
    try {
      const headers: Record<string, string> = { 'Content-Type': 'application/json' };
      if (settings.geminiApiKey.trim()) {
        headers['x-gemini-api-key'] = settings.geminiApiKey.trim();
      }
      const res = await fetch('/api/zoya/vision', {
        method: 'POST',
        headers,
        body: JSON.stringify({
          imageBase64: dataUrl,
          prompt,
          userName: settings.userName,
          assistantName: settings.assistantName || 'Zoya',
          moodName: mood.name,
          moodBehavior: mood.systemBehavior,
          language: settings.selectedLanguage,
          model: settings.selectedModel,
        }),
      });
      const data = await res.json();
      if (!res.ok || data.error) throw new Error(data.error || 'Vision request failed.');
      setLastReply(data.reply);
      speak(data.reply);
      return data.reply;
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Vision failed.';
      setApiError(msg);
      return msg;
    } finally {
      setIsThinking(false);
    }
  };

  const playMorningBriefing = async () => {
    setIsThinking(true);
    setApiError(null);
    const remindersText =
      settings.reminders
        .filter((r) => r.enabled)
        .map((r) => `${r.title} at ${r.timeText}`)
        .join(', ') || 'No pending reminders';

    try {
      const headers: Record<string, string> = { 'Content-Type': 'application/json' };
      if (settings.geminiApiKey.trim()) {
        headers['x-gemini-api-key'] = settings.geminiApiKey.trim();
      }
      const res = await fetch('/api/zoya/briefing', {
        method: 'POST',
        headers,
        body: JSON.stringify({
          userName: settings.userName,
          assistantName: settings.assistantName || 'Zoya',
          moodName: mood.name,
          moodBehavior: mood.systemBehavior,
          language: settings.selectedLanguage,
          remindersText,
          model: settings.selectedModel,
        }),
      });
      const data = await res.json();
      if (!res.ok || data.error) throw new Error(data.error || 'Briefing failed.');
      setBriefingText(data.reply);
      speak(data.reply);
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Briefing error.';
      setApiError(msg);
    } finally {
      setIsThinking(false);
    }
  };

  const brightnessFilter = 0.55 + settings.hardwareState.brightness * 0.45;

  return (
    <div
      className="relative flex h-screen w-full overflow-hidden text-white"
      style={{
        background: `radial-gradient(circle at 22% 16%, ${theme.glow}38 0%, transparent 52%), radial-gradient(circle at 82% 68%, ${theme.accentSecondary}24 0%, transparent 48%), linear-gradient(180deg, ${theme.bgTop}, ${theme.bgMid}, ${theme.bgBottom})`,
        filter: `brightness(${brightnessFilter.toFixed(2)})`,
      }}
    >
      {/* Persistent Desktop Navigation Sidebar */}
      <div className="hidden lg:block h-full">
        <DrawerSidebar
          state={settings}
          activeScreen={screen}
          theme={theme}
          avatar={avatar}
          onNavigate={navigateTo}
          onToggleWakeWord={() => {
            const next = !settings.wakeWordEnabled;
            updateSettings({ wakeWordEnabled: next });
            if (next) speak('Hey Zoya wake word ab active hai.');
          }}
        />
      </div>

      {/* Mobile Slide-Over Drawer */}
      {drawerOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div className="relative z-10 h-full">
            <DrawerSidebar
              state={settings}
              activeScreen={screen}
              theme={theme}
              avatar={avatar}
              onNavigate={navigateTo}
              onToggleWakeWord={() => {
                const next = !settings.wakeWordEnabled;
                updateSettings({ wakeWordEnabled: next });
                if (next) speak('Hey Zoya wake word ab active hai.');
              }}
              onClose={() => setDrawerOpen(false)}
            />
          </div>
          <div className="flex-1 bg-black/60 backdrop-blur-sm" onClick={() => setDrawerOpen(false)} />
        </div>
      )}

      {/* Main Active Stage */}
      <main className="flex-1 h-full min-w-0 overflow-hidden">
        {screen === 'HOME' && (
          <HomeScreen
            state={settings}
            theme={theme}
            avatar={avatar}
            mood={mood}
            isListening={isListening}
            isThinking={isThinking}
            isSpeaking={isSpeaking}
            lastTranscript={lastTranscript}
            lastReply={lastReply}
            apiError={apiError}
            touchGuardArmed={touchGuardArmed}
            onOpenDrawer={() => setDrawerOpen(true)}
            onNavigate={navigateTo}
            onToggleWakeWord={() => {
              const next = !settings.wakeWordEnabled;
              updateSettings({ wakeWordEnabled: next });
              if (next) speak(`Hey ${settings.assistantName || 'Zoya'} wake word ab active hai.`);
            }}
            onSendMessage={sendMessage}
            onToggleVoice={toggleVoiceCapture}
          />
        )}
        {screen === 'LIVE_TALK' && (
          <LiveTalkScreen
            state={settings}
            theme={theme}
            avatar={avatar}
            isListening={isListening}
            isThinking={isThinking}
            isSpeaking={isSpeaking}
            lastTranscript={lastTranscript}
            lastReply={lastReply}
            apiError={apiError}
            onBack={navigateBack}
            onSelectLanguage={(selectedLanguage) => updateSettings({ selectedLanguage })}
            onToggleVoice={toggleVoiceCapture}
          />
        )}
        {screen === 'CHAT_HISTORY' && (
          <ChatHistoryScreen
            messages={settings.chatMessages}
            userName={settings.userName}
            assistantName={settings.assistantName || 'Zoya'}
            theme={theme}
            onBack={navigateBack}
            onSend={sendMessage}
            onClear={() => updateSettings({ chatMessages: [] })}
          />
        )}
        {screen === 'WHITEBOARD' && (
          <WhiteboardScreen
            theme={theme}
            isThinking={isThinking}
            onBack={navigateBack}
            onAnalyzeBitmap={analyzeImage}
          />
        )}
        {screen === 'LIVE_CAMERA' && (
          <LiveCameraScreen
            theme={theme}
            isThinking={isThinking}
            onBack={navigateBack}
            onAnalyzeImage={analyzeImage}
          />
        )}
        {screen === 'DEVICE_CONTROLS' && (
          <DeviceControlsScreen
            hw={settings.hardwareState}
            theme={theme}
            onBack={navigateBack}
            onUpdateHw={updateHw}
            onShowVoiceBanner={(cmd, reply) => {
              setVoiceBanner({ userCommand: cmd, zoyaReply: reply });
              speak(reply);
            }}
            onLockPhone={() => {
              setIsPhoneLocked(true);
              speak('Lock kar diya. Bye jaan!');
            }}
          />
        )}
        {screen === 'SETTINGS' && (
          <SettingsScreen state={settings} theme={theme} onBack={navigateBack} onNavigate={navigateTo} />
        )}
        {screen === 'PERMISSIONS' && (
          <PermissionsScreen
            state={settings}
            theme={theme}
            onBack={navigateBack}
            onUpdatePerm={(id, allowed) =>
              updateSettings({
                permissionGrantedMap: { ...settings.permissionGrantedMap, [id]: allowed },
              })
            }
          />
        )}
        {screen === 'PERSONA_MOOD' && (
          <PersonaMoodScreen
            selectedMoodId={settings.selectedMoodId}
            theme={theme}
            onBack={navigateBack}
            onSelectMood={(id) => {
              updateSettings({ selectedMoodId: id });
              speak(getMoodById(id).sampleGreeting);
            }}
          />
        )}
        {screen === 'THEMES' && (
          <ThemesScreen
            selectedThemeId={settings.selectedThemeId}
            onBack={navigateBack}
            onSelectTheme={(id) => updateSettings({ selectedThemeId: id })}
          />
        )}
        {screen === 'AVATAR_3D' && (
          <Avatar3DScreen
            state={settings}
            theme={theme}
            onBack={navigateBack}
            onSelectAvatar={(id) => updateSettings({ selectedAvatarId: id })}
            onToggle3D={(v) => updateSettings({ orb3DEnabled: v })}
            onToggleFloating={(v) => updateSettings({ floatingOrbOverlay: v })}
          />
        )}
        {screen === 'EDGE_LIGHTING' && (
          <EdgeLightingStudioScreen
            state={settings}
            theme={theme}
            onBack={navigateBack}
            onUpdate={updateSettings}
          />
        )}
        {screen === 'TOUCH_GUARD' && (
          <TouchGuardScreen
            armed={touchGuardArmed}
            logs={settings.intruderLogs}
            theme={theme}
            onBack={navigateBack}
            onToggleArm={() => {
              const next = !touchGuardArmed;
              setTouchGuardArmed(next);
              speak(next ? 'Touch Guard active hai.' : 'Touch Guard off kar diya.');
            }}
            onTriggerTest={() => triggerTouchGuardAlarm(4.8)}
          />
        )}
        {screen === 'CALL_ASSISTANT' && (
          <CallAssistantScreen
            state={settings}
            theme={theme}
            onBack={navigateBack}
            onUpdate={updateSettings}
            onSimulateCall={(name) => {
              setIncomingCall({ active: true, name });
              speak(`${name} ki call aa rahi hai. Utha lo ya kaat do?`);
            }}
          />
        )}
        {screen === 'GOOD_MORNING' && (
          <GoodMorningScreen
            state={settings}
            theme={theme}
            isThinking={isThinking}
            isSpeaking={isSpeaking}
            briefingText={briefingText}
            onBack={navigateBack}
            onPlayBriefing={playMorningBriefing}
            onUpdate={updateSettings}
          />
        )}
        {screen === 'MEMORY' && (
          <MemoryScreen
            memories={settings.memories}
            theme={theme}
            onBack={navigateBack}
            onAdd={(fact) =>
              updateSettings({
                memories: [{ id: `m_${Date.now()}`, fact, createdAt: Date.now() }, ...settings.memories],
              })
            }
            onDelete={(id) =>
              updateSettings({ memories: settings.memories.filter((m) => m.id !== id) })
            }
          />
        )}
        {screen === 'VOICE_LOCK' && (
          <VoiceLockScreen
            state={settings}
            theme={theme}
            onBack={navigateBack}
            onUpdate={updateSettings}
            onLockNow={() => {
              setIsPhoneLocked(true);
              speak('Lock kar diya. Bye jaan!');
            }}
          />
        )}
        {screen === 'REMINDERS' && (
          <RemindersScreen
            reminders={settings.reminders}
            theme={theme}
            onBack={navigateBack}
            onAdd={(title, timeText) =>
              updateSettings({
                reminders: [{ id: `r_${Date.now()}`, title, timeText, enabled: true }, ...settings.reminders],
              })
            }
            onToggle={(id) =>
              updateSettings({
                reminders: settings.reminders.map((r) => (r.id === id ? { ...r, enabled: !r.enabled } : r)),
              })
            }
            onDelete={(id) =>
              updateSettings({ reminders: settings.reminders.filter((r) => r.id !== id) })
            }
          />
        )}
        {screen === 'AUTO_REPLY' && (
          <AutoReplyScreen
            rules={settings.autoReplyRules}
            theme={theme}
            onBack={navigateBack}
            onUpdateRule={(appName, enabled, template) =>
              updateSettings({
                autoReplyRules: settings.autoReplyRules.map((r) =>
                  r.appName === appName ? { appName, enabled, template } : r
                ),
              })
            }
          />
        )}
        {screen === 'MESSAGE_ANNOUNCER' && (
          <MessageAnnouncerScreen
            enabled={settings.messageAnnouncerEnabled}
            theme={theme}
            onBack={navigateBack}
            onToggle={(v) => updateSettings({ messageAnnouncerEnabled: v })}
            onTest={() => speak('Ali ka WhatsApp message aaya hai: Bhai video kab aa rahi hai?')}
          />
        )}
        {screen === 'VOICE_SPEED_OVERLAY' && (
          <VoiceSpeedOverlayScreen
            state={settings}
            theme={theme}
            onBack={navigateBack}
            onUpdate={updateSettings}
            onTestVoice={() => {
              const firstName = settings.userName.split(/\s+/)[0] || 'Suraj';
              const charName = settings.assistantName || 'Zoya';
              if (settings.selectedLanguage === 'English') {
                speak(`Hii ${firstName}, I am ${charName}. How are you today?`);
              } else {
                speak(`Hii ${firstName}, kaise ho aap? Main ${charName} hoon, bilkul aapke saath.`);
              }
            }}
            onTestHindiCute={() => {
              const firstName = settings.userName.split(/\s+/)[0] || 'Suraj';
              const charName = settings.assistantName || 'Zoya';
              speakCute(`Hii ${firstName}, kaise ho aap? Main ${charName} hoon, bilkul real dost ki tarah baat kar rahi hoon.`, 'hindi', {
                naturalPause: settings.naturalPauseEnabled ?? true,
                onStart: () => setIsSpeaking(true),
                onEnd: () => setIsSpeaking(false),
              });
            }}
            onTestEnglishCute={() => {
              const firstName = settings.userName.split(/\s+/)[0] || 'Suraj';
              const charName = settings.assistantName || 'Zoya';
              speakCute(`Hii ${firstName}, I am ${charName}. How are you? Tell me everything, I am listening carefully.`, 'english', {
                naturalPause: settings.naturalPauseEnabled ?? true,
                onStart: () => setIsSpeaking(true),
                onEnd: () => setIsSpeaking(false),
              });
            }}
          />
        )}
        {screen === 'GEMINI_MODELS' && (
          <GeminiModelsScreen
            state={settings}
            theme={theme}
            onBack={navigateBack}
            onUpdate={updateSettings}
          />
        )}
        {screen === 'CREATOR_LINKS' && (
          <CreatorLinksScreen
            state={settings}
            theme={theme}
            onBack={navigateBack}
            onOpenChatHistory={() => navigateTo('CHAT_HISTORY')}
            onUpdate={updateSettings}
          />
        )}
      </main>

      {/* Desktop Companion Studio Inspector Panel (1280px+) */}
      <aside className="hidden xl:flex flex-col w-80 shrink-0 border-l border-white/10 p-4 gap-4 overflow-y-auto bg-black/20">
        <div className="flex items-center justify-between">
          <span className="text-xs font-semibold text-white/65">Companion Studio</span>
          <button
            type="button"
            onClick={() => navigateTo('SETTINGS')}
            className="text-xs font-semibold hover:underline cursor-pointer"
            style={{ color: theme.accent }}
          >
            All Settings
          </button>
        </div>

        {/* Active Mood Quick Picker */}
        <div className="rounded-2xl p-3.5 border space-y-2.5" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold text-white flex items-center gap-1.5">
              <Heart className="w-3.5 h-3.5" style={{ color: theme.accent }} /> Active Mood
            </span>
            <button
              type="button"
              onClick={() => navigateTo('PERSONA_MOOD')}
              className="text-[11px] text-white/60 hover:text-white flex items-center cursor-pointer"
            >
              27 moods <ChevronRight className="w-3.5 h-3.5" />
            </button>
          </div>
          <div className="grid grid-cols-3 gap-1.5">
            {ZOYA_MOODS.slice(0, 6).map((m) => {
              const active = m.id === settings.selectedMoodId;
              return (
                <button
                  key={m.id}
                  type="button"
                  onClick={() => {
                    updateSettings({ selectedMoodId: m.id });
                    speak(m.sampleGreeting);
                  }}
                  className="px-2 py-2 rounded-xl text-[11px] font-medium border truncate cursor-pointer"
                  style={{
                    backgroundColor: active ? `${theme.accent}33` : 'rgba(0,0,0,0.2)',
                    borderColor: active ? theme.accent : 'rgba(255,255,255,0.08)',
                  }}
                >
                  {m.emoji} {m.name}
                </button>
              );
            })}
          </div>
        </div>

        {/* Quick Studio Actions */}
        <div className="rounded-2xl p-3.5 border space-y-2" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <div className="text-xs font-bold text-white mb-1">Quick Feature Launchers</div>
          {[
            { label: 'Call Assistant (v4.7)', sub: 'Simulate incoming call', icon: <Phone className="w-4 h-4" />, screen: 'CALL_ASSISTANT' as AppScreen },
            { label: 'Touch Guard', sub: touchGuardArmed ? 'Armed' : 'Anti-theft siren', icon: <Shield className="w-4 h-4" />, screen: 'TOUCH_GUARD' as AppScreen },
            { label: 'Edge Lighting Studio', sub: `${settings.edgeStyle} · ${settings.edgeLightingEnabled ? 'On' : 'Off'}`, icon: <Sparkles className="w-4 h-4" />, screen: 'EDGE_LIGHTING' as AppScreen },
            { label: 'Themes & Avatars', sub: `${theme.name} · ${avatar.name}`, icon: <Palette className="w-4 h-4" />, screen: 'THEMES' as AppScreen },
            { label: 'Torch Quick Toggle', sub: settings.hardwareState.torchEnabled ? 'Torch On' : 'Torch Off', icon: <Flashlight className="w-4 h-4" />, screen: 'DEVICE_CONTROLS' as AppScreen },
            { label: 'Permissions (12)', sub: 'Manage access', icon: <BellRing className="w-4 h-4" />, screen: 'PERMISSIONS' as AppScreen },
          ].map((item) => (
            <button
              key={item.label}
              type="button"
              onClick={() => navigateTo(item.screen)}
              className="w-full flex items-center gap-2.5 p-2 rounded-xl hover:bg-white/5 text-left transition-colors cursor-pointer"
            >
              <span className="w-8 h-8 rounded-lg flex items-center justify-center text-white shrink-0" style={{ backgroundColor: theme.accent }}>
                {item.icon}
              </span>
              <div className="min-w-0 flex-1">
                <div className="text-xs font-semibold text-white truncate">{item.label}</div>
                <div className="text-[11px] text-white/55 truncate">{item.sub}</div>
              </div>
              <ChevronRight className="w-4 h-4 text-white/40" />
            </button>
          ))}
        </div>

        {/* Memory Snapshot */}
        <div className="rounded-2xl p-3.5 border space-y-2" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold text-white flex items-center gap-1.5">
              <Brain className="w-3.5 h-3.5" style={{ color: theme.accent }} /> Zoya Memory
            </span>
            <button
              type="button"
              onClick={() => navigateTo('MEMORY')}
              className="text-[11px] text-white/60 hover:text-white cursor-pointer"
            >
              View all
            </button>
          </div>
          <ul className="space-y-1.5">
            {settings.memories.slice(0, 4).map((m) => (
              <li key={m.id} className="text-xs text-white/75 truncate">
                · {m.fact}
              </li>
            ))}
          </ul>
        </div>
      </aside>

      {/* Global Edge Lighting Border Overlay */}
      {screen !== 'EDGE_LIGHTING' && (
        <EdgeLightingOverlay
          enabled={settings.edgeLightingEnabled}
          style={settings.edgeStyle}
          colorHex={settings.edgeColorHex}
          speed={settings.edgeSpeed}
          thickness={settings.edgeThickness}
        />
      )}

      {/* Floating Orb Bubble */}
      {settings.floatingOrbOverlay && (
        <FloatingOrbBubble
          avatar={avatar}
          theme={theme}
          onClick={() => navigateTo('LIVE_TALK')}
        />
      )}

      {/* Voice Action Banner */}
      {voiceBanner && (
        <ZoyaVoiceBanner
          banner={voiceBanner}
          avatar={avatar}
          theme={theme}
          onDismiss={() => setVoiceBanner(null)}
        />
      )}

      {/* Fullscreen Overlays */}
      {isPhoneLocked && (
        <PhoneLockOverlay
          pin={settings.voiceLockPin}
          secretWord={settings.voiceLockSecretWord}
          theme={theme}
          onUnlock={() => {
            setIsPhoneLocked(false);
            speak(`Welcome back ${settings.userName}!`);
          }}
          onVoiceUnlockAttempt={toggleVoiceCapture}
        />
      )}

      {incomingCall.active && (
        <IncomingCallOverlay
          callerName={incomingCall.name}
          onAccept={() => {
            setIncomingCall({ active: false, name: incomingCall.name });
            speak(`${incomingCall.name} ki call speaker par utha li hai.`);
          }}
          onReject={() => {
            setIncomingCall({ active: false, name: incomingCall.name });
            speak(`${incomingCall.name} ki call kaat di.`);
          }}
        />
      )}

      {touchGuardAlarm && <TouchGuardAlarmOverlay onStop={stopTouchGuardAlarm} />}
    </div>
  );
}
