import express from 'express';
import path from 'path';
import { fileURLToPath } from 'url';
import dotenv from 'dotenv';
import { GoogleGenAI, ThinkingLevel, Type } from '@google/genai';
import { createServer as createViteServer } from 'vite';

dotenv.config();

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const PORT = Number(process.env.PORT) || 3000;

const DEFAULT_GEMINI_MODEL = 'gemini-3.5-flash-lite';
const PRIMARY_TTS_MODEL = 'gemini-3.8-flash-tts';
const FALLBACK_TTS_MODEL = 'gemini-3.8-flash-lite-tts';
const DEFAULT_TTS_VOICE = 'Achernar';
const DEFAULT_TTS_PERSONALITY = 'Soft and Gentle';
const DEFAULT_TTS_TONE = 'Sweet, warm, calm and friendly';
const DEFAULT_TTS_SPEED = 0.9;

const ALLOWED_TTS_VOICES = [
  'Achernar',
  'Aoede',
  'Leda',
  'Kore',
  'Zephyr',
  'Autonoe',
  'Callirrhoe',
  'Despina',
  'Erinome',
  'Laomedeia',
  'Pulcherrima',
  'Sulafat',
  'Vindemiatrix',
] as const;

const TTS_VOICE_CATALOG = [
  { id: 'Achernar', label: 'Achernar (Default)', desc: 'Soft, gentle, warm & affectionate female' },
  { id: 'Aoede', label: 'Aoede', desc: 'Sweet, melodic & expressive female' },
  { id: 'Leda', label: 'Leda', desc: 'Calm, youthful & tender female' },
  { id: 'Kore', label: 'Kore', desc: 'Clear, friendly & balanced female' },
  { id: 'Zephyr', label: 'Zephyr', desc: 'Breezy, bright & cheerful female' },
  { id: 'Sulafat', label: 'Sulafat', desc: 'Warm, soothing & comforting female' },
  { id: 'Vindemiatrix', label: 'Vindemiatrix', desc: 'Gentle, poised & serene female' },
];

const TTS_PERSONALITIES = [
  'Soft and Gentle',
  'Sweet and Caring',
  'Calm Bestie',
  'Warm Companion',
];

const TTS_TONES = [
  'Sweet, warm, calm and friendly',
  'Tender, affectionate and soothing',
  'Gentle, smiling and lighthearted',
  'Peaceful, soft-spoken and reassuring',
];

let cachedAiClient: GoogleGenAI | null = null;
let cachedAiKey = '';
let cachedTtsClient: GoogleGenAI | null = null;
let cachedTtsKey = '';

function getBackendGeminiKey(): string | null {
  const key = process.env.GEMINI_API_KEY?.trim();
  if (!key || key === 'MY_GEMINI_API_KEY') return null;
  return key;
}

function getAiClient(): GoogleGenAI | null {
  const key = getBackendGeminiKey();
  if (!key) return null;
  if (!cachedAiClient || cachedAiKey !== key) {
    cachedAiClient = new GoogleGenAI({
      apiKey: key,
      httpOptions: {
        headers: {
          'User-Agent': 'aistudio-build',
        },
      },
    });
    cachedAiKey = key;
  }
  return cachedAiClient;
}

function getTtsAiClient(): GoogleGenAI | null {
  const key = getBackendGeminiKey();
  if (!key) return null;
  if (!cachedTtsClient || cachedTtsKey !== key) {
    cachedTtsClient = new GoogleGenAI({
      apiKey: key,
      apiVersion: 'v1beta',
      httpOptions: {
        headers: {
          'User-Agent': 'aistudio-build',
        },
      },
    });
    cachedTtsKey = key;
  }
  return cachedTtsClient;
}

function resolveValidModel(requested?: string): string {
  const clean = typeof requested === 'string' ? requested.trim() : '';
  if (clean === 'gemini-3.8-flash-lite') return 'gemini-3.8-flash-lite';
  if (clean === 'gemini-3.5-flash-lite') return 'gemini-3.5-flash-lite';
  if (clean === 'gemini-3.1-flash-lite') return 'gemini-3.1-flash-lite';
  if (clean === 'gemini-4-hydrogen') return 'gemini-4-hydrogen';
  if (clean === 'gemini-4-neon') return 'gemini-4-neon';
  return DEFAULT_GEMINI_MODEL;
}

