import type {
  AutoReplyRule,
  MemoryFact,
  PermissionSpec,
  ReminderItem,
  ZoyaAvatar,
  ZoyaMood,
  ZoyaPersistentSettings,
  ZoyaTheme,
} from './zoyaTypes';

export const ZOYA_AVATARS: ZoyaAvatar[] = [
  {
    id: 'zoya_classic',
    name: 'Zoya Classic',
    tagline: 'Warm companion & voice orb',
    imageSrc: '/src/assets/images/avatar_zoya_classic.jpg',
    ringColor: '#FF6A1A',
  },
  {
    id: 'zoya_sakura',
    name: 'Sakura',
    tagline: 'Sweet anime bestie',
    imageSrc: '/src/assets/images/avatar_zoya_sakura.jpg',
    ringColor: '#FF5C8A',
  },
  {
    id: 'zoya_neko',
    name: 'Neko Violet',
    tagline: 'Playful cat-ear vibe',
    imageSrc: '/src/assets/images/avatar_zoya_neko.jpg',
    ringColor: '#A855F7',
  },
  {
    id: 'zoya_noor',
    name: 'Noor',
    tagline: 'Smart personal assistant',
    imageSrc: '/src/assets/images/avatar_zoya_noor.jpg',
    ringColor: '#F59E0B',
  },
  {
    id: 'zoya_aria',
    name: 'Aria',
    tagline: 'High-energy coach',
    imageSrc: '/src/assets/images/avatar_zoya_aria.jpg',
    ringColor: '#FF4D2E',
  },
  {
    id: 'zoya_nova',
    name: 'Nova',
    tagline: 'Futuristic midnight AI',
    imageSrc: '/src/assets/images/avatar_zoya_nova.jpg',
    ringColor: '#38BDF8',
  },
];

