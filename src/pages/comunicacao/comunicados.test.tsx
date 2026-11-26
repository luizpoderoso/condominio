import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Comunicado, Pagina } from '@/services/comunicacao/tipos';
import { adiarProximaResposta, iniciarSessaoDeTeste, renderizarApp, simularApi } from '@/test/utils';

const comunicado = (id: string, titulo: string, status: Comunicado['status'] = 'ATIVO'): Comunicado => ({
    id, titulo, conteudo: `Conteúdo do aviso ${titulo}`, dataPublicacao: '2026-03-22T15:00:00Z', status, nomeEmissor: 'Ricardo Martins',
});

const pagina = (content: Comunicado[]): Pagina<Comunicado> => ({
    content, totalElements: content.length, totalPages: 1, number: 0, size: 10,
});

let rotas: Parameters<typeof simularApi>[0];
let fetchMock: ReturnType<typeof simularApi>;

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

beforeEach(() => {
    rotas = {
        'GET /api/comunicados': { status: 200, corpo: pagina([comunicado('c1', 'Manutenção dos elevadores'), comunicado('c2', 'Novo horário da academia', 'INATIVO')]) },
        'POST /api/comunicados': { status: 201, corpo: comunicado('c3', 'Assembleia') },
        'POST /api/comunicados/c1/inativacao': { status: 200, corpo: comunicado('c1', 'Manutenção dos elevadores', 'INATIVO') },
    };
    fetchMock = simularApi(rotas);
});

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Comunicados — leitura', () => {
    it('morador vê o mural, sem ações de gestão nem filtro de status', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/comunicados');

        expect(await screen.findByRole('button', { name: /Comunicado mais recente: Manutenção dos elevadores/ })).toBeTruthy();
        expect(within(screen.getByRole('list', { name: 'Lista de comunicados' })).getAllByRole('listitem')).toHaveLength(1);
        expect(screen.queryByRole('button', { name: /Novo comunicado/ })).toBeNull();
        expect(screen.queryByRole('tab')).toBeNull();
        expect(screen.queryByLabelText('Status')).toBeNull();
        expect(String(fetchMock.mock.calls[0][0])).not.toContain('status=');
    });

    it('abre o comunicado completo ao clicar no destaque', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/comunicados');

        {
            const alvo = await screen.findByRole('button', { name: /Comunicado mais recente/ });
            await agir(() => fireEvent.click(alvo));
        }

        const dialogo = await screen.findByRole('dialog');
        expect(within(dialogo).getByText('Conteúdo do aviso Manutenção dos elevadores')).toBeTruthy();
    });

    it('síndico consulta os ativos por padrão e pode trocar para os inativos', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/comunicados');
        await screen.findByRole('button', { name: /Comunicado mais recente/ });
        expect(String(fetchMock.mock.calls[0][0])).toContain('status=ATIVO');

        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'INATIVO' } }));

        expect(fetchMock.mock.calls.some(([url]) => String(url).includes('status=INATIVO'))).toBe(true);
    });

    it('mostra o erro da API quando a listagem falha', async () => {
        rotas['GET /api/comunicados'] = { status: 400 };
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/comunicados');

        expect((await screen.findByRole('alert')).textContent).toMatch(/Período inválido/);
    });
});

describe('Comunicados — publicação', () => {
    async function preencherEPublicar() {
        {
            const alvo = await screen.findByRole('button', { name: /Novo comunicado/ });
            await agir(() => fireEvent.click(alvo));
        }
        await agir(() => fireEvent.change(screen.getByLabelText('Título'), { target: { value: '  Assembleia  ' } }));
        await agir(() => fireEvent.change(screen.getByLabelText('Conteúdo'), { target: { value: 'Sábado, às 19h.' } }));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Publicar' })));
    }

    it('envia o comunicado à API e avisa que foi publicado', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/comunicados');
        await preencherEPublicar();

        expect(await screen.findByText('Comunicado publicado.')).toBeTruthy();
        const post = fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')!;
        expect(JSON.parse(String(post[1]!.body))).toEqual({ titulo: 'Assembleia', conteudo: 'Sábado, às 19h.' });
    });

    it('só habilita Publicar com título e conteúdo preenchidos', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/comunicados');
        {
            const alvo = await screen.findByRole('button', { name: /Novo comunicado/ });
            await agir(() => fireEvent.click(alvo));
        }

        expect((screen.getByRole('button', { name: 'Publicar' }) as HTMLButtonElement).disabled).toBe(true);
    });

    it('mostra o erro da API dentro do diálogo', async () => {
        rotas['POST /api/comunicados'] = { status: 400, corpo: { detail: 'O título deve ter no máximo 100 caracteres' } };
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/comunicados');
        await preencherEPublicar();

        expect((await screen.findByRole('alert')).textContent).toBe('O título deve ter no máximo 100 caracteres');
    });
});

describe('Comunicados — inativação', () => {
    async function abrirConfirmacao() {
        {
            const alvo = await screen.findByRole('tab', { name: 'Gerenciar' });
            await agir(() => fireEvent.click(alvo));
        }
        const lista = await screen.findByRole('list', { name: 'Lista de comunicados' });
        await agir(() => fireEvent.click(within(lista).getByRole('button', { name: /Inativar/ })));
    }

    it('inativa o comunicado depois da confirmação', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/comunicados');
        await abrirConfirmacao();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar inativação/ })));

        expect(await screen.findByText(/Comunicado inativado/)).toBeTruthy();
        expect(fetchMock.mock.calls.some(([url, init]) => String(url) === '/api/comunicados/c1/inativacao' && init?.method === 'POST')).toBe(true);
    });

    it('mostra o aviso da API quando o comunicado já estava inativo', async () => {
        rotas['POST /api/comunicados/c1/inativacao'] = { status: 409 };
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/comunicados');
        await abrirConfirmacao();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar inativação/ })));

        expect((await screen.findByRole('alert')).textContent).toBe('Este comunicado já está inativo.');
    });
});

describe('Comunicados — respostas fora de ordem', () => {
    it.each([200, 500])('ignora a resposta %i de um filtro antigo', async (status) => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/comunicados');
        await screen.findByRole('button', { name: /Comunicado mais recente/ });

        const responderAntiga = adiarProximaResposta(fetchMock);
        await agir(() => fireEvent.change(screen.getByLabelText('De'), { target: { value: '2026-03-01' } }));
        rotas['GET /api/comunicados'] = { status: 200, corpo: pagina([comunicado('c8', 'Aviso atual')]) };
        await agir(() => fireEvent.change(screen.getByLabelText('De'), { target: { value: '2026-03-10' } }));
        await screen.findByRole('button', { name: /Aviso atual/ });

        await responderAntiga({ status, corpo: pagina([comunicado('c9', 'Aviso antigo')]) });

        expect(screen.getByRole('button', { name: /Aviso atual/ })).toBeTruthy();
        expect(screen.queryByRole('alert')).toBeNull();
    });
});
