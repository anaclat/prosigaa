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
| Limites de requisição | 5 auth, 30 escrita e 100 leitura por minuto |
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

### 3.2 Exemplo Docker Compose

O repositório não contém um `docker-compose.yml`; o exemplo abaixo pode ser salvo localmente como `compose.yml`. Ele usa o Dockerfile existente e mapeia `GOOGLE_*` para as propriedades Spring efetivamente reconhecidas:

```yaml
services:
  prosigaa:
    build:
      context: .
      dockerfile: Dockerfile
    restart: unless-stopped
    ports:
      - "3000:80"
    volumes:
      - prosigaa-data:/app/data
    environment:
      JWT_SECRET: ${JWT_SECRET:?configure JWT_SECRET}
      JWT_EXPIRATION_MS: ${JWT_EXPIRATION_MS:-3600000}
      APP_ADMIN_EMAIL: ${APP_ADMIN_EMAIL:?configure APP_ADMIN_EMAIL}
      APP_ADMIN_NAME: ${APP_ADMIN_NAME:-Administrador}
      APP_ADMIN_PASSWORD: ${APP_ADMIN_PASSWORD:?configure APP_ADMIN_PASSWORD}
      APP_CORS_ALLOWED_ORIGIN_PATTERNS: ${APP_CORS_ALLOWED_ORIGIN_PATTERNS:?configure allowed origins}
      APP_OAUTH2_SUCCESS_URL: ${APP_OAUTH2_SUCCESS_URL:?configure frontend callback URL}
      SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_ID: ${GOOGLE_CLIENT_ID:?configure GOOGLE_CLIENT_ID}
      SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_SECRET: ${GOOGLE_CLIENT_SECRET:?configure GOOGLE_CLIENT_SECRET}
      SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_SCOPE: openid,profile,email
      SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_REDIRECT_URI: ${GOOGLE_REDIRECT_URI:?configure GOOGLE_REDIRECT_URI}
      SPRING_DATASOURCE_URL: jdbc:h2:file:/app/data/prosigaa;DB_CLOSE_ON_EXIT=FALSE
      APP_UPLOAD_DIR: /app/data/uploads
      SPRING_H2_CONSOLE_ENABLED: "false"
      APP_RATE_LIMIT_AUTH_REQUESTS_PER_MINUTE: ${APP_RATE_LIMIT_AUTH_REQUESTS_PER_MINUTE:-5}
      APP_RATE_LIMIT_WRITE_REQUESTS_PER_MINUTE: ${APP_RATE_LIMIT_WRITE_REQUESTS_PER_MINUTE:-30}
      APP_RATE_LIMIT_READ_REQUESTS_PER_MINUTE: ${APP_RATE_LIMIT_READ_REQUESTS_PER_MINUTE:-100}

volumes:
  prosigaa-data:
```

Crie um `.env` local não versionado com os valores requeridos e inicie com:

```bash
docker compose -f compose.yml up --build -d
docker compose -f compose.yml logs -f prosigaa
```

O exemplo Compose está configurado para habilitar Google OAuth e, por isso, exige as variáveis `GOOGLE_*`. Para um deploy sem OAuth, remova as quatro variáveis `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_*` do bloco `environment` e ajuste `APP_OAUTH2_SUCCESS_URL` conforme o fluxo utilizado.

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
| `APP_RATE_LIMIT_AUTH_REQUESTS_PER_MINUTE` | Limite de autenticação/cadastro por minuto; padrão 5. |
| `APP_RATE_LIMIT_WRITE_REQUESTS_PER_MINUTE` | Limite de escrita por minuto; padrão 30. |
| `APP_RATE_LIMIT_READ_REQUESTS_PER_MINUTE` | Limite de leitura por minuto; padrão 100. |
| `SPRING_DATASOURCE_URL` | URL JDBC. O exemplo de Compose usa H2 em `/app/data/prosigaa`. |
| `APP_UPLOAD_DIR` | Diretório para uploads; no container, `/app/data/uploads`. |
| `SPRING_H2_CONSOLE_ENABLED` | Desabilite (`false`) fora do desenvolvimento. |

As propriedades Java são configuradas em `backend/src/main/resources/application.properties`; credenciais OAuth são fornecidas pela configuração padrão de cliente OAuth2 do Spring Boot. Não há aliases `GOOGLE_CLIENT_ID` definidos no `application.properties`: use os nomes longos `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_*` diretamente ou faça o mapeamento no Compose/orquestrador.

## 4. Extensões técnicas

### 4.1 Autenticação e autorização

#### Fluxo OAuth2 Google e JWT local

