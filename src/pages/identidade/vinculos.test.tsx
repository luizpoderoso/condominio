import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { UnidadeHabitacionalDetalhe } from '@/services/espacos/tipos';
import type { Usuario, VinculoHabitacional } from '@/services/identidade/tipos';
import { adiarProximaResposta, iniciarSessaoDeTeste, paginaDeTeste, renderizarApp, simularApi } from '@/test/utils';

const morador = (id: string, nomeCompleto: string, vinculos: VinculoHabitacional[] | null = null): Usuario => ({
    id, nomeCompleto, status: 'ATIVO', email: `${id}@condominio.com`, cpf: '12345678901',
    dataNascimento: '1990-05-20', papeis: null, vinculos,
});

const unidade = (id: string, nome: string, alteracoes: Partial<UnidadeHabitacionalDetalhe> = {}): UnidadeHabitacionalDetalhe => ({
    id, nome, bloco: 'A', statusAtividade: 'ATIVO', statusInadimplencia: 'ADIMPLENTE', ...alteracoes,
});

const vinculo = (id: string, idUnidade: string): VinculoHabitacional => ({ id, idUsuario: 'u2', idUnidade });

const joao = morador('u2', 'João Lima');
const ana = morador('u3', 'Ana Reis');

let rotas: Parameters<typeof simularApi>[0];
let fetchMock: ReturnType<typeof simularApi>;

const agir = (interacao: () => void) => act(async () => interacao());

/** Digita na busca de unidade do diálogo e devolve o texto das sugestões. */
async function buscarUnidade(dialogo: HTMLElement, busca: string) {
    await agir(() => fireEvent.change(within(dialogo).getByLabelText('Adicionar unidade'), { target: { value: busca } }));
    return within(dialogo).queryAllByRole('option').map((opcao) => opcao.textContent);
}

/** Digita na busca de unidade do diálogo e escolhe a sugestão. */
async function escolherUnidade(dialogo: HTMLElement, busca: string, rotulo: string) {
    await buscarUnidade(dialogo, busca);
    await agir(() => fireEvent.click(within(dialogo).getByRole('option', { name: new RegExp(rotulo) })));
}

async function abrirVinculosDoJoao() {
    const lista = await screen.findByRole('list', { name: 'Lista de moradores' });
    await agir(() => fireEvent.click(within(lista).getByRole('button', { name: 'Gerenciar vínculos de João Lima' })));
    return screen.getByRole('dialog');
}

