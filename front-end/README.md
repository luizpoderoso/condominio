# Front-end — Sistema de Gestão de Condomínio

SPA em **React + TypeScript + Vite**, com **Tailwind CSS** e componentes no padrão **shadcn/ui**.

## Como rodar

```bash
npm ci
cp .env.example .env.local   # opcional: o padrão já funciona em desenvolvimento
npm run dev                  # http://localhost:5173
```

Em desenvolvimento, as chamadas para `/api` são repassadas pelo Vite para o back-end em `http://localhost:8080` (veja `vite.config.ts`). Assim o navegador não esbarra em CORS.

| Comando | O que faz |
|---|---|
| `npm run dev` | Servidor de desenvolvimento |
| `npm run lint` | ESLint |
| `npm run typecheck` | Checagem de tipos (`tsc`) |
| `npm test` | Testes (Vitest + Testing Library) |
| `npm run build` | Checa os tipos e gera o bundle de produção em `dist/` |

## Estrutura

```
src/
├── App.tsx                  rotas da aplicação
├── auth/                    sessão do usuário (UC01)
│   ├── AuthProvider.tsx       contexto: sessao, perfilAtivo, entrar(), selecionarPerfil(), sair()
│   └── sessaoArmazenada.ts    guarda a sessão no localStorage
├── routes/
│   ├── funcionalidades.ts     registro das telas: caminho, título, ícone e perfis permitidos
│   └── RotasProtegidas.tsx    RequerSessao, RequerPerfilAtivo, PermitidoPara (RF12)
├── services/
│   ├── api.ts                 cliente HTTP: token, headers, tratamento de erros
│   └── <modulo>/              tipos (espelho dos DTOs) e funções que chamam a API
├── pages/
│   ├── TelaInicio.tsx         painel com as funcionalidades do perfil ativo
│   └── <modulo>/              uma Tela<NomeDoCasoDeUso>.tsx por caso de uso (página com rota ou embutida em outra tela)
├── components/
│   ├── ui/                    componentes visuais reutilizáveis (Button, Card, Alert, Dialog...)
│   └── layout/AppLayout.tsx   menu lateral + cabeçalho das telas autenticadas
├── lib/                       utilitários (cn, datas)
└── test/                      utilitários e setup dos testes
```

## Como adicionar um caso de uso

Use o módulo de Espaços (UC04 e UC05) como exemplo.

1. **Tipos** — em `services/<modulo>/tipos.ts`, espelhe os DTOs do back-end.
2. **Serviço** — em `services/<modulo>/<nome>Service.ts`, crie uma função por rota usando `apiRequest`.
   Passe em `mensagens` os textos dos fluxos alternativos do caso de uso, por código HTTP:
   ```ts
   export function cancelarReserva(idReserva: string): Promise<Reserva> {
       return apiRequest(`/espacos/reservas/${idReserva}/cancelar`, {
           method: 'PATCH',
           mensagens: { 403: 'O Morador não pode cancelar uma reserva de terceiros.' },
       });
   }
   ```
   Não é preciso enviar token nem perfil: o `apiRequest` faz isso.
3. **Tela** — em `pages/<modulo>/Tela<NomeDoCasoDeUso>.tsx`, use `useAuth()` se precisar do perfil ou do usuário, e `mensagemDeErro(e)` para mostrar erros.
4. **Registro** — adicione a funcionalidade em `routes/funcionalidades.ts`, com os perfis da Tabela 19. Ela passa a aparecer no menu e no painel inicial dos perfis certos.
5. **Rota** — em `App.tsx`, dentro do `AppLayout`:
   ```tsx
   <Route path={minhaTela.caminho} element={<PermitidoPara perfis={minhaTela.perfis}><TelaMinhaFuncionalidade /></PermitidoPara>} />
   ```
6. **Testes** — use `iniciarSessaoDeTeste`, `simularApi` e `renderizarApp` de `src/test/utils.tsx` (veja `pages/espacos/TelaGerenciarReservas.test.tsx`).

## Autenticação (UC01)

O usuário informa e-mail, senha **e o perfil** com que quer entrar. O back-end confere se o usuário tem esse papel e devolve um JWT que já carrega o papel escolhido. Para trocar de perfil, o usuário sai e entra de novo.

### `POST /api/auth/login`

Requisição:
```json
{ "email": "maria@condominio.com", "senha": "********", "papel": "MORADOR" }
```

Resposta `200` (`SessaoAutorizadaDTO`):
```json
{ "token": "<JWT>", "refreshToken": "<uuid>", "papel": "MORADOR" }
```

O front lê os dados do usuário (`sub` = id, `nomeCompleto`, `email`) dos *claims* do JWT. CPF e data de nascimento não vão no token, por serem dados mais sensíveis, e não são exibidos na tela *Minha conta*.

| Situação | Status |
|---|---|
| E-mail ou senha inválidos, ou usuário inativo | `401` |
| O usuário não tem o papel escolhido | `403` |

### `POST /api/auth/logout`

Com o token no header `Authorization`. Revoga as sessões ativas do usuário.

### Como o back-end identifica quem está chamando

O front envia **só** `Authorization: Bearer <token>`. No back-end:

- o `SecurityFilter` valida o token e cria a autenticação com a *authority* `ROLE_<PAPEL>`;
- os controllers obtêm o usuário com `UsuarioContext.obterUsuarioLogado()` (id e papel);
- restrições por perfil usam `@PreAuthorize("hasRole('MORADOR')")` → `403` com a mensagem de permissão (RF12).

Ver `back-end/.../espacos/application/controller` como exemplo.

### Expiração da sessão (RNF04)

Sem token, ou com token inválido ou expirado, a API responde `401`. O front então descarta a sessão e volta para o login.

## Observações

- O token fica no `localStorage`, o que é simples, mas fica exposto se a página sofrer XSS. Uma alternativa mais segura é um cookie `HttpOnly` definido pelo back-end.
- O `refreshToken` devolvido no login ainda não é usado pelo front: quando o token expira, o usuário entra de novo.
