# API de eventos

API Spring Boot com PostgreSQL e autenticação Auth0. A lista é compartilhada entre os usuários do projeto.

## Rodar localmente

Copie `.env.example` para `.env`, preencha `POSTGRES_PASSWORD` e confira os valores de `AUTH0_DOMAIN` e `AUTH0_AUDIENCE`.

```sh
docker compose up --build -d
```

A API escuta em `http://127.0.0.1:8080`. O volume `templatepf-postgres-data` guarda os dados entre reinícios. Todos os endpoints exigem `Authorization: Bearer <access-token>`.

| Método | Rota | Resultado |
| --- | --- | --- |
| GET | `/evento` | Lista os eventos mais recentes primeiro |
| POST | `/evento` | Cria um evento e devolve `201` |
| DELETE | `/evento?id=42` | Exclui o evento e devolve `204` ou `404` |

```json
{
  "titulo": "Apresentação do projeto",
  "descricao": "Demonstração do sistema de eventos.",
  "data": "2026-12-18",
  "local": "Sala 101"
}
```

A data usa o formato `AAAA-MM-DD`. A resposta inclui `id` e `emailCriador`, o e-mail do organizador extraído da claim `https://templatepf.local/email` do token. Todos os usuários autenticados com essa claim podem criar, listar e excluir eventos.

O Flyway atualiza o esquema do PostgreSQL na inicialização. Os registros da versão de tarefas são preservados e podem ter data e local ausentes.

## Auth0

A API usa a audiência configurada em `AUTH0_AUDIENCE` e valida assinatura, emissor e validade do token. Autorize o acesso delegado da SPA à API. No gatilho **Post Login**, use uma Action publicada que execute:

```js
exports.onExecutePostLogin = async (event, api) => {
  if (event.user.email) {
    api.accessToken.setCustomClaim('https://templatepf.local/email', event.user.email);
  }
};
```

## Deploy

O GitHub Actions testa a imagem, publica no Docker Hub e envia o digest à VM AWS nas versões da branch `main`. A etapa SSH usa as variáveis `AWS_VM_HOST` e `AWS_VM_SSH_KNOWN_HOSTS` e o secret `AWS_VM_SSH_KEY`. As credenciais do Docker Hub usam `DOCKERHUB_USERNAME`, `DOCKERHUB_PUSH_TOKEN` e `DOCKERHUB_PULL_TOKEN`.

Em uma instância Ubuntu, `deploy/bootstrap-vm.sh` instala o Caddy e o Docker, provisiona o PostgreSQL com volume persistente e configura a chave pública de deploy. A máquina precisa receber tráfego na porta escolhida para a API e aceitar SSH a partir do runner de deploy.

```sh
sudo bash deploy/bootstrap-vm.sh API_HOST FRONT_ORIGIN AUTH0_DOMAIN DEPLOY_PUBLIC_KEY_FILE DOCKERHUB_USERNAME
```

Em `API_HOST`, use `http://HOST` para servir HTTP na porta 80 ou um nome de domínio para o HTTPS automático do Caddy. A aplicação escuta na interface local e o banco é acessível pela rede Docker da aplicação.

## Prova

Desenvolver um sistema de gerenciamento de eventos.



Descrição: Um sistema onde os usuários podem criar e gerenciar tarefas de um projeto.
Rotas:
POST /evento: Cria um novo evento com os dados: título, descrição, data do evento, local do e e-mail do organizador do evento.
DELETE /evento: Deleta um evento
GET /evento: Lista todas os eventos.


Todas as requisições nessa aplicação devem ser autenticadas usando o Auth0. 
Usar um banco de dados Postgres.


Além das rotas, desenvolver também um front com as funcionalidades de criar, deletar e listar os eventos. 



Por último, fazer deploy da aplicação do Back-End na sua máquina da AWS e o front na Vercel com o proxy para a chamada do back. 



Avaliação:

Back-End (2 pontos)
Front-End (2 pontos)
Autenticação. (2 pontos)
Deploy na AWS. (2 pontos)
Deploy na Vercel. (2 pontos)


Enviar os links para os repositórios dos projetos e o link para a aplicação no vercel.