1. No login local, `POST /usuario/login` (também `/usuarios/login`) valida email e senha e retorna dados públicos, papel e JWT.
2. No OAuth2, o fluxo começa em `/oauth2/authorization/google`. O callback padrão do Spring é `/login/oauth2/code/google`.
3. Após o retorno Google, a aplicação exige email verificado e domínio institucional IFSC. A conta existente é reutilizada; se não existir, o login Google cria uma conta `ALUNO`.
4. O handler redireciona ao frontend com `usuarioId` e `usuarioNome` na query string e o token no fragmento `#token=...`.
5. Para acessar rotas protegidas, o cliente envia `Authorization: Bearer <JWT>`. `JwtAuthenticationFilter` valida assinatura e expiração e configura o `SecurityContextHolder`.
6. `GET /usuario/eu` (também `/usuarios/eu`) retorna os dados públicos do principal autenticado.

O JWT é assinado com HMAC e contém o email como `subject`, o identificador no claim `id` e o papel no claim `role` (`ROLE_ALUNO`, `ROLE_PROFESSOR` ou `ROLE_ADMIN`), além dos horários de emissão/expiração. A API é stateless; não há refresh token implementado. O handshake OAuth2 usa o mecanismo de estado do fluxo OAuth, distinto da autenticação Bearer das chamadas REST.

Senhas locais são armazenadas com BCrypt. O DTO público não expõe senha nem hash. O cadastro público sempre atribui `ALUNO`, independentemente do papel enviado; contas `PROFESSOR` devem ser provisionadas por processo administrativo confiável. O `AdminBootstrap` provisiona/promove o administrador configurado no ambiente.

#### Papéis e grupos

`TipoUsuario` contém:

- `ALUNO`: papel padrão de contas criadas publicamente ou via Google.
- `PROFESSOR`: pode criar, editar e remover fases e matérias.
- `ADMIN`: pode administrar grupos e consultar auditoria, além das permissões de professor.

`GrupoUsuario` guarda nome único e descrição, com relação muitos-para-muitos por `usuario_grupos`. O gerenciamento de grupo permite associar membros por IDs. Todas as rotas `/grupos/**` exigem `ADMIN`.

#### Endpoints e regras de acesso

`OPTIONS /**` é permitido para preflight CORS. As demais regras principais são:

| Método/rota | Acesso |
|---|---|
| `POST /usuario/login`, `POST /usuarios/login` | Público |
| `POST /usuario/cadastro`, `POST /usuarios/cadastro`, `POST /usuario`, `POST /usuarios` | Público; contas novas recebem papel `ALUNO` |
| `/oauth2/**`, `/login/**` | Público, para o fluxo OAuth2 |
| `/swagger-ui/**`, `/swagger-ui.html`, `/v3/api-docs/**` | Público |
| `GET /postagem(s)/**`, `GET /fase(s)/**`, `GET /materia(s)/**` | Público |
| `POST`, `PUT`, `DELETE /fase(s)/**` e `/materia(s)/**` | `PROFESSOR` ou `ADMIN` |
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
| `usuarioEmailOuAnonimo` | Email autenticado ou `anonimo` |
| `ip` | Endereço remoto observado pela aplicação |
| `userAgent` | Cabeçalho User-Agent |
| `metodoHttp`, `endpoint` | Método e URI da requisição |
| `statusHttp` | Status HTTP final |
| `dataHora` | Data/hora do registro |

`LogAuditoriaInterceptor` persiste os dados em `afterCompletion`. O corpo, a senha e o token não são gravados. `GET /auditoria` aceita filtros opcionais `usuario`, `endpoint` (busca parcial, sem diferenciar maiúsculas/minúsculas) e `status`; o acesso é exclusivo de `ADMIN`.

O IP registrado é `request.getRemoteAddr()`. Atrás de proxy, ele pode representar o endereço do proxy, pois o interceptor não lê diretamente `X-Forwarded-For`. Além disso, o limitador é executado antes do interceptor de auditoria; requisições interrompidas pelo rate limit podem não chegar ao registro de auditoria.

Como a auditoria é um `HandlerInterceptor` MVC, respostas encerradas antes do `DispatcherServlet` — por exemplo, rejeições da cadeia de filtros Spring Security (401/403) — também não passam por esse interceptor.

### 4.2 Controle de taxa de requisições (Bucket4j)

O `RateLimitInterceptor` implementa **Token Bucket** (balde de tokens), não o algoritmo Leaky Bucket. Cada balde começa com a capacidade configurada e recebe a reposição do conjunto de tokens uma vez por minuto (`refillIntervally`).

