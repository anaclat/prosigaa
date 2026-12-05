# ProSIGAA — Relatório do Projeto 3

## 1. Escopo e arquitetura

O Projeto 3 estende o ProSIGAA com autenticação stateless por JWT, login local e OAuth2 Google, autorização por papéis, grupos de usuários, auditoria, limitação de requisições e processamento assíncrono de anexos/notificações.

O repositório contém:

- Backend Java 21 e Spring Boot 3.4.3 em `backend/`.
- Frontend React/Vite em `ProSigaa/`.
- Um Dockerfile multi-stage na raiz, que compila frontend e backend e os executa com Nginx e Spring Boot.
- H2 persistido em arquivo por padrão.

> **Build:** este repositório usa Gradle e Gradle Wrapper (`backend/build.gradle`); não há `pom.xml`. Os comandos deste guia usam `gradlew`/`gradlew.bat`, não Maven.

## 2. Instalação e execução local

### 2.1 Pré-requisitos

- JDK 21 (necessário também para Virtual Threads).
- Git.
- Node.js e npm para executar ou compilar o frontend. O Dockerfile usa Node 20 na etapa de build.
- Docker e Docker Compose apenas para execução containerizada.
- Maven não é necessário neste repositório.

### 2.2 Configuração local do backend

O H2 usa o arquivo `./data/prosigaa`, relativo ao diretório corrente do backend. O Hibernate está configurado com `ddl-auto=update`, que atualiza o esquema sem recriar a base a cada inicialização. A pasta `backend/data/` deve ser mantida para preservar os dados locais.

Exemplo no PowerShell:

```powershell
cd backend

# Configure um segredo local próprio. Use pelo menos 32 bytes para HMAC-SHA.
$env:JWT_SECRET = "<segredo-local-com-pelo-menos-32-bytes>"
$env:JWT_EXPIRATION_MS = "3600000"

# Opcional, mas necessário para criar a conta ADMIN no primeiro boot.
$env:APP_ADMIN_EMAIL = "admin@ifsc.edu.br"
$env:APP_ADMIN_NAME = "Administrador"
$env:APP_ADMIN_PASSWORD = "<senha-local-com-no-minimo-8-caracteres>"

.\gradlew.bat bootRun
```

Em Linux/macOS, dentro de `backend/`:

```bash
export JWT_SECRET="<segredo-local-com-pelo-menos-32-bytes>"
export JWT_EXPIRATION_MS=3600000
export APP_ADMIN_EMAIL="admin@ifsc.edu.br"
export APP_ADMIN_NAME="Administrador"
export APP_ADMIN_PASSWORD="<senha-local-com-no-minimo-8-caracteres>"
./gradlew bootRun
```

`AdminBootstrap` cria ou promove a conta configurada para `ADMIN`. Informe email e senha juntos; a senha precisa ter ao menos oito caracteres. Não grave credenciais reais em arquivos versionados. O cadastro público cria sempre usuários `ALUNO`; ele não concede papéis privilegiados.

Sem credenciais OAuth configuradas, o backend pode iniciar e o login local continua disponível. Para habilitar Google localmente, configure as variáveis padrão de Spring abaixo, além das credenciais do provedor:

```text
SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_ID
SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_SECRET
SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_SCOPE=openid,profile,email
SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_REDIRECT_URI={baseUrl}/login/oauth2/code/{registrationId}
APP_OAUTH2_SUCCESS_URL=http://localhost:5173/oauth2/callback
```

Cadastre no Google a URI de retorno local `http://localhost:8080/login/oauth2/code/google`. O início do login é feito por `/oauth2/authorization/google`. A aplicação exige email Google verificado e email institucional IFSC.

Configurações locais relevantes:

| Configuração | Padrão / comportamento |
|---|---|
| Banco H2 | `jdbc:h2:file:./data/prosigaa;DB_CLOSE_ON_EXIT=FALSE` |
| Usuário do H2 | `sa`, senha vazia no perfil local padrão |
| Console H2 | habilitado em `/h2-console`, mas sujeito à cadeia de segurança da aplicação |
| Uploads | `./data/uploads` |
| Expiração JWT | `3600000` ms (1 hora) |
| Limites de requisição | 500 global, 5 auth, 30 escrita e 100 leitura por minuto |
| CORS | `*` por padrão; deve ser restringido fora do ambiente local |

O console do H2 não deve ser exposto em produção. Para inspecionar o banco local, use um cliente H2 com a URL, usuário e senha acima. O H2 em arquivo é apropriado para desenvolvimento e uma única instância; não compartilhe o mesmo arquivo entre réplicas concorrentes.

