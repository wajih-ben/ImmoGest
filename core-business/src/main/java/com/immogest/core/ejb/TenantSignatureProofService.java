package com.immogest.core.ejb;

import com.immogest.core.entity.Bail;
import jakarta.ejb.ApplicationException;
import jakarta.ejb.Stateless;
import jakarta.ws.rs.ServiceUnavailableException;

/** Fail-closed extension point until E2/E4 supply verifiable tenant proof. */
@Stateless
public class TenantSignatureProofService {
    public void requireVerifiedProof(Bail lease) {
        if (lease == null) {
            throw new IllegalArgumentException("Lease is required");
        }
        throw new TenantSignatureUnavailableException();
    }
}

/** Keep the unavailable response intact across the EJB boundary. */
@ApplicationException(rollback = true)
class TenantSignatureUnavailableException extends ServiceUnavailableException {
    TenantSignatureUnavailableException() {
        super("Tenant signature proof verification is not configured");
    }
}
