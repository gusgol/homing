import { GoogleGenAI, Type } from '@google/genai';
import type { AiModel } from './ai.js';

/**
 * Gemini on Vertex AI, authenticated as the function's service account (no API key anywhere).
 * Schema-constrained JSON output, temperature 0, bounded output size.
 */
export function vertexModel(options: { project: string; location: string; model: string; onCall: () => void; onUsage: (input: number, output: number) => void }): AiModel {
  const ai = new GoogleGenAI({ vertexai: true, project: options.project, location: options.location,
    httpOptions: { timeout: 25_000, retryOptions: { attempts: 1 } },
  });
  return {
    async complete({ system, user, image }) {
      options.onCall();
      const response = await ai.models.generateContent({
        model: options.model,
        contents: image
          ? [
              {
                role: 'user',
                parts: [{ inlineData: { mimeType: image.mimeType, data: image.data.toString('base64') } }, { text: user }],
              },
            ]
          : user,
        config: {
          systemInstruction: system,
          temperature: 0,
          maxOutputTokens: 1024,
          responseMimeType: 'application/json',
          responseSchema: {
            type: Type.OBJECT,
            properties: {
              fields: {
                type: Type.ARRAY,
                items: {
                  type: Type.OBJECT,
                  properties: {
                    field: { type: Type.STRING },
                    value: { type: Type.STRING },
                    evidence: { type: Type.STRING },
                  },
                  required: ['field', 'value', 'evidence'],
                },
              },
            },
            required: ['fields'],
          },
        },
      });
      options.onUsage(response.usageMetadata?.promptTokenCount ?? 0, response.usageMetadata?.candidatesTokenCount ?? 0);
      try {
        return JSON.parse(response.text ?? '');
      } catch {
        return undefined;
      }
    },
  };
}
