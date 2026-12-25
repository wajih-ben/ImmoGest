package com.immogest.core.rest;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;
import org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition;
import org.eclipse.microprofile.openapi.annotations.info.Info;

@ApplicationPath("/api/v1")
@OpenAPIDefinition(info = @Info(
        title = "ImmoGest Core API",
        version = "1.0",
        description = "Versioned DTO endpoints owned by the E1 core business module"))
public class ApiApplication extends Application {
}