| Perfil | Rotas/métodos considerados | Limite padrão | Chave do balde |
|---|---|---:|---|
| Auth | `POST` de login/cadastro (`/usuario(s)` e aliases) | 5/min | Perfil + IP |
| Escrita | `POST`, `PUT`, `DELETE` | 30/min | Perfil + ID do usuário autenticado; IP se anônimo |
| Leitura | `GET` | 100/min | Perfil + IP |

Os valores são configurados por `app.rate-limit.auth.requests-per-minute`, `app.rate-limit.write.requests-per-minute` e `app.rate-limit.read.requests-per-minute` em `application.properties`; podem ser sobrescritos pelas variáveis de ambiente documentadas.

Todas as requisições `GET` entram no perfil de leitura, não apenas os GET públicos. Outros métodos HTTP, como `PATCH` e `HEAD`, não são limitados pelo interceptor atual. O mapa de buckets é local à instância e mantido em memória; reinicializações o esvaziam e réplicas não compartilham contadores.

Quando o bucket está vazio, a requisição recebe `429 Too Many Requests`, JSON `{"erro":"Limite de requisições excedido"}` e:

- `X-Rate-Limit-Remaining`: tokens restantes, inclusive na resposta rejeitada.
- `X-Rate-Limit-Retry-After-Seconds`: segundos estimados até o próximo token, presente na resposta 429.

Para alta escala com múltiplas réplicas, será necessário um backend distribuído de rate limit; `ConcurrentHashMap` não sincroniza instâncias.

### 4.3 Responsividade: anexos e notificações assíncronas

#### Fluxo de anexos

A recepção do multipart e a gravação inicial do arquivo em staging ainda ocorrem durante a requisição. Após o commit da postagem, o processamento fora do caminho HTTP valida a assinatura/conteúdo do arquivo, move-o ao armazenamento final, persiste os metadados do anexo e atualiza o estado da postagem.

Com anexos, o endpoint multipart retorna `202 Accepted` e `statusAnexos=PENDENTE`. Consulte `GET /postagens/{id}` para acompanhar `PENDENTE`, `PROCESSANDO`, `CONCLUIDO` ou `FALHOU`. Sem anexos, a criação continua retornando `201 Created` e `SEM_ANEXOS`. Se o processamento falhar, arquivos temporários/finais são removidos quando possível e a falha fica observável no estado/log.

`ProcessamentoAnexoPostagemService` usa `@Async`; o agendamento ocorre depois do commit para que o worker não tente buscar uma postagem ainda não confirmada. O uso de um serviço transacional separado persiste os estados e metadados no contexto apropriado.

#### Executor e notificações

`AsyncConfig` implementa `AsyncConfigurer` e adapta `Executors.newVirtualThreadPerTaskExecutor()` como `AsyncTaskExecutor`. O executor é encerrado no shutdown da aplicação. O `AsyncUncaughtExceptionHandler` registra exceções de métodos `@Async`.

Notificações de comentários e curtidas já são publicadas após o commit por handlers `@Async`/`@TransactionalEventListener`. A conclusão do processamento de anexos também dispara uma notificação pelo tópico `/topic/usuarios/{usuarioId}/notifications`. Os logs registram duração, thread e se a thread é virtual, tanto no processamento do anexo quanto no envio WebSocket.

#### Comparativo do caminho de resposta

| Antes do processamento assíncrono | Fluxo atual |
|---|---|
| A resposta esperava validação de conteúdo, armazenamento final e persistência dos anexos. | A requisição recebe o arquivo e grava-o no staging; depois do commit, responde `202` enquanto validação de assinatura, armazenamento final e metadados são processados em outra Virtual Thread. |
| O envio de notificações podia disputar tempo com a resposta HTTP. | Handlers de comentário/curtida e notificação de conclusão são executados com `@Async`. |

O ganho esperado é retirar as etapas pós-upload e a publicação de notificações do caminho crítico da resposta HTTP. **Não foi realizado benchmark comparativo com valores de latência**; portanto, não há tempos numéricos antes/depois a reportar. A suíte contém teste com `CountDownLatch` que verifica submissão sem bloqueio e execução em Virtual Thread, além de teste de integração que aguarda a conclusão do anexo. Os logs de duração permitem medir o processamento em execução, mas não constituem por si só um benchmark HTTP.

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
- [JWT](backend/src/main/java/com/ifsc/prosigaa/security/JwtService.java)
- [Rate limiting](backend/src/main/java/com/ifsc/prosigaa/config/RateLimitInterceptor.java)
- [Auditoria](backend/src/main/java/com/ifsc/prosigaa/config/LogAuditoriaInterceptor.java)
- [Virtual Threads](backend/src/main/java/com/ifsc/prosigaa/config/AsyncConfig.java)
- [Dockerfile](Dockerfile)
