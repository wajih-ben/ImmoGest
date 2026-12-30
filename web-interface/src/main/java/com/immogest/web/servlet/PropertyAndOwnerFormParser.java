package com.immogest.web.servlet;

import com.immogest.core.dto.BienCreateRequest;
import com.immogest.core.dto.OwnerMandateCreateRequest;
import com.immogest.core.dto.MandateTermsRequest;
import com.immogest.web.support.FormInputs;
import jakarta.servlet.http.HttpServletRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Shared validation and DTO construction for F-02 owner/mandate forms and F-01 property forms.
 */
final class PropertyAndOwnerFormParser {

    static final Set<String> PROPERTY_SUBTYPES = Set.of("APPARTEMENT", "MAISON", "LOCAL");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private PropertyAndOwnerFormParser() {
    }

    static OwnerMandateCreateRequest parseOwnerMandate(HttpServletRequest req,
                                                       Map<String, String> values,
                                                       Map<String, String> errors) {
        String nom = capture(values, "nom", req.getParameter("nom"));
        String prenom = capture(values, "prenom", req.getParameter("prenom"));
        String email = capture(values, "email", req.getParameter("email"));
        String telephone = capture(values, "telephone", req.getParameter("telephone"));
        String iban = capture(values, "iban", req.getParameter("iban"));
        String adresse = capture(values, "adresse", req.getParameter("adresse"));

        String validNom = FormInputs.requiredText("nom", nom, 100, errors);
        String validPrenom = FormInputs.requiredText("prenom", prenom, 100, errors);
        String validEmail = FormInputs.requiredText("email", email, 150, errors);
        if (validEmail != null && !validEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            errors.put("email", "form.error.invalid_email");
        }
        String validTel = FormInputs.optionalText("telephone", telephone, 30, errors);
        String validIban = FormInputs.optionalText("iban", iban, 64, errors);
        String validAdresse = FormInputs.optionalText("adresse", adresse, 255, errors);
        MandateTermsRequest terms = parseMandateTerms(req, values, errors);

        if (!errors.isEmpty()) {
            return null;
        }
        return new OwnerMandateCreateRequest(
                validNom, validPrenom, validEmail, validTel, validIban, validAdresse,
                terms.reference(), terms.tauxHonoraires(), terms.dateDebut(), terms.dateFin()
        );
    }

    static MandateTermsRequest parseMandateTerms(HttpServletRequest req,
                                                Map<String, String> values,
                                                Map<String, String> errors) {
        String mandatRef = capture(values, "mandatReference", req.getParameter("mandatReference"));
        String tauxRaw = capture(values, "tauxHonoraires", req.getParameter("tauxHonoraires"));
        String dateDebutRaw = capture(values, "dateDebut", req.getParameter("dateDebut"));
        String dateFinRaw = capture(values, "dateFin", req.getParameter("dateFin"));
        String validMandatRef = FormInputs.requiredText("mandatReference", mandatRef, 50, errors);
        BigDecimal rate = FormInputs.decimal("tauxHonoraires", tauxRaw, true, false, 3, errors);
        if (rate != null && rate.compareTo(HUNDRED) > 0) {
            errors.put("tauxHonoraires", "owner.error.fee_range");
        }

        LocalDate dateDebut = FormInputs.localDate("dateDebut", dateDebutRaw, true, errors);
        LocalDate dateFin = FormInputs.localDate("dateFin", dateFinRaw, true, errors);
        if (dateDebut != null && dateFin != null && dateFin.isBefore(dateDebut)) {
            errors.put("dateFin", "owner.error.mandate_dates");
        }

        if (!errors.isEmpty()) {
            return null;
        }
        return new MandateTermsRequest(validMandatRef, rate, dateDebut, dateFin);
    }

