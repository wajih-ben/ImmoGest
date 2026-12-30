package com.immogest.web.admin;

import jakarta.ejb.ApplicationException;

/** A rejected Clerk account creation that the admin form can report safely. */
@ApplicationException(rollback = true)
public class ClerkProvisioningException extends RuntimeException {
    private final String statusCode;

    public ClerkProvisioningException(String statusCode) {
        super("Clerk account creation failed: " + statusCode);
        this.statusCode = statusCode;
    }

    public String statusCode() {
        return statusCode;
    }
}