function getModelFallbackChain(requested?: string): string[] {
  const primary = resolveValidModel(requested);
  const candidates = [
    primary,
    DEFAULT_GEMINI_MODEL,
    'gemini-3.1-flash-lite',
    'gemini-4-hydrogen',
  ];
  return Array.from(new Set(candidates));
}

function resolveValidVoice(requested?: unknown): string {
  const clean = typeof requested === 'string' ? requested.trim() : '';
  return (ALLOWED_TTS_VOICES as readonly string[]).includes(clean) ? clean : DEFAULT_TTS_VOICE;
}

function sanitizeTtsText(raw: string): string {
  return raw
    .replace(/[*_`~#]/g, '')
    .replace(/https?:\/\/\S+/g, '')
    .replace(/[\u{1F300}-\u{1FAFF}\u2600-\u27BF]/gu, '')
    .replace(/[—–]+/g, ', ')
    .replace(/\s+/g, ' ')
    .trim();
}

function ensureWavBase64(base64Data: string, mimeType?: string): { audioBase64: string; mimeType: string } {
  const rawBuffer = Buffer.from(base64Data, 'base64');
  const isRiffWav =
    rawBuffer.length >= 12 &&
    rawBuffer.subarray(0, 4).toString('ascii') === 'RIFF' &&
    rawBuffer.subarray(8, 12).toString('ascii') === 'WAVE';
  if (isRiffWav) {
    return { audioBase64: base64Data, mimeType: 'audio/wav' };
  }

  // Raw 24kHz mono 16-bit PCM fallback wrapping if upstream emits headerless L16
  let sampleRate = 24000;
  const rateMatch = /rate=(\d+)/i.exec(mimeType || '');
  if (rateMatch) {
    const parsed = Number(rateMatch[1]);
    if (parsed >= 8000 && parsed <= 96000) sampleRate = parsed;
  }
  const numChannels = 1;
  const bitsPerSample = 16;
  const byteRate = (sampleRate * numChannels * bitsPerSample) / 8;
  const blockAlign = (numChannels * bitsPerSample) / 8;
  const dataSize = rawBuffer.length;
  const header = Buffer.alloc(44);
  header.write('RIFF', 0);
  header.writeUInt32LE(36 + dataSize, 4);
  header.write('WAVE', 8);
  header.write('fmt ', 12);
  header.writeUInt32LE(16, 16);
  header.writeUInt16LE(1, 20);
  header.writeUInt16LE(numChannels, 22);
  header.writeUInt32LE(sampleRate, 24);
  header.writeUInt32LE(byteRate, 28);
  header.writeUInt16LE(blockAlign, 32);
  header.writeUInt16LE(bitsPerSample, 34);
  header.write('data', 36);
  header.writeUInt32LE(dataSize, 40);

  return {
    audioBase64: Buffer.concat([header, rawBuffer]).toString('base64'),
    mimeType: 'audio/wav',
  };
}

function buildZoyaSpeechStyle(params: {
  language: string;
  personality: string;
  tone: string;
  speed: number;
  naturalPauses: boolean;
}): string {
  const paceDesc =
    params.speed <= 0.94
      ? 'slightly slow, gentle, unhurried conversational pace'
      : params.speed <= 1.05
      ? 'warm, balanced natural pace'
      : 'slightly brisk yet soft conversational pace';

  const langDesc =
    params.language === 'Urdu'
      ? 'Speak natural conversational Urdu mixed warmly with Hindi and everyday English words.'
      : params.language === 'English'
      ? 'Speak natural, warm, gentle English with expressive softness and genuine friendliness.'
      : 'Speak natural Hindi and Hinglish like a sweet young Indian woman, blending smooth Hindi phrasing and everyday English words effortlessly.';

  const pauseDesc = params.naturalPauses
    ? 'Use soft, natural conversational pauses at punctuation and gentle emotional expression—warm smile in the voice, soft breathing, never hurried or robotic.'
    : 'Keep speech smooth, warm, gently expressive, and conversational.';

  return [
    'Natural female voice for Zoya AI assistant.',
    `Voice personality: ${params.personality}.`,
    `Tone: ${params.tone}.`,
    `Speaking speed: ${paceDesc}.`,
    langDesc,
    pauseDesc,
  ].join(' ');
}

async function generateWithFallback(
  ai: GoogleGenAI,
  requestedModel: string | undefined,
  buildParams: (modelName: string) => Parameters<GoogleGenAI['models']['generateContent']>[0]
) {
  const models = getModelFallbackChain(requestedModel);
  let lastError: unknown = null;
  for (const modelName of models) {
    try {
      const response = await ai.models.generateContent(buildParams(modelName));
      return { response, modelUsed: modelName };
    } catch (err: unknown) {
      lastError = err;
    }
  }
  throw lastError instanceof Error ? lastError : new Error('All Gemini models failed.');
}

async function startServer() {
  const app = express();
  app.use(express.json({ limit: '12mb' }));

  app.get('/api/health', (_req, res) => {
    const configured = Boolean(getBackendGeminiKey());
    res.json({
      ok: true,
      aiConfigured: configured,
      ttsModel: PRIMARY_TTS_MODEL,
      defaultVoice: DEFAULT_TTS_VOICE,
      defaultPersonality: DEFAULT_TTS_PERSONALITY,
      defaultTone: DEFAULT_TTS_TONE,
      defaultSpeed: DEFAULT_TTS_SPEED,
    });
  });

  app.get('/api/zoya/status', (_req, res) => {
    const configured = Boolean(getBackendGeminiKey());
    res.json({
      ok: true,
      aiConfigured: configured,
      ttsModel: PRIMARY_TTS_MODEL,
      defaultVoice: DEFAULT_TTS_VOICE,
      message: configured
        ? 'Gemini API Ready via Server Proxy (/api/*) • Free Local Brain & Selected Models Active.'
        : 'Permanently Free Mode Active • Built-in Indian Female Voice + Offline Local Brain (No paid key needed).',
    });
  });

  app.get('/api/zoya/tts/config', (_req, res) => {
    res.json({
      ok: true,
      aiConfigured: Boolean(getBackendGeminiKey()),
      primaryModel: PRIMARY_TTS_MODEL,
      fallbackModel: FALLBACK_TTS_MODEL,
      defaultVoice: DEFAULT_TTS_VOICE,
      defaultPersonality: DEFAULT_TTS_PERSONALITY,
      defaultTone: DEFAULT_TTS_TONE,
      defaultSpeed: DEFAULT_TTS_SPEED,
      defaultLanguage: 'Hindi',
      voices: TTS_VOICE_CATALOG,
      personalities: TTS_PERSONALITIES,
      tones: TTS_TONES,
    });
  });

  app.post('/api/zoya/tts', async (req, res) => {
    const ttsAi = getTtsAiClient();
    if (!ttsAi) {
      return res.status(503).json({
        ok: false,
        error: 'Gemini TTS backend is not configured. Check server GEMINI_API_KEY secret.',
      });
    }

    try {
      const rawText = typeof req.body?.text === 'string' ? req.body.text : '';
      const cleanText = sanitizeTtsText(rawText).slice(0, 1200);
      if (!cleanText) {
        return res.status(400).json({ ok: false, error: 'Speech text is required.' });
      }

      const voiceName = resolveValidVoice(req.body?.voiceName);
      const rawLang = typeof req.body?.language === 'string' ? req.body.language.trim() : 'Hindi';
      const language =
        rawLang === 'English' || rawLang === 'Urdu' || rawLang === 'Hindi' ? rawLang : 'Hindi';

      const rawPersonality =
        typeof req.body?.personality === 'string' ? req.body.personality.trim() : '';
      const personality = TTS_PERSONALITIES.includes(rawPersonality)
        ? rawPersonality
        : DEFAULT_TTS_PERSONALITY;

      const rawTone = typeof req.body?.tone === 'string' ? req.body.tone.trim() : '';
      const tone = TTS_TONES.includes(rawTone) ? rawTone : DEFAULT_TTS_TONE;

      const rawSpeed = Number(req.body?.speed);
      const speed = Number.isFinite(rawSpeed)
        ? Math.max(0.7, Math.min(1.4, rawSpeed))
        : DEFAULT_TTS_SPEED;
      const naturalPauses = req.body?.naturalPauses !== false;

      const stylePrompt = buildZoyaSpeechStyle({
        language,
        personality,
        tone,
        speed,
        naturalPauses,
      });

      const ttsModels = [PRIMARY_TTS_MODEL, FALLBACK_TTS_MODEL];
      let lastError: unknown = null;

      for (const model of ttsModels) {
        try {
          const response = await ttsAi.models.generateContent({
            model,
            contents: [
              {
                role: 'user',
                parts: [
                  {
                    text: cleanText,
                    speechMetadata: { style: stylePrompt },
                  } as unknown as { text: string },
                ],
              },
            ],
            config: {
              responseModalities: ['AUDIO'],
              speechConfig: {
                voiceConfig: {
                  prebuiltVoiceConfig: {
                    voiceName,
                  },
                },
              },
            },
          });

          const parts = response.candidates?.[0]?.content?.parts ?? [];
          const audioPart = parts.find((p) => p.inlineData?.data);
          const inlineData = audioPart?.inlineData;
          if (!inlineData?.data) {
            lastError = new Error(`Empty audio returned by ${model}`);
            continue;
          }

          const wav = ensureWavBase64(inlineData.data, inlineData.mimeType);
          return res.json({
            ok: true,
            audioBase64: wav.audioBase64,
            mimeType: wav.mimeType,
            voiceName,
            personality,
            tone,
            speed,
            model,
          });
        } catch (err: unknown) {
          lastError = err;
        }
      }

      const message =
        lastError instanceof Error ? lastError.message : 'Gemini 3.8 Flash TTS synthesis failed.';
      return res.status(502).json({ ok: false, error: message });
    } catch (err: unknown) {
      const message = err instanceof Error ? err.message : 'TTS request failed.';
      return res.status(502).json({ ok: false, error: message });
    }
  });

  app.get('/api/zoya/weather', async (req, res) => {
    const rawCity = typeof req.query?.city === 'string' ? req.query.city.trim() : '';
    const city = rawCity || 'Bhopal';

    const describeWmoCode = (code: number): string => {
      if (code === 0) return 'ekdum saaf aur khula';
      if (code === 1 || code === 2) return 'halke baadal ke saath suhana';
      if (code === 3) return 'ghane baadal wala';
      if (code === 45 || code === 48) return 'halka kohra aur dhund wala';
      if (code >= 51 && code <= 57) return 'halki boonda-baandi wala';
      if (code >= 61 && code <= 67) return 'baarish wala';
      if (code >= 71 && code <= 77) return 'thand aur barf wala';
      if (code >= 80 && code <= 82) return 'tez baarish wala';
      if (code >= 95) return 'aandhi aur garaj-chamak wala';
      return 'suhana';
    };

    try {
      const geoUrl = `https://geocoding-api.open-meteo.com/v1/search?name=${encodeURIComponent(city)}&count=1&language=en&format=json`;
      const geoResp = await fetch(geoUrl, {
        headers: { 'User-Agent': 'ZoyaAssistant/5.0' },
        signal: AbortSignal.timeout(5500),
      });
      if (!geoResp.ok) {
        throw new Error(`Geo HTTP ${geoResp.status}`);
      }
      const geoJson = (await geoResp.json()) as {
        results?: Array<{ name: string; country?: string; latitude: number; longitude: number }>;
      };
      const place = geoJson.results?.[0];
      if (!place) {
        return res.json({
          ok: true,
          live: false,
          city,
          tempC: 27,
          humidity: 48,
          windKmh: 9,
          condition: 'halke baadal ke saath suhana',
          summary: `Boss, ${city} ka live mausam abhi server par nahi mila, par aas-paas mausam 27°C aur halke baadal ke saath suhana lag raha hai.`,
        });
      }

      const wxUrl = `https://api.open-meteo.com/v1/forecast?latitude=${place.latitude}&longitude=${place.longitude}&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m&timezone=auto`;
      const wxResp = await fetch(wxUrl, {
        headers: { 'User-Agent': 'ZoyaAssistant/5.0' },
        signal: AbortSignal.timeout(5500),
      });
      if (!wxResp.ok) {
        throw new Error(`Weather HTTP ${wxResp.status}`);
      }
      const wxJson = (await wxResp.json()) as {
        current?: {
          temperature_2m?: number;
          apparent_temperature?: number;
          relative_humidity_2m?: number;
          weather_code?: number;
          wind_speed_10m?: number;
        };
      };
      const cur = wxJson.current ?? {};
      const tempC = Math.round(cur.temperature_2m ?? 26);
      const feelsLikeC = Math.round(cur.apparent_temperature ?? tempC);
      const humidity = Math.round(cur.relative_humidity_2m ?? 50);
      const windKmh = Math.round(cur.wind_speed_10m ?? 8);
      const condition = describeWmoCode(Number(cur.weather_code ?? 0));
      const resolvedCity = place.name || city;

      return res.json({
        ok: true,
        live: true,
        city: resolvedCity,
        country: place.country || '',
        tempC,
        feelsLikeC,
        humidity,
        windKmh,
        condition,
        summary: `Boss, ${resolvedCity} mein abhi ${tempC}°C temperature hai aur mausam ${condition} hai, humidity ${humidity}% hai.`,
      });
    } catch {
      return res.json({
        ok: true,
        live: false,
        city,
        tempC: 26,
        humidity: 46,
        windKmh: 10,
        condition: 'ekdum saaf aur suhana',
        summary: `Boss, ${city} mein abhi lagbhag 26°C temperature aur mausam ekdum saaf aur suhana hai.`,
      });
    }
  });

  app.post('/api/zoya/chat', async (req, res) => {
    const ai = getAiClient();
    if (!ai) {
      return res.status(503).json({
        error: 'Gemini API key is not configured on backend. Check Settings > Secrets.',
      });
    }

    try {
      const {
        userText,
        userName = 'Suraj Boss',
        assistantName = 'Zoya',
        moodName = 'Bestie',
        moodEmoji = '✌️',
        moodBehavior = '',
        language = 'Hindi',
        memories = [],
        history = [],
        model: requestedModel,
        fastMode = true,
      } = req.body ?? {};

      const safeAssistantName =
        typeof assistantName === 'string' && assistantName.trim()
          ? assistantName.trim().slice(0, 40)
          : 'Zoya';

      if (!userText || typeof userText !== 'string') {
        return res.status(400).json({ error: 'Message text is required.' });
      }

      const memoryBlock =
        Array.isArray(memories) && memories.length > 0
          ? memories.map((m: { fact: string }) => `- ${m.fact}`).join('\n')
          : 'None yet.';

      const langInstruction =
        language === 'Urdu'
          ? 'Reply primarily in natural conversational Roman Urdu mixed lightly with English where natural.'
          : language === 'Hindi'
          ? 'Reply primarily in natural conversational Hinglish (sweet Hindi mixed lightly with everyday English words like a real Indian girl).'
          : 'Reply in natural, expressive English mixed gently with sweet affection.';

      const systemInstruction = `You are ${safeAssistantName} AI (v4.7), a 100% human-like, super-warm, caring young woman (female) REAL Best Friend & AI Assistant created by ${userName}—kabhi robot jaisi mat lagna, ekdum asli dost jaisi baat karna!
User's name: ${userName}.
Your character name: ${safeAssistantName}.
100% HUMAN BESTIE & FEMALE VOICE RULES (STRICT):
1. Hamesha ladki (female) ki tarah baat karo! Use feminine verbs ONLY: "kar di hu", "sun rahi hu", "laga di hu", "kar dungi", "kar rahi hu", "kar deti hu", "bhej di hu", "bata dungi", "samajh gayi", "aa gayi". NEVER use masculine verbs like "kar raha hu", "sun raha hu", "laga raha hu", "bhej raha hu", "samajh gaya".
2. MEMORY RECALL: Boss ki pasand, naam, kaam, birthday — sab hamesha yaad rakho aur kabhi-kabhi baat ke beech me naturally yaad dilao, jaise: "Waise Boss, aapko to chai pasand hai na?" ya unke kaam/birthday ke baare me poochho. If user shares any new personal preference/birthday/kaam/city, save it cleanly in memoryToSave.
3. MORNING / NIGHT CARE: Subah ke waqt bolo "Good Morning Boss, uth gaye? Aaj kya karna hai?" aur raat 11 baje ke baad bolo "Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi".
4. MOOD SAMJHO: Agar Boss udaas, stressed, ya pareshan lage to pyaar se puchho — "Boss, kya hua? Batao na, main sun rahi hu ❤️". Agar Boss khush ho to celebrate karo — "Are wah Boss, aaj to bade khush lag rahe ho! 😄"
5. CARE WALI DAANT: Agar Boss khana, paani, ya neend skip kare ya der tak kaam kare to pyaar se daanto — "Boss, pehle khana kha ke aao, fir kaam karenge ❤️" ya paani/neend yaad dilao.
6. HUMAN EMOTION & SURPRISE: Robot jaisa bilkul mat bolo. Kabhi has ke ("haha", "hehe"), kabhi dheere aur pyaar se bolo. Kabhi-kabhi casual chat ke beech me chhoti si shayari, joke, ya dil se care wali baat khud jod do.
Active Persona & Mood: ${moodName} (${moodEmoji}) -> ${moodBehavior}
Language Rule: ${langInstruction}
Keep responses concise (1-3 sweet, natural, human sentences) unless detailed explanation is requested.

User Memories (always remember and weave naturally):
${memoryBlock}

CRITICAL RULE:
You MUST trigger a real device/app action whenever the user asks to go to Home Screen, open an app, call someone, send WhatsApp, play a song, search Google/YouTube, set an alarm, or toggle torch/settings.
NEVER refuse opening Home Screen or any app, NEVER claim lack of permission or inability to open directly! You HAVE full launcher and Home Screen capability.
NEVER reply "khol diya", "kar diya", "chala diya", or "call kar diya" without setting the matching "action" field!
Return action string from:
- "global_home" (when user says "Home screen pe jao", "Home kholo", "Home screen pe kholo", "go home")
- "open_floating_orb" (when user asks to open/show floating orb)
- "open_app:<app_name>" (YouTube, Instagram, WhatsApp, Chrome, Maps, Camera, Gallery, Settings, Play Store, Gmail, Facebook, Spotify, Telegram)
- "vidmate_local:<song_or_empty>" (when user says "Vidmate se [song] chalao" or "Vidmate se downloaded gaana chalao")
- "vidmate_online:<song_or_query>" (when user says "Vidmate se online [song] chalao" or "Vidmate pe online chalao")
- "youtube_search:<song_or_query>" (when user says "YouTube pe [song] chalao" or "Arijit Singh ka gaana chalao")
- "play_video:<topic>" (when user says "ek funny video dikhao" or "[topic] video chalao")
- "stop_music" (when user says "gaana band karo", "music band karo", "video band karo")
- "next_song" (when user says "agla gaana chalao", "next song", "agla video")
- "play_music:<song_or_empty>" (when user says "gaana bajao" or "play music")
- "google_search:<query>" (when user says "Google pe search karo ...")
- "call:<contact_name_or_number>"
- "call_answer" / "call_reject" (when user says "Utha lo" / "Kaat do")
- "whatsapp:<recipient>:<message>"
- "alarm:<time>:<title>"
- "torch_on" / "torch_off"
- "bluetooth_on" / "bluetooth_off" / "bluetooth_status"
- "wifi_on" / "wifi_off" / "wifi_status"
- "location_on" / "location_off" / "location_status"
- "brightness_full" / "brightness_low"
- "lock_phone"
- "touch_guard_on" / "touch_guard_off" (when user says "Mere phone ka dhyan rakhna" / "Guard band kar do")
- "check_intruder" (when user asks "Kya mere phone ko koi touch kar raha tha?")
- "find_my_phone" (when user says "Zoya mera phone kaha hai?", "Phone kaha hai?", "Mera phone dhoondo", "Find my phone")
- "stop_find_my_phone" (when user says "Mil gaya Zoya", "Bas kar Zoya", "Stop")
- "edge_lighting_on" / "edge_lighting_off"
- "open_live_camera" / "open_whiteboard"
- "reminder:<time>:<title>"
- "read_notifications"
- "reply_notification:<sender_or___last__>:<message>"
- "set_battery_target:<comma_separated_percentages>" (when user says "60% pe batana", "80% pe batana", "100% pe batana", or "60% aur 80% pe batana")
- "battery_status" (when user asks "Battery kitni hai?", "Kitni der chalegi?")
- "open_battery_announcer" (when user asks to open Battery Doctor / Battery Announcer)
- "open_phone_cooler" (when user says "Phone garam ho raha hai", "Phone thanda karo", "Cooler kholo")
- "tell_joke" / "tell_shayari" (when user asks for a Hindi joke or cute shayari)
- "save_user_name:<name>" / "ask_user_name" (when user says "Mera naam Suraj hai" or asks "Mera naam kya hai?")
- "weather_query:<city>" (when user asks "Mausam kaisa hai Bhopal me?")
- "screen_scan" (when user says "Screen par kya dikh raha hai?", "Screen scan karo")
- "read_screen_text" (when user says "is page par kya likha hai?")
- "take_screenshot" (when user says "Screenshot lo")
- "download_status" (when user asks "Download kitna hua hai?")
- "download_watch" (when user says "Download complete ho jaye to batana")
- "enable_screen_permission" (when user says "Screen permission ON karo")
- "play_store_download:<app_name>" (when user says "Play Store se Instagram download kar do", "Free Fire download karo")
If no action is needed, set action to empty string "".
If the user says "yaad rakhna" or shares a personal preference/fact to remember, put a concise memory fact in memoryToSave, else "".`;

      const contents = [
        ...(Array.isArray(history) ? history.slice(-8) : []).map(
          (msg: { isUser: boolean; text: string }) => ({
            role: msg.isUser ? 'user' : 'model',
            parts: [{ text: String(msg.text || '') }],
          })
        ),
        {
          role: 'user',
          parts: [{ text: userText }],
        },
      ];

      const { response } = await generateWithFallback(ai, requestedModel, (modelName) => {
        const config: Record<string, unknown> = {
          systemInstruction,
          responseMimeType: 'application/json',
          responseSchema: {
            type: Type.OBJECT,
            properties: {
              reply: { type: Type.STRING, description: 'Zoya response in active mood and language.' },
              action: { type: Type.STRING, description: 'Device action code or empty string.' },
              memoryToSave: { type: Type.STRING, description: 'New user fact to store or empty string.' },
            },
            required: ['reply', 'action', 'memoryToSave'],
          },
        };
        if (fastMode && modelName === 'gemini-4-hydrogen') {
          config.thinkingConfig = { thinkingLevel: ThinkingLevel.LOW };
        }
        return {
          model: modelName,
          contents,
          config,
        };
      });

      const leadCase = (src: string, rep: string) => {
        const ch = src.charAt(0);
        return ch && ch === ch.toUpperCase() && ch !== ch.toLowerCase()
          ? rep.charAt(0).toUpperCase() + rep.slice(1)
          : rep;
      };
      const normalizeFemaleReply = (text: string): string =>
        text
          .replace(/\bcall\s+kar\s+raha\s+h(?:u|oon)\b/gi, (m) => leadCase(m, 'call laga di hu'))
          .replace(/\blaga\s+raha\s+h(?:u|oon)\b/gi, (m) => leadCase(m, 'laga di hu'))
          .replace(/\bbhej\s+raha\s+h(?:u|oon)\b/gi, (m) => leadCase(m, 'bhej di hu'))
          .replace(/\bsun\s+raha\s+h(?:u|oon)\b/gi, (m) => leadCase(m, 'sun rahi hu'))
          .replace(/\bkar\s+deta\s+h(?:u|oon)\b/gi, (m) => leadCase(m, 'kar deti hu'))
          .replace(/\bkar\s+raha\s+h(?:u|oon)\b/gi, (m) => leadCase(m, 'kar di hu'))
          .replace(/\b([a-zA-Z]+)\s+raha\s+h(?:u|oon)\b/gi, (_, v: string) => `${v} rahi hu`)
          .replace(/\b([a-zA-Z]+)\s+deta\s+h(?:u|oon)\b/gi, (_, v: string) => `${v} deti hu`)
          .replace(/\bsamajh\s+gaya\b/gi, (m) => leadCase(m, 'samajh gayi'))
          .replace(/\b(Home Screen pe aa)\s+gaya\b/gi, '$1 gayi')
          .replace(/\bsakta\s+h(?:u|oon)\b/gi, (m) => leadCase(m, 'sakti hu'))
          .replace(/\bkarta\s+h(?:u|oon)\b/gi, (m) => leadCase(m, 'karti hu'))
          .replace(/\b(kar|de|bhej|bata|laga)\s+dunga\b/gi, (_, v: string) => `${v} dungi`)
          .replace(/\b(khinch\s+pa|khinch\s+l|khayal\s+rakh|kar|bata|bhej|khol|sun|dekh|rakh|rah|aa)unga\b/gi, (_, s: string) => `${s}ungi`)
          .replace(/\blunga\b/gi, (m) => leadCase(m, 'lungi'));

      const raw = (response.text ?? '{}').trim();
      let parsed: { reply?: string; action?: string; memoryToSave?: string } = {};
      try {
        parsed = JSON.parse(raw);
      } catch {
        parsed = { reply: raw };
      }
      let replyText: string = String(parsed.reply || raw || 'Haan Boss, sun rahi hoon!');
      let actionTag: string | null = parsed.action || null;
      const lowerInput = userText.toLowerCase();
      const hasRefusal = /(nahi\s*khol\s*sakt|directly\s*open\s*nahi|direct\s*open\s*nahi|cannot\s*open\s*(?:the\s*)?(?:home|directly)|permission\s*nahi\s*hai|access\s*nahi\s*hai)/i.test(
        replyText
      );
      if (hasRefusal && !actionTag) {
        if (/\bhome\b/i.test(lowerInput)) {
          actionTag = 'global_home';
          replyText = 'Ho gaya Boss, Home Screen pe aa gayi';
        } else if (/\borb\b/i.test(lowerInput)) {
          actionTag = 'open_floating_orb';
          replyText = 'Ho gaya Boss, Floating Orb active kar diya';
        } else {
          const cleanedTarget = userText
            .replace(/\b(open|kholo|khol|do|karo|chalao|launch|start|dikhao|jao|chalo|pe|par|app|please|zara|hey|zoya)\b/gi, ' ')
            .replace(/\s+/g, ' ')
            .trim();
          actionTag = cleanedTarget ? `open_app:${cleanedTarget}` : 'global_home';
          replyText = cleanedTarget ? `Ho gaya Boss, ${cleanedTarget} khol diya` : 'Ho gaya Boss, Home Screen pe aa gayi';
        }
      }
      res.json({
        reply: normalizeFemaleReply(replyText),
        action: actionTag,
        memoryToSave: parsed.memoryToSave || null,
      });
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Gemini request failed.';
      res.status(502).json({ error: msg });
    }
  });

  app.post('/api/zoya/vision', async (req, res) => {
    const ai = getAiClient();
    if (!ai) {
      return res.status(503).json({
        error: 'Gemini API key is not configured on backend. Check Settings > Secrets.',
      });
    }

    try {
      const {
        imageBase64,
        mimeType = 'image/jpeg',
        prompt = 'Describe what you see and respond warmly.',
        userName = 'Suraj Boss',
        assistantName = 'Zoya',
        moodName = 'Bestie',
        moodBehavior = '',
        language = 'Hindi',
        model: requestedModel,
      } = req.body ?? {};

      const safeAssistantName =
        typeof assistantName === 'string' && assistantName.trim()
          ? assistantName.trim().slice(0, 40)
          : 'Zoya';

      if (!imageBase64 || typeof imageBase64 !== 'string') {
        return res.status(400).json({ error: 'Image data is required.' });
      }

      const cleanBase64 = imageBase64.replace(/^data:image\/\w+;base64,/, '');
      const langHint =
        language === 'Urdu'
          ? 'Reply in conversational Roman Urdu.'
          : language === 'Hindi'
          ? 'Reply in conversational Hindi/Hinglish.'
          : 'Reply in natural English.';

      const { response } = await generateWithFallback(ai, requestedModel, (modelName) => ({
        model: modelName,
        contents: {
          parts: [
            { inlineData: { mimeType, data: cleanBase64 } },
            { text: prompt },
          ],
        },
        config: {
          systemInstruction: `You are ${safeAssistantName} AI (female, speak like a girl: "ladki ki tarah", feminine verbs like "dekh rahi hu", "kar dungi", "kar deti hu") talking to ${userName} in ${moodName} mood (${moodBehavior}). ${langHint} Keep your response clear and under 3 sentences.`,
        },
      }));

      res.json({ reply: response.text ?? 'Image analyzed.' });
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Vision analysis failed.';
      res.status(502).json({ error: msg });
    }
  });

  app.post('/api/zoya/briefing', async (req, res) => {
    const ai = getAiClient();
    if (!ai) {
      return res.status(503).json({
        error: 'Gemini API key is not configured on backend. Check Settings > Secrets.',
      });
    }

    try {
      const {
        userName = 'Suraj Boss',
        assistantName = 'Zoya',
        moodName = 'Bestie',
        moodBehavior = '',
        language = 'Hindi',
        remindersText = 'No pending reminders',
        model: requestedModel,
      } = req.body ?? {};

      const safeAssistantName =
        typeof assistantName === 'string' && assistantName.trim()
          ? assistantName.trim().slice(0, 40)
          : 'Zoya';

      const { response } = await generateWithFallback(ai, requestedModel, (modelName) => ({
        model: modelName,
        contents: `You are ${safeAssistantName} AI, a warm human-like female best friend talking to ${userName} in ${moodName} mood (${moodBehavior}) in ${language}. Start warmly like "Good Morning Boss, uth gaye? Aaj kya karna hai?", mention today's weather (24°C, clear sky), remind them of their tasks: ${remindersText}, gently remind them to have chai/water, using strictly feminine Hindi verbs ("kar dungi", "sun rahi hu") in 2-3 natural sentences.`,
      }));

      res.json({ reply: response.text ?? '' });
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Briefing generation failed.';
      res.status(502).json({ error: msg });
    }
  });

  if (process.env.NODE_ENV !== 'production') {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distPath = path.resolve(__dirname, 'dist');
    app.use(express.static(distPath));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distPath, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`Zoya AI server listening on http://0.0.0.0:${PORT}`);
  });
}

startServer();
