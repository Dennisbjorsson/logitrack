-- MySQL 8.4. Execute após fazer backup de servico_entregas.eventos_outbox.
ALTER TABLE `servico_entregas`.`eventos_outbox`
    MODIFY COLUMN `payload` TEXT
        CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL;
