package com.immogest.core.entity;

import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.SessionFactory;
import org.hibernate.mapping.PersistentClass;
import org.hibernate.boot.spi.MetadataImplementor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class EntityMappingTest {

    @Test
    void allE1EntitiesHaveValidHibernateMappings() {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.hbm2ddl.auto", "none")
                .build();

        try {
            MetadataImplementor metadata = (MetadataImplementor) sources(registry).buildMetadata();
            metadata.validate();
            assertEquals(17, metadata.getEntityBindings().size());
            PersistentClass bien = metadata.getEntityBinding(Bien.class.getName());
            assertNotNull(bien);
            assertEquals("bien", bien.getTable().getName());
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    void existingCoreDatabaseMatchesEntityMappings() {
        String url = System.getenv("NEON_CORE_DB_URL");
        String user = System.getenv("NEON_CORE_DB_USER");
        String password = System.getenv("NEON_CORE_DB_PASSWORD");
        assumeTrue(url != null && !url.isBlank() && user != null && !user.isBlank()
                && password != null && !password.isBlank(), "Core database credentials are not configured");

        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.connection.driver_class", "org.postgresql.Driver")
                .applySetting("hibernate.connection.url", url)
                .applySetting("hibernate.connection.username", user)
                .applySetting("hibernate.connection.password", password)
                .applySetting("hibernate.type.json_format_mapper", "jackson")
                .applySetting("hibernate.hbm2ddl.auto", "validate")
                .build();

        try {
            MetadataImplementor metadata = (MetadataImplementor) sources(registry).buildMetadata();
            try (SessionFactory ignored = metadata.buildSessionFactory()) {
                // Building the factory validates all mapped tables and columns, without changing them.
            }
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    private MetadataSources sources(StandardServiceRegistry registry) {
        MetadataSources sources = new MetadataSources(registry);
        List.of(
                Agence.class, Utilisateur.class, Proprietaire.class, MandatGestion.class,
                TypeBien.class, Residence.class, Bien.class, Appartement.class,
                Maison.class, LocalCommercial.class, DocumentBien.class, Candidat.class,
                Visite.class, Candidature.class, Bail.class, EtatDesLieux.class,
                LigneEtatLieux.class
        ).forEach(sources::addAnnotatedClass);
        return sources;
    }
}
