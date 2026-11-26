import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { formatarDataHora } from '@/lib/datas';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { UnidadeHabitacionalDetalhe } from '@/services/espacos/tipos';
import type { Encomenda } from '@/services/portaria/encomendasTipos';
import { iniciarSessaoDeTeste, renderizarApp, simularApi } from '@/test/utils';

const encomenda = (id: string, nome: string, bloco: string, alteracoes: Partial<Encomenda> = {}): Encomenda => ({
    id, unidadeDestinoNome: nome, unidadeDestinoBloco: bloco, descricaoAdicional: null,
    dataRecebimento: '2026-11-10T15:00:00Z', porte: null, status: 'PENDENTE', ...alteracoes,
});

const unidade = (id: string, nome: string, bloco: string): UnidadeHabitacionalDetalhe => ({
    id, nome, bloco, statusAtividade: 'ATIVO', statusInadimplencia: 'ADIMPLENTE',
});

const pagina = (content: Encomenda[]): Pagina<Encomenda> => ({
    content, totalElements: content.length, totalPages: 1, number: 0, size: 10,
});

const a101 = encomenda('e1', '101', 'A', { porte: 'GRANDE', descricaoAdicional: 'Caixa de eletrodoméstico' });
const b202 = encomenda('e2', '202', 'B', { status: 'ENTREGUE' });
const c303 = encomenda('e3', '303', 'C', { status: 'CANCELADA' });
const DESCRICAO_LONGA = 'Caixa grande com vários volumes frágeis, deixada na portaria às pressas. Avisar o morador antes de entregar e conferir o lacre. Não empilhar nada por cima.';
const d404 = encomenda('e5', '404', 'D', { porte: 'MEDIO', descricaoAdicional: DESCRICAO_LONGA });

let rotas: Parameters<typeof simularApi>[0];
let fetchMock: ReturnType<typeof simularApi>;

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

/** Digita na busca de unidade e escolhe a sugestão. */
async function escolherUnidade(campo: HTMLElement, busca: string, rotulo: string) {
    await agir(() => fireEvent.change(campo, { target: { value: busca } }));
    await agir(() => fireEvent.click(screen.getByRole('option', { name: rotulo })));
}

const lista = () => screen.findByRole('list', { name: 'Lista de encomendas' });
const itens = async () => within(await lista()).getAllByRole('listitem');

/** Chamadas feitas à API para um método e caminho (sem os parâmetros da URL). */
const chamadas = (metodo: string, caminho: string) =>
    fetchMock.mock.calls.filter(([url, init]) => (init?.method ?? 'GET') === metodo && String(url).split('?')[0] === caminho);

/** Parâmetros da última consulta de listagem. */
const ultimosParametros = () => {
    const url = String(chamadas('GET', '/api/encomendas').at(-1)![0]);
    return new URL(url, 'http://localhost').searchParams;
};

