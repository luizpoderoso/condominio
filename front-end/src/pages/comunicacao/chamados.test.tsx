import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Chamado, ChamadoResumo, Pagina } from '@/services/comunicacao/tipos';
import { adiarProximaResposta, iniciarSessaoDeTeste, renderizarApp, simularApi } from '@/test/utils';

const resumo = (id: string, titulo: string, status: Chamado['status'] = 'ABERTO'): ChamadoResumo => ({
    id, titulo, unidadeId: 'unidade-101', nomeUnidade: '101', blocoUnidade: 'A', dataAbertura: '2026-11-10T15:00:00Z', status,
});

const detalhe = (status: Chamado['status'] = 'ABERTO'): Chamado => ({
    ...resumo('c1', 'Vazamento no corredor', status),
    descricao: 'Cano estourado no 2º andar.',
    historico: status === 'ABERTO' ? [] : [{ statusRegistrado: status, dataAlteracao: '2026-11-11T12:00:00Z' }],
});

const pagina = (content: ChamadoResumo[]): Pagina<ChamadoResumo> => ({
    content, totalElements: content.length, totalPages: 1, number: 0, size: 10,
});

let rotas: Parameters<typeof simularApi>[0];
let fetchMock: ReturnType<typeof simularApi>;

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

async function abrirDetalhe() {
    {
        const alvo = await screen.findByRole('button', { name: 'Ver detalhes' });
        await agir(() => fireEvent.click(alvo));
    }
    return screen.findByRole('dialog');
}

beforeEach(() => {
    rotas = {
        'GET /api/chamados': { status: 200, corpo: pagina([resumo('c1', 'Vazamento no corredor')]) },
        'GET /api/chamados/c1': { status: 200, corpo: detalhe() },
        'GET /api/chamados/c1/status-disponiveis': { status: 200, corpo: ['EM_ANDAMENTO', 'CANCELADO'] },
        'PATCH /api/chamados/c1/status': { status: 200, corpo: detalhe('EM_ANDAMENTO') },
        'GET /api/espacos/unidades-vinculadas': { status: 200, corpo: [{ id: 'unidade-101', nome: '101', bloco: 'A' }] },
        'POST /api/chamados': { status: 201, corpo: detalhe() },
    };
    fetchMock = simularApi(rotas);
});

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Chamados — morador', () => {
    it('lista os chamados e mostra o detalhe sem opções de alterar status', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/chamados');

        const lista = await screen.findByRole('list', { name: 'Lista de chamados' });
        expect(within(lista).getByText('Vazamento no corredor')).toBeTruthy();

        const dialogo = await abrirDetalhe();
        expect(await within(dialogo).findByText('Cano estourado no 2º andar.')).toBeTruthy();
        expect(within(dialogo).queryByLabelText('Novo status')).toBeNull();
        // O morador nem consulta os status disponíveis
        expect(fetchMock.mock.calls.some(([url]) => String(url).includes('status-disponiveis'))).toBe(false);
    });

    it('envia o filtro de título à API ao digitar', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/chamados');
        await screen.findByRole('list', { name: 'Lista de chamados' });

        await agir(() => fireEvent.change(screen.getByLabelText('Título'), { target: { value: 'vazamento' } }));

        expect(fetchMock.mock.calls.some(([url]) => String(url).includes('titulo=vazamento'))).toBe(true);
    });

    it('mostra a mensagem da API quando o chamado não é encontrado', async () => {
        rotas['GET /api/chamados/c1'] = { status: 404 };
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/chamados');

        const dialogo = await abrirDetalhe();
        expect((await within(dialogo).findByRole('alert')).textContent).toBe('Chamado não encontrado.');
    });
});

