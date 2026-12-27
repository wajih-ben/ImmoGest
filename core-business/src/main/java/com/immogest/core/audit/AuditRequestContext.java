package com.immogest.core.audit;

/**
 * Adresse IP de la requete HTTP en cours, posee par la couche web (filtre
 * d'entree) et lue par l'intercepteur d'audit RM-08 cote EJB, qui n'a pas
 * acces a la requete servlet. ThreadLocal : le traitement d'une requete
 * reste sur le meme thread dans WildFly pour les appels locaux web -> EJB.
 * Toujours effacee en fin de requete par le filtre qui la pose.
 */
public final class AuditRequestContext {

    private static final ThreadLocal<String> CLIENT_IP = new ThreadLocal<>();

    private AuditRequestContext() {
    }

    public static void setClientIp(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            CLIENT_IP.remove();
        } else {
            CLIENT_IP.set(clientIp.trim());
        }
    }

    public static String clientIp() {
        return CLIENT_IP.get();
    }

    public static void clear() {
        CLIENT_IP.remove();
    }
}
