import React, { useEffect, useRef, useState } from 'react';
import {
  BatteryCharging,
  BellRing,
  Brain,
  ChevronRight,
  Flashlight,
  Heart,
  MousePointerClick,
  Palette,
  Phone,
  ScanEye,
  Shield,
  Snowflake,
  Sparkles,
} from 'lucide-react';
import {
  DEFAULT_INITIAL_CHAT_MESSAGES,
  DEFAULT_PERSISTENT_STATE,
  ZOYA_MOODS,
  ZOYA_PERMISSIONS,
  getAvatarById,
  getMoodById,
  getThemeById,
} from './data/zoyaCatalogs';
import type {
  AppScreen,
  ChatMessage,
  DeviceHardwareState,
  ReminderItem,
  VoiceOverlayBanner,
  ZoyaPersistentSettings,
} from './data/zoyaTypes';
import {
  YouTubeQueueItem,
  AUTO_CARE_BREAK_CONFIRM_SPEECH,
  AUTO_CARE_BREAK_LOCK_TEXT,
  AUTO_CARE_LAST_WARNING_SPEECH,
  AUTO_CARE_SCREEN_OFF_SPEECH,
  CapturedScreenshotItem,
  DOWNLOAD_COMPLETE_SPEECH,
  DOWNLOAD_WATCH_ACK_SPEECH,
  DownloadTrackerState,
  HIDE_MODE_CONFIRM_SPEECH,
  HIDE_SOS_PREVIEW_NOTICE,
  OFFLINE_NET_REQUIRED_SPEECH,
  OFFLINE_PREVIEW_NOTICE,
  OFFLINE_WELCOME_SPEECH,
  PLAY_STORE_PREVIEW_NOTICE,
  PLAY_STORE_WATCH_ACK_SPEECH,
  PHONE_LOCK_CONFIRM_SPEECH,
  PHONE_LOCK_PREVIEW_NOTICE,
  PlayStoreDownloadState,
  SCREENSHOT_SAVED_SPEECH,
  SCREEN_DEMO_SCENES,
  SCREEN_PERMISSION_OFF_SPEECH,
  SOS_EMERGENCY_CONFIRM_SPEECH,
  ScreenScanContext,
  ScreenSceneType,
  SosDispatchState,
  UNHIDE_MODE_CONFIRM_SPEECH,
  VOICE_SILENCE_COMMIT_MS,
  VOICE_UNDERSTOOD_STATUS,
  buildDownloadStatusReply,
  buildPlayStoreWebUrl,
  buildScreenPageTextReply,
  buildScreenScanSummary,
  buildYouTubeQueueForQuery,
  capturePreviewViewportPngDataUrl,
  decorateLiaWarmReply,
  detectAppLockCommand,
  detectFeatureLastCommand,
  detectMoodSupportCommand,
  detectPhoneLockIntent,
  estimateBatteryDoctorInfo,
  extractHumanMemoryFact,
  VOICE_LISTENING_PROMPT,
  fetchLiveWeatherHindi,
  formatNaturalReminder,
  formatOfflineActionReply,
  formatPlayStoreDownloadCompleteReply,
  formatPlayStoreDownloadStartReply,
  formatVideoPlayReply,
  formatYouTubeMusicReply,
  generateOfflineFreeZoyaReply,
  getAutoCarePersonaSpeech,
  isNetRequiredAction,
  isNightCareWindow,
  normalizeAppLockTarget,
  openExternalLink,
  openWhatsAppShare,
  parseReminderSchedule,
  pickFreshBedtimeStory,
  pickFreshBoreActivity,
  pickFreshCuteShayari,
  pickFreshHindiJoke,
  pickFreshMoodSong,
  pickFreshVidmateTrackIndex,
  pickNaturalAlertSpeech,
  playGentleReminderChime,
  playWakeBeep,
  resolvePlayStoreAppMeta,
  showBrowserReminderNotification,
  speakCallerAnnouncement,
  speakCute,
  speakZoya,
  startFindPhoneAlarm,
  startMiniPlayerDemoAudio,
  startReminderRingtone,
  startVoiceRecognition,
  startWebSiren,
  stopFindPhoneAlarm,
  stopMiniPlayerDemoAudio,
  stopReminderRingtone,
  stopVoiceRecognition,
  stopWebSiren,
  stopZoyaSpeech,
  unlockReminderAudio,
  unlockSpeechSynthesis,
  vibrateFindPhonePattern,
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
  AutoCareBreakLockOverlay,
  AutoCareScreen,
  AutoCareWarningDialog,
  AutoReplyScreen,
  Avatar3DScreen,
  BatteryAnnouncerScreen,
  CallAssistantScreen,
  CreatorLinksScreen,
  EdgeLightingStudioScreen,
  FindMyPhoneOverlay,
  GeminiModelsScreen,
  GoodMorningScreen,
  IncomingCallOverlay,
  MemoryScreen,
  MessageAnnouncerScreen,
  PermissionsScreen,
  PersonaMoodScreen,
  PhoneCoolerScreen,
  PhoneLockOverlay,
  ReminderRingOverlay,
  RemindersScreen,
  ScreenScannerScreen,
  SettingsScreen,
  ThemesScreen,
  TouchControlScreen,
  TouchGuardAlarmOverlay,
  TouchGuardScreen,
  VoiceLockScreen,
  VoiceSpeedOverlayScreen,
  WebTouchPointerOverlay,
  WebMiniPlayerBar,
  WebMiniPlayerTrack,
  WebHiddenModeOverlay,
  WebPhotoCaptureModal,
  WebPlayStoreDownloadModal,
  WebSosEmergencyModal,
  WebWhatsAppDemoModal,
  WebYouTubePlayerModal,
} from './components/ZoyaSettingsScreens';

const STORAGE_KEY = 'zoya_ai_v47_state';
const ZOYA_MEMORY_FILE_KEY = 'Zoya Memory';
const ZOYA_CUTE_VOICE_RESTORED_V1_KEY = 'zoya_preview_voice_v2';
const LAST_INTERACTION_KEY = 'zoya_last_user_interaction_ms';
const INACTIVITY_NOTIFIED_KEY = 'zoya_inactivity_notified_for_ms';
const MODEL_STORAGE_KEY = 'zoya_selected_model';
const DEFAULT_GEMINI_MODEL = 'free-local-brain';
const ALLOWED_GEMINI_MODELS = new Set([
  'free-local-brain',
  'gemini-3.8-flash-lite',
  'gemini-3.5-flash-lite',
  'gemini-3.1-flash-lite',
  'gemini-4-hydrogen',
  'gemini-4-neon',
]);

function normalizeSelectedModel(raw?: string | null): string {
  const clean = typeof raw === 'string' ? raw.trim() : '';
  return ALLOWED_GEMINI_MODELS.has(clean) ? clean : DEFAULT_GEMINI_MODEL;
}

const PREVIEW_VIDMATE_TRACKS: WebMiniPlayerTrack[] = [
  { id: 'vm1', title: 'Kesariya (Arijit Singh).mp3', artist: 'Arijit Singh' },
  { id: 'vm2', title: 'Tum Hi Ho (Aashiqui 2).mp3', artist: 'Arijit Singh' },
  { id: 'vm3', title: 'Apna Bana Le (Bhediya).mp3', artist: 'Arijit Singh' },
  { id: 'vm4', title: 'Channa Mereya.mp3', artist: 'Arijit Singh' },
  { id: 'vm5', title: 'Dil Diyan Gallan.mp3', artist: 'Atif Aslam' },
  { id: 'vm6', title: 'Tera Ban Jaunga.mp3', artist: 'Akhil Sachdeva' },
];