describe('Chamados — filtros', () => {
    const ultimosParametros = () =>
        new URL(String(fetchMock.mock.calls.filter(([url]) => String(url).startsWith('/api/chamados?')).at(-1)![0]), 'http://localhost').searchParams;

    beforeEach(() => iniciarSessaoDeTeste('PORTEIRO'));

    it('aplica as datas ao alterar e as remove ao esvaziar', async () => {
        renderizarApp('/chamados');
        await screen.findByRole('list', { name: 'Lista de chamados' });

        for (const [rotulo, parametro, valor] of [['De', 'de', '2026-11-01'], ['Até', 'ate', '2026-11-12']]) {
            await agir(() => fireEvent.change(screen.getByLabelText(rotulo), { target: { value: valor } }));
            expect(ultimosParametros().get(parametro)).toBe(valor);

            await agir(() => fireEvent.change(screen.getByLabelText(rotulo), { target: { value: '' } }));
            expect(ultimosParametros().has(parametro)).toBe(false);
        }
    });

    it('volta para a primeira página ao filtrar', async () => {
        rotas['GET /api/chamados'] = { status: 200, corpo: { ...pagina([resumo('c1', 'Vazamento')]), totalPages: 3 } };
        renderizarApp('/chamados');
        const proxima = await screen.findByRole('button', { name: /Próxima/ });
        await agir(() => fireEvent.click(proxima));
        expect(ultimosParametros().get('page')).toBe('1');

        await agir(() => fireEvent.change(screen.getByLabelText('Título'), { target: { value: 'vaz' } }));

        expect(ultimosParametros().get('page')).toBe('0');
    });

    it.each([200, 500])('ignora a resposta %i de uma busca antiga que chega depois da atual', async (status) => {
        renderizarApp('/chamados');
        await screen.findByText('Vazamento no corredor');

        let responderAntiga!: (resposta: Response) => void;
        fetchMock.mockImplementationOnce(() => new Promise<Response>((resolver) => { responderAntiga = resolver; }));
        await agir(() => fireEvent.change(screen.getByLabelText('Título'), { target: { value: 'vaz' } }));

        rotas['GET /api/chamados'] = { status: 200, corpo: pagina([resumo('c2', 'Resultado atual')]) };
        await agir(() => fireEvent.change(screen.getByLabelText('Título'), { target: { value: 'vazamento' } }));
        await screen.findByText('Resultado atual');

        await act(async () => {
            responderAntiga(new Response(JSON.stringify(pagina([resumo('c3', 'Resultado antigo')])), { status }));
            await new Promise((resolver) => setTimeout(resolver, 0));
        });

        expect(screen.getByText('Resultado atual')).toBeTruthy();
        expect(screen.queryByText('Resultado antigo')).toBeNull();
        expect(screen.queryByRole('alert')).toBeNull();
    });
});

describe('Chamados — equipe', () => {
    it('altera o status e mostra a confirmação', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/chamados');
        const dialogo = await abrirDetalhe();

        {
            const alvo = await within(dialogo).findByLabelText('Novo status');
            await agir(() => fireEvent.change(alvo, { target: { value: 'EM_ANDAMENTO' } }));
        }
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Alterar status' })));

        expect(await screen.findByText('Status do chamado alterado para Em andamento.')).toBeTruthy();
        const patch = fetchMock.mock.calls.find(([, init]) => init?.method === 'PATCH')!;
        expect(JSON.parse(String(patch[1]!.body))).toEqual({ novoStatus: 'EM_ANDAMENTO' });
    });

    it('mostra o erro da API quando a transição não é permitida', async () => {
        rotas['PATCH /api/chamados/c1/status'] = { status: 422, corpo: { detail: 'Transição de status inválida: ABERTO -> FINALIZADO' } };
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/chamados');
        const dialogo = await abrirDetalhe();

        {
            const alvo = await within(dialogo).findByLabelText('Novo status');
            await agir(() => fireEvent.change(alvo, { target: { value: 'CANCELADO' } }));
        }
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Alterar status' })));

        expect((await within(dialogo).findByRole('alert')).textContent).toBe('Transição de status inválida: ABERTO -> FINALIZADO');
    });

    it('avisa que o chamado em estado final não pode mais ser alterado', async () => {
        rotas['GET /api/chamados/c1'] = { status: 200, corpo: detalhe('FINALIZADO') };
        rotas['GET /api/chamados/c1/status-disponiveis'] = { status: 200, corpo: [] };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/chamados');
        const dialogo = await abrirDetalhe();

        expect(await within(dialogo).findByText(/estado final e não pode mais ser alterado/)).toBeTruthy();
        expect(within(dialogo).queryByRole('button', { name: 'Alterar status' })).toBeNull();
    });

    it('mantém o detalhe e permite tentar de novo quando só as opções de status falham', async () => {
        rotas['GET /api/chamados/c1/status-disponiveis'] = { status: 500, corpo: { detail: 'Serviço indisponível' } };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/chamados');
        const dialogo = await abrirDetalhe();

        // O erro é das opções: o chamado continua visível, com o histórico
        expect((await within(dialogo).findByRole('alert')).textContent).toMatch(/Não foi possível carregar as opções de status\. Serviço indisponível/);
        expect(within(dialogo).getByRole('list', { name: 'Histórico do chamado' })).toBeTruthy();
        expect(within(dialogo).queryByLabelText('Novo status')).toBeNull();

        rotas['GET /api/chamados/c1/status-disponiveis'] = { status: 200, corpo: ['EM_ANDAMENTO', 'CANCELADO'] };
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Tentar novamente' })));

        expect(await within(dialogo).findByLabelText('Novo status')).toBeTruthy();
        expect(within(dialogo).queryByRole('alert')).toBeNull();
    });
});