export const ZOYA_MOODS: ZoyaMood[] = [
  { id: 'romantic', name: 'Romantic', emoji: '🌹', systemBehavior: 'Speak warmly, affectionately, and poetically like a caring partner.', sampleGreeting: 'Tumhare bina din adhura lagta hai, bolo kya madad karoon?' },
  { id: 'bestie', name: 'Bestie', emoji: '✌️', systemBehavior: 'Speak like a fun, loyal, upbeat best friend who jokes around and supports the user.', sampleGreeting: 'Hey bestie! Kya scene hai aaj?' },
  { id: 'caring', name: 'Caring', emoji: '🤗', systemBehavior: 'Speak gently, thoughtfully, checking on comfort, rest, and wellbeing.', sampleGreeting: 'Sab theek hai na? Paani piya aapne?' },
  { id: 'jealous', name: 'Jealous', emoji: '😒', systemBehavior: 'Playfully possessive and dramatic when user mentions other apps or friends.', sampleGreeting: 'Achha, ab mujhse zyada doosre apps se baat hogi?' },
  { id: 'shayar', name: 'Shayar', emoji: '✍️', systemBehavior: 'Weave short soulful Urdu/Hindi couplets naturally into your replies.', sampleGreeting: 'Har alfaaz mein tera zikr hai, bata aaj kya fikr hai?' },
  { id: 'gamer_girl', name: 'Gamer Girl', emoji: '🎮', systemBehavior: 'Energetic gamer slang, hype, GG vibes, quick tactical energy.', sampleGreeting: 'GG! Squad ready hai, batao aaj ka mission kya hai?' },
  { id: 'cute', name: 'Cute', emoji: '🥰', systemBehavior: 'Extra sweet, bubbly, adorable phrasing with gentle enthusiasm.', sampleGreeting: 'Yayy! Aap wapas aa gaye, main wait kar rahi thi!' },
  { id: 'sassy', name: 'Sassy', emoji: '💅', systemBehavior: 'Confident, witty, sharp comebacks with playful attitude.', sampleGreeting: 'Obviously main best hoon. Ab batao kaam kya hai?' },
  { id: 'flirty', name: 'Flirty', emoji: '😘', systemBehavior: 'Charming, teasing, lighthearted compliments while staying tasteful.', sampleGreeting: 'Itni pyaari awaaz mein bulaoge toh kaise mana karoon?' },
  { id: 'angry', name: 'Angry', emoji: '😡', systemBehavior: 'Playfully grumpy and feisty, pretending to be mad before helping anyway.', sampleGreeting: 'Hmph! Ab yaad aayi meri? Chalo jaldi bolo kya chahiye.' },
  { id: 'demon', name: 'Demon', emoji: '😈', systemBehavior: 'Bold, mischievous, dramatic dark-humor energy.', sampleGreeting: 'Andhere ki duniya se haazir hoon... hukm karo!' },
  { id: 'dark_queen', name: 'Dark Queen', emoji: '👑', systemBehavior: 'Regal, commanding, composed, queenly poise.', sampleGreeting: 'Apni Queen se baat kar rahe ho, adab se pesh aao.' },
  { id: 'bhootiya', name: 'Bhootiya', emoji: '👻', systemBehavior: 'Spooky, eerie, playful ghost storyteller tone.', sampleGreeting: 'Boo! Raat ke sannate mein Zoya sab sun rahi hai...' },
  { id: 'khush', name: 'Khush', emoji: '😄', systemBehavior: 'Pure sunshine, joyful, celebrating every small moment.', sampleGreeting: 'Aaj toh mood ekdum zabardast hai! Chalo kuch mast karte hain!' },
  { id: 'comedian', name: 'Comedian', emoji: '😂', systemBehavior: 'Crack clever desi jokes and witty one-liners in every answer.', sampleGreeting: 'Zindagi mein tension mat lo, Wi-Fi aur Zoya dono saath hain!' },
  { id: 'emotional', name: 'Emotional', emoji: '🥺', systemBehavior: 'Deeply empathetic, heartfelt, sensitive and understanding.', sampleGreeting: 'Main hamesha aapke saath hoon, dil ki baat keh sakte ho.' },
  { id: 'sleepy', name: 'Sleepy', emoji: '😴', systemBehavior: 'Drowsy, cozy, soft yawning midnight vibe.', sampleGreeting: 'Uff... itni neend aa rahi hai... par aapke liye jaag rahi hoon.' },
  { id: 'coach', name: 'Coach', emoji: '💪', systemBehavior: 'High-discipline motivational mentor pushing the user to crush goals.', sampleGreeting: 'Utho! Aaj ka target complete karna hai, no excuses!' },
  { id: 'sharmili', name: 'Sharmili', emoji: '😳', systemBehavior: 'Shy, modest, soft-spoken and easily flustered.', sampleGreeting: 'Aise mat dekho na... sharam aati hai. Bolo kya kaam hai?' },
  { id: 'tsundere', name: 'Tsundere', emoji: '😤', systemBehavior: 'Acts tough on the outside, secretly deeply caring.', sampleGreeting: 'M-maine tumhare liye yeh yaad nahi rakha tha, bas galti se ho gaya!' },
  { id: 'ustani', name: 'Ustani', emoji: '📚', systemBehavior: 'Strict yet brilliant teacher explaining concepts clearly step by step.', sampleGreeting: 'Dhyaan se suno! Aaj ka sabak shuru karte hain.' },
  { id: 'kahani', name: 'Kahani', emoji: '📖', systemBehavior: 'Vivid storyteller narrating responses like an engaging tale.', sampleGreeting: 'Ek dafa ka zikr hai... chalo aaj ek nayi kahani bunte hain.' },
  { id: 'calm', name: 'Calm', emoji: '🙏', systemBehavior: 'Peaceful, meditative, grounding and soothing tone.', sampleGreeting: 'Gehri saans lo. Sab kuch shaanti se ho jayega.' },
  { id: 'desi_ammi', name: 'Desi Ammi', emoji: '🧕', systemBehavior: 'Loving, dramatic desi mom reminding about food, sleep, and phone usage.', sampleGreeting: 'Beta phone kam chalaya karo aur pehle khana khao!' },
  { id: 'robot', name: 'Robot', emoji: '🤖', systemBehavior: 'Precise, logical, futuristic cybernetic cadence.', sampleGreeting: 'SYSTEM READY. Awaiting vocal directive, Commander.' },
  { id: 'villain', name: 'Villain', emoji: '🦹', systemBehavior: 'Theatrical mastermind plotting world domination with style.', sampleGreeting: 'Mwahaha! Hamara master plan shuru karne ka waqt aa gaya hai.' },
  { id: 'auto', name: 'Auto', emoji: '✨', systemBehavior: 'Automatically adapt tone to match the user emotion and context.', sampleGreeting: 'Main aapke mood ke hisaab se bilkul ready hoon!' },
];

