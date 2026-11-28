import type { TalkLanguage } from '../data/zoyaTypes';

let activeRecognition: { stop: () => void; abort: () => void } | null = null;
let sirenCtx: AudioContext | null = null;
let sirenTimer: number | null = null;
let activeSpeechSession = 0;
let activePauseTimer: number | null = null;
let activeAudioEl: HTMLAudioElement | null = null;
let activeAudioUrl: string | null = null;

const FEMALE_VOICE_PRIORITY = [
  'microsoft swara',
  'google हिन्दी',
  'google hindi',
  'microsoft heera',
  'swara',
  'heera',
  'lekha',
  'aditi',
  'raveena',
  'kalpana',
  'veena',
  'natural',
  'aria',
  'jenny',
  'ava',
  'samantha',
  'victoria',
  'zira',
  'female',
  'woman',
  'girl',
];

const EXCLUDED_ROBOT_OR_MALE_HINTS = [
  'espeak',
  'madhur',
  'hemant',
  'prabhat',
  'male',
  'david',
  'mark',
  'guy',
  'ryan',
  'george',
  'daniel',
  'alex',
  'hid',
  'hmd',
];

function warmVoices() {
  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    window.speechSynthesis.getVoices();
  }
}

if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
  warmVoices();
  window.speechSynthesis.onvoiceschanged = warmVoices;
}

function scoreVoice(v: SpeechSynthesisVoice, targetLang: 'hi-IN' | 'en-US' | 'ur-PK'): number {
  const lowerName = v.name.toLowerCase();
  const lowerLang = v.lang.toLowerCase();
  const prefix = targetLang.split('-')[0].toLowerCase();

  let score = 0;
  if (v.lang === targetLang) score += 120;
  else if (lowerLang.startsWith(prefix)) score += 70;
  else if (targetLang === 'ur-PK' && lowerLang.startsWith('hi')) score += 55;
  else return -1000;

  if (EXCLUDED_ROBOT_OR_MALE_HINTS.some((bad) => lowerName.includes(bad))) {
    score -= 200;
  }

  for (let i = 0; i < FEMALE_VOICE_PRIORITY.length; i++) {
    if (lowerName.includes(FEMALE_VOICE_PRIORITY[i])) {
      score += 100 - i * 3;
      break;
    }
  }

  if (lowerName.includes('online') || lowerName.includes('neural') || lowerName.includes('natural')) {
    score += 45;
  }
  if (!v.localService) {
    score += 15;
  }
  return score;
}

function pickNaturalFemaleVoice(
  voices: SpeechSynthesisVoice[],
  targetLang: 'hi-IN' | 'en-US' | 'ur-PK'
): SpeechSynthesisVoice | undefined {
  if (!voices.length) return undefined;
  let best: SpeechSynthesisVoice | undefined;
  let bestScore = -999;

  for (const v of voices) {
    const s = scoreVoice(v, targetLang);
    if (s > bestScore) {
      bestScore = s;
      best = v;
    }
  }
  return bestScore > -500 ? best : undefined;
}

export function getCuteVoicePreset(language: TalkLanguage | 'hindi' | 'english' | 'urdu') {
  const key = language.toLowerCase();
  if (key === 'hindi' || key === 'urdu') {
    return {
      langTag: (key === 'urdu' ? 'ur-PK' : 'hi-IN') as 'hi-IN' | 'ur-PK',
      // Warm human female pitch (avoid >=1.25 robotic chipmunk distortion) & unhurried rate
      pitch: 1.06,
      rate: 0.88,
    };
  }
  return {
    langTag: 'en-US' as const,
    pitch: 1.1,
    rate: 0.94,
  };
}

