# ProSIGAA — Backend

Backend REST do ProSIGAA, uma aplicação acadêmica para estudantes e professores compartilharem postagens relacionadas às fases e matérias, comentarem e curtirem conteúdos.

## Tecnologias

- Java 21
- Spring Boot 3.4.3
- Gradle Wrapper
- Spring Web (REST)
- Spring Data JPA / Hibernate
- Spring Security Crypto (BCrypt para hashes de senha)
- Spring Security (autorização por perfil) e JWT Bearer
- Spring Security OAuth2 Client (login Google)
- H2 (banco relacional em arquivo)
- springdoc-openapi / Swagger UI
- Spring WebSocket
- JUnit 5 e Spring Boot Test

## Pré-requisitos

- JDK 21 instalado e configurado em `JAVA_HOME`.
- Acesso à internet na primeira compilação para baixar dependências Gradle, caso ainda não estejam em cache.

## Executar

Na raiz do projeto:

```bash
./gradlew bootRun
```

No Windows:

```bat
gradlew.bat bootRun
```

## Executar com Docker (container único)

O deploy recomendado está no `Dockerfile` da raiz do repositório e sobe frontend + backend em um único container, ideal para Coolify.

Na raiz do projeto:

```bash
docker build -t prosigaa .
docker run --rm -p 3000:80 -v $(pwd)/backend/data:/app/data prosigaa
```

No modo container único, a API fica disponível via proxy em `/api`:

- `http://localhost:3000/api/swagger-ui.html`

A API fica em `http://localhost:8080`. A documentação interativa fica em `http://localhost:8080/swagger-ui.html` e o documento OpenAPI JSON em `http://localhost:8080/v3/api-docs`.

### Login com Google

Configure um cliente OAuth do tipo aplicação Web no Google Cloud. Para desenvolvimento local, use como URI de redirecionamento autorizada `http://localhost:8080/login/oauth2/code/google`. Defina as credenciais antes de iniciar o backend:

```bash
export SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_ID="seu-client-id"
export SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_SECRET="seu-client-secret"
```

O frontend inicia o fluxo em `/oauth2/authorization/google`. Após o login, o backend redireciona para `http://localhost:5173/oauth2/callback`; configure outro destino com `APP_OAUTH2_SUCCESS_URL` em produção. Somente contas Google com e-mail verificado nos domínios institucionais aceitos pela API podem entrar. Uma conta local com o mesmo e-mail é reutilizada, e uma conta nova é criada como aluno.

O backend devolve o JWT no fragmento da URL de callback (não nos parâmetros enviados ao servidor); o frontend o armazena para chamadas `Authorization: Bearer`. Configure uma chave própria com pelo menos 32 bytes em `JWT_SECRET` antes de produção. O valor padrão de desenvolvimento não deve ser usado em produção.

Login local: `POST /usuario/login` (compatível também com `/usuarios/login`). O cadastro público cria sempre um perfil `ALUNO`; `PROFESSOR` e `ADMIN` devem ser atribuídos por procedimento administrativo confiável.

Para criar/promover o administrador inicial, configure `APP_ADMIN_EMAIL` e `APP_ADMIN_PASSWORD` (mínimo oito caracteres) no ambiente do backend. Sem esses valores, nenhum usuário é promovido automaticamente. A senha é armazenada com BCrypt.

O banco de desenvolvimento é criado no diretório `data/` e mantém os dados entre reinicializações. O console H2 está disponível em `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:file:./data/prosigaa`, usuário `sa`, senha vazia). Não exponha o console H2 em produção.

### CORS por ambiente

As origens aceitas por CORS e WebSocket podem ser ajustadas via propriedade:

- `app.cors.allowed-origin-patterns`

Exemplo:

```bash
APP_CORS_ALLOWED_ORIGIN_PATTERNS="http://localhost:*,https://*.vercel.app,https://meu-frontend.com"
```

