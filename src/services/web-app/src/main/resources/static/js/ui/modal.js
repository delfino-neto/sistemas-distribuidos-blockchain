// Controle reutilizável de modais (abrir, fechar por ESC ou clique fora)
export class Modal {
    constructor(element) {
        this.element = element;
        this.handleKeyDown = (e) => {
            if (e.key === 'Escape' && !this.element.hidden) {
                this.close();
            }
        };
        this.bindEvents();
    }

    bindEvents() {
        this.element.addEventListener('click', (e) => {
            if (e.target === this.element || e.target.closest('[data-modal-close]')) {
                this.close();
            }
        });
        document.addEventListener('keydown', this.handleKeyDown);
    }

    open(focusSelector = null) {
        this.element.hidden = false;
        document.body.classList.add('modal-open');
        if (focusSelector) {
            const target = this.element.querySelector(focusSelector);
            if (target) {
                target.focus();
            }
        }
    }

    close() {
        this.element.hidden = true;
        document.body.classList.remove('modal-open');
    }
}
