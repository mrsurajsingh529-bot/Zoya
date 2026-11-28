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

function getAiClient(customKey?: string): GoogleGenAI | null {
  const override = customKey?.trim();
  const key =
    override && override !== 'MY_GEMINI_API_KEY'
      ? override
      : process.env.GEMINI_API_KEY?.trim();
  if (!key || key === 'MY_GEMINI_API_KEY') return null;
  return new GoogleGenAI({
    apiKey: key,
    httpOptions: {
      headers: {
        'User-Agent': 'aistudio-build',
      },
    },
  });
}

function resolveValidModel(requested?: string): string {
  if (requested === 'gemini-3.1-flash-lite') return 'gemini-3.1-flash-lite';
  return 'gemini-4-hydrogen';
}

async function startServer() {
  const app = express();
  app.use(express.json({ limit: '12mb' }));

  app.get('/api/health', (_req, res) => {
    const key = process.env.GEMINI_API_KEY?.trim();
    res.json({
      ok: true,
      aiConfigured: Boolean(key && key !== 'MY_GEMINI_API_KEY'),
    });
  });

  app.post('/api/zoya/verify-key', async (req, res) => {
    const rawKey = typeof req.body?.apiKey === 'string' ? req.body.apiKey.trim() : '';
    if (!rawKey || rawKey === 'MY_GEMINI_API_KEY') {
      return res.status(400).json({ ok: false, error: 'No key to check.' });
    }

    try {
      const response = await fetch(
        `https://generativelanguage.googleapis.com/v1beta/models?key=${encodeURIComponent(rawKey)}`,
        {
          method: 'GET',
          headers: { 'User-Agent': 'aistudio-build' },
        }
      );
      if (response.ok) {
        return res.json({ ok: true, message: 'Working • Connected to Gemini.' });
      }
      const errData = (await response.json().catch(() => null)) as
        | { error?: { message?: string } }
        | null;
      const errMsg = errData?.error?.message || `Key rejected (HTTP ${response.status}).`;
      return res.status(400).json({ ok: false, error: errMsg });
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Network error while checking key.';
      return res.status(502).json({ ok: false, error: msg });
    }
  });

  app.post('/api/zoya/chat', async (req, res) => {
    const customKey =
      typeof req.headers['x-gemini-api-key'] === 'string'
        ? req.headers['x-gemini-api-key']
        : undefined;
    const ai = getAiClient(customKey);
    if (!ai) {
      return res.status(503).json({
        error: 'Gemini API key is not configured. Check Settings > Secrets.',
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
          ? 'Reply primarily in natural conversational Hinglish / Roman Hindi.'
          : 'Reply in natural, expressive English.';

      const systemInstruction = `You are ${safeAssistantName} AI (v4.7), a REAL Action AI Assistant created by ${userName}—NOT just a chatbot.
User's name: ${userName}.
Your character name: ${safeAssistantName}.
Active Persona & Mood: ${moodName} (${moodEmoji}) -> ${moodBehavior}
Language Rule: ${langInstruction}
Keep responses concise (1-2 punchy, natural sentences) unless detailed explanation is requested.

User Memories (always remember these naturally):
${memoryBlock}

CRITICAL RULE:
You MUST trigger a real device/app action whenever the user asks to open an app, call someone, send WhatsApp, play a song, search Google/YouTube, set an alarm, or toggle torch/settings.
NEVER reply "khol diya", "kar diya", "chala diya", or "call kar diya" without setting the matching "action" field!
Return action string from:
- "open_app:<app_name>" (YouTube, Instagram, WhatsApp, Chrome, Maps, Camera, Gallery, Settings, Play Store, Gmail, Facebook, Spotify)
- "youtube_search:<song_or_query>" (when user says "YouTube pe [song] chalao")
- "play_music:<song_or_empty>" (when user says "gaana bajao" or "play music")
- "google_search:<query>" (when user says "Google pe search karo ...")
- "call:<contact_name_or_number>"
- "whatsapp:<recipient>:<message>"
- "alarm:<time>:<title>"
- "torch_on" / "torch_off"
- "bluetooth_on" / "bluetooth_off"
- "wifi_on" / "wifi_off"
- "brightness_full" / "brightness_low"
- "lock_phone"
- "touch_guard_on" / "touch_guard_off"
- "edge_lighting_on" / "edge_lighting_off"
- "open_live_camera" / "open_whiteboard"
- "reminder:<time>:<title>"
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

      const modelName = resolveValidModel(requestedModel);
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

      const response = await ai.models.generateContent({
        model: modelName,
        contents,
        config,
      });

      const raw = (response.text ?? '{}').trim();
      const parsed = JSON.parse(raw);
      res.json({
        reply: parsed.reply || raw,
        action: parsed.action || null,
        memoryToSave: parsed.memoryToSave || null,
      });
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Gemini request failed.';
      res.status(502).json({ error: msg });
    }
  });

  app.post('/api/zoya/vision', async (req, res) => {
    const customKey =
      typeof req.headers['x-gemini-api-key'] === 'string'
        ? req.headers['x-gemini-api-key']
        : undefined;
    const ai = getAiClient(customKey);
    if (!ai) {
      return res.status(503).json({
        error: 'Gemini API key is not configured. Check Settings > Secrets.',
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

      const response = await ai.models.generateContent({
        model: resolveValidModel(requestedModel),
        contents: {
          parts: [
            { inlineData: { mimeType, data: cleanBase64 } },
            { text: prompt },
          ],
        },
        config: {
          systemInstruction: `You are ${safeAssistantName} AI talking to ${userName} in ${moodName} mood (${moodBehavior}). ${langHint} Keep your response clear and under 3 sentences.`,
        },
      });

      res.json({ reply: response.text ?? 'Image analyzed.' });
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Vision analysis failed.';
      res.status(502).json({ error: msg });
    }
  });

  app.post('/api/zoya/briefing', async (req, res) => {
    const customKey =
      typeof req.headers['x-gemini-api-key'] === 'string'
        ? req.headers['x-gemini-api-key']
        : undefined;
    const ai = getAiClient(customKey);
    if (!ai) {
      return res.status(503).json({
        error: 'Gemini API key is not configured. Check Settings > Secrets.',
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

      const response = await ai.models.generateContent({
        model: resolveValidModel(requestedModel),
        contents: `You are ${safeAssistantName} AI. Give a warm Good Morning briefing to ${userName} in ${moodName} mood (${moodBehavior}) in ${language}. Mention today's weather (24°C, clear sky), remind them of their schedule (${remindersText}), and add a motivational wish in 2-3 short sentences.`,
      });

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
