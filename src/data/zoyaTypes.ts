export type AppScreen =
  | 'HOME'
  | 'LIVE_TALK'
  | 'CHAT_HISTORY'
  | 'WHITEBOARD'
  | 'LIVE_CAMERA'
  | 'SETTINGS'
  | 'PERMISSIONS'
  | 'PERSONA_MOOD'
  | 'THEMES'
  | 'AVATAR_3D'
  | 'EDGE_LIGHTING'
  | 'TOUCH_GUARD'
  | 'CALL_ASSISTANT'
  | 'GOOD_MORNING'
  | 'MEMORY'
  | 'VOICE_LOCK'
  | 'REMINDERS'
  | 'AUTO_REPLY'
  | 'MESSAGE_ANNOUNCER'
  | 'BATTERY_ANNOUNCER'
  | 'VOICE_SPEED_OVERLAY'
  | 'GEMINI_MODELS'
  | 'DEVICE_CONTROLS'
  | 'PHONE_COOLER'
  | 'AUTO_CARE'
  | 'SCREEN_SCANNER'
  | 'TOUCH_CONTROL'
  | 'CREATOR_LINKS';

export type TalkLanguage = 'Urdu' | 'Hindi' | 'English';

export type EdgeStyle = 'Neon' | 'Rainbow' | 'Pulse' | 'Aurora' | 'Ember';

export interface ZoyaTheme {
  id: string;
  name: string;
  bgTop: string;
  bgMid: string;
  bgBottom: string;
  surface: string;
  surfaceBorder: string;
  accent: string;
  accentSecondary: string;
  glow: string;
}

export interface ZoyaAvatar {
  id: string;
  name: string;
  tagline: string;
  imageSrc: string;
  ringColor: string;
}

export interface ZoyaMood {
  id: string;
  name: string;
  emoji: string;
  systemBehavior: string;
  sampleGreeting: string;
}

export interface PermissionSpec {
  id: string;
  title: string;
  subtitle: string;
  browserApi?: 'microphone' | 'camera' | 'notifications';
}

export interface ChatMessage {
  id: string;
  isUser: boolean;
  text: string;
  timestamp: number;
  moodName: string;
  actionBadge?: string | null;
}

export interface MemoryFact {
  id: string;
  fact: string;
  createdAt: number;
}

export interface ReminderItem {
  id: string;
  title: string;
  timeText: string;
  enabled: boolean;
  triggerAt?: number;
}

export interface IntruderLog {
  id: string;
  timestamp: number;
  detail: string;
  gForce: number;
  photoDataUrl?: string;
  galleryAlbum?: string;
  triggerSource?: string;
}

export interface AutoReplyRule {
  appName: string;
  enabled: boolean;
  template: string;
}

export interface DeviceHardwareState {
  wifiEnabled: boolean;
  bluetoothEnabled: boolean;
  torchEnabled: boolean;
  soundOn: boolean;
  darkMode: boolean;
  autoRotate: boolean;
  brightness: number;
}

export interface VoiceOverlayBanner {
  userCommand: string;
  zoyaReply: string;
}

export interface ZoyaPersistentSettings {
  userName: string;
  assistantName: string;
  selectedThemeId: string;
  selectedAvatarId: string;
  selectedMoodId: string;
  selectedLanguage: TalkLanguage;
  alwaysListeningEnabled: boolean;
  wakeWordEnabled: boolean;
  fastMode: boolean;
  selectedModel: string;
  cuteVoiceEnabled: boolean;
  systemVoiceHindiEnabled?: boolean;
  naturalPauseEnabled: boolean;
  geminiTtsEnabled: boolean;
  geminiVoiceName: string;
  preferredTtsVoiceName?: string;
  voicePersonality: string;
  voiceTone: string;
  speechRate: number;
  speechPitch: number;
  orb3DEnabled: boolean;
  floatingOrbOverlay: boolean;
  edgeLightingEnabled: boolean;
  edgeStyle: EdgeStyle;
  edgeColorHex: string;
  edgeSpeed: number;
  edgeThickness: number;
  callAssistantEnabled: boolean;
  callAutoAnswerSpeaker: boolean;
  goodMorningEnabled: boolean;
  messageAnnouncerEnabled: boolean;
  batteryVoiceEnabled: boolean;
  batteryTargetLevels: number[];
  autoCareEnabled: boolean;
  autoCareReminderEnabled: boolean;
  autoCareNight11PmEnabled: boolean;
  autoCareScreenAutoOffEnabled: boolean;
  autoCareThresholdMinutes: number;
  screenPermissionEnabled: boolean;
  touchControlEnabled?: boolean;
  voiceLockEnabled: boolean;
  voiceLockPin: string;
  voiceLockSecretWord: string;
  isHiddenMode?: boolean;
  offlineModeDemo?: boolean;
  lockedApps?: string[];
  chatMessages: ChatMessage[];
  memories: MemoryFact[];
  reminders: ReminderItem[];
  intruderLogs: IntruderLog[];
  autoReplyRules: AutoReplyRule[];
  permissionGrantedMap: Record<string, boolean>;
  hardwareState: DeviceHardwareState;
}
