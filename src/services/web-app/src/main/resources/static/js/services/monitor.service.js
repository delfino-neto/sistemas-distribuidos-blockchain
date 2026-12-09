import { http } from '../core/http.js';

// Serviço de API para monitoramento dos nós e identificação do servidor (RF07-RF08)
export const monitorService = {
    getNodesStatus() {
        return http.get('/api/nodes/status');
    },

    getServerInfo() {
        return http.get('/api/server-info');
    }
};
