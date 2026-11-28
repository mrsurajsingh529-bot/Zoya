import React, { useEffect, useRef, useState } from 'react';
import {
  AudioLines,
  Bluetooth,
  Camera,
  Eraser,
  Flashlight,
  History,
  Home,
  Menu,
  MessageSquare,
  Mic,
  Palette,
  Paintbrush,
  Send,
  Settings,
  Shield,
  SlidersHorizontal,
  Sparkles,
  Square,
  Sun,
  Trash2,
  Undo2,
  Volume2,
  Wifi,
  Moon,
  RotateCw,
  X,
} from 'lucide-react';
import type {
  AppScreen,
  ChatMessage,
  DeviceHardwareState,
  TalkLanguage,
  ZoyaAvatar,
  ZoyaMood,
  ZoyaPersistentSettings,
  ZoyaTheme,
} from '../data/zoyaTypes';
import { ZoyaAvatarImage, ZoyaAvatarOrb, ZoyaSubScreenTopBar, ZoyaWaveformStrip } from './ZoyaOrbAndEffects';
import { openWhatsAppShare } from '../services/zoyaAudioAndDevice';

export const DrawerSidebar: React.FC<{
  state: ZoyaPersistentSettings;
  activeScreen: AppScreen;
  theme: ZoyaTheme;
  avatar: ZoyaAvatar;
  onNavigate: (screen: AppScreen) => void;
  onToggleWakeWord: () => void;
  onClose?: () => void;
}> = ({ state, activeScreen, theme, avatar, onNavigate, onToggleWakeWord, onClose }) => {
  const navItems: Array<{ label: string; screen: AppScreen; icon: React.ReactNode }> = [
    { label: 'Home', screen: 'HOME', icon: <Home className="w-4 h-4" /> },
    { label: 'Settings', screen: 'SETTINGS', icon: <Settings className="w-4 h-4" /> },
    { label: 'Whiteboard', screen: 'WHITEBOARD', icon: <Paintbrush className="w-4 h-4" /> },
    { label: 'Live Camera', screen: 'LIVE_CAMERA', icon: <Camera className="w-4 h-4" /> },
    { label: 'Edge Lighting Studio', screen: 'EDGE_LIGHTING', icon: <Sparkles className="w-4 h-4" /> },
    { label: 'Gemini Live Talk', screen: 'LIVE_TALK', icon: <AudioLines className="w-4 h-4" /> },
    { label: 'Chat History', screen: 'CHAT_HISTORY', icon: <History className="w-4 h-4" /> },
    { label: 'Themes (UI)', screen: 'THEMES', icon: <Palette className="w-4 h-4" /> },
    { label: 'Quick Controls', screen: 'DEVICE_CONTROLS', icon: <SlidersHorizontal className="w-4 h-4" /> },
  ];

  return (
    <aside
      className="flex flex-col h-full w-72 shrink-0 border-r border-white/10 p-4 select-none"
      style={{
        background: `linear-gradient(180deg, ${theme.bgTop}, ${theme.bgMid}, ${theme.bgBottom})`,
      }}
    >
      <div className="flex items-center gap-3 pb-4 border-b border-white/10">
        <div className="w-12 h-12 rounded-full overflow-hidden border-2 shrink-0" style={{ borderColor: theme.accent }}>
          <ZoyaAvatarImage avatar={avatar} className="w-full h-full" />
        </div>
        <div className="min-w-0 flex-1">
          <div className="font-display font-bold text-base text-white truncate">
            {(state.assistantName || 'Zoya').trim()} AI
          </div>
          <div className="text-xs truncate" style={{ color: theme.accent }}>
            v4.7 · by {state.userName || 'Suraj Boss'}
          </div>
          <button
            type="button"
            onClick={onToggleWakeWord}
            className="mt-1.5 inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-semibold border transition-colors cursor-pointer"
            style={{
              backgroundColor: state.wakeWordEnabled ? 'rgba(16, 185, 129, 0.18)' : theme.surface,
              borderColor: state.wakeWordEnabled ? 'rgba(16, 185, 129, 0.55)' : 'rgba(255,255,255,0.14)',
              color: '#FFFFFF',
            }}
          >
            <span
              className="w-1.5 h-1.5 rounded-full"
              style={{ backgroundColor: state.wakeWordEnabled ? '#10B981' : 'rgba(255,255,255,0.45)' }}
            />
            {state.wakeWordEnabled ? `Hey ${state.assistantName || 'Zoya'} ON` : `Hey ${state.assistantName || 'Zoya'} OFF`}
          </button>
        </div>
        {onClose && (
          <button
            type="button"
            onClick={onClose}
            aria-label="Close menu"
            className="lg:hidden min-h-[40px] min-w-[40px] flex items-center justify-center rounded-xl text-white/70 hover:text-white cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        )}
      </div>

      <nav className="flex-1 overflow-y-auto py-3 space-y-1">
        {navItems.map((item) => {
          const active = activeScreen === item.screen;
          return (
            <button
              key={item.screen}
              type="button"
              onClick={() => {
                onNavigate(item.screen);
                onClose?.();
              }}
              className="w-full min-h-[44px] flex items-center gap-3 px-3 py-2 rounded-xl text-sm font-medium transition-colors cursor-pointer whitespace-nowrap"
              style={{
                backgroundColor: active ? theme.surface : 'transparent',
                border: active ? `1px solid ${theme.accent}99` : '1px solid transparent',
                color: active ? '#FFFFFF' : 'rgba(255,255,255,0.82)',
              }}
            >
              <span
                className="w-8 h-8 rounded-lg flex items-center justify-center shrink-0"
                style={{
                  backgroundColor: active ? theme.accent : `${theme.accent}24`,
                  color: active ? '#FFFFFF' : theme.accent,
                }}
              >
                {item.icon}
              </span>
              <span className="truncate">{item.label}</span>
            </button>
          );
        })}
      </nav>

      <div className="pt-3 border-t border-white/10 text-[11px] text-white/45">
        Crafted with love by Suraj Boss
      </div>
    </aside>
  );
};

export const HomeScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  avatar: ZoyaAvatar;
  mood: ZoyaMood;
  isListening: boolean;
  isThinking: boolean;
  isSpeaking: boolean;
  lastTranscript: string;
  lastReply: string;
  apiError: string | null;
  touchGuardArmed: boolean;
  onOpenDrawer: () => void;
  onNavigate: (screen: AppScreen) => void;
  onToggleWakeWord: () => void;
  onSendMessage: (msg: string) => void;
  onToggleVoice: () => void;
}> = ({
  state,
  theme,
  avatar,
  mood,
  isListening,
  isThinking,
  isSpeaking,
  lastTranscript,
  lastReply,
  apiError,
  touchGuardArmed,
  onOpenDrawer,
  onNavigate,
  onToggleWakeWord,
  onSendMessage,
  onToggleVoice,
}) => {
  const [draft, setDraft] = useState('');

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!draft.trim()) return;
    onSendMessage(draft);
    setDraft('');
  };

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto px-4 py-3">
      {/* Top Bar */}
      <header className="flex items-center justify-between gap-3 py-1 shrink-0">
        <button
          type="button"
          onClick={onOpenDrawer}
          aria-label="Open menu"
          className="lg:hidden min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full border border-white/15 cursor-pointer"
          style={{ backgroundColor: `${theme.surface}DD` }}
        >
          <Menu className="w-5 h-5 text-white" />
        </button>

        <div className="flex flex-col items-center lg:items-start flex-1">
          <div className="flex items-center gap-2">
            <span
              className="w-7 h-7 rounded-full overflow-hidden border-2 shrink-0 shadow-md"
              style={{ borderColor: theme.accent, boxShadow: `0 0 12px ${theme.glow}66` }}
            >
              <ZoyaAvatarImage avatar={avatar} className="w-full h-full" />
            </span>
            <span className="font-display text-xl font-bold text-white whitespace-nowrap">
              {(state.assistantName || 'Zoya').trim()} AI
            </span>
          </div>
          <span className="text-xs text-white/60">Your voice, my world</span>
        </div>

        <button
          type="button"
          onClick={onToggleWakeWord}
          className="min-h-[38px] inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full text-xs font-semibold border transition-colors cursor-pointer shrink-0"
          style={{
            backgroundColor: state.wakeWordEnabled ? 'rgba(16, 185, 129, 0.18)' : `${theme.surface}EE`,
            borderColor: state.wakeWordEnabled ? 'rgba(16, 185, 129, 0.6)' : 'rgba(255,255,255,0.16)',
            color: '#FFFFFF',
          }}
        >
          <span
            className="w-2 h-2 rounded-full"
            style={{ backgroundColor: state.wakeWordEnabled ? '#10B981' : 'rgba(255,255,255,0.45)' }}
          />
          {state.wakeWordEnabled ? 'ON' : 'OFF'}
        </button>
      </header>

      {/* Center Hero Orb */}
      <div className="flex-1 flex flex-col items-center justify-center py-4 min-h-0">
        <ZoyaAvatarOrb
          avatar={avatar}
          theme={theme}
          isActive={isListening || isThinking || isSpeaking}
          orb3DEnabled={state.orb3DEnabled}
          showSideEqualizer={true}
          sizePx={164}
          onClick={() => onNavigate('LIVE_TALK')}
        />

        {apiError ? (
          <div className="mt-4 w-full rounded-2xl px-4 py-2.5 text-xs text-red-200 bg-red-950/70 border border-red-500/40">
            {apiError}
          </div>
        ) : lastReply ? (
          <button
            type="button"
            onClick={() => onNavigate('CHAT_HISTORY')}
            className="mt-4 w-full text-left rounded-2xl px-4 py-3 text-sm text-white/90 border transition-colors cursor-pointer"
            style={{
              backgroundColor: `${theme.surface}DD`,
              borderColor: `${theme.accent}55`,
            }}
          >
            <p className="line-clamp-3">{lastReply}</p>
          </button>
        ) : null}
      </div>

      {/* Quick Action Row */}
      <div className="flex items-center gap-2 overflow-x-auto pb-2 shrink-0 no-scrollbar">
        {[
          { label: touchGuardArmed ? 'Guard ON' : 'Touch Guard', icon: <Shield className="w-3.5 h-3.5" />, screen: 'TOUCH_GUARD' as AppScreen, active: touchGuardArmed },
          { label: 'Whiteboard', icon: <Paintbrush className="w-3.5 h-3.5" />, screen: 'WHITEBOARD' as AppScreen, active: false },
          { label: 'Edge Lighting', icon: <Sparkles className="w-3.5 h-3.5" />, screen: 'EDGE_LIGHTING' as AppScreen, active: state.edgeLightingEnabled },
          { label: 'Live Talk', icon: <AudioLines className="w-3.5 h-3.5" />, screen: 'LIVE_TALK' as AppScreen, active: false },
          { label: 'Controls', icon: <SlidersHorizontal className="w-3.5 h-3.5" />, screen: 'DEVICE_CONTROLS' as AppScreen, active: false },
          { label: 'Briefing', icon: <Sun className="w-3.5 h-3.5" />, screen: 'GOOD_MORNING' as AppScreen, active: false },
        ].map((chip) => (
          <button
            key={chip.label}
            type="button"
            onClick={() => onNavigate(chip.screen)}
            className="min-h-[38px] inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-medium border whitespace-nowrap shrink-0 transition-colors cursor-pointer"
            style={{
              backgroundColor: chip.active ? `${theme.accent}33` : `${theme.surface}E6`,
              borderColor: chip.active ? theme.accent : theme.surfaceBorder,
              color: '#FFFFFF',
            }}
          >
            <span style={{ color: theme.accent }}>{chip.icon}</span>
            {chip.label}
          </button>
        ))}
      </div>

      {/* Status + Mood Selector Bar */}
      <button
        type="button"
        onClick={() => onNavigate('PERSONA_MOOD')}
        className="w-full min-h-[42px] flex items-center justify-between gap-3 px-4 py-2 rounded-full border mb-2.5 text-xs transition-colors cursor-pointer shrink-0"
        style={{
          backgroundColor: `${theme.surface}DD`,
          borderColor: theme.surfaceBorder,
        }}
      >
        <span className="truncate text-white/80">
          {isListening
            ? lastTranscript || 'Sun rahi hoon...'
            : isThinking
            ? 'Zoya soch rahi hai...'
            : '"Hey Zoya" bolo...'}
        </span>
        <span className="font-semibold shrink-0 whitespace-nowrap" style={{ color: theme.accent }}>
          {mood.emoji} {mood.name}
        </span>
      </button>

      {/* Type a message input */}
      <form
        onSubmit={submit}
        className="flex items-center gap-2 rounded-full pl-4 pr-1.5 py-1.5 border mb-3 shrink-0"
        style={{
          backgroundColor: `${theme.surface}EE`,
          borderColor: theme.surfaceBorder,
        }}
      >
        <input
          type="text"
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          placeholder="Type a message..."
          className="flex-1 bg-transparent text-sm text-white placeholder:text-white/45 focus:outline-none min-h-[36px]"
        />
        <button
          type="submit"
          aria-label="Send message"
          className="w-10 h-10 rounded-full flex items-center justify-center text-white shrink-0 transition-transform active:scale-95 cursor-pointer"
          style={{
            background: `linear-gradient(135deg, ${theme.accentSecondary}, ${theme.accent})`,
          }}
        >
          <Send className="w-4 h-4" />
        </button>
      </form>

      {/* Bottom Dock: Camera | Mic Orb | Chat */}
      <div className="flex flex-col items-center shrink-0 pb-1">
        <div
          className="w-full flex items-center justify-evenly py-3 px-4 rounded-3xl border backdrop-blur-md"
          style={{
            backgroundColor: `${theme.surface}BB`,
            borderColor: 'rgba(255,255,255,0.1)',
          }}
        >
          <button
            type="button"
            onClick={() => onNavigate('LIVE_CAMERA')}
            aria-label="Live Camera"
            className="w-12 h-12 rounded-full bg-white/10 hover:bg-white/15 flex items-center justify-center text-white transition-colors cursor-pointer"
          >
            <Camera className="w-5 h-5" />
          </button>

          <button
            type="button"
            onClick={onToggleVoice}
            aria-label={isListening ? 'Stop speaking' : 'Tap to speak'}
            className="w-16 h-16 rounded-full flex items-center justify-center text-white border-2 border-white/25 shadow-xl transition-transform active:scale-95 cursor-pointer"
            style={{
              background: isListening
                ? 'linear-gradient(135deg, #EF4444, #FF2A6D)'
                : `linear-gradient(135deg, ${theme.accentSecondary}, ${theme.accent})`,
              boxShadow: `0 0 24px ${theme.glow}66`,
            }}
          >
            {isListening ? <Square className="w-6 h-6" /> : <Mic className="w-7 h-7" />}
          </button>

          <button
            type="button"
            onClick={() => onNavigate('CHAT_HISTORY')}
            aria-label="Chat History"
            className="w-12 h-12 rounded-full bg-white/10 hover:bg-white/15 flex items-center justify-center text-white transition-colors cursor-pointer"
          >
            <MessageSquare className="w-5 h-5" />
          </button>
        </div>
        <p className="text-xs font-medium text-white/75 mt-1.5">
          {isListening ? 'Listening... Tap to stop' : 'Tap to speak'}
        </p>
        <p className="text-[11px] text-white/45">Ready when you are</p>
      </div>
    </div>
  );
};

