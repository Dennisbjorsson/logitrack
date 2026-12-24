package com.logitrack.servico_entregas.entity;

import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.dialect.MySQLDialect;
import org.hibernate.mapping.Column;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class EventoOutboxMappingTest {
    @Test
    void mapeiaPayloadComoTextObrigatorioNoMysql() {
        var registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", MySQLDialect.class.getName())
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .build();
        try {
            var metadata = new MetadataSources(registry)
                    .addAnnotatedClass(EventoOutbox.class)
                    .buildMetadata();
            var property = metadata.getEntityBinding(EventoOutbox.class.getName()).getProperty("payload");
            var payload = (Column) property.getValue().getSelectables().getFirst();

            assertEquals("text", payload.getSqlType(metadata).toLowerCase(java.util.Locale.ROOT));
            assertFalse(payload.isNullable());
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}