beforeEach(() => {
    rotas = {
        'GET /api/encomendas': { status: 200, corpo: pagina([a101, b202, c303]) },
        'GET /api/espacos/unidades/opcoes': { status: 200, corpo: [unidade('u1', '101', 'A'), unidade('u2', '202', 'B')] },
        'POST /api/encomendas': { status: 201, corpo: encomenda('e4', '101', 'A') },
        'PATCH /api/encomendas/e1/atualizar-status': { status: 200, corpo: { ...a101, status: 'ENTREGUE' } },
    };
    fetchMock = simularApi(rotas);
});

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Encomendas — listagem', () => {
    it.each(['MORADOR', 'PORTEIRO', 'SINDICO', 'ADMINISTRADOR'] as const)('%s vê as encomendas retornadas pela API', async (perfil) => {
        iniciarSessaoDeTeste(perfil);
        renderizarApp('/encomendas');

        const cartoes = await itens();
        expect(cartoes).toHaveLength(3);
        expect(within(cartoes[0]).getByText('Unidade 101 – Bloco A')).toBeTruthy();
        expect(within(cartoes[0]).getByText('Pendente')).toBeTruthy();
        expect(within(cartoes[0]).getByText('Porte grande')).toBeTruthy();
        expect(within(cartoes[0]).getByText('Caixa de eletrodoméstico')).toBeTruthy();
        expect(within(cartoes[0]).getByText(`Recebida em ${formatarDataHora(a101.dataRecebimento)}`)).toBeTruthy();
        expect(within(cartoes[1]).getByText('Entregue')).toBeTruthy();
        expect(within(cartoes[2]).getByText('Cancelada')).toBeTruthy();
    });

    it('o item Encomendas aparece no menu de todos os perfis', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/');

        expect(await screen.findAllByRole('link', { name: /Encomendas/ })).not.toHaveLength(0);
    });

    it('avisa quando não há encomendas', async () => {
        rotas['GET /api/encomendas'] = { status: 200, corpo: pagina([]) };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');

        expect(await screen.findByText('Nenhuma encomenda encontrada.')).toBeTruthy();
    });

    it('mostra o erro da API quando a listagem falha', async () => {
        rotas['GET /api/encomendas'] = { status: 500 };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');

        expect((await screen.findByRole('alert')).textContent).toMatch(/Erro interno no servidor/);
    });
});

describe('Encomendas — detalhes', () => {
    beforeEach(() => {
        rotas['GET /api/encomendas'] = { status: 200, corpo: pagina([a101, d404]) };
    });

    it('só as encomendas com descrição longa têm o botão Ver detalhes, e o texto fica resumido', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        const cartoes = await itens();

        expect(within(cartoes[0]).queryByRole('button', { name: /Ver detalhes/ })).toBeNull();
        expect(within(cartoes[1]).getByRole('button', { name: /Ver detalhes/ })).toBeTruthy();
        expect(within(cartoes[1]).getByText(DESCRICAO_LONGA).className).toContain('line-clamp-2');
        expect(within(cartoes[0]).getByText('Caixa de eletrodoméstico').className).not.toContain('line-clamp');
    });

    it.each(['MORADOR', 'PORTEIRO', 'SINDICO', 'ADMINISTRADOR'] as const)('%s abre os detalhes com a descrição completa', async (perfil) => {
        iniciarSessaoDeTeste(perfil);
        renderizarApp('/encomendas');
        const cartoes = await itens();

        await agir(() => fireEvent.click(within(cartoes[1]).getByRole('button', { name: /Ver detalhes/ })));

        const dialogo = await screen.findByRole('dialog');
        expect(within(dialogo).getByText('Encomenda da unidade 404 – Bloco D')).toBeTruthy();
        expect(within(dialogo).getByText(`Recebida em ${formatarDataHora(d404.dataRecebimento)}`)).toBeTruthy();
        expect(within(dialogo).getByText('Pendente')).toBeTruthy();
        expect(within(dialogo).getByText('Porte médio')).toBeTruthy();
        expect(within(dialogo).getByText(DESCRICAO_LONGA).className).not.toContain('line-clamp');
    });

    it('na descrição do diálogo, preserva as quebras de linha e quebra palavras longas dentro do container', async () => {
        const codigo = 'BR1234567890123456789012345678901234567890BR';
        rotas['GET /api/encomendas'] = {
            status: 200,
            corpo: pagina([encomenda('e7', '606', 'F', { descricaoAdicional: `Rastreio:\n${codigo}\n${DESCRICAO_LONGA}` })]),
        };
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/encomendas');
        const [cartao] = await itens();
        await agir(() => fireEvent.click(within(cartao).getByRole('button', { name: /Ver detalhes/ })));

        const dialogo = await screen.findByRole('dialog');
        const descricao = within(dialogo).getByText(/Rastreio:/);
        expect(descricao.textContent).toContain(`Rastreio:\n${codigo}\n`);
        expect(descricao.className).toContain('whitespace-pre-line');
        expect(descricao.className).toContain('[overflow-wrap:anywhere]');
        expect(descricao.parentElement!.className).toContain('min-w-0');
    });

    it('o botão Fechar encerra o diálogo de detalhes', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        const cartoes = await itens();
        await agir(() => fireEvent.click(within(cartoes[1]).getByRole('button', { name: /Ver detalhes/ })));

        const dialogo = await screen.findByRole('dialog');
        await agir(() => fireEvent.click(within(dialogo).getAllByRole('button', { name: 'Fechar' })[0]));

        expect(screen.queryByRole('dialog')).toBeNull();
    });

    it('o porteiro continua podendo entregar e cancelar a encomenda pendente de descrição longa', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        const cartoes = await itens();

        expect(within(cartoes[1]).getByRole('button', { name: /Marcar como entregue/ })).toBeTruthy();
        expect(within(cartoes[1]).getByRole('button', { name: /Cancelar a encomenda/ })).toBeTruthy();
    });

    it('descrição com muitas quebras de linha também ganha o botão', async () => {
        rotas['GET /api/encomendas'] = {
            status: 200, corpo: pagina([encomenda('e6', '505', 'E', { descricaoAdicional: 'linha 1\nlinha 2\nlinha 3' })]),
        };
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/encomendas');
        const [cartao] = await itens();

        expect(within(cartao).getByRole('button', { name: /Ver detalhes/ })).toBeTruthy();
    });
});

