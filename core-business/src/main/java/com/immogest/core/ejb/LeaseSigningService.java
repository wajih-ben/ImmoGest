package com.immogest.core.ejb;

import com.immogest.core.audit.AuditInterceptor;
import com.immogest.core.dto.LeaseDto;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Candidature;
import com.immogest.core.integration.LeaseIntegrationClient;
import com.immogest.core.jms.BusinessEventPublisher;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.interceptor.Interceptors;
import jakarta.json.Json;
import jakarta.json.JsonReader;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceContext;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** F-11: activates a draft only after diagnostics and rent scheduling succeed. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@Interceptors(AuditInterceptor.class)
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class LeaseSigningService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private ManagerAccess managerAccess;

    @EJB
    private LeaseIntegrationClient integrations;

    @EJB
    private BusinessEventPublisher publisher;

    @EJB
    private TenantSignatureProofService signatureProof;

    public LeaseDto sign(long leaseId, int expectedVersion, String clerkJwt, String correlationId) {
        if (leaseId <= 0 || expectedVersion < 0 || clerkJwt == null || clerkJwt.isBlank()
                || clerkJwt.length() > 8192 || correlationId != null
                && (correlationId.length() > 128 || correlationId.contains("\r") || correlationId.contains("\n"))) {
            throw new IllegalArgumentException("Invalid lease signature request");
        }
        String principal = managerAccess.current().getKeycloakId();
        if (principal == null || !principal.equals(jwtSubject(clerkJwt))) {
            throw new SecurityException("JWT subject does not match the manager");
        }
        String correlation = correlationId == null || correlationId.isBlank()
                ? UUID.randomUUID().toString() : correlationId;

        List<Long> propertyIds = entityManager.createQuery(
                        "SELECT b.bien.id FROM Bail b WHERE b.id = :id", Long.class)
                .setParameter("id", leaseId).getResultList();
        if (propertyIds.isEmpty()) {
            throw new EntityNotFoundException("Lease not found");
        }
        Bien bien = entityManager.find(Bien.class, propertyIds.get(0), LockModeType.PESSIMISTIC_WRITE);
        if (bien == null) {
            throw new EntityNotFoundException("Property not found");
        }
        managerAccess.requireDirectPortfolio(bien);
        Bail lease = entityManager.find(Bail.class, leaseId, LockModeType.PESSIMISTIC_WRITE);
        if (lease == null || !Objects.equals(lease.getBien().getId(), bien.getId())) {
            throw new EntityNotFoundException("Lease not found for property");
        }
        if (!Objects.equals(lease.getVersion(), expectedVersion)) {
            throw new OptimisticLockException("Lease changed since it was loaded");
        }
        if (!"EN_ATTENTE_SIGNATURE".equals(lease.getStatut()) || !"RESERVE".equals(bien.getStatut())) {
            throw new IllegalStateException("Lease is not awaiting signature");
        }
        Candidature application = lease.getCandidature();
        if (application == null || !"RETENUE".equals(application.getStatut())
                || application.getDateLimiteSignature() == null
                || !application.getDateLimiteSignature().isAfter(LocalDateTime.now())
                || !Objects.equals(application.getCandidat().getId(), lease.getLocataire().getId())) {
            throw new IllegalStateException("Selected offer is no longer valid");
        }
        if (Boolean.TRUE.equals(lease.getLocataire().getBloqueImpayes())) {
            throw new IllegalStateException("Tenant is blocked for unpaid rent");
        }
        signatureProof.requireVerifiedProof(lease);

        integrations.requireEligible(bien.getId(), clerkJwt, correlation);
        integrations.createRentSchedule(lease, clerkJwt, correlation);
        lease.setStatut("ACTIF");
        application.setStatut("ACCEPTEE");
        bien.setStatut("LOUE");
        entityManager.flush();
        String eventId = UUID.nameUUIDFromBytes(("BailSigne:" + leaseId)
                .getBytes(StandardCharsets.UTF_8)).toString();
        publisher.publish("BailSigne", eventId, leaseId, Json.createObjectBuilder()
                .add("bailId", leaseId)
                .add("bienId", bien.getId())
                .add("locataireId", lease.getLocataire().getId())
                .add("proprietaireId", bien.getProprietaire().getId())
                .add("dateDebut", lease.getDateDebut().toString())
                .add("dateFin", lease.getDateFin().toString())
                .add("loyerMensuel", lease.getLoyerMensuel())
                .add("chargesMensuelles", lease.getChargesMensuelles())
                .build());
        return new LeaseDto(leaseId, lease.getReference(), bien.getId(), application.getId(),
                lease.getLocataire().getId(), lease.getDateDebut(), lease.getDateFin(),
                lease.getLoyerMensuel(), lease.getChargesMensuelles(), lease.getDepotGarantie(),
                lease.getIndiceRevision(), lease.getStatut());
    }

    private String jwtSubject(String jwt) {
        String[] parts = jwt.split("\\.");
        if (parts.length != 3) {
            throw new SecurityException("Invalid Clerk JWT");
        }
        try (JsonReader reader = Json.createReader(new StringReader(new String(
                Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)))) {
            return reader.readObject().getString("sub", "");
        } catch (RuntimeException invalid) {
            throw new SecurityException("Invalid Clerk JWT", invalid);
        }
    }
}