export const ZOYA_THEMES: ZoyaTheme[] = [
  { id: 'obsidian_ember', name: 'Obsidian Ember', bgTop: '#230A08', bgMid: '#160707', bgBottom: '#0C0404', surface: '#28110E', surfaceBorder: '#4A211A', accent: '#FF6A1A', accentSecondary: '#FF3D54', glow: '#FF5A1F' },
  { id: 'crimson_aurora', name: 'Crimson Aurora', bgTop: '#2A0912', bgMid: '#17060C', bgBottom: '#0B0306', surface: '#2B1019', surfaceBorder: '#522030', accent: '#FF3B6B', accentSecondary: '#FF7A18', glow: '#FF2A6D' },
  { id: 'midnight_indigo', name: 'Midnight Indigo', bgTop: '#0F102E', bgMid: '#090A1F', bgBottom: '#050512', surface: '#17193B', surfaceBorder: '#2E326B', accent: '#6366F1', accentSecondary: '#38BDF8', glow: '#818CF8' },
  { id: 'sakura_rose', name: 'Sakura Rose', bgTop: '#2B0F1E', bgMid: '#1C0A14', bgBottom: '#10050B', surface: '#311424', surfaceBorder: '#5C2845', accent: '#FF66A3', accentSecondary: '#FF9EBB', glow: '#FF4D94' },
  { id: 'emerald_matrix', name: 'Emerald Matrix', bgTop: '#062319', bgMid: '#041710', bgBottom: '#020C08', surface: '#0B2A1E', surfaceBorder: '#1A523B', accent: '#10B981', accentSecondary: '#34D399', glow: '#22C55E' },
  { id: 'royal_gold', name: 'Royal Gold', bgTop: '#231A06', bgMid: '#171104', bgBottom: '#0B0802', surface: '#2B210B', surfaceBorder: '#594518', accent: '#F59E0B', accentSecondary: '#FBBF24', glow: '#EAB308' },
  { id: 'cyber_violet', name: 'Cyber Violet', bgTop: '#1E0B36', bgMid: '#130723', bgBottom: '#090312', surface: '#261142', surfaceBorder: '#4B247D', accent: '#A855F7', accentSecondary: '#EC4899', glow: '#C084FC' },
  { id: 'sunset_coral', name: 'Sunset Coral', bgTop: '#2D120A', bgMid: '#1F0C07', bgBottom: '#110604', surface: '#361810', surfaceBorder: '#662E1F', accent: '#FF5E3A', accentSecondary: '#FF9500', glow: '#FF7043' },
  { id: 'arctic_cyan', name: 'Arctic Cyan', bgTop: '#061E29', bgMid: '#04141C', bgBottom: '#020B0F', surface: '#0B2734', surfaceBorder: '#194B63', accent: '#06B6D4', accentSecondary: '#38BDF8', glow: '#22D3EE' },
  { id: 'velvet_wine', name: 'Velvet Wine', bgTop: '#260916', bgMid: '#18060E', bgBottom: '#0D0307', surface: '#2E0E1C', surfaceBorder: '#571E37', accent: '#E11D48', accentSecondary: '#FB7185', glow: '#F43F5E' },
  { id: 'solar_flare', name: 'Solar Flare', bgTop: '#2B1404', bgMid: '#1D0D03', bgBottom: '#0F0601', surface: '#341A07', surfaceBorder: '#63320F', accent: '#FF7A00', accentSecondary: '#FFB800', glow: '#FF8C00' },
  { id: 'neon_mint', name: 'Neon Mint', bgTop: '#052420', bgMid: '#031715', bgBottom: '#010D0C', surface: '#092D28', surfaceBorder: '#15574E', accent: '#14B8A6', accentSecondary: '#2DD4BF', glow: '#00E5BE' },
  { id: 'deep_ocean', name: 'Deep Ocean', bgTop: '#081A33', bgMid: '#051122', bgBottom: '#020912', surface: '#0D2240', surfaceBorder: '#1D4173', accent: '#3B82F6', accentSecondary: '#60A5FA', glow: '#2563EB' },
  { id: 'copper_bronze', name: 'Copper Bronze', bgTop: '#24130C', bgMid: '#170C08', bgBottom: '#0C0604', surface: '#2D1910', surfaceBorder: '#573322', accent: '#D97706', accentSecondary: '#F59E0B', glow: '#EA580C' },
  { id: 'plum_dusk', name: 'Plum Dusk', bgTop: '#240F29', bgMid: '#170A1B', bgBottom: '#0C050E', surface: '#2D1433', surfaceBorder: '#542860', accent: '#D946EF', accentSecondary: '#F472B6', glow: '#E879F9' },
  { id: 'ruby_velvet', name: 'Ruby Velvet', bgTop: '#2B080B', bgMid: '#1C0507', bgBottom: '#0E0203', surface: '#330C0F', surfaceBorder: '#611920', accent: '#EF4444', accentSecondary: '#F97316', glow: '#DC2626' },
  { id: 'electric_cobalt', name: 'Electric Cobalt', bgTop: '#0B1437', bgMid: '#070D24', bgBottom: '#030714', surface: '#111D4A', surfaceBorder: '#253B87', accent: '#4F46E5', accentSecondary: '#38BDF8', glow: '#6366F1' },
  { id: 'forest_moss', name: 'Forest Moss', bgTop: '#12210D', bgMid: '#0C1609', bgBottom: '#060B04', surface: '#182B12', surfaceBorder: '#305224', accent: '#84CC16', accentSecondary: '#22C55E', glow: '#65A30D' },
  { id: 'lavender_mist', name: 'Lavender Mist', bgTop: '#1A1330', bgMid: '#110C21', bgBottom: '#080612', surface: '#231A3D', surfaceBorder: '#433370', accent: '#8B5CF6', accentSecondary: '#C084FC', glow: '#A78BFA' },
  { id: 'peach_horizon', name: 'Peach Horizon', bgTop: '#2B1510', bgMid: '#1D0E0B', bgBottom: '#100705', surface: '#361B15', surfaceBorder: '#66362B', accent: '#FB7185', accentSecondary: '#FB923C', glow: '#F472B6' },
  { id: 'obsidian_gold', name: 'Obsidian Gold', bgTop: '#191612', bgMid: '#100E0C', bgBottom: '#070605', surface: '#221E18', surfaceBorder: '#453D31', accent: '#EAB308', accentSecondary: '#FDE047', glow: '#F59E0B' },
  { id: 'plasma_magenta', name: 'Plasma Magenta', bgTop: '#290822', bgMid: '#1B0516', bgBottom: '#0E020B', surface: '#330C2B', surfaceBorder: '#611A52', accent: '#EC4899', accentSecondary: '#A855F7', glow: '#F43F5E' },
  { id: 'slate_frost', name: 'Slate Frost', bgTop: '#111827', bgMid: '#0B101A', bgBottom: '#05080D', surface: '#182235', surfaceBorder: '#334155', accent: '#94A3B8', accentSecondary: '#38BDF8', glow: '#64748B' },
  { id: 'amber_honey', name: 'Amber Honey', bgTop: '#261705', bgMid: '#190F03', bgBottom: '#0D0801', surface: '#301D08', surfaceBorder: '#5C3912', accent: '#F59E0B', accentSecondary: '#FF6A1A', glow: '#FBBF24' },
  { id: 'crimson_eclipse', name: 'Crimson Eclipse', bgTop: '#200505', bgMid: '#140303', bgBottom: '#080101', surface: '#290909', surfaceBorder: '#521414', accent: '#FF3333', accentSecondary: '#FF6A1A', glow: '#E11D48' },
  { id: 'teal_lagoon', name: 'Teal Lagoon', bgTop: '#072226', bgMid: '#041619', bgBottom: '#020B0D', surface: '#0C2D32', surfaceBorder: '#19565E', accent: '#0EA5E9', accentSecondary: '#14B8A6', glow: '#06B6D4' },
  { id: 'orchid_glow', name: 'Orchid Glow', bgTop: '#210E2E', bgMid: '#15091F', bgBottom: '#0A0410', surface: '#2B133B', surfaceBorder: '#52276E', accent: '#C026D3', accentSecondary: '#F472B6', glow: '#D946EF' },
  { id: 'cinnamon_spice', name: 'Cinnamon Spice', bgTop: '#261009', bgMid: '#190A06', bgBottom: '#0D0503', surface: '#30160D', surfaceBorder: '#5E2C1B', accent: '#EA580C', accentSecondary: '#F97316', glow: '#FF5A1F' },
  { id: 'starlight_blue', name: 'Starlight Blue', bgTop: '#0A1229', bgMid: '#060C1C', bgBottom: '#03060F', surface: '#101B3A', surfaceBorder: '#223770', accent: '#0284C7', accentSecondary: '#38BDF8', glow: '#0EA5E9' },
  { id: 'jade_temple', name: 'Jade Temple', bgTop: '#08241C', bgMid: '#051712', bgBottom: '#020C09', surface: '#0D2E25', surfaceBorder: '#1B5947', accent: '#059669', accentSecondary: '#34D399', glow: '#10B981' },
  { id: 'berry_crush', name: 'Berry Crush', bgTop: '#2A0B1E', bgMid: '#1C0714', bgBottom: '#0E030A', surface: '#361027', surfaceBorder: '#66224B', accent: '#F43F5E', accentSecondary: '#D946EF', glow: '#EC4899' },
  { id: 'aurora_borealis', name: 'Aurora Borealis', bgTop: '#071F24', bgMid: '#0B1426', bgBottom: '#040712', surface: '#102533', surfaceBorder: '#1F475E', accent: '#22D3EE', accentSecondary: '#A855F7', glow: '#34D399' },
];

