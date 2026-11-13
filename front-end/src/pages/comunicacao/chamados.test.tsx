import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Chamado, ChamadoResumo, Pagina } from '@/services/comunicacao/tipos';
import { iniciarSessaoDeTeste, renderizarApp, simularApi } from '@/test/utils';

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

    it('envia o filtro de título à API ao clicar em Filtrar', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/chamados');
        await screen.findByRole('list', { name: 'Lista de chamados' });

        await agir(() => fireEvent.change(screen.getByLabelText('Título'), { target: { value: 'vazamento' } }));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Filtrar' })));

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
});