beforeEach(() => {
    rotas = {
        'GET /api/usuarios': { status: 200, corpo: paginaDeTeste([joao, ana]) },
        'GET /api/usuarios/u2': { status: 200, corpo: morador('u2', 'João Lima', [vinculo('v1', 'un101')]) },
        'GET /api/espacos/unidades/opcoes': {
            status: 200,
            corpo: [
                unidade('un101', '101'),
                unidade('un102', '102', { statusInadimplencia: 'INADIMPLENTE' }),
                unidade('un103', '103', { statusAtividade: 'INATIVO' }),
                unidade('un201', '201', { bloco: 'B' }),
            ],
        },
        'POST /api/vinculos': { status: 200 },
        'DELETE /api/vinculos/v1': { status: 200 },
    };
    fetchMock = simularApi(rotas);
});

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Gerenciar vínculos habitacionais', () => {
    it('lista só os moradores ativos e envia a busca por nome', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/vinculos');

        const itens = within(await screen.findByRole('list', { name: 'Lista de moradores' })).getAllByRole('listitem');
        expect(itens).toHaveLength(2);

        const primeira = String(fetchMock.mock.calls.find(([url]) => String(url).startsWith('/api/usuarios'))![0]);
        expect(primeira).toContain('papel=MORADOR');
        expect(primeira).toContain('status=ATIVO');

        await agir(() => fireEvent.change(screen.getByLabelText('Nome'), { target: { value: ' Jo ' } }));
        const ultima = String(fetchMock.mock.calls.filter(([url]) => String(url).startsWith('/api/usuarios')).at(-1)![0]);
        expect(ultima).toContain('busca=Jo');
        expect(ultima).toContain('papel=MORADOR');
    });

    it('morador não acessa a tela', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/vinculos');
        expect(await screen.findByText('Acesso não permitido')).toBeTruthy();
    });

    it('exibe os vínculos atuais e oferece só as unidades ativas ainda não vinculadas', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/vinculos');
        const dialogo = await abrirVinculosDoJoao();

        const vinculos = await within(dialogo).findByRole('list', { name: 'Vínculos do morador' });
        expect(within(vinculos).getByText('101 – Bloco A')).toBeTruthy();

        // 101 já está vinculada e 103 está inativa: só 102 e 201 são sugeridas, e a 102 vem marcada como inadimplente
        expect(await buscarUnidade(dialogo, '1')).toEqual(['102 – Bloco AInadimplente', '201 – Bloco B']);
    });

    it('avisa quando a unidade selecionada está inadimplente', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/vinculos');
        const dialogo = await abrirVinculosDoJoao();
        await within(dialogo).findByRole('list', { name: 'Vínculos do morador' });

        expect(within(dialogo).queryByText('Unidade inadimplente')).toBeNull();
        await escolherUnidade(dialogo, '102', '102 – Bloco A');
        expect(within(dialogo).getByText('Unidade inadimplente')).toBeTruthy();
    });

    it('adiciona um vínculo e recarrega os vínculos do morador', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/vinculos');
        const dialogo = await abrirVinculosDoJoao();
        await within(dialogo).findByRole('list', { name: 'Vínculos do morador' });

        rotas['GET /api/usuarios/u2'] = { status: 200, corpo: morador('u2', 'João Lima', [vinculo('v1', 'un101'), vinculo('v2', 'un201')]) };
        await escolherUnidade(dialogo, '201', '201 – Bloco B');
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Adicionar$/ })));

        const post = fetchMock.mock.calls.find(([url, init]) => url === '/api/vinculos' && init?.method === 'POST')!;
        expect(JSON.parse(String(post[1]!.body))).toEqual({ idUsuario: 'u2', idUnidade: 'un201' });
        expect(within(within(dialogo).getByRole('list', { name: 'Vínculos do morador' })).getByText('201 – Bloco B')).toBeTruthy();
    });

    it('mostra o erro do servidor ao adicionar', async () => {
        rotas['POST /api/vinculos'] = { status: 409, corpo: { detail: 'O usuário já está vinculado a essa unidade habitacional.' } };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/vinculos');
        const dialogo = await abrirVinculosDoJoao();
        await within(dialogo).findByRole('list', { name: 'Vínculos do morador' });

        await escolherUnidade(dialogo, '201', '201 – Bloco B');
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Adicionar$/ })));

        expect(within(dialogo).getByRole('alert').textContent).toContain('já está vinculado');
    });

    it('pede confirmação antes de remover um vínculo', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/vinculos');
        const dialogo = await abrirVinculosDoJoao();
        await within(dialogo).findByRole('list', { name: 'Vínculos do morador' });

        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Remover vínculo com 101 – Bloco A' })));
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Não' })));
        expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'DELETE')).toBe(false);

        rotas['GET /api/usuarios/u2'] = { status: 200, corpo: morador('u2', 'João Lima', []) };
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Remover vínculo com 101 – Bloco A' })));
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Sim, remover' })));

        expect(fetchMock).toHaveBeenCalledWith('/api/vinculos/v1', expect.objectContaining({ method: 'DELETE' }));
        expect(within(dialogo).getByText('Nenhum vínculo habitacional.')).toBeTruthy();
    });
});

describe('Vínculos — respostas fora de ordem', () => {
    it('grava o vínculo no morador do diálogo aberto, mesmo com a resposta atrasada de outro', async () => {
        rotas['GET /api/usuarios/u3'] = { status: 200, corpo: morador('u3', 'Ana Reis', []) };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/vinculos');
        const lista = await screen.findByRole('list', { name: 'Lista de moradores' });

        const responderJoao = adiarProximaResposta(fetchMock);
        await agir(() => fireEvent.click(within(lista).getByRole('button', { name: 'Gerenciar vínculos de João Lima' })));
        await agir(() => fireEvent.click(within(screen.getByRole('dialog')).getAllByRole('button', { name: 'Fechar' })[0]));
        await agir(() => fireEvent.click(within(lista).getByRole('button', { name: 'Gerenciar vínculos de Ana Reis' })));
        const dialogo = screen.getByRole('dialog');
        await within(dialogo).findByLabelText('Adicionar unidade');

        await responderJoao({ status: 200, corpo: morador('u2', 'João Lima', [vinculo('v1', 'un101')]) });

        expect(within(dialogo).getByText('Vínculos de Ana Reis')).toBeTruthy();
        expect(within(dialogo).queryByRole('list', { name: 'Vínculos do morador' })).toBeNull();

        await escolherUnidade(dialogo, '201', '201 – Bloco B');
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Adicionar$/ })));

        const post = fetchMock.mock.calls.find(([url, init]) => url === '/api/vinculos' && init?.method === 'POST')!;
        expect(JSON.parse(String(post[1]!.body))).toEqual({ idUsuario: 'u3', idUnidade: 'un201' });
    });
});
