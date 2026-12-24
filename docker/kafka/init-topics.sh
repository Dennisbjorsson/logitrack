#!/bin/sh
set -eu

for topic in \
    order-created order-assigned order-status-changed order-cancelled delivery-assigned \
    order-created.DLT order-assigned.DLT order-status-changed.DLT order-cancelled.DLT \
    order-created.tracking.DLT order-assigned.tracking.DLT \
    order-status-changed.tracking.DLT order-cancelled.tracking.DLT
do
    /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 \
        --create --if-not-exists --topic "$topic" --partitions 1 --replication-factor 1
done