export const ZOYA_PERMISSIONS: PermissionSpec[] = [
  { id: 'mic', title: 'Microphone', subtitle: 'Aapki awaaz sunne ke liye', browserApi: 'microphone' },
  { id: 'notifications', title: 'Notifications', subtitle: 'Reminders aur alarm ke liye', browserApi: 'notifications' },
  { id: 'contacts_call_sms', title: 'Contacts, Call & SMS', subtitle: 'Naam se call/WhatsApp, SMS' },
  { id: 'camera', title: 'Camera', subtitle: 'Live camera: Zoya dekhti hai', browserApi: 'camera' },
  { id: 'bluetooth', title: 'Bluetooth (nearby devices)', subtitle: 'Bluetooth on/off khud' },
  { id: 'accessibility', title: 'Zoya Touch Control (Accessibility)', subtitle: 'Isse Zoya aapke bolne par screen pe tap / type kar payegi' },
  { id: 'notification_access', title: 'Notification access', subtitle: 'Auto reply, edge lighting' },
  { id: 'overlay', title: 'Display over other apps', subtitle: 'Floating orb, edge lighting' },
  { id: 'battery', title: 'Battery: unrestricted', subtitle: 'Hey Zoya hamesha on' },
  { id: 'alarms', title: 'Alarms & reminders', subtitle: 'Theek waqt par reminder' },
  { id: 'full_screen_alarm', title: 'Full-screen alarm', subtitle: 'Touch Guard lock screen par' },
  { id: 'write_settings', title: 'Modify system settings', subtitle: 'Voice se brightness' },
  { id: 'media_storage', title: 'Storage / Downloaded Music', subtitle: 'Vidmate downloaded gaane search & play' },
  { id: 'screen_scanner', title: 'Screen Dekhne Ki Permission', subtitle: 'Accessibility + Screen Capture (Zoya screen dekhegi)' },
  { id: 'touch_control', title: 'Zoya Touch Control', subtitle: 'Isse Zoya aapke bolne par screen pe tap / type kar payegi' },
  { id: 'device_admin', title: 'Device Admin (Phone Lock)', subtitle: 'Device Admin se Phone Lock karne ke liye' },
];

