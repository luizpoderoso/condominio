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
│   ├── InicioPage.tsx         painel com as funcionalidades do perfil ativo
│   └── <modulo>/              uma página por caso de uso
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
3. **Página** — em `pages/<modulo>/`, use `useAuth()` se precisar do perfil ou do usuário, e `mensagemDeErro(e)` para mostrar erros.
4. **Registro** — adicione a funcionalidade em `routes/funcionalidades.ts`, com os perfis da Tabela 19. Ela passa a aparecer no menu e no painel inicial dos perfis certos.
5. **Rota** — em `App.tsx`, dentro do `AppLayout`:
   ```tsx
   <Route path={minhaTela.caminho} element={<PermitidoPara perfis={minhaTela.perfis}><MinhaTelaPage /></PermitidoPara>} />
   ```
6. **Testes** — use `iniciarSessaoDeTeste`, `simularApi` e `renderizarApp` de `src/test/utils.tsx` (veja `pages/espacos/paginas.test.tsx`).

## Autenticação (UC01) — contrato esperado do back-end

O front já implementa o fluxo do UC01: login → escolha do perfil (se houver mais de um papel) → painel. O back-end ainda **não** tem essas rotas; abaixo está o contrato que o front espera. Se o back-end for implementado de outro jeito, só `services/identidade/authService.ts` e `services/identidade/tipos.ts` precisam mudar.

### `POST /api/auth/login`

Requisição:
```json
{ "email": "maria@condominio.com", "senha": "********" }
```

Resposta `200` (SessaoAutorizadaDTO):
```json
{
  "token": "<JWT>",
  "usuario": { "id": "uuid", "nomeCompleto": "Maria Souza", "email": "maria@condominio.com" },
  "papeis": ["MORADOR", "SINDICO"]
}
```

| Situação (fluxos alternativos do UC01) | Status esperado |
|---|---|
| E-mail ou senha inválidos | `401` |
| Usuário inativo | `403` |

### `POST /api/auth/logout`

Com o token no header `Authorization`. Revoga a sessão (`Sessao.revogar()`) e responde `204`.

### Headers enviados em toda requisição autenticada

| Header | Valor | Observação |
|---|---|---|
| `Authorization` | `Bearer <token>` | Token recebido no login |
| `X-Perfil` | `MORADOR`, `PORTEIRO`, `SINDICO` ou `ADMINISTRADOR` | Perfil escolhido após o login. O back-end deve conferir se ele está entre os papéis do token |
| `X-Usuario-Id` | id do usuário | **Provisório:** os controllers de Espaços ainda leem o usuário daqui. Remover de `services/api.ts` quando passarem a ler do token |

### Expiração da sessão (RNF04)

Quando uma requisição autenticada recebe `401`, o front descarta a sessão e volta para o login. O back-end só precisa responder `401` quando o token expirar ou for revogado.

### Pendências no back-end para o fluxo completo

- Rotas `/auth/login` e `/auth/logout`, e a validação do JWT no `SecurityConfig` (que deve liberar `/auth/**`).
- `GET /api/espacos/unidades-vinculadas`: unidades do morador logado, usadas na tela de Solicitar Reserva (rota sugerida; ainda não existe).
- CORS (`SecurityConfig`): em produção, liberar os headers `Authorization`, `X-Perfil` e, enquanto existir, `X-Usuario-Id`. Em desenvolvimento o proxy do Vite evita esse problema.

## Observações

- O token fica no `localStorage`, o que é simples, mas fica exposto se a página sofrer XSS. Uma alternativa mais segura é um cookie `HttpOnly` definido pelo back-end.
- O token de atualização (refresh token) citado na seção 17.2.2 da documentação ainda não é usado: quando o token expira, o usuário entra de novo.