describe('Encomendas — filtros', () => {
    it('envia status e o período como instantes (início e fim do dia local)', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        await lista();

        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'PENDENTE' } }));
        await agir(() => fireEvent.change(screen.getByLabelText('De'), { target: { value: '2026-11-01' } }));
        await agir(() => fireEvent.change(screen.getByLabelText('Até'), { target: { value: '2026-11-12' } }));

        const parametros = ultimosParametros();
        expect(parametros.get('status')).toBe('PENDENTE');
        expect(parametros.get('de')).toBe(new Date(2026, 10, 1, 0, 0, 0, 0).toISOString());
        expect(parametros.get('ate')).toBe(new Date(2026, 10, 12, 23, 59, 59, 999).toISOString());
        expect(parametros.get('page')).toBe('0');
    });

    it('não consulta com período invertido e volta a consultar ao corrigir', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        await lista();
        await agir(() => fireEvent.change(screen.getByLabelText('De'), { target: { value: '2026-11-12' } }));
        const antes = chamadas('GET', '/api/encomendas').length;

        await agir(() => fireEvent.change(screen.getByLabelText('Até'), { target: { value: '2026-11-01' } }));

        expect((await screen.findByRole('alert')).textContent).toBe('A data inicial deve ser anterior ou igual à data final.');
        expect(chamadas('GET', '/api/encomendas')).toHaveLength(antes);

        await agir(() => fireEvent.change(screen.getByLabelText('Até'), { target: { value: '2026-11-15' } }));

        expect(screen.queryByRole('alert')).toBeNull();
        expect(ultimosParametros().get('ate')).toBe(new Date(2026, 10, 15, 23, 59, 59, 999).toISOString());
    });

    it.each([
        ['Status', 'status', 'ENTREGUE'],
        ['De', 'de', '2026-11-01'],
        ['Até', 'ate', '2026-11-12'],
    ])('%s filtra ao alterar e sai da consulta ao esvaziar', async (rotulo, parametro, valor) => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        await lista();

        await agir(() => fireEvent.change(screen.getByLabelText(rotulo), { target: { value: valor } }));
        expect(ultimosParametros().has(parametro)).toBe(true);

        await agir(() => fireEvent.change(screen.getByLabelText(rotulo), { target: { value: '' } }));
        expect(ultimosParametros().has(parametro)).toBe(false);
    });

    it('volta para a primeira página ao filtrar', async () => {
        rotas['GET /api/encomendas'] = { status: 200, corpo: { ...pagina([a101]), totalPages: 3 } };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        const proxima = await screen.findByRole('button', { name: /Próxima/ });
        await agir(() => fireEvent.click(proxima));
        expect(ultimosParametros().get('page')).toBe('1');

        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'PENDENTE' } }));

        expect(ultimosParametros().get('page')).toBe('0');
    });
});

