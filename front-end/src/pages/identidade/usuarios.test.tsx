import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Usuario } from '@/services/identidade/tipos';
import { adiarProximaResposta, iniciarSessaoDeTeste, paginaDeTeste, renderizarApp, simularApi } from '@/test/utils';

const usuario = (id: string, nomeCompleto: string, alteracoes: Partial<Usuario> = {}): Usuario => ({
    id, nomeCompleto, status: 'ATIVO', email: `${id}@condominio.com`, cpf: '12345678901',
    dataNascimento: '1990-05-20', papeis: null, vinculos: null, ...alteracoes,
});

// 'usuario-1' é o id do usuário logado em iniciarSessaoDeTeste
const eu = usuario('usuario-1', 'Maria Souza');
const joao = usuario('u2', 'João Lima');
const ana = usuario('u3', 'Ana Reis', { status: 'INATIVO' });

let rotas: Parameters<typeof simularApi>[0];
let fetchMock: ReturnType<typeof simularApi>;

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

const lista = () => screen.findByRole('list', { name: 'Lista de usuários' });

beforeEach(() => {
    rotas = {
        'GET /api/usuarios': { status: 200, corpo: paginaDeTeste([eu, joao, ana]) },
        'POST /api/usuarios/u2/inativacao': { status: 200 },
        'POST /api/usuarios/u2/redefinir-senha': { status: 200, corpo: { novaSenha: 'Abcd2345Efgh' } },
        'POST /api/usuarios/usuario-1/redefinir-senha': { status: 200, corpo: { novaSenha: 'Zxcv6789Qwer' } },
        'GET /api/usuarios/u2': {
            status: 200,
            corpo: { ...joao, papeis: [{ id: 'p1', papel: 'MORADOR' }, { id: 'p2', papel: 'SINDICO' }] },
        },
        'GET /api/usuarios/usuario-1': { status: 200, corpo: { ...eu, papeis: [{ id: 'p3', papel: 'ADMINISTRADOR' }] } },
        'GET /api/usuarios/u3': { status: 200, corpo: { ...ana, papeis: [] } },
        'POST /api/usuarios': { status: 201, corpo: usuario('u4', 'Carlos Dias') },
        'PATCH /api/usuarios/u2': { status: 200, corpo: { ...joao, nomeCompleto: 'João Pedro Lima' } },
        'GET /api/usuarios/u4': { status: 200, corpo: usuario('u4', 'Carlos Dias', { papeis: [] }) },
        'POST /api/papeis': { status: 200 },
        'DELETE /api/papeis/p1': { status: 200 },
    };
    fetchMock = simularApi(rotas);
});

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Listar usuários', () => {
    it('porteiro consulta a listagem, sem ações de inativação', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/usuarios');

        const itens = within(await lista()).getAllByRole('listitem');
        expect(itens).toHaveLength(3);
        expect(within(itens[1]).getByText('João Lima')).toBeTruthy();
        expect(within(itens[1]).getByText('***.456.789-**')).toBeTruthy();
        expect(within(itens[1]).getByText('20/05/1990')).toBeTruthy();
        expect(within(itens[2]).getByText('Inativo')).toBeTruthy();
        expect(screen.queryByRole('button', { name: /Inativar/ })).toBeNull();
    });

    it('consulta só os ativos por padrão e envia os filtros', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/usuarios');
        await lista();

        expect((screen.getByLabelText('Status') as HTMLSelectElement).value).toBe('ATIVO');
        expect(String(fetchMock.mock.calls[0][0])).toContain('status=ATIVO');
        expect(String(fetchMock.mock.calls[0][0])).not.toContain('papel=');

        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: '' } }));
        await agir(() => fireEvent.change(screen.getByLabelText('Nome'), { target: { value: ' Jo ' } }));

        const ultimaUrl = String(fetchMock.mock.calls.at(-1)![0]);
        expect(ultimaUrl).not.toContain('status=');
        expect(ultimaUrl).toContain('busca=Jo');

        await agir(() => fireEvent.change(screen.getByLabelText('Papel'), { target: { value: 'SINDICO' } }));
        expect(String(fetchMock.mock.calls.at(-1)![0])).toContain('papel=SINDICO');

        await agir(() => fireEvent.change(screen.getByLabelText('Papel'), { target: { value: '' } }));
        expect(String(fetchMock.mock.calls.at(-1)![0])).not.toContain('papel=');
    });

    it('informa quando nenhum usuário é encontrado', async () => {
        rotas['GET /api/usuarios'] = { status: 200, corpo: paginaDeTeste([]) };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');

        expect(await screen.findByText('Nenhum usuário encontrado.')).toBeTruthy();
    });

    it('bloqueia o morador', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/usuarios');

        expect(await screen.findByText('Acesso não permitido')).toBeTruthy();
        expect(fetchMock).not.toHaveBeenCalled();
    });
});

