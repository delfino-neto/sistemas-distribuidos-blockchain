import { propertyService } from '../services/property.service.js';
import { escapeHtml, formatDateTime, hideFeedback, showFeedback } from '../ui/dom.js';
import { Modal } from '../ui/modal.js';

// Controller da aba de Imóveis e modais (RF01-RF04)
export class PropertyController {
    constructor() {
        this.properties = [];

        this.openRegisterBtn = document.getElementById('btn-open-register');
        this.openTransferBtn = document.getElementById('btn-open-transfer');
        this.refreshBtn = document.getElementById('btn-refresh-imoveis');
        this.feedbackEl = document.getElementById('imoveis-feedback');
        this.sourceEl = document.getElementById('imoveis-source');
        this.tbody = document.getElementById('imoveis-tbody');

        this.registerModal = new Modal(document.getElementById('modal-register'));
        this.registerForm = document.getElementById('form-register');
        this.registerErrorEl = document.getElementById('modal-register-error');
        this.registerSubmitBtn = document.getElementById('btn-submit-register');

        this.transferModal = new Modal(document.getElementById('modal-transfer'));
        this.transferForm = document.getElementById('form-transfer');
        this.transferSelect = document.getElementById('transfer-imovel-select');
        this.transferPreview = document.getElementById('transfer-property-preview');
        this.transferOwnerInput = document.getElementById('transfer-novo-proprietario');
        this.transferErrorEl = document.getElementById('modal-transfer-error');
        this.transferSubmitBtn = document.getElementById('btn-submit-transfer');

        this.historyCard = document.getElementById('historico-card');
        this.historyMeta = document.getElementById('historico-meta');
        this.historyList = document.getElementById('historico-list');
        this.closeHistoryBtn = document.getElementById('btn-close-historico');
    }

    init() {
        this.openRegisterBtn.addEventListener('click', () => this.openRegisterModal());
        this.openTransferBtn.addEventListener('click', () => this.openTransferModal());
        this.refreshBtn.addEventListener('click', () => this.loadProperties());
        this.registerForm.addEventListener('submit', (e) => this.handleRegister(e));
        this.transferForm.addEventListener('submit', (e) => this.handleTransfer(e));
        this.transferSelect.addEventListener('change', () => this.updateTransferPreview());
        this.closeHistoryBtn.addEventListener('click', () => {
            this.historyCard.hidden = true;
        });

        this.tbody.addEventListener('click', (e) => {
            const btn = e.target.closest('button[data-action]');
            if (!btn) {
                return;
            }
            const { action, id } = btn.dataset;
            if (action === 'history') {
                this.loadHistory(id);
            } else if (action === 'select-transfer') {
                this.openTransferModal(id);
            }
        });
    }

    openRegisterModal() {
        this.registerForm.reset();
        hideFeedback(this.registerErrorEl);
        this.registerModal.open('#reg-imovel-id');
    }

    openTransferModal(preselectedId = '') {
        this.transferForm.reset();
        hideFeedback(this.transferErrorEl);
        this.populateTransferSelect(preselectedId);
        this.updateTransferPreview();

        if (this.properties.length === 0) {
            showFeedback(this.transferErrorEl, 'error', 'Nenhum imóvel cadastrado.');
            this.transferSubmitBtn.disabled = true;
        } else {
            this.transferSubmitBtn.disabled = false;
        }

        const focusTarget = preselectedId ? '#transfer-novo-proprietario' : '#transfer-imovel-select';
        this.transferModal.open(focusTarget);
    }

    async loadProperties() {
        this.setBusy(this.refreshBtn, true, 'Atualizando...', 'Atualizar');
        try {
            const { data } = await propertyService.list();
            this.properties = data.imoveis || [];
            this.sourceEl.textContent = `Nó: ${data.sourceNodeId}`;
            if (this.feedbackEl.classList.contains('alert-error')) {
                hideFeedback(this.feedbackEl);
            }
            this.renderTable(this.properties);
        } catch (err) {
            showFeedback(this.feedbackEl, 'error', err.message);
            this.tbody.innerHTML = '<tr><td colspan="6" class="empty">Erro ao carregar imóveis.</td></tr>';
        } finally {
            this.setBusy(this.refreshBtn, false, 'Atualizando...', 'Atualizar');
        }
    }

    async handleRegister(event) {
        event.preventDefault();
        hideFeedback(this.registerErrorEl);

        const payload = {
            imovelId: document.getElementById('reg-imovel-id').value.trim(),
            endereco: document.getElementById('reg-endereco').value.trim(),
            proprietario: document.getElementById('reg-proprietario').value.trim()
        };

        this.setBusy(this.registerSubmitBtn, true, 'Salvando...', 'Cadastrar');
        try {
            const { data } = await propertyService.register(payload);
            this.registerModal.close();
            showFeedback(this.feedbackEl, 'success', `Imóvel cadastrado (Bloco #${data.block.index}).`);
            await this.loadProperties();
        } catch (err) {
            showFeedback(this.registerErrorEl, 'error', err.message);
        } finally {
            this.setBusy(this.registerSubmitBtn, false, 'Salvando...', 'Cadastrar');
        }
    }

