import type { TalkLanguage } from '../data/zoyaTypes';

let activeRecognition: { stop: () => void; abort: () => void } | null = null;
let sirenCtx: AudioContext | null = null;
let sirenTimer: number | null = null;

export function speakZoya(
  text: string,
  language: TalkLanguage,
  rate: number,
  pitch: number,
  onStart?: () => void,
  onEnd?: () => void
) {
  if (typeof window === 'undefined' || !('speechSynthesis' in window) || !text.trim()) {
    onEnd?.();
    return;
  }
  window.speechSynthesis.cancel();
  const utter = new SpeechSynthesisUtterance(text);
  utter.lang = language === 'Urdu' ? 'ur-PK' : language === 'Hindi' ? 'hi-IN' : 'en-US';
  utter.rate = Math.max(0.6, Math.min(1.8, rate));
  utter.pitch = Math.max(0.7, Math.min(1.5, pitch));
  utter.onstart = () => onStart?.();
  utter.onend = () => onEnd?.();
  utter.onerror = () => onEnd?.();
  window.speechSynthesis.speak(utter);
}

export function stopZoyaSpeech() {
  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    window.speechSynthesis.cancel();
  }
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
