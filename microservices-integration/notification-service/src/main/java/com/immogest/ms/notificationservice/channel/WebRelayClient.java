package com.immogest.ms.notificationservice.channel;

/**
 * Relaye les notifications temps reel vers le pont WebSocket de web-interface (/admin/notifications/relay).
 */
public interface WebRelayClient {

    boolean push(String subject, String titre, String contenu, String typeEvenement);
}
