// Estado global simples da UI (último servidor web que respondeu)
const listeners = new Set();

const state = {
    lastServerId: null
};

export function setLastServerId(serverId) {
    if (!serverId) {
        return;
    }
    state.lastServerId = serverId;
    for (const listener of listeners) {
        listener({ ...state });
    }
}

export function subscribeState(listener) {
    listeners.add(listener);
    return () => listeners.delete(listener);
}
