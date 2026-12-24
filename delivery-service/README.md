# Serviço de entregas

Seleciona entregadores, acompanha a confirmação da atribuição e envia notificações. Usa Java 21, Spring Boot, Spring Security, MySQL no banco `servico_entregas`, Apache Kafka e o SDK da AWS para SQS.

Porta local: `8084`.

## Endpoints

| Método e rota | Finalidade |
| --- | --- |
| `GET /deliveries` | Listar as entregas visíveis ao usuário |
| `GET /deliveries/{orderId}` | Consultar a entrega de um pedido |
| `GET /actuator/health` | Consultar a saúde do serviço |

## Integrações

Consulta entregadores no User, troca eventos de pedido com o Order pelo Kafka e publica notificações na fila `delivery-notifications` do LocalStack. A publicação usa Transactional Outbox. Veja a [migração para bancos existentes](../README.md#migração-do-delivery).

## Testes

Com Java 21, execute `./mvnw -B test` neste diretório. No Windows, use `.\mvnw.cmd -B test`.