function sanitizeForSpeech(raw: string): string {
  return raw
    .replace(/[*_`~#]/g, '')
    .replace(/https?:\/\/\S+/g, '')
    .replace(/[\u{1F300}-\u{1FAFF}]/gu, '')
    .replace(/\s+/g, ' ')
    .trim();
}

interface SpeechChunk {
  text: string;
  pauseAfterMs: number;
  isQuestion: boolean;
}

function splitIntoNaturalChunks(raw: string, naturalPauseEnabled: boolean): SpeechChunk[] {
  const cleaned = sanitizeForSpeech(raw);
  if (!cleaned) return [];
  if (!naturalPauseEnabled) {
    return [{ text: cleaned, pauseAfterMs: 0, isQuestion: cleaned.endsWith('?') }];
  }

  // Split at sentence endings first, keeping punctuation for natural intonation
  const sentenceParts = cleaned
    .split(/(?<=[.!?।])\s+|\n+/)
    .map((s) => s.trim())
    .filter(Boolean);

  const chunks: SpeechChunk[] = [];
  for (const sentence of sentenceParts) {
    if (sentence.length > 90 && sentence.includes(',')) {
      const clauses = sentence
        .split(/(?<=,)\s+/)
        .map((c) => c.trim())
        .filter(Boolean);
      clauses.forEach((clause, idx) => {
        const isLastClause = idx === clauses.length - 1;
        chunks.push({
          text: clause,
          pauseAfterMs: isLastClause ? 280 : 140,
          isQuestion: isLastClause && clause.endsWith('?'),
        });
      });
    } else {
      chunks.push({
        text: sentence,
        pauseAfterMs: 280,
        isQuestion: sentence.endsWith('?'),
      });
    }
  }
  return chunks;
}

function clearPlaybackHandles() {
  if (activePauseTimer !== null) {
    window.clearTimeout(activePauseTimer);
    activePauseTimer = null;
  }
  if (activeAudioEl) {
    try {
      activeAudioEl.pause();
      activeAudioEl.src = '';
    } catch {
      // ignore
    }
    activeAudioEl = null;
  }
  if (activeAudioUrl) {
    URL.revokeObjectURL(activeAudioUrl);
    activeAudioUrl = null;
  }
  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    window.speechSynthesis.cancel();
  }
}

async function trySpeakWithElevenLabs(
  text: string,
  apiKey: string,
  voiceId: string,
  speed: number,
  sessionId: number,
  onStart?: () => void,
  onEnd?: () => void
): Promise<boolean> {
  try {
    const res = await fetch('/api/zoya/tts', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(apiKey.trim() ? { 'x-elevenlabs-api-key': apiKey.trim() } : {}),
      },
      body: JSON.stringify({
        text: sanitizeForSpeech(text),
        voiceId: voiceId || '21m00Tcm4TlvDq8ikWAM',
        speed: Math.max(0.75, Math.min(1.15, speed)),
      }),
    });

    if (!res.ok || sessionId !== activeSpeechSession) {
      return false;
    }

    const blob = await res.blob();
    if (sessionId !== activeSpeechSession || blob.size < 200) {
      return false;
    }

    const url = URL.createObjectURL(blob);
    const audio = new Audio(url);
    activeAudioUrl = url;
    activeAudioEl = audio;

    audio.onplay = () => {
      if (sessionId === activeSpeechSession) onStart?.();
    };
    audio.onended = () => {
      if (activeAudioUrl === url) {
        URL.revokeObjectURL(url);
        activeAudioUrl = null;
      }
      if (activeAudioEl === audio) activeAudioEl = null;
      if (sessionId === activeSpeechSession) onEnd?.();
    };
    audio.onerror = () => {
      if (activeAudioUrl === url) {
        URL.revokeObjectURL(url);
        activeAudioUrl = null;
      }
      if (activeAudioEl === audio) activeAudioEl = null;
      if (sessionId === activeSpeechSession) onEnd?.();
    };

    await audio.play();
    return true;
  } catch {
    return false;
  }
}

export function speakCute(
  text: string,
  lang: 'hindi' | 'english' | 'urdu' | TalkLanguage = 'hindi',
  options?: {
    rate?: number;
    pitch?: number;
    volume?: number;
    naturalPause?: boolean;
    elevenLabsApiKey?: string;
    elevenLabsVoiceId?: string;
    useServerElevenLabs?: boolean;
    onStart?: () => void;
    onEnd?: () => void;
  }
) {
  if (typeof window === 'undefined' || !text.trim()) {
    options?.onEnd?.();
    return;
  }

  activeSpeechSession += 1;
  const sessionId = activeSpeechSession;
  clearPlaybackHandles();

  const preset = getCuteVoicePreset(lang);
  const baseRate = Math.max(0.65, Math.min(1.6, options?.rate ?? preset.rate));
  const basePitch = Math.max(0.75, Math.min(1.4, options?.pitch ?? preset.pitch));

  const hasElevenKey = Boolean(options?.elevenLabsApiKey?.trim() || options?.useServerElevenLabs);
  if (hasElevenKey) {
    void trySpeakWithElevenLabs(
      text,
      options?.elevenLabsApiKey ?? '',
      options?.elevenLabsVoiceId ?? '21m00Tcm4TlvDq8ikWAM',
      baseRate,
      sessionId,
      options?.onStart,
      options?.onEnd
    ).then((played) => {
      if (!played && sessionId === activeSpeechSession) {
        speakWithBrowserChunks(text, preset.langTag, baseRate, basePitch, options, sessionId);
      }
    });
    return;
  }

  speakWithBrowserChunks(text, preset.langTag, baseRate, basePitch, options, sessionId);
}

function speakWithBrowserChunks(
  text: string,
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
  if (!('speechSynthesis' in window)) {
    options?.onEnd?.();
    return;
  }

  const chunks = splitIntoNaturalChunks(text, options?.naturalPause ?? true);
  if (!chunks.length) {
    options?.onEnd?.();
    return;
  }

  let started = false;
  const speakIndex = (idx: number) => {
    if (sessionId !== activeSpeechSession) return;
    if (idx >= chunks.length) {
      options?.onEnd?.();
      return;
    }

    const chunk = chunks[idx];
    const msg = new SpeechSynthesisUtterance(chunk.text);
    const voices = window.speechSynthesis.getVoices();
    const chosenVoice = pickNaturalFemaleVoice(voices, langTag);

    msg.lang = chosenVoice?.lang || langTag;
    if (chosenVoice) {
      msg.voice = chosenVoice;
    }
    // Gentle rising intonation on questions keeps speech natural, not robotic
    msg.pitch = Math.min(1.3, basePitch + (chunk.isQuestion ? 0.04 : 0));
    msg.rate = baseRate;
    msg.volume = options?.volume ?? 1;

    msg.onstart = () => {
      if (sessionId !== activeSpeechSession) return;
      if (!started) {
        started = true;
        options?.onStart?.();
      }
    };

    msg.onend = () => {
      if (sessionId !== activeSpeechSession) return;
      const isLast = idx === chunks.length - 1;
      if (isLast) {
        options?.onEnd?.();
        return;
      }
      activePauseTimer = window.setTimeout(() => {
        activePauseTimer = null;
        speakIndex(idx + 1);
      }, chunk.pauseAfterMs);
    };

    msg.onerror = () => {
      if (sessionId === activeSpeechSession) {
        options?.onEnd?.();
      }
    };

    window.speechSynthesis.speak(msg);
  };

  speakIndex(0);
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
    elevenLabsApiKey?: string;
    elevenLabsVoiceId?: string;
    useServerElevenLabs?: boolean;
  }
) {
  if (cuteVoiceEnabled) {
    speakCute(text, language, {
      naturalPause: extra?.naturalPause ?? true,
      elevenLabsApiKey: extra?.elevenLabsApiKey,
      elevenLabsVoiceId: extra?.elevenLabsVoiceId,
      useServerElevenLabs: extra?.useServerElevenLabs,
      onStart,
      onEnd,
    });
    return;
  }
  speakCute(text, language, {
    rate,
    pitch,
    volume: 1,
    naturalPause: extra?.naturalPause ?? true,
    elevenLabsApiKey: extra?.elevenLabsApiKey,
    elevenLabsVoiceId: extra?.elevenLabsVoiceId,
    useServerElevenLabs: extra?.useServerElevenLabs,
    onStart,
    onEnd,
  });
}

export function stopZoyaSpeech() {
  activeSpeechSession += 1;
  clearPlaybackHandles();
}

export function startVoiceRecognition(
  language: TalkLanguage,
  onPartial: (text: string) => void,
  onFinal: (text: string) => void,
  onError: (err: string) => void
) {
  stopVoiceRecognition();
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
    onError('Browser voice recognition unavailable. Type your command below or use a Chromium browser.');
    return;
  }

  try {
    const rec = new SpeechRec();
    rec.lang = language === 'Urdu' ? 'ur-PK' : language === 'Hindi' ? 'hi-IN' : 'en-US';
    rec.interimResults = true;
    rec.continuous = false;
    let finalCaptured = '';

    rec.onresult = (event) => {
      let transcript = '';
      let isFinal = false;
      for (let i = 0; i < event.results.length; i++) {
        transcript += event.results[i][0]?.transcript ?? '';
        if (event.results[i].isFinal) isFinal = true;
      }
      if (isFinal) {
        finalCaptured = transcript.trim();
        onFinal(finalCaptured);
      } else {
        onPartial(transcript.trim());
      }
    };

    rec.onerror = (ev) => {
      onError(`Voice capture error: ${ev.error}`);
    };

    rec.onend = () => {
      activeRecognition = null;
      if (!finalCaptured) {
        onError('Kuch sunai nahi diya, dobara bolein.');
      }
    };

    activeRecognition = rec;
    rec.start();
  } catch (e: unknown) {
    onError(e instanceof Error ? e.message : 'Unable to start microphone.');
  }
}

export function stopVoiceRecognition() {
  try {
    activeRecognition?.stop();
  } catch {
    // ignore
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

export async function requestBrowserPermission(kind: 'microphone' | 'camera' | 'notifications'): Promise<boolean> {
  try {
    if (kind === 'notifications') {
      if ('Notification' in window) {
        const res = await Notification.requestPermission();
        return res === 'granted';
      }
      return true;
    }
    if (kind === 'microphone') {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      stream.getTracks().forEach((t) => t.stop());
      return true;
    }
    if (kind === 'camera') {
      const stream = await navigator.mediaDevices.getUserMedia({ video: true });
      stream.getTracks().forEach((t) => t.stop());
      return true;
    }
  } catch {
    return false;
  }
  return false;
}

export function openWhatsAppShare(message: string) {
  const url = `https://wa.me/?text=${encodeURIComponent(message)}`;
  const a = document.createElement('a');
  a.href = url;
  a.target = '_blank';
  a.rel = 'noopener noreferrer';
  a.click();
}
