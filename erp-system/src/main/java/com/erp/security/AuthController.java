package com.erp.security;

import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
	private final JdbcTemplate db;
	private final PasswordEncoder passwords;
	private final JwtEncoder encoder;
	private final long minutes;

	public AuthController(JdbcTemplate db, PasswordEncoder passwords, JwtEncoder encoder,
			@Value("${app.token-minutes:240}") long minutes) {
		this.db = db;
		this.passwords = passwords;
		this.encoder = encoder;
		this.minutes = minutes;
	}

	@PostMapping("/login")
	public Map<String, Object> login(@Valid @RequestBody Login input) {
		var rows = db.query("select username,password_hash,role,display_name,active from app_user where username=?",
				(rs, n) -> new UserRow(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
						rs.getBoolean(5)),
				input.username());
		if (rows.isEmpty() || !rows.get(0).active() || !passwords.matches(input.password(), rows.get(0).hash()))
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
		UserRow u = rows.get(0);
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder().issuer("erp-system").subject(u.username()).issuedAt(now)
				.expiresAt(now.plusSeconds(minutes * 60)).claim("roles", java.util.List.of(u.role()))
				.claim("name", u.name()).build();
		String token = encoder.encode(jwtParameters(claims)).getTokenValue();
		return Map.of("accessToken", token, "tokenType", "Bearer", "expiresIn", minutes * 60, "username", u.username(),
				"role", u.role(), "displayName", u.name());
	}

	private static JwtEncoderParameters jwtParameters(JwtClaimsSet claims) {
		return JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims);
	}

	public record Login(@NotBlank String username, @NotBlank String password) {
	}

	record UserRow(String username, String hash, String role, String name, boolean active) {
	}
}
