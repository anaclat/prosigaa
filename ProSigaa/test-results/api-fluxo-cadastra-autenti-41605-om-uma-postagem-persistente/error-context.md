# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: api-fluxo.spec.ts >> cadastra, autentica e interage com uma postagem persistente
- Location: e2e\api-fluxo.spec.ts:136:1

# Error details

```
Error: Configure APP_ADMIN_EMAIL e APP_ADMIN_PASSWORD para autenticar o ADMIN provisionado pelo backend.
```

# Test source

```ts
  40  |   tipo: string;
  41  |   token: string;
  42  |   role: string;
  43  | }
  44  | 
  45  | interface UsuarioAutenticado {
  46  |   usuario: UsuarioApi;
  47  |   headers: { Authorization: string };
  48  | }
  49  | 
  50  | interface ComentarioApi {
  51  |   conteudo: string;
  52  | }
  53  | 
  54  | interface PostagemApi {
  55  |   id: number;
  56  |   titulo: string;
  57  |   conteudo: string;
  58  |   tipo: string;
  59  |   fase: FaseApi;
  60  |   materia: MateriaApi;
  61  |   comentarios: ComentarioApi[];
  62  |   curtidas: number;
  63  | }
  64  | 
  65  | async function lerJson<T>(response: APIResponse): Promise<T> {
  66  |   return (await response.json()) as T;
  67  | }
  68  | 
  69  | async function autenticar(
  70  |   request: APIRequestContext,
  71  |   credenciais: Credenciais,
  72  |   tipoEsperado: 'ADMIN' | 'ALUNO',
  73  | ): Promise<UsuarioAutenticado> {
  74  |   const login = await request.post('usuario/login', { data: credenciais });
  75  |   expect(login.status()).toBe(200);
  76  | 
  77  |   const usuario = await lerJson<UsuarioApi>(login);
  78  |   expect(usuario.email).toBe(credenciais.email);
  79  |   expect(usuario.tipo).toBe(tipoEsperado);
  80  |   expect(usuario.role).toBe(`ROLE_${tipoEsperado}`);
  81  |   expect(usuario.token).toBeTruthy();
  82  | 
  83  |   return {
  84  |     usuario,
  85  |     headers: { Authorization: `Bearer ${usuario.token}` },
  86  |   };
  87  | }
  88  | 
  89  | async function obterOuCriarFase(
  90  |   request: APIRequestContext,
  91  |   headers: { Authorization: string },
  92  | ): Promise<FaseApi> {
  93  |   const consulta = await request.get('fases');
  94  |   expect(consulta.status()).toBe(200);
  95  | 
  96  |   const resultado = await lerJson<{ fases: FaseApi[] }>(consulta);
  97  |   const existente = resultado.fases.find(
  98  |     (fase) => fase.nome === dados.fase.nome && fase.numero === dados.fase.numero,
  99  |   );
  100 | 
  101 |   if (existente) {
  102 |     return existente;
  103 |   }
  104 | 
  105 |   const cadastro = await request.post('fases', { data: dados.fase, headers });
  106 |   expect(cadastro.status()).toBe(201);
  107 |   return lerJson<FaseApi>(cadastro);
  108 | }
  109 | 
  110 | async function obterOuCriarMateria(
  111 |   request: APIRequestContext,
  112 |   faseId: number,
  113 |   headers: { Authorization: string },
  114 | ): Promise<MateriaApi> {
  115 |   const consulta = await request.get('materias', { params: { faseId } });
  116 |   expect(consulta.status()).toBe(200);
  117 | 
  118 |   const materias = await lerJson<MateriaApi[]>(consulta);
  119 |   const existente = materias.find(
  120 |     (materia) =>
  121 |       materia.nome === dados.materia.nome && materia.codigo === dados.materia.codigo,
  122 |   );
  123 | 
  124 |   if (existente) {
  125 |     return existente;
  126 |   }
  127 | 
  128 |   const cadastro = await request.post('materias', {
  129 |     data: { ...dados.materia, faseId },
  130 |     headers,
  131 |   });
  132 |   expect(cadastro.status()).toBe(201);
  133 |   return lerJson<MateriaApi>(cadastro);
  134 | }
  135 | 
  136 | test('cadastra, autentica e interage com uma postagem persistente', async ({ request }) => {
  137 |   const adminEmail = process.env.APP_ADMIN_EMAIL?.trim().toLowerCase();
  138 |   const adminPassword = process.env.APP_ADMIN_PASSWORD;
  139 |   if (!adminEmail || !adminPassword) {
> 140 |     throw new Error(
      |           ^ Error: Configure APP_ADMIN_EMAIL e APP_ADMIN_PASSWORD para autenticar o ADMIN provisionado pelo backend.
  141 |       'Configure APP_ADMIN_EMAIL e APP_ADMIN_PASSWORD para autenticar o ADMIN provisionado pelo backend.',
  142 |     );
  143 |   }
  144 | 
  145 |   const admin = await autenticar(
  146 |     request,
  147 |     { email: adminEmail, senha: adminPassword },
  148 |     'ADMIN',
  149 |   );
  150 | 
  151 |   // Reutiliza a fase e matéria se o teste já tiver sido executado anteriormente.
  152 |   const fase = await obterOuCriarFase(request, admin.headers);
  153 |   const materia = await obterOuCriarMateria(request, fase.id, admin.headers);
  154 | 
  155 |   // Não remove dados no final. Em reexecuções, o cadastro duplicado é seguido de login.
  156 |   const cadastroUsuario = await request.post('usuarios', {
  157 |     data: dados.usuario,
  158 |   });
  159 |   expect([201, 409]).toContain(cadastroUsuario.status());
  160 | 
  161 |   const aluno = await autenticar(
  162 |     request,
  163 |     { email: dados.usuario.email, senha: dados.usuario.senha },
  164 |     'ALUNO',
  165 |   );
  166 | 
  167 |   const criacaoPostagem = await request.post('postagens', {
  168 |     data: {
  169 |       ...dados.postagem,
  170 |       usuarioId: aluno.usuario.id,
  171 |       faseId: fase.id,
  172 |       materiaId: materia.id,
  173 |     },
  174 |     headers: aluno.headers,
  175 |   });
  176 |   expect(criacaoPostagem.status()).toBe(201);
  177 | 
  178 |   const postagem = await lerJson<PostagemApi>(criacaoPostagem);
  179 |   expect(postagem.id).toBeGreaterThan(0);
  180 |   expect(postagem.titulo).toBe(dados.postagem.titulo);
  181 |   expect(postagem.fase.id).toBe(fase.id);
  182 |   expect(postagem.materia.id).toBe(materia.id);
  183 | 
  184 |   const criacaoComentario = await request.post(
  185 |     `postagens/${postagem.id}/comentario`,
  186 |     {
  187 |       data: {
  188 |         conteudo: dados.comentario,
  189 |         usuarioId: aluno.usuario.id,
  190 |       },
  191 |       headers: aluno.headers,
  192 |     },
  193 |   );
  194 |   expect(criacaoComentario.status()).toBe(201);
  195 | 
  196 |   const curtida = await request.post(`curtidas/postagens/${postagem.id}`, {
  197 |     data: { usuarioId: aluno.usuario.id },
  198 |     headers: aluno.headers,
  199 |   });
  200 |   expect(curtida.status()).toBe(201);
  201 | 
  202 |   // Lê a postagem novamente para confirmar que postagem, comentário e curtida persistiram.
  203 |   const consultaPostagem = await request.get(`postagens/${postagem.id}`);
  204 |   expect(consultaPostagem.status()).toBe(200);
  205 | 
  206 |   const postagemPersistida = await lerJson<PostagemApi>(consultaPostagem);
  207 |   expect(postagemPersistida.titulo).toBe(dados.postagem.titulo);
  208 |   expect(postagemPersistida.comentarios).toEqual(
  209 |     expect.arrayContaining([
  210 |       expect.objectContaining({ conteudo: dados.comentario }),
  211 |     ]),
  212 |   );
  213 |   expect(postagemPersistida.curtidas).toBeGreaterThanOrEqual(1);
  214 | });
  215 | 
```