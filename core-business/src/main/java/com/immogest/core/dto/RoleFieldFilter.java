package com.immogest.core.dto;

import java.util.Locale;
import java.util.Set;

/**
 * S-08 : filtrage des champs sensibles selon le role dans les reponses.
 *
 * <p>Les services restent gardes par @RolesAllowed ; ce filtre est la
 * deuxieme barriere, au niveau du DTO renvoye. Exemple du cahier des
 * charges : un proprietaire ne recoit jamais les pieces ni les revenus
 * des candidats. Un role absent ou inconnu recoit la vue la plus
 * restrictive (fail-closed, coherent avec S-02).</p>
 */
public final class RoleFieldFilter {

    private static final Set<String> INCOME_READERS = Set.of("ADMIN", "GESTIONNAIRE", "LOCATAIRE");
    private static final Set<String> FULL_READERS = Set.of("ADMIN", "GESTIONNAIRE");

    private RoleFieldFilter() {
    }

    /** Revenus du foyer : candidat lui-meme, gestionnaire et admin uniquement. */
    public static ApplicationDto applicationForRole(ApplicationDto dto, String role) {
        if (dto == null || INCOME_READERS.contains(normalize(role))) {
            return dto;
        }
        return new ApplicationDto(dto.id(), dto.bienId(), dto.candidatId(),
                null, dto.aGarant(), dto.statut());
    }

    /** IBAN et coordonnees du proprietaire : gestionnaire/admin ; comptable : IBAN seul. */
    public static OwnerMandateDetailsDto ownerMandateForRole(OwnerMandateDetailsDto dto, String role) {
        if (dto == null || FULL_READERS.contains(normalize(role))) {
            return dto;
        }
        String normalized = normalize(role);
        boolean comptable = "COMPTABLE".equals(normalized);
        boolean proprietaire = "PROPRIETAIRE".equals(normalized);
        return new OwnerMandateDetailsDto(dto.ownerId(), dto.mandateId(),
                dto.nom(), dto.prenom(),
                proprietaire ? dto.email() : null,
                proprietaire ? dto.telephone() : null,
                comptable ? dto.iban() : null,
                proprietaire ? dto.adresse() : null,
                dto.mandatReference(),
                (comptable || proprietaire) ? dto.tauxHonoraires() : null,
                dto.dateDebut(), dto.dateFin(), dto.statut());
    }

    /** Identifiants internes et adresse exacte du bien : gestionnaire/admin. */
    public static BienDetailsDto bienDetailsForRole(BienDetailsDto dto, String role) {
        if (dto == null || FULL_READERS.contains(normalize(role))) {
            return dto;
        }
        boolean proprietaire = "PROPRIETAIRE".equals(normalize(role));
        return new BienDetailsDto(dto.id(), dto.reference(), dto.type(),
                proprietaire ? dto.proprietaireId() : null,
                null,
                dto.typeBienId(),
                proprietaire ? dto.residenceId() : null,
                proprietaire ? dto.rue() : null,
                dto.ville(), dto.quartier(),
                proprietaire ? dto.codePostal() : null,
                dto.surface(), dto.nbPieces(), dto.loyerBase(), dto.charges(),
                dto.statut(), null,
                dto.etage(), dto.ascenseur(), dto.balcon(), dto.surfaceJardin(),
                dto.garage(), dto.activiteAutorisee(), dto.vitrine());
    }

    private static String normalize(String role) {
        return role == null ? "" : role.trim().toUpperCase(Locale.ROOT);
    }
}