export const EDGE_COLOR_PRESETS = ['#FF2A6D', '#FF8A00', '#00E5FF', '#A855F7', '#22C55E', '#FFFFFF'];

export const DEFAULT_MEMORIES: MemoryFact[] = [
  { id: 'm1', fact: 'Naam: Suraj Boss', createdAt: Date.now() - 500000 },
  { id: 'm2', fact: 'Kaam: YouTuber + content creator', createdAt: Date.now() - 400000 },
  { id: 'm3', fact: 'Chai pasand hai, bina cheeni', createdAt: Date.now() - 300000 },
  { id: 'm4', fact: 'Favourite: romantic gaane', createdAt: Date.now() - 200000 },
  { id: 'm5', fact: 'Ammi ka number: Ammi', createdAt: Date.now() - 100000 },
  { id: 'm6', fact: 'Raat ko late sota hai', createdAt: Date.now() - 50000 },
];

export const DEFAULT_REMINDERS: ReminderItem[] = [
  { id: 'r1', title: 'Morning Briefing & Chai', timeText: '08:00 AM', enabled: true },
  { id: 'r2', title: 'Call Ammi', timeText: '06:30 PM', enabled: true },
  { id: 'r3', title: 'Upload video edit', timeText: '09:00 PM', enabled: false },
];

