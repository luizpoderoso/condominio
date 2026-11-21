import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { UnidadeHabitacionalDetalhe } from '@/services/espacos/tipos';
import { iniciarSessaoDeTeste, paginaDeTeste, renderizarApp, simularApi } from '@/test/utils';

const unidade = (
    id: string, nome: string, bloco: string, alteracoes: Partial<UnidadeHabitacionalDetalhe> = {},
): UnidadeHabitacionalDetalhe => ({
    id, nome, bloco, statusAtividade: 'ATIVO', statusInadimplencia: 'ADIMPLENTE', ...alteracoes,
});

const a101 = unidade('u1', '101', 'A');
const a102 = unidade('u2', '102', 'A', { statusAtividade: 'INATIVO', statusInadimplencia: 'INADIMPLENTE' });

let rotas: Parameters<typeof simularApi>[0];
let fetchMock: ReturnType<typeof simularApi>;

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

const lista = () => screen.findByRole('list', { name: 'Lista de unidades habitacionais' });

beforeEach(() => {
    rotas = {
        'GET /api/espacos/unidades': { status: 200, corpo: paginaDeTeste([a101, a102]) },
        'POST /api/espacos/unidades': { status: 201, corpo: unidade('u3', '201', 'B') },
        'POST /api/espacos/unidades/u1/inativacao': { status: 200, corpo: { ...a101, statusAtividade: 'INATIVO' } },
        'POST /api/espacos/unidades/u2/ativacao': { status: 200, corpo: { ...a102, statusAtividade: 'ATIVO' } },
    };
    fetchMock = simularApi(rotas);
});

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Visualizar Unidades Habitacionais', () => {
    it('porteiro consulta a listagem, sem ações de gestão', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/unidades');

        const itens = within(await lista()).getAllByRole('listitem');
        expect(itens).toHaveLength(2);
        expect(within(itens[0]).getByText('Unidade 101')).toBeTruthy();
        expect(within(itens[1]).getByText('Inativa')).toBeTruthy();
        expect(within(itens[1]).getByText('Inadimplente')).toBeTruthy();
        expect(screen.queryByRole('button', { name: /Nova unidade/ })).toBeNull();
        expect(screen.queryByRole('button', { name: /Inativar|Reativar/ })).toBeNull();
    });

    it('envia os filtros de busca e status na consulta', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/unidades');
        await lista();

        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'INATIVO' } }));
        await agir(() => fireEvent.change(screen.getByLabelText('Unidade ou bloco'), { target: { value: ' A ' } }));

        const ultimaUrl = String(fetchMock.mock.calls.at(-1)![0]);
        expect(ultimaUrl).toContain('status=INATIVO');
        expect(ultimaUrl).toContain('busca=A');
    });

    it('navega entre as páginas e volta para a primeira ao mudar o filtro', async () => {
        rotas['GET /api/espacos/unidades'] = { status: 200, corpo: paginaDeTeste([a101, a102], { totalPages: 2 }) };
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/unidades');
        await lista();
        expect(screen.getByText('Página 1 de 2')).toBeTruthy();

        rotas['GET /api/espacos/unidades'] = { status: 200, corpo: paginaDeTeste([unidade('u3', '201', 'B')], { totalPages: 2, number: 1 }) };
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Próxima' })));

        expect(String(fetchMock.mock.calls.at(-1)![0])).toContain('page=1');
        expect(await screen.findByText('Unidade 201')).toBeTruthy();
        expect(screen.getByText('Página 2 de 2')).toBeTruthy();

        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'ATIVO' } }));
        const ultimaUrl = String(fetchMock.mock.calls.at(-1)![0]);
        expect(ultimaUrl).toContain('status=ATIVO');
        expect(ultimaUrl).not.toContain('page=1');
    });

    it('informa quando nenhuma unidade é encontrada', async () => {
        rotas['GET /api/espacos/unidades'] = { status: 200, corpo: paginaDeTeste([]) };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/unidades');

        expect(await screen.findByText('Nenhuma unidade habitacional encontrada.')).toBeTruthy();
    });

    it('bloqueia o morador', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/unidades');

        expect(await screen.findByText('Acesso não permitido')).toBeTruthy();
        expect(fetchMock).not.toHaveBeenCalled();
    });
});

describe('Manter Unidades Habitacionais', () => {
    async function abrirCadastro() {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/unidades');
        await lista();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Nova unidade/ })));
        return screen.findByRole('dialog');
    }

    it('cadastra uma unidade e recarrega a lista', async () => {
        const dialogo = await abrirCadastro();
        const cadastrar = within(dialogo).getByRole('button', { name: 'Cadastrar' }) as HTMLButtonElement;
        expect(cadastrar.disabled).toBe(true);

        fireEvent.change(within(dialogo).getByLabelText('Nome da unidade'), { target: { value: ' 201 ' } });
        fireEvent.change(within(dialogo).getByLabelText('Bloco'), { target: { value: 'B' } });
        await agir(() => fireEvent.click(cadastrar));

        const envio = fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')!;
        expect(JSON.parse(String(envio[1]!.body))).toEqual({ nome: '201', bloco: 'B' });
        expect(await screen.findByText('Unidade 201 do bloco B cadastrada.')).toBeTruthy();
        expect(screen.queryByRole('dialog')).toBeNull();
    });

    it('limita nome e bloco aos tamanhos do dicionário de dados', async () => {
        const dialogo = await abrirCadastro();
        expect(within(dialogo).getByLabelText('Nome da unidade').getAttribute('maxLength')).toBe('10');
        expect(within(dialogo).getByLabelText('Bloco').getAttribute('maxLength')).toBe('20');
    });

    it('mostra no diálogo o conflito de unidade duplicada', async () => {
        rotas['POST /api/espacos/unidades'] = { status: 409, corpo: { detail: 'Já existe uma unidade habitacional com este nome neste bloco' } };
        const dialogo = await abrirCadastro();

        fireEvent.change(within(dialogo).getByLabelText('Nome da unidade'), { target: { value: '101' } });
        fireEvent.change(within(dialogo).getByLabelText('Bloco'), { target: { value: 'A' } });
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Cadastrar' })));

        expect((await within(dialogo).findByRole('alert')).textContent).toMatch(/Já existe uma unidade/);
    });

    it('inativa uma unidade ativa após confirmação', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/unidades');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Inativar unidade 101 do bloco A' })));
        const dialogo = await screen.findByRole('dialog');
        expect(within(dialogo).getByText(/não poderá solicitar novas reservas/)).toBeTruthy();
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Confirmar inativação/ })));

        expect(fetchMock.mock.calls.some(([url]) => String(url).endsWith('/espacos/unidades/u1/inativacao'))).toBe(true);
        expect(await screen.findByText(/Unidade 101 do bloco A inativada/)).toBeTruthy();
    });

    it('reativa uma unidade inativa', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/unidades');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Reativar unidade 102 do bloco A' })));
        await agir(() => fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: /Confirmar reativação/ })));

        expect(await screen.findByText('Unidade 102 do bloco A reativada.')).toBeTruthy();
    });

    it('mostra no diálogo o erro ao alterar o status', async () => {
        rotas['POST /api/espacos/unidades/u1/inativacao'] = { status: 409, corpo: { detail: 'A unidade habitacional já está inativa' } };
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/unidades');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Inativar unidade 101 do bloco A' })));
        const dialogo = await screen.findByRole('dialog');
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Confirmar inativação/ })));

        expect((await within(dialogo).findByRole('alert')).textContent).toMatch(/já está inativa/);
    });
});