    static BienCreateRequest parsePropertyCreate(HttpServletRequest req,
                                                 boolean atomicFirstProperty,
                                                 Map<String, String> values,
                                                 Map<String, String> errors) {
        String reference = capture(values, "reference", req.getParameter("reference"));
        String typeRaw = capture(values, "type", req.getParameter("type"));
        String ownerIdRaw = atomicFirstProperty ? null : capture(values, "proprietaireId", req.getParameter("proprietaireId"));
        String mandateIdRaw = atomicFirstProperty ? null : capture(values, "mandatId", req.getParameter("mandatId"));
        String typeBienIdRaw = capture(values, "typeBienId", req.getParameter("typeBienId"));
        String residenceIdRaw = capture(values, "residenceId", req.getParameter("residenceId"));

        String rue = capture(values, "rue", req.getParameter("rue"));
        String ville = capture(values, "ville", req.getParameter("ville"));
        String quartier = capture(values, "quartier", req.getParameter("quartier"));
        String codePostal = capture(values, "codePostal", req.getParameter("codePostal"));
        String surfaceRaw = capture(values, "surface", req.getParameter("surface"));
        String nbPiecesRaw = capture(values, "nbPieces", req.getParameter("nbPieces"));
        String loyerBaseRaw = capture(values, "loyerBase", req.getParameter("loyerBase"));
        String chargesRaw = capture(values, "charges", req.getParameter("charges"));

        String etageRaw = capture(values, "etage", req.getParameter("etage"));
        boolean ascenseur = FormInputs.checkbox(req.getParameter("ascenseur"));
        boolean balcon = FormInputs.checkbox(req.getParameter("balcon"));
        values.put("ascenseur", String.valueOf(ascenseur));
        values.put("balcon", String.valueOf(balcon));

        String surfaceJardinRaw = capture(values, "surfaceJardin", req.getParameter("surfaceJardin"));
        boolean garage = FormInputs.checkbox(req.getParameter("garage"));
        values.put("garage", String.valueOf(garage));

        String activiteRaw = capture(values, "activiteAutorisee", req.getParameter("activiteAutorisee"));
        boolean vitrine = FormInputs.checkbox(req.getParameter("vitrine"));
        values.put("vitrine", String.valueOf(vitrine));

        String validRef = FormInputs.requiredText("reference", reference, 50, errors);
        String validType = FormInputs.requiredText("type", typeRaw, 30, errors);
        String normalizedType = null;
        if (validType != null) {
            normalizedType = validType.toUpperCase(Locale.ROOT);
            if (!PROPERTY_SUBTYPES.contains(normalizedType)) {
                errors.put("type", "property.error.invalid_type");
            }
            values.put("type", normalizedType);
        }

        Long ownerId = atomicFirstProperty ? null : FormInputs.longId("proprietaireId", ownerIdRaw, true, errors);
        Long mandateId = atomicFirstProperty ? null : FormInputs.longId("mandatId", mandateIdRaw, false, errors);
        Long typeBienId = FormInputs.longId("typeBienId", typeBienIdRaw, false, errors);
        Long residenceId = FormInputs.longId("residenceId", residenceIdRaw, false, errors);

        String validRue = FormInputs.requiredText("rue", rue, 255, errors);
        String validVille = FormInputs.requiredText("ville", ville, 100, errors);
        String validQuartier = FormInputs.optionalText("quartier", quartier, 100, errors);
        String validCodePostal = FormInputs.optionalText("codePostal", codePostal, 20, errors);

        BigDecimal surface = FormInputs.decimal("surface", surfaceRaw, true, true, 8, errors);
        Integer nbPieces = FormInputs.integer("nbPieces", nbPiecesRaw, true, 1, 500, errors);
        BigDecimal loyerBase = FormInputs.decimal("loyerBase", loyerBaseRaw, true, true, 10, errors);
        BigDecimal charges = FormInputs.decimal("charges",
                FormInputs.trimToNull(chargesRaw) == null ? "0" : chargesRaw,
                true, false, 10, errors);

        Integer etage = null;
        Boolean outAscenseur = null;
        Boolean outBalcon = null;
        BigDecimal surfaceJardin = null;
        Boolean outGarage = null;
        String activite = null;
        Boolean outVitrine = null;

        if ("APPARTEMENT".equals(normalizedType)) {
            etage = FormInputs.integer("etage", etageRaw, false, -10, 200, errors);
            outAscenseur = ascenseur;
            outBalcon = balcon;
        } else if ("MAISON".equals(normalizedType)) {
            surfaceJardin = FormInputs.decimal("surfaceJardin", surfaceJardinRaw, false, false, 8, errors);
            outGarage = garage;
        } else if ("LOCAL".equals(normalizedType)) {
            activite = FormInputs.optionalText("activiteAutorisee", activiteRaw, 150, errors);
            outVitrine = vitrine;
        }

        if (!errors.isEmpty()) {
            return null;
        }
        return new BienCreateRequest(
                validRef, normalizedType,
                ownerId, mandateId, typeBienId, residenceId,
                validRue, validVille, validQuartier, validCodePostal,
                surface, nbPieces, loyerBase, charges,
                etage, outAscenseur, outBalcon,
                surfaceJardin, outGarage,
                activite, outVitrine
        );
    }

    static String capture(Map<String, String> values, String key, String raw) {
        String safe = raw == null ? "" : raw.trim();
        values.put(key, safe);
        return raw;
    }
}