export const LiveTalkScreen: React.FC<{
  state: ZoyaPersistentSettings;
  theme: ZoyaTheme;
  avatar: ZoyaAvatar;
  isListening: boolean;
  isThinking: boolean;
  isSpeaking: boolean;
  lastTranscript: string;
  lastReply: string;
  apiError: string | null;
  onBack: () => void;
  onSelectLanguage: (lang: TalkLanguage) => void;
  onToggleVoice: () => void;
}> = ({
  state,
  theme,
  avatar,
  isListening,
  isThinking,
  isSpeaking,
  lastTranscript,
  lastReply,
  apiError,
  onBack,
  onSelectLanguage,
  onToggleVoice,
}) => {
  const langs: Array<{ id: TalkLanguage; label: string }> = [
    { id: 'Urdu', label: 'اردو' },
    { id: 'Hindi', label: 'Hindi' },
    { id: 'English', label: 'English' },
  ];

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Zoya • Live" onBack={onBack} />
      <div className="flex-1 flex flex-col items-center justify-center px-6 py-6 gap-6">
        <ZoyaAvatarOrb
          avatar={avatar}
          theme={theme}
          isActive={isListening || isThinking || isSpeaking}
          orb3DEnabled={state.orb3DEnabled}
          showSideEqualizer={false}
          sizePx={160}
          onClick={onToggleVoice}
        />

        {/* Urdu / Hindi / English buttons */}
        <div className="grid grid-cols-3 gap-2.5 w-full max-w-sm">
          {langs.map((l) => {
            const active = state.selectedLanguage === l.id;
            return (
              <button
                key={l.id}
                type="button"
                onClick={() => onSelectLanguage(l.id)}
                className="min-h-[44px] rounded-full text-sm font-bold text-white border transition-all cursor-pointer"
                style={{
                  background: active
                    ? `linear-gradient(135deg, ${theme.accentSecondary}, ${theme.accent})`
                    : theme.surface,
                  borderColor: active ? 'rgba(255,255,255,0.4)' : `${theme.accent}66`,
                }}
              >
                {l.label}
              </button>
            );
          })}
        </div>

        <div className="text-center max-w-md space-y-2">
          {lastTranscript && (
            <p className="text-xs text-white/60">&ldquo;{lastTranscript}&rdquo;</p>
          )}
          <p className="text-base font-medium text-white">
            {isThinking
              ? 'Zoya jawab tayyar kar rahi hai...'
              : isListening
              ? 'Boliye, Zoya sun rahi hai...'
              : lastReply || 'Urdu, Hindi ya English select karein aur mic dabakar baat karein.'}
          </p>
          {apiError && <p className="text-xs text-red-300">{apiError}</p>}
        </div>

        <button
          type="button"
          onClick={onToggleVoice}
          aria-label="Speak"
          className="w-16 h-16 rounded-full flex items-center justify-center text-white border-2 border-white/30 shadow-xl transition-transform active:scale-95 cursor-pointer"
          style={{
            background: isListening
              ? 'linear-gradient(135deg, #EF4444, #FF2A6D)'
              : `linear-gradient(135deg, ${theme.accentSecondary}, ${theme.accent})`,
          }}
        >
          {isListening ? <Square className="w-6 h-6" /> : <Mic className="w-7 h-7" />}
        </button>

        <ZoyaWaveformStrip
          color={theme.accent}
          isAnimating={isListening || isSpeaking}
          className="w-full max-w-xs"
        />
      </div>
    </div>
  );
};

