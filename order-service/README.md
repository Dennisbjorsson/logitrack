# Serviço de pedidos

Cria, consulta, atualiza e cancela pedidos. Também confirma a atribuição de entregadores. Usa Java 21, Spring Boot, Spring Security, MySQL no banco `logitrack_pedidos` e Apache Kafka.

Porta local: `8083`.

## Endpoints

| Método e rota | Finalidade |
| --- | --- |
| `POST /orders` | Criar um pedido |
| `GET /orders`, `GET /orders/{id}` | Consultar pedidos |
| `PATCH /orders/{id}/status` | Atualizar o status |
| `DELETE /orders/{id}` | Cancelar o pedido |
| `GET /actuator/health` | Consultar a saúde do serviço |

## Integrações

Consome seleções de entregadores do Delivery e publica eventos de pedido no Kafka com Transactional Outbox. Valida os JWT com as chaves do Auth.

## Testes

Com Java 21, execute `./mvnw -B test` neste diretório. No Windows, use `.\mvnw.cmd -B test`.
