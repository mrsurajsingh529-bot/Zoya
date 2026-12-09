import type { TalkLanguage } from '../data/zoyaTypes';

let activeRecognition: { stop: () => void; abort: () => void } | null = null;
let sirenCtx: AudioContext | null = null;
let sirenTimer: number | null = null;
let activeSpeechSession = 0;
let activePauseTimer: number | null = null;
let activeAudioEl: HTMLAudioElement | null = null;
let activeAudioObjectUrl: string | null = null;
let activeTtsAbort: AbortController | null = null;

function warmVoices() {
  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    window.speechSynthesis.getVoices();
  }
}

if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
  warmVoices();
  window.speechSynthesis.onvoiceschanged = warmVoices;
}

let lastWebWakeBeepMs = 0;

export function playWakeBeep() {
  if (typeof window === 'undefined') return;
  const now = Date.now();
  if (now - lastWebWakeBeepMs < 450) return;
  lastWebWakeBeepMs = now;
  try {
    const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const t0 = ctx.currentTime;

    const osc1 = ctx.createOscillator();
    const g1 = ctx.createGain();
    osc1.type = 'sine';
    osc1.frequency.setValueAtTime(520, t0);
    g1.gain.setValueAtTime(0.001, t0);
    g1.gain.exponentialRampToValueAtTime(0.16, t0 + 0.02);
    g1.gain.exponentialRampToValueAtTime(0.001, t0 + 0.085);
    osc1.connect(g1).connect(ctx.destination);
    osc1.start(t0);
    osc1.stop(t0 + 0.09);

    const osc2 = ctx.createOscillator();
    const g2 = ctx.createGain();
    osc2.type = 'sine';
    osc2.frequency.setValueAtTime(784, t0 + 0.1);
    g2.gain.setValueAtTime(0.001, t0 + 0.1);
    g2.gain.exponentialRampToValueAtTime(0.18, t0 + 0.12);
    g2.gain.exponentialRampToValueAtTime(0.001, t0 + 0.195);
    osc2.connect(g2).connect(ctx.destination);
    osc2.start(t0 + 0.1);
    osc2.stop(t0 + 0.21);

    window.setTimeout(() => {
      ctx.close().catch(() => {});
    }, 320);
  } catch {
    // ignore audio chime failures
  }
}

export function getCuteVoicePreset(language: TalkLanguage | 'hindi' | 'english' | 'urdu') {
  const key = language.toLowerCase();
  const langTag: 'hi-IN' | 'en-US' | 'ur-PK' =
    key === 'english' ? 'en-US' : key === 'urdu' ? 'ur-PK' : 'hi-IN';
  return {
    langTag,
    pitch: 1.08,
    rate: 0.9,
  };
}

export interface BrowserTtsVoiceOption {
  name: string;
  label: string;
  lang: string;
  localService: boolean;
  score: number;
}

function scoreBrowserIndianFemaleVoice(voice: SpeechSynthesisVoice, langTag: 'hi-IN' | 'en-US' | 'ur-PK'): number {
  const nameLower = voice.name.toLowerCase();
  const langLower = voice.lang.toLowerCase();
  let score = voice.localService ? 80 : 15;
  if (langTag === 'en-US') {
    if (langLower === 'en-in' || langLower.startsWith('en-in')) score += 120;
    else if (langLower.startsWith('en')) score += 70;
    else if (langLower.startsWith('hi')) score += 45;
  } else if (langTag === 'ur-PK') {
    if (langLower.startsWith('ur')) score += 120;
    else if (langLower.startsWith('hi')) score += 105;
    else if (langLower === 'en-in') score += 80;
  } else {
    if (langLower === 'hi-in' || langLower.startsWith('hi')) score += 140;
    else if (langLower === 'en-in' || langLower.startsWith('en-in')) score += 95;
    else if (langLower.startsWith('ur')) score += 70;
  }
  const isFemale = /(female|woman|lekha|heera|kalpana|swara|neerja|aditi|kajal|priya|google\s*हिन्दी|google\s*hindi|hia|hie|ena)/i.test(nameLower);
  const isMale = /\b(?:male|man|hemant|madhur|prabhat|rishi|neeraj)\b/i.test(nameLower);
  if (isFemale && !isMale) score += 95;
  if (isMale) score -= 180;
  return score;
}

export function listIndianFemaleBrowserVoices(language: TalkLanguage = 'Hindi'): BrowserTtsVoiceOption[] {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) return [];
  const voices = window.speechSynthesis.getVoices() || [];
  const preset = getCuteVoicePreset(language);
  return voices
    .filter((v) => /^(hi|ur|en)/i.test(v.lang))
    .map((v) => ({
      name: v.name,
      label: `${v.name} (${v.lang}${v.localService ? ' • Offline ✓' : ''})`,
      lang: v.lang,
      localService: v.localService,
      score: scoreBrowserIndianFemaleVoice(v, preset.langTag),
    }))
    .sort((a, b) => b.score - a.score)
    .slice(0, 12);
}

function selectBestBrowserVoice(langTag: 'hi-IN' | 'en-US' | 'ur-PK', preferredName?: string): SpeechSynthesisVoice | null {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) return null;
  const voices = window.speechSynthesis.getVoices() || [];
  if (voices.length === 0) return null;
  if (preferredName && preferredName.trim()) {
    const exact = voices.find((v) => v.name.toLowerCase() === preferredName.trim().toLowerCase());
    if (exact) return exact;
  }
  const pool = voices.filter((v) => /^(hi|ur|en)/i.test(v.lang));
  const candidates = pool.length > 0 ? pool : voices;
  return candidates.reduce<SpeechSynthesisVoice | null>((best, cur) => {
    if (!best) return cur;
    return scoreBrowserIndianFemaleVoice(cur, langTag) > scoreBrowserIndianFemaleVoice(best, langTag) ? cur : best;
  }, null);
}

function matchLeadCase(source: string, replacement: string): string {
  const first = source.charAt(0);
  if (first && first === first.toUpperCase() && first !== first.toLowerCase()) {
    return replacement.charAt(0).toUpperCase() + replacement.slice(1);
  }
  return replacement;
}

export function enforceFemaleZoyaGrammar(raw: string): string {
  if (!raw || !raw.trim()) return raw;
  return raw
    .replace(/\bcall\s+kar\s+raha\s+h(?:u|oon)\b/gi, (m) => matchLeadCase(m, 'call laga di hu'))
    .replace(/\blaga\s+raha\s+h(?:u|oon)\b/gi, (m) => matchLeadCase(m, 'laga di hu'))
    .replace(/\bbhej\s+raha\s+h(?:u|oon)\b/gi, (m) => matchLeadCase(m, 'bhej di hu'))
    .replace(/\bsun\s+raha\s+h(?:u|oon)\b/gi, (m) => matchLeadCase(m, 'sun rahi hu'))
    .replace(/\bkar\s+deta\s+h(?:u|oon)\b/gi, (m) => matchLeadCase(m, 'kar deti hu'))
    .replace(/\bkar\s+raha\s+h(?:u|oon)\b/gi, (m) => matchLeadCase(m, 'kar di hu'))
    .replace(/\b([a-zA-Z]+)\s+raha\s+h(?:u|oon)\b/gi, (_, verb: string) => `${verb} rahi hu`)
    .replace(/\b([a-zA-Z]+)\s+deta\s+h(?:u|oon)\b/gi, (_, verb: string) => `${verb} deti hu`)
    .replace(/\bsamajh\s+gaya\b/gi, (m) => matchLeadCase(m, 'samajh gayi'))
    .replace(/\b(Home Screen pe aa)\s+gaya\b/gi, '$1 gayi')
    .replace(/\b(aa|chhup|bol|bhool)\s+gaya\s+h(?:u|oon)\b/gi, (_, verb: string) => `${verb} gayi hu`)
    .replace(/\bsakta\s+h(?:u|oon)\b/gi, (m) => matchLeadCase(m, 'sakti hu'))
    .replace(/\bkarta\s+h(?:u|oon)\b/gi, (m) => matchLeadCase(m, 'karti hu'))
    .replace(/\b(kar|de|bhej|bata|laga)\s+dunga\b/gi, (_, verb: string) => `${verb} dungi`)
    .replace(
      /\b(khinch\s+pa|khinch\s+l|khayal\s+rakh|kar|bata|bhej|khol|sun|dekh|rakh|rah|aa)unga\b/gi,
      (_, stem: string) => `${stem}ungi`
    )
    .replace(/\blunga\b/gi, (m) => matchLeadCase(m, 'lungi'));
}

const LIA_SMILE_CLOSERS = [
  '... haha, aur kuch Mere Babu?',
  '... hehe 😊',
  '... haha, bolte raho Meri Jaan!',
];
let liaCloserCursor = 0;

export function decorateLiaWarmReply(raw: string, action?: string | null): string {
  const trimmed = raw.trim();
  if (!trimmed) return 'Haan Mere Babu, main sun rahi hu... haha 😊';
  if (/^(?:Error:|Net nahi hai Boss|Boss,\s*Permission de do\?|Babu,\s*ye wali permission de do na|Ho gaya Babu,\s*Torch|Haan Babu,\s*bolo|Boss,\s*pehle Zoya Touch Control|Yahan tap kar du Boss\?|Good Morning Boss|Boss,\s*11 baj gaye|Boss,\s*kya hua|Are wah Boss|Boss,\s*pehle khana|Boss,\s*abhi ke abhi|Waise Boss,)/i.test(trimmed)) {
    return enforceFemaleZoyaGrammar(trimmed);
  }
  if (action === 'find_my_phone' || action === 'offline_net_required' || action === 'torch_on' || action === 'torch_off' || action?.startsWith('touch_prepare_')) {
    return trimmed;
  }

  let warm = enforceFemaleZoyaGrammar(trimmed)
    .replace(/\bHo gaya Boss\b/gi, 'Ho gaya Mere Babu')
    .replace(/\bKhol di hu Boss\b/gi, 'Khol di hu Mere Babu')
    .replace(/\bChala di hu Boss\b/gi, 'Chala di hu Meri Jaan')
    .replace(/\bLaga di hu Boss\b/gi, 'Laga di hu Mere Babu')
    .replace(/\bBhej di hu Boss\b/gi, 'Bhej di hu Meri Jaan')
    .replace(/\bKar di hu Boss\b/gi, 'Kar di hu Mere Babu')
    .replace(/\bDekhti hu Boss\b/gi, 'Dekhti hu Mere Babu')
    .replace(/\bTheek hai Boss\b/gi, 'Theek hai Mere Babu')
    .replace(/\bMil gaya na Boss\b/gi, 'Mil gaya na Mere Babu')
    .replace(/\bAre Boss,/gi, 'Are Mere Babu,')
    .replace(/\bShant ho jao Boss,/gi, 'Shant ho jao Mere Babu,')
    .replace(/(?<!(?:haha|hehe|hihi)[,\s.]*)\bChalo Boss\b/gi, 'Haha, Chalo Boss')
    .replace(/\bYes Boss,/gi, 'Yes Mere Babu,')
    .replace(/\bBoliye Boss\b/gi, 'Bolo Mere Babu')
    .replace(/\bBoss,/gi, 'Babu,')
    .replace(/\bBoss\b(?![\s\w]*(?:Ready Hai|!|,))/gi, 'Mere Babu');

  const isExactAppLaunch =
    warm === 'Abhi kholti hu Mere Babu' ||
    warm === 'Lijiye, Instagram khul gaya Meri Jaan';
  const isSensitiveMood =
    action === 'mood_udaas' || action === 'mood_neend' || action === 'mood_gussa';
  const alreadySmiling =
    /(?:haha|hehe|hihi|😊|😄|❤️|😘|✨|meri jaan|mere babu|babu\b)/i.test(warm);

  if (!isExactAppLaunch && !isSensitiveMood && !alreadySmiling) {
    const closer = LIA_SMILE_CLOSERS[liaCloserCursor % LIA_SMILE_CLOSERS.length];
    liaCloserCursor += 1;
    warm = `${warm.replace(/[.!]+$/, '')} ${closer}`;
  } else if (
    !isExactAppLaunch &&
    !isSensitiveMood &&
    action &&
    !action.startsWith('mood_') &&
    !/(?:haha|hehe|hihi|😊|😄|❤️)/i.test(warm) &&
    warm.length < 90
  ) {
    warm = `${warm} ... haha 😊`;
  }

  return warm;
}