/** Preenche o formulário de cadastro com dados válidos (com sobrescritas opcionais). */
async function preencherCadastro(valores: Partial<Record<string, string>> = {}) {
    const campos = {
        'Nome completo': ' Carlos Dias ',
        'E-mail': 'carlos@condominio.com',
        CPF: '123.456.789-01',
        'Data de nascimento': '1985-03-10',
        Senha: 'senha1234',
        'Confirmar senha': 'senha1234',
        ...valores,
    };
    for (const [rotulo, valor] of Object.entries(campos)) {
        await agir(() => fireEvent.change(screen.getByLabelText(rotulo), { target: { value: valor } }));
    }
}

const botaoCadastrar = () => screen.getByRole('button', { name: 'Cadastrar' }) as HTMLButtonElement;

describe('Cadastrar usuário', () => {
    it('porteiro cadastra um usuário, vê o lembrete da senha e segue para os detalhes', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Novo usuário/ })));
        expect(botaoCadastrar().disabled).toBe(true);

        await preencherCadastro();
        expect(botaoCadastrar().disabled).toBe(false);
        await agir(() => fireEvent.click(botaoCadastrar()));

        const chamada = fetchMock.mock.calls.find(([url, init]) => url === '/api/usuarios' && init?.method === 'POST')!;
        expect(JSON.parse(String(chamada[1]!.body))).toEqual({
            nomeCompleto: 'Carlos Dias',
            email: 'carlos@condominio.com',
            cpf: '12345678901',
            dataNascimento: '1985-03-10',
            senha: 'senha1234',
        });
        expect(await screen.findByText('Usuário Carlos Dias cadastrado.')).toBeTruthy();
        expect(screen.getByText('Lembre-se de repassar a senha')).toBeTruthy();

        const dialogo = screen.getByRole('dialog');
        expect(within(dialogo).getByText('Carlos Dias')).toBeTruthy();
        expect(within(dialogo).getByText('Usuário sem papéis')).toBeTruthy();
        expect(within(dialogo).queryByLabelText('Adicionar papel')).toBeNull();
    });

    it('não deixa cadastrar com senhas diferentes', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Novo usuário/ })));
        await preencherCadastro({ 'Confirmar senha': 'outrasenha' });

        expect(screen.getByText('As senhas não conferem.')).toBeTruthy();
        expect(botaoCadastrar().disabled).toBe(true);
    });

    it('não deixa cadastrar com senha curta, CPF incompleto ou e-mail inválido', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Novo usuário/ })));

        await preencherCadastro({ Senha: '1234567', 'Confirmar senha': '1234567' });
        expect(botaoCadastrar().disabled).toBe(true);

        await preencherCadastro({ CPF: '123.456' });
        expect(botaoCadastrar().disabled).toBe(true);

        await preencherCadastro({ 'E-mail': 'carlos' });
        expect(screen.getByText('Informe um e-mail válido.')).toBeTruthy();
        expect(botaoCadastrar().disabled).toBe(true);
    });

    it('mostra o conflito quando o usuário já existe', async () => {
        rotas['POST /api/usuarios'] = { status: 409, corpo: { detail: 'O usuário já foi cadastrado.' } };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Novo usuário/ })));
        await preencherCadastro();
        await agir(() => fireEvent.click(botaoCadastrar()));

        expect(within(screen.getByRole('dialog')).getByText('O usuário já foi cadastrado.')).toBeTruthy();
    });
});