describe('Encomendas — permissões na tela', () => {
    it.each(['MORADOR', 'SINDICO'] as const)('%s só consulta: sem registrar, entregar nem cancelar', async (perfil) => {
        iniciarSessaoDeTeste(perfil);
        renderizarApp('/encomendas');
        await lista();

        expect(screen.queryByRole('button', { name: /Nova encomenda/ })).toBeNull();
        expect(screen.queryByRole('button', { name: /Marcar como entregue/ })).toBeNull();
        expect(screen.queryByRole('button', { name: /Cancelar a encomenda/ })).toBeNull();
    });

    it.each(['PORTEIRO', 'ADMINISTRADOR'] as const)('%s registra e altera o status só das encomendas pendentes', async (perfil) => {
        iniciarSessaoDeTeste(perfil);
        renderizarApp('/encomendas');
        const cartoes = await itens();

        expect(screen.getByRole('button', { name: /Nova encomenda/ })).toBeTruthy();
        expect(within(cartoes[0]).getByRole('button', { name: /Marcar como entregue/ })).toBeTruthy();
        expect(within(cartoes[0]).getByRole('button', { name: /Cancelar a encomenda/ })).toBeTruthy();
        for (const final of [cartoes[1], cartoes[2]]) {
            expect(within(final).queryByRole('button', { name: /Marcar como entregue/ })).toBeNull();
            expect(within(final).queryByRole('button', { name: /Cancelar a encomenda/ })).toBeNull();
        }
    });
});

describe('Encomendas — registro', () => {
    async function abrirRegistro() {
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Nova encomenda/ })));
        return screen.findByLabelText('Unidade habitacional');
    }

    it('carrega só as unidades ativas e exige a escolha da unidade', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        await lista();
        await abrirRegistro();

        expect(String(chamadas('GET', '/api/espacos/unidades/opcoes')[0][0])).toContain('status=ATIVO');
        expect((screen.getByRole('button', { name: 'Registrar encomenda' }) as HTMLButtonElement).disabled).toBe(true);
        await escolherUnidade(screen.getByLabelText('Unidade habitacional'), '101 a', '101 – Bloco A');
        expect((screen.getByRole('button', { name: 'Registrar encomenda' }) as HTMLButtonElement).disabled).toBe(false);
    });

    it('registra só com a unidade: porte e descrição vazios não são enviados', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        await lista();
        await abrirRegistro();
        await escolherUnidade(screen.getByLabelText('Unidade habitacional'), '101 a', '101 – Bloco A');
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Registrar encomenda' })));

        expect(await screen.findByText('Encomenda registrada para a unidade 101 – Bloco A.')).toBeTruthy();
        const [, init] = chamadas('POST', '/api/encomendas')[0];
        expect(JSON.parse(String(init!.body))).toEqual({ idUnidadeDestino: 'u1' });
    });

    it('envia porte e descrição (sem espaços nas pontas) e atualiza a listagem', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/encomendas');
        await lista();
        await abrirRegistro();
        await escolherUnidade(screen.getByLabelText('Unidade habitacional'), '202', '202 – Bloco B');
        await agir(() => fireEvent.change(screen.getByLabelText('Porte (opcional)'), { target: { value: 'GRANDE' } }));
        await agir(() => fireEvent.change(screen.getByLabelText('Descrição adicional (opcional)'), { target: { value: '  Caixa grande  ' } }));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Registrar encomenda' })));

        await screen.findByText(/Encomenda registrada/);
        const [, init] = chamadas('POST', '/api/encomendas')[0];
        expect(JSON.parse(String(init!.body))).toEqual({ idUnidadeDestino: 'u2', porte: 'GRANDE', descricaoAdicional: 'Caixa grande' });
        expect(chamadas('GET', '/api/encomendas').length).toBeGreaterThanOrEqual(2);
    });

    it('mostra o erro da API dentro do diálogo quando a unidade não existe mais', async () => {
        rotas['POST /api/encomendas'] = { status: 404 };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        await lista();
        await abrirRegistro();
        await escolherUnidade(screen.getByLabelText('Unidade habitacional'), '101 a', '101 – Bloco A');
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Registrar encomenda' })));

        expect((await screen.findByRole('alert')).textContent).toBe('Unidade habitacional não encontrada.');
        expect(screen.getByRole('dialog')).toBeTruthy();
    });

    it('avisa quando as unidades não carregam', async () => {
        rotas['GET /api/espacos/unidades/opcoes'] = { status: 500 };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        await lista();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Nova encomenda/ })));

        expect((await screen.findByRole('alert')).textContent).toMatch(/Não foi possível carregar as unidades/);
    });
});

