# Serviço de rastreamento

Registra os eventos de cada pedido e oferece uma consulta ao histórico. Usa Java 21, Spring Boot, Spring Security, Apache Kafka e MongoDB no banco `logitrack_tracking`.

Porta local: `8085`.

## Endpoints

| Método e rota | Finalidade |
| --- | --- |
| `GET /tracking/{orderId}` | Consultar o histórico de um pedido |
| `GET /actuator/health` | Consultar a saúde do serviço |

## Integrações

Consome eventos do Order pelo Kafka e valida os JWT com as chaves do Auth.

## Testes

Com Java 21, execute `./mvnw -B test` neste diretório. No Windows, use `.\mvnw.cmd -B test`.