describe('Ver detalhes do usuário', () => {
    it('porteiro vê os dados e os papéis, sem ação de inativação', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Ver detalhes de João Lima' })));

        const dialogo = screen.getByRole('dialog');
        expect(within(dialogo).getByText('u2@condominio.com')).toBeTruthy();
        expect(within(dialogo).getByText('***.456.789-**')).toBeTruthy();
        const papeis = within(within(dialogo).getByRole('list', { name: 'Papéis do usuário' })).getAllByRole('listitem');
        expect(papeis.map((papel) => papel.textContent)).toEqual(['Morador', 'Síndico']);
        expect(within(dialogo).queryByRole('button', { name: /Inativar/ })).toBeNull();
    });

    it('informa quando o usuário não tem papéis', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Ver detalhes de Ana Reis' })));

        expect(within(screen.getByRole('dialog')).getByText('Nenhum papel atribuído.')).toBeTruthy();
    });

    it('mostra o erro quando a busca falha', async () => {
        rotas['GET /api/usuarios/u2'] = { status: 404 };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Ver detalhes de João Lima' })));

        expect(within(screen.getByRole('dialog')).getByRole('alert').textContent).toBe('Usuário não encontrado.');
    });

    it('administrador não vê inativação nos próprios detalhes', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Ver detalhes de Maria Souza' })));

        const dialogo = screen.getByRole('dialog');
        expect(within(dialogo).getByText('Administrador')).toBeTruthy();
        expect(within(dialogo).queryByRole('button', { name: /Inativar/ })).toBeNull();
    });

    it('administrador inativa a partir dos detalhes', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Ver detalhes de João Lima' })));
        await agir(() => fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: /Inativar/ })));
        expect(screen.getByText('Inativar usuário?')).toBeTruthy();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar inativação/ })));

        expect(fetchMock.mock.calls.some(([url, init]) => url === '/api/usuarios/u2/inativacao' && init?.method === 'POST')).toBe(true);
        expect(await screen.findByText(/João Lima foi inativado\(a\)/)).toBeTruthy();
    });
});

describe('Inativar usuário', () => {
    it('administrador não pode inativar a si mesmo nem quem já está inativo', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');

        const itens = within(await lista()).getAllByRole('listitem');
        expect(within(itens[0]).getByText('Você')).toBeTruthy();
        expect(within(itens[0]).queryByRole('button', { name: /Inativar/ })).toBeNull();
        expect(within(itens[1]).getByRole('button', { name: 'Inativar João Lima' })).toBeTruthy();
        expect(within(itens[2]).queryByRole('button', { name: /Inativar/ })).toBeNull();
    });

    it('administrador inativa um usuário após confirmar', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Inativar João Lima' })));
        expect(screen.getByText('Inativar usuário?')).toBeTruthy();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar inativação/ })));

        expect(fetchMock.mock.calls.some(([url, init]) => url === '/api/usuarios/u2/inativacao' && init?.method === 'POST')).toBe(true);
        expect(await screen.findByText(/João Lima foi inativado\(a\)/)).toBeTruthy();
    });

    it('mostra o erro do servidor (ex.: pendências financeiras) no diálogo', async () => {
        rotas['POST /api/usuarios/u2/inativacao'] = {
            status: 422,
            corpo: { detail: 'O usuário não pode ser inativado se possuir pendências financeiras.' },
        };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Inativar João Lima' })));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar inativação/ })));

        expect((await screen.findByRole('alert')).textContent).toContain('pendências financeiras');
        expect(screen.getByText('Inativar usuário?')).toBeTruthy();
    });
});

