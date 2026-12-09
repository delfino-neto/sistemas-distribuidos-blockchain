import { http } from '../core/http.js';

// Serviço de API para imóveis (RF01-RF04)
export const propertyService = {
    list() {
        return http.get('/api/imoveis');
    },

    register(payload) {
        return http.post('/api/imoveis', payload);
    },

    transfer(imovelId, novoProprietario) {
        const encoded = encodeURIComponent(imovelId);
        return http.post(`/api/imoveis/${encoded}/transferir`, { novoProprietario });
    },

    history(imovelId) {
        const encoded = encodeURIComponent(imovelId);
        return http.get(`/api/imoveis/${encoded}/historico`);
    }
};