Valor padrão inclui localhost e domínios `*.vercel.app`; em produção ajuste para os domínios que você realmente usa.

Na primeira inicialização, o backend cadastra as cinco fases do currículo, suas matérias, os usuários de demonstração e exemplos de postagens e comentários. Esse conteúdo é persistido no H2; as postagens de exemplo só são inseridas quando ainda não há nenhuma postagem.

## Testes

```bash
./gradlew test
```

Os testes usam banco H2 em memória, isolado do banco local. O relatório fica em `build/reports/tests/test/index.html`.

## Principais endpoints

As rotas canônicas usam recursos no plural. A tabela completa, payloads e respostas estão em [`docs/API_REST.md`](docs/API_REST.md).

| Método | Caminho | Função |
|---|---|---|
| POST / GET | `/usuarios` | Cadastrar / listar dados resumidos de usuários |
| POST | `/usuarios/login` | Autenticar usuário |
| GET | `/usuario/eu` | Consultar identidade autenticada pelo token |
| GET / POST / PUT / DELETE | `/grupos` | Gerenciar grupos (ADMIN) |
| GET | `/auditoria` | Consultar trilha de acesso, com filtros (ADMIN) |
| GET / POST | `/fases` | Consultar / cadastrar fases |
| GET / POST | `/materias` | Consultar / cadastrar matérias |
| GET / POST | `/postagens` | Consultar / publicar postagens |
| GET / DELETE | `/postagens/{id}` | Consultar / excluir postagem |
| POST / DELETE | `/postagens/{id}/comentarios` e `/postagens/comentarios/{id}` | Comentar / excluir comentário |
| POST / DELETE | `/curtidas/postagens/{id}` | Curtir / remover curtida de postagem |
| POST / DELETE | `/curtidas/comentarios/{id}` | Curtir / remover curtida de comentário |

A interface Swagger está em `/swagger-ui.html`; o contrato OpenAPI JSON em `/v3/api-docs`.

## Exemplo de cadastro

```json
{
  "nome": "Maria da Silva",
  "email": "maria@ifsc.edu.br",
  "senha": "SenhaSegura123",
  "tipo": "ALUNO"
}
```

Use `POST /usuarios`. A senha deve possuir ao menos oito caracteres e é armazenada com BCrypt. Os tipos disponíveis estão no enum `TipoUsuario`.

## Arquitetura

A aplicação segue organização em camadas:

- **controller**: endpoints HTTP e conversão de requisições/respostas;
- **dto**: contratos de entrada e saída da API;
- **service**: regras de negócio e validações;
- **repository**: persistência com Spring Data JPA;
- **model**: entidades persistidas;
- **config**: configuração do Spring, dados iniciais e OpenAPI.

## Autorização e auditoria

O token local e o fluxo Google carregam `id`, `email` e `role` (`ROLE_ALUNO`, `ROLE_PROFESSOR` ou `ROLE_ADMIN`). Somente cadastro/login, OAuth, Swagger e consultas GET de postagem/fase/matéria são públicos. Alterações em fases e matérias exigem professor ou administrador; rotas `/grupos/**` e `/auditoria/**` exigem administrador. A API grava método, URI, IP, agente, status e identidade (ou `anonimo`) no H2, sem persistir credenciais nem cabeçalhos de autorização.

O Hibernate atualiza o esquema H2 com `ddl-auto=update`; as novas tabelas de grupos, associação e auditoria são criadas sem recriar as tabelas existentes. Senhas novas são armazenadas com BCrypt; credenciais legadas em texto puro são convertidas para BCrypt após o primeiro login válido. Para produção, configure segredo JWT/CORS próprios, não exponha o console H2 e considere banco gerenciado, migrações versionadas e paginação dos logs.

## Documentação da iteração

Ver [`docs/`](docs/): casos de uso, especificação REST, arquitetura, modelo relacional/ER, testes, [notificações WebSocket](docs/WEBSOCKET_NOTIFICACOES.md) e declaração de uso de IA.
