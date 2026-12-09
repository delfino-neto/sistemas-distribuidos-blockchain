import { setLastServerId } from './state.js';

// Cliente HTTP centralizado com timeout e captura de X-Server-Id (RF07)
class HttpClient {
    async request(url, options = {}) {
        const controller = new AbortController();
        const timeoutId = setTimeout(() => controller.abort(), options.timeoutMs || 10000);

        const config = {
            headers: {
                'Accept': 'application/json',
                ...(options.body ? { 'Content-Type': 'application/json' } : {}),
                ...(options.headers || {})
            },
            cache: 'no-store',
            signal: controller.signal,
            ...options
        };

        try {
            const response = await fetch(url, config);
            const serverId = response.headers.get('X-Server-Id');
            if (serverId) {
                setLastServerId(serverId);
            }

            const contentType = response.headers.get('content-type') || '';
            const payload = contentType.includes('application/json')
                ? await response.json()
                : await response.text();

            if (!response.ok) {
                const message = typeof payload === 'object' && payload !== null
                    ? (payload.message || payload.error || `Erro HTTP ${response.status}`)
                    : (payload || `Erro HTTP ${response.status}`);
                const error = new Error(message);
                error.status = response.status;
                error.payload = payload;
                throw error;
            }

            return { data: payload, serverId };
        } catch (err) {
            if (err.name === 'AbortError') {
                throw new Error('Tempo limite excedido.');
            }
            throw err;
        } finally {
            clearTimeout(timeoutId);
        }
    }

    get(url) {
        return this.request(url, { method: 'GET' });
    }

    post(url, body) {
        return this.request(url, {
            method: 'POST',
            body: JSON.stringify(body)
        });
    }
}

export const http = new HttpClient();
