# templatePF-back

API de avaliações com Java 25, Spring Boot e Auth0. Usa H2 ou PostgreSQL.
Fluxo: `AvaliacaoController → AvaliacaoService → AvaliacaoRepository → banco de dados`.
O controller recebe as requisições e extrai o e-mail do token. O service verifica
o e-mail do avaliador, ordena a listagem e salva as novas avaliações.
O POST recebe a própria entidade `Avaliacao`, com validações nos campos de
entrada. `id`, `emailAvaliador` e `dataAvaliacao` são definidos pelo servidor.

## Executar localmente

A API roda em `http://localhost:8080`. Por padrão, o H2 grava as avaliações
em arquivo e mantém os dados entre reinícios.

### Com Docker Compose

Com o Docker Desktop aberto, execute na raiz do backend para subir a API
com H2 em arquivo.

```powershell
docker compose up --build
```

Para usar PostgreSQL, prepare o `.env` na raiz do backend.

```powershell
if (-not (Test-Path -LiteralPath .env)) {
    Copy-Item -LiteralPath .env.example -Destination .env
}
```

Preencha `POSTGRES_PASSWORD` no `.env` e suba a API com o banco.

```powershell
docker compose -f compose.yaml -f compose.postgres.yaml up --build
```

O Compose sobe o PostgreSQL e espera o banco responder antes de iniciar a API.
A conexão com o banco usa a rede interna do Docker. A API segue disponível
em `http://localhost:8080`.

Para parar o ambiente ou trocar de banco, execute na raiz do backend.

```powershell
docker compose down --remove-orphans
```

Depois, rode o comando do banco que quiser usar. Os volumes
`templatepf-back-local-data` e `templatepf-postgres-data` guardam os dados
de cada banco.

### Com Maven

Requisito: Java 25. O Maven Wrapper já está incluído.
O H2 cria o arquivo `data/avaliacoes.mv.db` na raiz do repositório.

Configure as variáveis no mesmo terminal em que iniciará o back:

```powershell
$env:AUTH0_DOMAIN = "seu-tenant.auth0.com"
$env:AUTH0_AUDIENCE = "https://templatepf-api"
.\mvnw.cmd spring-boot:run
```

No Linux/macOS, use `export NOME=valor` e `sh mvnw spring-boot:run`.
O domínio deve ser o valor do painel Auth0, sem `https://` nem `/` no final.
A audiência deve ser exatamente o Identifier da API criada no Auth0.

A aplicação inicia sem contactar o Auth0; autenticar exige a configuração real.
O Spring lê variáveis de ambiente, não lê arquivos `.env` automaticamente.

### Com Docker

Com o Docker Desktop aberto, execute na raiz do repositório pelo PowerShell.

```powershell
docker build -t templatepf-back:local .

docker run --rm --name templatepf-back-local `
  -p 127.0.0.1:8080:8080 `
  -e AUTH0_DOMAIN=dev-njq4mx4jrfzd2mcb.us.auth0.com `
  -e AUTH0_AUDIENCE=https://templatepf-api `
  --mount type=volume,source=templatepf-back-local-data,target=/var/lib/templatepf `
  templatepf-back:local
```

Use `Ctrl+C` para parar o contêiner. O volume `templatepf-back-local-data`
preserva o arquivo do H2 entre execuções.

### PostgreSQL com Maven ou Docker CLI

Ative o perfil `postgres` e configure o endereço JDBC e as credenciais de um
banco já criado. As configurações do Auth0 são as mesmas do H2.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'postgres'
$env:POSTGRES_URL = 'jdbc:postgresql://localhost:5432/templatepf'
$env:POSTGRES_USER = 'templatepf'
$env:POSTGRES_PASSWORD = 'sua-senha-local'
.\mvnw.cmd spring-boot:run
```

Se precisar iniciar um PostgreSQL local, use `POSTGRES_USER` e
`POSTGRES_PASSWORD` do exemplo acima para criar o contêiner antes de iniciar a API.

```powershell
docker run --detach --name templatepf-postgres-local `
  -p 127.0.0.1:5432:5432 `
  -e POSTGRES_DB=templatepf -e POSTGRES_USER -e POSTGRES_PASSWORD `
  --mount type=volume,source=templatepf-postgres-data,target=/var/lib/postgresql/data `
  postgres:17
```

Para rodar a API em Docker, coloque a configuração no `.env` local e passe
o arquivo com `--env-file .env`. O Docker Desktop usa `host.docker.internal`
para acessar o PostgreSQL publicado na porta `5432` do computador.

```dotenv
AUTH0_DOMAIN=dev-njq4mx4jrfzd2mcb.us.auth0.com
AUTH0_AUDIENCE=https://templatepf-api
SPRING_PROFILES_ACTIVE=postgres
POSTGRES_URL=jdbc:postgresql://host.docker.internal:5432/templatepf
POSTGRES_USER=templatepf
POSTGRES_PASSWORD=sua-senha-local
```

```powershell
docker run --rm --name templatepf-back-local `
  -p 127.0.0.1:8080:8080 --env-file .env templatepf-back:local
```

