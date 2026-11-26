/** Dados mínimos de uma unidade habitacional para exibir e buscar. */
export interface UnidadeIdentificada {
    id: string;
    nome: string;
    bloco: string;
}

/** "101 – Bloco A" */
export function rotuloUnidade(unidade: { nome: string; bloco: string }): string {
    return `${unidade.nome} – Bloco ${unidade.bloco}`;
}

/** Palavras que o porteiro costuma digitar, mas que não fazem parte do nome nem do bloco. */
const PALAVRAS_IGNORADAS = new Set(['bloco', 'bl', 'apto', 'apartamento', 'unidade', 'casa']);

/** Minúsculas e sem acentos. */
function normalizar(texto: string): string {
    return texto.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
}

/**
 * Separa a busca em termos: "Bloco A - 101" → ["a", "101"].
 * Número e letra colados também são separados: "101a" → ["101", "a"].
 */
function termosDaBusca(busca: string): string[] {
    return normalizar(busca)
        .replace(/(\d)([a-z])/g, '$1 $2')
        .replace(/([a-z])(\d)/g, '$1 $2')
        .split(/[\s\-–/,.;:#ºª°]+/)
        .filter((termo) => termo && !PALAVRAS_IGNORADAS.has(termo));
}

/** Quanto menor, melhor: 0 = igual, 1 = começa com o termo, 2 = só contém, null = não aparece. */
function pontuar(termo: string, nome: string, bloco: string): number | null {
    if (nome === termo || bloco === termo) return 0;
    if (nome.startsWith(termo) || bloco.startsWith(termo)) return 1;
    if (nome.includes(termo) || bloco.includes(termo)) return 2;
    return null;
}

const comparador = new Intl.Collator('pt-BR', { numeric: true, sensitivity: 'base' });

/**
 * Unidades que batem com a busca, das mais parecidas para as menos parecidas.
 * Cada termo digitado precisa aparecer no nome ou no bloco: "a 101", "101 a" e "bloco A 101" encontram a 101 do bloco A.
 * Busca vazia devolve todas, ordenadas por bloco e nome.
 */
export function filtrarUnidades<T extends UnidadeIdentificada>(unidades: T[], busca: string): T[] {
    const termos = termosDaBusca(busca);
    const encontradas: { unidade: T; pontos: number }[] = [];

    for (const unidade of unidades) {
        const nome = normalizar(unidade.nome);
        const bloco = normalizar(unidade.bloco);
        let pontos = 0;
        let bate = true;
        for (const termo of termos) {
            const pontosDoTermo = pontuar(termo, nome, bloco);
            if (pontosDoTermo === null) {
                bate = false;
                break;
            }
            pontos += pontosDoTermo;
        }
        if (bate) encontradas.push({ unidade, pontos });
    }

    return encontradas
        .sort((a, b) =>
            a.pontos - b.pontos
            || comparador.compare(a.unidade.bloco, b.unidade.bloco)
            || comparador.compare(a.unidade.nome, b.unidade.nome))
        .map(({ unidade }) => unidade);
}
