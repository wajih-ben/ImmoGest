package com.immogest.core.audit;

import com.immogest.core.entity.JournalAudit;
import jakarta.annotation.Priority;
import jakarta.annotation.Resource;
import jakarta.ejb.EJB;
import jakarta.ejb.EJBAccessException;
import jakarta.ejb.SessionContext;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.lang.reflect.Method;
import java.security.Principal;
import java.util.Locale;

/**
 * RM-08 : Intercepteur d'audit automatique (@AroundInvoke) pour les lectures et
 * modifications de Candidature et Bail dans la table journal_audit.
 */
@Audited
@Interceptor
@Priority(Interceptor.Priority.APPLICATION)
public class AuditInterceptor {

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @Resource
    private SessionContext sessionContext;

    @EJB
    private AuditTrailService auditTrail;

    public AuditInterceptor() {
    }

    AuditInterceptor(EntityManager entityManager, SessionContext sessionContext) {
        this(entityManager, sessionContext, null);
    }

    AuditInterceptor(EntityManager entityManager, SessionContext sessionContext, AuditTrailService auditTrail) {
        this.entityManager = entityManager;
        this.sessionContext = sessionContext;
        this.auditTrail = auditTrail;
    }

    @AroundInvoke
    public Object audit(InvocationContext context) throws Exception {
        Method method = context.getMethod();
        String entite = resolveEntity(method, context.getTarget());
        String action = resolveAction(method);
        Long entiteId = extractIdFromArgs(context.getParameters());
        String login = resolveLogin();

        if ("close".equals(method.getName())) {
            // Fermeture de session stateful : aucune lecture/modification RM-08.
            return context.proceed();
        }
        try {
            Object result = context.proceed();
            Long resultId = extractIdFromResult(result);
            if (resultId != null) {
                // L'ID du resultat fait foi : start(bienId) cree une candidature
                // dont l'ID n'est pas celui du bien passe en argument.
                entiteId = resultId;
            }
            String details = method.getDeclaringClass().getSimpleName() + "." + method.getName();
            if ("LECTURE".equals(action) && auditTrail != null) {
                // Trace de lecture durable en transaction separee : elle survit
                // meme si la transaction de lecture est annulee ensuite.
                auditTrail.record(login, action, entite, entiteId, details, clientIp());
            } else {
                // Modification : meme transaction que l'operation, atomique.
                persistEntry(login, action, entite, entiteId, details);
            }
            return result;
        } catch (SecurityException | EJBAccessException ex) {
            // Trace en transaction separee : elle survit au rollback du refus.
            String details = method.getDeclaringClass().getSimpleName() + "." + method.getName()
                    + " : " + ex.getMessage();
            if (auditTrail != null) {
                try {
                    auditTrail.record(login, "ACCES_REFUSE", entite, entiteId, details, clientIp());
                } catch (RuntimeException auditFailure) {
                    ex.addSuppressed(auditFailure);
                }
            } else {
                persistEntry(login, "ACCES_REFUSE", entite, entiteId, details);
            }
            throw ex;
        }
    }

    private void persistEntry(String login, String action, String entite, Long entiteId, String details) {
        if (entityManager == null) {
            return;
        }
        JournalAudit entry = new JournalAudit();
        entry.setUtilisateurLogin(truncate(login, 100));
        entry.setAction(action);
        entry.setEntite(entite);
        entry.setEntiteId(entiteId);
        entry.setDetails(details);
        entry.setAdresseIp(clientIp());
        entityManager.persist(entry);
    }

    private static String clientIp() {
        String ip = AuditRequestContext.clientIp();
        // Hors requete HTTP (timer, appel interne) : pas d'IP a inventer.
        return ip == null || ip.isBlank() ? "internal" : ip;
    }

    private String resolveLogin() {
        if (sessionContext != null) {
            try {
                Principal principal = sessionContext.getCallerPrincipal();
                if (principal != null && principal.getName() != null && !principal.getName().isBlank()) {
                    return principal.getName();
                }
            } catch (IllegalStateException ignored) {
                // Outside active EJB security context (e.g. timer or unit test)
            }
        }
        return "system";
    }

    static String resolveEntity(Method method, Object target) {
        Audited methodAnn = method.getAnnotation(Audited.class);
        if (methodAnn != null && !methodAnn.entity().isBlank()) {
            return methodAnn.entity().trim().toUpperCase(Locale.ROOT);
        }
        if (target != null) {
            Audited classAnn = target.getClass().getAnnotation(Audited.class);
            if (classAnn != null && !classAnn.entity().isBlank()) {
                return classAnn.entity().trim().toUpperCase(Locale.ROOT);
            }
        }
        String className = method.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT);
        if (className.contains("application") || className.contains("offer")
                || className.contains("candidat") || className.contains("assignment")) {
            return "CANDIDATURE";
        }
        if (className.contains("lease") || className.contains("bail")) {
            return "BAIL";
        }
        return method.getDeclaringClass().getSimpleName().toUpperCase(Locale.ROOT);
    }

    static String resolveAction(Method method) {
        Audited methodAnn = method.getAnnotation(Audited.class);
        if (methodAnn != null && !methodAnn.action().isBlank()) {
            return methodAnn.action().trim().toUpperCase(Locale.ROOT);
        }
        String name = method.getName().toLowerCase(Locale.ROOT);
        if (name.startsWith("get") || name.startsWith("list") || name.startsWith("find")
                || name.startsWith("load") || name.startsWith("search") || name.startsWith("read")) {
            return "LECTURE";
        }
        if (name.startsWith("create") || name.startsWith("start") || name.startsWith("draft")) {
            return "CREATION";
        }
        return "MODIFICATION";
    }

    private static Long extractIdFromArgs(Object[] params) {
        if (params == null) {
            return null;
        }
        for (Object param : params) {
            if (param instanceof Long id && id > 0) {
                return id;
            }
        }
        return null;
    }

    private static Long extractIdFromResult(Object result) {
        if (result == null) {
            return null;
        }
        // id() pour ApplicationDto/LeaseDto, candidatureId() pour
        // AssignmentDto, leaseId() pour RentRevisionDto.
        for (String accessor : new String[]{"id", "candidatureId", "leaseId", "getId"}) {
            try {
                Object val = result.getClass().getMethod(accessor).invoke(result);
                if (val instanceof Long id && id > 0) {
                    return id;
                }
            } catch (ReflectiveOperationException ignored) {
                // Accesseur absent sur ce DTO : essayer le suivant.
            }
        }
        return null;
    }

    private static String truncate(String value, int maxLen) {
        if (value == null || value.isBlank()) {
            return "system";
        }
        return value.length() > maxLen ? value.substring(0, maxLen) : value;
    }
}
