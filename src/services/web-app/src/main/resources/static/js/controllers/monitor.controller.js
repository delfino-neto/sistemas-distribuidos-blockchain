import { monitorService } from '../services/monitor.service.js';
import { escapeHtml, hideFeedback, showFeedback } from '../ui/dom.js';

// Controller da aba de monitoramento dos nós (RF07-RF08)
export class MonitorController {
    constructor() {
        this.loading = false;
        this.refreshBtn = document.getElementById('btn-refresh-nodes');
        this.pingBtn = document.getElementById('btn-test-lb');
        this.feedbackEl = document.getElementById('monitor-feedback');
        this.summaryEl = document.getElementById('cluster-summary');
        this.nodesGrid = document.getElementById('nodes-grid');
        this.lbLog = document.getElementById('lb-log');
        this.pingHistory = [];
    }

    init() {
        this.refreshBtn.addEventListener('click', () => this.loadStatus());
        this.pingBtn.addEventListener('click', () => this.testLoadBalancer());
    }

    async loadStatus() {
        if (this.loading) {
            return;
        }
        this.loading = true;
        hideFeedback(this.feedbackEl);
        this.setBusy(this.refreshBtn, true, 'Atualizando...', 'Atualizar');

        try {
            const { data } = await monitorService.getNodesStatus();
            this.renderSummary(data);
            this.renderNodes(data.nodes || []);
        } catch (err) {
            showFeedback(this.feedbackEl, 'error', err.message);
        } finally {
            this.loading = false;
            this.setBusy(this.refreshBtn, false, 'Atualizando...', 'Atualizar');
        }
    }

    async testLoadBalancer() {
        try {
            const { data } = await monitorService.getServerInfo();
            this.pingHistory.unshift(`[${new Date().toLocaleTimeString('pt-BR')}] ${data.serverId}`);
            if (this.pingHistory.length > 8) {
                this.pingHistory.pop();
            }
            this.lbLog.textContent = this.pingHistory.join('\n');
        } catch (err) {
            this.pingHistory.unshift(`[${new Date().toLocaleTimeString('pt-BR')}] Erro: ${err.message}`);
            this.lbLog.textContent = this.pingHistory.join('\n');
        }
    }

    renderSummary(data) {
        const readBadge = data.readAvailable
            ? '<span class="pill pill-ok">Permitida</span>'
            : '<span class="pill pill-danger">Bloqueada</span>';
        const writeBadge = data.writeAvailable
            ? '<span class="pill pill-ok">Permitida</span>'
            : '<span class="pill pill-danger">Bloqueada</span>';

        this.summaryEl.innerHTML = `
            <div><strong>Nós:</strong> ${data.onlineCount}/${data.totalCount}</div>
            <div><strong>Consultas:</strong> ${readBadge}</div>
            <div><strong>Escritas:</strong> ${writeBadge}</div>
        `;
    }

    renderNodes(nodes) {
        this.nodesGrid.innerHTML = nodes.map((node) => {
            const statusClass = node.online ? 'node-online' : 'node-offline';
            const badge = node.online
                ? '<span class="pill pill-ok">Disponível</span>'
                : '<span class="pill pill-danger">Indisponível</span>';
            const roleLabel = node.role === 'COORDINATOR' ? 'Coordenador' : 'Réplica';

            return `
                <article class="node-card ${statusClass}">
                    <div class="node-card-head">
                        <h3>${escapeHtml(node.nodeId)}</h3>
                        ${badge}
                    </div>
                    <p class="muted">${roleLabel}</p>
                    <p>Blocos: <strong>${node.online ? node.blockCount : '-'}</strong></p>
                </article>
            `;
        }).join('');
    }

    setBusy(button, busy, busyText, defaultText) {
        button.disabled = busy;
        button.textContent = busy ? busyText : defaultText;
    }
}
