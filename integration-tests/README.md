# Testes de integração

A suíte verifica autenticação, permissões, criação de pedidos, atribuição, entrega, rastreamento, notificações SQS e cancelamento.

## Pré-requisitos

- JDK 21 e Maven ou um Wrapper Maven do projeto.
- Ambiente iniciado pelo [Docker Compose](../README.md#docker-compose), com os cinco microsserviços saudáveis e o LocalStack em execução.
- Conta administradora autorizada no ambiente de teste.

## Configuração

Defina `LOGITRACK_ADMIN_EMAIL` e `LOGITRACK_ADMIN_PASSWORD` no terminal, sem imprimir os valores. Se o ambiente atribuir a entrega a uma conta já existente, informe o e-mail e a senha autorizados dessa conta em `LOGITRACK_IT_DELIVERER_EMAIL` e `LOGITRACK_IT_DELIVERER_PASSWORD`.

## Execução

Na raiz do projeto:

```sh
mvn -B -f integration-tests/pom.xml -P integration verify
```

Com o Wrapper no Windows:

```powershell
.\auth-service\mvnw.cmd -B -f integration-tests/pom.xml -P integration verify
```

No Linux ou macOS, substitua `mvn` por `./auth-service/mvnw`. Os relatórios ficam em `integration-tests/target/failsafe-reports/`.