export const ChatHistoryScreen: React.FC<{
  messages: ChatMessage[];
  userName: string;
  assistantName?: string;
  theme: ZoyaTheme;
  onBack: () => void;
  onSend: (text: string) => void;
  onClear: () => void;
}> = ({ messages, userName, assistantName = 'Zoya', theme, onBack, onSend, onClear }) => {
  const [draft, setDraft] = useState('');

  const handleSend = (e: React.FormEvent) => {
    e.preventDefault();
    if (!draft.trim()) return;
    onSend(draft);
    setDraft('');
  };

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar
        title="Chat History"
        subtitle={`${messages.length} messages saved`}
        onBack={onBack}
        trailing={
          messages.length > 0 && (
            <button
              type="button"
              onClick={onClear}
              aria-label="Clear history"
              className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-xl text-white/70 hover:text-white cursor-pointer"
            >
              <Trash2 className="w-5 h-5" />
            </button>
          )
        }
      />

      <div className="flex-1 overflow-y-auto p-4 space-y-3">
        {messages.length === 0 ? (
          <div className="h-full flex items-center justify-center text-center text-sm text-white/55 px-6">
            Abhi koi baat nahi hui. Neeche message likhein ya mic se baat karein!
          </div>
        ) : (
          messages.map((msg) => (
            <div key={msg.id} className={`flex ${msg.isUser ? 'justify-end' : 'justify-start'}`}>
              <div
                className="max-w-[82%] rounded-2xl px-4 py-2.5 border text-sm text-white"
                style={{
                  backgroundColor: msg.isUser ? theme.accent : theme.surface,
                  borderColor: msg.isUser ? 'rgba(255,255,255,0.2)' : theme.surfaceBorder,
                }}
              >
                <p>{msg.text}</p>
                <p className="text-[11px] text-white/60 mt-1">
                  {msg.isUser ? userName : `${assistantName} (${msg.moodName})`} ·{' '}
                  {new Date(msg.timestamp).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                </p>
              </div>
            </div>
          ))
        )}
      </div>

      <form
        onSubmit={handleSend}
        className="flex items-center gap-2 m-4 rounded-full pl-4 pr-1.5 py-1.5 border"
        style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
      >
        <input
          type="text"
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          placeholder="Message Zoya..."
          className="flex-1 bg-transparent text-sm text-white placeholder:text-white/45 focus:outline-none min-h-[38px]"
        />
        <button
          type="submit"
          className="w-10 h-10 rounded-full flex items-center justify-center text-white cursor-pointer"
          style={{ backgroundColor: theme.accent }}
          aria-label="Send"
        >
          <Send className="w-4 h-4" />
        </button>
      </form>
    </div>
  );
};