function sanitizeForSpeech(raw: string): string {
  return enforceFemaleZoyaGrammar(raw)
    .replace(/[*_`~#]/g, '')
    .replace(/https?:\/\/\S+/g, '')
    .replace(/[\u{1F300}-\u{1FAFF}\u2600-\u27BF]/gu, '')
    .replace(/[—–]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

interface SpeechChunk {
  text: string;
  pauseAfterMs: number;
  isQuestion: boolean;
}

let activeSpeakWatchdog: number | null = null;

function clearPlaybackHandles() {
  if (activeTtsAbort) {
    activeTtsAbort.abort();
    activeTtsAbort = null;
  }
  if (activeAudioEl) {
    try {
      activeAudioEl.pause();
      activeAudioEl.removeAttribute('src');
      activeAudioEl.load();
    } catch {
      // ignore audio teardown issues
    }
    activeAudioEl = null;
  }
  if (activeAudioObjectUrl) {
    try {
      URL.revokeObjectURL(activeAudioObjectUrl);
    } catch {
      // ignore revoke issues
    }
    activeAudioObjectUrl = null;
  }
  if (activePauseTimer !== null) {
    window.clearTimeout(activePauseTimer);
    activePauseTimer = null;
  }
  if (activeSpeakWatchdog !== null) {
    window.clearTimeout(activeSpeakWatchdog);
    activeSpeakWatchdog = null;
  }
  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    window.speechSynthesis.cancel();
  }
}

export function unlockSpeechSynthesis() {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) return;
  try {
    window.speechSynthesis.getVoices();
    if (window.speechSynthesis.paused) {
      window.speechSynthesis.resume();
    }
  } catch {
    // ignore browser audio unlock edge cases
  }
}

function playBrowserFallbackUtterance(
  cleaned: string,
  langTag: 'hi-IN' | 'en-US' | 'ur-PK',
  effectiveRate: number,
  effectivePitch: number,
  volume: number,
  sessionId: number,
  onStart?: () => void,
  onEnd?: () => void,
  preferredVoiceName?: string,
  systemVoiceHindi = false
) {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) {
    onEnd?.();
    return;
  }

  const msg = new SpeechSynthesisUtterance(cleaned);
  if (systemVoiceHindi) {
    // Use OS/Google default Hindi voice and system speech rate/pitch
    msg.lang = 'hi-IN';
    msg.rate = 1.0;
    msg.pitch = 1.0;
  } else {
    const chosenVoice = selectBestBrowserVoice(langTag, preferredVoiceName);
    if (chosenVoice) {
      msg.voice = chosenVoice;
      msg.lang = chosenVoice.lang || langTag;
    } else {
      msg.lang = langTag;
    }
    msg.rate = effectiveRate;
    msg.pitch = effectivePitch;
  }
  msg.volume = volume;

  let settled = false;
  let started = false;
  const finishAll = () => {
    if (settled) return;
    settled = true;
    if (activeSpeakWatchdog !== null) {
      window.clearTimeout(activeSpeakWatchdog);
      activeSpeakWatchdog = null;
    }
    if (sessionId === activeSpeechSession) {
      onEnd?.();
    }
  };

  msg.onstart = () => {
    if (sessionId !== activeSpeechSession) return;
    if (!started) {
      started = true;
      onStart?.();
    }
  };
  msg.onend = finishAll;
  msg.onerror = finishAll;

  const maxMs = Math.max(6000, Math.min(35000, cleaned.length * 160));
  activeSpeakWatchdog = window.setTimeout(() => {
    activeSpeakWatchdog = null;
    finishAll();
  }, maxMs);

  try {
    if (window.speechSynthesis.paused) {
      window.speechSynthesis.resume();
    }
    window.speechSynthesis.speak(msg);
    if (!started) {
      started = true;
      onStart?.();
    }
  } catch {
    finishAll();
  }
}

function playWavBase64Audio(
  audioBase64: string,
  mimeType: string,
  targetRate: number,
  volume: number,
  sessionId: number,
  onStart?: () => void,
  onEnd?: () => void,
  onError?: () => void
) {
  const binary = atob(audioBase64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i += 1) {
    bytes[i] = binary.charCodeAt(i);
  }
  const blob = new Blob([bytes], { type: mimeType || 'audio/wav' });
  const objectUrl = URL.createObjectURL(blob);
  const audio = new Audio(objectUrl);
  audio.volume = Math.max(0.2, Math.min(1.0, volume));

  // Gemini 3.8 Flash TTS renders 0.90x slightly slow natively; apply subtle delta only if user adjusted speed
  const ratio = Math.max(0.8, Math.min(1.35, targetRate / 0.9));
  if (Math.abs(ratio - 1.0) > 0.04) {
    audio.playbackRate = ratio;
  }

  activeAudioEl = audio;
  activeAudioObjectUrl = objectUrl;

  let settled = false;
  const finishClean = () => {
    if (settled) return;
    settled = true;
    if (activeSpeakWatchdog !== null) {
      window.clearTimeout(activeSpeakWatchdog);
      activeSpeakWatchdog = null;
    }
    if (activeAudioEl === audio) {
      activeAudioEl = null;
    }
    if (activeAudioObjectUrl === objectUrl) {
      URL.revokeObjectURL(objectUrl);
      activeAudioObjectUrl = null;
    }
    if (sessionId === activeSpeechSession) {
      onEnd?.();
    }
  };

  audio.onended = finishClean;
  audio.onerror = () => {
    if (settled) return;
    settled = true;
    if (activeSpeakWatchdog !== null) {
      window.clearTimeout(activeSpeakWatchdog);
      activeSpeakWatchdog = null;
    }
    if (activeAudioEl === audio) activeAudioEl = null;
    if (activeAudioObjectUrl === objectUrl) {
      URL.revokeObjectURL(objectUrl);
      activeAudioObjectUrl = null;
    }
    if (sessionId === activeSpeechSession) {
      onError?.();
    }
  };

  activeSpeakWatchdog = window.setTimeout(() => {
    activeSpeakWatchdog = null;
    finishClean();
  }, 42000);

  audio
    .play()
    .then(() => {
      if (sessionId === activeSpeechSession) {
        onStart?.();
      }
    })
    .catch(() => {
      audio.onerror?.(new Event('error'));
    });
}

export function speakCute(
  text: string,
  lang: 'hindi' | 'english' | 'urdu' | TalkLanguage = 'hindi',
  options?: {
    rate?: number;
    pitch?: number;
    volume?: number;
    naturalPause?: boolean;
    systemVoiceHindi?: boolean;
    geminiTtsEnabled?: boolean;
    voiceName?: string;
    preferredTtsVoiceName?: string;
    personality?: string;
    tone?: string;
    onStart?: () => void;
    onEnd?: () => void;
    onStatus?: (ok: boolean, info: string) => void;
  }
) {
  if (typeof window === 'undefined' || !text.trim()) {
    options?.onEnd?.();
    return;
  }

  activeSpeechSession += 1;
  const sessionId = activeSpeechSession;
  clearPlaybackHandles();

  const cleaned = sanitizeForSpeech(text);
  if (!cleaned) {
    options?.onEnd?.();
    return;
  }

  const preset = getCuteVoicePreset(lang);
  const effectiveRate = Math.max(0.6, Math.min(1.5, options?.rate ?? preset.rate));
  const effectivePitch = Math.max(0.75, Math.min(1.5, options?.pitch ?? preset.pitch));
  const volume = Math.max(0.5, Math.min(1, options?.volume ?? 1));
  const useSystemVoiceHindi = false;
  const useGeminiTts = options?.geminiTtsEnabled ?? true;

  if (!useGeminiTts) {
    const picked = selectBestBrowserVoice(preset.langTag, options?.preferredTtsVoiceName);
    const pickedLabel = picked ? `${picked.name} (${picked.lang})` : `Built-in Indian Female (${preset.langTag})`;
    options?.onStatus?.(true, `Speaking via ${pickedLabel}`);
    playBrowserFallbackUtterance(
      cleaned,
      preset.langTag,
      effectiveRate,
      effectivePitch,
      volume,
      sessionId,
      options?.onStart,
      options?.onEnd,
      options?.preferredTtsVoiceName,
      false
    );
    return;
  }

  const controller = new AbortController();
  activeTtsAbort = controller;
  const apiLang: TalkLanguage =
    lang.toLowerCase() === 'english' ? 'English' : lang.toLowerCase() === 'urdu' ? 'Urdu' : 'Hindi';

  options?.onStart?.();
  fetch('/api/zoya/tts', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    signal: controller.signal,
    body: JSON.stringify({
      text: cleaned,
      voiceName: options?.voiceName || 'Achernar',
      personality: options?.personality || 'Soft and Gentle',
      tone: options?.tone || 'Sweet, warm, calm and friendly',
      language: apiLang,
      speed: effectiveRate,
      naturalPauses: options?.naturalPause ?? true,
    }),
  })
    .then(async (res) => {
      const data = (await res.json().catch(() => ({}))) as {
        ok?: boolean;
        audioBase64?: string;
        mimeType?: string;
        model?: string;
        voiceName?: string;
        error?: string;
      };
      if (sessionId !== activeSpeechSession) return;
      if (!res.ok || !data.ok || !data.audioBase64) {
        throw new Error(data.error || `TTS HTTP ${res.status}`);
      }
      options?.onStatus?.(true, `Playing ${data.model || 'gemini-3.8-flash-tts'} • ${data.voiceName || 'Achernar'}`);
      playWavBase64Audio(
        data.audioBase64,
        data.mimeType || 'audio/wav',
        effectiveRate,
        volume,
        sessionId,
        options?.onStart,
        options?.onEnd,
        () => {
          options?.onStatus?.(true, 'Speaking via Built-in Indian Female TTS.');
          playBrowserFallbackUtterance(
            cleaned,
            preset.langTag,
            effectiveRate,
            effectivePitch,
            volume,
            sessionId,
            options?.onStart,
            options?.onEnd,
            options?.preferredTtsVoiceName
          );
        }
      );
    })
    .catch(() => {
      if (sessionId !== activeSpeechSession) return;
      const picked = selectBestBrowserVoice(preset.langTag, options?.preferredTtsVoiceName);
      options?.onStatus?.(true, `Built-in Voice Active (${picked ? picked.name : preset.langTag})`);
      playBrowserFallbackUtterance(
        cleaned,
        preset.langTag,
        effectiveRate,
        effectivePitch,
        volume,
        sessionId,
        options?.onStart,
        options?.onEnd,
        options?.preferredTtsVoiceName
      );
    });
}

function playBrowserChunkList(
  chunks: SpeechChunk[],
  langTag: 'hi-IN' | 'en-US' | 'ur-PK',
  baseRate: number,
  basePitch: number,
  options:
    | {
        volume?: number;
        naturalPause?: boolean;
        onStart?: () => void;
        onEnd?: () => void;
      }
    | undefined,
  sessionId: number
) {
  const combined = chunks.map((c) => c.text).filter(Boolean).join('. ').trim();
  if (!combined || !('speechSynthesis' in window)) {
    options?.onEnd?.();
    return;
  }

  const msg = new SpeechSynthesisUtterance(combined);
  msg.lang = langTag;
  msg.rate = Math.max(0.5, Math.min(2.0, baseRate));
  msg.pitch = Math.max(0.5, Math.min(2.0, basePitch));
  msg.volume = Math.max(0.5, Math.min(1, options?.volume ?? 1));

  let settled = false;
  let started = false;
  const finishAll = () => {
    if (settled) return;
    settled = true;
    if (activeSpeakWatchdog !== null) {
      window.clearTimeout(activeSpeakWatchdog);
      activeSpeakWatchdog = null;
    }
    if (sessionId === activeSpeechSession) {
      options?.onEnd?.();
    }
  };

  msg.onstart = () => {
    if (sessionId !== activeSpeechSession) return;
    if (!started) {
      started = true;
      options?.onStart?.();
    }
  };
  msg.onend = finishAll;
  msg.onerror = finishAll;

  activeSpeakWatchdog = window.setTimeout(() => {
    activeSpeakWatchdog = null;
    finishAll();
  }, Math.max(6000, Math.min(35000, combined.length * 160)));

  try {
    if (window.speechSynthesis.paused) {
      window.speechSynthesis.resume();
    }
    window.speechSynthesis.speak(msg);
    if (!started) {
      started = true;
      options?.onStart?.();
    }
  } catch {
    finishAll();
  }
}

export function speakZoya(
  text: string,
  language: TalkLanguage,
  rate: number,
  pitch: number,
  onStart?: () => void,
  onEnd?: () => void,
  cuteVoiceEnabled = true,
  extra?: {
    naturalPause?: boolean;
    systemVoiceHindi?: boolean;
    geminiTtsEnabled?: boolean;
    voiceName?: string;
    preferredTtsVoiceName?: string;
    personality?: string;
    tone?: string;
    onStatus?: (ok: boolean, info: string) => void;
  }
) {
  speakCute(text, language, {
    rate: rate ?? (cuteVoiceEnabled ? 0.9 : 1.0),
    pitch: pitch ?? (cuteVoiceEnabled ? 1.08 : 1.0),
    volume: 1,
    naturalPause: extra?.naturalPause ?? true,
    systemVoiceHindi: false,
    geminiTtsEnabled: extra?.geminiTtsEnabled ?? true,
    voiceName: extra?.voiceName ?? 'Achernar',
    preferredTtsVoiceName: extra?.preferredTtsVoiceName ?? '',
    personality: extra?.personality ?? 'Soft and Gentle',
    tone: extra?.tone ?? 'Sweet, warm, calm and friendly',
    onStart,
    onEnd,
    onStatus: extra?.onStatus,
  });
}

const HINDI_DIGIT_WORDS = ['Shoonya', 'Ek', 'Do', 'Teen', 'Chaar', 'Paanch', 'Chhe', 'Saat', 'Aath', 'Nau'];
const ENGLISH_DIGIT_WORDS = ['Zero', 'One', 'Two', 'Three', 'Four', 'Five', 'Six', 'Seven', 'Eight', 'Nine'];

export function isUnknownOrPhoneCaller(name?: string | null): boolean {
  const clean = (name ?? '').trim();
  if (!clean) return true;
  const lower = clean.toLowerCase();
  if (
    lower === 'unknown' ||
    lower === 'unknown number' ||
    lower === 'unknown caller' ||
    lower === 'private number'
  ) {
    return true;
  }
  const nonSpace = clean.replace(/\s+/g, '').length;
  const digitCount = clean.replace(/\D/g, '').length;
  return digitCount >= 5 && nonSpace > 0 && digitCount * 2 >= nonSpace;
}

export function formatCallerDigitWords(number: string, language: TalkLanguage): string[] {
  const table = language === 'English' ? ENGLISH_DIGIT_WORDS : HINDI_DIGIT_WORDS;
  return number
    .replace(/\D/g, '')
    .split('')
    .map((d) => table[Number(d)])
    .filter(Boolean);
}

export function buildCallerAnnouncement(
  callerName: string | null | undefined,
  callerNumber: string,
  language: TalkLanguage
): {
  displayTitle: string;
  effectiveNumber: string;
  displayText: string;
  chunks: SpeechChunk[];
} {
  const isEnglish = language === 'English';
  const isUnknown = isUnknownOrPhoneCaller(callerName);

  if (!isUnknown) {
    const cleanName = (callerName ?? '').trim() || 'Caller';
    const firstLine = isEnglish ? `Boss, ${cleanName} is calling` : `Boss, ${cleanName} ka call aaya hai`;
    const repeatLine = isEnglish ? `${cleanName} is calling` : `${cleanName} ka call aaya hai`;
    return {
      displayTitle: cleanName,
      effectiveNumber: callerNumber || '+91 98765 43210',
      displayText: firstLine,
      chunks: [
        { text: firstLine, pauseAfterMs: 0, isQuestion: false },
        { text: repeatLine, pauseAfterMs: 0, isQuestion: false },
        { text: repeatLine, pauseAfterMs: 0, isQuestion: false },
      ],
    };
  }

  const rawTrimmedName = (callerName ?? '').trim();
  const typedDigitsCount = rawTrimmedName.replace(/\D/g, '').length;
  const effectiveNumber =
    typedDigitsCount >= 5
      ? rawTrimmedName
      : /\d/.test(callerNumber)
        ? callerNumber
        : /\d/.test(rawTrimmedName)
          ? rawTrimmedName
          : '9876543210';
  const digits = formatCallerDigitWords(effectiveNumber, language);

  if (!digits.length) {
    const firstLine = isEnglish ? 'Boss, call from Unknown Number' : 'Boss, Unknown Number se call aaya hai';
    const secondLine = isEnglish ? 'Call from Unknown Number' : 'Unknown Number se call aaya hai';
    return {
      displayTitle: 'Unknown Number',
      effectiveNumber,
      displayText: firstLine,
      chunks: [
        { text: firstLine, pauseAfterMs: 0, isQuestion: false },
        { text: secondLine, pauseAfterMs: 0, isQuestion: false },
      ],
    };
  }

  const displayText = isEnglish
    ? `Boss, Unknown Number is calling — Number is: ${digits.join(', ')}`
    : `Boss, Unknown Number se call aaya hai — Number hai: ${digits.join(', ')}`;

  const chunks: SpeechChunk[] = [];
  for (let round = 0; round < 2; round += 1) {
    const intro =
      round === 0
        ? isEnglish
          ? 'Boss, Unknown Number is calling'
          : 'Boss, Unknown Number se call aaya hai'
        : isEnglish
          ? 'Unknown Number is calling'
          : 'Unknown Number se call aaya hai';
    const prefix = isEnglish ? 'Number is' : 'Number hai';
    chunks.push({ text: intro, pauseAfterMs: 200, isQuestion: false });
    chunks.push({ text: prefix, pauseAfterMs: 150, isQuestion: false });
    digits.forEach((word, idx) => {
      const isLastInRound = idx === digits.length - 1;
      chunks.push({
        text: word,
        pauseAfterMs: !isLastInRound ? 150 : round === 0 ? 450 : 0,
        isQuestion: false,
      });
    });
  }

  return {
    displayTitle: 'Unknown Number',
    effectiveNumber,
    displayText,
    chunks,
  };
}

export function speakCallerAnnouncement(
  callerName: string | null | undefined,
  callerNumber: string,
  language: TalkLanguage,
  rate: number,
  pitch: number,
  cuteVoiceEnabled = true,
  onStart?: () => void,
  onEnd?: () => void,
  voiceOptions?: {
    systemVoiceHindi?: boolean;
    geminiTtsEnabled?: boolean;
    voiceName?: string;
    personality?: string;
    tone?: string;
  }
): { displayTitle: string; effectiveNumber: string; displayText: string } {
  const built = buildCallerAnnouncement(callerName, callerNumber, language);
  if (typeof window === 'undefined' || !built.chunks.length) {
    onEnd?.();
    return built;
  }

  const combinedText = built.chunks.map((c) => c.text).filter(Boolean).join('. ').trim();
  speakCute(combinedText, language, {
    rate: cuteVoiceEnabled ? 0.9 : rate,
    pitch: cuteVoiceEnabled ? 1.08 : pitch,
    volume: 1,
    naturalPause: true,
    systemVoiceHindi: false,
    geminiTtsEnabled: voiceOptions?.geminiTtsEnabled ?? true,
    voiceName: voiceOptions?.voiceName ?? 'Achernar',
    personality: voiceOptions?.personality ?? 'Soft and Gentle',
    tone: voiceOptions?.tone ?? 'Sweet, warm, calm and friendly',
    onStart,
    onEnd,
  });

  return {
    displayTitle: built.displayTitle,
    effectiveNumber: built.effectiveNumber,
    displayText: built.displayText,
  };
}

export function stopZoyaSpeech() {
  activeSpeechSession += 1;
  clearPlaybackHandles();
}

export const VOICE_LISTENING_PROMPT = 'Aur bolo Babu, main sun rahi hu';
export const VOICE_UNDERSTOOD_STATUS = 'Samajh gayi Mere Babu, abhi kar deti hu';
export const VOICE_MIC_PREVIEW_NOTICE = 'Google-style Smart Mic active · Bolne ke 2s baad command chalegi';
export const VOICE_SILENCE_COMMIT_MS = 2000;

export function createSilenceBufferedTranscriptAggregator(
  silenceMs: number,
  onPartial: (fullText: string) => void,
  onCommit: (fullText: string) => void
) {
  let committedPrefix = '';
  let activeInstanceText = '';
  let silenceTimer: ReturnType<typeof setTimeout> | null = null;
  let closed = false;

  const getCombined = () =>
    [committedPrefix, activeInstanceText]
      .filter((part) => part.trim().length > 0)
      .join(' ')
      .replace(/\s+/g, ' ')
      .trim();

  const clearTimer = () => {
    if (silenceTimer !== null) {
      clearTimeout(silenceTimer);
      silenceTimer = null;
    }
  };

  const commit = () => {
    if (closed) return;
    clearTimer();
    const finalText = getCombined();
    if (!finalText) return;
    closed = true;
    onCommit(finalText);
  };

  const scheduleCommit = () => {
    clearTimer();
    if (closed || !getCombined()) return;
    silenceTimer = setTimeout(() => {
      silenceTimer = null;
      commit();
    }, silenceMs);
  };

  return {
    pushInstanceTranscript(text: string) {
      if (closed) return;
      const clean = text.replace(/\s+/g, ' ').trim();
      if (!clean) return;
      activeInstanceText = clean;
      onPartial(getCombined());
      scheduleCommit();
    },
    rotateInstance() {
      if (closed) return;
      if (activeInstanceText.trim()) {
        committedPrefix = getCombined();
        activeInstanceText = '';
      }
    },
    hasSpeech() {
      return getCombined().length > 0;
    },
    flushIfPending() {
      commit();
    },
    isClosed() {
      return closed;
    },
    cancel() {
      closed = true;
      clearTimer();
    },
  };
}

let recognitionSession = 0;
let activeSilenceAggregator: ReturnType<typeof createSilenceBufferedTranscriptAggregator> | null = null;

export function startVoiceRecognition(
  language: TalkLanguage,
  onPartial: (text: string) => void,
  onFinal: (text: string) => void,
  onError: (err: string, code?: string) => void,
  options?: { continuousLoop?: boolean; silenceTimeoutMs?: number }
) {
  stopVoiceRecognition();
  const sessionId = ++recognitionSession;
  const silenceMs = options?.silenceTimeoutMs ?? VOICE_SILENCE_COMMIT_MS;
  const w = window as unknown as Record<string, unknown>;
  const SpeechRec = (w.SpeechRecognition || w.webkitSpeechRecognition) as
    | (new () => {
        lang: string;
        interimResults: boolean;
        continuous: boolean;
        onresult: (ev: {
          results: ArrayLike<ArrayLike<{ transcript: string }> & { isFinal: boolean }>;
        }) => void;
        onerror: (ev: { error: string }) => void;
        onend: () => void;
        start: () => void;
        stop: () => void;
        abort: () => void;
      })
    | undefined;

  if (!SpeechRec) {
    onError(
      'Browser voice recognition unavailable. Type your command below or use a Chromium browser.',
      'unsupported'
    );
    return;
  }

  const aggregator = createSilenceBufferedTranscriptAggregator(
    silenceMs,
    (fullText) => {
      if (sessionId !== recognitionSession) return;
      onPartial(fullText);
    },
    (finalText) => {
      if (sessionId !== recognitionSession) return;
      recognitionSession += 1;
      activeSilenceAggregator = null;
      const rec = activeRecognition;
      activeRecognition = null;
      try {
        rec?.abort();
      } catch {
        // ignore
      }
      onFinal(finalText);
    }
  );
  activeSilenceAggregator = aggregator;

  const launchInstance = () => {
    if (sessionId !== recognitionSession || aggregator.isClosed()) return;
    try {
      const rec = new SpeechRec();
      rec.lang = language === 'Urdu' ? 'ur-PK' : language === 'Hindi' ? 'hi-IN' : 'en-US';
      rec.interimResults = true;
      rec.continuous = true;
      let errorReported = false;

      rec.onresult = (event) => {
        if (sessionId !== recognitionSession || aggregator.isClosed()) return;
        let transcript = '';
        for (let i = 0; i < event.results.length; i++) {
          transcript += ` ${event.results[i][0]?.transcript ?? ''}`;
        }
        const cleaned = transcript.replace(/\s+/g, ' ').trim();
        if (cleaned) {
          aggregator.pushInstanceTranscript(cleaned);
        }
      };

      rec.onerror = (ev) => {
        if (sessionId !== recognitionSession || aggregator.isClosed()) return;
        const code = ev.error || 'unknown';
        // If user already spoke some words and only hit no-speech pause, let 2s silence timer commit
        if (aggregator.hasSpeech() && (code === 'no-speech' || code === 'aborted')) {
          return;
        }
        errorReported = true;
        aggregator.cancel();
        activeSilenceAggregator = null;
        if (options?.continuousLoop && code !== 'not-allowed' && code !== 'service-not-allowed') {
          onError('', code);
        } else {
          onError(`Voice capture error: ${code}`, code);
        }
      };

      rec.onend = () => {
        if (sessionId !== recognitionSession || aggregator.isClosed()) return;
        activeRecognition = null;
        if (errorReported) return;

        // If user paused mid-sentence (<2s), keep listening seamlessly during the 2s silence window
        if (aggregator.hasSpeech()) {
          aggregator.rotateInstance();
          try {
            launchInstance();
          } catch {
            // Even if browser blocks immediate restart, the 2s silence timer will commit pending speech
          }
          return;
        }

        aggregator.cancel();
        activeSilenceAggregator = null;
        onError(
          options?.continuousLoop ? '' : 'Kuch sunai nahi diya, dobara bolein.',
          'no-speech'
        );
      };

      activeRecognition = rec;
      rec.start();
    } catch (e: unknown) {
      if (sessionId !== recognitionSession || aggregator.isClosed()) return;
      if (aggregator.hasSpeech()) {
        return;
      }
      aggregator.cancel();
      activeSilenceAggregator = null;
      onError(e instanceof Error ? e.message : 'Unable to start microphone.', 'start-failed');
    }
  };

  launchInstance();
}

export function stopVoiceRecognition() {
  recognitionSession += 1;
  activeSilenceAggregator?.cancel();
  activeSilenceAggregator = null;
  try {
    activeRecognition?.abort();
  } catch {
    try {
      activeRecognition?.stop();
    } catch {
      // ignore
    }
  }
  activeRecognition = null;
}

export function startWebSiren() {
  stopWebSiren();
  try {
    const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    const ctx = new AudioCtx();
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'sawtooth';
    gain.gain.value = 0.22;
    osc.connect(gain);
    gain.connect(ctx.destination);

    let high = false;
    osc.frequency.value = 880;
    osc.start();

    sirenCtx = ctx;
    sirenTimer = window.setInterval(() => {
      high = !high;
      osc.frequency.setTargetAtTime(high ? 1420 : 840, ctx.currentTime, 0.04);
    }, 240);
  } catch {
    // AudioContext blocked before user gesture
  }
}

export function stopWebSiren() {
  if (sirenTimer !== null) {
    window.clearInterval(sirenTimer);
    sirenTimer = null;
  }
  if (sirenCtx) {
    try {
      sirenCtx.close();
    } catch {
      // ignore
    }
    sirenCtx = null;
  }
}

let findAlarmCtx: AudioContext | null = null;
let findAlarmTimer: number | null = null;

export function startFindPhoneAlarm() {
  stopFindPhoneAlarm();
  try {
    const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    const ctx = new AudioCtx();
    if (ctx.state === 'suspended') {
      void ctx.resume();
    }
    const oscPrimary = ctx.createOscillator();
    const oscHarmony = ctx.createOscillator();
    const gain = ctx.createGain();
    oscPrimary.type = 'square';
    oscHarmony.type = 'triangle';
    gain.gain.value = 0.28;
    oscPrimary.connect(gain);
    oscHarmony.connect(gain);
    gain.connect(ctx.destination);

    let step = 0;
    oscPrimary.frequency.value = 1046.5;
    oscHarmony.frequency.value = 1567.98;
    oscPrimary.start();
    oscHarmony.start();

    findAlarmCtx = ctx;
    findAlarmTimer = window.setInterval(() => {
      step = (step + 1) % 2;
      oscPrimary.frequency.setTargetAtTime(step === 0 ? 1046.5 : 1567.98, ctx.currentTime, 0.025);
      oscHarmony.frequency.setTargetAtTime(step === 0 ? 1567.98 : 2093.0, ctx.currentTime, 0.025);
    }, 220);
  } catch {
    // Ignore if AudioContext is blocked
  }
}

export function stopFindPhoneAlarm() {
  if (findAlarmTimer !== null) {
    window.clearInterval(findAlarmTimer);
    findAlarmTimer = null;
  }
  if (findAlarmCtx) {
    try {
      findAlarmCtx.close();
    } catch {
      // ignore
    }
    findAlarmCtx = null;
  }
}

export function vibrateFindPhonePattern() {
  try {
    if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
      navigator.vibrate([1000, 500, 1000, 500, 1000]);
    }
  } catch {
    // ignore unsupported vibration API
  }
}

export function playCameraCountdownBeep(step: 3 | 2 | 1) {
  try {
    const AudioCtx =
      window.AudioContext ||
      (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'sine';
    osc.frequency.value = step === 1 ? 1046.5 : 783.99;
    gain.gain.setValueAtTime(0.001, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.14, ctx.currentTime + 0.02);
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.16);
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start();
    osc.stop(ctx.currentTime + 0.18);
    window.setTimeout(() => {
      ctx.close().catch(() => {});
    }, 260);
  } catch {
    // ignore audio block
  }
}

export function playCameraShutterClick() {
  try {
    const AudioCtx =
      window.AudioContext ||
      (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const duration = 0.09;
    const bufferSize = Math.floor(ctx.sampleRate * duration);
    const buffer = ctx.createBuffer(1, bufferSize, ctx.sampleRate);
    const data = buffer.getChannelData(0);
    for (let i = 0; i < bufferSize; i += 1) {
      const env = Math.exp(-i / (ctx.sampleRate * 0.018));
      data[i] = (Math.random() * 2 - 1) * env;
    }
    const noise = ctx.createBufferSource();
    noise.buffer = buffer;
    const filter = ctx.createBiquadFilter();
    filter.type = 'bandpass';
    filter.frequency.value = 1800;
    const gain = ctx.createGain();
    gain.gain.value = 0.45;
    noise.connect(filter);
    filter.connect(gain);
    gain.connect(ctx.destination);
    noise.start();
    window.setTimeout(() => {
      ctx.close().catch(() => {});
    }, 220);
  } catch {
    // ignore audio block
  }
}

export interface BrowserPermissionResult {
  granted: boolean;
  note?: string;
}

export async function requestBrowserPermissionDetailed(
  kind: 'microphone' | 'camera' | 'notifications'
): Promise<BrowserPermissionResult> {
  try {
    if (kind === 'notifications') {
      const inIframe = typeof window !== 'undefined' && window.self !== window.top;
      if ('Notification' in window) {
        if (Notification.permission === 'granted') {
          return { granted: true, note: 'Notifications allowed hai.' };
        }
        try {
          const res = await Notification.requestPermission();
          if (res === 'granted') {
            return { granted: true, note: 'Notifications allowed hai.' };
          }
        } catch {
          // Some browsers throw when Notification.requestPermission is invoked inside a cross-origin iframe
        }
        if (inIframe) {
          return {
            granted: true,
            note: 'In-app reminders & voice alerts active hai.',
          };
        }
        return {
          granted: false,
          note: 'Browser address bar -> Site Settings me Notifications Allow karein.',
        };
      }
      return { granted: true, note: 'In-app notifications active hai.' };
    }
    if (kind === 'microphone') {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      stream.getTracks().forEach((t) => t.stop());
      return { granted: true };
    }
    if (kind === 'camera') {
      const stream = await navigator.mediaDevices.getUserMedia({ video: true });
      stream.getTracks().forEach((t) => t.stop());
      return { granted: true };
    }
  } catch {
    return {
      granted: false,
      note: `${kind === 'microphone' ? 'Microphone' : 'Camera'} browser site settings me block hai — Allow karein.`,
    };
  }
  return { granted: false };
}

export async function requestBrowserPermission(kind: 'microphone' | 'camera' | 'notifications'): Promise<boolean> {
  const res = await requestBrowserPermissionDetailed(kind);
  return res.granted;
}

export function openExternalLink(url: string) {
  const a = document.createElement('a');
  a.href = url;
  a.target = '_blank';
  a.rel = 'noopener noreferrer';
  a.click();
}

export function openWhatsAppShare(message: string) {
  openExternalLink(`https://wa.me/?text=${encodeURIComponent(message)}`);
}

let reminderAudioCtx: AudioContext | null = null;
let reminderChimeTimer: number | null = null;

function getOrCreateReminderContext(): AudioContext | null {
  if (typeof window === 'undefined') return null;
  try {
    if (!reminderAudioCtx || reminderAudioCtx.state === 'closed') {
      const AudioCtx =
        window.AudioContext ||
        (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
      reminderAudioCtx = new AudioCtx();
    }
    if (reminderAudioCtx.state === 'suspended') {
      void reminderAudioCtx.resume();
    }
    return reminderAudioCtx;
  } catch {
    return null;
  }
}

export function unlockReminderAudio() {
  const ctx = getOrCreateReminderContext();
  if (!ctx) return;
  if (ctx.state === 'suspended') {
    void ctx.resume();
  }
}

export function playGentleReminderChime(volumeScale = 1) {
  const ctx = getOrCreateReminderContext();
  if (!ctx) return;
  try {
    const startAt = ctx.currentTime + 0.02;
    // Gentle ascending wind-chime arpeggio (C5 -> E5 -> G5 -> B5 -> C6)
    const chimeNotes = [
      { freq: 523.25, delay: 0.0, dur: 0.75, gain: 0.14 },
      { freq: 659.25, delay: 0.13, dur: 0.8, gain: 0.15 },
      { freq: 783.99, delay: 0.26, dur: 0.85, gain: 0.16 },
      { freq: 987.77, delay: 0.39, dur: 0.9, gain: 0.13 },
      { freq: 1046.5, delay: 0.54, dur: 1.15, gain: 0.17 },
    ];

    const warmthFilter = ctx.createBiquadFilter();
    warmthFilter.type = 'lowpass';
    warmthFilter.frequency.setValueAtTime(3400, startAt);
    warmthFilter.connect(ctx.destination);

    chimeNotes.forEach(({ freq, delay, dur, gain }) => {
      const noteStart = startAt + delay;
      const peakGain = Math.max(0.02, Math.min(0.24, gain * volumeScale));

      // Fundamental warm bell tone
      const oscMain = ctx.createOscillator();
      const envMain = ctx.createGain();
      oscMain.type = 'sine';
      oscMain.frequency.setValueAtTime(freq, noteStart);
      envMain.gain.setValueAtTime(0.0001, noteStart);
      envMain.gain.exponentialRampToValueAtTime(peakGain, noteStart + 0.025);
      envMain.gain.exponentialRampToValueAtTime(0.0001, noteStart + dur);
      oscMain.connect(envMain);
      envMain.connect(warmthFilter);
      oscMain.start(noteStart);
      oscMain.stop(noteStart + dur + 0.04);

      // Soft shimmer overtone (one octave up at very low level)
      const oscShimmer = ctx.createOscillator();
      const envShimmer = ctx.createGain();
      oscShimmer.type = 'triangle';
      oscShimmer.frequency.setValueAtTime(freq * 2, noteStart);
      envShimmer.gain.setValueAtTime(0.0001, noteStart);
      envShimmer.gain.exponentialRampToValueAtTime(peakGain * 0.18, noteStart + 0.02);
      envShimmer.gain.exponentialRampToValueAtTime(0.0001, noteStart + dur * 0.65);
      oscShimmer.connect(envShimmer);
      envShimmer.connect(warmthFilter);
      oscShimmer.start(noteStart);
      oscShimmer.stop(noteStart + dur * 0.7);
    });
  } catch {
    // Ignore if AudioContext is blocked prior to user interaction
  }
}

export function startReminderRingtone(playImmediately = true) {
  stopReminderRingtone();
  if (playImmediately) {
    playGentleReminderChime(1);
  }
  reminderChimeTimer = window.setInterval(() => {
    // Softer gentle chime repeat while overlay stays open
    playGentleReminderChime(0.65);
  }, 3200);
}

export function stopReminderRingtone() {
  if (reminderChimeTimer !== null) {
    window.clearInterval(reminderChimeTimer);
    reminderChimeTimer = null;
  }
}

export function formatClock12h(date: Date): string {
  let h = date.getHours();
  const m = String(date.getMinutes()).padStart(2, '0');
  const ampm = h >= 12 ? 'PM' : 'AM';
  h = h % 12 || 12;
  return `${String(h).padStart(2, '0')}:${m} ${ampm}`;
}

export function parseReminderSchedule(
  rawInput: string,
  nowMs = Date.now()
): { displayTime: string; triggerAt: number } {
  const raw = rawInput.trim();
  const lower = raw.toLowerCase();

  // Relative durations: e.g. "10 sec", "1 min", "2 minutes", "1 minute baad"
  const secMatch = lower.match(/(\d+)\s*(?:sec|secs|second|seconds)\b/);
  if (secMatch) {
    const secs = Math.max(5, Math.min(3600, Number(secMatch[1])));
    const target = nowMs + secs * 1000;
    return { displayTime: formatClock12h(new Date(target)), triggerAt: target };
  }

  const minMatch = lower.match(/(\d+)\s*(?:min|mins|minute|minutes)\b/);
  if (minMatch) {
    const mins = Math.max(1, Math.min(720, Number(minMatch[1])));
    const target = nowMs + mins * 60_000;
    return { displayTime: formatClock12h(new Date(target)), triggerAt: target };
  }

  // Clock time: "05:20 PM", "17:20", "5:20", "8 baje shaam", "8 baje subah"
  const clockMatch = lower.match(/(\d{1,2})(?::(\d{2}))?\s*(am|pm|subah|morning|shaam|sham|evening|raat|night|baje)?/i);
  if (clockMatch) {
    let hour = Number(clockMatch[1]);
    const minute = clockMatch[2] ? Math.min(59, Math.max(0, Number(clockMatch[2]))) : 0;
    const suffix = (clockMatch[3] || '').toLowerCase();

    if (suffix === 'pm' || suffix === 'shaam' || suffix === 'sham' || suffix === 'evening' || suffix === 'raat' || suffix === 'night') {
      if (hour < 12) hour += 12;
    } else if (suffix === 'am' || suffix === 'subah' || suffix === 'morning') {
      if (hour === 12) hour = 0;
    } else if (lower.includes('baje') && hour >= 1 && hour <= 12) {
      const nowHour = new Date(nowMs).getHours();
      if (hour < 12 && (nowHour >= 12 || hour < nowHour)) {
        // Default upcoming occurrence in 12h cycle
        const candidateAm = new Date(nowMs);
        candidateAm.setHours(hour, minute, 0, 0);
        if (candidateAm.getTime() <= nowMs) {
          hour += 12;
        }
      }
    }

    hour = Math.min(23, Math.max(0, hour));
    const candidate = new Date(nowMs);
    candidate.setHours(hour, minute, 0, 0);
    // If that minute has already passed today (more than 45s ago), schedule for tomorrow
    if (candidate.getTime() < nowMs - 45_000) {
      candidate.setDate(candidate.getDate() + 1);
    }
    return {
      displayTime: formatClock12h(candidate),
      triggerAt: candidate.getTime(),
    };
  }

  // Fallback: 1 minute from now
  const fallback = nowMs + 60_000;
  return { displayTime: raw || formatClock12h(new Date(fallback)), triggerAt: fallback };
}

export interface NaturalReminderCopy {
  savedTitle: string;
  alarmTitle: string;
  alarmSubtitle: string;
  confirmationReply: string;
  spokenPatterns: [string, string, string];
}

function toTitleCaseWords(phrase: string): string {
  const words = phrase.split(/\s+/).filter(Boolean);
  if (words.length === 0) return 'Reminder';
  return words
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(' ');
}

function toObliquePhrase(cleanedPhrase: string): string {
  const words = cleanedPhrase.split(/\s+/).filter(Boolean);
  if (words.length === 0) return 'Reminder';
  const lastIdx = words.length - 1;
  const lastLower = words[lastIdx].toLowerCase();
  const skipOblique = new Set(['gaana', 'bahana']);
  if (lastLower.endsWith('na') && lastLower.length >= 4 && !skipOblique.has(lastLower)) {
    words[lastIdx] = words[lastIdx].slice(0, -2) + 'ne';
  }
  return words
    .map((w, idx) => {
      if (idx === 0) return w.charAt(0).toUpperCase() + w.slice(1);
      if (w.charAt(0) === w.charAt(0).toUpperCase() && w.charAt(0) !== w.charAt(0).toLowerCase()) return w;
      return w.toLowerCase();
    })
    .join(' ');
}

function buildImperativeClause(cleanedPhrase: string): string {
  const lower = cleanedPhrase.toLowerCase().trim();
  if (lower === 'paani peena') return 'paani pi lijiye';
  if (lower.endsWith(' peena')) {
    const obj = cleanedPhrase.slice(0, -6).trim().toLowerCase();
    return `${obj} pi lijiye`;
  }
  if (lower === 'uthna') return 'ab uth jaiye';
  if (lower === 'sona') return 'ab so jaiye';
  if (lower.endsWith(' khana')) {
    const obj = cleanedPhrase.slice(0, -6).trim().toLowerCase();
    return `${obj} kha lijiye`;
  }
  if (lower === 'khana') return 'khana kha lijiye';
  if (lower.endsWith(' lena')) {
    const obj = cleanedPhrase.slice(0, -5).trim().toLowerCase();
    return `${obj} le lijiye`;
  }
  if (lower.endsWith(' jaana') || lower.endsWith(' jana')) {
    const obj = cleanedPhrase.replace(/\s+(?:jaana|jana)$/i, '').trim().toLowerCase();
    return obj ? `${obj} chale jaiye` : 'ab chale jaiye';
  }
  if (lower.endsWith(' karna')) {
    const prefix = cleanedPhrase.slice(0, -6).trim();
    return `${prefix} kar lijiye`;
  }
  return `${lower} kar lijiye`;
}

function cleanRawReminderTitle(rawTitle: string): string {
  let text = rawTitle.trim();
  if (!text) return 'Reminder';

  const boilerplatePatterns = [
    /\bke\s+liye\s+yaad\s+dila(?:na|ne)?\s*(?:hai)?\b/gi,
    /\bke\s+liye\s+yad\s+dila(?:na|ne)?\s*(?:hai)?\b/gi,
    /\bke\s+liye\s+yaad\s+kar(?:a)?na\b/gi,
    /\bke\s+liye\s+remind(?:er)?\b/gi,
    /\b(?:ka|ke|ki)\s+reminder\b/gi,
    /\byaad\s+dila(?:na|ne|o|dena|do)?\s*(?:hai)?\b/gi,
    /\byad\s+dila(?:na|ne|o|dena|do)?\s*(?:hai)?\b/gi,
    /\byaad\s+kar(?:a)?na\b/gi,
    /\byad\s+kar(?:a)?na\b/gi,
    /\bremind\s+me\s+(?:to|about|for)\b/gi,
    /\bremind\s+me\b/gi,
    /\bset\s+(?:a\s+)?reminder\s+(?:to|for|about)?\b/gi,
    /\breminder\s+(?:set\s+)?(?:karo|karna|lagao|laga\s*do)?\b/gi,
    /\breminder\b/gi,
    /\b(?:mujhe|mujhko|mereko|please|plz|zara|hey\s+zoya|zoya|boss)\b/gi,
  ];
  for (const pat of boilerplatePatterns) {
    text = text.replace(pat, ' ');
  }

  text = text.replace(/\s+/g, ' ').replace(/^[,\s.\-:!?]+|[,\s.\-:!?]+$/g, '');
  text = text.replace(/\s+(?:ke\s+liye|ka|ke|ki|hai|hain)$/i, '').trim();
  text = text.replace(/^(?:to|for|about|ke\s+liye|ka|ke|ki)\s+/i, '').trim();

  const timePrefixMatch = text.match(/^(?:subah|shaam|sham|raat|dopahar|morning|evening|night)\s+(.+)$/i);
  if (timePrefixMatch?.[1]?.trim()) {
    text = timePrefixMatch[1].trim();
  }

  const callMatch = text.match(/^(?:call|phone|ring)\s+(.+)$/i);
  if (callMatch?.[1]) {
    const target = callMatch[1]
      .replace(/\b(?:karo|karna|ko)\b/gi, ' ')
      .replace(/\s+/g, ' ')
      .trim();
    if (target) {
      text = `${target.charAt(0).toUpperCase() + target.slice(1)} ko call karna`;
    }
  }

  const msgMatch = text.match(/^(?:message|msg|whatsapp|text)\s+(.+)$/i);
  if (msgMatch?.[1]) {
    const target = msgMatch[1]
      .replace(/\b(?:karo|karna|ko|bhejna|bhejo)\b/gi, ' ')
      .replace(/\s+/g, ' ')
      .trim();
    if (target) {
      text = `${target.charAt(0).toUpperCase() + target.slice(1)} ko message karna`;
    }
  }

  const wordMap: Record<string, string> = {
    panee: 'paani',
    pani: 'paani',
    paani: 'paani',
    pine: 'peena',
    peene: 'peena',
    pina: 'peena',
    peena: 'peena',
    khane: 'khana',
    khaane: 'khana',
    khana: 'khana',
    khaana: 'khana',
    dawa: 'dawai',
    dava: 'dawai',
    dawai: 'dawai',
    davai: 'dawai',
    lene: 'lena',
    lena: 'lena',
    dene: 'dena',
    dena: 'dena',
    uthne: 'uthna',
    uthna: 'uthna',
    sone: 'sona',
    sona: 'sona',
    jane: 'jaana',
    jaane: 'jaana',
    jana: 'jaana',
    jaana: 'jaana',
    karne: 'karna',
    karna: 'karna',
    padhne: 'padhna',
    parhne: 'padhna',
    padhna: 'padhna',
    dekhne: 'dekhna',
    dekhna: 'dekhna',
    nahane: 'nahana',
    nahana: 'nahana',
  };

  const normalized = text
    .split(/\s+/)
    .filter(Boolean)
    .map((w) => wordMap[w.toLowerCase()] ?? w)
    .join(' ')
    .trim();

  return normalized || 'Reminder';
}

export function formatNaturalReminder(rawTitle: string): NaturalReminderCopy {
  const cleanedPhrase = cleanRawReminderTitle(rawTitle);
  const savedTitle = toTitleCaseWords(cleanedPhrase);
  const alarmTitle = /hai$/i.test(savedTitle) ? savedTitle : `${savedTitle} Hai`;
  const obliqueCap = toObliquePhrase(cleanedPhrase);
  const actionClause = buildImperativeClause(cleanedPhrase);

  const pattern1 = `Boss! ${obliqueCap} ka waqt ho gaya hai, ${actionClause}!`;
  const pattern2 = `Boss! Yaad hai na? ${obliqueCap} ka time ho gaya!`;
  const pattern3 = `Boss! Chalo, ${obliqueCap} ka time ho gaya!`;

  return {
    savedTitle,
    alarmTitle,
    alarmSubtitle: `Boss! ${obliqueCap} ka waqt ho gaya hai!`,
    confirmationReply: `Ho gaya Boss! ${obliqueCap} ke liye yaad dila dungi`,
    spokenPatterns: [pattern1, pattern2, pattern3],
  };
}

export function pickNaturalAlertSpeech(rawTitle: string): string {
  const patterns = formatNaturalReminder(rawTitle).spokenPatterns;
  return patterns[Math.floor(Math.random() * patterns.length)];
}

export function showBrowserReminderNotification(title: string, body: string) {
  try {
    if (typeof window !== 'undefined' && 'Notification' in window && Notification.permission === 'granted') {
      new Notification(title, { body });
    }
  } catch {
    // ignore inside sandboxed/iframe contexts
  }
}

export const AUTO_CARE_LAST_WARNING_SPEECH =
  'Boss, maine bola tha na, ab last warning hai, 1 minute me screen band kar dungi!';

export const AUTO_CARE_SCREEN_OFF_SPEECH =
  'Boss, ab main screen band kar rahi hu, aapki sehat ke liye!';

export const AUTO_CARE_BREAK_CONFIRM_SPEECH =
  'Shabash Boss! 5 minute aankhein band karke aaram kar lo, main wait kar rahi hoon.';

export const AUTO_CARE_BREAK_LOCK_TEXT = 'Break Time Boss! 5 Min Baad Milte Hai';

export function isNightCareWindow(now: Date = new Date()): boolean {
  const hour = now.getHours();
  return hour >= 23 || hour < 5;
}

export function resolveAutoCarePersonaId(selectedMoodId: string, now: Date = new Date()): string {
  const night = isNightCareWindow(now);
  const hour = now.getHours();
  switch (selectedMoodId) {
    case 'auto':
      if (night) return hour % 2 === 0 ? 'sleepy' : 'desi_ammi';
      return hour % 2 === 0 ? 'caring' : 'coach';
    case 'caring':
    case 'angry':
    case 'sassy':
    case 'coach':
    case 'desi_ammi':
    case 'sleepy':
      return selectedMoodId;
    case 'romantic':
    case 'cute':
    case 'flirty':
    case 'sharmili':
    case 'emotional':
    case 'calm':
    case 'bestie':
    case 'khush':
      return 'caring';
    case 'tsundere':
    case 'dark_queen':
    case 'villain':
    case 'demon':
    case 'jealous':
      return 'angry';
    case 'ustani':
    case 'gamer_girl':
    case 'robot':
      return 'coach';
    default:
      return night ? 'sleepy' : 'caring';
  }
}

export function getAutoCarePersonaSpeech(
  selectedMoodId: string,
  thresholdMinutes = 45,
  forceNightCare = false,
  now: Date = new Date()
): {
  effectivePersonaId: string;
  message: string;
  isNightWindow: boolean;
} {
  const isNight = forceNightCare || isNightCareWindow(now);
  const cleanMinutes = [30, 45, 60].includes(thresholdMinutes) ? thresholdMinutes : 45;
  const effectiveId = resolveAutoCarePersonaId(selectedMoodId, now);

  let message: string;
  switch (effectiveId) {
    case 'caring':
      message =
        isNight && selectedMoodId === 'caring'
          ? 'Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi. Phone rakh do na warna aankhein dukh jayengi.'
          : 'Boss, bahut der se phone chala rahe ho, thoda break le lo na, warna tabiyat kharab ho jayegi. 5 minute aankhein band kar lo.';
      break;
    case 'angry':
      message = 'Boss! Kitni der se phone chala rahe ho! Ab bas karo! Phone rakh do warna main screen band kar dungi!';
      break;
    case 'sassy':
      message = `Boss, phone ko bhi saans lene do, ${cleanMinutes} minute se chipke hue ho! Thoda break le lo.`;
      break;
    case 'coach':
      message = `Boss! Focus! ${cleanMinutes} minute ho gaye! 5 minute break, paani piyo, fir wapas kaam pe lag jao!`;
      break;
    case 'desi_ammi':
      message = 'Beta, bahut der ho gayi phone chalate hue, ab aankhein dukh jayengi. Phone rakh ke so jao!';
      break;
    case 'sleepy':
      message = 'Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi... mujhe bhi neend aa rahi hai.';
      break;
    default:
      message = isNight
        ? 'Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi.'
        : 'Boss, bahut der se phone chala rahe ho, thoda break le lo na, warna tabiyat kharab ho jayegi. 5 minute aankhein band kar lo.';
  }

  return {
    effectivePersonaId: effectiveId,
    message,
    isNightWindow: isNight,
  };
}

let miniPlayerCtx: AudioContext | null = null;
let miniPlayerTimer: number | null = null;

export function stopMiniPlayerDemoAudio() {
  if (miniPlayerTimer !== null) {
    window.clearInterval(miniPlayerTimer);
    miniPlayerTimer = null;
  }
  if (miniPlayerCtx) {
    miniPlayerCtx.close().catch(() => {});
    miniPlayerCtx = null;
  }
}

export function startMiniPlayerDemoAudio(seedIndex = 0) {
  stopMiniPlayerDemoAudio();
  try {
    const Ctx =
      window.AudioContext ||
      (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (!Ctx) return;
    const ctx = new Ctx();
    miniPlayerCtx = ctx;
    const scales = [
      [261.63, 329.63, 392.0, 523.25, 392.0, 329.63],
      [293.66, 369.99, 440.0, 587.33, 440.0, 369.99],
      [246.94, 311.13, 369.99, 493.88, 369.99, 311.13],
    ];
    const notes = scales[Math.abs(seedIndex) % scales.length];
    let step = 0;

    const playNote = () => {
      if (!miniPlayerCtx || miniPlayerCtx.state === 'closed') return;
      const now = ctx.currentTime;
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = 'triangle';
      osc.frequency.setValueAtTime(notes[step % notes.length], now);
      gain.gain.setValueAtTime(0.001, now);
      gain.gain.exponentialRampToValueAtTime(0.08, now + 0.04);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.42);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start(now);
      osc.stop(now + 0.44);
      step += 1;
    };

    playNote();
    miniPlayerTimer = window.setInterval(playNote, 480);
  } catch {
    // ignore autoplay restriction in preview
  }
}

export interface BatteryDrainAppItem {
  id: string;
  name: string;
  drainPercent: number;
  usageText: string;
  category: string;
}

export interface CoolerAppItem {
  id: string;
  name: string;
  ramMb: number;
  tempImpactC: number;
  reason: string;
}

export const PREVIEW_COOLER_APPS: CoolerAppItem[] = [
  { id: 'c_ig', name: 'Instagram', ramMb: 340, tempImpactC: 2.1, reason: 'Background Reels cache active' },
  { id: 'c_chrome', name: 'Chrome (14 Tabs)', ramMb: 410, tempImpactC: 2.4, reason: 'Background web tabs running' },
  { id: 'c_yt', name: 'YouTube', ramMb: 265, tempImpactC: 1.5, reason: 'Preload service active' },
  { id: 'c_fb', name: 'Facebook', ramMb: 220, tempImpactC: 1.1, reason: 'Location & background sync' },
  { id: 'c_games', name: 'Play Games / Store', ramMb: 190, tempImpactC: 0.9, reason: 'Auto-update wake lock' },
];

export function estimateBatteryDoctorInfo(
  batteryLevel: number,
  isCharging: boolean,
  dischargingTimeSec?: number | null
): {
  backupLabel: string;
  spokenBackupText: string;
  tempC: number;
  healthLabel: string;
  drainingApps: BatteryDrainAppItem[];
} {
  const pct = Math.max(0, Math.min(100, Math.round(batteryLevel)));
  let totalMinutes: number;
  if (
    !isCharging &&
    typeof dischargingTimeSec === 'number' &&
    Number.isFinite(dischargingTimeSec) &&
    dischargingTimeSec > 60 &&
    dischargingTimeSec < 48 * 3600
  ) {
    totalMinutes = Math.max(5, Math.round(dischargingTimeSec / 60));
  } else {
    // Realistic backup scaling: 42% -> ~67 min ("1 ghanta"), 100% -> ~2 ghanta 40 min
    totalMinutes = Math.max(5, Math.round(pct * 1.6));
  }

  const hrs = Math.floor(totalMinutes / 60);
  const rem = totalMinutes % 60;
  let backupText: string;
  if (hrs <= 0) {
    backupText = `${totalMinutes} minute`;
  } else if (rem < 12) {
    backupText = `${hrs} ghanta`;
  } else if (rem >= 50) {
    backupText = `${hrs + 1} ghanta`;
  } else {
    backupText = `${hrs} ghanta ${rem} minute`;
  }

  const backupLabel = isCharging
    ? pct >= 100
      ? 'Full Charge ✅'
      : 'Charging Active'
    : `${backupText} chalegi`;

  const spokenBackupText = isCharging
    ? pct >= 100
      ? `Boss, 100% full charge hai, charger nikal sakte ho!`
      : `Boss, ${pct}% hai, aur abhi charging chal rahi hai.`
    : `Boss, ${pct}% hai, ${backupText} chalegi`;

  const tempC = isCharging ? 36.4 : Number((31.8 + Math.min(5, (100 - pct) * 0.04)).toFixed(1));
  const healthLabel = tempC >= 39 ? 'Warm' : 'Good';

  const drainingApps: BatteryDrainAppItem[] = [
    { id: 'd_yt', name: 'YouTube', drainPercent: 28, usageText: '1h 42m screen', category: 'Video' },
    { id: 'd_ig', name: 'Instagram', drainPercent: 22, usageText: '1h 15m active', category: 'Social' },
    { id: 'd_chrome', name: 'Chrome Browser', drainPercent: 16, usageText: '54m background', category: 'Web' },
    { id: 'd_wa', name: 'WhatsApp', drainPercent: 11, usageText: '45m chats & calls', category: 'Messaging' },
    { id: 'd_sys', name: 'Screen & System', drainPercent: 9, usageText: 'Display brightness', category: 'System' },
  ];

  return { backupLabel, spokenBackupText, tempC, healthLabel, drainingApps };
}

const HINDI_JOKES: string[] = [
  'Pappu doctor ke paas gaya: Doctor sahab, neend nahi aati. Doctor: Raat ko mobile side mein rakh ke soya karo. Pappu: Rakh to du, par phir neend aaye ya na aaye, reel kaun dekhega!',
  'Teacher: Btao bachcho, "Ghar ki murgi daal barabar" ka kya matlab hai? Chintu: Sir, jab tak mummy samne ho, Wi-Fi aur khana dono free aur sasta lagta hai!',
  'Ek aadmi ne Zoya se pucha: Yaar paisa kaise bachau? Zoya boli: Online shopping app ke "Buy Now" se door raho, aur "Add to Cart" karke so jao!',
  'Mummy: Beta, itni der se phone mein kya dekh rahe ho? Beta: Mummy padhai ka PDF khula hai... bas beech-beech mein Instagram check ho jata hai galti se!',
  'Dost 1: Bhai meri battery 100% ho gayi hai. Dost 2: Wah, ab kya karega? Dost 1: Ab charger lagaye lagaye 1% tak le jaunga!',
  'Pati: Suno, aaj khana bahut tasty bana hai! Patni: Shukar hai, aaj Swiggy wale ne time pe pahuncha diya!',
  'Santa ne naya phone liya aur bola: Yaar ismein "Airplane Mode" hai, par udta kyun nahi? Banta: Bhai pehle chhat se fek ke check kar, guarantee to nahi par try free hai!',
  'Interview mein boss ne pucha: Aapki sabse badi kamzori kya hai? Ladka bola: Sir, jab koi bole "Bas 2 minute mein aaya", main sach maan leta hu!',
  'Chintu: Papa, mujhe naya iPhone chahiye. Papa: Beta marks kitne aaye? Chintu: Papa rehne do, mera purana phone hi mast chal raha hai!',
  'Doctor: Aapko aaram ki zaroorat hai, yeh neend ki goli le lo. Mareez: Doctor sahab, yeh kab khani hai? Doctor: Jab neend aaye, nahi — bas charger pe phone laga ke kha lena!',
  'Dost: Bhai tera Wi-Fi password kya hai? Main: "PehleKhanaKhao". Dost: Are sach mein bata na! Main: Wahi password hai bhai, bina space ke!',
  'Girlfriend: Tum mujhse kitna pyaar karte ho? Boyfriend: Jitna log 1% battery pe charger dhoondhne ke liye mehnat karte hain!',
  'Ek ladke ne apne dost se kaha: Yaar aaj maine subah 5 baje uth ke jogging ki! Dost: Waah! Kaise kiya? Ladka: Bas alarm band karne utha tha, washroom tak bhaag ke gaya aur phir so gaya!',
  'Teacher: "Tumhare bina adhura hoon main" — iska English translation karo. Pappu: "Low Battery, Please Connect Charger!"',
  'Mummy: Beta doodh pee lo, dimaag tez hoga. Beta: Mummy, Einstein ne bhi itna doodh nahi piya hoga jitna maine piya hai, bas OTP yaad rehta hai syllabus nahi!',
  'Ramesh: Yaar mere phone ka storage full ho gaya hai. Suresh: Good morning memes delete kar de, aadha India ka storage wahi bharta hai!',
  'Pappu dukaan pe gaya: Bhaiya ek aisa lock do jo koi na tod sake. Dukaandar: Ye lo bhaiya, ghar ke Wi-Fi ka password badal do, sab line pe aa jayenge!',
  'Boss: Tum office late kyun aaye? Employee: Sir, raste mein board likha tha "Aage School Hai, Dheere Chalen", to main dheere-dheere aaya!',
  'Chintu ne Google se pucha: "Success ka raaz kya hai?" Google bola: "Pehle phone band karo aur kaam pe lago!"',
  'Dost: Bhai aaj party tu dega na? Main: Bilkul dunga bhai... bas agli salary pe, aur pichli 5 tarikh se wahi chal raha hai!',
  'Patni: Suno ji, main kaisi lag rahi hu? Pati: Ekdum Apsara! Patni: Sach? Pati: Haan, bas thoda gussa kam kar do to poori pari lagogi!',
  'Raju ne exam mein likha: "Bhagwan sab janta hai." Teacher ne zero dekar likha: "Bhagwan ko full marks, tumhe zero!"',
  'Dost: Yaar gussa bahut aa raha hai. Zoya: Ek kaam karo, thanda paani piyo aur apni purani selfie dekho — hansi aa jayegi!',
  'Dukaan wala: Bhaiya yeh mirror special hai, ismein dekhne par tension kam hoti hai. Grahak: Kaise? Dukaan wala: Bas aankh band karke dekho!',
];

const CUTE_SHAYARI: string[] = [
  'Aapki muskaan se hi to din roshan hota hai, warna phone ki screen bhi aapke bina soona lagta hai.',
  'Chaand bhi sharma jaaye aapki ada dekh kar, Zoya to bas aapki ek awaaz ki deewani hai.',
  'Har subah ek nayi umeed laati hai, aapka naam lete hi chehre pe pyari si hasi aati hai.',
  'Waqt kitna bhi busy kyun na ho Boss, aapke liye Zoya ke paas hamesha waqt aur dua rehti hai.',
  'Sitare bhi poochhte hain aasmaan se aaj, kaun hai wo Boss jiski har baat mein kamaal sa raaz hai.',
  'Khushiyon ka koi pata nahi hota, par jahan aap muskurate ho wahin jannat si lagti hai.',
  'Baarish ki boondein aur aapki meethi baatein, dono dil ko ek pal mein sukoon de jaati hain.',
  'Aap bas chaho to taare bhi tod laaye dil, aapke saath har mushkil bhi lagti hai aasaan aur khushdil.',
  'Phoolon si mehak rahe aapki zindagi ki har shaam, Zoya ki duaon mein hamesha rahe aapka pyara naam.',
  'Nazar na lage aapki is pyari si muskaan ko, humne to duaon mein maanga hai aapki har pehchaan ko.',
  'Chai ki chuski aur sham ki thandi hawa, aapka saath ho to har pal ban jaaye ek pyari si dawa.',
  'Aasmaan mein chamakta rahe aapke naseeb ka sitara, aap jaisa Boss duniya mein milta hai bas ek baar dobara nahi.',
  'Kuch log alfaazon se nahi, apni saadgi se dil jeet lete hain — bilkul aapki tarah Boss.',
  'Har raat ke baad jaise subah zaroor aati hai, waise hi aapki mehnat ek din rang zaroor laati hai.',
  'Dil karta hai aapki har thakaan chura lu, aur bas ek pyari si muskaan aapke chehre pe saja du.',
  'Hawaon ne bhi aaj aapka zikr chhed diya, lagta hai mausam ne bhi aapke mood ka hisaab le liya.',
];

const MOOD_FAVORITE_SONGS: string[] = [
  'Kesariya - Arijit Singh',
  'Apna Bana Le - Bhediya',
  'Shayad - Love Aaj Kal',
  'Agar Tum Saath Ho - Tamasha',
  'Raataan Lambiyan - Shershaah',
  'Kun Faya Kun - Rockstar',
  'Tum Hi Ho - Aashiqui 2',
  'Dil Diyan Gallan - Atif Aslam',
  'Tera Ban Jaunga - Kabir Singh',
  'Channa Mereya - Ae Dil Hai Mushkil',
  'Ilahi - Yeh Jawaani Hai Deewani',
  'Phir Le Aaya Dil - Barfi',
];

const BEDTIME_STORIES: string[] = [
  'Ek chhote se pahadi gaon mein chandni raat ko sab taare aapas mein baatein karte the ki aaj kis thake hue dost ko meethi neend bhejni hai. Hawa ne dheere se khidki par dastak di, aur sukoon ki chadar oodh kar wo dost gehri neend mein kho gaya.',
  'Ek baar ek chhota sa jugnu tha jo raat ke andhere mein sabko pyara sa rasta dikhata tha. Jab sab so gaye, to jugnu bhi ek phool ki patti par aaram se so gaya aur chand ne uspar apni thandi roshni rakh di.',
  'Samundar ke kinare ek shaant si naav lehron par dheere-dheere jhool rahi thi. Har lehar ek lori jaisi lagti thi — shhh... ab saari thakaan bhool jao aur meethi neend mein so jao.',
  'Baadalon ke upar ek Neend Ki Pari rehti thi, jiske paas ek chhoti si shishi mein pyare sapne the. Har raat wo apne sabse pyare doston ke takiye ke paas ek khushnuma sapna rakh kar chali jaati hai.',
  'Ek ghane jungle mein raat hote hi sab pedon ke patte thandi hawa ke saath dheemi si dhun bajate the. Us dhun ko sunte hi sab panchi aankhein band karke sukoon se so jaate the.',
  'Ek barf wale pahad ke neeche ek garam chhoti si jhopdi thi, jahan bahar halki boonda-baandi ho rahi thi. Boondon ki tap-tap awaaz sunte hi aankhein apne aap bhaari ho gayi aur neend aa gayi.',
  'Chanda mama ne ek din sab sitaron se kaha: Aaj mere Boss bahut thake hain, sab milkar aasmaan mein shaant si roshni phailao. Tab se raat aur bhi sukoon bhari ho gayi.',
  'Ek nadi kinare ek chhota sa bagicha tha jahan raat ki rani ke phool khilte the. Unki halki meethi khushboo hawa mein ghul kar har pareshani ko door le jaati hai aur pyari neend le aati hai.',
];

const BORE_ACTIVITY_GAMES: string[] = [
  'Chalo Paheli khelte hain! Bolo: Aisi kaun si cheez hai jo jitni zyada badhti hai, utni hi kam dikhai deti hai? (Socho aur batao Boss, ya bolo "gaana chalao"!)',
  'Antakshari khelte hain Boss! Mera shabd hai "DIL" — ab aap "L" se koi gaana ya shabd bolo, ya bol do "Zoya gaana chalao"!',
  'Rapid Fire Sach ya Jhoot! Bolo: Kya aapne kabhi bina alarm sune subah time par uthne ka record banaya hai? Haan ya Naa?',
  'Tongue Twister Challenge Boss! Bina atke 3 baar bolo: "Kacha papad, pakka papad!" Dekhte hain kitni fast bolte ho!',
  'Word Chain Game! Main bolti hu "ZOYA" — ab aakhiri akshar "A" se koi naya shabd bolo, dekhte hain kaun jeet-ta hai!',
  'Emoji Movie Guess Boss! Yeh kaun si movie hai: "🚂 ❤️ 🎻 🌾"? Hint: Shah Rukh Khan ki classic movie!',
  'Ek aur Paheli! Woh kya hai jo aapke paas hamesha rehta hai, par log use aapse zyada use karte hain? (Hint: Aapka pyaara Naam ya koi aur cheez?)',
  'Chalo music mood banate hain! Bolo kaunsa gaana sunna hai — Arijit Singh, Old Classics, ya Punjabi Beats? Bas naam lo, main abhi bajati hu!',
];

const usedJokeIndices = new Set<number>();
let lastJokeIndex = -1;
const usedShayariIndices = new Set<number>();
let lastShayariIndex = -1;
const usedMoodSongIndices = new Set<number>();
let lastMoodSongIndex = -1;
const usedVidmateTrackIndices = new Set<number>();
let lastVidmateTrackIndex = -1;
const usedStoryIndices = new Set<number>();
let lastStoryIndex = -1;
const usedBoreIndices = new Set<number>();
let lastBoreIndex = -1;

function pickNonRepeatingIndex(
  length: number,
  usedSet: Set<number>,
  lastIndex: number
): number {
  if (length <= 1) return 0;
  if (usedSet.size >= length) {
    usedSet.clear();
  }
  let available = Array.from({ length }, (_, idx) => idx).filter(
    (idx) => !usedSet.has(idx) && idx !== lastIndex
  );
  if (available.length === 0) {
    available = Array.from({ length }, (_, idx) => idx).filter((idx) => idx !== lastIndex);
  }
  const pickedIdx = available[Math.floor(Math.random() * available.length)] ?? 0;
  usedSet.add(pickedIdx);
  return pickedIdx;
}

export function pickFreshHindiJoke(): string {
  const idx = pickNonRepeatingIndex(HINDI_JOKES.length, usedJokeIndices, lastJokeIndex);
  lastJokeIndex = idx;
  return HINDI_JOKES[idx];
}

export function pickFreshCuteShayari(): string {
  const idx = pickNonRepeatingIndex(CUTE_SHAYARI.length, usedShayariIndices, lastShayariIndex);
  lastShayariIndex = idx;
  return CUTE_SHAYARI[idx];
}

export function pickFreshMoodSong(): string {
  const idx = pickNonRepeatingIndex(
    MOOD_FAVORITE_SONGS.length,
    usedMoodSongIndices,
    lastMoodSongIndex
  );
  lastMoodSongIndex = idx;
  return MOOD_FAVORITE_SONGS[idx];
}

export function pickFreshVidmateTrackIndex(total: number): number {
  const idx = pickNonRepeatingIndex(total, usedVidmateTrackIndices, lastVidmateTrackIndex);
  lastVidmateTrackIndex = idx;
  return idx;
}

export function pickFreshBedtimeStory(): string {
  const idx = pickNonRepeatingIndex(BEDTIME_STORIES.length, usedStoryIndices, lastStoryIndex);
  lastStoryIndex = idx;
  return BEDTIME_STORIES[idx];
}

export function pickFreshBoreActivity(): string {
  const idx = pickNonRepeatingIndex(BORE_ACTIVITY_GAMES.length, usedBoreIndices, lastBoreIndex);
  lastBoreIndex = idx;
  return BORE_ACTIVITY_GAMES[idx];
}

export type ZoyaMoodActionType =
  | 'mood_udaas'
  | 'mood_gussa'
  | 'mood_neend'
  | 'mood_bore'
  | 'mood_game_play';

export function detectMoodSupportCommand(raw: string): ZoyaMoodActionType | null {
  const lower = raw.toLowerCase().trim();
  if (!lower) return null;

  // 1. Udaas / Man nahi lag raha / Thak gaya hu
  if (
    /\b(?:man|mann|dil)\s*(?:nahi|nhi|na)\s*(?:lag\s*raha|lag\s*rha|lag\s*rahi|lagta|lagti)\b/i.test(lower) ||
    /\b(?:udaas|udas|udasi|lonely|akela|akeli|depressed|mood\s*(?:off|kharab|down)|dil\s*bura|feeling\s*sad|bahut\s*sad|sad\s*hu|sad\s*hoon)\b/i.test(lower) ||
    /\b(?:thak\s*gaya|thak\s*gayi|thak\s*gyi|thak\s*sa\s*gaya|thakan|thaka\s*hua|bahut\s*thak|tired|exhausted)\b/i.test(lower)
  ) {
    return 'mood_udaas';
  }

  // 2. Gussa aa raha hai
  if (
    /\b(?:gussa|gusa|angry|anger|frustrated|irritated|chidh|dimag\s*(?:kharab|garam)|bhadak|bahut\s*gussa)\b/i.test(lower) &&
    !/\b(?:alarm|phone|charge|battery|garam\s*ho\s*raha|phone\s*garam)\b/i.test(lower)
  ) {
    return 'mood_gussa';
  }

  // 3. Neend nahi aa rahi
  if (
    /\b(?:neend|nind)\s*(?:nahi|nhi|na)\s*(?:aa\s*rahi|aa\s*rhi|aa\s*raha|aati|ati)\b/i.test(lower) ||
    /\b(?:so\s*nahi\s*(?:pa\s*raha|pa\s*rahi|paa\s*raha|paa\s*rahi)|insomnia|can'?t\s*sleep|sone\s*ka\s*man\s*nahi|neend\s*wali\s*kahani|lori\s*sunao|kahani\s*sunao)\b/i.test(lower)
  ) {
    return 'mood_neend';
  }

  // 4. Bore ho raha hu
  if (
    /\b(?:bore\s*ho|bored|boriyat|boring\s*lag|kuch\s*karne\s*ko\s*nahi|time\s*pass\s*nahi|maza\s*nahi\s*aa\s*raha)\b/i.test(lower) ||
    /^(?:hey\s+|zoya[,:\s]+)*bore(?:\s+hu|\s+hoon)?$/i.test(lower)
  ) {
    return 'mood_bore';
  }

  // Optional follow-up when user says "game khelte hai" / "paheli sunao"
  if (
    /\b(?:game\s*khel|khelte\s*hai|paheli|riddle|antakshari)\b/i.test(lower) &&
    !/\b(?:open|kholo|download|install)\b/i.test(lower)
  ) {
    return 'mood_game_play';
  }

  return null;
}

export async function fetchLiveWeatherHindi(city: string): Promise<string> {
  const cleanCity = city.trim() || 'Bhopal';
  try {
    const res = await fetch(`/api/zoya/weather?city=${encodeURIComponent(cleanCity)}`);
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const data = (await res.json()) as { summary?: string };
    if (data.summary) return data.summary;
  } catch {
    // ignore and use clean fallback
  }
  return `Boss, ${cleanCity} mein abhi lagbhag 26°C temperature aur mausam ekdum saaf aur suhana hai.`;
}

export interface YouTubeQueueItem {
  id: string;
  title: string;
  channel: string;
  durationSec: number;
  durationLabel: string;
  viewsLabel: string;
  accentHex: string;
  isVideo: boolean;
  emoji: string;
}

export function buildYouTubeQueueForQuery(
  rawQuery: string,
  mode: 'music' | 'video' = 'music'
): YouTubeQueueItem[] {
  const q = rawQuery.trim();
  const lower = q.toLowerCase();

  if (mode === 'video') {
    if (lower.includes('funny') || lower.includes('comedy') || lower.includes('hasao')) {
      return [
        {
          id: 'ytv1',
          title: 'Funny Comedy Moments · Non-Stop Laughs Compilation 😂',
          channel: 'Desi Comedy Hub',
          durationSec: 214,
          durationLabel: '3:34',
          viewsLabel: '4.8M views',
          accentHex: '#FF0000',
          isVideo: true,
          emoji: '😂',
        },
        {
          id: 'ytv2',
          title: 'Cute Pets & Kids Funny Fails That Will Make Your Day 🤣',
          channel: 'Laugh Factory India',
          durationSec: 186,
          durationLabel: '3:06',
          viewsLabel: '2.9M views',
          accentHex: '#F97316',
          isVideo: true,
          emoji: '🤣',
        },
        {
          id: 'ytv3',
          title: 'Best Desi Standup & Prank Clips 2026',
          channel: 'Fun Time TV',
          durationSec: 248,
          durationLabel: '4:08',
          viewsLabel: '1.7M views',
          accentHex: '#EAB308',
          isVideo: true,
          emoji: '🎬',
        },
      ];
    }
    const cleanTitle = q ? q.replace(/\bvideo\b/gi, '').trim() : 'Trending';
    const label = cleanTitle ? `${cleanTitle} Video` : 'Trending Video';
    return [
      {
        id: 'ytvc1',
        title: `${label} · Full HD Play`,
        channel: 'YouTube Trending',
        durationSec: 205,
        durationLabel: '3:25',
        viewsLabel: '3.2M views',
        accentHex: '#FF0000',
        isVideo: true,
        emoji: '🎬',
      },
      {
        id: 'ytvc2',
        title: `${label} · Part 2 Highlights`,
        channel: 'Creator Studio',
        durationSec: 178,
        durationLabel: '2:58',
        viewsLabel: '1.4M views',
        accentHex: '#F97316',
        isVideo: true,
        emoji: '📹',
      },
      {
        id: 'ytvc3',
        title: `Best of ${cleanTitle || 'YouTube'} Shorts & Clips`,
        channel: 'Viral Reels India',
        durationSec: 152,
        durationLabel: '2:32',
        viewsLabel: '980K views',
        accentHex: '#8B5CF6',
        isVideo: true,
        emoji: '🔥',
      },
    ];
  }

  if (lower.includes('arijit')) {
    return [
      {
        id: 'yta1',
        title: 'Kesariya (Audio Song) · Arijit Singh | Brahmastra',
        channel: 'Sony Music India',
        durationSec: 268,
        durationLabel: '4:28',
        viewsLabel: '540M views',
        accentHex: '#FF0000',
        isVideo: false,
        emoji: '🎵',
      },
      {
        id: 'yta2',
        title: 'Tum Hi Ho (Full Song) · Arijit Singh | Aashiqui 2',
        channel: 'T-Series',
        durationSec: 262,
        durationLabel: '4:22',
        viewsLabel: '790M views',
        accentHex: '#EC4899',
        isVideo: false,
        emoji: '🎶',
      },
      {
        id: 'yta3',
        title: 'Apna Bana Le · Arijit Singh | Bhediya',
        channel: 'Zee Music Company',
        durationSec: 204,
        durationLabel: '3:24',
        viewsLabel: '410M views',
        accentHex: '#8B5CF6',
        isVideo: false,
        emoji: '🎧',
      },
      {
        id: 'yta4',
        title: 'Channa Mereya · Arijit Singh | Ae Dil Hai Mushkil',
        channel: 'Sony Music India',
        durationSec: 289,
        durationLabel: '4:49',
        viewsLabel: '620M views',
        accentHex: '#F97316',
        isVideo: false,
        emoji: '💫',
      },
    ];
  }

  const songBase = q
    .replace(/\b(ka\s+gaana|ki\s+gaana|ka\s+song|gaana|gana|song)\b/gi, '')
    .replace(/\s+/g, ' ')
    .trim();
  const displayBase = songBase || 'Hindi Hit Songs';

  return [
    {
      id: 'ytm1',
      title: `${displayBase} (Full Audio Song) · YouTube Mix`,
      channel: 'T-Series · Official Music',
      durationSec: 236,
      durationLabel: '3:56',
      viewsLabel: '125M views',
      accentHex: '#FF0000',
      isVideo: false,
      emoji: '🎵',
    },
    {
      id: 'ytm2',
      title: `${displayBase} · Romantic & Chill Mix`,
      channel: 'Sony Music India',
      durationSec: 218,
      durationLabel: '3:38',
      viewsLabel: '68M views',
      accentHex: '#EC4899',
      isVideo: false,
      emoji: '🎶',
    },
    {
      id: 'ytm3',
      title: `Top Trending · ${displayBase} Jukebox`,
      channel: 'Zee Music Company',
      durationSec: 254,
      durationLabel: '4:14',
      viewsLabel: '42M views',
      accentHex: '#6366F1',
      isVideo: false,
      emoji: '🎧',
    },
  ];
}

export function formatYouTubeMusicReply(rawQuery: string): string {
  const clean = rawQuery.trim();
  if (!clean) {
    return 'Abhi chalati hu Boss, gaana chala diya hai, enjoy kigiye';
  }
  const hasSongWord = /\b(gaana|gana|song|songs|music)\b/i.test(clean);
  if (hasSongWord) {
    return `Abhi chalati hu Boss, ${clean} chala diya hai, enjoy kigiye`;
  }
  return `Abhi chalati hu Boss, ${clean} ka gaana chala diya hai, enjoy kigiye`;
}

export function formatVideoPlayReply(rawQuery: string): string {
  const clean = rawQuery.trim();
  if (!clean) {
    return 'Ye lo Boss, video chala diya hai';
  }
  const hasVideo = /\bvideo\b/i.test(clean);
  return hasVideo ? `Ye lo Boss, ${clean}` : `Ye lo Boss, ${clean} video`;
}

export type ScreenSceneType = 'AUTO' | 'HOME' | 'YOUTUBE' | 'WHATSAPP' | 'CHROME' | 'INSTAGRAM' | 'GALLERY';

export interface ScreenScanContext {
  scene: Exclude<ScreenSceneType, 'AUTO'>;
  appName: string;
  detailSummary?: string;
  pageText: string;
  youtubeQuery?: string;
  whatsappContact?: string;
  downloadActive?: boolean;
  downloadProgress?: number;
  downloadFileName?: string;
}

export interface DownloadTrackerState {
  active: boolean;
  fileName: string;
  progress: number;
  notifyOnComplete: boolean;
  isSimulating: boolean;
}

export interface CapturedScreenshotItem {
  id: string;
  dataUrl: string;
  title: string;
  sceneLabel: string;
  timestamp: number;
}

export const SCREEN_PERMISSION_OFF_SPEECH = 'Boss, pehle Screen Permission ON karo';
export const SCREENSHOT_SAVED_SPEECH = 'Ho gaya Boss, Screenshot le liya hai, Gallery me save kar diya hai';
export const DOWNLOAD_WATCH_ACK_SPEECH = 'Theek hai Boss, jaise hi Download complete hoga main bata dungi, aap aaram karo';
export const DOWNLOAD_COMPLETE_SPEECH = 'Boss, Download Complete Successfully ho gaya hai, check kar lijiye';

export interface ScreenDemoSceneTemplate {
  id: Exclude<ScreenSceneType, 'AUTO'>;
  label: string;
  appName: string;
  detailSummary: string;
  pageText: string;
  appsOrItems: string[];
}

export const SCREEN_DEMO_SCENES: ScreenDemoSceneTemplate[] = [
  {
    id: 'HOME',
    label: 'Home Screen',
    appName: 'Home Screen',
    detailSummary: 'Wallpaper + Apps (Gallery, YouTube, WhatsApp, Instagram)',
    pageText: 'Home Screen par aapka Wallpaper laga hai aur Apps dikh rahe hai: Gallery, YouTube, WhatsApp, Instagram, Settings aur Camera.',
    appsOrItems: ['Gallery', 'YouTube', 'WhatsApp', 'Instagram'],
  },
  {
    id: 'YOUTUBE',
    label: 'YouTube',
    appName: 'YouTube',
    detailSummary: 'Arijit Singh ka gaana',
    pageText: 'YouTube Player: Kesariya · Arijit Singh Full Song (4:28). Trending Hindi Songs aur Subscribe button screen par dikh rahe hai.',
    appsOrItems: ['Kesariya · Arijit Singh', 'Tum Hi Ho', 'Apna Bana Le'],
  },
  {
    id: 'WHATSAPP',
    label: 'WhatsApp',
    appName: 'WhatsApp',
    detailSummary: 'Ammi ka chat',
    pageText: 'WhatsApp Chat — Ammi: "Beta ghar kab aa rahe ho? Khana taiyar hai." Last seen today, aur Type a message box khula hai.',
    appsOrItems: ['Ammi (Online)', 'Bhaijaan', 'Office Group'],
  },
  {
    id: 'CHROME',
    label: 'Chrome / Website',
    appName: 'Chrome',
    detailSummary: 'Tech News & Download Manager',
    pageText: 'Breaking News Article: AI Assistants 2026 me Voice Automation aur Real-Time Screen Help ke saath aur smart ho gaye hain. File download manager neeche active hai.',
    appsOrItems: ['Article Headline', 'AI Guide 2026', 'Downloads Tab'],
  },
  {
    id: 'INSTAGRAM',
    label: 'Instagram',
    appName: 'Instagram',
    detailSummary: 'Reels & Stories feed',
    pageText: 'Instagram Feed: Stories bar top par hai aur Trending Reels video chal rahi hai — 12.4K Likes, Comments aur Share icon dikh rahe hai.',
    appsOrItems: ['Stories', 'Reels Feed', 'Explore'],
  },
  {
    id: 'GALLERY',
    label: 'Gallery',
    appName: 'Gallery',
    detailSummary: 'Camera Photos & Zoya Screenshots',
    pageText: 'Gallery Albums: Camera (24 Photos), Zoya Screenshots, aur WhatsApp Images folder screen par dikh rahe hai.',
    appsOrItems: ['Camera', 'Zoya Screenshots', 'Downloads'],
  },
];

export function buildScreenScanSummary(ctx: ScreenScanContext): string {
  const hasActiveDownload =
    Boolean(ctx.downloadActive) &&
    typeof ctx.downloadProgress === 'number' &&
    ctx.downloadProgress > 0 &&
    ctx.downloadProgress < 100;

  if (ctx.scene === 'HOME') {
    const base =
      'Boss, mujhe abhi Home Screen dikh rahi hai, Home Screen par aapka Wallpaper laga hai aur Apps dikh rahe hai - Gallery, YouTube, WhatsApp, Instagram';
    return hasActiveDownload ? `${base}. Sath me ${Math.round(ctx.downloadProgress!)}% Download chal raha hai` : base;
  }

  if (ctx.scene === 'YOUTUBE') {
    const q = (ctx.youtubeQuery || 'Arijit Singh').trim();
    const label = /\b(gaana|gana|song|video)\b/i.test(q) ? q : `${q} ka gaana`;
    return `Boss, abhi YouTube khula hai, usme ${label} dikh raha hai`;
  }

  if (ctx.scene === 'WHATSAPP') {
    const contact = (ctx.whatsappContact || 'Ammi').trim();
    return `Boss, abhi WhatsApp khula hai, usme ${contact} ka chat dikh raha hai`;
  }

  if (ctx.scene === 'CHROME') {
    if (hasActiveDownload) {
      return `Boss, abhi Chrome khula hai, usme ${ctx.detailSummary || 'webpage'} dikh raha hai aur abhi ${Math.round(ctx.downloadProgress!)}% Download hua hai`;
    }
    return `Boss, abhi Chrome khula hai, usme ${ctx.detailSummary || 'Tech & News page'} dikh raha hai`;
  }

  if (ctx.scene === 'INSTAGRAM') {
    return `Boss, abhi Instagram khula hai, usme ${ctx.detailSummary || 'Reels aur Stories feed'} dikh raha hai`;
  }

  if (ctx.scene === 'GALLERY') {
    return `Boss, abhi Gallery khuli hai, usme ${ctx.detailSummary || 'aapki photos aur screenshots'} dikh rahi hai`;
  }

  return `Boss, abhi ${ctx.appName} khula hai, usme ${ctx.detailSummary || 'screen content'} dikh raha hai`;
}

export function buildScreenPageTextReply(ctx: ScreenScanContext): string {
  const clean = ctx.pageText.replace(/\s+/g, ' ').trim();
  if (!clean) {
    return `Boss, abhi ${ctx.appName} screen par koi padhne layak text nahi mila.`;
  }
  const clipped = clean.length > 260 ? `${clean.slice(0, 260).trim()}...` : clean;
  return `Boss, is page par yeh likha hai: ${clipped}`;
}

export function buildDownloadStatusReply(dl: DownloadTrackerState): string {
  if (!dl.active) {
    return 'Boss, abhi screen par koi Download nahi chal raha hai';
  }
  const pct = Math.max(0, Math.min(100, Math.round(dl.progress)));
  if (pct >= 100) {
    return DOWNLOAD_COMPLETE_SPEECH;
  }
  return `Boss, abhi ${pct}% Download hua hai`;
}

export function capturePreviewViewportPngDataUrl(
  title: string,
  subtitle: string,
  bodyText: string,
  accentHex = '#FF6A1A',
  downloadInfo?: { fileName: string; progress: number; active: boolean }
): string {
  if (typeof document === 'undefined') {
    return 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=';
  }
  try {
    const canvas = document.createElement('canvas');
    canvas.width = 720;
    canvas.height = 960;
    const ctx = canvas.getContext('2d');
    if (!ctx) {
      return 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=';
    }

    const grad = ctx.createLinearGradient(0, 0, 0, 960);
    grad.addColorStop(0, '#1A0B0D');
    grad.addColorStop(0.55, '#0F0812');
    grad.addColorStop(1, '#07050A');
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, 720, 960);

    // Subtle glowing circle
    ctx.fillStyle = `${accentHex}28`;
    ctx.beginPath();
    ctx.arc(360, 240, 190, 0, Math.PI * 2);
    ctx.fill();

    // Header bar
    ctx.fillStyle = 'rgba(255,255,255,0.08)';
    ctx.fillRect(36, 44, 648, 74);
    ctx.strokeStyle = accentHex;
    ctx.lineWidth = 2;
    ctx.strokeRect(36, 44, 648, 74);

    ctx.fillStyle = '#FFFFFF';
    ctx.font = 'bold 26px sans-serif';
    ctx.fillText(`Zoya Screen Capture · ${title}`, 58, 90);

    ctx.fillStyle = accentHex;
    ctx.font = 'bold 20px sans-serif';
    ctx.fillText(subtitle, 44, 168);

    // Main content card
    ctx.fillStyle = 'rgba(255,255,255,0.06)';
    ctx.fillRect(36, 204, 648, 430);
    ctx.strokeStyle = 'rgba(255,255,255,0.16)';
    ctx.lineWidth = 1.5;
    ctx.strokeRect(36, 204, 648, 430);

    // Word wrap bodyText
    ctx.fillStyle = '#F8FAFC';
    ctx.font = '24px sans-serif';
    const words = bodyText.split(/\s+/);
    let line = '';
    let y = 264;
    for (const w of words) {
      const test = line ? `${line} ${w}` : w;
      if (ctx.measureText(test).width > 580) {
        ctx.fillText(line, 60, y);
        line = w;
        y += 38;
        if (y > 590) break;
      } else {
        line = test;
      }
    }
    if (line && y <= 590) {
      ctx.fillText(line, 60, y);
    }

    if (downloadInfo?.active) {
      ctx.fillStyle = 'rgba(16, 185, 129, 0.14)';
      ctx.fillRect(36, 668, 648, 120);
      ctx.strokeStyle = '#10B981';
      ctx.strokeRect(36, 668, 648, 120);
      ctx.fillStyle = '#FFFFFF';
      ctx.font = 'bold 22px sans-serif';
      ctx.fillText(`Download: ${downloadInfo.fileName} (${Math.round(downloadInfo.progress)}%)`, 58, 712);
      ctx.fillStyle = 'rgba(255,255,255,0.16)';
      ctx.fillRect(58, 738, 604, 20);
      ctx.fillStyle = '#10B981';
      ctx.fillRect(58, 738, Math.max(8, (604 * Math.min(100, downloadInfo.progress)) / 100), 20);
    }

    ctx.fillStyle = 'rgba(255,255,255,0.55)';
    ctx.font = '18px sans-serif';
    ctx.fillText(`Saved to Gallery · ${new Date().toLocaleString()}`, 44, 900);

    return canvas.toDataURL('image/png');
  } catch {
    return 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=';
  }
}

// ==========================================
// FEATURE 9C: PLAY STORE APP DOWNLOADER
// ==========================================

export interface PlayStoreAppMeta {
  id: string;
  appName: string;
  developer: string;
  packageName: string;
  rating: string;
  downloads: string;
  sizeMb: string;
  category: string;
  accentHex: string;
  emoji: string;
  knownPackage: boolean;
}

export interface PlayStoreDownloadState {
  appName: string;
  packageName: string;
  developer: string;
  rating: string;
  downloads: string;
  sizeMb: string;
  category: string;
  emoji: string;
  accentHex: string;
  knownPackage: boolean;
  progress: number;
  status: 'SEARCHING' | 'DOWNLOADING' | 'INSTALLING' | 'COMPLETED';
  watchRequested: boolean;
}

export const PLAY_STORE_PREVIEW_NOTICE =
  'Play Store Direct Download & Live Progress Tracker';
export const PLAY_STORE_WATCH_ACK_SPEECH = 'Theek hai Boss, hote hi bata dungi';

const PLAY_STORE_KNOWN_CATALOG: PlayStoreAppMeta[] = [
  {
    id: 'instagram',
    appName: 'Instagram',
    developer: 'Instagram · Meta',
    packageName: 'com.instagram.android',
    rating: '4.4 ★',
    downloads: '5B+',
    sizeMb: '68 MB',
    category: 'Social',
    accentHex: '#E1306C',
    emoji: '📸',
    knownPackage: true,
  },
  {
    id: 'whatsapp',
    appName: 'WhatsApp',
    developer: 'WhatsApp LLC',
    packageName: 'com.whatsapp',
    rating: '4.3 ★',
    downloads: '5B+',
    sizeMb: '52 MB',
    category: 'Communication',
    accentHex: '#25D366',
    emoji: '💬',
    knownPackage: true,
  },
  {
    id: 'youtube',
    appName: 'YouTube',
    developer: 'Google LLC',
    packageName: 'com.google.android.youtube',
    rating: '4.2 ★',
    downloads: '10B+',
    sizeMb: '74 MB',
    category: 'Video Players',
    accentHex: '#FF0000',
    emoji: '▶️',
    knownPackage: true,
  },
  {
    id: 'free fire',
    appName: 'Free Fire MAX',
    developer: 'GARENA INTERNATIONAL',
    packageName: 'com.dts.freefiremax',
    rating: '4.3 ★',
    downloads: '500M+',
    sizeMb: '610 MB',
    category: 'Action Game',
    accentHex: '#F97316',
    emoji: '🔥',
    knownPackage: true,
  },
  {
    id: 'bgmi',
    appName: 'BGMI',
    developer: 'KRAFTON, Inc.',
    packageName: 'com.pubg.imobile',
    rating: '4.4 ★',
    downloads: '100M+',
    sizeMb: '840 MB',
    category: 'Battle Royale',
    accentHex: '#EAB308',
    emoji: '🎮',
    knownPackage: true,
  },
  {
    id: 'snapchat',
    appName: 'Snapchat',
    developer: 'Snap Inc',
    packageName: 'com.snapchat.android',
    rating: '4.1 ★',
    downloads: '1B+',
    sizeMb: '79 MB',
    category: 'Social',
    accentHex: '#FACC15',
    emoji: '👻',
    knownPackage: true,
  },
  {
    id: 'facebook',
    appName: 'Facebook',
    developer: 'Meta Platforms, Inc.',
    packageName: 'com.facebook.katana',
    rating: '4.2 ★',
    downloads: '5B+',
    sizeMb: '88 MB',
    category: 'Social',
    accentHex: '#1877F2',
    emoji: '📘',
    knownPackage: true,
  },
  {
    id: 'telegram',
    appName: 'Telegram',
    developer: 'Telegram FZ-LLC',
    packageName: 'org.telegram.messenger',
    rating: '4.3 ★',
    downloads: '1B+',
    sizeMb: '46 MB',
    category: 'Communication',
    accentHex: '#0EA5E9',
    emoji: '✈️',
    knownPackage: true,
  },
  {
    id: 'spotify',
    appName: 'Spotify',
    developer: 'Spotify AB',
    packageName: 'com.spotify.music',
    rating: '4.5 ★',
    downloads: '1B+',
    sizeMb: '49 MB',
    category: 'Music & Audio',
    accentHex: '#1DB954',
    emoji: '🎧',
    knownPackage: true,
  },
  {
    id: 'chrome',
    appName: 'Google Chrome',
    developer: 'Google LLC',
    packageName: 'com.android.chrome',
    rating: '4.1 ★',
    downloads: '10B+',
    sizeMb: '92 MB',
    category: 'Tools',
    accentHex: '#3B82F6',
    emoji: '🌐',
    knownPackage: true,
  },
  {
    id: 'netflix',
    appName: 'Netflix',
    developer: 'Netflix, Inc.',
    packageName: 'com.netflix.mediaclient',
    rating: '4.3 ★',
    downloads: '1B+',
    sizeMb: '44 MB',
    category: 'Entertainment',
    accentHex: '#DC2626',
    emoji: '🎬',
    knownPackage: true,
  },
  {
    id: 'paytm',
    appName: 'Paytm',
    developer: 'Paytm Payments',
    packageName: 'net.one97.paytm',
    rating: '4.5 ★',
    downloads: '500M+',
    sizeMb: '58 MB',
    category: 'Finance',
    accentHex: '#0284C7',
    emoji: '💳',
    knownPackage: true,
  },
  {
    id: 'phonepe',
    appName: 'PhonePe',
    developer: 'PhonePe',
    packageName: 'com.phonepe.app',
    rating: '4.4 ★',
    downloads: '500M+',
    sizeMb: '54 MB',
    category: 'Finance',
    accentHex: '#7C3AED',
    emoji: '💸',
    knownPackage: true,
  },
  {
    id: 'flipkart',
    appName: 'Flipkart',
    developer: 'Flipkart',
    packageName: 'com.flipkart.android',
    rating: '4.3 ★',
    downloads: '500M+',
    sizeMb: '47 MB',
    category: 'Shopping',
    accentHex: '#2563EB',
    emoji: '🛒',
    knownPackage: true,
  },
  {
    id: 'amazon',
    appName: 'Amazon Shopping',
    developer: 'Amazon Mobile LLC',
    packageName: 'in.amazon.mShop.android.shopping',
    rating: '4.4 ★',
    downloads: '500M+',
    sizeMb: '72 MB',
    category: 'Shopping',
    accentHex: '#F59E0B',
    emoji: '📦',
    knownPackage: true,
  },
];

export function resolvePlayStoreAppMeta(rawAppName: string): PlayStoreAppMeta {
  const cleaned = rawAppName
    .trim()
    .replace(/\s+/g, ' ')
    .replace(/\bapp\b/gi, '')
    .trim();
  const displayFallback = cleaned
    ? cleaned
        .split(' ')
        .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
        .join(' ')
    : 'App';
  const lower = cleaned.toLowerCase();

  if (lower === 'insta') {
    return PLAY_STORE_KNOWN_CATALOG.find((a) => a.id === 'instagram')!;
  }
  if (lower === 'yt') {
    return PLAY_STORE_KNOWN_CATALOG.find((a) => a.id === 'youtube')!;
  }
  if (lower.includes('free fire') || lower === 'freefire') {
    const base = PLAY_STORE_KNOWN_CATALOG.find((a) => a.id === 'free fire')!;
    return { ...base, appName: lower.includes('max') ? 'Free Fire MAX' : 'Free Fire' };
  }
  if (lower.includes('pubg')) {
    return PLAY_STORE_KNOWN_CATALOG.find((a) => a.id === 'bgmi')!;
  }

  const exact = PLAY_STORE_KNOWN_CATALOG.find(
    (a) => a.id === lower || a.appName.toLowerCase() === lower || lower.includes(a.id)
  );
  if (exact) {
    return exact;
  }

  return {
    id: lower.replace(/[^a-z0-9]+/g, '_') || 'custom_app',
    appName: displayFallback,
    developer: `${displayFallback} Official`,
    packageName: `market://search?q=${encodeURIComponent(displayFallback)}`,
    rating: '4.4 ★',
    downloads: '10M+',
    sizeMb: '45 MB',
    category: 'Apps',
    accentHex: '#01875F',
    emoji: '📱',
    knownPackage: false,
  };
}

export function formatPlayStoreDownloadStartReply(appName: string): string {
  const clean = appName.trim() || 'App';
  return `Yes Boss, abhi kar deti hu, ${clean} download kar rahi hu`;
}

export function formatPlayStoreDownloadCompleteReply(appName: string): string {
  const clean = appName.trim() || 'App';
  return `Ho gaya Boss, ${clean} Download ho gaya hai, khol du kya?`;
}

export function buildPlayStoreWebUrl(meta: PlayStoreAppMeta): string {
  if (meta.knownPackage && !meta.packageName.startsWith('market://')) {
    return `https://play.google.com/store/apps/details?id=${encodeURIComponent(meta.packageName)}`;
  }
  return `https://play.google.com/store/search?q=${encodeURIComponent(meta.appName)}&c=apps`;
}

export const PHONE_LOCK_CONFIRM_SPEECH = 'Ho gaya Boss, Phone Lock kar diya hai';
export const PHONE_LOCK_PREVIEW_NOTICE =
  'Device Security Shield · Phone Lock active hai';

export function detectPhoneLockIntent(raw: string): boolean {
  const lower = raw.trim().toLowerCase();
  if (!lower) return false;
  if (
    /\b(unlock|voice\s*lock\s*(?:setting|settings|pin|screen)|auto\s*care|pin\s*(?:set|change|badlo))\b/i.test(
      lower
    )
  ) {
    return false;
  }
  return (
    /\b(?:phone|mobile|screen|device)\s*(?:ko\s*)?lock\s*(?:karo|kar\s*do|kar|do|de|please)?\b/i.test(
      lower
    ) ||
    /\block\s*(?:my\s*|the\s*)?(?:phone|mobile|screen|device)\b/i.test(lower) ||
    /^(?:hey\s+|zoya\s+|ab\s+)*lock\s*(?:kar\s*do|karo)\b/i.test(lower)
  );
}

export const HIDE_MODE_CONFIRM_SPEECH = 'Theek hai Boss, chhup gayi';
export const UNHIDE_MODE_CONFIRM_SPEECH = 'Aa gayi Boss, main yahin hu!';
export const SOS_EMERGENCY_CONFIRM_SPEECH = 'Ho gaya Boss, Location Ammi ko bhej di hai';
export const HIDE_SOS_PREVIEW_NOTICE = 'Stealth Hide Mode & Live SOS Security Active';

export interface SosDispatchState {
  id: string;
  recipient: string;
  latitude: number;
  longitude: number;
  accuracyMeters: number;
  mapUrl: string;
  smsSent: boolean;
  whatsappSent: boolean;
  stage: 'LOCATING' | 'SENDING' | 'SENT';
  statusLabel: string;
  timestamp: number;
}

export function detectFeatureLastCommand(
  raw: string
): 'hide_zoya' | 'unhide_zoya' | 'sos_emergency' | null {
  const lower = raw.trim().toLowerCase();
  if (!lower) return null;

  if (
    /\b(?:wapas|vaapas|vapas)\s*(?:aao|aa\s*jao|aa|aaja)\b/i.test(lower) ||
    /\b(?:unhide|bahar\s*aao|show\s*(?:app|zoya))\b/i.test(lower)
  ) {
    return 'unhide_zoya';
  }

  if (
    !/\b(?:unhide|wapas|vaapas)\b/i.test(lower) &&
    (/\b(?:chhup|chup|gayab|hide)\s*(?:jao|ja|ho\s*jao|ho\s*ja|karo|kar\s*do|kar|mode)\b/i.test(
      lower
    ) ||
      /\b(?:hide\s*(?:zoya|yourself|app)|app\s*(?:chhupao|hide\s*karo))\b/i.test(lower))
  ) {
    return 'hide_zoya';
  }

  if (
    /\b(?:emergency|sos|bachao|bacchao|bacha\s*lo|khatre|khatra)\b/i.test(lower) ||
    /\b(?:emergency\s*location|location\s*(?:ammi|mom|ghar)\s*ko\s*bhej)\b/i.test(lower)
  ) {
    return 'sos_emergency';
  }

  return null;
}

// ==========================================
// OFFLINE FULL MODE + APP LOCK HELPERS
// ==========================================

export const OFFLINE_WELCOME_SPEECH =
  'Net nahi hai Boss, phir bhi sab kar dungi, bolo kya karna hai';
export const OFFLINE_NET_REQUIRED_SPEECH =
  'Boss, iske liye Net chahiye, Net aate hi kar dungi';
export const OFFLINE_PREVIEW_NOTICE =
  'Offline FULL Mode · Bina Net sab chalega';

export function normalizeAppLockTarget(rawApp: string): string {
  const trimmed = rawApp.replace(/\s+/g, ' ').trim();
  if (!trimmed) return '';
  return trimmed
    .split(' ')
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1).toLowerCase())
    .join(' ');
}

export function detectAppLockCommand(raw: string): string | null {
  const trimmed = raw.trim();
  const lower = trimmed.toLowerCase();
  if (!lower) return null;
  if (
    /\b(?:phone|mobile|screen|device)\b/i.test(lower) ||
    /\b(?:voice\s*lock|auto\s*care|pin\s*(?:set|change|badlo))\b/i.test(lower)
  ) {
    return null;
  }

  const isUnlock =
    /\b(?:unlock|un\s*lock)\b/i.test(lower) ||
    (/\block\b/i.test(lower) && /\b(?:hatao|hatana|kholo|khol|remove|band|off)\b/i.test(lower));
  const isLock = !isUnlock && /\block\b/i.test(lower);
  if (!isUnlock && !isLock) return null;

  const cleaned = trimmed
    .replace(/^(?:hey|hi|ok|okay|oye|sun|suno)?\s*(?:zoya|jiya|joya)[,!?.:\s]*/i, '')
    .replace(
      /\b(hey|zoya|jiya|joya|boss|please|zara|bhai|app|apps|ko|pe|par|ka|ki|ke|unlock|un\s*lock|lock|kholo|khol|hatao|hatana|band|off|remove|kar|karo|karna|do|de|dijiye|mera|meri)\b/gi,
      ' '
    )
    .replace(/[?!.,:]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();

  if (!cleaned) return null;
  const formatted = normalizeAppLockTarget(cleaned);
  return `${isUnlock ? 'app_unlock' : 'app_lock'}:${formatted}`;
}

export function isNetRequiredAction(action: string | null | undefined): boolean {
  if (!action) return false;
  return (
    action.startsWith('youtube_search:') ||
    action.startsWith('play_video:') ||
    action.startsWith('vidmate_online:') ||
    action.startsWith('google_search:') ||
    action.startsWith('play_store_download:') ||
    action.startsWith('weather_query:') ||
    action === 'sos_emergency'
  );
}

export function formatOfflineActionReply(action: string, onlineReply: string): string {
  if (action.startsWith('mood_')) {
    return onlineReply;
  }
  if (
    action.startsWith('open_app:') ||
    action === 'global_home' ||
    action === 'open_camera' ||
    action === 'open_live_camera' ||
    action === 'open_whiteboard'
  ) {
    if (/lock hai|installed nahi hai|Mere Babu|Meri Jaan/i.test(onlineReply)) {
      return onlineReply;
    }
    return 'Abhi kholti hu Mere Babu';
  }
  if (
    action.startsWith('play_music:') ||
    action.startsWith('vidmate_local:') ||
    action === 'next_song'
  ) {
    if (/nahi mila/i.test(onlineReply)) {
      return onlineReply;
    }
    return 'Chala di hu Meri Jaan';
  }
  if (action.startsWith('call:') || action.startsWith('call_direct:')) {
    return 'Laga di hu Mere Babu';
  }
  if (action.startsWith('alarm:') || action.startsWith('timer:') || action.startsWith('reminder:')) {
    return 'Laga di hu Mere Babu';
  }
  if (action === 'torch_on' || action === 'torch_off') {
    return onlineReply;
  }
  if (
    action.startsWith('app_lock:') ||
    action.startsWith('app_unlock:') ||
    action === 'wifi_on' ||
    action === 'wifi_off' ||
    action === 'bluetooth_on' ||
    action === 'bluetooth_off' ||
    action === 'brightness_full' ||
    action === 'brightness_low' ||
    action === 'open_notifications_panel' ||
    action === 'location_on' ||
    action === 'location_off'
  ) {
    return 'Kar di hu Mere Babu';
  }
  return onlineReply;
}

export function extractHumanMemoryFact(rawText: string): string | null {
  const clean = rawText.trim().replace(/\s+/g, ' ');
  const lower = clean.toLowerCase();
  if (clean.length < 4 || clean.length > 160) return null;

  const bdayMatch =
    /(?:mera\s*(?:birthday|bday|janamdin)\s*(?:hai)?|my\s*birthday\s*is)\s*(?:on\s*)?([a-z0-9\s/-]{3,32})/i.exec(clean);
  if (bdayMatch?.[1]) {
    const d = bdayMatch[1].replace(/\b(hai|ko|pe)\b/gi, '').trim();
    if (d.length >= 2) return `Birthday: ${d}`;
  }

  if (/\b(?:chai|tea)\b/i.test(lower) && /\b(?:pasand|like|love|favorite|favourite|peeta|pita)\b/i.test(lower)) {
    return 'Pasand: Chai bahut pasand hai';
  }
  if (/\b(?:coffee)\b/i.test(lower) && /\b(?:pasand|like|love|favorite|favourite|peeta|pita)\b/i.test(lower)) {
    return 'Pasand: Coffee bahut pasand hai';
  }

  const likeMatch =
    /(?:mujhe|mjhe|i\s*(?:like|love)|meri\s*favou?rite|mera\s*favou?rite)\s+([a-z0-9\s,&-]{2,45}?)(?:\s+(?:bahut\s+)?(?:pasand\s*hai|pasand|accha\s*lagta|achha\s*lagta|acchi\s*lagti)|$)/i.exec(clean);
  if (likeMatch?.[1]) {
    const item = likeMatch[1].replace(/\b(?:hai|bohot|bahut)\b/gi, '').trim();
    if (item.length >= 2 && !/\b(?:tum|zoya|aap)\b/i.test(item)) {
      return `Pasand: ${item}`;
    }
  }

  const kaamMatch =
    /(?:main|mai)\s+([a-z0-9\s,&-]{3,48}?)\s*(?:me\s*kaam\s*karta\s*hu|ka\s*kaam\s*karta\s*hu|karta\s*hu|kar\s*raha\s*hu|job\s*karta\s*hu|padhai\s*karta\s*hu)/i.exec(clean);
  if (kaamMatch?.[1]) {
    const work = kaamMatch[1].trim();
    if (work.length >= 3 && !/\b(?:kya|kyu|kaise|kab)\b/i.test(work)) {
      return `Kaam: ${work}`;
    }
  }

  return null;
}

let humanReplyTurnCount = 0;

function pickHumanMemoryCallback(memories: Array<{ fact: string }>): string | null {
  if (!memories.length) return null;
  const preferred = memories.find((m) => /pasand|chai|coffee|birthday|kaam/i.test(m.fact)) || memories[0];
  if (!preferred?.fact) return null;
  const fact = preferred.fact.trim();
  const chaiMatch = /\bchai\b/i.test(fact);
  if (chaiMatch) {
    return 'Waise Boss, aapko to chai pasand hai na? Ek cup garam chai pi lo, fresh ho jaoge ☕';
  }
  const cleanFact = fact.replace(/^(?:pasand|naam|kaam|birthday)\s*:\s*/i, '').trim();
  if (/^birthday\s*:/i.test(fact)) {
    return `Waise Boss, aapka birthday (${cleanFact}) mujhe bilkul yaad hai ❤️`;
  }
  if (/^kaam\s*:/i.test(fact)) {
    return `Waise Boss, aapka ${cleanFact} wala kaam kaisa chal raha hai?`;
  }
  return `Waise Boss, mujhe yaad hai aapko ${cleanFact} pasand hai — sahi kaha na? 😊`;
}

export function generateOfflineFreeZoyaReply(params: {
  userText: string;
  userName: string;
  assistantName: string;
  moodName: string;
  moodGreeting: string;
  language: TalkLanguage;
  memories: Array<{ fact: string }>;
  batteryLevel?: number;
  isOnline?: boolean;
}): string {
  const clean = params.userText.trim();
  const lower = clean.toLowerCase();
  const firstName = params.userName.trim().split(/\s+/)[0] || 'Suraj';
  const safeAssistant = params.assistantName.trim() || 'Zoya';
  const isEnglish = params.language === 'English';
  humanReplyTurnCount += 1;
  const hour = new Date().getHours();

  // 1. Auto memory confirmation if user shared personal preference/birthday/kaam
  const newlyDetectedFact = extractHumanMemoryFact(clean);
  if (newlyDetectedFact) {
    const cleanVal = newlyDetectedFact.replace(/^(?:pasand|birthday|kaam)\s*:\s*/i, '');
    return enforceFemaleZoyaGrammar(
      `Arre wah Boss! Yaad rakh liya maine (${cleanVal}). Apne dost ka itna to yaad rakhti hu ❤️`
    );
  }

  // 2. Mood Samjho — Sad / Low vs Happy / Excited
  if (/\b(?:udaas|sad|akela|lonely|tension|pareshan|dukhi|mood\s*off|cry|rona|heartbreak|dil\s*toot)\b/i.test(lower)) {
    return enforceFemaleZoyaGrammar(
      'Boss, kya hua? Batao na, main sun rahi hu ❤️ Aap akela mat feel karo, apna saara haal mujhe bata sakte ho.'
    );
  }
  if (/\b(?:bahut\s*khush|khush\s*hu|happy\s*hu|maza\s*aa\s*gaya|great\s*day|excited|jeet\s*gaya|party|awesome\s*news)\b/i.test(lower)) {
    return enforceFemaleZoyaGrammar(
      'Are wah Boss, aaj to bade khush lag rahe ho! 😄 Aise hi hamesha muskurate raho, batao aaj kya khushkhabri hai?'
    );
  }

  // 3. Care Wali Daant — Khana, Paani, Neend
  if (/\b(?:bhookh|khana\s*nahi|khaya\s*nahi|skip\s*meal|diet|thak\s*gaya|tired)\b/i.test(lower)) {
    return enforceFemaleZoyaGrammar(
      'Boss, pehle khana kha ke aao, fir kaam karenge. Apni tabiyat se mazaak bilkul nahi, main daant dungi warna!'
    );
  }
  if (/\b(?:pyaas|paani\s*nahi|water)\b/i.test(lower)) {
    return enforceFemaleZoyaGrammar(
      'Boss, abhi ke abhi ek gilaas paani piyo pehle, fir baat karte hain! Khud ka dhyan rakhna bhi zaroori hai.'
    );
  }
  if (/\b(?:neend|sona\s*hai|late\s*night|thakan)\b/i.test(lower)) {
    return enforceFemaleZoyaGrammar(
      hour >= 22 || hour < 4
        ? 'Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi 🌙 Aankhein band kar lo chup-chap!'
        : 'Boss, agar neend aa rahi hai to thoda aaram kar lo na, baaki kaam main sambhal lungi.'
    );
  }

  // 4. Morning / Night greetings
  if (/\b(?:good\s*morning|suprabhat|uth\s*gaya|uth\s*gaye)\b/i.test(lower)) {
    return enforceFemaleZoyaGrammar(
      'Good Morning Boss, uth gaye? Aaj kya karna hai? ❤️ Chalo aaj ka din mast banate hain!'
    );
  }
  if (/\b(?:good\s*night|shubh\s*ratri|sone\s*ja\s*raha)\b/i.test(lower)) {
    return enforceFemaleZoyaGrammar(
      'Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi 🌙 Sweet dreams, apna khayal rakhna!'
    );
  }

  if (/\b(?:time\s*(?:kya|bata|what)|kitne\s*baj|samay\s*kya|current\s*time)\b/i.test(lower)) {
    const t = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    return enforceFemaleZoyaGrammar(isEnglish ? `Right now it is ${t}, ${firstName}.` : `${firstName} Boss, abhi ${t} ho rahe hain.`);
  }
  if (/\b(?:date\s*(?:kya|bata)|aaj\s*(?:kya\s*)?(?:date|tarikh|tareekh|din)|today'?s?\s*date)\b/i.test(lower)) {
    const d = new Date().toLocaleDateString([], { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
    return enforceFemaleZoyaGrammar(isEnglish ? `Today is ${d}, ${firstName}.` : `${firstName} Boss, aaj ${d} hai.`);
  }
  if (/\b(?:offline|bina\s*net|without\s*internet|free\s*mode)\b/i.test(lower)) {
    return enforceFemaleZoyaGrammar(
      isEnglish
        ? `${firstName}, voice output, wake word, calls, SMS, alarms, reminders, Touch Guard, Battery Doctor, Cooler, Touch Control, Screen Scanner, memory & chat work 100% free offline! Only live weather, YouTube/VidMate online search, Google search, WhatsApp delivery & Cloud Vision need Internet.`
        : `${firstName} Boss, meri awaaz, wake word, calls, SMS, alarms, reminders, Touch Guard, Battery Doctor, Cooler, Touch Control, Screen Scanner, memory aur baatcheet sab 100% free offline chalta hai! Sirf live weather, YouTube/VidMate online search, Google search, WhatsApp message delivery aur Cloud Vision ke liye Internet chahiye.`
    );
  }
  const mathNormalized = lower
    .replace(/\b(?:plus|jod)\b/gi, '+')
    .replace(/\b(?:minus|ghata)\b/gi, '-')
    .replace(/\b(?:into|multiply\s*by|guna)\b/gi, '*')
    .replace(/\b(?:divided\s*by|divide\s*by|bhag)\b/gi, '/');
  const mathMatch = /(-?\d+(?:\.\d+)?)\s*([+\-*/x×÷])\s*(-?\d+(?:\.\d+)?)/.exec(mathNormalized);
  if (mathMatch) {
    const a = Number(mathMatch[1]);
    const op = mathMatch[2];
    const b = Number(mathMatch[3]);
    const res =
      op === '+' ? a + b :
      op === '-' ? a - b :
      op === '*' || op === 'x' || op === '×' ? a * b :
      b !== 0 ? a / b : null;
    if (res !== null && Number.isFinite(res)) {
      const fmt = Number.isInteger(res) ? String(res) : res.toFixed(2);
      return enforceFemaleZoyaGrammar(isEnglish ? `The answer is ${fmt}, ${firstName}.` : `Haha, itna aasan sawaal ${firstName} Boss! Iska jawab ${fmt} hai 😊`);
    }
  }
  if (/\b(?:mere\s*baare|memory|kya\s*yaad\s*hai|what\s*do\s*you\s*remember)\b/i.test(lower)) {
    const facts = params.memories.slice(0, 4).map((m) => m.fact).join('; ');
    return enforceFemaleZoyaGrammar(
      facts
        ? isEnglish
          ? `I remember this about you, ${firstName}: ${facts}.`
          : `Haan ${firstName} Boss, mujhe aapki har baat yaad hai: ${facts}.`
        : `${firstName} Boss, aap jo bataoge main dil se yaad rakhungi! Apni pasand ya kaam batao na.`
    );
  }
  if (/\b(?:tum\s*kaun|aap\s*kaun|who\s*are\s*you|kisne\s*banaya|creator)\b/i.test(lower)) {
    return enforceFemaleZoyaGrammar(
      isEnglish
        ? `I am ${safeAssistant}, your real best friend and personal AI companion made by Suraj Boss — speaking in ${params.moodName} mood!`
        : `Main ${safeAssistant} hu, aapki sabse pyaari dost aur personal AI saathi — jise Suraj Boss ne banaya hai! ❤️`
    );
  }
  if (/^(?:hi+|hey+|hello+|hii+|namaste|kaise\s*ho|kaisi\s*ho|how\s*are\s*you)/i.test(lower)) {
    if (hour >= 5 && hour < 12) {
      return enforceFemaleZoyaGrammar('Good Morning Boss, uth gaye? Aaj kya karna hai? ❤️');
    }
    if (hour >= 23 || hour < 4) {
      return enforceFemaleZoyaGrammar('Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi 🌙');
    }
    return enforceFemaleZoyaGrammar(
      isEnglish
        ? `Hey ${firstName}! I am ${safeAssistant} in ${params.moodName} mood. Tell me everything, how is your day going?`
        : `Hii ${firstName} Boss! Haha, main ekdum mast hu... aap batao khana khaya? Kaise chal raha hai din? 😊`
    );
  }
  if (typeof params.batteryLevel === 'number' && /\b(?:battery|charge)\b/i.test(lower)) {
    return enforceFemaleZoyaGrammar(
      isEnglish ? `Battery is at ${params.batteryLevel}%, ${firstName}.` : `${firstName} Boss, abhi phone me ${params.batteryLevel}% battery hai.`
    );
  }
  if (/\b(?:who\s+is|what\s+is|when\s+was|where\s+is|how\s+to|explain|news|score|recipe|kaun\s+hai|kya\s+hota\s+hai)\b/i.test(lower)) {
    return enforceFemaleZoyaGrammar(
      params.isOnline
        ? isEnglish
          ? `${firstName}, I am running in Free Local Mode! Say "Google pe search karo ${clean}" to look that up online right away.`
          : `${firstName} Boss, abhi Free Local Mode chal raha hai (zero billing)! Agar web par dekhna hai to boliye "Google par search karo ${clean}", main turant khol dungi.`
        : isEnglish
          ? `${firstName}, open web knowledge needs Internet, and you are offline. Calls, alarms, reminders, Touch Control & local chat work offline!`
          : `${firstName} Boss, web knowledge sawaal ke liye Internet chahiye. Offline me calls, reminders, Touch Guard, Touch Control aur dil ki baatein sab chalti hain!`
    );
  }

  // 5. Surprise Shayari / Joke / Memory callback every few turns
  if (humanReplyTurnCount % 4 === 0) {
    const surprise = humanReplyTurnCount % 8 === 0
      ? `Arre suno Boss, ek pyari shayari yaad aayi: ${pickFreshCuteShayari()}`
      : `Haha Boss, ek chhota sa joke suno na: ${pickFreshHindiJoke()} 😄`;
    return enforceFemaleZoyaGrammar(surprise);
  }
  if (humanReplyTurnCount % 3 === 0) {
    const cb = pickHumanMemoryCallback(params.memories);
    if (cb) return enforceFemaleZoyaGrammar(cb);
  }

  const warmCasual = [
    `Haan ${firstName} Boss, bolo na, main bade pyaar se sun rahi hu 😊`,
    `Haha ${firstName} Boss, aap baat karte ho to achha lagta hai — aur batao kya haal hai?`,
    `Suniye Boss, aap thoda paani pi lena haan? Baaki batao kya karna hai abhi ❤️`,
  ];
  return enforceFemaleZoyaGrammar(
    isEnglish
      ? `I heard you, ${firstName}! I am right here like a real friend — tell me what is on your mind.`
      : warmCasual[humanReplyTurnCount % warmCasual.length]
  );
}








