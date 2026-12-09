import { subscribeState } from './core/state.js';
import { PropertyController } from './controllers/property.controller.js';
import { BlockchainController } from './controllers/blockchain.controller.js';
import { MonitorController } from './controllers/monitor.controller.js';

const serverBanner = document.getElementById('server-banner');
const tabButtons = document.querySelectorAll('.tab-btn');
const tabPanels = document.querySelectorAll('.tab-panel');

const propertyController = new PropertyController();
const blockchainController = new BlockchainController();
const monitorController = new MonitorController();

// Atualiza banner do servidor web em toda resposta HTTP (RF07)
subscribeState(({ lastServerId }) => {
    if (lastServerId) {
        serverBanner.textContent = `Requisição atendida pelo servidor ${lastServerId}`;
    }
});

function activateTab(tabName) {
    tabButtons.forEach((btn) => {
        const active = btn.dataset.tab === tabName;
        btn.classList.toggle('active', active);
        btn.setAttribute('aria-selected', String(active));
    });

    tabPanels.forEach((panel) => {
        panel.hidden = panel.id !== `tab-${tabName}`;
    });

    if (tabName === 'imoveis') {
        propertyController.loadProperties();
    } else if (tabName === 'blockchain') {
        blockchainController.loadBlocks();
    } else if (tabName === 'monitoramento') {
        monitorController.loadStatus();
    }
}

tabButtons.forEach((btn) => {
    btn.addEventListener('click', () => activateTab(btn.dataset.tab));
});

propertyController.init();
blockchainController.init();
monitorController.init();

activateTab('imoveis');