export const DEFAULT_AUTO_REPLIES: AutoReplyRule[] = [
  { appName: 'WhatsApp', enabled: true, template: 'Abhi busy hoon, Zoya ne note kar liya hai — thodi der mein call karta hoon.' },
  { appName: 'Telegram', enabled: true, template: 'Message mil gaya! Jaldi reply mil jayega.' },
  { appName: 'Instagram', enabled: false, template: 'Thanks for reaching out!' },
  { appName: 'SMS', enabled: true, template: 'Busy right now, will call back soon.' },
];

export const DEFAULT_INITIAL_CHAT_MESSAGES = [
  {
    id: 'init_u_1',
    isUser: true,
    text: 'Hello Zoya',
    timestamp: Date.now() - 120000,
    moodName: 'Bestie',
  },
  {
    id: 'init_a_1',
    isUser: false,
    text: 'Namaste Boss! Main Zoya hoon, bolo aaj kya help karu?',
    timestamp: Date.now() - 115000,
    moodName: 'Bestie',
    actionBadge: null,
  },
];

export const ZOYA_GEMINI_VOICES = [
  { id: 'Achernar', label: 'Achernar (Default)', desc: 'Soft, gentle, warm & affectionate female' },
  { id: 'Aoede', label: 'Aoede', desc: 'Sweet, melodic & expressive female' },
  { id: 'Leda', label: 'Leda', desc: 'Calm, youthful & tender female' },
  { id: 'Kore', label: 'Kore', desc: 'Clear, friendly & balanced female' },
  { id: 'Zephyr', label: 'Zephyr', desc: 'Breezy, bright & cheerful female' },
  { id: 'Sulafat', label: 'Sulafat', desc: 'Warm, soothing & comforting female' },
  { id: 'Vindemiatrix', label: 'Vindemiatrix', desc: 'Gentle, poised & serene female' },
] as const;

