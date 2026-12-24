# LogiTrack

O LogiTrack acompanha pedidos desde a criação até a entrega ou o cancelamento. É uma aplicação de logística com cinco microsserviços.

## Funcionalidades

- Cadastro, login e controle de acesso por perfil com JWT RS256.
- Criação e cancelamento de pedidos.
- Atribuição automática de entregadores e atualização de status.
- Histórico de rastreamento e notificações de atribuição.

## Tecnologias

Java 21, Spring Boot, Spring Security, Maven, MySQL, MongoDB, Apache Kafka, LocalStack, Docker Compose, Swagger, JUnit e Mockito.

## Microsserviços

| Serviço | Responsabilidade | Porta | Endpoints principais | Swagger |
| --- | --- | ---: | --- | --- |
| [Auth](auth-service/README.md) | Emite JWT e publica as chaves públicas | 8081 | `POST /auth/login`, `GET /.well-known/jwks.json` | [Abrir](http://localhost:8081/swagger-ui.html) |
| [User](user-service/README.md) | Gerencia usuários no MySQL | 8082 | `POST /users/register`, `GET /users/me`, `GET /users` | [Abrir](http://localhost:8082/swagger-ui.html) |
| [Order](order-service/README.md) | Gerencia pedidos no MySQL | 8083 | `POST /orders`, `GET /orders/{id}`, `PATCH /orders/{id}/status`, `DELETE /orders/{id}` | [Abrir](http://localhost:8083/swagger-ui.html) |
| [Delivery](delivery-service/README.md) | Atribui entregadores e registra entregas no MySQL | 8084 | `GET /deliveries`, `GET /deliveries/{orderId}` | [Abrir](http://localhost:8084/swagger-ui.html) |
| [Tracking](tracking-service/README.md) | Mantém o histórico de pedidos no MongoDB | 8085 | `GET /tracking/{orderId}` | [Abrir](http://localhost:8085/swagger-ui.html) |

Os serviços usam REST para consultas e Kafka para eventos de pedidos. Order e Delivery usam Transactional Outbox para gravar as alterações e os eventos na mesma transação. O Delivery envia notificações para a fila `delivery-notifications` do LocalStack.

Todas as APIs oferecem `GET /actuator/health`. No Swagger, use **Authorize** para enviar o JWT nas rotas protegidas. A especificação OpenAPI está em `/v3/api-docs` na porta de cada serviço.

## Pré-requisitos

- Docker com contêineres Linux, Compose v2 e BuildKit.
- Portas 8081 a 8085 livres no host e espaço para imagens, cache e volumes.
- JDK 21 com `JAVA_HOME` configurado para rodar os testes no host.

## Variáveis de ambiente

Copie [`.env.example`](.env.example) para `.env` se o arquivo ainda não existir. Substitua os marcadores por valores locais. Use senhas próprias para os bancos e tokens diferentes para as integrações internas de Auth e Delivery. Mantenha o `.env` fora do Git.

O administrador inicial é opcional para o uso local. Para habilitá-lo, preencha `LOGITRACK_ADMIN_NAME`, `LOGITRACK_ADMIN_EMAIL` e `LOGITRACK_ADMIN_PASSWORD`.

## Docker Compose

Execute na raiz do projeto:

```sh
docker compose config --quiet
docker compose up -d --build
docker compose ps -a
```

Se todas as imagens estiverem disponíveis localmente, use `docker compose up -d --no-build --pull never`. Para parar o ambiente e preservar os contêineres e volumes, use `docker compose stop`.

### Certificado Maven

Se a rede usar inspeção HTTPS, salve o certificado público da CA confiável em `secrets/maven-ca.crt`. Use a configuração abaixo para que o build importe o certificado temporariamente e preserve a validação TLS.

```sh
docker compose -f docker-compose.yml -f docker-compose.ca.yml up -d --build
```

Para o Maven no Windows com a CA já confiável no sistema, use um terminal PowerShell dedicado aos testes:

```powershell
$env:MAVEN_OPTS = "$env:MAVEN_OPTS -Djavax.net.ssl.trustStoreType=Windows-ROOT -Djavax.net.ssl.trustStore=NONE"
```

### Migração do Delivery

Em bancos novos, o JPA cria `eventos_outbox.payload` como `TEXT`. Em um banco existente, confirme o tipo e a collation da coluna. Se ela ainda for `TINYTEXT` com `NOT NULL`, `utf8mb4` e `utf8mb4_0900_ai_ci`, aplique a [migração SQL](docker/mysql/migrations/V20261224_01__amplia_payload_outbox_delivery.sql). Se já for `TEXT`, pule a migração.

Mantenha o MySQL em execução, pare apenas o Delivery e salve um dump da tabela em um diretório de acesso restrito. Em um shell Bash, na raiz:

```bash
set -e
umask 077
mkdir -p secrets/backups
backup="secrets/backups/delivery-outbox-$(date +%Y%m%d-%H%M%S).sql"
docker compose stop delivery-service
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysqldump --protocol=SOCKET -uroot --single-transaction --no-tablespaces --set-gtid-purged=OFF --skip-add-drop-table --skip-add-locks --hex-blob --skip-extended-insert servico_entregas eventos_outbox' > "$backup"
test -s "$backup"
grep -q '^-- Dump completed on ' "$backup"
```

Confira a estrutura e a contagem de registros no dump antes de aplicar o SQL:

```bash
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --protocol=SOCKET -uroot' < docker/mysql/migrations/V20261224_01__amplia_payload_outbox_delivery.sql
```

Confirme que o tipo passou a `TEXT` e que a quantidade de registros foi preservada. Suba o Delivery com a imagem que contém o mapeamento atualizado.

## Testes

Execute `./mvnw -B test` no diretório de cada microsserviço. No Windows, use `.\mvnw.cmd -B test`. As suítes individuais podem rodar com os contêineres parados.

Para executar os testes de integração com o ambiente em execução, siga as [instruções da suíte](integration-tests/README.md).

Foram aprovados **140 testes**, sem falhas, erros ou testes ignorados.

| Suíte | Aprovados |
| --- | ---: |
| Auth | 17 |
| User | 41 |
| Order | 29 |
| Delivery | 23 |
| Tracking | 25 |
| Integração | 5 |
| Total | 140 |

## Limitações locais

- As APIs ficam no loopback. O tráfego REST interno e Kafka no Compose não usa TLS.
- O Kafka usa um único broker, com uma partição por tópico e fator de replicação 1.
- O LocalStack emula o SQS. A fila é temporária no ambiente local.
- O bootstrap dos bancos roda em volumes vazios. A migração de um banco existente é manual.
