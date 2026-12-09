import { blockchainService } from '../services/blockchain.service.js';
import { escapeHtml, formatDateTime, hideFeedback, showFeedback } from '../ui/dom.js';

// Controller da aba de Blockchain e integridade (RF05-RF06)
export class BlockchainController {
    constructor() {
        this.nodeSelect = document.getElementById('blockchain-node-select');
        this.refreshBtn = document.getElementById('btn-refresh-blockchain');
        this.validateBtn = document.getElementById('btn-validate-blockchain');
        this.feedbackEl = document.getElementById('blockchain-feedback');
        this.sourceEl = document.getElementById('blockchain-source');
        this.validationBox = document.getElementById('validation-result');
        this.blocksContainer = document.getElementById('blocks-container');
    }

    init() {
        this.refreshBtn.addEventListener('click', () => this.loadBlocks());
        this.nodeSelect.addEventListener('change', () => this.loadBlocks());
        this.validateBtn.addEventListener('click', () => this.validateCluster());
    }

    async loadBlocks() {
        hideFeedback(this.feedbackEl);
        this.setBusy(this.refreshBtn, true, 'Atualizando...', 'Atualizar');
        const nodeId = this.nodeSelect.value;

        try {
            const { data } = await blockchainService.getBlocks(nodeId);
            this.sourceEl.textContent = `${data.totalBlocks} bloco(s) • Nó: ${data.sourceNodeId}`;
            this.renderBlocks(data.blocks || []);
        } catch (err) {
            showFeedback(this.feedbackEl, 'error', err.message);
            this.blocksContainer.innerHTML = '<p class="empty">Falha ao carregar blocos.</p>';
        } finally {
            this.setBusy(this.refreshBtn, false, 'Atualizando...', 'Atualizar');
        }
    }

    async validateCluster() {
        hideFeedback(this.feedbackEl);
        this.setBusy(this.validateBtn, true, 'Verificando...', 'Verificar Integridade');
        try {
            const { data } = await blockchainService.validate();
            this.renderValidation(data);
        } catch (err) {
            showFeedback(this.feedbackEl, 'error', err.message);
        } finally {
            this.setBusy(this.validateBtn, false, 'Verificando...', 'Verificar Integridade');
        }
    }

    renderValidation(result) {
        const statusClass = result.overallValid ? 'alert-success' : 'alert-error';
        const headline = result.overallValid ? 'Cadeia válida.' : 'Cadeia inválida.';

        const rows = (result.nodes || []).map((node) => {
            const badge = !node.online
                ? '<span class="pill pill-muted">OFFLINE</span>'
                : node.valid
                    ? '<span class="pill pill-ok">VÁLIDA</span>'
                    : '<span class="pill pill-danger">INVÁLIDA</span>';

            const errorsHtml = (node.errors && node.errors.length > 0)
                ? `<ul class="error-list">${node.errors.map((e) => `<li>${escapeHtml(e)}</li>`).join('')}</ul>`
                : '<span class="muted">OK</span>';

            return `
                <div class="validation-node">
                    <div class="validation-node-head">
                        <strong>${escapeHtml(node.nodeId)}</strong>
                        ${badge}
                        ${node.online ? `<span class="muted">${node.totalBlocks} bloco(s)</span>` : ''}
                    </div>
                    ${errorsHtml}
                </div>
            `;
        }).join('');

        this.validationBox.innerHTML = `
            <div class="alert ${statusClass}">${escapeHtml(headline)}</div>
            <div class="validation-grid">${rows}</div>
        `;
        this.validationBox.hidden = false;
    }

    renderBlocks(blocks) {
        if (blocks.length === 0) {
            this.blocksContainer.innerHTML = '<p class="empty">Nenhum bloco encontrado.</p>';
            return;
        }

        const ordered = [...blocks].reverse();
        this.blocksContainer.innerHTML = ordered.map((block) => {
            const d = block.data || {};
            return `
                <article class="block-card">
                    <div class="block-header">
                        <div>
                            <strong>Bloco #${block.index}</strong>
                            <span class="pill pill-info">${escapeHtml(d.operacao)}</span>
                        </div>
                        <span class="muted">${escapeHtml(formatDateTime(block.timestamp))}</span>
                    </div>
                    <div class="block-data">
                        <span><strong>Imóvel:</strong> <code>${escapeHtml(d.imovelId)}</code></span>
                        <span><strong>Endereço:</strong> ${escapeHtml(d.endereco)}</span>
                        <span><strong>Proprietário:</strong> ${escapeHtml(d.proprietario)}</span>
                    </div>
                    <div class="block-hashes">
                        <div class="hash-line"><strong>Anterior:</strong> <code>${escapeHtml(block.previousHash)}</code></div>
                        <div class="hash-line"><strong>Hash:</strong> <code>${escapeHtml(block.hash)}</code></div>
                    </div>
                </article>
            `;
        }).join('');
    }

    setBusy(button, busy, busyText, defaultText) {
        button.disabled = busy;
        button.textContent = busy ? busyText : defaultText;
    }
}