/** Corpo da última chamada PATCH /api/usuarios/u2. */
const corpoDoPatch = () => {
    const chamada = fetchMock.mock.calls.filter(([url, init]) => url === '/api/usuarios/u2' && init?.method === 'PATCH').at(-1)!;
    return JSON.parse(String(chamada[1]!.body));
};

const botaoSalvar = () => screen.getByRole('button', { name: 'Salvar' }) as HTMLButtonElement;

describe('Editar usuário', () => {
    it('só o administrador vê a edição, e nunca para si mesmo ou para inativos', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');

        const itens = within(await lista()).getAllByRole('listitem');
        expect(within(itens[0]).queryByRole('button', { name: /Editar/ })).toBeNull(); // o próprio usuário
        expect(within(itens[1]).getByRole('button', { name: 'Editar João Lima' })).toBeTruthy();
        expect(within(itens[2]).queryByRole('button', { name: /Editar/ })).toBeNull(); // inativo
    });

    it('síndico não vê a edição', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/usuarios');
        await lista();
        expect(screen.queryByRole('button', { name: /Editar/ })).toBeNull();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Ver detalhes de João Lima' })));
        expect(within(screen.getByRole('dialog')).queryByRole('button', { name: /Editar/ })).toBeNull();
    });

    it('edita pela listagem enviando só os campos alterados e volta para a listagem', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Editar João Lima' })));
        expect((screen.getByLabelText('Nome completo') as HTMLInputElement).value).toBe('João Lima');
        expect((screen.getByLabelText('CPF') as HTMLInputElement).value).toBe('123.456.789-01');
        expect(screen.queryByLabelText('Senha')).toBeNull();
        expect(botaoSalvar().disabled).toBe(true); // nada mudou ainda

        await agir(() => fireEvent.change(screen.getByLabelText('Nome completo'), { target: { value: ' João Pedro Lima ' } }));
        expect(botaoSalvar().disabled).toBe(false);
        await agir(() => fireEvent.click(botaoSalvar()));

        expect(corpoDoPatch()).toEqual({ nomeCompleto: 'João Pedro Lima' });
        expect(screen.queryByRole('dialog')).toBeNull();
        expect(await screen.findByText('Dados do usuário João Pedro Lima atualizados com sucesso.')).toBeTruthy();
        expect(screen.getByText('Dados atualizados')).toBeTruthy();
    });

    it('edita pelos detalhes e volta para os detalhes atualizados, mantendo os papéis', async () => {
        rotas['PATCH /api/usuarios/u2'] = { status: 200, corpo: { ...joao, email: 'joao.lima@condominio.com' } };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Ver detalhes de João Lima' })));
        await agir(() => fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: /Editar/ })));
        expect(screen.getByText('Editar usuário')).toBeTruthy();

        await agir(() => fireEvent.change(screen.getByLabelText('E-mail'), { target: { value: 'joao.lima@condominio.com' } }));
        await agir(() => fireEvent.click(botaoSalvar()));

        expect(corpoDoPatch()).toEqual({ email: 'joao.lima@condominio.com' });
        const dialogo = screen.getByRole('dialog');
        expect(within(dialogo).getByText('Dados do usuário João Lima atualizados com sucesso.')).toBeTruthy();
        expect(within(dialogo).getByText('Dados atualizados')).toBeTruthy();
        expect(within(dialogo).getByText('joao.lima@condominio.com')).toBeTruthy();
        const papeis = within(within(dialogo).getByRole('list', { name: 'Papéis do usuário' })).getAllByRole('listitem');
        expect(papeis.map((papel) => papel.textContent)).toEqual(['Morador', 'Síndico']);
    });

    it('cancelar a edição aberta pelos detalhes volta para os detalhes', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Ver detalhes de João Lima' })));
        await agir(() => fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: /Editar/ })));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Cancelar' })));

        expect(within(screen.getByRole('dialog')).getByRole('list', { name: 'Papéis do usuário' })).toBeTruthy();
        expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'PATCH')).toBe(false);
    });

    it('não deixa salvar com o nome em branco', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Editar João Lima' })));
        await agir(() => fireEvent.change(screen.getByLabelText('Nome completo'), { target: { value: '   ' } }));

        expect(botaoSalvar().disabled).toBe(true);
    });

    it('mostra o conflito de e-mail ou CPF no formulário', async () => {
        rotas['PATCH /api/usuarios/u2'] = { status: 409, corpo: { detail: 'Já existe um usuário com esse CPF.' } };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Editar João Lima' })));
        await agir(() => fireEvent.change(screen.getByLabelText('CPF'), { target: { value: '98765432100' } }));
        await agir(() => fireEvent.click(botaoSalvar()));

        expect(corpoDoPatch()).toEqual({ cpf: '98765432100' });
        expect(within(screen.getByRole('dialog')).getByRole('alert').textContent).toBe('Já existe um usuário com esse CPF.');
        expect(botaoSalvar().disabled).toBe(false); // pode corrigir e tentar de novo
    });
});

