# gerenciamento-adocoes-api-restassured

Testes funcionais da [API de Gerenciamento de Adoções](https://github.com/giduol/gerenciamento-adocoes-api-k6) com [Rest Assured](https://rest-assured.io/), JUnit 5 e AssertJ.

## Pré-requisitos

- Java 21 ou superior e Maven
- A API rodando localmente, com o banco local (veja o README da API):

  ```powershell
  docker compose up -d db
  mvn spring-boot:run
  ```

- Um usuário para login. O padrão é `admin`/`admin`.

> **Não rode contra produção.** Os testes criam e excluem registros. Por isso eles recusam qualquer `BASE_URL` que não seja local, a não ser que você passe `-DallowRemote=true`.

## Execução

| Comando | O que faz |
|---|---|
| `mvn test` | Roda todos os testes contra `http://localhost:8080` |
| `mvn test -Dtest=OngTest` | Roda uma classe |
| `mvn test -Dtest="AdocaoTest$Documento"` | Roda um grupo `@Nested` |
| `mvn test -DbaseUrl=http://localhost:9090` | Usa outro endereço |

O resultado fica em `target/surefire-reports`. Quando uma validação falha, o Rest Assured imprime a requisição e a resposta completas no console.

## Configuração

Cada valor pode vir de uma propriedade (`-Dnome=valor`) ou de uma variável de ambiente.

| Propriedade    | Variável       | Padrão                  |
|----------------|----------------|-------------------------|
| `baseUrl`      | `BASE_URL`     | `http://localhost:8080` |
| `apiUsername`  | `API_USERNAME` | `admin`                 |
| `apiPassword`  | `API_PASSWORD` | `admin`                 |
| `allowRemote`  | `ALLOW_REMOTE` | `false`                 |

## Estrutura

```
src/test/
├── java/io/github/go/adocoes/
│   ├── support/
│   │   ├── Config.java        # endereço, credenciais e trava de alvo local
│   │   ├── Sessao.java        # login, sessão por cookie e token CSRF
│   │   ├── SessaoFilter.java  # filtro do Rest Assured que guarda cookies e envia o X-XSRF-TOKEN
│   │   ├── Dados.java         # payloads com nome/CPF/CNPJ/e-mail únicos, PDF e PNG de teste
│   │   ├── Massa.java         # cria massa de dados e exclui tudo ao fim de cada teste
│   │   └── TesteApi.java      # base dos testes
│   └── testes/
│       ├── AutenticacaoTest.java
│       ├── CadastroBasicoTest.java  # cenários comuns a ONG, animal e adotante
│       ├── OngTest.java
│       ├── AnimalTest.java
│       ├── AdotanteTest.java
│       ├── PaginacaoTest.java
│       ├── AdocaoTest.java          # inclui upload e download do PDF
│       └── AcompanhamentoTest.java  # inclui upload e download de fotos e vídeos
└── resources/schemas/         # JSON Schemas dos contratos de resposta
```

## Como funciona

**Autenticação.** A API usa sessão por cookie (`JSESSIONID`) e proteção CSRF: toda requisição de escrita precisa do cabeçalho `X-XSRF-TOKEN` com o valor do cookie `XSRF-TOKEN`. A `Sessao` busca o token em `GET /auth/csrf`, faz `POST /auth/login` e renova o token. O `SessaoFilter` faz o papel do navegador: guarda os cookies e envia o cabeçalho em todas as requisições. Os testes compartilham uma única sessão autenticada.

**Massa de dados.** Cada teste cria os próprios registros, com nomes iniciados por `RA `, e a extensão `Massa` exclui tudo depois do teste, na ordem inversa (a adoção antes da ONG, do animal e do adotante). Assim os testes não dependem de dados pré-existentes nem uns dos outros.

**Contratos.** As respostas principais e os dois formatos de erro (`StandardError` e `ValidationError`) são validados com JSON Schema (draft-04, a versão suportada pelo `json-schema-validator` do Rest Assured).

## O que é testado

| Área | Cenários |
|---|---|
| Autenticação | CSRF público, login válido e inválido, campos em branco, login e escrita sem CSRF (403), rotas protegidas sem sessão (401), `/auth/me`, logout |
| ONGs, animais, adotantes | CRUD completo, nome duplicado ao criar e ao atualizar, campos obrigatórios, 404 em id inexistente, exclusão bloqueada por adoção vinculada |
| Paginação | array sem parâmetros, formato da página, tamanho e página padrão, ordenação por id, páginas sem repetição, página além do fim, limites de `page` e `size` |
| Adoções | criação com todos os status, campos obrigatórios, referências inexistentes, atualização, exclusão em cascata dos acompanhamentos, upload/download/substituição do PDF e validações do arquivo |
| Acompanhamentos | períodos válidos e inválidos, regras de negócio (devolvido/não encontrado), limite de observação, listagem por adoção e por CPF, upload/download de mídia, tipos e quantidade de arquivos |

## Observações

- Se a execução for interrompida no meio, registros com nome iniciado por `RA ` podem ficar no banco. Exclua pela API ou recrie o banco local.
- Os testes de validação de campos obrigatórios conferem só o status 400: essas validações são do Bean Validation e a API não padroniza o corpo desse erro.
