import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { vi } from 'vitest';
import { Rotas } from '@/App';
import { AuthProvider } from '@/auth/AuthProvider';
import { salvarSessao } from '@/auth/sessaoArmazenada';
import type { Perfil, Sessao } from '@/services/identidade/tipos';

/** JWT de mentira (sem assinatura válida) cujo `exp` fica a `ms` de agora; negativo = já expirado. */
export function tokenQueExpiraEm(ms: number, claims: Record<string, unknown> = {}): string {
    const exp = Math.floor((Date.now() + ms) / 1000);
    const payload = btoa(JSON.stringify({ sub: 'usuario-1', ...claims, exp })).replace(/=+$/, '');
    return `header.${payload}.assinatura`;
}

/**
 * Grava no navegador uma sessão como se o usuário já tivesse feito login.
 * O token padrão não é um JWT, então nunca é tratado como expirado no front.
 */
export function iniciarSessaoDeTeste(perfilAtivo: Perfil = 'MORADOR', token = 'token-de-teste'): Sessao {
    const sessao: Sessao = {
        token,
        refreshToken: 'refresh-token-de-teste',
        papel: perfilAtivo,
        usuario: { id: 'usuario-1', nomeCompleto: 'Maria Souza', email: 'maria@condominio.com' },
        perfilAtivo,
    };
    salvarSessao(sessao);
    return sessao;
}

/** Renderiza a aplicação inteira (rotas, proteção e layout) a partir de um caminho. */
export function renderizarApp(caminho = '/') {
    return render(
        <AuthProvider>
            <MemoryRouter initialEntries={[caminho]} future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
                <Rotas />
            </MemoryRouter>
        </AuthProvider>,
    );
}

type Resposta = { status: number; corpo?: unknown };

/** Corpo de uma resposta paginada (`Page<T>` do Spring Data) com uma única página. */
export function paginaDeTeste<T>(content: T[], alteracoes: Partial<{ totalPages: number; number: number; size: number }> = {}) {
    return { content, totalElements: content.length, totalPages: 1, number: 0, size: 10, ...alteracoes };
}

/**
 * Simula a API: cada chave é "MÉTODO /api/caminho" (sem os parâmetros da URL).
 * Rotas não simuladas fazem o teste falhar.
 */
export function simularApi(rotas: Record<string, Resposta>) {
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
        const chave = `${init?.method ?? 'GET'} ${url.split('?')[0]}`;
        const resposta = rotas[chave];
        if (!resposta) throw new Error(`Rota não simulada: ${chave}`);
        const corpo = resposta.corpo === undefined ? null : JSON.stringify(resposta.corpo);
        return new Response(corpo, { status: resposta.status });
    });
    vi.stubGlobal('fetch', fetchMock);
    return fetchMock;
}

/** Segura a próxima requisição; a função devolvida a responde, para simular respostas fora de ordem. */
export function adiarProximaResposta(fetchMock: ReturnType<typeof simularApi>) {
    let resolver!: (resposta: Response) => void;
    fetchMock.mockImplementationOnce(() => new Promise<Response>((resolve) => { resolver = resolve; }));
    return ({ status, corpo }: Resposta) => act(async () => {
        resolver(new Response(JSON.stringify(corpo ?? null), { status }));
        await new Promise((resolve) => setTimeout(resolve, 0)); // deixa o corpo ser lido e a tela reagir
    });
}

/** Abre o calendário de um CampoMes (`campoDoMes` é o botão que o rótulo da tela aponta). */
export function abrirCalendarioDeMes(campoDoMes: HTMLElement): HTMLElement {
    fireEvent.click(campoDoMes);
    return screen.getByRole('dialog', { name: 'Escolher mês' });
}

/** Escolhe `AAAA-MM` num CampoMes: abre o calendário, navega até o ano e clica no mês. */
export function escolherMes(campoDoMes: HTMLElement, mes: string): void {
    const [ano, numero] = mes.split('-').map(Number);
    const calendario = abrirCalendarioDeMes(campoDoMes);
    const anoVisivel = () => Number(within(calendario).getByText(/^\d{4}$/).textContent);

    while (anoVisivel() < ano) fireEvent.click(within(calendario).getByRole('button', { name: 'Próximo ano' }));
    while (anoVisivel() > ano) fireEvent.click(within(calendario).getByRole('button', { name: 'Ano anterior' }));

    const meses = within(calendario).getAllByRole('button').filter((botao) => botao.hasAttribute('aria-pressed'));
    fireEvent.click(meses[numero - 1]);
}

/** Limpa um CampoMes pelo botão "Limpar" do calendário. */
export function limparMes(campoDoMes: HTMLElement): void {
    fireEvent.click(within(abrirCalendarioDeMes(campoDoMes)).getByRole('button', { name: 'Limpar' }));
}