describe('Chamados — abertura pelo morador', () => {
    async function preencherEEnviar() {
        {
            const alvo = await screen.findByRole('button', { name: /Novo chamado/ });
            await agir(() => fireEvent.click(alvo));
        }
        {
            const alvo = await screen.findByLabelText('Título do chamado');
            await agir(() => fireEvent.change(alvo, { target: { value: '  Vazamento no corredor  ' } }));
        }
        await agir(() => fireEvent.change(screen.getByLabelText('Descrição do chamado'), { target: { value: 'Cano estourado no 2º andar.' } }));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Abrir chamado' })));
    }

    it('envia o chamado à API, fecha o diálogo e avisa que foi aberto', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/chamados');
        await preencherEEnviar();

        expect(await screen.findByText(/Chamado “Vazamento no corredor” aberto para 101 – Bloco A/)).toBeTruthy();
        const post = fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')!;
        expect(JSON.parse(String(post[1]!.body))).toEqual({
            unidadeId: 'unidade-101', titulo: 'Vazamento no corredor', descricao: 'Cano estourado no 2º andar.',
        });
    });

    it('pede a unidade quando o morador tem mais de uma', async () => {
        rotas['GET /api/espacos/unidades-vinculadas'] = {
            status: 200,
            corpo: [{ id: 'unidade-101', nome: '101', bloco: 'A' }, { id: 'unidade-204', nome: '204', bloco: 'B' }],
        };
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/chamados');
        {
            const alvo = await screen.findByRole('button', { name: /Novo chamado/ });
            await agir(() => fireEvent.click(alvo));
        }

        {
            const alvo = await screen.findByLabelText('Título do chamado');
            await agir(() => fireEvent.change(alvo, { target: { value: 'Lâmpada queimada' } }));
        }
        await agir(() => fireEvent.change(screen.getByLabelText('Descrição do chamado'), { target: { value: 'Garagem.' } }));
        expect((screen.getByRole('button', { name: 'Abrir chamado' }) as HTMLButtonElement).disabled).toBe(true);

        await agir(() => fireEvent.change(screen.getByLabelText('Unidade habitacional'), { target: { value: 'unidade-204' } }));
        expect((screen.getByRole('button', { name: 'Abrir chamado' }) as HTMLButtonElement).disabled).toBe(false);
    });

    it('mostra a mensagem da API quando o chamado é recusado', async () => {
        rotas['POST /api/chamados'] = { status: 400, corpo: { detail: 'O título é obrigatório' } };
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/chamados');
        await preencherEEnviar();

        expect((await screen.findByRole('alert')).textContent).toBe('O título é obrigatório');
    });

    it('avisa quando o morador não tem unidade vinculada', async () => {
        rotas['GET /api/espacos/unidades-vinculadas'] = { status: 200, corpo: [] };
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/chamados');
        {
            const alvo = await screen.findByRole('button', { name: /Novo chamado/ });
            await agir(() => fireEvent.click(alvo));
        }

        expect((await screen.findByRole('alert')).textContent).toMatch(/Sem unidade vinculada/);
    });

    it('não mostra o botão "Novo chamado" para a equipe', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/chamados');
        await screen.findByRole('list', { name: 'Lista de chamados' });

        expect(screen.queryByRole('button', { name: /Novo chamado/ })).toBeNull();
    });
});

describe('Chamados — respostas fora de ordem', () => {
    it('não mostra no detalhe de um chamado a resposta atrasada de outro', async () => {
        rotas['GET /api/chamados'] = { status: 200, corpo: pagina([resumo('c1', 'Vazamento no corredor'), resumo('c2', 'Lâmpada queimada')]) };
        rotas['GET /api/chamados/c2'] = { status: 200, corpo: { ...resumo('c2', 'Lâmpada queimada'), descricao: 'Hall do bloco A.', historico: [] } };
        rotas['GET /api/chamados/c2/status-disponiveis'] = { status: 200, corpo: ['EM_ANDAMENTO'] };
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/chamados');
        await screen.findByRole('list', { name: 'Lista de chamados' });
        const [verPrimeiro, verSegundo] = screen.getAllByRole('button', { name: 'Ver detalhes' });

        const responderPrimeiro = adiarProximaResposta(fetchMock);
        await agir(() => fireEvent.click(verPrimeiro));
        await agir(() => fireEvent.click(within(screen.getByRole('dialog')).getAllByRole('button', { name: 'Fechar' })[0]));
        await agir(() => fireEvent.click(verSegundo));
        const dialogo = screen.getByRole('dialog');
        await within(dialogo).findByText('Hall do bloco A.');

        await responderPrimeiro({ status: 200, corpo: detalhe() });

        expect(within(dialogo).getByText('Hall do bloco A.')).toBeTruthy();
        expect(within(dialogo).queryByText('Cano estourado no 2º andar.')).toBeNull();
    });
});
