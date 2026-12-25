package com.inventory.user;

import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;

import java.time.Duration;
import java.time.Instant;

@Service
public class TokenService {
  private static final Duration TOKEN_LIFETIME = Duration.ofHours(12);
  private final JwtEncoder encoder;

  public TokenService(JwtEncoder encoder) {
    this.encoder = encoder;
  }

  public AuthResponse createToken(AppUser user) {
    Instant issuedAt = Instant.now();
    Instant expiresAt = issuedAt.plus(TOKEN_LIFETIME);
    JwtClaimsSet claims = JwtClaimsSet.builder()
      .issuer("stock-inventory-api")
      .issuedAt(issuedAt)
      .expiresAt(expiresAt)
      .subject(user.getEmail())
      .claim("userId", user.getId())
      .claim("workspace",user.workspace())
      .claim("epoch",user.epoch())
      .build();
    JwsHeader headers = JwsHeader.with(MacAlgorithm.HS256).build();
    String token = encoder.encode(JwtEncoderParameters.from(headers, claims)).getTokenValue();
    return new AuthResponse(token, "Bearer", expiresAt, UserResponse.from(user));
  }
}