### 2.3 Frontend local

Em outro terminal:

```bash
cd ProSigaa
npm install
npm run dev
```

O endereço da API pode ser configurado com `VITE_API_URL`; por padrão, o frontend local usa o backend em `http://localhost:8080`. Para compilar o frontend, use `npm run build`.

### 2.4 Testes e documentação da API

```powershell
cd backend
.\gradlew.bat test
```

No Linux/macOS, use `./gradlew test`. Com o backend ativo, a documentação Swagger está disponível em `http://localhost:8080/swagger-ui/index.html`.

## 3. Implantação com Docker

O `Dockerfile` da raiz compila o frontend com Node 20, gera o JAR Spring Boot com JDK 21 e cria a imagem final com JRE 21 e Nginx. O Nginx publica o frontend na raiz e encaminha `/api/` para o backend, incluindo o tráfego WebSocket.

### 3.1 Build e execução direta

```bash
docker build -t prosigaa:latest .
docker volume create prosigaa-data
```

A execução deve fornecer o segredo JWT, credenciais administrativas e, se o login Google for usado, as credenciais OAuth. Exemplo POSIX:

```bash
docker run -d --name prosigaa \
  -p 3000:80 \
  -v prosigaa-data:/app/data \
  -e JWT_SECRET="$JWT_SECRET" \
  -e APP_ADMIN_EMAIL="$APP_ADMIN_EMAIL" \
  -e APP_ADMIN_PASSWORD="$APP_ADMIN_PASSWORD" \
  -e APP_CORS_ALLOWED_ORIGIN_PATTERNS="$APP_CORS_ALLOWED_ORIGIN_PATTERNS" \
  -e SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_ID="$GOOGLE_CLIENT_ID" \
  -e SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_SECRET="$GOOGLE_CLIENT_SECRET" \
  -e SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_REDIRECT_URI="$GOOGLE_REDIRECT_URI" \
  -e APP_OAUTH2_SUCCESS_URL="$APP_OAUTH2_SUCCESS_URL" \
  prosigaa:latest
```

Os valores de ambiente à esquerda são lidos pela aplicação; os nomes `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` e `GOOGLE_REDIRECT_URI` à direita podem ser mantidos no ambiente do operador. Spring Boot reconhece diretamente as variáveis `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_*`; os aliases simples `GOOGLE_*` precisam ser mapeados, como no exemplo.

Esse comando inclui as opções OAuth e pressupõe que as variáveis Google estejam definidas. Se o deploy não habilitar Google OAuth, omita as três opções `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_*`.

Endereços locais com o mapeamento `3000:80`:

- Frontend: `http://localhost:3000`
- API: `http://localhost:3000/api`
- Swagger: `http://localhost:3000/api/swagger-ui.html`

O volume em `/app/data` persiste o banco H2 e os anexos. Em produção, use um gerenciador de segredos para as credenciais; não inclua arquivos `.env` reais na imagem ou no Git.

### 3.2 Execução com Docker Compose

O repositório inclui `docker-compose.yml` e `.env.example` na raiz, utilizando o `Dockerfile` multi-stage e mapeando `GOOGLE_*` para as propriedades Spring reconhecidas pelo backend:

```bash
cp .env.example .env
# Edite .env com JWT_SECRET (>= 32 bytes), credenciais ADMIN e credenciais Google OAuth2
docker compose up --build -d
docker compose logs -f prosigaa
```

O `docker-compose.yml` define o serviço `prosigaa` na porta `3000:80`, volume persistente `prosigaa-data:/app/data`, desabilita o console H2 (`SPRING_H2_CONSOLE_ENABLED=false`) e permite sobrescrever os limites do Bucket4j (`APP_RATE_LIMIT_GLOBAL_REQUESTS_PER_MINUTE`, `AUTH`, `WRITE`, `READ`). Caso o deploy não utilize Google OAuth2, mantenha `GOOGLE_CLIENT_ID` e `GOOGLE_CLIENT_SECRET` vazios (ou remova as variáveis `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_*`).

Para o proxy `/api`, configure no Google o callback público no formato `https://<dominio>/api/login/oauth2/code/google` e defina `GOOGLE_REDIRECT_URI` com esse mesmo endereço. Defina `APP_OAUTH2_SUCCESS_URL` para a rota de callback do frontend, por exemplo `https://<dominio>/oauth2/callback`. Restrinja `APP_CORS_ALLOWED_ORIGIN_PATTERNS` aos domínios reais. O padrão aberto `*` é destinado somente ao desenvolvimento.

