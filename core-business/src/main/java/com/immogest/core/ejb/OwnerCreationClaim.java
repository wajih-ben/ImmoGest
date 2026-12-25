package com.immogest.core.ejb;

import jakarta.transaction.TransactionSynchronizationRegistry;

/** Transaction-local authorization for an owner's first property. */
final class OwnerCreationClaim {
    private OwnerCreationClaim() {
    }

    static void record(TransactionSynchronizationRegistry transactions, long ownerId, long managerId) {
        if (transactions.getTransactionKey() == null) {
            throw new IllegalStateException("Owner creation requires a transaction");
        }
        transactions.putResource(OwnerCreationClaim.class, new Claim(ownerId, managerId));
    }

    static boolean matches(TransactionSynchronizationRegistry transactions, long ownerId, long managerId) {
        if (transactions == null || transactions.getTransactionKey() == null) {
            return false;
        }
        Object claim = transactions.getResource(OwnerCreationClaim.class);
        return claim instanceof Claim value
                && value.ownerId() == ownerId && value.managerId() == managerId;
    }

    private record Claim(long ownerId, long managerId) {
    }
}
