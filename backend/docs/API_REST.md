# API REST — ProSIGAA

A especificação interativa está disponível em `/swagger-ui.html`; o documento OpenAPI JSON em `/v3/api-docs`.

## Convenções

- Base local padrão: `http://localhost:8080`.
- Requisições e respostas usam JSON, exceto o cadastro multipart de postagens com anexos e respostas `204 No Content`.
- Recursos canônicos no plural: `/usuarios`, `/postagens`, `/fases`, `/materias`, `/curtidas`.
- Identificadores de ações de escrita são enviados no corpo JSON, nunca em query string.
- `400`: entrada inválida/credenciais inválidas; `404`: recurso inexistente; `409`: conflito/integridade; `500`: erro inesperado.
- Respostas de criação usam `201 Created`; exclusões definitivas usam `204 No Content`.
- As exclusões de curtida retornam `200 OK` com uma mensagem; recebem `usuarioId` no corpo JSON.
- Os erros seguem o mesmo formato JSON, com `status`, `erro`, `mensagem` e `timestamp`. Exemplo de `404`:

```json
{
  "status": 404,
  "erro": "Not Found",
  "mensagem": "Postagem não encontrada.",
  "timestamp": "2026-11-07T21:00:00"
}
```

O Swagger documenta os códigos de sucesso e erro e associa as respostas de erro ao schema `ApiErrorDTO`.

## Endpoints

| Método | URI | Descrição | Sucesso |
|---|---|---|---|
| POST | `/usuarios` | Cadastrar usuário | 201 |
| GET | `/usuarios` | Listar dados públicos dos usuários | 200 |
| POST | `/usuarios/login` | Autenticar usuário | 200 |
| POST | `/usuario/cadastro` | Cadastrar usuário como aluno | 201 |
| GET | `/usuario/eu` | Obter o usuário do Bearer token | 200 |
| PATCH / PUT | `/usuarios/{id}/papel` | Alterar papel (`ALUNO`, `PROFESSOR`, `ADMIN`) (ADMIN) | 200 |
| GET | `/fases` | Listar fases e matérias | 200 |
| POST | `/fases` | Cadastrar fase | 201 |
| GET | `/materias?faseId={id}` | Listar/filtrar matérias | 200 |
| POST | `/materias` | Cadastrar matéria | 201 |
| GET | `/postagens?faseId={id}&materiaId={id}` | Listar/filtrar postagens | 200 |
| GET | `/postagens/{id}` | Consultar postagem | 200 |
| POST | `/postagens` | Publicar postagem | 201 |
| POST | `/postagens` (multipart/form-data) | Publicar postagem com anexos (processamento assíncrono em Virtual Threads) | 202 (com anexos) / 201 (sem anexos) |
| GET | `/postagens/anexos/{id}` | Visualizar imagem ou baixar PDF | 200 |
| DELETE | `/postagens/{id}` | Excluir postagem | 204 |
| POST | `/postagens/{id}/comentarios` | Comentar postagem | 201 |
| DELETE | `/postagens/comentarios/{comentarioId}` | Excluir comentário | 204 |
| GET | `/curtidas/postagens?usuarioId={id}` | Listar IDs das postagens curtidas pelo usuário | 200 |
| POST | `/curtidas/postagens/{postagemId}` | Curtir postagem | 201 |
| DELETE | `/curtidas/postagens/{postagemId}` | Remover curtida da postagem | 200 |
| POST | `/curtidas/comentarios/{comentarioId}` | Curtir comentário | 201 |
| DELETE | `/curtidas/comentarios/{comentarioId}` | Remover curtida do comentário | 200 |
| GET / POST / PUT / DELETE | `/grupos` e `/grupos/{id}` | Gerenciar grupos e membros (ADMIN) |
| GET | `/auditoria?usuario={texto}&endpoint={texto}&status={codigo}` | Consultar acessos (ADMIN) |

## Exemplos de payload

### Cadastro — `POST /usuarios`

```json
{
  "nome": "Maria Silva",
  "email": "maria@ifsc.edu.br",
  "senha": "SenhaSegura123",
  "tipo": "ALUNO"
}
```

Senha mínima de oito caracteres. A resposta não inclui senha nem hash.

### Login — `POST /usuarios/login`