    async handleTransfer(event) {
        event.preventDefault();
        hideFeedback(this.transferErrorEl);

        const imovelId = this.transferSelect.value.trim();
        const novoProprietario = this.transferOwnerInput.value.trim();

        this.setBusy(this.transferSubmitBtn, true, 'Transferindo...', 'Transferir');
        try {
            const { data } = await propertyService.transfer(imovelId, novoProprietario);
            this.transferModal.close();
            showFeedback(this.feedbackEl, 'success', `Propriedade transferida (Bloco #${data.block.index}).`);
            await this.loadProperties();
            if (!this.historyCard.hidden) {
                await this.loadHistory(imovelId);
            }
        } catch (err) {
            showFeedback(this.transferErrorEl, 'error', err.message);
        } finally {
            this.setBusy(this.transferSubmitBtn, false, 'Transferindo...', 'Transferir');
        }
    }

    async loadHistory(imovelId) {
        hideFeedback(this.feedbackEl);
        try {
            const { data } = await propertyService.history(imovelId);
            this.historyMeta.innerHTML =
                `<strong>${escapeHtml(data.imovelId)}</strong> • ${escapeHtml(data.endereco)} • ` +
                `Atual: <strong>${escapeHtml(data.proprietarioAtual)}</strong> ` +
                `<span class="muted">(${escapeHtml(data.sourceNodeId)})</span>`;

            this.historyList.innerHTML = (data.historico || []).map((item) => `
                <li class="timeline-item">
                    <div class="timeline-head">
                        <span class="pill pill-info">${escapeHtml(item.operacao)}</span>
                        <strong>${escapeHtml(item.proprietario)}</strong>
                        <span class="muted">Bloco #${item.blockIndex} • ${escapeHtml(formatDateTime(item.timestamp))}</span>
                    </div>
                    <div class="hash-line">Hash: <code>${escapeHtml(item.blockHash)}</code></div>
                </li>
            `).join('');

            this.historyCard.hidden = false;
            this.historyCard.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
        } catch (err) {
            showFeedback(this.feedbackEl, 'error', err.message);
        }
    }

    populateTransferSelect(selectedId) {
        const options = ['<option value="">Selecione um imóvel...</option>'];
        for (const item of this.properties) {
            const selected = item.imovelId === selectedId ? ' selected' : '';
            options.push(
                `<option value="${escapeHtml(item.imovelId)}"${selected}>` +
                `${escapeHtml(item.imovelId)} — ${escapeHtml(item.proprietarioAtual)}` +
                `</option>`
            );
        }
        this.transferSelect.innerHTML = options.join('');
    }

    updateTransferPreview() {
        const selected = this.properties.find((p) => p.imovelId === this.transferSelect.value);
        if (!selected) {
            this.transferPreview.hidden = true;
            this.transferPreview.innerHTML = '';
            return;
        }
        this.transferPreview.innerHTML = `
            <div><strong>Endereço:</strong> ${escapeHtml(selected.endereco)}</div>
            <div><strong>Proprietário atual:</strong> ${escapeHtml(selected.proprietarioAtual)}</div>
        `;
        this.transferPreview.hidden = false;
    }

    setBusy(button, busy, busyText, defaultText) {
        button.disabled = busy;
        button.textContent = busy ? busyText : defaultText;
    }

    renderTable(properties) {
        if (properties.length === 0) {
            this.tbody.innerHTML = '<tr><td colspan="6" class="empty">Nenhum imóvel cadastrado.</td></tr>';
            return;
        }

        this.tbody.innerHTML = properties.map((item) => `
            <tr>
                <td><code>${escapeHtml(item.imovelId)}</code></td>
                <td>${escapeHtml(item.endereco)}</td>
                <td><strong>${escapeHtml(item.proprietarioAtual)}</strong></td>
                <td>${escapeHtml(formatDateTime(item.dataCadastro))}</td>
                <td>${item.totalTransferencias}</td>
                <td class="table-actions">
                    <button type="button" class="btn-secondary btn-sm"
                            data-action="select-transfer" data-id="${escapeHtml(item.imovelId)}">
                        Transferir
                    </button>
                    <button type="button" class="btn-secondary btn-sm"
                            data-action="history" data-id="${escapeHtml(item.imovelId)}">
                        Histórico
                    </button>
                </td>
            </tr>
        `).join('');
    }
}