### 3.3 Variáveis de produção

| Variável | Finalidade |
|---|---|
| `JWT_SECRET` | Segredo HMAC usado para assinar/verificar tokens. Use valor aleatório próprio com pelo menos 32 bytes; nunca use o padrão de desenvolvimento. |
| `JWT_EXPIRATION_MS` | Validade do token em milissegundos; padrão `3600000`. |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Credenciais do OAuth Google; no Compose são mapeadas para as propriedades Spring `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_*`. |
| `GOOGLE_REDIRECT_URI` | URI pública autorizada no Google; para o proxy Docker, normalmente termina em `/api/login/oauth2/code/google`. |
| `APP_OAUTH2_SUCCESS_URL` | URL do frontend para onde o handler OAuth redireciona após sucesso/erro. |
| `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD`, `APP_ADMIN_NAME` | Credenciais e nome da conta `ADMIN` provisionada no startup. Senha com mínimo de 8 caracteres. |
| `APP_CORS_ALLOWED_ORIGIN_PATTERNS` | Lista separada por vírgulas dos domínios autorizados. |
| `APP_RATE_LIMIT_GLOBAL_REQUESTS_PER_MINUTE` | Limite global da API (carga total) por minuto; padrão 500. |
| `APP_RATE_LIMIT_AUTH_REQUESTS_PER_MINUTE` | Limite de autenticação/cadastro por minuto por IP; padrão 5. |
| `APP_RATE_LIMIT_WRITE_REQUESTS_PER_MINUTE` | Limite de escrita (`POST`, `PUT`, `PATCH`, `DELETE`) por minuto por usuário/IP; padrão 30. |
| `APP_RATE_LIMIT_READ_REQUESTS_PER_MINUTE` | Limite de leitura (`GET`) por minuto por IP; padrão 100. |
| `SPRING_DATASOURCE_URL` | URL JDBC. O exemplo de Compose usa H2 em `/app/data/prosigaa`. |
| `APP_UPLOAD_DIR` | Diretório para uploads; no container, `/app/data/uploads`. |
| `SPRING_H2_CONSOLE_ENABLED` | Desabilite (`false`) fora do desenvolvimento. |

As propriedades Java são configuradas em `backend/src/main/resources/application.properties`; credenciais OAuth são fornecidas pela configuração padrão de cliente OAuth2 do Spring Boot. Não há aliases `GOOGLE_CLIENT_ID` definidos no `application.properties`: use os nomes longos `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_*` diretamente ou faça o mapeamento no Compose/orquestrador.

## 4. Extensões técnicas

### 4.1 Autenticação e autorização

#### Fluxo OAuth2 Google e JWT local

1. No login local, `POST /usuario/login` (também `/usuarios/login`) valida email e senha e retorna dados públicos, papel e JWT.
2. No OAuth2, o fluxo começa em `/oauth2/authorization/google` (também acessível pelo botão **Entrar com Google** na tela de login do frontend). O callback padrão do Spring é `/login/oauth2/code/google`.
3. Para manter o backend **100% stateless** (`SessionCreationPolicy.STATELESS`) inclusive durante o handshake OAuth2, `HttpCookieOAuth2AuthorizationRequestRepository` armazena a requisição de autorização (`state`, `nonce`, `redirectUri`, `scopes`) em um cookie `HttpOnly` com `SameSite=Lax` e validade de 180 segundos assinado com HMAC (via JJWT), dispensando `HttpSession`.
4. Após o retorno Google, a aplicação exige `email_verified=true` e domínio institucional IFSC (`@ifsc.edu.br` ou `@aluno.ifsc.edu.br`). A identidade externa do provedor (`oauthProvider = "google"`, `oauthSubject = sub`) é vinculada ao cadastro local em `Usuario`; contas existentes são resolvidas por `(oauthProvider, oauthSubject)` ou e-mail, e contas novas são criadas como `ALUNO`.
5. O handler redireciona ao frontend com `usuarioId` e `usuarioNome` na query string e o JWT no fragmento `#token=...`. Em caso de falha, redireciona com `?error=...` e a tela de login exibe mensagem orientativa.
6. Para acessar rotas protegidas, o cliente envia `Authorization: Bearer <JWT>`. `JwtAuthenticationFilter` valida assinatura e expiração e configura o `SecurityContextHolder`. O Swagger UI (`/swagger-ui.html`) também expõe o botão **Authorize** (`bearerAuth`) via `OpenApiConfig`.
7. `GET /usuario/eu` (também `/usuarios/eu`) retorna os dados públicos do principal autenticado.

