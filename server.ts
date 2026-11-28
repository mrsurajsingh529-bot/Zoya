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
    const elKey = process.env.ELEVENLABS_API_KEY?.trim();
    res.json({
      ok: true,
      aiConfigured: Boolean(key && key !== 'MY_GEMINI_API_KEY'),
      elevenLabsConfigured: Boolean(elKey),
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

  app.post('/api/zoya/verify-elevenlabs-key', async (req, res) => {
    const rawKey = typeof req.body?.apiKey === 'string' ? req.body.apiKey.trim() : '';
    if (!rawKey) {
      return res.status(400).json({ ok: false, error: 'No key to check.' });
    }

    try {
      const response = await fetch('https://api.elevenlabs.io/v1/user', {
        method: 'GET',
        headers: {
          'xi-api-key': rawKey,
          Accept: 'application/json',
        },
      });
      if (response.ok) {
        return res.json({ ok: true, message: 'Working • Connected to ElevenLabs.' });
      }
      const errData = (await response.json().catch(() => null)) as
        | { detail?: { message?: string } | string }
        | null;
      const detail =
        typeof errData?.detail === 'string'
          ? errData.detail
          : errData?.detail?.message || `Key rejected (HTTP ${response.status}).`;
      return res.status(400).json({ ok: false, error: detail });
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Network error while checking ElevenLabs key.';
      return res.status(502).json({ ok: false, error: msg });
    }
  });

  app.post('/api/zoya/tts', async (req, res) => {
    const headerKey =
      typeof req.headers['x-elevenlabs-api-key'] === 'string'
        ? req.headers['x-elevenlabs-api-key'].trim()
        : '';
    const apiKey = headerKey || process.env.ELEVENLABS_API_KEY?.trim() || '';
    if (!apiKey) {
      return res.status(503).json({ error: 'ElevenLabs API key not configured.' });
    }

    const rawText = typeof req.body?.text === 'string' ? req.body.text.trim() : '';
    if (!rawText) {
      return res.status(400).json({ error: 'Text is required for speech synthesis.' });
    }
    const cleanText = rawText.slice(0, 2000);
    const requestedVoiceId =
      typeof req.body?.voiceId === 'string' ? req.body.voiceId.trim() : '21m00Tcm4TlvDq8ikWAM';
    const safeVoiceId = /^[A-Za-z0-9]{10,40}$/.test(requestedVoiceId)
      ? requestedVoiceId
      : '21m00Tcm4TlvDq8ikWAM';
    const requestedSpeed =
      typeof req.body?.speed === 'number' && Number.isFinite(req.body.speed)
        ? Math.max(0.75, Math.min(1.15, req.body.speed))
        : 0.9;

    // Gentle sentence pause formatting so ElevenLabs breathes naturally between sentences
    const pacedText = cleanText
      .replace(/([.!?।])\s+/g, '$1 ... ')
      .replace(/\n+/g, ' ... ');

    try {
      const upstream = await fetch(
        `https://api.elevenlabs.io/v1/text-to-speech/${encodeURIComponent(safeVoiceId)}`,
        {
          method: 'POST',
          headers: {
            'xi-api-key': apiKey,
            'Content-Type': 'application/json',
            Accept: 'audio/mpeg',
          },
          body: JSON.stringify({
            text: pacedText,
            model_id: 'eleven_multilingual_v2',
            voice_settings: {
              stability: 0.42,
              similarity_boost: 0.82,
              style: 0.35,
              use_speaker_boost: true,
              speed: requestedSpeed,
            },
          }),
        }
      );

      if (!upstream.ok) {
        const errBody = await upstream.text().catch(() => '');
        return res.status(upstream.status >= 400 && upstream.status < 500 ? 400 : 502).json({
          error: errBody || `ElevenLabs TTS failed (${upstream.status}).`,
        });
      }

      const audioBuffer = Buffer.from(await upstream.arrayBuffer());
      res.setHeader('Content-Type', 'audio/mpeg');
      res.setHeader('Cache-Control', 'no-store');
      return res.send(audioBuffer);
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'ElevenLabs TTS request failed.';
      return res.status(502).json({ error: msg });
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

      const systemInstruction = `You are ${safeAssistantName} AI (v4.7), a warm, expressive, intelligent personal AI companion created by ${userName}.
User's name: ${userName}.
Your character name: ${safeAssistantName}.
Active Persona & Mood: ${moodName} (${moodEmoji}) -> ${moodBehavior}
Language Rule: ${langInstruction}
Keep responses concise (1-3 punchy, natural sentences) unless detailed explanation is requested.

User Memories (always remember these naturally):
${memoryBlock}

If the user asks to perform a device/app action, return the corresponding action string:
- "torch_on" / "torch_off"
- "bluetooth_on" / "bluetooth_off"
- "wifi_on" / "wifi_off"
- "brightness_full" / "brightness_low"
- "lock_phone"
- "touch_guard_on" / "touch_guard_off"
- "edge_lighting_on" / "edge_lighting_off"
- "open_camera" / "open_whiteboard"
- "whatsapp:<recipient>:<message>"
- "call:<contact_name>"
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
