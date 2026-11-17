/**
 * Configuração dos testes (Vitest). Em versões recentes do Node existe um `localStorage` global
 * que não funciona sem configuração e ofusca o do jsdom; aqui garantimos um em memória.
 */
if (typeof globalThis.localStorage?.setItem !== 'function') {
    const dados = new Map<string, string>();
    const armazenamento: Storage = {
        get length() {
            return dados.size;
        },
        clear: () => dados.clear(),
        getItem: (chave) => dados.get(chave) ?? null,
        key: (indice) => [...dados.keys()][indice] ?? null,
        removeItem: (chave) => void dados.delete(chave),
        setItem: (chave, valor) => void dados.set(chave, String(valor)),
    };
    Object.defineProperty(globalThis, 'localStorage', { value: armazenamento, configurable: true });
}