export const WhiteboardScreen: React.FC<{
  theme: ZoyaTheme;
  isThinking: boolean;
  onBack: () => void;
  onAnalyzeBitmap: (dataUrl: string, prompt: string) => Promise<string>;
}> = ({ theme, isThinking, onBack, onAnalyzeBitmap }) => {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const drawingRef = useRef(false);
  const historyRef = useRef<ImageData[]>([]);
  const [brushColor, setBrushColor] = useState('#FF6A1A');
  const [brushWidth, setBrushWidth] = useState(5);
  const [result, setResult] = useState<string | null>(null);

  const colors = ['#FFFFFF', '#FF6A1A', '#FF2A6D', '#00E5FF', '#22C55E', '#FACC15'];

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.fillStyle = '#120908';
    ctx.fillRect(0, 0, canvas.width, canvas.height);
  }, []);

  const getPos = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const canvas = canvasRef.current!;
    const rect = canvas.getBoundingClientRect();
    return {
      x: ((e.clientX - rect.left) / rect.width) * canvas.width,
      y: ((e.clientY - rect.top) / rect.height) * canvas.height,
    };
  };

  const onDown = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    historyRef.current.push(ctx.getImageData(0, 0, canvas.width, canvas.height));
    if (historyRef.current.length > 20) historyRef.current.shift();

    drawingRef.current = true;
    const { x, y } = getPos(e);
    ctx.beginPath();
    ctx.moveTo(x, y);
    ctx.strokeStyle = brushColor;
    ctx.lineWidth = brushWidth;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
  };

  const onMove = (e: React.PointerEvent<HTMLCanvasElement>) => {
    if (!drawingRef.current) return;
    const ctx = canvasRef.current?.getContext('2d');
    if (!ctx) return;
    const { x, y } = getPos(e);
    ctx.lineTo(x, y);
    ctx.stroke();
  };

  const onUp = () => {
    drawingRef.current = false;
  };

  const undo = () => {
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    const prev = historyRef.current.pop();
    if (ctx && prev) ctx.putImageData(prev, 0, 0);
  };

  const clear = () => {
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    if (!canvas || !ctx) return;
    ctx.fillStyle = '#120908';
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    setResult(null);
  };

  const askZoya = async () => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const dataUrl = canvas.toDataURL('image/jpeg', 0.85);
    const reply = await onAnalyzeBitmap(
      dataUrl,
      'Look at this whiteboard drawing or math/text written by the user. Explain, solve, or respond warmly.'
    );
    setResult(reply);
  };

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar
        title="Whiteboard"
        subtitle="Drawing + AI Vision Solver"
        onBack={onBack}
        trailing={
          <div className="flex items-center gap-1">
            <button
              type="button"
              onClick={undo}
              aria-label="Undo"
              className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-xl text-white/80 hover:bg-white/10 cursor-pointer"
            >
              <Undo2 className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={clear}
              aria-label="Clear"
              className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-xl text-white/80 hover:bg-white/10 cursor-pointer"
            >
              <Eraser className="w-4 h-4" />
            </button>
          </div>
        }
      />

      <div className="flex items-center justify-between px-4 py-2.5 gap-3">
        <div className="flex items-center gap-2">
          {colors.map((c) => (
            <button
              key={c}
              type="button"
              onClick={() => setBrushColor(c)}
              aria-label={`Color ${c}`}
              className="w-7 h-7 rounded-full border-2 cursor-pointer transition-transform"
              style={{
                backgroundColor: c,
                borderColor: brushColor === c ? theme.accent : 'rgba(255,255,255,0.25)',
                transform: brushColor === c ? 'scale(1.15)' : 'scale(1)',
              }}
            />
          ))}
        </div>
        <div className="flex items-center gap-1.5">
          {[
            { w: 3, lbl: 'S' },
            { w: 6, lbl: 'M' },
            { w: 12, lbl: 'L' },
          ].map((b) => (
            <button
              key={b.lbl}
              type="button"
              onClick={() => setBrushWidth(b.w)}
              className="px-3 py-1 rounded-lg text-xs font-bold text-white cursor-pointer"
              style={{ backgroundColor: brushWidth === b.w ? theme.accent : theme.surface }}
            >
              {b.lbl}
            </button>
          ))}
        </div>
      </div>

      <div className="flex-1 px-4 pb-2 min-h-0">
        <canvas
          ref={canvasRef}
          width={720}
          height={540}
          onPointerDown={onDown}
          onPointerMove={onMove}
          onPointerUp={onUp}
          onPointerLeave={onUp}
          className="w-full h-full rounded-2xl border touch-none cursor-crosshair bg-[#120908]"
          style={{ borderColor: theme.surfaceBorder }}
        />
      </div>

      {result && (
        <div
          className="mx-4 mb-2 rounded-2xl p-3 text-sm text-white border"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          {result}
        </div>
      )}

      <div className="p-4 pt-2">
        <button
          type="button"
          disabled={isThinking}
          onClick={askZoya}
          className="w-full min-h-[48px] rounded-2xl font-bold text-sm text-white flex items-center justify-center gap-2 cursor-pointer disabled:opacity-60"
          style={{ backgroundColor: theme.accent }}
        >
          <Sparkles className="w-4 h-4" />
          {isThinking ? 'Zoya dekh rahi hai...' : 'Ask Zoya to Read / Solve'}
        </button>
      </div>
    </div>
  );
};