function loadInitialSettings(): ZoyaPersistentSettings {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    const savedModelFallback = localStorage.getItem(MODEL_STORAGE_KEY);
    if (!raw) {
      return savedModelFallback
        ? { ...DEFAULT_PERSISTENT_STATE, selectedModel: normalizeSelectedModel(savedModelFallback) }
        : DEFAULT_PERSISTENT_STATE;
    }
    const parsed = JSON.parse(raw) as Partial<ZoyaPersistentSettings>;
    const migratedUserName =
      !parsed.userName || parsed.userName === 'Rehan' || parsed.userName === 'Rehan Malik'
        ? 'Suraj Boss'
        : parsed.userName;
    const rawMemoryFile = localStorage.getItem(ZOYA_MEMORY_FILE_KEY);
    const fileMemories = rawMemoryFile ? (JSON.parse(rawMemoryFile) as ZoyaPersistentSettings['memories']) : [];
    const baseMemories = Array.isArray(parsed.memories)
      ? parsed.memories.map((m) =>
          m.id === 'm1' && (m.fact === 'Naam: Rehan Malik' || m.fact === 'Naam: Rehan')
            ? { ...m, fact: 'Naam: Suraj Boss' }
            : m
        )
      : DEFAULT_PERSISTENT_STATE.memories;
    const seenFacts = new Set<string>();
    const migratedMemories = [...(Array.isArray(fileMemories) ? fileMemories : []), ...baseMemories].filter((m) => {
      const k = m?.fact?.trim().toLowerCase();
      if (!k || seenFacts.has(k)) return false;
      seenFacts.add(k);
      return true;
    });
    const shouldRestoreCuteVoice = !localStorage.getItem(ZOYA_CUTE_VOICE_RESTORED_V1_KEY);
    if (shouldRestoreCuteVoice) {
      localStorage.setItem(ZOYA_CUTE_VOICE_RESTORED_V1_KEY, '1');
    }
    return {
      ...DEFAULT_PERSISTENT_STATE,
      ...parsed,
      userName: migratedUserName,
      assistantName: parsed.assistantName?.trim() || 'Zoya',
      selectedModel: normalizeSelectedModel(parsed.selectedModel ?? savedModelFallback),
      alwaysListeningEnabled: parsed.alwaysListeningEnabled ?? true,
      wakeWordEnabled: parsed.wakeWordEnabled ?? true,
      floatingOrbOverlay: parsed.floatingOrbOverlay ?? true,
      batteryVoiceEnabled: parsed.batteryVoiceEnabled ?? true,
      batteryTargetLevels: Array.isArray(parsed.batteryTargetLevels) ? parsed.batteryTargetLevels : [],
      chatMessages:
        Array.isArray(parsed.chatMessages) && parsed.chatMessages.length > 0
          ? parsed.chatMessages
          : DEFAULT_INITIAL_CHAT_MESSAGES,
      memories: migratedMemories,
      cuteVoiceEnabled: true,
      systemVoiceHindiEnabled: false,
      naturalPauseEnabled: shouldRestoreCuteVoice ? true : (parsed.naturalPauseEnabled ?? true),
      geminiTtsEnabled: shouldRestoreCuteVoice ? true : (parsed.geminiTtsEnabled ?? true),
      geminiVoiceName: shouldRestoreCuteVoice ? 'Achernar' : (parsed.geminiVoiceName || 'Achernar'),
      preferredTtsVoiceName: shouldRestoreCuteVoice ? '' : (parsed.preferredTtsVoiceName || ''),
      voicePersonality: parsed.voicePersonality || 'Soft and Gentle',
      voiceTone: parsed.voiceTone || 'Sweet, warm, calm and friendly',
      speechRate: shouldRestoreCuteVoice
        ? 0.9
        : typeof parsed.speechRate === 'number' && parsed.speechRate >= 0.6 && parsed.speechRate <= 1.5
        ? parsed.speechRate
        : 0.9,
      speechPitch: shouldRestoreCuteVoice
        ? 1.08
        : typeof parsed.speechPitch === 'number' && parsed.speechPitch >= 0.75 && parsed.speechPitch <= 1.5
        ? parsed.speechPitch
        : 1.08,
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
  const [voiceTestStatus, setVoiceTestStatus] = useState<string>('');
  const [briefingText, setBriefingText] = useState<string | null>(null);

  const [touchGuardArmed, setTouchGuardArmed] = useState(false);
  const [touchGuardAlarm, setTouchGuardAlarm] = useState(false);
  const [findMyPhoneActive, setFindMyPhoneActive] = useState(false);
  const [findPhoneFlashOn, setFindPhoneFlashOn] = useState(false);
  const [selectedIntruderLogId, setSelectedIntruderLogId] = useState<string | null>(null);
  const [incomingCall, setIncomingCall] = useState<{ active: boolean; name: string; number?: string }>({
    active: false,
    name: 'Ammi',
    number: '+91 98765 43210',
  });
  const [miniPlayer, setMiniPlayer] = useState<{
    tracks: WebMiniPlayerTrack[];
    index: number;
    isPlaying: boolean;
  } | null>(null);
  const miniPlayerRef = useRef(miniPlayer);
  miniPlayerRef.current = miniPlayer;
  const [youtubePlayer, setYoutubePlayer] = useState<{
    query: string;
    mode: 'music' | 'video';
    queue: YouTubeQueueItem[];
    index: number;
    isPlaying: boolean;
    soundOn: boolean;
  } | null>(null);
  const youtubePlayerRef = useRef(youtubePlayer);
  youtubePlayerRef.current = youtubePlayer;
  const [whatsappDemoModal, setWhatsappDemoModal] = useState<{
    recipient: string;
    message: string;
    waUrl: string;
  } | null>(null);
  const [photoCaptureSession, setPhotoCaptureSession] = useState<{ id: number } | null>(null);
  const [screenScannerScene, setScreenScannerScene] = useState<ScreenSceneType>('AUTO');
  const screenScannerSceneRef = useRef(screenScannerScene);
  screenScannerSceneRef.current = screenScannerScene;
  const [lastScreenScanText, setLastScreenScanText] = useState<string | null>(null);
  const [downloadTracker, setDownloadTracker] = useState<DownloadTrackerState>({
    active: true,
    fileName: 'Zoya_AI_Update_v5.apk',
    progress: 45,
    notifyOnComplete: false,
    isSimulating: false,
  });
  const downloadTrackerRef = useRef(downloadTracker);
  downloadTrackerRef.current = downloadTracker;
  const downloadCompleteAnnouncedRef = useRef(false);
  const [capturedScreenshots, setCapturedScreenshots] = useState<CapturedScreenshotItem[]>([]);
  const [playStoreDownload, setPlayStoreDownload] = useState<PlayStoreDownloadState | null>(null);
  const playStoreDownloadRef = useRef(playStoreDownload);
  playStoreDownloadRef.current = playStoreDownload;
  const playStoreCompleteAnnouncedRef = useRef(false);
  const pendingOpenDownloadedAppRef = useRef<string | null>(null);
  const awaitingDialNumberRef = useRef(false);
  const pendingCallConfirmNumberRef = useRef<string | null>(null);
  const pendingVidmateOnlineQueryRef = useRef<string | null>(null);
  const [touchPointerVisible, setTouchPointerVisible] = useState(false);
  const [touchPointerPos, setTouchPointerPos] = useState<{ x: number; y: number }>({ x: 50, y: 50 });
  const [touchPendingTap, setTouchPendingTap] = useState<{ label: string; selectorTarget?: string } | null>(null);
  const touchPendingTapRef = useRef<{ label: string; selectorTarget?: string } | null>(null);
  touchPendingTapRef.current = touchPendingTap;
  const [touchTypedText, setTouchTypedText] = useState('');
  const [touchScrollOffset, setTouchScrollOffset] = useState(0);
  const [lastTouchLog, setLastTouchLog] = useState<string | null>(null);
  const [isPhoneLocked, setIsPhoneLocked] = useState(false);
  const [sosDispatch, setSosDispatch] = useState<SosDispatchState | null>(null);
  const [voiceUnderstoodFlash, setVoiceUnderstoodFlash] = useState(false);
  const voiceUnderstoodTimerRef = useRef<number | null>(null);
  const [voiceBanner, setVoiceBanner] = useState<VoiceOverlayBanner | null>(null);
  const [statusToast, setStatusToast] = useState<string | null>(null);
  const statusToastTimerRef = useRef<number | null>(null);
  const [activeReminder, setActiveReminder] = useState<ReminderItem | null>(null);
  const [conversationSecondsLeft, setConversationSecondsLeft] = useState(0);
  const [batteryLevel, setBatteryLevel] = useState<number>(60);
  const [isCharging, setIsCharging] = useState<boolean>(false);
  const [dischargingTimeSec, setDischargingTimeSec] = useState<number | null>(null);
  const [coolerCooledRecently, setCoolerCooledRecently] = useState<boolean>(false);
  const [autoCareSeconds, setAutoCareSeconds] = useState<number>(0);
  const [autoCareWarning, setAutoCareWarning] = useState<{
    stage: number;
    title: string;
    message: string;
    personaLabel: string;
    isTest: boolean;
  } | null>(null);
  const [autoCareBreakLockUntil, setAutoCareBreakLockUntil] = useState<number>(0);
  const autoCareCooldownUntilRef = useRef<number>(0);
  const autoCareHiddenAtRef = useRef<number>(0);
  const autoCareStage1TriggeredRef = useRef<boolean>(false);
  const autoCareContinueDeadlineRef = useRef<number>(0);
  const autoCareLastWarnDeadlineRef = useRef<number>(0);
  const autoCareTestModeRef = useRef<boolean>(false);
  const firedReminderKeysRef = useRef<Set<string>>(new Set());
  const reminderVoiceTimerRef = useRef<number | null>(null);
  const findPhoneTimersRef = useRef<number[]>([]);
  const findMyPhoneActiveRef = useRef(false);
  findMyPhoneActiveRef.current = findMyPhoneActive;

  const settingsRef = useRef(settings);
  settingsRef.current = settings;
  const batteryStateRef = useRef({ level: 60, isCharging: false });
  const lastAnnouncedDecadeRef = useRef<number>(-1);
  const announcedTargetsRef = useRef<Set<number>>(new Set());
  const fullChargeTimerRef = useRef<number | null>(null);

  const alwaysListeningRef = useRef(settings.alwaysListeningEnabled);
  const wakeWordEnabledRef = useRef(settings.wakeWordEnabled);
  const assistantNameRef = useRef(settings.assistantName || 'Zoya');
  const languageRef = useRef(settings.selectedLanguage);
  const isSpeakingRef = useRef(false);
  const isThinkingRef = useRef(false);
  const isPhoneLockedRef = useRef(false);
  const voiceLockRef = useRef({
    pin: settings.voiceLockPin,
    secretWord: settings.voiceLockSecretWord,
    userName: settings.userName,
  });
  const micBlockedRef = useRef(false);
  const micRestartTimerRef = useRef<number | null>(null);
  const conversationDeadlineRef = useRef(0);

  const [browserOnline, setBrowserOnline] = useState<boolean>(() =>
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );
  const isOfflineMode = !browserOnline || Boolean(settings.offlineModeDemo);
  const isOfflineModeRef = useRef(isOfflineMode);
  isOfflineModeRef.current = isOfflineMode;
  const prevOfflineModeRef = useRef(isOfflineMode);
  const pendingNetCommandRef = useRef<string | null>(null);

  alwaysListeningRef.current = settings.alwaysListeningEnabled;
  wakeWordEnabledRef.current = settings.wakeWordEnabled;
  assistantNameRef.current = (settings.assistantName || 'Zoya').trim() || 'Zoya';
  languageRef.current = settings.selectedLanguage;
  isPhoneLockedRef.current = isPhoneLocked;
  voiceLockRef.current = {
    pin: settings.voiceLockPin,
    secretWord: settings.voiceLockSecretWord,
    userName: settings.userName,
  };

  const baseTheme = getThemeById(settings.selectedThemeId);
  const isDarkTheme = settings.hardwareState.darkMode;
  const theme = isDarkTheme
    ? baseTheme
    : {
        ...baseTheme,
        bgTop: '#F8FAFC',
        bgMid: '#EEF2FF',
        bgBottom: '#E2E8F0',
        surface: '#1E293B',
        surfaceBorder: 'rgba(15, 23, 42, 0.16)',
      };
  const avatar = getAvatarById(settings.selectedAvatarId);
  const mood = getMoodById(settings.selectedMoodId);

  useEffect(() => {
    try {
      const normalizedModel = normalizeSelectedModel(settings.selectedModel);
      localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...settings, selectedModel: normalizedModel }));
      localStorage.setItem(ZOYA_MEMORY_FILE_KEY, JSON.stringify(settings.memories));
      localStorage.setItem(MODEL_STORAGE_KEY, normalizedModel);
    } catch {
      // ignore storage quota
    }
  }, [settings]);

  useEffect(() => {
    if (typeof window === 'undefined') return;
    const handleOnline = () => setBrowserOnline(true);
    const handleOffline = () => setBrowserOnline(false);
    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);
    return () => {
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
    };
  }, []);

  useEffect(() => {
    const wasOffline = prevOfflineModeRef.current;
    prevOfflineModeRef.current = isOfflineMode;
    if (!wasOffline && isOfflineMode) {
      const welcome = OFFLINE_WELCOME_SPEECH;
      setLastReply(welcome);
      setVoiceBanner({ userCommand: 'Offline FULL Mode', zoyaReply: welcome });
      showStatusToast(OFFLINE_PREVIEW_NOTICE);
      const offlineMsg: ChatMessage = {
        id: `a_offline_${Date.now()}`,
        isUser: false,
        text: welcome,
        timestamp: Date.now(),
        moodName: mood.name,
        actionBadge: 'offline_mode_active',
      };
      setSettings((prev) => ({
        ...prev,
        chatMessages: [...prev.chatMessages, offlineMsg].slice(-60),
      }));
      speakRef.current(welcome);
    } else if (wasOffline && !isOfflineMode) {
      const queuedCmd = pendingNetCommandRef.current;
      pendingNetCommandRef.current = null;
      if (queuedCmd) {
        showStatusToast('Net wapas aa gaya Boss! Pending kaam shuru kar rahi hu ✅');
        window.setTimeout(() => {
          void sendMessage(queuedCmd);
        }, 450);
      } else {
        showStatusToast('Net wapas aa gaya Boss ✅');
      }
    }
  }, [isOfflineMode]);

  // Auto-hide bottom Zoya reply bar 2.5 seconds after Zoya finishes speaking
  useEffect(() => {
    if (!voiceBanner || isSpeaking) return;
    const hideTimer = window.setTimeout(() => {
      setVoiceBanner(null);
    }, 2500);
    return () => window.clearTimeout(hideTimer);
  }, [voiceBanner, isSpeaking]);

  // 1-second ticker for 30s Hands-Free Conversation countdown
  useEffect(() => {
    const timer = window.setInterval(() => {
      const remainingMs = conversationDeadlineRef.current - Date.now();
      if (remainingMs > 0) {
        setConversationSecondsLeft(Math.ceil(remainingMs / 1000));
      } else {
        setConversationSecondsLeft((prev) => (prev !== 0 ? 0 : prev));
      }
    }, 500);
    return () => window.clearInterval(timer);
  }, []);

  // Auto Good Morning (7 AM), Good Night (11 PM) & 2-3 hour inactivity check-in notifications
  useEffect(() => {
    try {
      if (!window.localStorage.getItem(LAST_INTERACTION_KEY)) {
        window.localStorage.setItem(LAST_INTERACTION_KEY, String(Date.now()));
      }
    } catch {
      // ignore storage restrictions
    }

    const evaluateScheduledCare = () => {
      if (settingsRef.current.isHiddenMode) return;
      const now = new Date();
      const nowMs = now.getTime();
      const hour = now.getHours();
      const dateStr = `${now.getFullYear()}-${now.getMonth() + 1}-${now.getDate()}`;

      let windowKey = '';
      let careText = '';
      let careBadge = '';
      let notifTitle = 'Zoya';

      if (hour >= 7 && hour < 12 && settingsRef.current.goodMorningEnabled) {
        windowKey = `${dateStr}-morning`;
        careText = 'Good Morning Boss, uth gaye?';
        careBadge = 'morning_7am_notif';
        notifTitle = 'Zoya ☀️';
      } else if (hour >= 23 && settingsRef.current.autoCareNight11PmEnabled) {
        windowKey = `${dateStr}-night11`;
        careText = 'Boss, ab so jao, kal subah baat karenge';
        careBadge = 'night_11pm_notif';
        notifTitle = 'Zoya 🌙';
      }

      if (windowKey && careText) {
        try {
          if (window.localStorage.getItem('zoya_proactive_care_window_key') !== windowKey) {
            window.localStorage.setItem('zoya_proactive_care_window_key', windowKey);
            const curMood = getMoodById(settingsRef.current.selectedMoodId);
            setLastReply(careText);
            setVoiceBanner({ userCommand: notifTitle, zoyaReply: careText });
            showBrowserReminderNotification(notifTitle, careText);
            setSettings((prev) => ({
              ...prev,
              chatMessages: [
                ...prev.chatMessages,
                {
                  id: `a_care_${nowMs}`,
                  isUser: false,
                  text: careText,
                  timestamp: nowMs,
                  moodName: curMood.name,
                  actionBadge: careBadge,
                },
              ].slice(-60),
            }));
            if (!isOfflineModeRef.current) {
              speakRef.current(careText);
            }
            return;
          }
        } catch {
          // ignore storage restrictions
        }
      }

      // Check 2-3 hour (150 min) silence window during active hours (07:30 - 22:45)
      try {
        const lastTalk = Number(window.localStorage.getItem(LAST_INTERACTION_KEY) || '0');
        const notifiedFor = Number(window.localStorage.getItem(INACTIVITY_NOTIFIED_KEY) || '-1');
        const inActiveHours = hour >= 8 && hour < 23;
        if (lastTalk > 0 && inActiveHours && nowMs - lastTalk >= 150 * 60 * 1000 && notifiedFor !== lastTalk) {
          window.localStorage.setItem(INACTIVITY_NOTIFIED_KEY, String(lastTalk));
          const missText = 'Boss, kaha ho? Me aapka wait kar rahi thi';
          const curMood = getMoodById(settingsRef.current.selectedMoodId);
          setLastReply(missText);
          setVoiceBanner({ userCommand: 'Zoya ❤️', zoyaReply: missText });
          showBrowserReminderNotification('Zoya ❤️', missText);
          setSettings((prev) => ({
            ...prev,
            chatMessages: [
              ...prev.chatMessages,
              {
                id: `a_miss_${nowMs}`,
                isUser: false,
                text: missText,
                timestamp: nowMs,
                moodName: curMood.name,
                actionBadge: 'inactivity_checkin_notif',
              },
            ].slice(-60),
          }));
        }
      } catch {
        // ignore storage restrictions
      }
    };

    const bootTimer = window.setTimeout(evaluateScheduledCare, 1800);
    const intervalId = window.setInterval(evaluateScheduledCare, 60_000);
    return () => {
      window.clearTimeout(bootTimer);
      window.clearInterval(intervalId);
    };
  }, []);

  // Feature 9B: Live Download Tracker progress simulation & 100% voice alert
  useEffect(() => {
    if (!downloadTracker.active || !downloadTracker.isSimulating || downloadTracker.progress >= 100) {
      return;
    }
    const timer = window.setInterval(() => {
      setDownloadTracker((prev) => {
        if (!prev.active || !prev.isSimulating || prev.progress >= 100) return prev;
        const nextPct = Math.min(100, prev.progress + 5);
        return {
          ...prev,
          progress: nextPct,
          isSimulating: nextPct < 100,
        };
      });
    }, 550);
    return () => window.clearInterval(timer);
  }, [downloadTracker.active, downloadTracker.isSimulating, downloadTracker.progress]);

  useEffect(() => {
    if (downloadTracker.progress < 100) {
      downloadCompleteAnnouncedRef.current = false;
      return;
    }
    if (downloadTracker.active && downloadTracker.notifyOnComplete && !downloadCompleteAnnouncedRef.current) {
      downloadCompleteAnnouncedRef.current = true;
      setDownloadTracker((prev) => ({ ...prev, notifyOnComplete: false, isSimulating: false }));
      const doneMsg = DOWNLOAD_COMPLETE_SPEECH;
      setVoiceBanner({ userCommand: 'Download Tracker', zoyaReply: doneMsg });
      setLastReply(doneMsg);
      setLastScreenScanText(doneMsg);
      const chatEntry: ChatMessage = {
        id: `a_dl_${Date.now()}`,
        isUser: false,
        text: doneMsg,
        timestamp: Date.now(),
        moodName: getMoodById(settingsRef.current.selectedMoodId).name,
        actionBadge: 'download_complete',
      };
      setSettings((prev) => ({
        ...prev,
        chatMessages: [...prev.chatMessages, chatEntry].slice(-60),
      }));
      showStatusToast('Ho gaya Boss, Download Complete Successfully ho gaya hai!');
      speakRef.current(doneMsg);
    }
  }, [downloadTracker.active, downloadTracker.progress, downloadTracker.notifyOnComplete]);

  // Feature 9C: Live Play Store Download progress & 100% completion announcement
  useEffect(() => {
    if (!playStoreDownload || playStoreDownload.progress >= 100) {
      return;
    }
    const timer = window.setInterval(() => {
      setPlayStoreDownload((prev) => {
        if (!prev || prev.progress >= 100) return prev;
        const nextPct = Math.min(100, prev.progress + 8);
        const nextStatus: PlayStoreDownloadState['status'] =
          nextPct >= 100
            ? 'COMPLETED'
            : nextPct >= 86
              ? 'INSTALLING'
              : nextPct >= 16
                ? 'DOWNLOADING'
                : 'SEARCHING';
        return {
          ...prev,
          progress: nextPct,
          status: nextStatus,
        };
      });
    }, 340);
    return () => window.clearInterval(timer);
  }, [playStoreDownload]);

  useEffect(() => {
    if (!playStoreDownload) {
      playStoreCompleteAnnouncedRef.current = false;
      return;
    }
    if (playStoreDownload.progress < 100) {
      playStoreCompleteAnnouncedRef.current = false;
      return;
    }
    if (playStoreDownload.progress >= 100 && !playStoreCompleteAnnouncedRef.current) {
      playStoreCompleteAnnouncedRef.current = true;
      pendingOpenDownloadedAppRef.current = playStoreDownload.appName;
      const doneMsg = formatPlayStoreDownloadCompleteReply(playStoreDownload.appName);
      setVoiceBanner({ userCommand: `${playStoreDownload.appName} Download Complete`, zoyaReply: doneMsg });
      setLastReply(doneMsg);
      const chatEntry: ChatMessage = {
        id: `a_ps_${Date.now()}`,
        isUser: false,
        text: doneMsg,
        timestamp: Date.now(),
        moodName: getMoodById(settingsRef.current.selectedMoodId).name,
        actionBadge: 'play_store_complete',
      };
      setSettings((prev) => ({
        ...prev,
        chatMessages: [...prev.chatMessages, chatEntry].slice(-60),
      }));
      showStatusToast(PLAY_STORE_PREVIEW_NOTICE);
      speakRef.current(doneMsg);
    }
  }, [playStoreDownload]);

  // Accelerometer (> 3.0) + Screen/Tab visibility Touch Guard support
  useEffect(() => {
    if (!touchGuardArmed) return;
    const handler = (ev: DeviceMotionEvent) => {
      const acc = ev.acceleration;
      if (!acc) return;
      const mag = Math.sqrt((acc.x ?? 0) ** 2 + (acc.y ?? 0) ** 2 + (acc.z ?? 0) ** 2);
      if (mag > 3.0) {
        triggerTouchGuardAlarm(mag, 'Motion');
      }
    };
    const visibilityHandler = () => {
      if (document.visibilityState === 'visible' && touchGuardArmed) {
        triggerTouchGuardAlarm(3.5, 'Screen ON');
      }
    };
    window.addEventListener('devicemotion', handler);
    document.addEventListener('visibilitychange', visibilityHandler);
    return () => {
      window.removeEventListener('devicemotion', handler);
      document.removeEventListener('visibilitychange', visibilityHandler);
    };
  }, [touchGuardArmed]);

  const clearFullChargeReminderTimer = () => {
    if (fullChargeTimerRef.current !== null) {
      window.clearTimeout(fullChargeTimerRef.current);
      fullChargeTimerRef.current = null;
    }
  };

  const emitBatteryAlert = (message: string, notifTitle: string, withChimeAndVibrate = false) => {
    showBrowserReminderNotification(notifTitle, message);
    setVoiceBanner({ userCommand: notifTitle, zoyaReply: message });
    setLastReply(message);
    setSettings((prev) => ({
      ...prev,
      chatMessages: [
        ...prev.chatMessages,
        {
          id: `bat_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
          isUser: false,
          text: message,
          timestamp: Date.now(),
          moodName: getMoodById(prev.selectedMoodId).name,
          actionBadge: 'battery_announcer',
        },
      ].slice(-60),
    }));
    if (withChimeAndVibrate) {
      unlockReminderAudio();
      playGentleReminderChime(1);
      if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
        navigator.vibrate([300, 150, 300]);
      }
    }
    if (settingsRef.current.batteryVoiceEnabled) {
      speakRef.current(message);
    }
  };

  const handleBatterySnapshot = (nextLevel: number, nextCharging: boolean) => {
    const pct = Math.max(0, Math.min(100, Math.round(nextLevel)));
    const prev = batteryStateRef.current;
    batteryStateRef.current = { level: pct, isCharging: nextCharging };
    setBatteryLevel(pct);
    setIsCharging(nextCharging);

    // 1. Charger newly connected
    if (!prev.isCharging && nextCharging) {
      announcedTargetsRef.current.clear();
      lastAnnouncedDecadeRef.current = Math.floor(pct / 10) * 10;
      clearFullChargeReminderTimer();
      emitBatteryAlert(
        `Boss, charging shuru ho gayi hai, abhi ${pct}% charge hai.`,
        `Charging Started · ${pct}% - Zoya`
      );
      if (pct >= 100) {
        announcedTargetsRef.current.add(100);
        emitBatteryAlert(
          'Charge Complete Boss, ab charger nikal lo, phone full charge ho gaya hai.',
          '100% Charge Complete Boss - Charger nikal lo',
          true
        );
        fullChargeTimerRef.current = window.setTimeout(() => {
          fullChargeTimerRef.current = null;
          if (batteryStateRef.current.isCharging && batteryStateRef.current.level >= 100) {
            emitBatteryAlert(
              'Boss, phone full hai, charger nikal lo warna battery kharab ho jayegi.',
              '100% Charge Complete Boss - Charger nikal lo',
              true
            );
          }
        }, 120_000);
      }
      return;
    }

    // 2. Charger disconnected
    if (prev.isCharging && !nextCharging) {
      clearFullChargeReminderTimer();
      announcedTargetsRef.current.clear();
      lastAnnouncedDecadeRef.current = -1;
      setSettings((p) => ({ ...p, batteryTargetLevels: [] }));
      emitBatteryAlert(
        `Boss, charger nikal diya, abhi ${pct}% charge hai.`,
        `Charger Disconnected · ${pct}% - Zoya`
      );
      return;
    }

    if (!nextCharging) return;

    // 3. While charging: check custom target percentages
    const targets = [...settingsRef.current.batteryTargetLevels].sort((a, b) => a - b);
    for (const target of targets) {
      if (pct >= target && !announcedTargetsRef.current.has(target)) {
        announcedTargetsRef.current.add(target);
        if (target < 100) {
          emitBatteryAlert(
            `Boss, aapka phone ${target}% charge ho gaya hai.`,
            `${target}% Charge Complete - Zoya`,
            true
          );
        }
      }
    }

    // 4. 100% Charge Complete + 2-minute unplug reminder
    if (pct >= 100) {
      if (!announcedTargetsRef.current.has(100)) {
        announcedTargetsRef.current.add(100);
        lastAnnouncedDecadeRef.current = 100;
        clearFullChargeReminderTimer();
        emitBatteryAlert(
          'Charge Complete Boss, ab charger nikal lo, phone full charge ho gaya hai.',
          '100% Charge Complete Boss - Charger nikal lo',
          true
        );
        fullChargeTimerRef.current = window.setTimeout(() => {
          fullChargeTimerRef.current = null;
          if (batteryStateRef.current.isCharging && batteryStateRef.current.level >= 100) {
            emitBatteryAlert(
              'Boss, phone full hai, charger nikal lo warna battery kharab ho jayegi.',
              '100% Charge Complete Boss - Charger nikal lo',
              true
            );
          }
        }, 120_000);
      }
      return;
    }

    // 5. Real-time every 10% increase while charging
    const decade = Math.floor(pct / 10) * 10;
    if (decade >= 10 && decade > lastAnnouncedDecadeRef.current) {
      lastAnnouncedDecadeRef.current = decade;
      if (!announcedTargetsRef.current.has(decade)) {
        emitBatteryAlert(`Boss, abhi ${decade}% ho gaya`, `Battery ${decade}% - Zoya`);
      }
    }
  };

  const handleBatterySnapshotRef = useRef(handleBatterySnapshot);
  handleBatterySnapshotRef.current = handleBatterySnapshot;

  useEffect(() => {
    let mounted = true;
    type BatteryManagerLike = {
      level: number;
      charging: boolean;
      dischargingTime?: number;
      addEventListener: (event: string, cb: () => void) => void;
      removeEventListener: (event: string, cb: () => void) => void;
    };
    let batteryObj: BatteryManagerLike | null = null;
    const onBatteryChange = () => {
      if (!mounted || !batteryObj) return;
      setDischargingTimeSec(typeof batteryObj.dischargingTime === 'number' ? batteryObj.dischargingTime : null);
      handleBatterySnapshotRef.current(Math.round(batteryObj.level * 100), batteryObj.charging);
    };
    const navWithBattery = navigator as Navigator & {
      getBattery?: () => Promise<BatteryManagerLike>;
    };
    if (typeof navWithBattery.getBattery === 'function') {
      navWithBattery
        .getBattery()
        .then((bat) => {
          if (!mounted) return;
          batteryObj = bat;
          const initialPct = Math.max(0, Math.min(100, Math.round(bat.level * 100)));
          batteryStateRef.current = { level: initialPct, isCharging: bat.charging };
          lastAnnouncedDecadeRef.current = bat.charging ? Math.floor(initialPct / 10) * 10 : -1;
          setBatteryLevel(initialPct);
          setIsCharging(bat.charging);
          setDischargingTimeSec(typeof bat.dischargingTime === 'number' ? bat.dischargingTime : null);
          bat.addEventListener('chargingchange', onBatteryChange);
          bat.addEventListener('levelchange', onBatteryChange);
        })
        .catch(() => {
          // ignore unsupported browser Battery API
        });
    }
    return () => {
      mounted = false;
      clearFullChargeReminderTimer();
      if (batteryObj) {
        batteryObj.removeEventListener('chargingchange', onBatteryChange);
        batteryObj.removeEventListener('levelchange', onBatteryChange);
      }
    };
  }, []);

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

  const activateConversationWindow = (seconds = 30) => {
    conversationDeadlineRef.current = Date.now() + seconds * 1000;
    setConversationSecondsLeft(seconds);
  };

  const clearMicRestartTimer = () => {
    if (micRestartTimerRef.current !== null) {
      window.clearTimeout(micRestartTimerRef.current);
      micRestartTimerRef.current = null;
    }
  };

  const scheduleContinuousMic = (delayMs: number) => {
    clearMicRestartTimer();
    if (!alwaysListeningRef.current || micBlockedRef.current) return;
    micRestartTimerRef.current = window.setTimeout(() => {
      micRestartTimerRef.current = null;
      if (!alwaysListeningRef.current || micBlockedRef.current) return;
      if (isSpeakingRef.current || isThinkingRef.current) {
        scheduleContinuousMic(450);
        return;
      }
      startContinuousRecognitionRef.current();
    }, delayMs);
  };

  const speak = (text: string) => {
    if (!text.trim()) {
      isSpeakingRef.current = false;
      setIsSpeaking(false);
      if (alwaysListeningRef.current) {
        scheduleContinuousMic(1000);
      }
      return;
    }
    stopVoiceRecognition();
    clearMicRestartTimer();
    setIsListening(false);
    isSpeakingRef.current = true;
    setIsSpeaking(true);

    speakZoya(
      text,
      settings.selectedLanguage,
      settings.speechRate,
      settings.speechPitch,
      () => {
        isSpeakingRef.current = true;
        setIsSpeaking(true);
      },
      () => {
        isSpeakingRef.current = false;
        setIsSpeaking(false);
        // LIA continuous loop: never stop after speaking — immediately keep listening!
        if (alwaysListeningRef.current) {
          if (!wakeWordEnabledRef.current) {
            activateConversationWindow(120);
          }
          setLastTranscript(wakeWordEnabledRef.current ? 'Hey Siri bol kar commands do...' : VOICE_LISTENING_PROMPT);
          scheduleContinuousMic(400);
        }
      },
      settings.cuteVoiceEnabled ?? true,
      {
        naturalPause: settings.naturalPauseEnabled ?? true,
        systemVoiceHindi: false,
        geminiTtsEnabled: settings.geminiTtsEnabled ?? true,
        voiceName: settings.geminiVoiceName || 'Achernar',
        preferredTtsVoiceName: settings.preferredTtsVoiceName || '',
        personality: settings.voicePersonality || 'Soft and Gentle',
        tone: settings.voiceTone || 'Sweet, warm, calm and friendly',
      }
    );
  };

  const speakIncomingCaller = (callerName: string, callerNumber?: string) => {
    stopVoiceRecognition();
    clearMicRestartTimer();
    setIsListening(false);
    isSpeakingRef.current = true;
    setIsSpeaking(true);

    const res = speakCallerAnnouncement(
      callerName,
      callerNumber || '+91 98765 43210',
      settings.selectedLanguage,
      settings.speechRate,
      settings.speechPitch,
      settings.cuteVoiceEnabled ?? true,
      () => {
        isSpeakingRef.current = true;
        setIsSpeaking(true);
      },
      () => {
        isSpeakingRef.current = false;
        setIsSpeaking(false);
        if (alwaysListeningRef.current) {
          scheduleContinuousMic(1000);
        }
      },
      {
        systemVoiceHindi: false,
        geminiTtsEnabled: settings.geminiTtsEnabled ?? true,
        voiceName: settings.geminiVoiceName || 'Achernar',
        personality: settings.voicePersonality || 'Soft and Gentle',
        tone: settings.voiceTone || 'Sweet, warm, calm and friendly',
      }
    );

    setIncomingCall({
      active: true,
      name: res.displayTitle,
      number: res.effectiveNumber,
    });
    setVoiceBanner({ userCommand: 'Incoming Call', zoyaReply: res.displayText });
    setLastReply(res.displayText);
  };

  const captureSilentWebFrontPhoto = async (): Promise<string | undefined> => {
    if (!navigator.mediaDevices?.getUserMedia) return undefined;
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 } },
        audio: false,
      });
      try {
        const video = document.createElement('video');
        video.srcObject = stream;
        video.muted = true;
        video.playsInline = true;
        await video.play();
        await new Promise((r) => window.setTimeout(r, 180));
        const canvas = document.createElement('canvas');
        canvas.width = video.videoWidth || 640;
        canvas.height = video.videoHeight || 480;
        const ctx = canvas.getContext('2d');
        ctx?.drawImage(video, 0, 0, canvas.width, canvas.height);
        return canvas.toDataURL('image/jpeg', 0.85);
      } finally {
        stream.getTracks().forEach((t) => t.stop());
      }
    } catch {
      return undefined;
    }
  };

  const triggerTouchGuardAlarm = (gForce = 4.9, triggerSource = 'Motion') => {
    const id = `intr_${Date.now()}`;
    setTouchGuardAlarm(true);
    startWebSiren();
    setSettings((prev) => ({
      ...prev,
      intruderLogs: [
        {
          id,
          timestamp: Date.now(),
          detail:
            triggerSource === 'Screen ON'
              ? 'Screen ON detected (Touch Guard)'
              : 'Phone movement detected (Touch Guard)',
          gForce,
          galleryAlbum: 'DCIM/Zoya Guard',
          triggerSource,
        },
        ...prev.intruderLogs,
      ].slice(0, 40),
    }));
    void captureSilentWebFrontPhoto().then((photoDataUrl) => {
      if (!photoDataUrl) return;
      setSettings((prev) => ({
        ...prev,
        intruderLogs: prev.intruderLogs.map((l) => (l.id === id ? { ...l, photoDataUrl } : l)),
      }));
    });
  };

  const stopTouchGuardAlarm = () => {
    stopWebSiren();
    setTouchGuardAlarm(false);
    setTouchGuardArmed(false);
  };

  const clearFindPhoneTimers = () => {
    findPhoneTimersRef.current.forEach((id) => window.clearTimeout(id));
    findPhoneTimersRef.current = [];
  };

  const stopFindMyPhone = (speakConfirm = true) => {
    clearFindPhoneTimers();
    stopFindPhoneAlarm();
    stopZoyaSpeech();
    if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
      navigator.vibrate(0);
    }
    findMyPhoneActiveRef.current = false;
    setFindMyPhoneActive(false);
    setFindPhoneFlashOn(false);
    if (speakConfirm) {
      const reply = 'Mil gaya na Boss? Maine bola tha mai yahi hu 😎';
      setVoiceBanner({ userCommand: 'Mil gaya Zoya', zoyaReply: reply });
      setLastReply(reply);
      speakRef.current(reply);
    }
  };

  const startFindMyPhone = () => {
    clearFindPhoneTimers();
    findMyPhoneActiveRef.current = true;
    setFindMyPhoneActive(true);
    setFindPhoneFlashOn(true);

    unlockReminderAudio();
    startFindPhoneAlarm();
    vibrateFindPhonePattern();

    const firstMsg = 'Boss mai yaha hu! Yaha hu! Idhar dekho!';
    setVoiceBanner({ userCommand: 'Phone Dhoondo 📱', zoyaReply: firstMsg });
    setLastReply(firstMsg);
    speakRef.current(firstMsg);

    // Blink flash indicator ON-OFF 5 times (~300ms per toggle)
    for (let i = 1; i <= 10; i++) {
      const t = window.setTimeout(() => {
        if (!findMyPhoneActiveRef.current) return;
        setFindPhoneFlashOn(i % 2 === 0);
      }, i * 300);
      findPhoneTimersRef.current.push(t);
    }

    // Repeat "Boss mai yaha hu!" 3 times with ~2 second gaps
    [2500, 5000, 7500].forEach((delayMs) => {
      const t = window.setTimeout(() => {
        if (!findMyPhoneActiveRef.current) return;
        speakRef.current('Boss mai yaha hu!');
      }, delayMs);
      findPhoneTimersRef.current.push(t);
    });

    // Auto stop after 10 seconds
    const endTimer = window.setTimeout(() => {
      if (findMyPhoneActiveRef.current) {
        stopFindMyPhone(false);
      }
    }, 10_000);
    findPhoneTimersRef.current.push(endTimer);
  };

  useEffect(() => {
    return () => {
      clearFindPhoneTimers();
      stopFindPhoneAlarm();
      stopMiniPlayerDemoAudio();
    };
  }, []);

  const startMiniPlayerPlaylist = (tracks: WebMiniPlayerTrack[], startIndex = 0) => {
    if (tracks.length === 0) return;
    const safeIdx = ((startIndex % tracks.length) + tracks.length) % tracks.length;
    setMiniPlayer({ tracks, index: safeIdx, isPlaying: true });
    startMiniPlayerDemoAudio(safeIdx);
  };

  const toggleMiniPlayerPlayPause = () => {
    const cur = miniPlayerRef.current;
    if (!cur) return;
    if (cur.isPlaying) {
      stopMiniPlayerDemoAudio();
      setMiniPlayer({ ...cur, isPlaying: false });
    } else {
      startMiniPlayerDemoAudio(cur.index);
      setMiniPlayer({ ...cur, isPlaying: true });
    }
  };

  const nextMiniPlayerTrack = () => {
    const cur = miniPlayerRef.current;
    if (!cur || cur.tracks.length === 0) return;
    const nextIdx = (cur.index + 1) % cur.tracks.length;
    setMiniPlayer({ ...cur, index: nextIdx, isPlaying: true });
    startMiniPlayerDemoAudio(nextIdx);
  };

  const prevMiniPlayerTrack = () => {
    const cur = miniPlayerRef.current;
    if (!cur || cur.tracks.length === 0) return;
    const prevIdx = (cur.index - 1 + cur.tracks.length) % cur.tracks.length;
    setMiniPlayer({ ...cur, index: prevIdx, isPlaying: true });
    startMiniPlayerDemoAudio(prevIdx);
  };

  const closeMiniPlayer = () => {
    stopMiniPlayerDemoAudio();
    setMiniPlayer(null);
  };

  const startYouTubePlayer = (query: string, mode: 'music' | 'video') => {
    const cleanQuery = query.trim() || (mode === 'video' ? 'funny video' : 'Hindi Hit Songs');
    stopMiniPlayerDemoAudio();
    setMiniPlayer(null);
    const queue = buildYouTubeQueueForQuery(cleanQuery, mode);
    setYoutubePlayer({
      query: cleanQuery,
      mode,
      queue,
      index: 0,
      isPlaying: true,
      soundOn: true,
    });
    startMiniPlayerDemoAudio(0);
  };

  const toggleYouTubePlayPause = () => {
    const cur = youtubePlayerRef.current;
    if (!cur) return;
    const nextPlaying = !cur.isPlaying;
    setYoutubePlayer({ ...cur, isPlaying: nextPlaying });
    if (nextPlaying && cur.soundOn) {
      startMiniPlayerDemoAudio(cur.index);
    } else {
      stopMiniPlayerDemoAudio();
    }
  };

  const nextYouTubeItem = () => {
    const cur = youtubePlayerRef.current;
    if (!cur || cur.queue.length === 0) return;
    const nextIdx = (cur.index + 1) % cur.queue.length;
    setYoutubePlayer({ ...cur, index: nextIdx, isPlaying: true });
    if (cur.soundOn) {
      startMiniPlayerDemoAudio(nextIdx);
    }
  };

  const prevYouTubeItem = () => {
    const cur = youtubePlayerRef.current;
    if (!cur || cur.queue.length === 0) return;
    const prevIdx = (cur.index - 1 + cur.queue.length) % cur.queue.length;
    setYoutubePlayer({ ...cur, index: prevIdx, isPlaying: true });
    if (cur.soundOn) {
      startMiniPlayerDemoAudio(prevIdx);
    }
  };

  const selectYouTubeItem = (index: number) => {
    const cur = youtubePlayerRef.current;
    if (!cur || cur.queue.length === 0) return;
    const safeIdx = ((index % cur.queue.length) + cur.queue.length) % cur.queue.length;
    setYoutubePlayer({ ...cur, index: safeIdx, isPlaying: true });
    if (cur.soundOn) {
      startMiniPlayerDemoAudio(safeIdx);
    }
  };

  const toggleYouTubeSound = () => {
    const cur = youtubePlayerRef.current;
    if (!cur) return;
    const nextSound = !cur.soundOn;
    setYoutubePlayer({ ...cur, soundOn: nextSound });
    if (nextSound && cur.isPlaying) {
      startMiniPlayerDemoAudio(cur.index);
    } else {
      stopMiniPlayerDemoAudio();
    }
  };

  const closeYouTubePlayer = () => {
    stopMiniPlayerDemoAudio();
    setYoutubePlayer(null);
  };

  const resetAutoCareTracking = () => {
    autoCareStage1TriggeredRef.current = false;
    autoCareContinueDeadlineRef.current = 0;
    autoCareLastWarnDeadlineRef.current = 0;
    autoCareTestModeRef.current = false;
    setAutoCareSeconds(0);
    setAutoCareWarning(null);
  };

  const triggerAutoCareStep1 = (forceNightCare = false, isTest = false) => {
    const cur = settingsRef.current;
    const speech = getAutoCarePersonaSpeech(cur.selectedMoodId, cur.autoCareThresholdMinutes, forceNightCare);
    const activeMood = getMoodById(speech.effectivePersonaId);
    const label =
      cur.selectedMoodId === 'auto'
        ? `Auto · ${activeMood.emoji} ${activeMood.name}`
        : `${activeMood.emoji} ${activeMood.name}`;
    const title = forceNightCare || speech.isNightWindow ? 'Night Care · Break Le Lo Boss?' : 'Break Le Lo Boss?';

    autoCareTestModeRef.current = isTest;
    autoCareStage1TriggeredRef.current = true;
    setAutoCareWarning({
      stage: 1,
      title,
      message: speech.message,
      personaLabel: label,
      isTest,
    });
    setVoiceBanner({ userCommand: `Auto Care · ${label}`, zoyaReply: speech.message });
    setLastReply(speech.message);
    speakRef.current(speech.message);
  };

  const triggerAutoCareStep2 = (isTest = false) => {
    const cur = settingsRef.current;
    const speech = getAutoCarePersonaSpeech(cur.selectedMoodId, cur.autoCareThresholdMinutes);
    const activeMood = getMoodById(speech.effectivePersonaId);
    const label = `${activeMood.emoji} ${activeMood.name}`;

    autoCareContinueDeadlineRef.current = 0;
    autoCareLastWarnDeadlineRef.current = Date.now() + (isTest ? 12_000 : 60_000);
    setAutoCareWarning({
      stage: 2,
      title: isTest ? 'Last Warning (Test) · 1 Min Left!' : 'Last Warning · 1 Min Left!',
      message: AUTO_CARE_LAST_WARNING_SPEECH,
      personaLabel: label,
      isTest,
    });
    setVoiceBanner({ userCommand: 'Auto Care Last Warning', zoyaReply: AUTO_CARE_LAST_WARNING_SPEECH });
    setLastReply(AUTO_CARE_LAST_WARNING_SPEECH);
    speakRef.current(AUTO_CARE_LAST_WARNING_SPEECH);
  };

  const triggerAutoCareStep3 = () => {
    const cur = settingsRef.current;
    autoCareLastWarnDeadlineRef.current = 0;
    autoCareContinueDeadlineRef.current = 0;
    setAutoCareWarning(null);

    if (!cur.autoCareScreenAutoOffEnabled) {
      const speech = getAutoCarePersonaSpeech(cur.selectedMoodId, cur.autoCareThresholdMinutes);
      setVoiceBanner({ userCommand: 'Auto Care Reminder', zoyaReply: speech.message });
      setLastReply(speech.message);
      speakRef.current(speech.message);
      autoCareCooldownUntilRef.current = Date.now() + 5 * 60_000;
      resetAutoCareTracking();
      return;
    }

    const lockUntil = Date.now() + 5 * 60_000;
    autoCareCooldownUntilRef.current = lockUntil;
    setAutoCareSeconds(0);
    autoCareStage1TriggeredRef.current = false;
    setAutoCareBreakLockUntil(lockUntil);
    setVoiceBanner({ userCommand: 'Break Time Boss!', zoyaReply: AUTO_CARE_BREAK_LOCK_TEXT });
    setLastReply(AUTO_CARE_SCREEN_OFF_SPEECH);
    speakRef.current(AUTO_CARE_SCREEN_OFF_SPEECH);
  };

  const handleAutoCareTakeBreak = () => {
    const cooldown = Date.now() + 5 * 60_000;
    autoCareCooldownUntilRef.current = cooldown;
    resetAutoCareTracking();
    setAutoCareBreakLockUntil(0);
    setVoiceBanner({ userCommand: '5 Min Break', zoyaReply: AUTO_CARE_BREAK_CONFIRM_SPEECH });
    setLastReply(AUTO_CARE_BREAK_CONFIRM_SPEECH);
    speakRef.current(AUTO_CARE_BREAK_CONFIRM_SPEECH);
  };

  const handleAutoCareContinue = () => {
    const wasTest = autoCareWarning?.isTest || autoCareTestModeRef.current;
    autoCareTestModeRef.current = false;
    setAutoCareWarning(null);
    autoCareContinueDeadlineRef.current = Date.now() + (wasTest ? 10_000 : 10 * 60_000);
  };

  const dismissAutoCareBreakLock = () => {
    autoCareCooldownUntilRef.current = 0;
    setAutoCareBreakLockUntil(0);
    resetAutoCareTracking();
  };

  useEffect(() => {
    const onVisibility = () => {
      const now = Date.now();
      if (document.visibilityState === 'hidden') {
        autoCareHiddenAtRef.current = now;
      } else {
        if (autoCareHiddenAtRef.current > 0 && now - autoCareHiddenAtRef.current >= 3 * 60_000) {
          resetAutoCareTracking();
        }
        autoCareHiddenAtRef.current = 0;
      }
    };
    document.addEventListener('visibilitychange', onVisibility);

    const timer = window.setInterval(() => {
      const cur = settingsRef.current;
      if (!cur.autoCareEnabled) return;
      if (document.visibilityState !== 'visible') return;

      const now = Date.now();
      if (autoCareCooldownUntilRef.current > 0) {
        if (now < autoCareCooldownUntilRef.current) return;
        autoCareCooldownUntilRef.current = 0;
        setAutoCareBreakLockUntil(0);
      }

      if (autoCareLastWarnDeadlineRef.current > 0 && now >= autoCareLastWarnDeadlineRef.current) {
        triggerAutoCareStep3();
        return;
      }

      if (autoCareContinueDeadlineRef.current > 0 && now >= autoCareContinueDeadlineRef.current) {
        triggerAutoCareStep2(autoCareTestModeRef.current);
        return;
      }

      setAutoCareSeconds((prev) => {
        const next = prev + 1;
        const mins = Math.floor(next / 60);
        const threshold = [30, 45, 60].includes(cur.autoCareThresholdMinutes) ? cur.autoCareThresholdMinutes : 45;
        const nightHit = cur.autoCareNight11PmEnabled && isNightCareWindow() && mins >= 30;
        const dayHit = cur.autoCareReminderEnabled && mins >= threshold;
        if (!autoCareStage1TriggeredRef.current && (nightHit || dayHit)) {
          window.setTimeout(() => triggerAutoCareStep1(nightHit, false), 0);
        }
        return next;
      });
    }, 1000);

    return () => {
      document.removeEventListener('visibilitychange', onVisibility);
      window.clearInterval(timer);
    };
  }, []);

  const showStatusToast = (label: string) => {
    setStatusToast(label);
    if (statusToastTimerRef.current !== null) {
      window.clearTimeout(statusToastTimerRef.current);
    }
    statusToastTimerRef.current = window.setTimeout(() => {
      setStatusToast(null);
      statusToastTimerRef.current = null;
    }, 3200);
  };

  const getEffectiveScanContext = (): ScreenScanContext => {
    const dl = downloadTrackerRef.current;
    const yt = youtubePlayerRef.current;
    const wa = whatsappDemoModal;
    const forced = screenScannerSceneRef.current;

    let resolvedScene: Exclude<ScreenSceneType, 'AUTO'> = 'HOME';
    if (forced !== 'AUTO') {
      resolvedScene = forced;
    } else if (yt) {
      resolvedScene = 'YOUTUBE';
    } else if (wa) {
      resolvedScene = 'WHATSAPP';
    } else if (screen === 'LIVE_CAMERA' || photoCaptureSession) {
      resolvedScene = 'GALLERY';
    } else if (screen === 'HOME') {
      resolvedScene = 'HOME';
    } else {
      resolvedScene = dl.active && dl.progress > 0 && dl.progress < 100 ? 'CHROME' : 'HOME';
    }

    const template =
      SCREEN_DEMO_SCENES.find((s) => s.id === resolvedScene) ?? SCREEN_DEMO_SCENES[0];

    return {
      scene: resolvedScene,
      appName: template.appName,
      detailSummary:
        resolvedScene === 'YOUTUBE' && yt
          ? yt.query
          : resolvedScene === 'WHATSAPP' && wa
            ? `${wa.recipient} ka chat`
            : template.detailSummary,
      pageText:
        resolvedScene === 'YOUTUBE' && yt
          ? `YouTube abhi khula hai: ${yt.queue[yt.index]?.title || yt.query}.`
          : resolvedScene === 'WHATSAPP' && wa
            ? `WhatsApp Chat — ${wa.recipient}: "${wa.message}".`
            : template.pageText,
      youtubeQuery: yt?.query || 'Arijit Singh',
      whatsappContact: wa?.recipient || 'Ammi',
      downloadActive: dl.active,
      downloadProgress: dl.progress,
      downloadFileName: dl.fileName,
    };
  };

  const performScreenshot = (ctx: ScreenScanContext): string => {
    const dataUrl = capturePreviewViewportPngDataUrl(
      ctx.appName,
      ctx.detailSummary || ctx.appName,
      ctx.pageText,
      theme.accent,
      {
        fileName: downloadTrackerRef.current.fileName,
        progress: downloadTrackerRef.current.progress,
        active: downloadTrackerRef.current.active,
      }
    );
    const shot: CapturedScreenshotItem = {
      id: `shot_${Date.now()}`,
      dataUrl,
      title: `Zoya Screenshot · ${ctx.appName}`,
      sceneLabel: ctx.appName,
      timestamp: Date.now(),
    };
    setCapturedScreenshots((prev) => [shot, ...prev].slice(0, 12));
    try {
      const a = document.createElement('a');
      a.href = dataUrl;
      a.download = `Zoya_Screenshot_${shot.timestamp}.png`;
      a.click();
    } catch {
      // ignore if download blocked
    }
    showStatusToast('Ho gaya Boss, Screenshot Gallery me save kar di hu');
    return SCREENSHOT_SAVED_SPEECH;
  };

  const executeDeviceAction = (action: string, userCmd: string): string => {
    if (action === 'torch_on') {
      updateHw({ torchEnabled: true });
      showStatusToast('Ho gaya Babu, Torch jala di hu ❤️');
      return 'Ho gaya Babu, Torch jala di hu ❤️';
    }
    if (action === 'torch_off') {
      updateHw({ torchEnabled: false });
      showStatusToast('Ho gaya Babu, Torch band kar di hu');
      return 'Ho gaya Babu, Torch band kar di hu';
    }
    if (action === 'bluetooth_on') {
      updateHw({ bluetoothEnabled: true });
      showStatusToast('Bluetooth ON kar di hu Boss');
      return 'Bluetooth on kar di hu Boss.';
    }
    if (action === 'bluetooth_off') {
      updateHw({ bluetoothEnabled: false });
      showStatusToast('Bluetooth band kar di hu Boss');
      return 'Bluetooth band kar di hu Boss.';
    }
    if (action === 'bluetooth_status') {
      const on = settingsRef.current.hardwareState.bluetoothEnabled;
      return on
        ? 'Boss, Bluetooth abhi ON hai.'
        : 'Boss, Bluetooth abhi OFF hai, bolo to ON kar du?';
    }
    if (action === 'wifi_on' || action === 'wifi_off') {
      const on = action === 'wifi_on';
      updateHw({ wifiEnabled: on });
      const msg = on
        ? 'Wi-Fi ON kar di hu Boss'
        : 'Wi-Fi band kar di hu Boss';
      showStatusToast(msg);
      return `${msg}.`;
    }
    if (action === 'wifi_status') {
      const on = settingsRef.current.hardwareState.wifiEnabled;
      return on
        ? 'Boss, Wi-Fi abhi ON hai.'
        : 'Boss, Wi-Fi abhi OFF hai, bolo to ON kar du?';
    }
    if (action === 'location_on' || action === 'location_off') {
      const on = action === 'location_on';
      return on
        ? 'Boss, Location ke liye setting khol rahi hu, waha se ON karna padega'
        : 'Boss, Location ke liye setting khol rahi hu, waha se OFF karna padega';
    }
    if (action === 'location_status') {
      return 'Boss, Location permission active hai.';
    }
    if (action === 'brightness_full') {
      updateHw({ brightness: 1 });
      if (isOfflineModeRef.current) {
        showStatusToast(OFFLINE_PREVIEW_NOTICE);
        return 'Kar di hu Boss';
      }
      return 'Brightness full kar di hai!';
    }
    if (action === 'brightness_low') {
      updateHw({ brightness: 0.35 });
      if (isOfflineModeRef.current) {
        showStatusToast(OFFLINE_PREVIEW_NOTICE);
        return 'Kar di hu Boss';
      }
      return 'Brightness kam kar di hai.';
    }
    if (action === 'open_notifications_panel') {
      navigateTo('DEVICE_CONTROLS');
      showStatusToast(OFFLINE_PREVIEW_NOTICE);
      return isOfflineModeRef.current
        ? 'Kar di hu Boss'
        : 'Ho gaya Boss, Notification Bar aur Quick Controls khol diye!';
    }
    if (action.startsWith('app_lock:')) {
      const target = normalizeAppLockTarget(action.slice('app_lock:'.length)) || 'App';
      setSettings((prev) => {
        const existing = prev.lockedApps ?? [];
        const has = existing.some((a) => a.toLowerCase() === target.toLowerCase());
        return {
          ...prev,
          lockedApps: has ? existing : [...existing, target],
        };
      });
      showStatusToast(`${target} Lock ho gaya 🔒 · ${OFFLINE_PREVIEW_NOTICE}`);
      return 'Kar di hu Boss';
    }
    if (action.startsWith('app_unlock:')) {
      const target = normalizeAppLockTarget(action.slice('app_unlock:'.length)) || 'App';
      setSettings((prev) => ({
        ...prev,
        lockedApps: (prev.lockedApps ?? []).filter((a) => a.toLowerCase() !== target.toLowerCase()),
      }));
      showStatusToast(`${target} Unlock ho gaya 🔓`);
      return 'Kar di hu Boss';
    }
    if (action === 'lock_phone') {
      showStatusToast(PHONE_LOCK_PREVIEW_NOTICE);
      setTimeout(() => setIsPhoneLocked(true), 350);
      return PHONE_LOCK_CONFIRM_SPEECH;
    }
    if (action === 'hide_zoya') {
      showStatusToast(HIDE_SOS_PREVIEW_NOTICE);
      setTimeout(() => {
        updateSettings({ isHiddenMode: true });
      }, 650);
      return HIDE_MODE_CONFIRM_SPEECH;
    }
    if (action === 'unhide_zoya') {
      updateSettings({ isHiddenMode: false });
      showStatusToast('Aa gayi Boss, Zoya App List me wapas aa gayi ✅');
      return UNHIDE_MODE_CONFIRM_SPEECH;
    }
    if (action === 'sos_emergency') {
      const dispatchId = `sos_${Date.now()}`;
      const defaultLat = 23.2599;
      const defaultLng = 77.4126;
      setSosDispatch({
        id: dispatchId,
        recipient: 'Ammi',
        latitude: defaultLat,
        longitude: defaultLng,
        accuracyMeters: 12,
        mapUrl: `https://maps.google.com/?q=${defaultLat},${defaultLng}`,
        smsSent: false,
        whatsappSent: false,
        stage: 'LOCATING',
        statusLabel: 'Live GPS location fetch ho rahi hai...',
        timestamp: Date.now(),
      });
      showStatusToast(HIDE_SOS_PREVIEW_NOTICE);
      if (navigator.geolocation) {
        navigator.geolocation.getCurrentPosition(
          (pos) => {
            const lat = Number(pos.coords.latitude.toFixed(5));
            const lng = Number(pos.coords.longitude.toFixed(5));
            const acc = Math.max(5, Math.round(pos.coords.accuracy || 12));
            setSosDispatch((prev) =>
              prev && prev.id === dispatchId
                ? {
                    ...prev,
                    latitude: lat,
                    longitude: lng,
                    accuracyMeters: acc,
                    mapUrl: `https://maps.google.com/?q=${lat},${lng}`,
                  }
                : prev
            );
          },
          () => {
            // Keep clean demo GPS pin if geolocation is blocked in iframe
          },
          { enableHighAccuracy: true, timeout: 1400 }
        );
      }
      window.setTimeout(() => {
        setSosDispatch((prev) =>
          prev && prev.id === dispatchId
            ? {
                ...prev,
                stage: 'SENDING',
                smsSent: true,
                statusLabel: 'Emergency SMS + WhatsApp location Ammi ko bheji ja rahi hai...',
              }
            : prev
        );
      }, 450);
      window.setTimeout(() => {
        setSosDispatch((prev) =>
          prev && prev.id === dispatchId
            ? {
                ...prev,
                stage: 'SENT',
                smsSent: true,
                whatsappSent: true,
                statusLabel: 'Location Ammi ko bhej di hai ✅',
              }
            : prev
        );
      }, 950);
      return SOS_EMERGENCY_CONFIRM_SPEECH;
    }
    if (action === 'touch_guard_on') {
      setTouchGuardArmed(true);
      if (navigator.mediaDevices?.getUserMedia) {
        navigator.mediaDevices
          .getUserMedia({ video: { facingMode: 'user' }, audio: false })
          .then((s) => s.getTracks().forEach((t) => t.stop()))
          .catch(() => {
            speakRef.current('Boss, Permission de do? Camera allow karo tabhi photo khinch paungi');
          });
      }
      return 'Ha Boss, khayal rakhungi, aap jaiye. Koi chuyega to uski photo khinch lungi.';
    }
    if (action === 'touch_guard_off') {
      stopTouchGuardAlarm();
      return 'Ho gaya Boss, guard band kar diya';
    }
    if (action === 'check_intruder') {
      navigateTo('TOUCH_GUARD');
      if (settings.intruderLogs.length === 0) {
        setSelectedIntruderLogId(null);
        return 'Nahi Babu, aapke jaane ke baad kisi ne aapke phone ko touch nahi kiya. Aapka phone ekdum safe hai.';
      }
      setSelectedIntruderLogId(settings.intruderLogs[0].id);
      return 'Ha Babu, aapke jaane ke baad phone ko koi touch kar raha tha, dekho iski photo';
    }
    if (action === 'edge_lighting_on') {
      updateSettings({ edgeLightingEnabled: true });
      return 'Edge lighting on kar di.';
    }
    if (action === 'edge_lighting_off') {
      updateSettings({ edgeLightingEnabled: false });
      return 'Edge lighting off kar di.';
    }
    if (action === 'global_home') {
      navigateTo('HOME');
      return 'Ho gaya Boss, Home Screen pe aa gayi';
    }
    if (action === 'open_floating_orb') {
      updateSettings({ floatingOrbOverlay: true, alwaysListeningEnabled: true, wakeWordEnabled: true });
      return 'Ho gaya Boss, Floating Orb active kar diya';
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
      const lockedMatch = (settingsRef.current.lockedApps ?? []).find(
        (locked) => locked.toLowerCase() === key || key.includes(locked.toLowerCase())
      );
      if (lockedMatch) {
        showStatusToast(`${lockedMatch} Lock hai 🔒`);
        return `Babu, ${lockedMatch} abhi lock hai! Kholne ke liye bolo: ${lockedMatch} unlock kar do`;
      }
      if (key === 'home' || key === 'home screen' || key === 'homescreen') {
        navigateTo('HOME');
        return 'Lijiye, Home Screen aa gayi Meri Jaan';
      }
      if (key === 'orb' || key === 'floating orb') {
        updateSettings({ floatingOrbOverlay: true, alwaysListeningEnabled: true, wakeWordEnabled: true });
        return 'Ho gaya Mere Babu, Floating Orb active kar di hu';
      }
      if (key === 'gallery' || key === 'photos') {
        navigateTo('SCREEN_SCANNER');
        setScreenScannerScene('GALLERY');
        showStatusToast(isOfflineModeRef.current ? OFFLINE_PREVIEW_NOTICE : 'Gallery khul gayi Meri Jaan');
        return 'Lijiye, Gallery khul gayi Meri Jaan';
      }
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
        return 'Abhi kholti hu Mere Babu, Settings khul gayi';
      }
      if (key === 'camera') {
        navigateTo('LIVE_CAMERA');
        return 'Abhi kholti hu Mere Babu, Camera khul gaya';
      }
      const target = webMap[key];
      if (target) {
        if (!isOfflineModeRef.current) {
          openExternalLink(target.url);
        } else {
          showStatusToast(`${target.label} Offline Launch · ${OFFLINE_PREVIEW_NOTICE}`);
        }
        if (key === 'youtube' || key === 'yt') {
          return 'Abhi kholti hu Mere Babu';
        }
        if (key === 'instagram' || key === 'insta') {
          return 'Lijiye, Instagram khul gaya Meri Jaan';
        }
        return `Lijiye, ${target.label} khul gaya Meri Jaan`;
      }
      if (!isOfflineModeRef.current) {
        openExternalLink(`https://play.google.com/store/search?q=${encodeURIComponent(appName)}&c=apps`);
        return 'Babu, ye app phone me installed nahi hai';
      }
      showStatusToast(`${appName} Offline Launch · ${OFFLINE_PREVIEW_NOTICE}`);
      return 'Abhi kholti hu Mere Babu';
    }
    if (action.startsWith('vidmate_local:')) {
      const q = action.slice('vidmate_local:'.length).trim();
      const lowerQ = q.toLowerCase();
      if (!lowerQ) {
        startMiniPlayerPlaylist(PREVIEW_VIDMATE_TRACKS, 0);
        showStatusToast('Vidmate downloaded gaana Mini Player me chala di hu');
        return 'Mil gaya Boss, aapka downloaded gaana baja rahi hu';
      }
      const tokens = lowerQ.split(/\s+/).filter((t) => t.length >= 2);
      const matchedIdx = PREVIEW_VIDMATE_TRACKS.findIndex((t) => {
        const hay = `${t.title} ${t.artist}`.toLowerCase();
        return hay.includes(lowerQ) || (tokens.length > 0 && tokens.every((tok) => hay.includes(tok)));
      });
      if (matchedIdx >= 0) {
        startMiniPlayerPlaylist(PREVIEW_VIDMATE_TRACKS, matchedIdx);
        showStatusToast('Vidmate downloaded gaana Mini Player me chala di hu');
        return 'Mil gaya Boss, aapka downloaded gaana baja rahi hu';
      }
      pendingVidmateOnlineQueryRef.current = q;
      return 'Boss, ye gaana download me nahi mila, online baja du kya?';
    }
    if (action.startsWith('vidmate_online:')) {
      const q = action.slice('vidmate_online:'.length).trim() || 'latest hindi songs';
      startYouTubePlayer(q, 'music');
      showStatusToast(`VidMate player chala di hu Boss: ${q}`);
      return 'VidMate me chala diya Boss';
    }
    if (action.startsWith('youtube_search:')) {
      const q = action.slice('youtube_search:'.length).trim();
      startYouTubePlayer(q, 'music');
      showStatusToast('YouTube player chala di hu Boss');
      return formatYouTubeMusicReply(q);
    }
    if (action.startsWith('play_video:')) {
      const q = action.slice('play_video:'.length).trim() || 'funny video';
      startYouTubePlayer(q, 'video');
      showStatusToast('YouTube video chala di hu Boss');
      return formatVideoPlayReply(q);
    }
    if (action === 'stop_music') {
      stopMiniPlayerDemoAudio();
      setMiniPlayer(null);
      setYoutubePlayer(null);
      showStatusToast('Playback band kar di hu Boss');
      return 'Ho gaya Boss, band kar di hu';
    }
    if (action === 'next_song') {
      if (isOfflineModeRef.current) {
        if (miniPlayerRef.current) {
          nextMiniPlayerTrack();
        } else {
          startMiniPlayerPlaylist(PREVIEW_VIDMATE_TRACKS, 0);
        }
        showStatusToast(OFFLINE_PREVIEW_NOTICE);
        return 'Chala di hu Boss';
      }
      if (youtubePlayerRef.current) {
        nextYouTubeItem();
      } else if (miniPlayerRef.current) {
        nextMiniPlayerTrack();
      } else {
        startYouTubePlayer('Trending Hindi Songs', 'music');
      }
      showStatusToast('Agla gaana chala di hu Boss');
      return 'Ho gaya Boss, agla gaana chala di hu';
    }
    if (action.startsWith('play_music:')) {
      const q = action.slice('play_music:'.length).trim();
      if (isOfflineModeRef.current) {
        startMiniPlayerPlaylist(PREVIEW_VIDMATE_TRACKS, 0);
        showStatusToast(OFFLINE_PREVIEW_NOTICE);
        return 'Chala di hu Boss';
      }
      if (q) {
        startYouTubePlayer(q, 'music');
        showStatusToast('YouTube music chala di hu Boss');
        return formatYouTubeMusicReply(q);
      }
      startYouTubePlayer('Hindi Hit Songs', 'music');
      showStatusToast('Music chala di hu Boss');
      return 'Ho gaya Boss, Music chala di hu!';
    }
    if (action.startsWith('google_search:')) {
      const q = action.slice('google_search:'.length).trim();
      openExternalLink(`https://www.google.com/search?q=${encodeURIComponent(q)}`);
      return `Ho gaya Boss, Google par ${q} search kar diya!`;
    }
    if (action.startsWith('alarm:')) {
      const parts = action.slice('alarm:'.length).split(':');
      const rawTime = parts[0]?.trim() || '1 min';
      const title = parts.slice(1).join(':').trim() || 'Zoya Alarm';
      const parsed = parseReminderSchedule(rawTime);
      setSettings((prev) => ({
        ...prev,
        reminders: [
          {
            id: `r_${Date.now()}`,
            title,
            timeText: parsed.displayTime,
            enabled: true,
            triggerAt: parsed.triggerAt,
          },
          ...prev.reminders,
        ],
      }));
      return `Ho gaya Boss, ${parsed.displayTime} ke liye alarm set kar di hu!`;
    }
    if (action === 'call_answer') {
      if (incomingCall.active) {
        const caller = incomingCall.name;
        setIncomingCall({ active: false, name: caller, number: incomingCall.number });
        showStatusToast('Speaker pe call utha li hu');
        return `${caller} ki call speaker par utha li hai.`;
      }
      return 'Boss, abhi koi incoming call nahi aa rahi hai.';
    }
    if (action === 'call_reject') {
      if (incomingCall.active) {
        const caller = incomingCall.name;
        setIncomingCall({ active: false, name: caller, number: incomingCall.number });
        showStatusToast('Incoming call kaat di hu');
        return `${caller} ki call kaat di.`;
      }
      return 'Boss, abhi koi incoming call nahi aa rahi hai.';
    }
    if (action === 'call_ask_number') {
      awaitingDialNumberRef.current = true;
      pendingCallConfirmNumberRef.current = null;
      return 'Kaunsa number dial karna hai Boss?';
    }
    if (action.startsWith('call_confirm_number:')) {
      const num = action.slice('call_confirm_number:'.length).trim();
      pendingCallConfirmNumberRef.current = num;
      awaitingDialNumberRef.current = false;
      return `${num} pe call kar du Boss?`;
    }
    if (action.startsWith('call_direct:')) {
      const num = action.slice('call_direct:'.length).trim();
      const digits = num.replace(/[^+\d]/g, '');
      if (digits.length >= 5) {
        openExternalLink(`tel:${encodeURIComponent(digits)}`);
      }
      showStatusToast('Call laga di hu Boss');
      return `Ho gaya Boss, ${num} pe call laga di hu`;
    }
    if (action.startsWith('call:')) {
      const target = action.slice('call:'.length).trim();
      const digits = target.replace(/[^+\d]/g, '');
      if (digits.replace(/\D/g, '').length >= 5) {
        openExternalLink(`tel:${encodeURIComponent(digits)}`);
      }
      showStatusToast(`${target} ko call laga di hu Boss`);
      return `Ho gaya Boss, ${target} ko call laga di hu`;
    }
    if (action === 'take_photo') {
      setPhotoCaptureSession({ id: Date.now() });
      showStatusToast('Camera khol di hu Boss, photo khinch rahi hu');
      return 'Ok Boss, thik hai Boss, abhi khich deti hu';
    }
    if (action.startsWith('whatsapp:')) {
      const parts = action.split(':');
      const recipient = parts[1]?.trim() || '';
      const msg = parts.slice(2).join(':').trim();
      const digits = recipient.replace(/\D/g, '');
      const waDigits = digits.length === 10 ? `91${digits}` : digits;
      const waUrl =
        digits.length >= 7
          ? `https://wa.me/${waDigits}?text=${encodeURIComponent(msg)}`
          : `https://wa.me/?text=${encodeURIComponent(msg)}`;
      if (recipient || msg) {
        setWhatsappDemoModal({
          recipient: recipient || 'Contact',
          message: msg || 'Hello!',
          waUrl,
        });
        showStatusToast(`${recipient || 'Contact'} ko message bhej di hu Boss`);
        if (recipient && msg) {
          return `Ho gaya Boss, ${recipient} ko message bhej di hu - ${msg}`;
        }
        if (msg) {
          return `Ho gaya Boss, message bhej di hu - ${msg}`;
        }
      }
      openExternalLink(waUrl);
      return `Ho gaya Boss, WhatsApp khol diya!`;
    }
    if (action.startsWith('reminder:')) {
      const parts = action.split(':');
      const rawTime = parts[1]?.trim() || '1 min';
      const rawTitle = parts.slice(2).join(':').trim() || 'Reminder';
      const parsed = parseReminderSchedule(rawTime);
      const info = formatNaturalReminder(rawTitle);
      setSettings((prev) => ({
        ...prev,
        reminders: [
          {
            id: `r_${Date.now()}`,
            title: info.savedTitle,
            timeText: parsed.displayTime,
            enabled: true,
            triggerAt: parsed.triggerAt,
          },
          ...prev.reminders,
        ],
      }));
      if (info.savedTitle === 'Reminder') {
        return `Ho gaya Boss! ${parsed.displayTime} ke liye reminder set kar diya hai`;
      }
      return info.confirmationReply;
    }
    if (action === 'battery_status') {
      const info = estimateBatteryDoctorInfo(batteryLevel, isCharging, dischargingTimeSec);
      return info.spokenBackupText;
    }
    if (action === 'open_battery_announcer') {
      navigateTo('BATTERY_ANNOUNCER');
      return 'Ho gaya Boss, Battery Doctor khol diya';
    }
    if (action === 'open_phone_cooler') {
      setCoolerCooledRecently(false);
      navigateTo('PHONE_COOLER');
      return 'Dekhti hu Boss';
    }
    if (action === 'tell_joke') {
      return `Sunna Babu... ${pickFreshHindiJoke()} ... haha, kaisa laga Meri Jaan? 😊`;
    }
    if (action === 'tell_shayari') {
      return pickFreshCuteShayari();
    }
    if (action === 'mood_udaas') {
      const song = pickFreshMoodSong();
      if (isOfflineModeRef.current) {
        const idx = pickFreshVidmateTrackIndex(PREVIEW_VIDMATE_TRACKS.length);
        const track = PREVIEW_VIDMATE_TRACKS[idx] ?? PREVIEW_VIDMATE_TRACKS[0];
        startMiniPlayerPlaylist(PREVIEW_VIDMATE_TRACKS, idx);
        showStatusToast(`Vidmate downloaded gaana "${track.title}" chala di hu Boss 🎵`);
        return `Boss, kya hua? Batao na, main sun rahi hu ❤️ Chalo aapka man halka karne ke liye ${track.title} chala rahi hu.`;
      }
      startYouTubePlayer(song, 'music');
      showStatusToast(`YouTube / Vidmate par "${song}" chala di hu Boss 🎵`);
      return `Boss, kya hua? Batao na, main sun rahi hu ❤️ Chalo aapka man halka karne ke liye ${song} chala rahi hu.`;
    }
    if (action === 'mood_gussa') {
      const joke = pickFreshHindiJoke();
      return `Shant ho jao Boss, gussa sehat ke liye achha nahi... Ek deep saans lo, main ek funny joke sunati hu... ${joke}`;
    }
    if (action === 'mood_neend') {
      const story = pickFreshBedtimeStory();
      return `Chalo Boss, main aapko neend wali pyari si kahani sunati hu... aaram se so jaiye... ${story}`;
    }
    if (action === 'mood_bore') {
      const activity = pickFreshBoreActivity();
      return `Bore? Main hote hue? Chalo ek mast wala game khelte hai... ya gaana sunte hai! ${activity}`;
    }
    if (action === 'mood_game_play') {
      const activity = pickFreshBoreActivity();
      return `Haha, Chalo Boss, maza aayega! ${activity}`;
    }
    if (action.startsWith('save_user_name:')) {
      const cleanName = action.slice('save_user_name:'.length).trim();
      if (cleanName) {
        const formattedName = cleanName
          .split(/\s+/)
          .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
          .join(' ');
        setSettings((prev) => {
          const withoutOldName = prev.memories.filter((m) => !/^naam:\s*/i.test(m.fact) && !/^user ka naam:/i.test(m.fact));
          return {
            ...prev,
            userName: formattedName,
            memories: [
              { id: `m_name_${Date.now()}`, fact: `Naam: ${formattedName}`, createdAt: Date.now() },
              ...withoutOldName,
            ],
          };
        });
        return `Theek hai ${formattedName} Boss! Maine yaad rakh liya, aapka naam ${formattedName} hai.`;
      }
    }
    if (action === 'ask_user_name') {
      const memName = settingsRef.current.memories
        .map((m) => m.fact.match(/^(?:naam|user ka naam)\s*:\s*(.+)$/i)?.[1]?.trim())
        .find(Boolean);
      const savedName = memName || settingsRef.current.userName || 'Suraj Boss';
      return `Aapka naam ${savedName} hai Boss! Main kabhi nahi bhoolti.`;
    }
    if (action === 'find_my_phone') {
      startFindMyPhone();
      return 'Boss mai yaha hu! Yaha hu! Idhar dekho!';
    }
    if (action === 'stop_find_my_phone') {
      stopFindMyPhone(false);
      return 'Mil gaya na Boss? Maine bola tha mai yahi hu 😎';
    }
    if (action === 'open_auto_care') {
      navigateTo('AUTO_CARE');
      return 'Ho gaya Boss, Auto Care Mission khol diya!';
    }
    if (action === 'auto_care_on') {
      updateSettings({ autoCareEnabled: true });
      return 'Ho gaya Boss, Auto Care Mission ON kar diya. Aapka dhyan rakhungi!';
    }
    if (action === 'auto_care_off') {
      updateSettings({ autoCareEnabled: false });
      return 'Ho gaya Boss, Auto Care Mission OFF kar diya.';
    }
    if (action.startsWith('set_battery_target:')) {
      const levels = Array.from(
        new Set(
          action
            .slice('set_battery_target:'.length)
            .split(',')
            .map((n) => parseInt(n.trim(), 10))
            .filter((n) => !Number.isNaN(n) && n >= 1 && n <= 100)
        )
      ).sort((a, b) => a - b);
      if (levels.length === 0) {
        return 'Boss, kitne percent pe batana hai woh number boliye jaise 60% ya 80%.';
      }
      levels.forEach((lvl) => announcedTargetsRef.current.delete(lvl));
      updateSettings({ batteryTargetLevels: levels });
      const labelText =
        levels.length === 1
          ? `${levels[0]}%`
          : `${levels.slice(0, -1).map((l) => `${l}%`).join(', ')} aur ${levels[levels.length - 1]}%`;
      return `Ho gaya Boss, jaise hi ${labelText} hoga, main turant bata dungi.`;
    }
    if (action === 'read_notifications') {
      return readRealNotifications();
    }
    if (action.startsWith('reply_notification:')) {
      const parts = action.split(':');
      const sender = parts[1]?.trim() || '__last__';
      const replyMsg = parts.slice(2).join(':').trim() || 'Ok Boss';
      return handleNotificationReply(sender, replyMsg);
    }
    if (action === 'good_morning_briefing') {
      const activeList = settings.reminders
        .filter((r) => r.enabled)
        .map((r) => `${r.title} (${r.timeText})`)
        .join(', ');
      const firstName = settings.userName.split(/\s+/)[0] || settings.userName;
      const greeting =
        settings.selectedLanguage === 'English'
          ? `Good Morning Boss ${firstName}, awake already? What is the plan today? Weather is 24 degrees and clear. ${activeList ? `Your reminders: ${activeList}.` : 'No pending reminders right now.'}`
          : `Good Morning Boss, uth gaye? Aaj kya karna hai? Aaj mausam 24 degree aur ekdum saaf hai. ${activeList ? `Aapke reminders: ${activeList}.` : 'Abhi koi pending reminder nahi hai.'}`;
      setBriefingText(greeting);
      return greeting;
    }
    if (action === 'enable_screen_permission') {
      updateSettings({
        screenPermissionEnabled: true,
        permissionGrantedMap: { ...settingsRef.current.permissionGrantedMap, screen_scanner: true },
      });
      showStatusToast('Screen Dekhne Ki Permission ON ho gayi ✅');
      return 'Ho gaya Boss, Screen Dekhne Ki Permission ON kar di hai. Ab boliye kya scan karna hai?';
    }
    if (action === 'open_screen_scanner') {
      navigateTo('SCREEN_SCANNER');
      return 'Ho gaya Boss, Screen Scanner khol diya';
    }
    if (action === 'screen_scan') {
      if (!settingsRef.current.screenPermissionEnabled) {
        showStatusToast('Boss, Permission de do? Pehle Screen Permission ON karo');
        return SCREEN_PERMISSION_OFF_SPEECH;
      }
      const ctx = getEffectiveScanContext();
      const summary = buildScreenScanSummary(ctx);
      setLastScreenScanText(summary);
      showStatusToast('Screen scan complete ho gaya Boss');
      return summary;
    }
    if (action === 'read_screen_text') {
      if (!settingsRef.current.screenPermissionEnabled) {
        showStatusToast('Boss, Permission de do? Pehle Screen Permission ON karo');
        return SCREEN_PERMISSION_OFF_SPEECH;
      }
      const ctx = getEffectiveScanContext();
      const reply = buildScreenPageTextReply(ctx);
      setLastScreenScanText(reply);
      showStatusToast('Page text padh li hu Boss');
      return reply;
    }
    if (action === 'take_screenshot') {
      if (!settingsRef.current.screenPermissionEnabled) {
        showStatusToast('Boss, Permission de do? Pehle Screen Permission ON karo');
        return SCREEN_PERMISSION_OFF_SPEECH;
      }
      const ctx = getEffectiveScanContext();
      const reply = performScreenshot(ctx);
      setLastScreenScanText(reply);
      return reply;
    }
    if (action === 'download_status') {
      if (playStoreDownloadRef.current && playStoreDownloadRef.current.progress < 100) {
        const ps = playStoreDownloadRef.current;
        const reply = `Boss, abhi ${Math.round(ps.progress)}% Download hua hai (${ps.appName})`;
        setLastScreenScanText(reply);
        showStatusToast(PLAY_STORE_PREVIEW_NOTICE);
        return reply;
      }
      const reply = buildDownloadStatusReply(downloadTrackerRef.current);
      setLastScreenScanText(reply);
      showStatusToast('Download status check kar li hu Boss');
      return reply;
    }
    if (action === 'download_watch') {
      if (playStoreDownloadRef.current && playStoreDownloadRef.current.progress < 100) {
        setPlayStoreDownload((prev) => (prev ? { ...prev, watchRequested: true } : prev));
        showStatusToast(PLAY_STORE_PREVIEW_NOTICE);
        return PLAY_STORE_WATCH_ACK_SPEECH;
      }
      const cur = downloadTrackerRef.current;
      if (cur.active && cur.progress >= 100) {
        return DOWNLOAD_COMPLETE_SPEECH;
      }
      downloadCompleteAnnouncedRef.current = false;
      setDownloadTracker((prev) => ({
        ...prev,
        active: true,
        progress: prev.progress >= 100 ? 45 : prev.progress,
        notifyOnComplete: true,
        isSimulating: true,
      }));
      showStatusToast('Download watch active kar di hu Boss');
      return DOWNLOAD_WATCH_ACK_SPEECH;
    }
    if (action.startsWith('play_store_download:')) {
      const rawApp = action.slice('play_store_download:'.length).trim() || 'App';
      const meta = resolvePlayStoreAppMeta(rawApp);
      playStoreCompleteAnnouncedRef.current = false;
      pendingOpenDownloadedAppRef.current = null;
      setPlayStoreDownload({
        ...meta,
        progress: 6,
        status: 'SEARCHING',
        watchRequested: true,
      });
      showStatusToast(PLAY_STORE_PREVIEW_NOTICE);
      return formatPlayStoreDownloadStartReply(meta.appName);
    }
    if (action === 'enable_touch_control') {
      updateSettings({
        touchControlEnabled: true,
        permissionGrantedMap: {
          ...settingsRef.current.permissionGrantedMap,
          touch_control: true,
          accessibility: true,
        },
      });
      setLastTouchLog('Zoya Touch Control ON ✓');
      showStatusToast('Zoya Touch Control ON ho gaya ✅');
      return 'Ho gaya Boss, Zoya Touch Control ON kar diya! Isse Zoya aapke bolne par screen pe tap / type kar payegi';
    }
    if (action === 'disable_touch_control') {
      updateSettings({
        touchControlEnabled: false,
        permissionGrantedMap: {
          ...settingsRef.current.permissionGrantedMap,
          touch_control: false,
        },
      });
      setTouchPointerVisible(false);
      setTouchPendingTap(null);
      setLastTouchLog('Zoya Touch Control OFF');
      return 'Ho gaya Boss, Zoya Touch Control OFF kar diya';
    }
    if (action === 'open_touch_control') {
      navigateTo('TOUCH_CONTROL');
      return 'Ho gaya Boss, Zoya Touch Control khol diya!';
    }
    if (action === 'touch_pointer_hide') {
      setTouchPointerVisible(false);
      setTouchPendingTap(null);
      setLastTouchLog('Pointer hata diya');
      return 'Pointer hata diya Boss.';
    }
    if (action === 'touch_cancel_tap') {
      setTouchPendingTap(null);
      setLastTouchLog('Tap cancel kiya');
      return 'Theek hai Boss, tap nahi kiya.';
    }
    if (
      action === 'touch_pointer_show' ||
      action === 'touch_confirm_tap' ||
      action === 'touch_clear_text' ||
      action === 'touch_scroll_up' ||
      action === 'touch_scroll_down' ||
      action === 'touch_back' ||
      action === 'touch_prepare_send' ||
      action.startsWith('touch_pointer_move:') ||
      action.startsWith('touch_prepare_tap:') ||
      action.startsWith('touch_type:')
    ) {
      const enabled = Boolean(settingsRef.current.touchControlEnabled);
      if (!enabled) {
        const denied = 'Boss, pehle Zoya Touch Control ON karo. Isse Zoya aapke bolne par screen pe tap / type kar payegi';
        setLastTouchLog(denied);
        showStatusToast('Touch Control Permission OFF hai');
        return denied;
      }

      if (action === 'touch_pointer_show') {
        setTouchPointerVisible(true);
        setLastTouchLog('Screen Pointer visible hai');
        return 'Pointer dikha diya Boss! Boliye thoda upar, neeche, left ya right.';
      }
      if (action.startsWith('touch_pointer_move:')) {
        const rawDir = action.slice('touch_pointer_move:'.length).trim();
        const strong = rawDir.endsWith('_strong');
        const dir = rawDir.replace(/_strong$/, '');
        const step = strong ? 14 : 7;
        setTouchPointerVisible(true);
        setTouchPointerPos((prev) => ({
          x: Math.max(8, Math.min(92, dir === 'left' ? prev.x - step : dir === 'right' ? prev.x + step : prev.x)),
          y: Math.max(10, Math.min(90, dir === 'up' ? prev.y - step : dir === 'down' ? prev.y + step : prev.y)),
        }));
        const label = dir === 'up' ? 'upar' : dir === 'down' ? 'neeche' : dir;
        setLastTouchLog(`Pointer ${label} move kiya`);
        return `Pointer ${label} le aayi hu Boss! Tap karne ke liye bolo: Tap kar`;
      }
      if (action.startsWith('touch_prepare_tap:')) {
        const rawTarget = action.slice('touch_prepare_tap:'.length).trim();
        const lbl = !rawTarget || rawTarget === 'is_button' ? 'Yahan' : rawTarget;
        setTouchPointerVisible(true);
        if (rawTarget && rawTarget !== 'is_button') {
          const el = document.querySelector(`[data-zoya-target="${rawTarget.toLowerCase()}"]`) as HTMLElement | null;
          if (el) {
            const rect = el.getBoundingClientRect();
            setTouchPointerPos({
              x: ((rect.left + rect.width / 2) / Math.max(1, window.innerWidth)) * 100,
              y: ((rect.top + rect.height / 2) / Math.max(1, window.innerHeight)) * 100,
            });
          }
        }
        setTouchPendingTap({ label: lbl, selectorTarget: rawTarget || undefined });
        setLastTouchLog(`Confirmation wait: ${lbl}`);
        return 'Yahan tap kar du Boss?';
      }
      if (action === 'touch_prepare_send') {
        setTouchPointerVisible(true);
        const sendEl = document.querySelector('[data-zoya-target="send"]') as HTMLElement | null;
        if (sendEl) {
          const rect = sendEl.getBoundingClientRect();
          setTouchPointerPos({
            x: ((rect.left + rect.width / 2) / Math.max(1, window.innerWidth)) * 100,
            y: ((rect.top + rect.height / 2) / Math.max(1, window.innerHeight)) * 100,
          });
        }
        setTouchPendingTap({ label: 'Send', selectorTarget: 'send' });
        setLastTouchLog('Confirmation wait: Send');
        return 'Yahan tap kar du Boss?';
      }
      if (action === 'touch_confirm_tap') {
        const pending = touchPendingTapRef.current;
        setTouchPendingTap(null);
        const targetLabel = pending?.label || 'Pointer';
        if (pending?.selectorTarget === 'send' && touchTypedText.trim()) {
          const sentVal = touchTypedText.trim();
          setTouchTypedText('');
          setLastTouchLog(`Send tap kiya & message bheja: "${sentVal}"`);
          showStatusToast(`Sent: ${sentVal}`);
          return `Tap kar diya Boss! "${sentVal}" bhej diya hai.`;
        }
        if (pending?.selectorTarget) {
          const el = document.querySelector(`[data-zoya-target="${pending.selectorTarget.toLowerCase()}"]`) as HTMLElement | null;
          if (el) {
            el.focus();
          }
        }
        setLastTouchLog(`Tap kar diya: ${targetLabel}`);
        showStatusToast(`Tapped: ${targetLabel}`);
        return 'Tap kar diya Boss!';
      }
      if (action.startsWith('touch_type:')) {
        const val = action.slice('touch_type:'.length).trim();
        if (!val) {
          return 'Boss, kya type karna hai ye saaf boliye';
        }
        setTouchPointerVisible(true);
        setTouchTypedText(val);
        setLastTouchLog(`Typed: "${val}"`);
        showStatusToast(`Typed: ${val}`);
        return `Type kar diya Boss: ${val}`;
      }
      if (action === 'touch_clear_text') {
        setTouchTypedText('');
        setLastTouchLog('Box text saaf kar diya');
        showStatusToast('Text saaf kar diya');
        return 'Text saaf kar diya Boss!';
      }
      if (action === 'touch_scroll_up' || action === 'touch_scroll_down') {
        const up = action === 'touch_scroll_up';
        window.scrollBy({ top: up ? -260 : 260, behavior: 'smooth' });
        setTouchScrollOffset((prev) => Math.max(0, prev + (up ? -120 : 120)));
        setLastTouchLog(up ? 'Upar scroll kiya' : 'Neeche scroll kiya');
        return up ? 'Upar scroll kar diya Boss' : 'Neeche scroll kar diya Boss';
      }
      if (action === 'touch_back') {
        navigateBack();
        setLastTouchLog('Back dabaa ke wapas aa gayi');
        return 'Wapas aa gayi Boss';
      }
    }
    return 'Ho gaya Boss!';
  };

  const readRealNotifications = (): string => {
    const activeReminders = settings.reminders.filter((r) => r.enabled);
    if (activeReminders.length === 0) {
      return 'Abhi koi naya notification nahi hai';
    }
    const latest = activeReminders[0];
    return `Boss, Reminder par ${settings.assistantName || 'Zoya'} ka alert hai - ${latest.title} (${latest.timeText})`;
  };

  const handleNotificationReply = (sender: string, message: string): string => {
    const cleanSender = sender === '__last__' ? 'last message' : sender;
    if (cleanSender.toLowerCase().includes('instagram')) {
      openExternalLink('https://www.instagram.com');
      return 'Instagram me direct reply nahi hai, main Instagram khol rahi hoon';
    }
    return `Ho gaya Boss, ${cleanSender} ko reply bhej diya hai: ${message}`;
  };

  const parseWebReplyCommand = (raw: string): { sender: string; msg: string } | null => {
    const trimmed = raw.trim();
    const koMatch = trimmed.match(
      /^(.+?)\s+ko\s+(?:reply\s*(?:karo|kar|do|de\s*do)?|jawab\s*(?:de\s*do|do|de|dena)?)\b\s*[-:–—]?\s*(.*)$/i
    );
    if (koMatch && koMatch[2]?.trim()) {
      const who = koMatch[1].trim();
      const sender = ['isko', 'inse', 'usko', 'unhe', 'inhe'].includes(who.toLowerCase()) ? '__last__' : who;
      return { sender, msg: koMatch[2].trim() };
    }
    const toMatch = trimmed.match(/^reply\s+to\s+(.+?)\s*[-:–—]+\s*(.+)$/i);
    if (toMatch) {
      return { sender: toMatch[1].trim(), msg: toMatch[2].trim() };
    }
    const directMatch = trimmed.match(
      /^(?:(?:isko|inse|unhe|inhe|is\s+message\s+ko)\s+)?(?:reply\s*(?:karo|kar|do|de\s*do)?|jawab\s*(?:de\s*do|do|de|dena)?)\b\s*[-:–—]?\s*(.+)$/i
    );
    if (directMatch && directMatch[1]?.trim()) {
      return { sender: '__last__', msg: directMatch[1].trim() };
    }
    return null;
  };

  const parseWebWhatsAppCommand = (raw: string): string | null => {
    const cleanedRaw = raw
      .trim()
      .replace(/^(?:hey|hi|ok|okay|oye|sun|suno)?\s*(?:zoya|jiya|joya)[,!?.:\s]*/i, '')
      .trim();
    if (!/(whatsapp|message|msg|sms)/i.test(cleanedRaw)) return null;
    if (/\b(auto\s*reply|autoreply|padh|padho|read|check|aaya)\b/i.test(cleanedRaw)) return null;

    const stripRecipientLead = (s: string) =>
      s
        .replace(/^(?:please|zara|bhai|yaar)\s+/i, '')
        .replace(/[,:\s]+$/g, '')
        .trim();

    const stripMsgLead = (s: string) =>
      s
        .replace(/^[-:–—,\s]+/, '')
        .replace(/^(?:ki|that)\s+/i, '')
        .trim();

    // Pattern 1: "Ammi ko WhatsApp/message pe bol/bhej de - mai 10 min me aa rahi hu"
    const p1 = cleanedRaw.match(
      /^(.+?)\s+ko\s+(?:whatsapp|message|msg|sms)\s*(?:pe|par|per|me|mein)?\s*(?:bol\s*(?:de|do|dena)?|bolo|kah\s*(?:de|do)?|keh\s*(?:de|do)?|bhej\s*(?:de|do|dena)?|bhejo|likh\s*(?:de|do)?|message\s*(?:karo|kar\s*do|bhejo|bhej\s*do)?|msg\s*(?:karo|kar\s*do|bhejo)?|send\s*(?:karo|kar\s*do)?|karo|kar\s*do)?\b(.*)$/i
    );
    if (p1) {
      const recipient = stripRecipientLead(p1[1]);
      const msg = stripMsgLead(p1[2] || '');
      if (recipient && msg) {
        return `whatsapp:${recipient}:${msg}`;
      }
    }

    // Pattern 2: "WhatsApp/Message pe Ammi ko bol/bhej de - mai 10 min me aa rahi hu"
    const p2 = cleanedRaw.match(
      /^(?:whatsapp|message|msg|sms)\s*(?:pe|par|per|me|mein|karo|kar\s*do|bhejo|bhej\s*do|send|message|msg)?\s+(.+?)\s+ko\s*(?:bol\s*(?:de|do|dena)?|bolo|kah\s*(?:de|do)?|keh\s*(?:de|do)?|bhej\s*(?:de|do|dena)?|bhejo|likh\s*(?:de|do)?|message\s*(?:karo|kar\s*do|bhejo)?|msg\s*(?:karo|bhejo)?|send\s*(?:karo|kar\s*do)?|karo|kar\s*do)?\b(.*)$/i
    );
    if (p2) {
      const recipient = stripRecipientLead(p2[1]);
      const msg = stripMsgLead(p2[2] || '');
      if (recipient && msg) {
        return `whatsapp:${recipient}:${msg}`;
      }
    }

    // Pattern 3: fallback when messaging verb exists ("WhatsApp/message send ...")
    if (/\b(bol|bhej|bhejo|send|likh|karo)\b/i.test(cleanedRaw)) {
      const afterWa = cleanedRaw
        .replace(/\b(whatsapp|karo|kar|do|de|send|bhej|bhejo|bol|bolo|likh|message|msg|sms|chat|to|pe|par|per|please|zara)\b/gi, ' ')
        .replace(/[-:–—]+/g, ' ')
        .replace(/\s+/g, ' ')
        .trim();
      if (afterWa) {
        const koParts = afterWa.split(/\s+ko\s+/i);
        if (koParts.length >= 2 && koParts[0].trim() && koParts[1].trim()) {
          return `whatsapp:${koParts[0].trim()}:${koParts.slice(1).join(' ').trim()}`;
        }
        const words = afterWa.split(/\s+/);
        if (words.length >= 2) {
          return `whatsapp:${words[0]}:${words.slice(1).join(' ')}`;
        }
      }
    }
    return null;
  };

  const isCasualGreetingOrChat = (input: string): boolean => {
    const cleaned = input
      .trim()
      .toLowerCase()
      .replace(/\b(hey|hi|hy|hello|hii+|oye|ok|okay|suno|sun|please|zoya|jiya|joya|boss)\b/gi, ' ')
      .replace(/[!?.,:\s]+/g, ' ')
      .trim();
    if (!cleaned) return true;
    return /^(?:kaise\s*ho|kaisi\s*ho|kya\s*haal(?:\s*hai)?|sab\s*theek|good\s*(?:morning|evening|night|afternoon)|namaste|salaam|salam|assalam\s*walaikum|how\s*are\s*you|what\s*is\s*up|what'?s\s*up|kya\s*kar\s*rahi\s*ho|kuch\s*nahi|thank\s*you|thanks|shukriya|bye|good\s*bye)$/i.test(
      cleaned
    );
  };

  // Feature 8A & 8B local command detection — strictly isolated from normal chat
  const detectFeature8ActionCommand = (raw: string): string | null => {
    try {
      const lower = raw.toLowerCase();
      const waAction = parseWebWhatsAppCommand(raw);
      if (waAction) {
        return waAction;
      }
      if (
        !/\b(touch|intruder|guard|dhyan|dhyaan|khayal|khyal)\b/i.test(lower) &&
        (/\b(?:ek\s+|meri\s+|mera\s+)?(?:photo|picture|pic|tasveer|selfie)\s+(?:khich|khicho|khichna|kheench|kheencho|lo|le\s*lo|click|capture|bana|le)\b/i.test(
          lower
        ) ||
          /\b(?:take|click|capture)\s+(?:a\s+|my\s+)?(?:photo|picture|pic|selfie)\b/i.test(lower))
      ) {
        return 'take_photo';
      }
      // Feature 8B: Battery Doctor status check ("Battery kitni hai?", "Kitni der chalegi?")
      if (
        /\b(battery|batry)\b/i.test(lower) &&
        (/\b(kitni|kitna|percent|percentage|status|bachi|chalegi|der|kya|check|batao|bata)\b/i.test(lower) || /%/.test(lower)) &&
        !/\b(batana|bata\s*dena|alert|target|announcer|setting|settings)\b/i.test(lower)
      ) {
        if (/\b(doctor|screen|apps?|kha\s*rahi|kholo|open)\b/i.test(lower)) {
          return 'open_battery_announcer';
        }
        return 'battery_status';
      }
      if (/\b(battery\s*doctor)\b/i.test(lower)) {
        return 'open_battery_announcer';
      }
      // Feature 8B: Phone Cooler ("Phone garam ho raha hai", "Phone thanda karo")
      if (
        /\b(phone\s*(?:bahut\s*)?(?:garam|gram|heat|heating|hot)|garam\s*ho\s*raha|heat\s*ho\s*raha|thanda\s*karo|cool\s*down|phone\s*cooler|cooler\s*(?:kholo|open|chalao))\b/i.test(
          lower
        )
      ) {
        return 'open_phone_cooler';
      }
      // Mood Feature: Udaas / Gussa / Neend / Bore
      const moodAction = detectMoodSupportCommand(raw);
      if (moodAction) {
        return moodAction;
      }
      // Feature 8B: Masti Option C (Joke, Shayari, Name Memory, Weather)
      if (/\b(joke|jokes|chutkula|chutkule|hasao|funny)\b/i.test(lower)) {
        return 'tell_joke';
      }
      if (/\b(shayari|shairi|sher\s*sunao|poem)\b/i.test(lower)) {
        return 'tell_shayari';
      }
      if (
        /\b(mera\s*naam\s*kya\s*hai|what\s*is\s*my\s*name|mera\s*naam\s*batao|mera\s*naam\s*yaad\s*hai|main\s*kaun\s*hu|who\s*am\s*i)\b/i.test(
          lower
        )
      ) {
        return 'ask_user_name';
      }
      const explicitNameMatch =
        raw.match(/(?:^|\b)(?:mera\s+naam|my\s+name\s+is)\s+([a-zA-Z\u0900-\u097F][a-zA-Z\u0900-\u097F\s]{1,28}?)(?:\s+(?:hai|h|hu|hoon))?[.!?,\s]*$/i) ||
        raw.match(/(?:^|\b)mujhe\s+([a-zA-Z\u0900-\u097F][a-zA-Z\u0900-\u097F\s]{1,24}?)\s+(?:naam\s+se\s+)?(?:bulao|bulana|kehna|rakh\s*lo)\b[.!?,\s]*$/i);
      if (explicitNameMatch && !/\b(kya|kaun|batana|batao|badlo|change)\b/i.test(explicitNameMatch[1])) {
        const candidate = explicitNameMatch[1]
          .replace(/\b(zoya|hey|boss|hai|hu|hoon|ji)\b/gi, ' ')
          .replace(/\s+/g, ' ')
          .trim();
        if (candidate) {
          return `save_user_name:${candidate}`;
        }
      }
      if (
        /\b(mausam|weather|temperature|taapman|barish|baarish)\b/i.test(lower) &&
        (/\b(kaisa|kaisi|kya|batao|bata|check|report|forecast|today|aaj|me|mein|in)\b/i.test(lower) || /\?/.test(raw))
      ) {
        const cityMatch =
          raw.match(/\b(?:in|me|mein|at|for)\s+([a-zA-Z\s]{2,26}?)\s*[?.,!]*$/i) ||
          raw.match(/^([a-zA-Z\s]{2,26}?)\s+(?:ka|ki|ke|me|mein)\s+(?:mausam|weather|temperature)\b/i) ||
          raw.match(/(?:mausam|weather)\s+(?:kaisa\s+hai|in|of|at|me|mein)?\s+([a-zA-Z\s]{2,26}?)\s*(?:me|mein|ka|ki)?\s*[?.,!]*$/i);
        const rawCity = (cityMatch?.[1] || '')
          .replace(/\b(zoya|hey|aaj|ka|ki|ke|me|mein|kaisa|hai|kya|batao|bata|today|the|city|please|zara)\b/gi, ' ')
          .replace(/\s+/g, ' ')
          .trim();
        return `weather_query:${rawCity || 'Bhopal'}`;
      }
    } catch {
      return null;
    }
    return null;
  };

  // Feature 9A local command detection — strictly isolated from normal chat
  const detectFeature9ActionCommand = (raw: string): string | null => {
    try {
      const lower = raw.toLowerCase();
      // Stop playback ("Zoya, gaana band karo", "music band karo", "video stop karo")
      if (
        (/\b(gaana|gana|music|song|songs|video|videos|player|playback|track)\b/i.test(lower) &&
          /\b(band|bandh|roko|rok|stop|pause|off|close|hato|hatao)\b/i.test(lower)) &&
        !/\b(alarm|ringtone|touch|guard|bluetooth|wi-?fi|wifi|find\s*my\s*phone)\b/i.test(lower)
      ) {
        return 'stop_music';
      }
      // Next song / video ("Zoya, agla gaana chalao", "next song", "agla video")
      if (
        /\b(?:agla|next|dusra|doosra|naya|change)\s*(?:gaana|gana|song|songs|track|music|video|videos)\b/i.test(lower) ||
        /\b(?:gaana|gana|song|songs|track|video)\s*(?:badlo|change\s*karo|change|next|agla)\b/i.test(lower)
      ) {
        return 'next_song';
      }
      // Video playback ("Zoya, ek funny video dikhao", "[topic] video chalao")
      if (
        /\b(video|videos|clip|clips)\b/i.test(lower) &&
        /\b(dikhao|dikha|chalao|chala|bajao|play|lagao|laga|sunao|kholo|search)\b/i.test(lower) &&
        !/\b(whatsapp|photo|camera|selfie|vidmate)\b/i.test(lower)
      ) {
        const cleanedVideoQuery = raw
          .replace(/^(?:hey|hi|ok|okay|oye|sun|suno)?\s*(?:zoya|jiya|joya)[,!?.:\s]*/i, '')
          .replace(
            /\b(hey|zoya|jiya|joya|boss|youtube|yt|pe|par|on|per|dikhao|dikha|chalao|chala|bajao|baja|play|lagao|laga|sunao|kholo|khol|search|karo|kar|do|ek|koi|accha|achha|badiya|mast|mujhe|please|zara)\b/gi,
            ' '
          )
          .replace(/[?!.,]+/g, ' ')
          .replace(/\s+/g, ' ')
          .trim();
        return `play_video:${cleanedVideoQuery || 'funny video'}`;
      }
      // YouTube music / song request ("Zoya, Arijit Singh ka gaana chalao", "YouTube pe [song] chalao")
      if (
        lower.includes('youtube') &&
        /\b(chalao|chala|bajao|baja|lagao|laga|play|search|dikhao|kholo|khol|pe|par)\b/i.test(lower)
      ) {
        const q = raw
          .replace(/^(?:hey|hi|ok|okay|oye|sun|suno)?\s*(?:zoya|jiya|joya)[,!?.:\s]*/i, '')
          .replace(
            /\b(hey|zoya|jiya|joya|boss|youtube|yt|pe|par|on|per|chalao|chala|bajao|baja|lagao|laga|play|search|dikhao|kholo|khol|karo|kar|do|please|zara)\b/gi,
            ' '
          )
          .replace(/[?!.,]+/g, ' ')
          .replace(/\s+/g, ' ')
          .trim();
        const nonGenericPart = q
          .replace(/\b(gaana|gana|song|songs|music|koi|ek|accha|achha|badiya|mast|naya|new)\b/gi, ' ')
          .replace(/\s+/g, ' ')
          .trim();
        const wantsPlayback = /\b(chalao|chala|bajao|baja|lagao|laga|play|search|dikhao|gaana|gana|song|songs|music)\b/i.test(
          lower
        );
        if (nonGenericPart) return `youtube_search:${q}`;
        if (wantsPlayback) return 'youtube_search:latest hindi songs';
      }
      if (
        /\b(gaana|gana|song|songs|music)\b/i.test(lower) &&
        /\b(chalao|chala|bajao|baja|lagao|laga|play|sunao|suna|dikhao)\b/i.test(lower)
      ) {
        const q = raw
          .replace(/^(?:hey|hi|ok|okay|oye|sun|suno)?\s*(?:zoya|jiya|joya)[,!?.:\s]*/i, '')
          .replace(
            /\b(hey|zoya|jiya|joya|boss|chalao|chala|bajao|baja|lagao|laga|play|sunao|suna|dikhao|karo|kar|do|pe|par|on|mujhe|koi|ek|please|zara)\b/gi,
            ' '
          )
          .replace(/[?!.,]+/g, ' ')
          .replace(/\s+/g, ' ')
          .trim();
        const strippedSongOnly = q.replace(/\b(gaana|gana|song|songs|music)\b/gi, '').trim();
        if (strippedSongOnly) {
          return `youtube_search:${q}`;
        }
        return 'play_music:';
      }
    } catch {
      return null;
    }
    return null;
  };

  // Feature 9B local command detection — strictly isolated from normal chat
  const detectFeature9BCommand = (raw: string): string | null => {
    try {
      const lower = raw.toLowerCase();
      if (
        /\bscreen\s*(?:dekhne\s*(?:ki|ka)\s*)?permission\s*(?:on|enable|chalu|de\s*do|karo|do)\b/i.test(lower)
      ) {
        return 'enable_screen_permission';
      }
      if (/\bscreen\s*scanner\b/i.test(lower) && /\b(open|kholo|khol|show|dikhao)\b/i.test(lower)) {
        return 'open_screen_scanner';
      }
      if (
        /\b(?:screen\s*shot|screenshot)\b/i.test(lower) ||
        /\bscreen\s*(?:ki|ka)\s*photo\s*(?:lo|le\s*lo|khich|khicho)\b/i.test(lower)
      ) {
        return 'take_screenshot';
      }
      if (
        /\b(?:is\s*)?(?:page|screen)\s*(?:par|pe|per|me|mein)\s*kya\s*likha\b/i.test(lower) ||
        /\bkya\s*likha\s*hai\s*(?:is\s*)?(?:page|screen)\b/i.test(lower) ||
        /\b(?:page|screen)\s*(?:padh|padho|read)\s*(?:ke\s*)?(?:sunao|suna\s*do|batao|karo)\b/i.test(lower) ||
        /\bread\s*(?:this\s*)?(?:page|screen)(?:\s*text)?\b/i.test(lower)
      ) {
        return 'read_screen_text';
      }
      if (
        /\bscreen\s*(?:par|pe|per|me|mein)\s*kya\s*(?:dikh|dikha|chal)\s*raha\b/i.test(lower) ||
        /\b(?:mere\s*)?screen\s*(?:par|pe|per)\s*kya\s*hai\b/i.test(lower) ||
        /\bscreen\s*scan\s*(?:karo|kar|lo)?\b/i.test(lower) ||
        /\bscan\s*(?:my\s*|the\s*)?screen\b/i.test(lower) ||
        /\bwhat\s*(?:'s|is)\s*on\s*(?:my\s*|the\s*)?screen\b/i.test(lower) ||
        /\bscreen\s*(?:dekh|dekho)\s*(?:kar|ke)?\s*(?:batao|bata)\b/i.test(lower)
      ) {
        return 'screen_scan';
      }
      if (
        /\bdownload\b/i.test(lower) &&
        /\b(complete|pura|poora|finish|khatam|hone|ho\s*jaye)\b/i.test(lower) &&
        /\b(batana|bata\s*dena|bata\s*do|batao|notify|alert|bolna|bol\s*dena)\b/i.test(lower)
      ) {
        return 'download_watch';
      }
      if (
        (/\bdownload\b/i.test(lower) && /\b(kitna|kitni|percent|%|status|progress|hua|chal\s*raha|kya\s*hua)\b/i.test(lower)) ||
        /\b(?:kitna|kya)\s*download\s*(?:hua|hai)\b/i.test(lower)
      ) {
        return 'download_status';
      }
    } catch {
      return null;
    }
    return null;
  };

  // Feature 9C local command detection — Play Store Se App Download (isolated from normal chat)
  const detectFeature9CCommand = (raw: string): string | null => {
    try {
      const lower = raw.toLowerCase();
      if (
        /\b(vidmate|downloaded\s*(?:gaana|gana|song|songs|music)|kitna|percent|progress|status|complete\s*ho\s*jaye|gaana|song|music|video|wallpaper|photo)\b/i.test(
          lower
        )
      ) {
        return null;
      }
      const hasPlayStore = /\b(play\s*store|playstore)\b/i.test(lower);
      const hasInstallVerb = /\b(download|install|karwa|karva|chahiye|lao|la\s*do)\b/i.test(lower);
      if (!hasInstallVerb) return null;
      if (
        !hasPlayStore &&
        !/\b(download|install)\b/i.test(lower)
      ) {
        return null;
      }
      const cleanedApp = raw
        .replace(/^(?:hey|hi|ok|okay|oye|sun|suno)?\s*(?:zoya|jiya|joya)[,!?.:\s]*/i, '')
        .replace(
          /\b(hey|zoya|jiya|joya|boss|google|play\s*store|playstore|se|pe|par|per|on|from|me|mein|app|apps|download|install|karo|kar|karna|karwa|karva|do|de|dena|dijiye|chahiye|please|zara|bhai|mujhe|mere|phone)\b/gi,
          ' '
        )
        .replace(/[?!.,:]+/g, ' ')
        .replace(/\s+/g, ' ')
        .trim();
      if (cleanedApp) {
        return `play_store_download:${cleanedApp}`;
      }
    } catch {
      return null;
    }
    return null;
  };

  const detectTouchControlCommand = (raw: string): string | null => {
    try {
      const strippedPrefix = raw
        .replace(/^(?:hey|hi|ok|okay|oye|sun|suno)?\s*(?:zoya|jiya|joya)[,!?.:\s]*/i, '')
        .trim();
      const cleanLower = strippedPrefix.toLowerCase();

      if (/\btouch\s*control\b/i.test(cleanLower)) {
        if (/\b(off|band|disable|stop)\b/i.test(cleanLower)) return 'disable_touch_control';
        if (/\b(on|enable|allow|chalu|start)\b/i.test(cleanLower)) return 'enable_touch_control';
        return 'open_touch_control';
      }

      if (/\b(pointer|cursor)\b/i.test(cleanLower)) {
        if (/\b(hatao|hatana|hide|off|band|chhupao|remove)\b/i.test(cleanLower)) return 'touch_pointer_hide';
        if (/\b(dikhao|show|on|chalu|kholo|lao|laao)\b/i.test(cleanLower)) return 'touch_pointer_show';
      }

      if (/\b(scroll|page\s*(?:upar|neeche|niche)|screen\s*(?:upar|neeche|niche))\b/i.test(cleanLower)) {
        if (/\b(upar|up)\b/i.test(cleanLower)) return 'touch_scroll_up';
        if (/\b(neeche|niche|down)\b/i.test(cleanLower)) return 'touch_scroll_down';
      }

      if (
        /\b(?:wapas|vaapas|vapas)\s*(?:ja|jao|chalo)\b/i.test(cleanLower) ||
        /\bback\s*(?:dabaa|daba|dabao|karo|kar|ja|jao|button)?\b/i.test(cleanLower) ||
        /\bpiche\s*(?:ja|jao)\b/i.test(cleanLower)
      ) {
        return 'touch_back';
      }

      if (!/\b(volume|awaaz|awaz|brightness|scroll|notification)\b/i.test(cleanLower)) {
        const hasMoveIntent =
          /\b(thoda|thora|pointer|cursor|aur|zyada|jyada|le\s*jao|le\s*ja|move|hata|khiska|khiskao|kar|karo)\b/i.test(cleanLower) ||
          /^(?:upar|neeche|niche|left|right|baaye|daaye)$/i.test(cleanLower);
        if (hasMoveIntent) {
          const isStrong = /\b(zyada|jyada|bahut)\b/i.test(cleanLower);
          if (/\b(upar|up)\b/i.test(cleanLower)) return isStrong ? 'touch_pointer_move:up_strong' : 'touch_pointer_move:up';
          if (/\b(neeche|niche|down)\b/i.test(cleanLower)) return isStrong ? 'touch_pointer_move:down_strong' : 'touch_pointer_move:down';
          if (/\b(left|baaye|baayein)\b/i.test(cleanLower)) return isStrong ? 'touch_pointer_move:left_strong' : 'touch_pointer_move:left';
          if (/\b(right|daaye|daayein)\b/i.test(cleanLower)) return isStrong ? 'touch_pointer_move:right_strong' : 'touch_pointer_move:right';
        }
      }

      const typeDash = strippedPrefix.match(
        /^(?:yahan|yaha|idhar|isme|is\s*box\s*(?:me|mein)|box\s*(?:me|mein))?\s*(?:likh\s*(?:de|do|dena)?|likho|type\s*(?:kar\s*(?:de|do|dena)?|karo|kar)?)\s*[-:–—]+\s*(.+)$/i
      );
      if (typeDash?.[1]?.trim()) {
        return `touch_type:${typeDash[1].trim().replace(/^["']|["']$/g, '')}`;
      }
      const typeDirect = strippedPrefix.match(
        /^(?:yahan|yaha|idhar|isme|is\s*box\s*(?:me|mein)|box\s*(?:me|mein))\s+(?:likh\s*(?:de|do|dena)?|likho|type\s*(?:kar\s*(?:de|do|dena)?|karo|kar)?)\s+(.+)$/i
      );
      if (typeDirect?.[1]?.trim()) {
        return `touch_type:${typeDirect[1].trim().replace(/^["':\-\s]+|["'\s]+$/g, '')}`;
      }
      const typeMiddle = strippedPrefix.match(
        /^(?:is\s*box\s*(?:me|mein)|box\s*(?:me|mein)|yahan|yaha|idhar)\s+(.+?)\s+(?:type\s*(?:kar|karo|kar\s*de|kar\s*do)?|likh\s*(?:de|do)?)$/i
      );
      if (typeMiddle?.[1]?.trim()) {
        return `touch_type:${typeMiddle[1].trim().replace(/^["':\-\s]+|["'\s]+$/g, '')}`;
      }
      const typeVerb = strippedPrefix.match(/^type\s+(?:kar|karo|kar\s*de|kar\s*do)?\s*(.+)$/i);
      if (typeVerb?.[1]?.trim()) {
        return `touch_type:${typeVerb[1].trim().replace(/^["':\-\s]+|["'\s]+$/g, '')}`;
      }

      if (
        !/\b(history|chat|memory|memories|reminder|alarm|notification|app|photo|gallery|cache)\b/i.test(cleanLower) &&
        /^(?:ye|yeh|is|text|box|sab|likha\s*hua)?\s*(?:delete|saaf|clear|mita|hata)\s*(?:kar\s*(?:de|do|dena)?|karo|de|do)?$/i.test(cleanLower)
      ) {
        return 'touch_clear_text';
      }

      if (
        !/\b(whatsapp|sms|emergency|sos|location|ko)\b/i.test(cleanLower) &&
        /^(?:isey|ise|isko|message|msg|text)?\s*(?:bhej\s*(?:de|do|dena)?|send\s*(?:kar\s*(?:de|do|dena)?|karo)?)$/i.test(cleanLower)
      ) {
        return 'touch_prepare_send';
      }

      if (/\b(tap|click)\b/i.test(cleanLower) || /\bbutton\s*(?:dabao|daba)\b/i.test(cleanLower)) {
        if (/^(?:yahan|yaha|idhar|ispe|iss\s*pe|is\s*par|is\s*jagah|pointer\s*(?:pe|par))?\s*(?:tap|click)\s*(?:kar|karo|kar\s*de|kar\s*do|de|do)?$/i.test(cleanLower)) {
          return 'touch_prepare_tap:';
        }
        if (/^(?:is|iss|yeh|ye)\s*button\s*(?:pe|par)?\s*(?:tap|click|dabao|daba)\s*(?:kar|karo|kar\s*de|kar\s*do)?$/i.test(cleanLower)) {
          return 'touch_prepare_tap:is_button';
        }
        const target = strippedPrefix
          .replace(/\b(us|uss|is|iss|wo|woh|ye|yeh|pe|par|per|ko|me|mein|tap|click|dabao|daba|karo|kar|de|do|please|zara|wala|wali)\b/gi, ' ')
          .replace(/[?!.,:]+/g, ' ')
          .replace(/\s+/g, ' ')
          .trim();
        return `touch_prepare_tap:${target}`;
      }
    } catch {
      return null;
    }
    return null;
  };

  const detectWebActionCommand = (input: string): string | null => {
    const raw = input.trim();
    const lower = raw.toLowerCase();
    // Never let command matchers block normal greetings or casual chat
    if (isCasualGreetingOrChat(raw)) {
      return null;
    }
    const touchControlAction = detectTouchControlCommand(raw);
    if (touchControlAction) {
      return touchControlAction;
    }
    const feature9BAction = detectFeature9BCommand(raw);
    if (feature9BAction) {
      return feature9BAction;
    }
    const feature9CAction = detectFeature9CCommand(raw);
    if (feature9CAction) {
      return feature9CAction;
    }
    const featureLastAction = detectFeatureLastCommand(raw);
    if (featureLastAction) {
      return featureLastAction;
    }
    const appLockAction = detectAppLockCommand(raw);
    if (appLockAction) {
      return appLockAction;
    }
    if (detectPhoneLockIntent(raw)) {
      return 'lock_phone';
    }
    if (
      /\b(mil\s*gaya\s*(?:zoya|phone|bhai|yaar|boss)|bas\s*kar\s*(?:zoya|phone)|band\s*kar\s*(?:zoya|ringtone|alarm)|stop\s*(?:finding|find\s*my\s*phone|ringing))\b/i.test(lower) ||
      lower === 'mil gaya' ||
      lower === 'mil gaya zoya' ||
      lower === 'bas kar zoya'
    ) {
      return 'stop_find_my_phone';
    }
    if (
      /\b((?:mera\s+)?phone\s*(?:kaha|kahan|kidhar)\s*hai|(?:mera\s+)?phone\s*(?:dhoond|dhoondo|dhund|dhundo|khojo)|find\s*(?:my\s*)?phone|where\s*is\s*(?:my\s*)?phone)\b/i.test(
        lower
      )
    ) {
      return 'find_my_phone';
    }
    if (
      (/\b(notifications?|notif)\b/i.test(lower) && /\b(padh|padho|bata|batao|sunao|read|check|show|dekho|kya|aaya|aaye|hai)\b/i.test(lower)) ||
      /\b(message|messages|msg)\s+(padh|padho|padh\s*ke|batao|sunao|check\s*karo|aaya)\b/i.test(lower) ||
      /\b(padh\s*ke\s*batao|notification\s*padh)\b/i.test(lower) ||
      /^(kya\s+aaya\s+hai\??|koi\s+(naya\s+)?(message|notification)\s+aaya\s+hai\??|read\s+notifications?)$/i.test(lower)
    ) {
      return 'read_notifications';
    }
    if (/\b(reply|jawab)\b/i.test(lower) && !lower.includes('auto reply') && !lower.includes('autoreply')) {
      const parsed = parseWebReplyCommand(raw);
      if (parsed) return `reply_notification:${parsed.sender}:${parsed.msg}`;
    }
    if (/\b(good\s*morning|subah\s*bakhair|suprabhat|morning\s*briefing)\b/i.test(lower)) {
      return 'good_morning_briefing';
    }
    if (/\b(reminder|remind|yaad dilana|yaad dila|yaad karana)\b/i.test(lower)) {
      const durMatch = raw.match(/(\d+\s*(?:sec|secs|second|seconds|min|mins|minute|minutes))/i);
      const clockMatch = raw.match(/(\d{1,2}(?::\d{2})?\s*(?:am|pm|subah|shaam|raat|baje)?)/i);
      const timeRaw = durMatch?.[1] || clockMatch?.[1] || '1 min';
      const title =
        raw
          .replace(timeRaw, ' ')
          .replace(/\b(hey|zoya|jiya|joya|boss|mujhe|reminder|remind|me|ko|ka|ke|ki|liye|set|lagao|laga|karo|kar|do|yaad|dilana|dila|karana|baad|in|at|par|pe|please|zara)\b/gi, ' ')
          .replace(/[,!.?]/g, ' ')
          .replace(/\s+/g, ' ')
          .trim() || 'Reminder';
      return `reminder:${timeRaw}:${title}`;
    }
    const feature8Action = detectFeature8ActionCommand(raw);
    if (feature8Action) {
      return feature8Action;
    }
    if (/\b(alarm|timer)\b/i.test(lower)) {
      const timeMatch = raw.match(/(\d{1,2}(?::\d{2})?\s*(?:am|pm|subah|shaam|raat|baje)?|\d+\s*(?:sec|secs|second|seconds|min|mins|minute|minutes|ghante|hour|hours))/i);
      const isTimer = /\btimer\b/i.test(lower);
      return `alarm:${timeMatch?.[1] || '1 min'}:${isTimer ? 'Zoya Timer' : 'Zoya Alarm'}`;
    }
    if (/^(?:hey\s+|zoya\s+)*(?:call\s+)?(utha\s*lo|uthao|uthalo|pick\s*up|answer(?:\s*call)?|receive\s*call)\b/i.test(lower)) {
      return 'call_answer';
    }
    if (/^(?:hey\s+|zoya\s+)*(?:call\s+)?(kaat\s*do|kaato|kat\s*do|kato|reject(?:\s*call)?|end\s*call|cut\s*call|decline)\b/i.test(lower)) {
      return 'call_reject';
    }
    if (
      lower.includes('vidmate') ||
      lower.includes('vid mate') ||
      /\b(downloaded\s*(?:gaana|gana|song|songs|music))\b/i.test(lower)
    ) {
      const explicitLocal = /\b(downloaded|download\s*folder|local|offline|memory\s*card|storage)\b/i.test(lower);
      const q = raw
        .replace(
          /\b(hey|zoya|vidmate|vid\s*mate|online|downloaded|download|folder|local|offline|se|pe|par|me|mein|chalao|chala|bajao|baja|lagao|laga|play|search|karo|kar|do|song|songs|video|gaana|gana|please|zara)\b/gi,
          ' '
        )
        .replace(/[?!.,:]+/g, ' ')
        .replace(/\s+/g, ' ')
        .trim();
      if (explicitLocal) {
        return `vidmate_local:${q}`;
      }
      const wantsPlayOrSearch = /\b(chalao|chala|bajao|baja|lagao|laga|play|search|sunao|suna|dikhao|gaana|gana|song|songs|video|videos|music)\b/i.test(
        lower
      );
      return wantsPlayOrSearch ? `vidmate_online:${q || 'latest hindi songs'}` : 'open_app:vidmate';
    }
    if (lower.includes('google') && /\b(search|pe|par|karo)\b/i.test(lower)) {
      const q = raw
        .replace(/\b(google|pe|par|on|search|karo|kar|do|please|zara|for|about)\b/gi, ' ')
        .replace(/\s+/g, ' ')
        .trim();
      if (q) return `google_search:${q}`;
    }
    const feature9Action = detectFeature9ActionCommand(raw);
    if (feature9Action) {
      return feature9Action;
    }
    if (
      !lower.includes('call assistant') &&
      /\b(call|phone\s*lagao|phone\s*karo|call\s*karo|call\s*milao|dial)\b/i.test(lower)
    ) {
      const digitsOnly = raw.replace(/\D/g, '');
      if (digitsOnly.length < 5 && /\b(ek\s*number|number\s*dial|dial\s*number|koi\s*number|new\s*number)\b/i.test(lower)) {
        return 'call_ask_number';
      }
      const target = raw
        .replace(/\b(hey|zoya|call|phone|dial|lagao|laga|milao|mila|karo|kar|do|ko|pe|par|to|please|zara|bhai|lagana|number)\b/gi, ' ')
        .replace(/\s+/g, ' ')
        .trim();
      const cleanedDigits = target.replace(/[^+\d]/g, '');
      if (cleanedDigits.replace(/\D/g, '').length >= 5) {
        return `call_confirm_number:${cleanedDigits}`;
      }
      if (target) return `call:${target}`;
    }
    if (
      /(kya\s+(?:mere\s+)?(?:phone|mobile)\s+ko\s+koi\s+(?:touch|chhu|chhua|chhed|use)|kisi\s*ne\s*(?:mera\s*)?(?:phone|mobile)\s*(?:touch|chhua|chhu|dekha|utha)|koi\s*(?:mere\s+)?(?:phone|mobile)\s*ko\s*touch\s*kar\s*raha\s*tha|intruder\s*(?:check|log|photo|photos|dikhao)|phone\s*safe\s*hai)/i.test(
        lower
      )
    ) {
      return 'check_intruder';
    }
    if (
      /((?:mere\s+)?phone\s*ka\s*(?:dhyan|dhyaan|khayal|khyal)\s*rakhna|phone\s*ko\s*guard\s*kar|touch\s*guard\s*(?:on|chalu|start|arm)|guard\s*(?:on|chalu|lagao|laga\s*do|start)\b)/i.test(
        lower
      )
    ) {
      return 'touch_guard_on';
    }
    if (/(guard\s*(?:band|off|stop|hatao|hatana|disarm)|touch\s*guard\s*(?:off|band)|dhyan\s*rakhna\s*band)/i.test(lower)) {
      return 'touch_guard_off';
    }
    if (/\b(battery\s*announcer|charge\s*alert)\b/i.test(lower) && /\b(open|kholo|khol|show|dikhao|setting|settings)\b/i.test(lower)) {
      return 'open_battery_announcer';
    }
    if (
      /\b(batana|bata\s*dena|bata\s*do|alert|notify|bolna|bol\s*dena)\b/i.test(lower) &&
      (/(%|\bpercent\b|\bpratishat\b|\bcharge\b|\bcharging\b|\bbattery\b)/i.test(lower))
    ) {
      const pctMatches = Array.from(raw.matchAll(/(\d{1,3})\s*(?:%|\bpercent\b|\bpratishat\b)/gi))
        .map((m) => parseInt(m[1], 10))
        .filter((n) => n >= 1 && n <= 100);
      const fallbackNums =
        pctMatches.length > 0
          ? pctMatches
          : Array.from(raw.matchAll(/\b(\d{1,3})\b/g))
              .map((m) => parseInt(m[1], 10))
              .filter((n) => n >= 1 && n <= 100);
      const uniqueTargets = Array.from(new Set(fallbackNums)).sort((a, b) => a - b);
      if (uniqueTargets.length > 0) {
        return `set_battery_target:${uniqueTargets.join(',')}`;
      }
    }
    if (
      /\b(home\s*screen|homescreen|go\s*(?:to\s*)?home|home\s*(?:pe|par)\s*(?:jao|chalo|aao|kholo|khol|le\s*chalo)|home\s*(?:kholo|khol|open))\b/i.test(lower) ||
      lower === 'home'
    ) {
      return 'global_home';
    }
    if (/\b(floating\s*orb|orb\s*(?:kholo|open|on|dikhao|chalu))\b/i.test(lower)) {
      return 'open_floating_orb';
    }
    if (/\bauto\s*care\b/i.test(lower)) {
      if (/\b(off|band|stop|disable)\b/i.test(lower)) return 'auto_care_off';
      if (/\b(on|chalu|start|enable)\b/i.test(lower)) return 'auto_care_on';
      return 'open_auto_care';
    }
    if (/\b(bluetooth|blue\s*tooth)\b/i.test(lower)) {
      if (/(on\s*hai\s*(?:kya)?|chalu\s*hai\s*(?:kya)?|band\s*hai\s*(?:kya)?|off\s*hai\s*(?:kya)?|kya\s+.*\b(on|off|chalu|band)\b|status|check|enabled\??|is\s+bluetooth\s+on)/i.test(lower)) {
        return 'bluetooth_status';
      }
      if (/\b(off|band|bandh|close|disable)\b/i.test(lower)) return 'bluetooth_off';
      if (/\b(on|chalu|enable|start|open|kholo|khol|laga|lagao|turn\s*on)\b/i.test(lower)) return 'bluetooth_on';
    }
    if (/\b(wi-?fi|wifi)\b/i.test(lower)) {
      if (/(on\s*hai\s*(?:kya)?|chalu\s*hai\s*(?:kya)?|band\s*hai\s*(?:kya)?|off\s*hai\s*(?:kya)?|kya\s+.*\b(on|off|chalu|band)\b|status|check|enabled\??|is\s+wi-?fi\s+on)/i.test(lower)) {
        return 'wifi_status';
      }
      if (/\b(off|band|bandh|close|disable)\b/i.test(lower)) return 'wifi_off';
      if (/\b(on|chalu|enable|start|open|kholo|khol|laga|lagao|turn\s*on)\b/i.test(lower)) return 'wifi_on';
    }
    if (/\b(location|gps)\b/i.test(lower)) {
      if (/(on\s*hai\s*(?:kya)?|chalu\s*hai\s*(?:kya)?|band\s*hai\s*(?:kya)?|off\s*hai\s*(?:kya)?|kya\s+.*\b(on|off|chalu|band)\b|status|check|enabled\??|is\s+(?:location|gps)\s+on)/i.test(lower)) {
        return 'location_status';
      }
      if (/\b(off|band|bandh|close|disable)\b/i.test(lower)) return 'location_off';
      if (/\b(on|chalu|enable|start|open|kholo|khol|setting|settings|turn\s*on)\b/i.test(lower)) return 'location_on';
    }
    if (
      /\b(?:notification\s*(?:bar|panel|shade|drawer|control|controls)|quick\s*(?:settings|controls|panel))\b/i.test(lower) &&
      /\b(open|kholo|khol|dikhao|pull|down|laao|lao|show|niche|neeche|karo|check)\b/i.test(lower)
    ) {
      return 'open_notifications_panel';
    }
    if (/\b(brightness|roshni)\b/i.test(lower)) {
      if (/\b(kam|low|down|ghatao|dim|minimum|min|reduce|decrease)\b/i.test(lower)) return 'brightness_low';
      if (/\b(full|max|high|zyada|jyada|badhao|up|bright|increase)\b/i.test(lower)) return 'brightness_full';
    }
    if (/(?:torch|flashlight|flash|टॉर्च|फ्लैशलाइट)/i.test(lower)) {
      if (/\b(off|band|bandh|close|disable|bujhao)\b|बंद|ऑफ/i.test(lower)) return 'torch_off';
      if (/\b(on|chalu|jalao|jalo|jala|open|kholo|start|enable)\b|ऑन|चालू|जलाओ/i.test(lower)) return 'torch_on';
    }
    const apps = [
      'youtube music', 'yt music', 'play store', 'playstore', 'google maps',
      'youtube', 'instagram', 'insta', 'whatsapp', 'chrome', 'maps',
      'camera', 'gallery', 'photos', 'settings', 'setting', 'gmail', 'facebook', 'spotify', 'telegram',
    ];
    const hasOpen = /\b(open|kholo|khol|chalao|launch|start|dikhao)\b/i.test(lower) || /\b(pe|par)\s+(jao|chalo)\b/i.test(lower);
    const matched = apps.find((a) => new RegExp(`\\b${a}\\b`, 'i').test(lower));
    if (matched && (hasOpen || lower === matched)) {
      return `open_app:${matched}`;
    }
    if (hasOpen) {
      const genericApp = raw
        .replace(/\b(open|kholo|khol|do|karo|chalao|launch|start|dikhao|jao|chalo|pe|par|app|please|zara)\b/gi, ' ')
        .replace(/\s+/g, ' ')
        .trim();
      if (genericApp) return `open_app:${genericApp}`;
    }
    return null;
  };

  const deliverZoyaReply = (
    replyText: string,
    options?: {
      actionBadge?: string | null;
      bannerCommand?: string;
      skipSpeech?: boolean;
      errorMessage?: string | null;
    }
  ) => {
    const cleanReply =
      decorateLiaWarmReply(replyText.trim(), options?.actionBadge) ||
      'Haan Mere Babu, main sun rahi hu!';
    const aiMsg: ChatMessage = {
      id: `a_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
      isUser: false,
      text: cleanReply,
      timestamp: Date.now(),
      moodName: mood.name,
      actionBadge: options?.actionBadge ?? null,
    };
    setSettings((prev) => ({ ...prev, chatMessages: [...prev.chatMessages, aiMsg].slice(-60) }));
    setLastReply(cleanReply);
    if (options?.bannerCommand !== undefined) {
      setVoiceBanner({ userCommand: options.bannerCommand, zoyaReply: cleanReply });
    }
    if (options?.errorMessage !== undefined) {
      setApiError(options.errorMessage);
    }
    isThinkingRef.current = false;
    setIsThinking(false);
    if (alwaysListeningRef.current && !wakeWordEnabledRef.current) {
      activateConversationWindow(120);
    }
    // Reply format: write text to state/UI first, then speak the exact same text immediately
    if (!options?.skipSpeech) {
      speakRef.current(cleanReply);
    } else if (alwaysListeningRef.current) {
      setLastTranscript(VOICE_LISTENING_PROMPT);
      scheduleContinuousMic(400);
    }
  };

  const sendMessage = async (text: string) => {
    const clean = text.trim();
    if (!clean) return;

    try {
      window.localStorage.setItem(LAST_INTERACTION_KEY, String(Date.now()));
    } catch {
      // ignore storage errors
    }
    unlockSpeechSynthesis();
    const userMsg: ChatMessage = {
      id: `u_${Date.now()}`,
      isUser: true,
      text: clean,
      timestamp: Date.now(),
      moodName: mood.name,
    };

    const historySnapshot = [...settingsRef.current.chatMessages, userMsg].slice(-60);
    setSettings((prev) => ({ ...prev, chatMessages: [...prev.chatMessages, userMsg].slice(-60) }));
    isThinkingRef.current = true;
    setIsThinking(true);
    setApiError(null);
    setLastTranscript(clean);

    const isAffirmative = /^(?:haan|ha|han|ji|yes|ok|okay|kar\s*do|baja\s*do|laga\s*do|chalao|online\s*baja\s*do|call\s*kar\s*do|please)\b/i.test(clean);
    const isNegative = /^(?:nahi|na|no|cancel|mat\s*karo|rehne\s*do|stop)\b/i.test(clean);

    if (awaitingDialNumberRef.current) {
      const cleanedDigits = clean.replace(/[^+\d]/g, '');
      if (cleanedDigits.replace(/\D/g, '').length >= 5) {
        awaitingDialNumberRef.current = false;
        pendingCallConfirmNumberRef.current = cleanedDigits;
        const confirmText = `${cleanedDigits} pe call kar du Boss?`;
        deliverZoyaReply(confirmText, {
          actionBadge: `call_confirm_number:${cleanedDigits}`,
          bannerCommand: clean,
        });
        return;
      }
      if (isNegative) {
        awaitingDialNumberRef.current = false;
        deliverZoyaReply('Theek hai Boss, dial cancel kar diya.', { bannerCommand: clean });
        return;
      }
    }

    let pendingCallFollowUp: string | null = null;
    if (pendingCallConfirmNumberRef.current) {
      const num = pendingCallConfirmNumberRef.current;
      if (isAffirmative) {
        pendingCallConfirmNumberRef.current = null;
        pendingCallFollowUp = `call_direct:${num}`;
      } else if (isNegative) {
        pendingCallConfirmNumberRef.current = null;
        deliverZoyaReply('Theek hai Boss, call nahi kar rahi.', { bannerCommand: clean });
        return;
      }
    }

    let pendingVidmateFollowUp: string | null = null;
    if (pendingVidmateOnlineQueryRef.current) {
      const q = pendingVidmateOnlineQueryRef.current;
      if (isAffirmative) {
        pendingVidmateOnlineQueryRef.current = null;
        pendingVidmateFollowUp = `vidmate_online:${q}`;
      } else if (isNegative) {
        pendingVidmateOnlineQueryRef.current = null;
        deliverZoyaReply('Theek hai Boss, online nahi chala rahi.', { bannerCommand: clean });
        return;
      }
    }

    let pendingOpenAppFollowUp: string | null = null;
    if (pendingOpenDownloadedAppRef.current) {
      const targetApp = pendingOpenDownloadedAppRef.current;
      if (
        isAffirmative ||
        /^(?:khol\s*do|kholo|khol|open|open\s*kar\s*do|chalu\s*kar\s*do)\b/i.test(clean)
      ) {
        pendingOpenDownloadedAppRef.current = null;
        setPlayStoreDownload(null);
        pendingOpenAppFollowUp = `open_app:${targetApp}`;
      } else if (isNegative) {
        pendingOpenDownloadedAppRef.current = null;
        deliverZoyaReply('Theek hai Boss, jab kholna ho bata dena.', { bannerCommand: clean });
        return;
      }
    }

    let pendingTouchFollowUp: string | null = null;
    if (touchPendingTapRef.current) {
      if (isAffirmative || /^(?:tap\s*kar|click\s*kar|bhej\s*do)\b/i.test(clean)) {
        pendingTouchFollowUp = 'touch_confirm_tap';
      } else if (isNegative || /^(?:mat\s*kar|ruk)\b/i.test(clean)) {
        pendingTouchFollowUp = 'touch_cancel_tap';
      }
    }

    const lastAiBadge = [...settingsRef.current.chatMessages].reverse().find((m) => !m.isUser)?.actionBadge;
    const followUpAction =
      pendingCallFollowUp ||
      pendingVidmateFollowUp ||
      pendingOpenAppFollowUp ||
      pendingTouchFollowUp ||
      (lastAiBadge &&
      ['bluetooth_status', 'wifi_status', 'location_status'].includes(lastAiBadge) &&
      /^(?:haan|ha|yes|ok|okay|kar\s*do|on\s*kar\s*do|chalu\s*kar\s*do|khol\s*do|please)\b/i.test(clean)
        ? lastAiBadge === 'bluetooth_status'
          ? 'bluetooth_on'
          : lastAiBadge === 'wifi_status'
            ? 'wifi_on'
            : 'location_on'
        : null);

    let rawDetected: string | null = null;
    try {
      rawDetected = detectWebActionCommand(clean) || followUpAction;
    } catch {
      rawDetected = followUpAction;
    }
    const immediateAction =
      findMyPhoneActiveRef.current && /\b(stop|bas\s*kar|band\s*kar|mil\s*gaya)\b/i.test(clean)
        ? 'stop_find_my_phone'
        : rawDetected;

    if (immediateAction) {
      if (isOfflineModeRef.current && isNetRequiredAction(immediateAction)) {
        pendingNetCommandRef.current = clean;
        showStatusToast(OFFLINE_PREVIEW_NOTICE);
        deliverZoyaReply(OFFLINE_NET_REQUIRED_SPEECH, {
          actionBadge: 'offline_net_required',
          bannerCommand: clean,
        });
        return;
      }
      if (immediateAction.startsWith('weather_query:')) {
        const city = immediateAction.slice('weather_query:'.length).trim() || 'Bhopal';
        try {
          const weatherReply = await fetchLiveWeatherHindi(city);
          deliverZoyaReply(weatherReply, {
            actionBadge: immediateAction,
            bannerCommand: clean,
          });
          return;
        } catch {
          // fall through cleanly to chat reply if weather fails
        }
      }
      try {
        const rawActionReply = executeDeviceAction(immediateAction, clean);
        const actionReply = isOfflineModeRef.current
          ? formatOfflineActionReply(immediateAction, rawActionReply)
          : rawActionReply;
        if (isOfflineModeRef.current) {
          showStatusToast(OFFLINE_PREVIEW_NOTICE);
        }
        const bannerCmd =
          immediateAction === 'bluetooth_on'
            ? 'Bluetooth ON ✅'
            : immediateAction === 'bluetooth_off'
              ? 'Bluetooth OFF'
              : immediateAction === 'wifi_on'
                ? 'WiFi ON ✅'
                : immediateAction === 'wifi_off'
                  ? 'WiFi OFF'
                  : clean;
        deliverZoyaReply(actionReply, {
          actionBadge: immediateAction,
          bannerCommand: bannerCmd,
          skipSpeech: immediateAction === 'find_my_phone',
        });
        if (
          immediateAction.startsWith('youtube_search:') ||
          immediateAction.startsWith('play_video:') ||
          immediateAction.startsWith('play_music:') ||
          immediateAction.startsWith('vidmate')
        ) {
          conversationDeadlineRef.current = 0;
          setConversationSecondsLeft(0);
        }
        return;
      } catch {
        // Never let optional local action errors block Chat Reply
      }
    }

    const curSettings = settingsRef.current;
    const autoHumanFact = extractHumanMemoryFact(clean);
    let updatedMemories = curSettings.memories;
    if (
      autoHumanFact &&
      !curSettings.memories.some((m) => m.fact.toLowerCase() === autoHumanFact.toLowerCase())
    ) {
      const newFactItem = {
        id: `m_auto_${Date.now()}`,
        fact: autoHumanFact,
        createdAt: Date.now(),
      };
      updatedMemories = [newFactItem, ...curSettings.memories];
      setSettings((prev) =>
        prev.memories.some((m) => m.fact.toLowerCase() === autoHumanFact.toLowerCase())
          ? prev
          : { ...prev, memories: [newFactItem, ...prev.memories] }
      );
    }

    const chosenModel = normalizeSelectedModel(curSettings.selectedModel);

    if (isOfflineModeRef.current || chosenModel === 'free-local-brain') {
      const localReply = generateOfflineFreeZoyaReply({
        userText: clean,
        userName: curSettings.userName,
        assistantName: curSettings.assistantName || 'Zoya',
        moodName: mood.name,
        moodGreeting: mood.sampleGreeting,
        language: curSettings.selectedLanguage,
        memories: updatedMemories,
        batteryLevel,
        isOnline: !isOfflineModeRef.current,
      });
      deliverZoyaReply(localReply, {
        actionBadge: isOfflineModeRef.current ? 'free_offline_chat' : 'free_local_brain',
        bannerCommand: clean,
      });
      return;
    }

    try {
      const headers: Record<string, string> = { 'Content-Type': 'application/json' };
      const res = await fetch('/api/zoya/chat', {
        method: 'POST',
        headers,
        body: JSON.stringify({
          userText: clean,
          userName: curSettings.userName,
          assistantName: curSettings.assistantName || 'Zoya',
          moodName: mood.name,
          moodEmoji: mood.emoji,
          moodBehavior: mood.systemBehavior,
          language: curSettings.selectedLanguage,
          memories: updatedMemories,
          history: historySnapshot.slice(-10),
          model: chosenModel,
          fastMode: curSettings.fastMode,
        }),
      });
      const data = (await res.json().catch(() => ({}))) as {
        reply?: string;
        action?: string | null;
        memoryToSave?: string | null;
        error?: string;
      };
      if (!res.ok || data.error) {
        throw new Error(data.error || `Server error (HTTP ${res.status})`);
      }

      let replyText: string = String(data.reply || '').trim() || 'Haan Boss, sun rahi hoon!';
      let actionTag: string | null = data.action || null;
      if (!actionTag) {
        try {
          actionTag = detectWebActionCommand(clean);
        } catch {
          actionTag = null;
        }
      }
      const isRefusal = /(nahi\s*khol\s*sakt|directly\s*open\s*nahi|direct\s*open\s*nahi|cannot\s*open\s*(?:the\s*)?(?:home|directly)|permission\s*nahi\s*hai|access\s*nahi\s*hai)/i.test(
        replyText
      );
      if (!actionTag && isRefusal) {
        if (/\bhome\b/i.test(clean)) {
          actionTag = 'global_home';
        } else if (/\borb\b/i.test(clean)) {
          actionTag = 'open_floating_orb';
        } else {
          const target = clean
            .replace(/\b(open|kholo|khol|do|karo|chalao|launch|start|dikhao|jao|chalo|pe|par|app|please|zara|hey|zoya)\b/gi, ' ')
            .replace(/\s+/g, ' ')
            .trim();
          actionTag = target ? `open_app:${target}` : 'global_home';
        }
      }
      if (actionTag) {
        try {
          const actionMsg = executeDeviceAction(actionTag, clean);
          replyText = actionMsg || replyText;
        } catch {
          // keep chat reply text intact even if action helper fails
        }
      }
      if (data.memoryToSave) {
        const cleanMem = data.memoryToSave.trim();
        if (cleanMem) {
          setSettings((prev) =>
            prev.memories.some((m) => m.fact.toLowerCase() === cleanMem.toLowerCase())
              ? prev
              : {
                  ...prev,
                  memories: [{ id: `m_${Date.now()}`, fact: cleanMem, createdAt: Date.now() }, ...prev.memories],
                }
          );
        }
      }

      deliverZoyaReply(replyText, {
        actionBadge: actionTag,
        bannerCommand: actionTag ? clean : undefined,
        skipSpeech: actionTag === 'find_my_phone',
      });
    } catch {
      const fallbackReply = generateOfflineFreeZoyaReply({
        userText: clean,
        userName: curSettings.userName,
        assistantName: curSettings.assistantName || 'Zoya',
        moodName: mood.name,
        moodGreeting: mood.sampleGreeting,
        language: curSettings.selectedLanguage,
        memories: updatedMemories,
        batteryLevel,
        isOnline: !isOfflineModeRef.current,
      });
      deliverZoyaReply(fallbackReply, {
        actionBadge: 'free_local_brain',
        bannerCommand: clean,
      });
      if (alwaysListeningRef.current) {
        scheduleContinuousMic(1200);
      }
    }
  };

  const extractWakeWord = (spoken: string, assistantName: string): { matched: boolean; remainder: string } => {
    const cleanName = assistantName.trim().toLowerCase() || 'zoya';
    const escaped = cleanName.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const wakeRegex = new RegExp(
      `^(?:hey|he|hi|hello|ok|okay|oye|suno)?\\s*(?:${escaped}|siri|seeri|shiri|seri|zoya|joya|सिरी|सीरी|जोया|ज़ोया)[,!?.:\\s]*`,
      'i'
    );
    const trimmedSpoken = spoken.trim();
    const lowerSpoken = trimmedSpoken.toLowerCase();
    const strictPhrases = [
      'hey siri', 'he siri', 'a siri', 'hi siri', 'ok siri', 'okay siri', 'hello siri',
      'hey seeri', 'hey shiri', 'hey seri', 'हे सिरी', 'हे सीरी', 'हाय सिरी', 'ओके सिरी',
      `hey ${cleanName}`, `hi ${cleanName}`, `ok ${cleanName}`, `okay ${cleanName}`, `suno ${cleanName}`,
      'hey zoya', 'hi zoya', 'ok zoya', 'okay zoya', 'suno zoya', 'हे जोया', 'सुनो जोया',
    ];
    let matchedPrefix = false;
    for (const phrase of strictPhrases) {
      const idx = lowerSpoken.indexOf(phrase);
      if (idx >= 0) {
        const prefixWords = lowerSpoken.slice(0, idx).trim().split(/\s+/).filter(Boolean).length;
        if (prefixWords <= 2) {
          matchedPrefix = true;
          break;
        }
      }
    }
    if (!matchedPrefix && !wakeRegex.test(trimmedSpoken)) {
      return { matched: false, remainder: trimmedSpoken };
    }
    const remainder = trimmedSpoken.replace(wakeRegex, '').trim();
    return { matched: true, remainder };
  };

  const sendMessageRef = useRef(sendMessage);
  sendMessageRef.current = sendMessage;

  const speakRef = useRef(speak);
  speakRef.current = speak;

  const triggerVoiceUnderstoodAck = () => {
    if (voiceUnderstoodTimerRef.current !== null) {
      window.clearTimeout(voiceUnderstoodTimerRef.current);
    }
    setVoiceUnderstoodFlash(true);
    showStatusToast(VOICE_UNDERSTOOD_STATUS);
    voiceUnderstoodTimerRef.current = window.setTimeout(() => {
      voiceUnderstoodTimerRef.current = null;
      setVoiceUnderstoodFlash(false);
    }, 2200);
  };

  const startContinuousRecognition = () => {
    if (isSpeakingRef.current || isThinkingRef.current) return;
    setApiError(null);
    setIsListening(true);

    startVoiceRecognition(
      languageRef.current,
      (partial) => {
        // Keep buffering silently while user is still speaking (do not interrupt or act early)
        setLastTranscript(partial);
      },
      (spoken) => {
        setIsListening(false);
        setLastTranscript(spoken);

        if (isPhoneLockedRef.current) {
          const { pin, secretWord, userName } = voiceLockRef.current;
          if (
            spoken.toLowerCase().includes(secretWord.toLowerCase()) ||
            spoken.includes(pin)
          ) {
            setIsPhoneLocked(false);
            speakRef.current(`Welcome back ${userName}!`);
          } else {
            speakRef.current('Secret word match nahi hua.');
          }
          return;
        }

        if (alwaysListeningRef.current) {
          const { matched, remainder } = extractWakeWord(spoken, assistantNameRef.current);
          const inConversation = conversationDeadlineRef.current > Date.now();

          if (matched) {
            activateConversationWindow(15);
            triggerVoiceUnderstoodAck();
            playWakeBeep();
            if (!remainder) {
              // Beep once and listen silently for the command
              setLastTranscript('Bolo, sun rahi hu...');
              setVoiceBanner({ userCommand: spoken, zoyaReply: 'Beep • Sun rahi hu...' });
              scheduleContinuousMic(220);
            } else {
              sendMessageRef.current(remainder);
            }
            return;
          }

          if (inConversation || !wakeWordEnabledRef.current) {
            activateConversationWindow(15);
            triggerVoiceUnderstoodAck();
            sendMessageRef.current(spoken);
            return;
          }

          // Background wake-word waiting: stay silent and restart listening cleanly
          scheduleContinuousMic(450);
          return;
        }

        triggerVoiceUnderstoodAck();
        sendMessageRef.current(spoken);
      },
      (err, code) => {
        setIsListening(false);
        if (code === 'not-allowed' || code === 'service-not-allowed') {
          micBlockedRef.current = true;
          const askMsg = 'Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi';
          setApiError(askMsg);
          speakRef.current(askMsg);
          return;
        }
        if (code === 'unsupported') {
          micBlockedRef.current = true;
          setApiError(err);
          return;
        }
        if (alwaysListeningRef.current) {
          // On error / no speech, auto restart in 500ms without stopping
          scheduleContinuousMic(500);
        } else if (err) {
          setApiError(err);
        }
      },
      { continuousLoop: alwaysListeningRef.current, silenceTimeoutMs: VOICE_SILENCE_COMMIT_MS }
    );
  };

  const startContinuousRecognitionRef = useRef(startContinuousRecognition);
  startContinuousRecognitionRef.current = startContinuousRecognition;

  // Start Always Listening continuously on mount and whenever alwaysListeningEnabled is turned ON
  useEffect(() => {
    if (settings.alwaysListeningEnabled) {
      micBlockedRef.current = false;
      scheduleContinuousMic(250);
    } else {
      clearMicRestartTimer();
      stopVoiceRecognition();
      setIsListening(false);
      conversationDeadlineRef.current = 0;
      setConversationSecondsLeft(0);
    }
    return () => {
      clearMicRestartTimer();
    };
  }, [settings.alwaysListeningEnabled]);

  const toggleAlwaysListening = () => {
    const next = !settings.alwaysListeningEnabled;
    micBlockedRef.current = false;
    alwaysListeningRef.current = next;
    if (next) {
      wakeWordEnabledRef.current = true;
    }
    updateSettings({
      alwaysListeningEnabled: next,
      wakeWordEnabled: next ? true : settings.wakeWordEnabled,
    });
    if (next) {
      activateConversationWindow(120);
      speak('Always listening ab ON hai Mere Babu... haha, ab tap ki zaroorat nahi, Aur bolo Babu, main sun rahi hu!');
    } else {
      clearMicRestartTimer();
      stopVoiceRecognition();
      setIsListening(false);
      conversationDeadlineRef.current = 0;
      setConversationSecondsLeft(0);
    }
  };

  const toggleVoiceCapture = () => {
    micBlockedRef.current = false;
    if (settings.alwaysListeningEnabled) {
      // Never turn off listening on mic tap when Always Listening is ON; activate 30s conversation window & ensure mic is running
      stopZoyaSpeech();
      isSpeakingRef.current = false;
      setIsSpeaking(false);
      activateConversationWindow(30);
      if (!isListening) {
        startContinuousRecognition();
      }
      return;
    }

    if (isListening) {
      stopVoiceRecognition();
      setIsListening(false);
      return;
    }
    stopZoyaSpeech();
    startContinuousRecognition();
  };

  const analyzeImage = async (dataUrl: string, prompt: string): Promise<string> => {
    isThinkingRef.current = true;
    setIsThinking(true);
    setApiError(null);
    try {
      const curSettings = settingsRef.current;
      const headers: Record<string, string> = { 'Content-Type': 'application/json' };
      const res = await fetch('/api/zoya/vision', {
        method: 'POST',
        headers,
        body: JSON.stringify({
          imageBase64: dataUrl,
          prompt,
          userName: curSettings.userName,
          assistantName: curSettings.assistantName || 'Zoya',
          moodName: mood.name,
          moodBehavior: mood.systemBehavior,
          language: curSettings.selectedLanguage,
          model: normalizeSelectedModel(curSettings.selectedModel),
        }),
      });
      const data = await res.json();
      if (!res.ok || data.error) throw new Error(data.error || 'Vision request failed.');
      setLastReply(data.reply);
      isThinkingRef.current = false;
      setIsThinking(false);
      speak(data.reply);
      return data.reply;
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Vision failed.';
      setApiError(msg);
      isThinkingRef.current = false;
      setIsThinking(false);
      if (alwaysListeningRef.current) scheduleContinuousMic(500);
      return msg;
    }
  };

  // Unlock Web Audio context on first user gesture so scheduled reminders always chime
  useEffect(() => {
    const handleUnlock = () => unlockReminderAudio();
    window.addEventListener('pointerdown', handleUnlock, { passive: true });
    window.addEventListener('keydown', handleUnlock, { passive: true });
    return () => {
      window.removeEventListener('pointerdown', handleUnlock);
      window.removeEventListener('keydown', handleUnlock);
    };
  }, []);

  const triggerReminderAlert = (rem: ReminderItem) => {
    if (reminderVoiceTimerRef.current !== null) {
      window.clearTimeout(reminderVoiceTimerRef.current);
      reminderVoiceTimerRef.current = null;
    }
    const info = formatNaturalReminder(rem.title);
    const cleanRem = { ...rem, title: info.savedTitle };
    setActiveReminder(cleanRem);

    // Play distinct, gentle harmonic chime notification immediately, then sustain soft chimes
    unlockReminderAudio();
    playGentleReminderChime(1);
    startReminderRingtone(false);

    const spoken = pickNaturalAlertSpeech(rem.title);
    showBrowserReminderNotification(`${info.alarmTitle} · ${rem.timeText}`, info.alarmSubtitle);
    setVoiceBanner({ userCommand: `Reminder (${rem.timeText})`, zoyaReply: spoken });
    setLastReply(spoken);

    // Let the initial gentle chime finish before Zoya announces the reminder
    reminderVoiceTimerRef.current = window.setTimeout(() => {
      reminderVoiceTimerRef.current = null;
      speakRef.current(spoken);
    }, 1050);
  };

  const triggerReminderAlertRef = useRef(triggerReminderAlert);
  triggerReminderAlertRef.current = triggerReminderAlert;

  // Real-time Reminder Scheduler & Ringer (checks every 1 second)
  useEffect(() => {
    const checkReminders = () => {
      const now = Date.now();
      const dueList: ReminderItem[] = [];
      for (const r of settings.reminders) {
        if (!r.enabled) continue;
        const target = r.triggerAt ?? parseReminderSchedule(r.timeText, now).triggerAt;
        const minuteBucket = Math.floor(target / 60_000);
        const fireKey = `${r.id}_${minuteBucket}`;
        if (now >= target && now - target < 65_000 && !firedReminderKeysRef.current.has(fireKey)) {
          firedReminderKeysRef.current.add(fireKey);
          dueList.push(r);
        }
      }
      if (dueList.length > 0) {
        triggerReminderAlertRef.current(dueList[0]);
        setSettings((prev) => ({
          ...prev,
          reminders: prev.reminders.map((r) => {
            if (!dueList.some((d) => d.id === r.id)) return r;
            const nextTrigger = (r.triggerAt ?? now) + 24 * 60 * 60_000;
            return { ...r, triggerAt: nextTrigger };
          }),
        }));
      }
    };

    const id = window.setInterval(checkReminders, 1000);
    return () => window.clearInterval(id);
  }, [settings.reminders]);

  const playMorningBriefing = async () => {
    isThinkingRef.current = true;
    setIsThinking(true);
    setApiError(null);
    const activeReminders = settings.reminders.filter((r) => r.enabled);
    const remindersText =
      activeReminders.map((r) => `${r.title} at ${r.timeText}`).join(', ') || 'No pending reminders';

    const firstName = settings.userName.split(/\s+/)[0] || settings.userName;
    const charName = settings.assistantName || 'Zoya';
    const localFallback =
      settings.selectedLanguage === 'English'
        ? `Good morning ${firstName}! Today's weather is 24 degrees Celsius and clear. ${
            activeReminders.length
              ? `Your reminders for today: ${remindersText}.`
              : 'You have no pending reminders.'
          } I am ${charName}, wishing you a wonderful day!`
        : `Good morning ${firstName}! Aaj mausam 24 degree aur saaf hai. ${
            activeReminders.length
              ? `Aaj ke reminders: ${remindersText}.`
              : 'Abhi koi pending reminder nahi hai.'
          } Main ${charName} hoon, aapka din shandaar rahe!`;

    try {
      const curSettings = settingsRef.current;
      const headers: Record<string, string> = { 'Content-Type': 'application/json' };
      const res = await fetch('/api/zoya/briefing', {
        method: 'POST',
        headers,
        body: JSON.stringify({
          userName: curSettings.userName,
          assistantName: charName,
          moodName: mood.name,
          moodBehavior: mood.systemBehavior,
          language: curSettings.selectedLanguage,
          remindersText,
          model: normalizeSelectedModel(curSettings.selectedModel),
        }),
      });
      const data = await res.json();
      const replyText = res.ok && !data.error && String(data.reply || '').trim() ? String(data.reply).trim() : localFallback;
      setBriefingText(replyText);
      setLastReply(replyText);
      isThinkingRef.current = false;
      setIsThinking(false);
      speak(replyText);
    } catch {
      setBriefingText(localFallback);
      setLastReply(localFallback);
      isThinkingRef.current = false;
      setIsThinking(false);
      speak(localFallback);
    }
  };

  const brightnessFilter = 0.55 + settings.hardwareState.brightness * 0.45;

  return (
    <div
      data-zoya-mode={isDarkTheme ? 'dark' : 'light'}
      className={`relative flex h-screen w-full overflow-hidden ${isDarkTheme ? 'text-white' : 'text-slate-900'}`}
      style={{
        background: isDarkTheme
          ? `radial-gradient(circle at 22% 16%, ${theme.glow}38 0%, transparent 52%), radial-gradient(circle at 82% 68%, ${theme.accentSecondary}24 0%, transparent 48%), linear-gradient(180deg, ${theme.bgTop}, ${theme.bgMid}, ${theme.bgBottom})`
          : `radial-gradient(circle at 22% 16%, ${theme.glow}22 0%, transparent 52%), radial-gradient(circle at 82% 68%, ${theme.accentSecondary}1A 0%, transparent 48%), linear-gradient(180deg, #F8FAFC, #EEF2FF, #E2E8F0)`,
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
          onToggleAlwaysListening={toggleAlwaysListening}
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
              onToggleAlwaysListening={toggleAlwaysListening}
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
            voiceUnderstoodFlash={voiceUnderstoodFlash}
            conversationSecondsLeft={conversationSecondsLeft}
            lastTranscript={lastTranscript}
            lastReply={lastReply}
            apiError={apiError}
            touchGuardArmed={touchGuardArmed}
            autoCareContinuousMinutes={Math.floor(autoCareSeconds / 60)}
            isOfflineMode={isOfflineMode}
            lockedApps={settings.lockedApps ?? []}
            onOpenDrawer={() => setDrawerOpen(true)}
            onNavigate={navigateTo}
            onToggleAlwaysListening={toggleAlwaysListening}
            onToggleAutoCare={(enabled) => updateSettings({ autoCareEnabled: enabled })}
            onToggleOfflineMode={(enabled) => updateSettings({ offlineModeDemo: enabled })}
            onUnlockApp={(appName) => {
              const reply = executeDeviceAction(`app_unlock:${appName}`, `${appName} unlock kar do`);
              setLastReply(reply);
              setVoiceBanner({ userCommand: `${appName} Unlock`, zoyaReply: reply });
              speak(reply);
            }}
            onSendMessage={sendMessage}
            onToggleVoice={toggleVoiceCapture}
            onFindMyPhone={startFindMyPhone}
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
            voiceUnderstoodFlash={voiceUnderstoodFlash}
            conversationSecondsLeft={conversationSecondsLeft}
            lastTranscript={lastTranscript}
            lastReply={lastReply}
            apiError={apiError}
            onBack={navigateBack}
            onSelectLanguage={(selectedLanguage) => updateSettings({ selectedLanguage })}
            onToggleAlwaysListening={toggleAlwaysListening}
            onToggleVoice={toggleVoiceCapture}
          />
        )}
        {screen === 'CHAT_HISTORY' && (
          <ChatHistoryScreen
            messages={settings.chatMessages}
            userName={settings.userName}
            assistantName={settings.assistantName || 'Zoya'}
            theme={theme}
            isThinking={isThinking}
            isSpeaking={isSpeaking}
            apiError={apiError}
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
            onShowToast={showStatusToast}
            onShowVoiceBanner={(cmd, reply) => {
              setVoiceBanner({ userCommand: cmd, zoyaReply: reply });
              speak(reply);
            }}
            onLockPhone={() => {
              setIsPhoneLocked(true);
              showStatusToast(PHONE_LOCK_PREVIEW_NOTICE);
              speak(PHONE_LOCK_CONFIRM_SPEECH);
            }}
            onFindMyPhone={startFindMyPhone}
          />
        )}
        {screen === 'SETTINGS' && (
          <SettingsScreen
            state={settings}
            theme={theme}
            isOfflineMode={isOfflineMode}
            onBack={navigateBack}
            onNavigate={navigateTo}
            onToggleScreenPermission={(enabled) => {
              updateSettings({
                screenPermissionEnabled: enabled,
                permissionGrantedMap: { ...settings.permissionGrantedMap, screen_scanner: enabled },
              });
              showStatusToast(
                enabled
                  ? 'Screen Dekhne Ki Permission ON ho gayi ✅'
                  : 'Boss, Screen Permission OFF kar di gayi'
              );
            }}
            onUpdate={updateSettings}
            onUpdateHw={updateHw}
            onClearHistory={() => {
              updateSettings({ chatMessages: [] });
              const clearedMsg = 'Kar di hu Boss, saari history mita di hai';
              setLastReply(clearedMsg);
              setVoiceBanner({ userCommand: 'Saari History Mitao', zoyaReply: clearedMsg });
              showStatusToast(clearedMsg);
              speak(clearedMsg);
            }}
            onTriggerMood={(moodKey) => {
              const cmdMap = {
                udaas: 'Zoya, udaas hu',
                gussa: 'Zoya, gussa aa raha hai',
                neend: 'Zoya, neend nahi aa rahi',
                bore: 'Zoya, bore ho raha hu',
              } as const;
              const cmd = cmdMap[moodKey];
              const reply = executeDeviceAction(`mood_${moodKey}`, cmd);
              setLastReply(reply);
              setVoiceBanner({ userCommand: cmd, zoyaReply: reply });
              speak(reply);
              return reply;
            }}
            onActivatePreviewVoice={() => {
              const charName = settings.assistantName || 'Zoya';
              const firstName = settings.userName.split(/\s+/)[0] || 'Suraj';
              updateSettings({
                geminiTtsEnabled: true,
                cuteVoiceEnabled: true,
                systemVoiceHindiEnabled: false,
                naturalPauseEnabled: true,
                geminiVoiceName: 'Achernar',
                preferredTtsVoiceName: '',
                speechRate: 0.9,
                speechPitch: 1.08,
              });
              const msg = `Haan Babu, ab meri Preview wali cute awaaz lag gayi hai — main ${charName} hu, bolo ${firstName} kya help karu? ❤️`;
              showStatusToast('Preview Wali Voice lag gayi (0.90x · Pitch 1.08) ✨');
              setVoiceTestStatus('Preview Wali Voice Active ✨');
              speakCute(msg, settings.selectedLanguage, {
                rate: 0.9,
                pitch: 1.08,
                naturalPause: true,
                systemVoiceHindi: false,
                geminiTtsEnabled: true,
                voiceName: 'Achernar',
                preferredTtsVoiceName: '',
                personality: settings.voicePersonality || 'Soft and Gentle',
                tone: settings.voiceTone || 'Sweet, warm, calm and friendly',
                onStart: () => setIsSpeaking(true),
                onEnd: () => setIsSpeaking(false),
                onStatus: (_ok, info) => setVoiceTestStatus(info),
              });
            }}
          />
        )}
        {screen === 'SCREEN_SCANNER' && (
          <ScreenScannerScreen
            theme={theme}
            permissionEnabled={settings.screenPermissionEnabled}
            selectedScene={screenScannerScene}
            scanContext={getEffectiveScanContext()}
            lastScanText={lastScreenScanText}
            downloadTracker={downloadTracker}
            screenshots={capturedScreenshots}
            onBack={navigateBack}
            onTogglePermission={(enabled) => {
              updateSettings({
                screenPermissionEnabled: enabled,
                permissionGrantedMap: { ...settings.permissionGrantedMap, screen_scanner: enabled },
              });
              showStatusToast(
                enabled
                  ? 'Screen Dekhne Ki Permission ON ho gayi ✅'
                  : 'Boss, Screen Permission OFF kar di gayi'
              );
            }}
            onSelectScene={(scene) => setScreenScannerScene(scene)}
            onScanScreen={() => {
              const reply = executeDeviceAction('screen_scan', 'Zoya, Screen scan karo');
              setVoiceBanner({ userCommand: 'Screen Scan', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
            }}
            onReadPageText={() => {
              const reply = executeDeviceAction('read_screen_text', 'Zoya, is page par kya likha hai?');
              setVoiceBanner({ userCommand: 'Read Page Text', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
            }}
            onTakeScreenshot={() => {
              const reply = executeDeviceAction('take_screenshot', 'Zoya, Screenshot lo');
              setVoiceBanner({ userCommand: 'Screenshot', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
            }}
            onUpdateDownloadTracker={(patch) => setDownloadTracker((prev) => ({ ...prev, ...patch }))}
            onWatchDownloadComplete={() => {
              const reply = executeDeviceAction('download_watch', 'Zoya, Download complete ho jaye to batana');
              setVoiceBanner({ userCommand: 'Watch Download', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
            }}
            onCheckDownloadStatus={() => {
              const reply = executeDeviceAction('download_status', 'Download kitna hua hai?');
              setVoiceBanner({ userCommand: 'Download Status', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
            }}
          />
        )}
        {screen === 'TOUCH_CONTROL' && (
          <TouchControlScreen
            theme={theme}
            touchControlEnabled={Boolean(settings.touchControlEnabled)}
            pointerVisible={touchPointerVisible}
            pointerPos={touchPointerPos}
            pendingTapLabel={touchPendingTap?.label ?? null}
            typedText={touchTypedText}
            scrollOffset={touchScrollOffset}
            lastTouchLog={lastTouchLog}
            onBack={navigateBack}
            onTogglePermission={(enabled) => {
              const reply = executeDeviceAction(
                enabled ? 'enable_touch_control' : 'disable_touch_control',
                enabled ? 'Touch control on karo' : 'Touch control off karo'
              );
              setVoiceBanner({ userCommand: 'Zoya Touch Control', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
            }}
            onTogglePointer={(visible) => {
              const reply = executeDeviceAction(
                visible ? 'touch_pointer_show' : 'touch_pointer_hide',
                visible ? 'Pointer dikhao' : 'Pointer hatao'
              );
              setVoiceBanner({ userCommand: visible ? 'Pointer dikhao' : 'Pointer hatao', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
            }}
            onMovePointer={(dir) => {
              const reply = executeDeviceAction(`touch_pointer_move:${dir}`, `Pointer ${dir}`);
              setVoiceBanner({ userCommand: `Thoda ${dir}`, zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
            }}
            onPrepareTap={(target) => {
              const reply = executeDeviceAction(`touch_prepare_tap:${target ?? ''}`, target ? `${target} pe tap kar` : 'Yahan tap kar');
              setVoiceBanner({ userCommand: target ? `${target} pe tap kar` : 'Yahan tap kar', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
            }}
            onConfirmTap={() => {
              const reply = executeDeviceAction('touch_confirm_tap', 'Haan, tap kar');
              setVoiceBanner({ userCommand: 'Haan', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
            }}
            onCancelTap={() => {
              const reply = executeDeviceAction('touch_cancel_tap', 'Nahi');
              setVoiceBanner({ userCommand: 'Nahi', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
            }}
            onTypeText={(txt) => {
              const reply = executeDeviceAction(`touch_type:${txt}`, `Yahan likh de - ${txt}`);
              setLastReply(reply);
            }}
            onClearText={() => {
              const reply = executeDeviceAction('touch_clear_text', 'Saaf kar de');
              setLastReply(reply);
              speak(reply);
            }}
            onPrepareSend={() => {
              const reply = executeDeviceAction('touch_prepare_send', 'Bhej de');
              setVoiceBanner({ userCommand: 'Bhej de', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
            }}
            onScroll={(up) => {
              const reply = executeDeviceAction(up ? 'touch_scroll_up' : 'touch_scroll_down', up ? 'Upar scroll kar' : 'Neeche scroll kar');
              setLastReply(reply);
              speak(reply);
            }}
            onBackAction={() => {
              const reply = executeDeviceAction('touch_back', 'Wapas ja');
              setLastReply(reply);
              speak(reply);
            }}
            onHomeAction={() => {
              const reply = executeDeviceAction('global_home', 'Home pe ja');
              setLastReply(reply);
              speak(reply);
            }}
          />
        )}
        {screen === 'PERMISSIONS' && (
          <PermissionsScreen
            state={settings}
            theme={theme}
            onBack={navigateBack}
            onUpdatePerm={(id, allowed) =>
              updateSettings({
                ...(id === 'screen_scanner' ? { screenPermissionEnabled: allowed } : {}),
                ...(id === 'touch_control' ? { touchControlEnabled: allowed } : {}),
                permissionGrantedMap: { ...settings.permissionGrantedMap, [id]: allowed },
              })
            }
            onAskPermissionSpeech={(msg) => speak(msg)}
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
            onToggleSiriMode={(v) => {
              if (v) playWakeBeep();
              updateSettings({
                wakeWordEnabled: v,
                alwaysListeningEnabled: v,
                floatingOrbOverlay: v ? true : settings.floatingOrbOverlay,
              });
            }}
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
            selectedLogId={selectedIntruderLogId}
            theme={theme}
            onBack={navigateBack}
            onToggleArm={() => {
              const next = !touchGuardArmed;
              setTouchGuardArmed(next);
              speak(
                next
                  ? 'Ha Boss, khayal rakhungi, aap jaiye. Koi chuyega to uski photo khinch lungi.'
                  : 'Ho gaya Boss, guard band kar diya'
              );
            }}
            onTriggerTest={() => triggerTouchGuardAlarm(4.8, 'Test')}
            onSelectLog={(id) => setSelectedIntruderLogId(id)}
            onDeleteLog={(id) =>
              setSettings((prev) => ({
                ...prev,
                intruderLogs: prev.intruderLogs.filter((l) => l.id !== id),
              }))
            }
          />
        )}
        {screen === 'CALL_ASSISTANT' && (
          <CallAssistantScreen
            state={settings}
            theme={theme}
            onBack={navigateBack}
            onUpdate={updateSettings}
            onSimulateCall={(name, number) => {
              speakIncomingCaller(name, number);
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
            apiError={apiError}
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
              showStatusToast(PHONE_LOCK_PREVIEW_NOTICE);
              speak(PHONE_LOCK_CONFIRM_SPEECH);
            }}
          />
        )}
        {screen === 'REMINDERS' && (
          <RemindersScreen
            reminders={settings.reminders}
            theme={theme}
            onBack={navigateBack}
            onAdd={(rawTitle, rawTime) => {
              const parsed = parseReminderSchedule(rawTime);
              const info = formatNaturalReminder(rawTitle);
              updateSettings({
                reminders: [
                  {
                    id: `r_${Date.now()}`,
                    title: info.savedTitle,
                    timeText: parsed.displayTime,
                    enabled: true,
                    triggerAt: parsed.triggerAt,
                  },
                  ...settings.reminders,
                ],
              });
              setVoiceBanner({ userCommand: `Reminder (${parsed.displayTime})`, zoyaReply: info.confirmationReply });
              setLastReply(info.confirmationReply);
              speak(info.confirmationReply);
            }}
            onToggle={(id) =>
              updateSettings({
                reminders: settings.reminders.map((r) => {
                  if (r.id !== id) return r;
                  const nextEnabled = !r.enabled;
                  return {
                    ...r,
                    enabled: nextEnabled,
                    triggerAt: nextEnabled ? parseReminderSchedule(r.timeText).triggerAt : r.triggerAt,
                  };
                }),
              })
            }
            onDelete={(id) =>
              updateSettings({ reminders: settings.reminders.filter((r) => r.id !== id) })
            }
            onTestRing={(item) => triggerReminderAlert(item)}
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
            onReadNotifications={() => {
              const reply = readRealNotifications();
              setVoiceBanner({ userCommand: 'Notifications Padho', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
              return reply;
            }}
            onTestReply={(replyDraft) => {
              const reply = handleNotificationReply('__last__', replyDraft);
              setVoiceBanner({ userCommand: 'Test Reply', zoyaReply: reply });
              setLastReply(reply);
              speak(reply);
              return reply;
            }}
          />
        )}
        {screen === 'BATTERY_ANNOUNCER' && (
          <BatteryAnnouncerScreen
            batteryLevel={batteryLevel}
            isCharging={isCharging}
            dischargingTimeSec={dischargingTimeSec}
            voiceEnabled={settings.batteryVoiceEnabled}
            targetLevels={settings.batteryTargetLevels}
            theme={theme}
            onBack={navigateBack}
            onToggleVoice={(val) => updateSettings({ batteryVoiceEnabled: val })}
            onSetPrimaryTarget={(percent, announce = true) => {
              const clean = Math.max(20, Math.min(100, Math.round(percent / 5) * 5));
              announcedTargetsRef.current.delete(clean);
              updateSettings({ batteryTargetLevels: [clean] });
              if (announce) {
                const msg = `Ho gaya Boss, jaise hi ${clean}% hoga, main turant bata dungi.`;
                setVoiceBanner({ userCommand: `Charge Target ${clean}%`, zoyaReply: msg });
                setLastReply(msg);
                if (settings.batteryVoiceEnabled) {
                  speak(msg);
                }
              }
            }}
            onSimulateBattery={(lvl, charging) => handleBatterySnapshot(lvl, charging)}
            onSpeakStatus={(msg) => {
              setVoiceBanner({ userCommand: 'Battery Doctor', zoyaReply: msg });
              setLastReply(msg);
              speak(msg);
            }}
            onOpenCooler={() => navigateTo('PHONE_COOLER')}
          />
        )}
        {screen === 'PHONE_COOLER' && (
          <PhoneCoolerScreen
            theme={theme}
            cooledRecently={coolerCooledRecently}
            onBack={navigateBack}
            onCoolPhone={(closedApps) => {
              setCoolerCooledRecently(true);
              const msg = 'Ho gaya Boss, phone thanda kar diya hai';
              showStatusToast(`Ho gaya Boss, ${closedApps.length} background apps band kar di hu`);
              setVoiceBanner({ userCommand: 'Phone Cooler', zoyaReply: msg });
              setLastReply(msg);
              speak(msg);
            }}
          />
        )}
        {screen === 'VOICE_SPEED_OVERLAY' && (
          <VoiceSpeedOverlayScreen
            state={settings}
            theme={theme}
            voiceTestStatus={voiceTestStatus}
            onBack={navigateBack}
            onUpdate={updateSettings}
            onTestVoice={() => {
              const firstName = settings.userName.split(/\s+/)[0] || 'Suraj';
              const charName = settings.assistantName || 'Zoya';
              const sample =
                settings.selectedLanguage === 'English'
                  ? `Hi ${firstName}, I am ${charName}. Take a gentle breath... I am right here beside you, ready to help.`
                  : `Hii ${firstName} Boss... kaise ho aap? Main ${charName} hu, aapki pyaari dost — bolo aaj kya karna hai?`;
              setVoiceTestStatus('Speaking via Preview Cute Voice...');
              speakCute(sample, settings.selectedLanguage, {
                rate: settings.speechRate,
                pitch: settings.speechPitch,
                naturalPause: settings.naturalPauseEnabled ?? true,
                systemVoiceHindi: false,
                geminiTtsEnabled: settings.geminiTtsEnabled ?? true,
                voiceName: settings.geminiVoiceName || 'Achernar',
                preferredTtsVoiceName: settings.preferredTtsVoiceName || '',
                personality: settings.voicePersonality || 'Soft and Gentle',
                tone: settings.voiceTone || 'Sweet, warm, calm and friendly',
                onStart: () => setIsSpeaking(true),
                onEnd: () => setIsSpeaking(false),
                onStatus: (_ok, info) => setVoiceTestStatus(info),
              });
            }}
            onTestHindiCute={() => {
              const firstName = settings.userName.split(/\s+/)[0] || 'Suraj';
              setVoiceTestStatus('Speaking Hindi / Hinglish (Preview Cute Voice)...');
              speakCute(
                `Namaste ${firstName} Boss... aaj ka mausam kitna pyara hai na? Boliye, main aapki kya madad karu?`,
                'hindi',
                {
                  rate: settings.speechRate,
                  pitch: settings.speechPitch,
                  naturalPause: settings.naturalPauseEnabled ?? true,
                  systemVoiceHindi: false,
                  geminiTtsEnabled: settings.geminiTtsEnabled ?? true,
                  voiceName: settings.geminiVoiceName || 'Achernar',
                  preferredTtsVoiceName: settings.preferredTtsVoiceName || '',
                  personality: settings.voicePersonality || 'Soft and Gentle',
                  tone: settings.voiceTone || 'Sweet, warm, calm and friendly',
                  onStart: () => setIsSpeaking(true),
                  onEnd: () => setIsSpeaking(false),
                  onStatus: (_ok, info) => setVoiceTestStatus(info),
                }
              );
            }}
            onTestEnglishCute={() => {
              const firstName = settings.userName.split(/\s+/)[0] || 'Suraj';
              setVoiceTestStatus('Speaking warm Indian English...');
              speakCute(
                `Hello ${firstName}, tell me anything you need... I am listening softly and calmly.`,
                'english',
                {
                  rate: settings.speechRate,
                  pitch: settings.speechPitch,
                  naturalPause: settings.naturalPauseEnabled ?? true,
                  systemVoiceHindi: false,
                  geminiTtsEnabled: settings.geminiTtsEnabled ?? true,
                  voiceName: settings.geminiVoiceName || 'Achernar',
                  preferredTtsVoiceName: settings.preferredTtsVoiceName || '',
                  personality: settings.voicePersonality || 'Soft and Gentle',
                  tone: settings.voiceTone || 'Sweet, warm, calm and friendly',
                  onStart: () => setIsSpeaking(true),
                  onEnd: () => setIsSpeaking(false),
                  onStatus: (_ok, info) => setVoiceTestStatus(info),
                }
              );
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
        {screen === 'AUTO_CARE' && (
          <AutoCareScreen
            state={settings}
            theme={theme}
            continuousMinutes={Math.floor(autoCareSeconds / 60)}
            onBack={navigateBack}
            onUpdate={updateSettings}
            onOpenPersonaScreen={() => navigateTo('PERSONA_MOOD')}
            onSpeakPreview={(text) => {
              setVoiceBanner({ userCommand: 'Auto Care Persona', zoyaReply: text });
              setLastReply(text);
              speak(text);
            }}
            onTriggerTestWarning={(forceNight) => triggerAutoCareStep1(forceNight, true)}
            onTriggerTestLastWarning={() => triggerAutoCareStep2(true)}
            onTriggerTestBreakLock={() => triggerAutoCareStep3()}
            onResetTimer={resetAutoCareTracking}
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
            {
              label: 'Screen Scanner (9B)',
              sub: settings.screenPermissionEnabled
                ? `ON · Download ${Math.round(downloadTracker.progress)}%`
                : 'Permission OFF · Tap to enable',
              icon: <ScanEye className="w-4 h-4" />,
              screen: 'SCREEN_SCANNER' as AppScreen,
            },
            {
              label: 'Zoya Touch Control',
              sub: settings.touchControlEnabled
                ? 'ON · Voice se Tap, Pointer & Type'
                : 'OFF · Accessibility Tap & Type',
              icon: <MousePointerClick className="w-4 h-4" />,
              screen: 'TOUCH_CONTROL' as AppScreen,
            },
            { label: 'Call Assistant (v5.0)', sub: 'Real call naam + simulator', icon: <Phone className="w-4 h-4" />, screen: 'CALL_ASSISTANT' as AppScreen },
            { label: 'Battery Doctor', sub: `${batteryLevel}% · Backup & Apps`, icon: <BatteryCharging className="w-4 h-4" />, screen: 'BATTERY_ANNOUNCER' as AppScreen },
            { label: 'Phone Cooler', sub: coolerCooledRecently ? 'Cool ✅' : 'Thanda karo & close apps', icon: <Snowflake className="w-4 h-4" />, screen: 'PHONE_COOLER' as AppScreen },
            { label: 'Touch Guard', sub: touchGuardArmed ? 'Armed' : 'Anti-theft siren', icon: <Shield className="w-4 h-4" />, screen: 'TOUCH_GUARD' as AppScreen },
            { label: 'Edge Lighting Studio', sub: `${settings.edgeStyle} · ${settings.edgeLightingEnabled ? 'On' : 'Off'}`, icon: <Sparkles className="w-4 h-4" />, screen: 'EDGE_LIGHTING' as AppScreen },
            { label: 'Themes & Avatars', sub: `${theme.name} · ${avatar.name}`, icon: <Palette className="w-4 h-4" />, screen: 'THEMES' as AppScreen },
            { label: 'Torch Quick Toggle', sub: settings.hardwareState.torchEnabled ? 'Torch On' : 'Torch Off', icon: <Flashlight className="w-4 h-4" />, screen: 'DEVICE_CONTROLS' as AppScreen },
            { label: `Permissions (${ZOYA_PERMISSIONS.length})`, sub: 'Manage access', icon: <BellRing className="w-4 h-4" />, screen: 'PERMISSIONS' as AppScreen },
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

      {/* Riya-Style Compact Floating Dock + In-Place Mini Bar */}
      {settings.floatingOrbOverlay && (
        <FloatingOrbBubble
          avatar={avatar}
          theme={theme}
          assistantName={settings.assistantName || 'Zoya'}
          alwaysListening={settings.alwaysListeningEnabled}
          isSpeaking={isSpeaking}
          isListening={isListening || settings.alwaysListeningEnabled || settings.wakeWordEnabled || conversationSecondsLeft > 0}
          orb3DEnabled={false}
          conversationSeconds={conversationSecondsLeft}
          lastReply={lastReply}
          onClick={() => {
            micBlockedRef.current = false;
            stopZoyaSpeech();
            isSpeakingRef.current = false;
            setIsSpeaking(false);
            playWakeBeep();
            activateConversationWindow(120);
            setLastTranscript('Bolo, sun rahi hu...');
            setVoiceBanner({ userCommand: 'iPhone Siri Mode', zoyaReply: 'Beep • Sun rahi hu...' });
            if (!isListening) {
              scheduleContinuousMic(220);
            }
          }}
          onSendMessage={(msg) => sendMessageRef.current(msg)}
          onOpenChat={() => {
            if (screen !== 'HOME') navigateTo('HOME');
          }}
          onToggleMic={toggleAlwaysListening}
          onCloseOrb={() => updateSettings({ floatingOrbOverlay: false })}
        />
      )}

      {/* Voice Action Banner (auto-hides 2.5s after speaking finishes) */}
      <ZoyaVoiceBanner
        banner={voiceBanner}
        avatar={avatar}
        theme={theme}
        isSpeaking={isSpeaking}
        onDismiss={() => setVoiceBanner(null)}
      />

      {statusToast && (
        <div
          className={`fixed top-14 left-1/2 -translate-x-1/2 z-50 max-w-[92vw] text-center px-4 py-2 rounded-2xl border text-white text-xs font-bold shadow-xl backdrop-blur-md pointer-events-none ${
            statusToast.includes('OFF')
              ? 'bg-slate-800/95 border-white/25'
              : 'bg-emerald-700/95 border-emerald-300/60'
          }`}
        >
          {statusToast}
        </div>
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
          callerNumber={incomingCall.number}
          onAccept={() => {
            setIncomingCall({ active: false, name: incomingCall.name, number: incomingCall.number });
            speak(`${incomingCall.name} ki call speaker par utha li hai.`);
          }}
          onReject={() => {
            setIncomingCall({ active: false, name: incomingCall.name, number: incomingCall.number });
            speak(`${incomingCall.name} ki call kaat di.`);
          }}
        />
      )}

      {miniPlayer && miniPlayer.tracks[miniPlayer.index] && (
        <WebMiniPlayerBar
          track={miniPlayer.tracks[miniPlayer.index]}
          isPlaying={miniPlayer.isPlaying}
          trackIndex={miniPlayer.index}
          totalTracks={miniPlayer.tracks.length}
          theme={theme}
          onTogglePlayPause={toggleMiniPlayerPlayPause}
          onPrev={prevMiniPlayerTrack}
          onNext={nextMiniPlayerTrack}
          onClose={closeMiniPlayer}
        />
      )}

      {youtubePlayer && (
        <WebYouTubePlayerModal
          query={youtubePlayer.query}
          mode={youtubePlayer.mode}
          queue={youtubePlayer.queue}
          activeIndex={youtubePlayer.index}
          isPlaying={youtubePlayer.isPlaying}
          soundOn={youtubePlayer.soundOn}
          theme={theme}
          onTogglePlayPause={toggleYouTubePlayPause}
          onPrev={prevYouTubeItem}
          onNext={nextYouTubeItem}
          onSelectTrack={selectYouTubeItem}
          onToggleSound={toggleYouTubeSound}
          onOpenExternal={() => {
            openExternalLink(`https://www.youtube.com/results?search_query=${encodeURIComponent(youtubePlayer.query)}`);
            closeYouTubePlayer();
          }}
          onClose={closeYouTubePlayer}
        />
      )}

      {whatsappDemoModal && (
        <WebWhatsAppDemoModal
          recipient={whatsappDemoModal.recipient}
          message={whatsappDemoModal.message}
          theme={theme}
          onOpenWhatsApp={() => {
            openExternalLink(whatsappDemoModal.waUrl);
            setWhatsappDemoModal(null);
          }}
          onClose={() => setWhatsappDemoModal(null)}
        />
      )}

      {playStoreDownload && (
        <WebPlayStoreDownloadModal
          download={playStoreDownload}
          theme={theme}
          onWatchToggle={() => {
            setPlayStoreDownload((prev) =>
              prev ? { ...prev, watchRequested: !prev.watchRequested } : prev
            );
            const ackMsg = PLAY_STORE_WATCH_ACK_SPEECH;
            setVoiceBanner({ userCommand: 'Play Store Download Watch', zoyaReply: ackMsg });
            setLastReply(ackMsg);
            speakRef.current(ackMsg);
          }}
          onOpenExternalPlayStore={() => {
            openExternalLink(buildPlayStoreWebUrl(resolvePlayStoreAppMeta(playStoreDownload.appName)));
          }}
          onOpenApp={() => {
            const appName = playStoreDownload.appName;
            pendingOpenDownloadedAppRef.current = null;
            setPlayStoreDownload(null);
            const openReply = executeDeviceAction(`open_app:${appName}`, `Open ${appName}`);
            setVoiceBanner({ userCommand: `Open ${appName}`, zoyaReply: openReply });
            setLastReply(openReply);
            speakRef.current(openReply);
          }}
          onClose={() => setPlayStoreDownload(null)}
        />
      )}

      {photoCaptureSession && (
        <WebPhotoCaptureModal
          sessionId={photoCaptureSession.id}
          theme={theme}
          onCaptured={() => {
            const doneMsg = 'Ho gaya Boss, picture khich di hai, Gallery me check kar sakte ho';
            setVoiceBanner({ userCommand: 'Zoya Camera 📸', zoyaReply: doneMsg });
            setLastReply(doneMsg);
            const doneChatMsg: ChatMessage = {
              id: `a_cam_${Date.now()}`,
              isUser: false,
              text: doneMsg,
              timestamp: Date.now(),
              moodName: mood.name,
              actionBadge: 'take_photo_done',
            };
            setSettings((prev) => ({
              ...prev,
              chatMessages: [...prev.chatMessages, doneChatMsg].slice(-60),
            }));
            speakRef.current(doneMsg);
          }}
          onClose={() => setPhotoCaptureSession(null)}
        />
      )}

      {settings.isHiddenMode && (
        <WebHiddenModeOverlay
          theme={theme}
          isListening={isListening}
          onVoiceTap={toggleVoiceCapture}
          onCommandSubmit={(cmd) => {
            void sendMessage(cmd);
          }}
          onUnhide={() => {
            void sendMessage('Zoya, Wapas aao');
          }}
        />
      )}

      {sosDispatch && (
        <WebSosEmergencyModal
          sos={sosDispatch}
          theme={theme}
          onSendWhatsApp={() => {
            const sosText = `EMERGENCY! Mujhe help chahiye, meri live location: ${sosDispatch.mapUrl}`;
            openWhatsAppShare(sosText);
          }}
          onClose={() => setSosDispatch(null)}
        />
      )}

      {touchGuardAlarm && <TouchGuardAlarmOverlay onStop={stopTouchGuardAlarm} />}

      {findMyPhoneActive && (
        <FindMyPhoneOverlay flashOn={findPhoneFlashOn} onStop={() => stopFindMyPhone(true)} />
      )}

      {activeReminder && (
        <ReminderRingOverlay
          reminder={activeReminder}
          assistantName={settings.assistantName || 'Zoya'}
          theme={theme}
          onDismiss={() => {
            if (reminderVoiceTimerRef.current !== null) {
              window.clearTimeout(reminderVoiceTimerRef.current);
              reminderVoiceTimerRef.current = null;
            }
            stopReminderRingtone();
            stopZoyaSpeech();
            setActiveReminder(null);
          }}
          onSnooze={() => {
            if (reminderVoiceTimerRef.current !== null) {
              window.clearTimeout(reminderVoiceTimerRef.current);
              reminderVoiceTimerRef.current = null;
            }
            stopReminderRingtone();
            stopZoyaSpeech();
            const snoozedAt = Date.now() + 5 * 60_000;
            const parsed = parseReminderSchedule('5 min');
            const target = activeReminder;
            setActiveReminder(null);
            updateSettings({
              reminders: settings.reminders.map((r) =>
                r.id === target.id ? { ...r, enabled: true, timeText: parsed.displayTime, triggerAt: snoozedAt } : r
              ),
            });
            speak(`Theek hai Boss, 5 minute baad dobara yaad dilaungi.`);
          }}
        />
      )}

      {autoCareWarning && (
        <AutoCareWarningDialog
          stage={autoCareWarning.stage}
          title={autoCareWarning.title}
          message={autoCareWarning.message}
          personaLabel={autoCareWarning.personaLabel}
          avatarSrc={avatar.imageSrc}
          theme={theme}
          onBreak={handleAutoCareTakeBreak}
          onContinue={handleAutoCareContinue}
        />
      )}

      {autoCareBreakLockUntil > Date.now() && (
        <AutoCareBreakLockOverlay
          lockUntilMs={autoCareBreakLockUntil}
          theme={theme}
          onBreakFinished={dismissAutoCareBreakLock}
          onEmergencyUnlock={dismissAutoCareBreakLock}
        />
      )}
      <WebTouchPointerOverlay
        visible={touchPointerVisible}
        pos={touchPointerPos}
        label={touchPendingTap?.label ?? (touchPointerVisible ? 'Pointer' : null)}
      />
    </div>
  );
}
