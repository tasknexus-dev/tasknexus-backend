package com.tasknexus.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class JwtConfigTests {

	@Test
	void rejectsSecretsShorterThan32Bytes() {
		assertThatThrownBy(() -> JwtConfig.signingKey("demasiado-corta"))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("32 bytes");
	}

	@Test
	void usesTheConfiguredSecret() {
		String secret = "x".repeat(32);

		assertThat(JwtConfig.signingKey(secret).getEncoded()).isEqualTo(secret.getBytes());
	}

	@Test
	void generatesARandomKeyWhenNoSecretIsConfigured() {
		assertThat(JwtConfig.signingKey("").getEncoded()).hasSize(64)
			.isNotEqualTo(JwtConfig.signingKey(null).getEncoded());
	}

}