export const LiveCameraScreen: React.FC<{
  theme: ZoyaTheme;
  isThinking: boolean;
  onBack: () => void;
  onAnalyzeImage: (dataUrl: string, prompt: string) => Promise<string>;
}> = ({ theme, isThinking, onBack, onAnalyzeImage }) => {
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const [cameraActive, setCameraActive] = useState(false);
  const [camError, setCamError] = useState<string | null>(null);
  const [visionReply, setVisionReply] = useState<string | null>(null);

  const startCamera = async () => {
    setCamError(null);
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
      streamRef.current = stream;
      if (videoRef.current) {
        videoRef.current.srcObject = stream;
      }
      setCameraActive(true);
    } catch {
      setCamError('Camera permission denied or unavailable on this device.');
    }
  };

  useEffect(() => {
    startCamera();
    return () => {
      streamRef.current?.getTracks().forEach((t) => t.stop());
    };
  }, []);

  const captureAndAsk = async () => {
    const video = videoRef.current;
    if (!video || !cameraActive) return;
    const canvas = document.createElement('canvas');
    canvas.width = video.videoWidth || 640;
    canvas.height = video.videoHeight || 480;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
    const dataUrl = canvas.toDataURL('image/jpeg', 0.85);
    const reply = await onAnalyzeImage(
      dataUrl,
      'Describe what you see in this camera frame and respond warmly to the user.'
    );
    setVisionReply(reply);
  };

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Live Camera" subtitle="Zoya dekhti hai · Multimodal Vision" onBack={onBack} />

      <div
        className="flex-1 mx-4 my-2 rounded-3xl border overflow-hidden relative flex items-center justify-center"
        style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
      >
        <video
          ref={videoRef}
          autoPlay
          playsInline
          muted
          className={`w-full h-full object-cover ${cameraActive ? 'block' : 'hidden'}`}
        />
        {!cameraActive && (
          <div className="p-6 text-center space-y-3">
            <Camera className="w-12 h-12 mx-auto" style={{ color: theme.accent }} />
            <h2 className="font-bold text-white text-base">Live Camera: Zoya dekhti hai</h2>
            <p className="text-xs text-white/65 max-w-xs mx-auto">
              {camError ?? 'Camera permission allow karein taake Zoya aapke aas-paas ki cheezein dekh kar bata sake.'}
            </p>
            <button
              type="button"
              onClick={startCamera}
              className="px-5 py-2.5 rounded-xl text-sm font-semibold text-white cursor-pointer"
              style={{ backgroundColor: theme.accent }}
            >
              Allow Camera
            </button>
          </div>
        )}
      </div>

      {visionReply && (
        <div
          className="mx-4 mb-2 rounded-2xl p-3 text-sm text-white border"
          style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
        >
          {visionReply}
        </div>
      )}

      <div className="p-4 pt-2">
        <button
          type="button"
          disabled={!cameraActive || isThinking}
          onClick={captureAndAsk}
          className="w-full min-h-[48px] rounded-2xl font-bold text-sm text-white flex items-center justify-center gap-2 cursor-pointer disabled:opacity-50"
          style={{ backgroundColor: theme.accent }}
        >
          <Camera className="w-4 h-4" />
          {isThinking ? 'Zoya dekh rahi hai...' : 'Capture & Ask Zoya'}
        </button>
      </div>
    </div>
  );
};