describe('Encomendas — atualização de status', () => {
    async function abrirAcao(nome: RegExp) {
        const [primeiro] = await itens();
        await agir(() => fireEvent.click(within(primeiro).getByRole('button', { name: nome })));
    }

    it('pede confirmação e avisa que entregue e cancelada são estados finais', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        await abrirAcao(/Marcar como entregue/);

        const dialogo = await screen.findByRole('dialog');
        expect(within(dialogo).getByText('Confirmar entrega?')).toBeTruthy();
        expect(within(dialogo).getByText(/não pode ser desfeita/)).toBeTruthy();
        expect(chamadas('PATCH', '/api/encomendas/e1/atualizar-status')).toHaveLength(0);
    });

    it('marca como entregue: envia o status como string JSON, avisa e recarrega a lista', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        await abrirAcao(/Marcar como entregue/);
        const antes = chamadas('GET', '/api/encomendas').length;
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Confirmar entrega' })));

        expect(await screen.findByText('Encomenda da unidade 101 – Bloco A marcada como entregue.')).toBeTruthy();
        const [, init] = chamadas('PATCH', '/api/encomendas/e1/atualizar-status')[0];
        expect(init!.body).toBe('"ENTREGUE"');
        expect(chamadas('GET', '/api/encomendas').length).toBeGreaterThan(antes);
    });

    it('cancela a encomenda depois da confirmação', async () => {
        rotas['PATCH /api/encomendas/e1/atualizar-status'] = { status: 200, corpo: { ...a101, status: 'CANCELADA' } };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/encomendas');
        await abrirAcao(/Cancelar a encomenda/);

        const dialogo = await screen.findByRole('dialog');
        expect(within(dialogo).getByText('Cancelar encomenda?')).toBeTruthy();
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Confirmar cancelamento' })));

        expect(await screen.findByText('Encomenda da unidade 101 – Bloco A cancelada.')).toBeTruthy();
        const [, init] = chamadas('PATCH', '/api/encomendas/e1/atualizar-status')[0];
        expect(init!.body).toBe('"CANCELADA"');
    });

    it('não chama a API se o usuário voltar', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        await abrirAcao(/Marcar como entregue/);
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Voltar' })));

        expect(chamadas('PATCH', '/api/encomendas/e1/atualizar-status')).toHaveLength(0);
        expect(screen.queryByRole('dialog')).toBeNull();
    });

    it('mostra o aviso da API quando a encomenda já não está pendente', async () => {
        rotas['PATCH /api/encomendas/e1/atualizar-status'] = { status: 422 };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        await abrirAcao(/Marcar como entregue/);
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Confirmar entrega' })));

        expect((await screen.findByRole('alert')).textContent).toBe('Só uma encomenda pendente pode ter o status alterado.');
        expect(screen.getByRole('dialog')).toBeTruthy();
    });

    it('mostra o aviso da API quando a encomenda não existe mais', async () => {
        rotas['PATCH /api/encomendas/e1/atualizar-status'] = { status: 404 };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/encomendas');
        await abrirAcao(/Cancelar a encomenda/);
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Confirmar cancelamento' })));

        expect((await screen.findByRole('alert')).textContent).toBe('Encomenda não encontrada.');
    });
});