O JWT é assinado com HMAC e contém o email como `subject`, o identificador no claim `id` e o papel no claim `role` (`ROLE_ALUNO`, `ROLE_PROFESSOR` ou `ROLE_ADMIN`), além dos horários de emissão/expiração. A API é completamente stateless; não há refresh token implementado.

Senhas locais são armazenadas com BCrypt. O DTO público não expõe senha nem hash. O cadastro público sempre atribui `ALUNO`, independentemente do papel enviado. O `AdminBootstrap` provisiona/promove o administrador configurado no ambiente, e administradores podem alterar papéis de outros usuários por meio de `PATCH /usuarios/{id}/papel` (com proteção contra remoção do último `ADMIN`).

#### Papéis e grupos

`TipoUsuario` contém:

- `ALUNO`: papel padrão de contas criadas publicamente ou via Google.
- `PROFESSOR`: pode criar, editar e remover fases e matérias.
- `ADMIN`: pode administrar grupos, promover/alterar papéis de usuários (`PATCH /usuarios/{id}/papel`) e consultar auditoria, além das permissões de professor.

`GrupoUsuario` guarda nome único e descrição, com relação muitos-para-muitos por `usuario_grupos`. O gerenciamento de grupo permite listar, consultar por ID (`GET /grupos/{id}`), criar, atualizar e excluir grupos, além de associar membros por IDs. Todas as rotas `/grupos/**` exigem `ADMIN`.

#### Endpoints e regras de acesso

`OPTIONS /**` é permitido para preflight CORS. As demais regras principais são:

| Método/rota | Acesso |
|---|---|
| `POST /usuario/login`, `POST /usuarios/login` | Público |
| `POST /usuario/cadastro`, `POST /usuarios/cadastro`, `POST /usuario`, `POST /usuarios` | Público; contas novas recebem papel `ALUNO` |
| `/oauth2/**`, `/login/**` | Público, para o fluxo OAuth2 |
| `/ws/**` | Público para handshake SockJS/WebSocket de notificações |
| `/swagger-ui/**`, `/swagger-ui.html`, `/v3/api-docs/**` | Público |
| `GET /postagem(s)/**`, `GET /fase(s)/**`, `GET /materia(s)/**` | Público |
| `POST`, `PUT`, `DELETE /fase(s)/**` e `/materia(s)/**` | `PROFESSOR` ou `ADMIN` |
| `PATCH`, `PUT /usuario(s)/{id}/papel` | `ADMIN` |
| `/auditoria/**` | `ADMIN` |
| `/grupos/**` | `ADMIN` |
| `GET /usuario(s)/eu` | Qualquer usuário autenticado |
| Criação de postagens, anexos, comentários e curtidas; demais rotas não públicas | Autenticado |

O download `GET /postagens/anexos/{id}` está coberto pela regra pública de leitura de `/postagens/**`. Rotas não listadas como públicas ou administrativas caem na regra geral de autenticação.

#### Auditoria

`LogAuditoria` armazena:

| Campo | Conteúdo |
|---|---|
| `id` | Identificador do registro |
| `usuarioEmailOuAnonimo` | Email autenticado (ou e-mail informado no login) ou `anonimo` |
| `ip` | Endereço remoto real do cliente (suporta `X-Forwarded-For` via `server.forward-headers-strategy=framework`) |
| `userAgent` | Cabeçalho User-Agent |
| `metodoHttp`, `endpoint` | Método e URI da requisição |
| `statusHttp` | Status HTTP final (incluindo `200`, `201`, `202`, `400`, `401`, `403`, `429`, `500`) |
| `dataHora` | Data/hora do registro |

`LogAuditoriaFilter` (`OncePerRequestFilter`) é registrado em `WebConfig` com ordem anterior ao `SpringSecurityFilterChain` e posterior ao `ForwardedHeaderFilter`. Dessa forma, envolve toda a requisição e persiste o log no bloco `finally` usando transação independente (`Propagation.REQUIRES_NEW`), garantindo registro confiável inclusive para acessos negados pela segurança (`401`/`403`), requisições bloqueadas pelo rate limit (`429`) e exceções em controllers. O corpo, a senha e o token nunca são gravados. `GET /auditoria` aceita filtros opcionais `usuario`, `endpoint` (busca parcial, sem diferenciar maiúsculas/minúsculas) e `status`; o acesso é exclusivo de `ADMIN`.

