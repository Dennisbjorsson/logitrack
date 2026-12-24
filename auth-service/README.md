# Serviço de autenticação

Valida credenciais com o serviço de usuários, emite JWT RS256 e publica as chaves usadas para verificar a assinatura. Usa Java 21, Spring Boot e Spring Security.

Porta local: `8081`.

## Endpoints

| Método e rota | Finalidade |
| --- | --- |
| `POST /auth/login` | Autenticar e emitir um JWT |
| `GET /.well-known/jwks.json` | Publicar as chaves públicas |
| `GET /actuator/health` | Consultar a saúde do serviço |

## Integrações

Consulta `POST /internal/users/authenticate` no serviço de usuários com um token interno. As chaves RSA ficam no volume `jwt-keys` do Compose.

## Testes

Com Java 21, execute `./mvnw -B test` neste diretório. No Windows, use `.\mvnw.cmd -B test`.