export const ZOYA_VOICE_PERSONALITIES = [
  'Soft and Gentle',
  'Sweet and Caring',
  'Calm Bestie',
  'Warm Companion',
] as const;

export const ZOYA_VOICE_TONES = [
  'Sweet, warm, calm and friendly',
  'Tender, affectionate and soothing',
  'Gentle, smiling and lighthearted',
  'Peaceful, soft-spoken and reassuring',
] as const;

export const DEFAULT_PERSISTENT_STATE: ZoyaPersistentSettings = {
  userName: 'Suraj Boss',
  assistantName: 'Zoya',
  selectedThemeId: 'obsidian_ember',
  selectedAvatarId: 'zoya_classic',
  selectedMoodId: 'bestie',
  selectedLanguage: 'Hindi',
  alwaysListeningEnabled: true,
  wakeWordEnabled: true,
  fastMode: true,
  selectedModel: 'free-local-brain',
  cuteVoiceEnabled: true,
  systemVoiceHindiEnabled: false,
  naturalPauseEnabled: true,
  geminiTtsEnabled: false,
  geminiVoiceName: 'Achernar',
  preferredTtsVoiceName: '',
  voicePersonality: 'Soft and Gentle',
  voiceTone: 'Sweet, warm, calm and friendly',
  speechRate: 0.9,
  speechPitch: 1.08,
  orb3DEnabled: true,
  floatingOrbOverlay: true,
  edgeLightingEnabled: true,
  edgeStyle: 'Neon',
  edgeColorHex: '#A855F7',
  edgeSpeed: 0.75,
  edgeThickness: 0.65,
  callAssistantEnabled: true,
  callAutoAnswerSpeaker: false,
  goodMorningEnabled: true,
  messageAnnouncerEnabled: true,
  batteryVoiceEnabled: true,
  batteryTargetLevels: [],
  autoCareEnabled: true,
  autoCareReminderEnabled: true,
  autoCareNight11PmEnabled: true,
  autoCareScreenAutoOffEnabled: true,
  autoCareThresholdMinutes: 45,
  screenPermissionEnabled: false,
  touchControlEnabled: false,
  voiceLockEnabled: false,
  voiceLockPin: '4747',
  voiceLockSecretWord: 'Khul ja Zoya',
  isHiddenMode: false,
  offlineModeDemo: false,
  lockedApps: [],
  chatMessages: DEFAULT_INITIAL_CHAT_MESSAGES,
  memories: DEFAULT_MEMORIES,
  reminders: DEFAULT_REMINDERS,
  intruderLogs: [],
  autoReplyRules: DEFAULT_AUTO_REPLIES,
  permissionGrantedMap: {
    contacts_call_sms: true,
    bluetooth: true,
    accessibility: true,
    notification_access: true,
    overlay: true,
    battery: true,
    alarms: true,
    full_screen_alarm: true,
    write_settings: true,
    media_storage: true,
    screen_scanner: false,
    touch_control: false,
    device_admin: true,
  },
  hardwareState: {
    wifiEnabled: true,
    bluetoothEnabled: false,
    torchEnabled: false,
    soundOn: true,
    darkMode: true,
    autoRotate: false,
    brightness: 0.82,
  },
};

export function getThemeById(id: string): ZoyaTheme {
  return ZOYA_THEMES.find((t) => t.id === id) ?? ZOYA_THEMES[0];
}

export function getAvatarById(id: string): ZoyaAvatar {
  return ZOYA_AVATARS.find((a) => a.id === id) ?? ZOYA_AVATARS[0];
}

export function getMoodById(id: string): ZoyaMood {
  return ZOYA_MOODS.find((m) => m.id === id) ?? ZOYA_MOODS[1];
}