### 4.2 Controle de taxa de requisições (Bucket4j)

O `RateLimitInterceptor` utiliza **Bucket4j 8.10.1** com o algoritmo **Token Bucket** em modo de reposição contínua (`refillGreedy`), que repõe tokens gradualmente ao longo da janela de 1 minuto (comportamento suavizado equivalente ao ritmo constante do balde furado, evitando rajadas duplas em fronteiras de janela fixa). O controle atua em dois níveis complementares:

| Perfil | Rotas/métodos considerados | Limite padrão | Chave do balde |
|---|---|---:|---|
| Global | Todas as requisições HTTP sujeitas ao interceptor | 500/min | Balde global único (capacidade total da API) |
| Auth | `POST` de login/cadastro (`/usuario(s)` e aliases) | 5/min | Perfil + IP |
| Escrita | `POST`, `PUT`, `PATCH`, `DELETE` | 30/min | Perfil + ID do usuário autenticado; IP se anônimo |
| Leitura | `GET` | 100/min | Perfil + IP |

Os valores são configurados por `app.rate-limit.global.requests-per-minute`, `app.rate-limit.auth.requests-per-minute`, `app.rate-limit.write.requests-per-minute` e `app.rate-limit.read.requests-per-minute` em `application.properties` (ou pelas variáveis de ambiente equivalentes). As rotas de handshake WebSocket (`/ws/**`) e documentação (`/swagger-ui/**`, `/v3/api-docs/**`) ficam isentas no `WebConfig`.

Quando o bucket global ou o bucket do perfil está vazio, a requisição recebe `429 Too Many Requests`, JSON `{"erro":"Limite de requisições excedido"}` e os cabeçalhos:

- `X-Rate-Limit-Remaining`: tokens restantes.
- `X-Rate-Limit-Retry-After-Seconds` e `Retry-After`: segundos estimados até o próximo token.
- `X-Rate-Limit-Scope`: escopo que aplicou o bloqueio (`global`, `auth`, `write` ou `read`).

O mapa `ConcurrentHashMap` em memória possui limite máximo de 10.000 entradas para evitar crescimento ilimitado sob múltiplos IPs. Para escala horizontal com múltiplas réplicas, recomenda-se acoplar o Bucket4j a um backend distribuído (como Redis).

### 4.3 Responsividade: anexos e notificações assíncronas e concorrentes

#### Fluxo paralelo de anexos

A recepção do multipart e a gravação inicial do arquivo em staging ocorrem durante a requisição HTTP. Após o commit da postagem, `ProcessamentoAnexoPostagemService` (`@Async`) processa os anexos fora do caminho HTTP em **Java 21 Virtual Threads**: quando há múltiplos anexos (até 5 arquivos por publicação), a validação de assinatura/conteúdo e a movimentação para o armazenamento final são executadas **em paralelo** via `CompletableFuture.supplyAsync(..., taskExecutor)`, preservando a ordem original dos anexos e garantindo limpeza automática de arquivos temporários/finais caso qualquer anexo falhe.

Da mesma forma, ao excluir uma postagem (`DELETE /postagens/{id}`), a remoção física dos arquivos anexos após o commit é delegada de forma assíncrona e concorrente (`excluirArquivosAsync`) ao executor de Virtual Threads, retirando I/O bloqueante de disco da thread HTTP.

Com anexos, o endpoint multipart retorna `202 Accepted` e `statusAnexos=PENDENTE`. Consulte `GET /postagens/{id}` para acompanhar `PENDENTE`, `PROCESSANDO`, `CONCLUIDO` ou `FALHOU`. Sem anexos, a criação continua retornando `201 Created` e `SEM_ANEXOS`.

#### Executor e notificações

`AsyncConfig` implementa `AsyncConfigurer` e adapta `Executors.newVirtualThreadPerTaskExecutor()` como `AsyncTaskExecutor` (além de `spring.threads.virtual.enabled=true` em `application.properties`). O executor é encerrado no shutdown da aplicação e o `AsyncUncaughtExceptionHandler` registra exceções de métodos `@Async`.

Notificações de comentários e curtidas são publicadas após o commit por handlers `@Async`/`@TransactionalEventListener`. A conclusão do processamento de anexos também dispara uma notificação pelo tópico `/topic/usuarios/{usuarioId}/notifications`. Os logs registram quantidade de anexos, duração, thread e se a thread é virtual.

#### Comparativo do caminho de resposta

