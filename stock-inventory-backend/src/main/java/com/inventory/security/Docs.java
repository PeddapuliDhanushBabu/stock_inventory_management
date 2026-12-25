package com.inventory.security;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.*;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import org.springframework.context.annotation.Configuration;
import org.springframework.cache.annotation.EnableCaching;

@Configuration
@EnableCaching
@OpenAPIDefinition(info=@Info(title="Stoq inventory API",version="2.0",
 description="Register or sign in under auth-controller. Use Authorize with the access token to try protected operations. Changes affect the active database."),
 security=@SecurityRequirement(name="Bearer"))
@SecurityScheme(name="Bearer",type=SecuritySchemeType.HTTP,scheme="bearer",bearerFormat="JWT")
class Docs {}
