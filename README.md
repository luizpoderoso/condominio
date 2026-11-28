# Sistema de Gestão de Condomínio

Sistema web para a gestão de um condomínio. Está organizado em cinco módulos: Identidade e Acesso, Espaços, Comunicação, Finanças e Portaria.

Em produção: https://sistema-gestao-condominio.netlify.app

| Frente | Tecnologias | Pasta |
|---|---|---|
| Back-end | Java 25, Spring Boot 4, Spring Security (JWT), JPA, Flyway, PostgreSQL 17, springdoc (Swagger) | `back-end/` |
| Front-end | React 18, TypeScript, Vite, Tailwind CSS, componentes no padrão shadcn/ui | `front-end/` |

## Estrutura de pastas

```
condominio/
├── .github/workflows/
│   ├── back-end.yml          CI do back-end e deploy na VPS
│   └── front-end.yml         CI do front-end (lint, testes e build)
├── back-end/
│   ├── compose.yaml          PostgreSQL local
│   ├── .env.example          variáveis do gateway de pagamento
│   └── src/
│       ├── main/java/br/com/gestao/condominio/
│       │   ├── core/         config, security, exceptions, interfaces de integração entre módulos
│       │   └── <modulo>/     identidade, espacos, comunicacao, financas, portaria
│       │       ├── domain/          entidades e enums
│       │       ├── application/     controllers, services e DTOs
│       │       └── infrastructure/  repositórios e specifications
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── db/migration/ migrations do Flyway
│       └── test/             testes de integração
└── front-end/
    ├── .env.example          VITE_API_URL
    └── src/
        ├── App.tsx           rotas
        ├── auth/             sessão do usuário
        ├── routes/           registro das funcionalidades e proteção de rotas por perfil
        ├── services/
        │   ├── api.ts        cliente HTTP
        │   └── <modulo>/     <recurso>Service.ts e tipos
        ├── pages/<modulo>/   telas
        ├── components/       componentes visuais e layout
        ├── lib/              funções utilitárias
        └── test/             setup e utilitários dos testes
```

## Padrões

### Back-end
- **Módulos independentes.** Cada módulo tem as camadas `domain`, `application` e `infrastructure`. Quando um módulo precisa de outro, ele usa as interfaces de `core/interfaces` (ex.: `FinancasIntegrationService`), nunca os repositórios do outro módulo.
- **Um controller por caso de uso**, com o nome do caso de uso (ex.: `ManterCobrancasController`, `PagarCobrancaController`).
- **Rotas.** Todas ficam sob o prefixo `/api` (`server.servlet.context-path`), e os controllers declaram só o próprio caminho. Recursos usam o nome no plural.
- **Erros.** As regras de negócio lançam as exceções de `core/exceptions`, e o `GlobalExceptionHandler` as converte na resposta HTTP.
- **Banco de dados.** O schema é versionado pelo Flyway (`V<n>__descricao.sql`), e o Hibernate só valida o schema (`ddl-auto: validate`). Toda mudança no banco é feita por uma nova migration.

### Front-end
- **Telas.** Cada caso de uso tem um componente `Tela<NomeDoCasoDeUso>.tsx` em `pages/<modulo>/`. A tela pode ser uma página com rota própria ou ficar embutida em outra tela (dialog ou seção), sem rota.
- **Serviços.** Cada recurso tem um arquivo em `services/<modulo>/<recurso>Service.ts`. Os serviços chamam a API sempre pelo `apiRequest` de `services/api.ts`.
- **Permissões.** As rotas são registradas em `routes/funcionalidades.ts`, junto com os perfis que podem acessá-las.
- O guia para adicionar um caso de uso está em [`front-end/README.md`](front-end/README.md).

### Git
- `main` é o que está em produção, e `dev` é a branch de integração. O trabalho é feito em branches como `feat/...`, `fix/...`, `refactor/...` e `docs/...`, com pull request para a `dev`.
- As mensagens de commit seguem o Conventional Commits, em português: `feat:`, `fix:`, `refactor:`, `chore:`, `style:`, `docs:`, `test:`.
- O CI roda em todo pull request e em todo push para `dev` e `main`. Só a frente alterada é testada.

## Comunicação entre as frentes

O front-end é uma SPA que conversa com o back-end por uma API REST em JSON.

1. **Login em duas etapas.** O usuário envia e-mail e senha para `POST /api/auth/login`. Se ele tiver mais de um papel, escolhe o perfil em `POST /api/auth/selecionar-papel`. A pré-autenticação vale 5 minutos.
2. **Tokens.** O back-end devolve um token de acesso (JWT com o papel escolhido, válido por 15 minutos) e um refresh token. O `apiRequest` envia o token de acesso no cabeçalho `Authorization: Bearer <token>`. Quando ele expira, o `apiRequest` troca o refresh token por um novo par em `POST /api/auth/atualizar`. O logout (`POST /api/auth/logout`) revoga a sessão no servidor.
3. **Permissões.** O back-end confere o papel em cada rota. O front-end esconde o que o perfil não pode usar, mas a regra vale no back-end.
4. **Endereço da API.** O front-end lê o endereço da variável `VITE_API_URL`.
   - Em desenvolvimento, o valor é `/api`, e o Vite repassa as chamadas para `http://localhost:8080` (`vite.config.ts`). Assim o navegador não esbarra em CORS.
   - Em produção, o valor é o endereço completo da API, e o back-end precisa liberar a origem do front-end em `CORS_ALLOWED_ORIGINS`.
