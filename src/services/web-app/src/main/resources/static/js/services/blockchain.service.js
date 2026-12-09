import { http } from '../core/http.js';

// Serviço de API para visualização e integridade da blockchain (RF05-RF06)
export const blockchainService = {
    getBlocks(nodeId = '') {
        const query = nodeId ? `?nodeId=${encodeURIComponent(nodeId)}` : '';
        return http.get(`/api/blockchain${query}`);
    },

    validate() {
        return http.get('/api/blockchain/validar');
    }
};
