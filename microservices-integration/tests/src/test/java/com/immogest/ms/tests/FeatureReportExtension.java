package com.immogest.ms.tests;

import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestWatcher;

/**
 * Affiche chaque condition testée (DisplayName) pour que run-tests.ps1
 * puisse lister le détail de toutes les règles métier et RBAC vérifiées.
 */
public class FeatureReportExtension implements TestWatcher {

    @Override
    public void testSuccessful(ExtensionContext context) {
        System.out.println("[COND-OK] " + context.getDisplayName());
    }

    @Override
    public void testFailed(ExtensionContext context, Throwable cause) {
        String reason = (cause != null && cause.getMessage() != null)
            ? cause.getMessage().replaceAll("[\\r\\n]+", " ")
            : "Echec";
        System.out.println("[COND-FAIL] " + context.getDisplayName() + " -> " + reason);
    }
}