| Antes da melhoria | Fluxo atual |
|---|---|
| A resposta HTTP aguardava validação de assinatura, gravação final em disco e persistência dos anexos; múltiplos arquivos eram processados sequencialmente. | A requisição grava apenas no staging e responde `202 Accepted` após o commit; múltiplos anexos são validados e movidos **em paralelo** em Virtual Threads (`CompletableFuture`). |
| A exclusão de postagem removia arquivos do disco de forma síncrona na thread HTTP. | A exclusão de arquivos ocorre após o commit em Virtual Threads via `excluirArquivosAsync`. |
| O envio de notificações WebSocket disputava tempo com a resposta HTTP. | Handlers de comentário, curtida e conclusão de anexos executam com `@Async` em Virtual Threads. |

A suíte automatizada inclui:
- `AsyncConfigTest`: verifica submissão não bloqueante com `CountDownLatch` e execução efetiva em Virtual Thread (`Thread.currentThread().isVirtual()`).
- `ProcessamentoAnexoPostagemServiceTest`: utiliza barreira `CountDownLatch(3)` para comprovar execução simultânea real de 3 anexos em Virtual Threads (além de limpeza segura em caso de falha parcial).
- `AnexoPostagemIntegrationTest`: valida o fluxo ponta a ponta com 1 e múltiplos anexos (`202 Accepted` -> `CONCLUIDO` -> download).

## 5. Bibliotecas e softwares utilizados

### 5.1 Backend

Não há `pom.xml`; as dependências estão declaradas em `backend/build.gradle`.

| Dependência | Versão declarada | Finalidade |
|---|---:|---|
| `com.bucket4j:bucket4j-core` | 8.10.1 | Buckets concorrentes e limitação por perfil/identidade |
| `io.jsonwebtoken:jjwt-api` | 0.12.6 | API de criação e validação JWT |
| `io.jsonwebtoken:jjwt-impl` | 0.12.6 | Implementação JJWT em runtime |
| `io.jsonwebtoken:jjwt-jackson` | 0.12.6 | Serialização/parsing de claims JWT com Jackson |
| `spring-boot-starter-oauth2-client` | Gerenciada pelo Spring Boot | Login OAuth2 Google |
| `spring-boot-starter-websocket` | Gerenciada pelo Spring Boot | Mensagens WebSocket/STOMP |
| `spring-security-crypto` | Gerenciada pelo Spring Boot | Hash de senhas com BCrypt |
| `springdoc-openapi-starter-webmvc-ui` | 2.8.5 | Documentação OpenAPI e Swagger UI |
| `spring-boot-starter-data-jpa` | Gerenciada pelo Spring Boot | Persistência JPA/Hibernate |
| `com.h2database:h2` | Gerenciada pelo Spring Boot | Banco relacional H2 em runtime |
| `spring-boot-starter-test` | Gerenciada pelo Spring Boot | Testes JUnit, Spring Test e MockMvc |
| `spring-security-test` | Gerenciada pelo Spring Boot | Suporte de testes para autenticação/autorização |
| Lombok | Gerenciada pelo Spring Boot | Redução de boilerplate em componentes que o utilizam |

O projeto é compilado com Java 21, Spring Boot 3.4.3 e Gradle Wrapper. O Dockerfile usa Nginx para servir o frontend/proxy e imagens Eclipse Temurin 21 para build/runtime do backend.

### 5.2 Referências de configuração

- [Backend Gradle](backend/build.gradle)
- [Configuração principal](backend/src/main/resources/application.properties)
- [Segurança e regras HTTP](backend/src/main/java/com/ifsc/prosigaa/config/SecurityConfig.java)
- [OAuth2 stateless via cookie](backend/src/main/java/com/ifsc/prosigaa/security/HttpCookieOAuth2AuthorizationRequestRepository.java)
- [JWT](backend/src/main/java/com/ifsc/prosigaa/security/JwtService.java)
- [Rate limiting](backend/src/main/java/com/ifsc/prosigaa/config/RateLimitInterceptor.java)
- [Auditoria](backend/src/main/java/com/ifsc/prosigaa/config/LogAuditoriaFilter.java)
- [Virtual Threads](backend/src/main/java/com/ifsc/prosigaa/config/AsyncConfig.java)
- [Processamento paralelo de anexos](backend/src/main/java/com/ifsc/prosigaa/service/ProcessamentoAnexoPostagemService.java)
- [Dockerfile](Dockerfile)
- [Docker Compose](docker-compose.yml)