5. **Pagamentos.** O back-end cria o link de pagamento no Mercado Pago. O Mercado Pago confirma o pagamento chamando `POST /api/pagamentos/webhook`, e o front-end consulta a cobrança até ela aparecer como paga.

## Como rodar localmente

### Pré-requisitos
- Java 25 (o projeto usa o Maven Wrapper, então não é preciso instalar o Maven)
- Node.js 22
- Docker, para o PostgreSQL e para os testes do back-end

### Back-end

```bash
cd back-end
cp .env.example .env    # opcional: só é necessário para testar pagamentos
./mvnw spring-boot:run
```

O `spring-boot-docker-compose` sobe o PostgreSQL do `compose.yaml` automaticamente. Para subir o banco à mão, rode `docker compose up -d`. Na primeira execução, o Flyway cria o schema.

A API fica em `http://localhost:8080/api`.

Fora do perfil `prod`, o seeder cria os seguintes dados:
- **Usuário:** `admin@cond.com.br`, com a senha `admin123` e todos os papéis.
- **Unidade:** 101, Bloco A, vinculada a esse usuário.

#### Documentação da API (Swagger)
Com o back-end rodando:
- Swagger UI: http://localhost:8080/api/swagger-ui.html
- OpenAPI em JSON: http://localhost:8080/api/v3/api-docs

O Swagger ainda não tem um esquema de autenticação configurado, então as rotas protegidas respondem 401 por ali. Para testá-las, use o front-end ou envie o cabeçalho `Authorization: Bearer <token>` por outra ferramenta (curl, Postman, Insomnia).

### Front-end

```bash
cd front-end
npm ci
npm run dev             # http://localhost:5173
```

O `.env.example` já tem o valor que funciona em desenvolvimento (`VITE_API_URL=/api`). Para usar outro valor, copie o arquivo para `.env.local`.

### Variáveis de ambiente

| Variável | Frente | Padrão | Uso |
|---|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | back | banco do `compose.yaml` | Conexão com o PostgreSQL |
| `CORS_ALLOWED_ORIGINS` | back | `http://localhost:5173` | Origens liberadas para o front-end |
| `APP_ZONA_HORARIA` | back | `America/Sao_Paulo` | Fuso usado nas regras de data |
| `MERCADOPAGO_*` | back | vazio | Credenciais e URLs de retorno do gateway de pagamento |
| `SPRING_PROFILES_ACTIVE` | back | nenhum | Com `prod`, o seeder não roda |
| `VITE_API_URL` | front | `/api` | Endereço base da API |

## Testes

### Back-end
```bash
cd back-end
./mvnw test             # ou ./mvnw verify, como no CI
```
Os testes de integração sobem um PostgreSQL 17 pelo Testcontainers, então o Docker precisa estar rodando.

### Front-end
```bash
cd front-end
npm test                # Vitest + Testing Library
npm run test:watch      # modo watch
npm run lint            # ESLint
npm run typecheck       # tsc
```

## Deploy

### Back-end na VPS da Oracle

O deploy é automático: cada push na `main` que altera `back-end/` dispara o workflow `.github/workflows/back-end.yml`. Ele faz o seguinte:

1. Roda `./mvnw -B verify` e guarda o `.jar` gerado.
2. Envia o `.jar` por SSH para `/opt/back-end/app.jar.new` na VPS.
3. Faz um backup do `app.jar` atual (`app.jar.bak`), troca pelo novo e reinicia o serviço systemd `backend`.
4. Espera 30 s. Se o serviço não estiver ativo, mostra as últimas linhas do `journalctl` e o workflow falha.

Secrets necessários no GitHub: `SSH_PRIVATE_KEY`, `SSH_KNOWN_HOSTS`, `SSH_USER` e `SSH_HOST`.

Além disso, a VPS está com as variáveis de ambiente configuradas, expondo corretamente o que é necessário.

### Front-end no Netlify

O site https://sistema-gestao-condominio.netlify.app é publicado pelo Netlify. A configuração fica no painel do Netlify, e não há `netlify.toml` no repositório.

| Configuração | Valor |
|---|---|
| Base directory |  |
| Build command | `npm run build` |
| Publish directory | `dist` |
| Branch publicada | `deploy-front` |
| Variável de ambiente | `VITE_API_URL=<endereço público da API>/api` |

`VITE_API_URL` é lida no momento do build. Por isso, depois de alterar essa variável, é preciso fazer um novo deploy no Netlify.