```json
{ "email": "maria@ifsc.edu.br", "senha": "SenhaSegura123" }
```

O resultado contém os campos públicos do usuário e `token` (JWT) e `role` (por exemplo, `ROLE_ALUNO`). Envie o token nas chamadas protegidas:

```http
Authorization: Bearer <token>
```

O cadastro sempre atribui `ALUNO`, mesmo se o campo `tipo` do pedido indicar outro perfil.

### Publicar anonimamente — `POST /postagens`

O campo `anonima` é opcional e assume `false` quando omitido. Quando `true`, o nome público do autor é exibido como “Anônimo”.

```json
{
  "titulo": "Resumo de redes",
  "conteudo": "Material para revisão.",
  "tipo": "MATERIAL_ESTUDO",
  "usuarioId": 2,
  "faseId": 1,
  "materiaId": 3,
  "anonima": true
}
```

### Publicar com arquivos — `POST /postagens` (`multipart/form-data`)

Envie a parte `dados` como JSON e repita a parte `arquivos` para cada anexo. São aceitos PDF, PNG e JPG/JPEG, até 5 arquivos de 10 MB por publicação. Imagens podem ser visualizadas no navegador; PDFs são baixados. Os arquivos ficam em `backend/data/uploads` por padrão, configurável com `app.upload.dir` ou pela variável de ambiente `APP_UPLOAD_DIR`.

```text
dados: {"titulo":"Resumo de redes","conteudo":"Material para revisão.","tipo":"MATERIAL_ESTUDO","usuarioId":2,"faseId":1,"materiaId":3,"anonima":true}
arquivos: resumo.pdf
arquivos: diagrama.png
```

O DTO da postagem inclui a lista `anexos`, com nome, tipo, tamanho e URL. A API confere extensão e assinatura do conteúdo antes de salvar.

### Postagens curtidas — `GET /curtidas/postagens?usuarioId=2`

```json
[10, 14]
```

### Curtir — `POST /curtidas/postagens/10`

```json
{ "usuarioId": 2 }
```

### Descurtir — `DELETE /curtidas/postagens/10`

```json
{ "usuarioId": 2 }
```

### Comentar — `POST /postagens/10/comentarios`

```json
{ "conteudo": "Ótima explicação!", "usuarioId": 2 }
```

## Compatibilidade

As rotas existentes no plural continuam disponíveis; login/cadastro também aceitam os caminhos singulares `/usuario/login` e `/usuario/cadastro`. Nas operações autenticadas, a identidade do JWT é usada como autor, sem confiar no `usuarioId` recebido no corpo ou na URL.

## Segurança e limitações

A senha é armazenada com BCrypt. A autorização pública limita-se ao cadastro/login, OAuth, Swagger e consultas GET de postagem, fase e matéria. Criação/edição/exclusão de fase e matéria exige `PROFESSOR` ou `ADMIN`; `/grupos/**` e `/auditoria/**` exigem `ADMIN`; as demais operações exigem autenticação. Configure `JWT_SECRET` (mínimo 32 bytes) em produção e nunca registre nem compartilhe tokens.

### Limite de requisições

O backend utiliza **Bucket4j** (Token Bucket com reposição contínua `refillGreedy`) em dois níveis: um balde **global** (`500` req/min para proteger a carga total da API) e baldes por perfil/origem — login/cadastro por IP (`5` req/min), leituras GET por IP (`100` req/min) e escritas POST/PUT/PATCH/DELETE (`30` req/min) agrupadas pelo ID autenticado ou, sem identidade autenticada, pelo IP. Os valores podem ser ajustados em `app.rate-limit.global.requests-per-minute`, `app.rate-limit.auth.requests-per-minute`, `app.rate-limit.write.requests-per-minute` e `app.rate-limit.read.requests-per-minute`.

Ao exceder o limite, a API responde `429 Too Many Requests`, com corpo `{"erro":"Limite de requisições excedido"}` e headers `X-Rate-Limit-Remaining`, `X-Rate-Limit-Retry-After-Seconds`, `Retry-After` e `X-Rate-Limit-Scope` (`global`, `auth`, `write` ou `read`). Os baldes são mantidos em memória por instância (com limite de entradas para evitar vazamento de memória); reiniciar o processo os reinicia e instâncias diferentes não compartilham contadores.
