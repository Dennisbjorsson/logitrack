#!/bin/bash
# A imagem oficial executa ou carrega este arquivo durante o primeiro boot.
(
    set -eu

    for password in "$MYSQL_USERS_PASSWORD" "$MYSQL_ORDERS_PASSWORD" "$MYSQL_DELIVERIES_PASSWORD"; do
        if [[ ! "$password" =~ ^[A-Za-z0-9_-]+$ ]]; then
            echo 'Use somente letras ASCII, numeros, hifen e sublinhado nas senhas das aplicacoes MySQL.' >&2
            exit 1
        fi
    done

    if [[ "$MYSQL_USERS_PASSWORD" == "$MYSQL_ORDERS_PASSWORD" ||
          "$MYSQL_USERS_PASSWORD" == "$MYSQL_DELIVERIES_PASSWORD" ||
          "$MYSQL_ORDERS_PASSWORD" == "$MYSQL_DELIVERIES_PASSWORD" ]]; then
        echo 'Configure senhas diferentes para as tres contas de aplicacao MySQL.' >&2
        exit 1
    fi

    MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --protocol=socket --user=root <<SQL
CREATE DATABASE IF NOT EXISTS logitrack_users CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS logitrack_pedidos CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS servico_entregas CHARACTER SET utf8mb4;

CREATE USER IF NOT EXISTS 'logitrack_users_app'@'%' IDENTIFIED BY '${MYSQL_USERS_PASSWORD}';
CREATE USER IF NOT EXISTS 'logitrack_orders_app'@'%' IDENTIFIED BY '${MYSQL_ORDERS_PASSWORD}';
CREATE USER IF NOT EXISTS 'logitrack_deliveries_app'@'%' IDENTIFIED BY '${MYSQL_DELIVERIES_PASSWORD}';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
    ON \`logitrack\_users\`.* TO 'logitrack_users_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
    ON \`logitrack\_pedidos\`.* TO 'logitrack_orders_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
    ON \`servico\_entregas\`.* TO 'logitrack_deliveries_app'@'%';
SQL
)
