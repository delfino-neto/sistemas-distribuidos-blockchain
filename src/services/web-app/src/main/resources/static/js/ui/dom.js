// Helpers de DOM, escape seguro e mensagens de feedback
export function escapeHtml(value) {
    return String(value ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

export function formatDateTime(isoString) {
    if (!isoString) {
        return '-';
    }
    const date = new Date(isoString);
    return Number.isNaN(date.getTime()) ? isoString : date.toLocaleString('pt-BR');
}

export function showFeedback(element, type, message) {
    element.className = `alert alert-${type}`;
    element.textContent = message;
    element.hidden = false;
}

export function hideFeedback(element) {
    element.hidden = true;
    element.textContent = '';
}