/** Abre os detalhes de um usuário da listagem e devolve o diálogo. */
async function abrirDetalhes(nome: string) {
    await lista();
    await agir(() => fireEvent.click(screen.getByRole('button', { name: `Ver detalhes de ${nome}` })));
    return screen.getByRole('dialog');
}

const opcoes = (select: HTMLElement) =>
    within(select).getAllByRole('option').map((opcao) => (opcao as HTMLOptionElement).value).filter(Boolean);

describe('Gerenciar papéis do usuário', () => {
    it('porteiro não gerencia papéis de usuários', async () => {
        rotas['GET /api/usuarios/u2'] = { status: 200, corpo: { ...joao, papeis: [{ id: 'p2', papel: 'SINDICO' }] } };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/usuarios');

        const dialogo = await abrirDetalhes('João Lima');

        expect(within(dialogo).queryByLabelText('Adicionar papel')).toBeNull();
        expect(within(dialogo).queryByRole('button', { name: /Remover papel/ })).toBeNull();
    });

    it('síndico gerencia Morador e Porteiro, mas não Síndico', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/usuarios');

        const dialogo = await abrirDetalhes('João Lima'); // já é Morador e Síndico

        expect(opcoes(within(dialogo).getByLabelText('Adicionar papel'))).toEqual(['PORTEIRO']);
        expect(within(dialogo).getByRole('button', { name: 'Remover papel Morador' })).toBeTruthy();
        expect(within(dialogo).queryByRole('button', { name: 'Remover papel Síndico' })).toBeNull();
    });

    it('administrador adiciona um papel e vê os papéis atualizados', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        const dialogo = await abrirDetalhes('João Lima');

        expect(opcoes(within(dialogo).getByLabelText('Adicionar papel'))).toEqual(['PORTEIRO', 'ADMINISTRADOR']);
        rotas['GET /api/usuarios/u2'] = {
            status: 200,
            corpo: { ...joao, papeis: [{ id: 'p1', papel: 'MORADOR' }, { id: 'p2', papel: 'SINDICO' }, { id: 'p4', papel: 'PORTEIRO' }] },
        };
        await agir(() => fireEvent.change(within(dialogo).getByLabelText('Adicionar papel'), { target: { value: 'PORTEIRO' } }));
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Adicionar$/ })));

        const chamada = fetchMock.mock.calls.find(([url, init]) => url === '/api/papeis' && init?.method === 'POST')!;
        expect(JSON.parse(String(chamada[1]!.body))).toEqual({ idUsuario: 'u2', papel: 'PORTEIRO' });
        const papeis = within(within(dialogo).getByRole('list', { name: 'Papéis do usuário' })).getAllByRole('listitem');
        expect(papeis.map((papel) => papel.textContent)).toEqual(['Morador', 'Síndico', 'Porteiro']);
    });

    it('pede confirmação antes de remover um papel', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        const dialogo = await abrirDetalhes('João Lima');
        const removeu = () => fetchMock.mock.calls.some(([url, init]) => url === '/api/papeis/p1' && init?.method === 'DELETE');

        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Remover papel Morador' })));
        expect(within(dialogo).getByText(/Remover o papel/)).toBeTruthy();
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Não' })));
        expect(within(dialogo).queryByText(/Remover o papel/)).toBeNull();
        expect(removeu()).toBe(false);

        rotas['GET /api/usuarios/u2'] = { status: 200, corpo: { ...joao, papeis: [{ id: 'p2', papel: 'SINDICO' }] } };
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Remover papel Morador' })));
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Sim, remover' })));

        expect(removeu()).toBe(true);
        const papeis = within(within(dialogo).getByRole('list', { name: 'Papéis do usuário' })).getAllByRole('listitem');
        expect(papeis.map((papel) => papel.textContent)).toEqual(['Síndico']);
    });

    it('mostra o erro do servidor ao remover o papel do único Administrador', async () => {
        rotas['DELETE /api/papeis/p3'] = {
            status: 422,
            corpo: { detail: 'Não é possível desvincular o papel de Administrador do único Administrador ativo no sistema.' },
        };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        const dialogo = await abrirDetalhes('Maria Souza'); // o próprio usuário também pode gerenciar os papéis

        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Remover papel Administrador' })));
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Sim, remover' })));

        expect(within(dialogo).getByRole('alert').textContent).toContain('único Administrador ativo');
    });

    it('não permite alterar os papéis de um usuário inativo', async () => {
        rotas['GET /api/usuarios/u3'] = { status: 200, corpo: { ...ana, papeis: [{ id: 'p5', papel: 'MORADOR' }] } };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');

        const dialogo = await abrirDetalhes('Ana Reis');

        expect(within(dialogo).getByText('Morador')).toBeTruthy();
        expect(within(dialogo).queryByRole('button', { name: /Remover papel/ })).toBeNull();
        expect(within(dialogo).queryByLabelText('Adicionar papel')).toBeNull();
    });
});