Para voltar ao H2, desative `SPRING_PROFILES_ACTIVE=postgres` e use o volume
do H2 ao rodar em Docker. Cada banco guarda seu próprio conjunto de avaliações.

Na VM, o contêiner lê `/etc/templatepf-back.env`. Para ativar o perfil no deploy,
configure as mesmas variáveis nesse arquivo e use um endereço de PostgreSQL
acessível pelo contêiner.

## Rotas

| Método | Rota | Papel | Resposta |
| --- | --- | --- | --- |
| GET | `/avaliacoes` | ADMIN ou USER | `200`, lista da mais recente para a mais antiga |
| POST | `/avaliacoes` | ADMIN | `201`, avaliação cadastrada |

As duas rotas exigem `Authorization: Bearer ACCESS_TOKEN`.
Ausência de token ou token inválido retorna `401`. Falta de permissão retorna
`403`. Cadastro com dados inválidos retorna `400`.

Corpo do cadastro:

```json
{
  "emailAvaliado": "pessoa@empresa.com",
  "comentarios": "Boa comunicação com a equipe.",
  "nota": 9
}
```

A nota é inteira, de 0 a 10. O e-mail é obrigatório, com até 254 caracteres.
Os comentários são obrigatórios, com até 2000 caracteres.
O servidor define `id`, `emailAvaliador` e `dataAvaliacao` (UTC).

Exemplo de resposta:

```json
{
  "id": 1,
  "emailAvaliador": "admin@empresa.com",
  "emailAvaliado": "pessoa@empresa.com",
  "comentarios": "Boa comunicação com a equipe.",
  "nota": 9,
  "dataAvaliacao": "2026-11-11T12:00:00Z"
}
```

## Configurar Auth0

1. Crie uma API no Auth0 com Identifier `https://templatepf-api` e assinatura RS256.
2. Crie os papéis `ADMIN` e `USER` e atribua-os aos usuários de teste.
3. Em **Actions → Triggers → Post Login**, crie uma Action com o código abaixo.
   Publique com **Deploy**, adicione ao fluxo e salve com **Apply**.

```javascript
exports.onExecutePostLogin = async (event, api) => {
  const namespace = 'https://templatepf.local';
  const roles = event.authorization?.roles || [];
  api.accessToken.setCustomClaim(`${namespace}/roles`, roles);
  api.idToken.setCustomClaim(`${namespace}/roles`, roles);
  if (event.user.email) {
    api.accessToken.setCustomClaim(`${namespace}/email`, event.user.email);
  }
};
```

O namespace identifica as claims e não precisa ser um site publicado.
O back verifica assinatura, emissor, audiência, expiração e papéis do access token.
Um token de ADMIN sem a claim de e-mail retorna `403` ao cadastrar.
Após alterar papéis ou a Action, saia e entre novamente no front.

Crie também uma aplicação **Single Page Application** para o front. Configure
callback, logout e Web Origins como `http://localhost:5173`. O client ID é usado
somente no front; não é necessário client secret.

Em **Applications → APIs → sua API → Settings → Application Access Policy**,
configure **User-Delegated Access** como **Per-app authorization** e salve.
Na aba **Application Access**, localize a aplicação do front, clique em **Edit**,
conceda **Grant Access** em **User-Delegated Access** e salve.

O login por Google pode criar um cadastro separado do login por e-mail e senha,
mesmo usando o mesmo e-mail. Atribua o papel ao cadastro da conexão usada no
login, por exemplo `google-oauth2`. Sem papel no token, o acesso retorna `403`.

### USER automático no token (opcional)

Para permitir que toda pessoa autenticada liste as avaliações, substitua a linha
que define `roles` na Action por:

```javascript
let roles = event.authorization?.roles || [];
if (roles.length === 0) {
  roles = ['USER'];
}
```

Publique novamente a Action e faça logout e login. Esse padrão inclui `USER`
nos tokens, sem gravar uma atribuição na aba **Roles** do painel. `ADMIN`
continua sendo atribuído manualmente. Use a Action original para atribuição
manual ou este trecho para leitura
disponível a qualquer pessoa autenticada.

Referências: [JWT no Spring Security](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
e [papéis nos tokens do Auth0](https://support.auth0.com/center/s/article/add-roles-and-permissions-to-the-id-token-using-actions).
Veja também [acesso de aplicações às APIs](https://auth0.com/docs/get-started/applications/application-access-to-apis-client-grants).

## Testar

```powershell
.\mvnw.cmd test
```

Os testes da API usam H2 em memória e JWTs assinados com chaves exclusivas de teste.
Não precisam de conta Auth0, não usam o banco local e não desativam a segurança.
Cobrem cadastro, listagem, permissões, validações, assinatura, emissor,
audiência, expiração e CORS. Um teste adicional reinicia a aplicação usando H2
em arquivo temporário para verificar a persistência dos dados.

Para conferir a persistência manualmente, cadastre pelo front, pare e reinicie
o back e atualize a lista. Os dados devem permanecer.

Por padrão, o CORS aceita `http://localhost:5173`. Para usar outra origem,
configure `APP_CORS_ALLOWED_ORIGINS`.
