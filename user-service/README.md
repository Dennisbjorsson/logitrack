# Serviço de usuários

Cadastra clientes, gerencia perfis e valida credenciais para o serviço de autenticação. Usa Java 21, Spring Boot, Spring Security, BCrypt e MySQL no banco `logitrack_users`.

Porta local: `8082`.

## Endpoints

| Método e rota | Finalidade |
| --- | --- |
| `POST /users/register` | Cadastrar um cliente |
| `GET /users/me` | Consultar o próprio perfil |
| `GET /users`, `GET /users/{id}` | Consultar usuários como administrador |
| `PATCH /users/{id}/role` | Alterar o perfil de acesso |
| `DELETE /users/{id}` | Desativar uma conta |
| `GET /actuator/health` | Consultar a saúde do serviço |

## Integrações

Atende o Auth em `POST /internal/users/authenticate` e o Delivery em `GET /internal/users/deliverers`. Cada rota usa um token interno distinto.

## Testes

Com Java 21, execute `./mvnw -B test` neste diretório. No Windows, use `.\mvnw.cmd -B test`.