describe('Redefinir senha do usuário', () => {
    const chamouRedefinicao = () =>
        fetchMock.mock.calls.some(([url, init]) => url === '/api/usuarios/u2/redefinir-senha' && init?.method === 'POST');

    afterEach(() => {
        Object.defineProperty(navigator, 'clipboard', { value: undefined, configurable: true });
    });

    it('só o administrador vê a ação, inclusive para a própria conta, mas nunca para inativos', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');

        const itens = within(await lista()).getAllByRole('listitem');
        expect(within(itens[0]).getByRole('button', { name: 'Redefinir senha de Maria Souza' })).toBeTruthy();
        expect(within(itens[1]).getByRole('button', { name: 'Redefinir senha de João Lima' })).toBeTruthy();
        expect(within(itens[2]).queryByRole('button', { name: /Redefinir senha/ })).toBeNull();
    });

    it('síndico não vê a ação', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/usuarios');
        await lista();

        expect(screen.queryByRole('button', { name: /Redefinir senha/ })).toBeNull();
    });

    it('pede confirmação e não chama a API se o administrador voltar', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Redefinir senha de João Lima' })));
        expect(screen.getByText('Redefinir senha?')).toBeTruthy();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Voltar' })));

        expect(chamouRedefinicao()).toBe(false);
        expect(screen.queryByText('Redefinir senha?')).toBeNull();
    });

    it('redefine após confirmar e mostra a nova senha uma única vez', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Redefinir senha de João Lima' })));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar redefinição/ })));

        expect(chamouRedefinicao()).toBe(true);
        expect(await screen.findByText('Senha redefinida')).toBeTruthy();
        expect(screen.getByLabelText('Nova senha').textContent).toBe('Abcd2345Efgh');

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Concluir' })));
        expect(screen.queryByText('Abcd2345Efgh')).toBeNull();

        // ao abrir de novo, volta a pedir confirmação, sem a senha anterior
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Redefinir senha de João Lima' })));
        expect(screen.getByText('Redefinir senha?')).toBeTruthy();
        expect(screen.queryByText('Abcd2345Efgh')).toBeNull();
    });

    it('o administrador redefine a própria senha', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Redefinir senha de Maria Souza' })));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar redefinição/ })));

        expect(fetchMock.mock.calls.some(([url, init]) => url === '/api/usuarios/usuario-1/redefinir-senha' && init?.method === 'POST')).toBe(true);
        expect(await screen.findByText('Senha redefinida')).toBeTruthy();
        expect(screen.getByLabelText('Nova senha').textContent).toBe('Zxcv6789Qwer');
    });

    it('redefine a partir dos detalhes', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Ver detalhes de João Lima' })));
        await agir(() => fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Redefinir senha' })));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar redefinição/ })));

        expect(await screen.findByText('Senha redefinida')).toBeTruthy();
        expect(screen.getByLabelText('Nova senha').textContent).toBe('Abcd2345Efgh');
    });

    it('copia a senha para a área de transferência', async () => {
        const writeText = vi.fn().mockResolvedValue(undefined);
        Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true });
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Redefinir senha de João Lima' })));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar redefinição/ })));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Copiar' })));

        expect(writeText).toHaveBeenCalledWith('Abcd2345Efgh');
        expect(screen.getByRole('button', { name: 'Copiada' })).toBeTruthy();
    });

    it('mostra o erro do servidor no diálogo, sem exibir senha', async () => {
        rotas['POST /api/usuarios/u2/redefinir-senha'] = {
            status: 422,
            corpo: { detail: 'Não é possível redefinir a senha de um usuário inativo.' },
        };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Redefinir senha de João Lima' })));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar redefinição/ })));

        expect((await screen.findByRole('alert')).textContent).toContain('usuário inativo');
        expect(screen.queryByLabelText('Nova senha')).toBeNull();
        expect(screen.getByText('Redefinir senha?')).toBeTruthy();
    });
});

