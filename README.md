# templatePF-back

API de avaliações com Java 25, Spring Boot, H2 e Auth0.
Fluxo: `AvaliacaoController → AvaliacaoService → AvaliacaoRepository → H2`.
O controller recebe as requisições e extrai o e-mail do token. O service verifica
o e-mail do avaliador, ordena a listagem e salva as novas avaliações.
O POST recebe a própria entidade `Avaliacao`, com validações nos campos de
entrada. `id`, `emailAvaliador` e `dataAvaliacao` são definidos pelo servidor.

## Executar localmente

Requisito: Java 25. O Maven Wrapper já está incluído.

Configure as variáveis no mesmo terminal em que iniciará o back:

```powershell
$env:AUTH0_DOMAIN = "seu-tenant.auth0.com"
$env:AUTH0_AUDIENCE = "https://templatepf-api"
.\mvnw.cmd spring-boot:run
```

No Linux/macOS, use `export NOME=valor` e `sh mvnw spring-boot:run`.
O domínio deve ser o valor do painel Auth0, sem `https://` nem `/` no final.
A audiência deve ser exatamente o Identifier da API criada no Auth0.

A API roda em `http://localhost:8080`. O banco é criado automaticamente em
`data/avaliacoes.mv.db` e mantém os dados entre reinícios. Não exige Docker.
A aplicação inicia sem contactar o Auth0; autenticar exige a configuração real.
O Spring lê variáveis de ambiente, não lê arquivos `.env` automaticamente.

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

O CORS permite somente `http://localhost:5173`. Este projeto está preparado para
uso local; deploy, PostgreSQL e GitHub Actions serão tratados depois.