export const DeviceControlsScreen: React.FC<{
  hw: DeviceHardwareState;
  theme: ZoyaTheme;
  onBack: () => void;
  onUpdateHw: (patch: Partial<DeviceHardwareState>) => void;
  onShowVoiceBanner: (cmd: string, reply: string) => void;
  onLockPhone: () => void;
}> = ({ hw, theme, onBack, onUpdateHw, onShowVoiceBanner, onLockPhone }) => {
  const tiles: Array<{ key: keyof DeviceHardwareState; label: string; icon: React.ReactNode; active: boolean; cmd: string; reply: string }> = [
    { key: 'wifiEnabled', label: 'Wi-Fi', icon: <Wifi className="w-5 h-5" />, active: hw.wifiEnabled, cmd: 'Wi-Fi toggle karo', reply: hw.wifiEnabled ? 'Wi-Fi band kar diya.' : 'Wi-Fi on kar diya.' },
    { key: 'bluetoothEnabled', label: 'Bluetooth', icon: <Bluetooth className="w-5 h-5" />, active: hw.bluetoothEnabled, cmd: 'Bluetooth off kar do', reply: hw.bluetoothEnabled ? 'Bluetooth band kar diya.' : 'Bluetooth on kar diya.' },
    { key: 'torchEnabled', label: 'Torch', icon: <Flashlight className="w-5 h-5" />, active: hw.torchEnabled, cmd: 'Torch on karo', reply: hw.torchEnabled ? 'Torch band kar di.' : 'Torch on kar di.' },
    { key: 'soundOn', label: 'Sound', icon: <Volume2 className="w-5 h-5" />, active: hw.soundOn, cmd: 'Sound toggle', reply: hw.soundOn ? 'Sound mute kar diya.' : 'Sound on kar diya.' },
    { key: 'darkMode', label: 'Dark mode', icon: <Moon className="w-5 h-5" />, active: hw.darkMode, cmd: 'Dark mode', reply: 'Dark mode updated.' },
    { key: 'autoRotate', label: 'Rotate', icon: <RotateCw className="w-5 h-5" />, active: hw.autoRotate, cmd: 'Auto rotate', reply: 'Screen rotation toggled.' },
  ];

  return (
    <div className="flex flex-col h-full w-full max-w-2xl mx-auto">
      <ZoyaSubScreenTopBar title="Device Controls" subtitle="Torch, Brightness, Bluetooth & Voice Actions" onBack={onBack} />
      <div className="flex-1 overflow-y-auto p-4 space-y-4">
        <div className="grid grid-cols-2 gap-3">
          {tiles.map((t) => (
            <button
              key={t.key}
              type="button"
              onClick={() => {
                onUpdateHw({ [t.key]: !t.active });
                onShowVoiceBanner(t.cmd, t.reply);
              }}
              className="flex items-center gap-3 p-4 rounded-2xl border text-left transition-colors cursor-pointer"
              style={{
                backgroundColor: t.active ? theme.accent : theme.surface,
                borderColor: t.active ? 'rgba(255,255,255,0.28)' : theme.surfaceBorder,
              }}
            >
              <span className="text-white">{t.icon}</span>
              <div>
                <div className="font-bold text-sm text-white">{t.label}</div>
                <div className="text-xs text-white/80">{t.active ? 'On' : 'Off'}</div>
              </div>
            </button>
          ))}
        </div>

        <div className="rounded-2xl p-4 border space-y-2" style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}>
          <div className="flex items-center justify-between text-sm">
            <span className="font-semibold text-white">Brightness</span>
            <span className="font-mono tabular-nums font-bold" style={{ color: theme.accent }}>
              {Math.round(hw.brightness * 100)}%
            </span>
          </div>
          <input
            type="range"
            min={0.2}
            max={1}
            step={0.02}
            value={hw.brightness}
            onChange={(e) => onUpdateHw({ brightness: Number(e.target.value) })}
            className="w-full accent-[#FF6A1A] cursor-pointer"
          />
        </div>

        <div className="space-y-2">
          <h3 className="text-xs font-semibold text-white/70">Voice & App Automation Shortcuts</h3>
          {[
            {
              cmd: 'Bluetooth off kar do',
              action: () => {
                onUpdateHw({ bluetoothEnabled: false });
                onShowVoiceBanner('Bluetooth off kar do.', 'Bluetooth band kar diya.');
              },
            },
            {
              cmd: 'Torch on karo, aur brightness full!',
              action: () => {
                onUpdateHw({ torchEnabled: true, brightness: 1 });
                onShowVoiceBanner('Torch on karo, aur brightness full.', 'Torch on, brightness full!');
              },
            },
            {
              cmd: 'Ali ko WhatsApp karo, main das minute mein aa raha hoon',
              action: () => {
                openWhatsAppShare('Main das minute mein aa raha hoon');
                onShowVoiceBanner('Ali ko WhatsApp karo, main das minute mein aa raha hoon', 'Message bhej diya jaan.');
              },
            },
            {
              cmd: 'Ab phone lock kar do',
              action: onLockPhone,
            },
          ].map((preset) => (
            <button
              key={preset.cmd}
              type="button"
              onClick={preset.action}
              className="w-full flex items-center gap-3 p-3.5 rounded-2xl border text-left text-sm text-white hover:bg-white/5 cursor-pointer"
              style={{ backgroundColor: theme.surface, borderColor: theme.surfaceBorder }}
            >
              <span
                className="w-9 h-9 rounded-xl flex items-center justify-center shrink-0"
                style={{ backgroundColor: theme.accent }}
              >
                <Mic className="w-4 h-4 text-white" />
              </span>
              <span>&ldquo;{preset.cmd}&rdquo;</span>
            </button>
          ))}
        </div>
      </div>
    </div>
  );
};