describe('Usuários — respostas fora de ordem', () => {
    it('não mostra nos detalhes de um usuário a resposta atrasada de outro', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        const responderJoao = adiarProximaResposta(fetchMock);
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Ver detalhes de João Lima' })));
        await agir(() => fireEvent.click(within(screen.getByRole('dialog')).getAllByRole('button', { name: 'Fechar' })[0]));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Ver detalhes de Maria Souza' })));
        await within(screen.getByRole('dialog')).findByText('usuario-1@condominio.com');

        await responderJoao({ status: 200, corpo: { ...joao, papeis: [{ id: 'p1', papel: 'MORADOR' }] } });

        const dialogo = screen.getByRole('dialog');
        expect(within(dialogo).getByText('usuario-1@condominio.com')).toBeTruthy();
        expect(within(dialogo).queryByText('u2@condominio.com')).toBeNull();
    });

    it('não deixa fechar a redefinição enquanto a senha está sendo gerada', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/usuarios');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Redefinir senha de João Lima' })));
        const responder = adiarProximaResposta(fetchMock);
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar redefinição/ })));

        expect((screen.getByRole('button', { name: 'Voltar' }) as HTMLButtonElement).disabled).toBe(true);
        await agir(() => fireEvent.keyDown(screen.getByRole('dialog'), { key: 'Escape' }));
        expect(screen.getByRole('dialog')).toBeTruthy();

        await responder({ status: 200, corpo: { novaSenha: 'Abcd2345Efgh' } });

        expect(screen.getByText(/Repasse a nova senha a João Lima/)).toBeTruthy();
        expect(screen.getByLabelText('Nova senha').textContent).toBe('Abcd2345Efgh');
    });
});
