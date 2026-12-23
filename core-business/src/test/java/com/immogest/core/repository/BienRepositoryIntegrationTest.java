package com.immogest.core.repository;

import com.immogest.core.entity.*;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class BienRepositoryIntegrationTest {
    @Test
    void criteriaSearchRunsAgainstExistingCoreSchema() {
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
            MetadataSources sources = new MetadataSources(registry);
            List.of(
                    Agence.class, Utilisateur.class, Proprietaire.class, MandatGestion.class,
                    TypeBien.class, Residence.class, Bien.class, Appartement.class,
                    Maison.class, LocalCommercial.class, DocumentBien.class, Candidat.class,
                    Visite.class, Candidature.class, Bail.class, EtatDesLieux.class,
                    LigneEtatLieux.class
            ).forEach(sources::addAnnotatedClass);
            try (SessionFactory factory = sources.buildMetadata().buildSessionFactory();
                 Session session = factory.openSession()) {
                session.setDefaultReadOnly(true);
                BienRepository repository = new BienRepository(session);
                BienSearchFilter filter = new BienSearchFilter(
                        "Meknes", "Hamria", "APPARTEMENT", new BigDecimal("20"),
                        new BigDecimal("200"), new BigDecimal("1000"), new BigDecimal("10000"),
                        "DISPONIBLE", 0, 20);
                BienPage result = repository.search(filter);
                assertEquals(0, result.page());
                assertTrue(result.items().size() <= 20);
                assertTrue(result.total() >= result.items().size());
            }
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}
