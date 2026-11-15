package com.tasknexus.identity.infrastructure;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.tasknexus.identity.UserId;
import com.tasknexus.identity.domain.RefreshToken;
import com.tasknexus.identity.domain.RefreshTokenRepository;

/** Adaptador JPA de {@link RefreshTokenRepository}. Las revocaciones son UPDATE atómicos. */
interface JpaRefreshTokenRepository extends Repository<RefreshToken, UUID>, RefreshTokenRepository {

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = "UPDATE refresh_tokens SET revoked_at = :now WHERE id = :id AND revoked_at IS NULL",
			nativeQuery = true)
	int revokeByIdIfActive(@Param("id") UUID id, @Param("now") Instant now);

	@Override
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = "UPDATE refresh_tokens SET revoked_at = :now WHERE family_id = :familyId AND revoked_at IS NULL",
			nativeQuery = true)
	int revokeFamily(@Param("familyId") UUID familyId, @Param("now") Instant now);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = "UPDATE refresh_tokens SET revoked_at = :now WHERE user_id = :userId AND revoked_at IS NULL",
			nativeQuery = true)
	int revokeAllByUserId(@Param("userId") UUID userId, @Param("now") Instant now);

	@Override
	default boolean revokeIfActive(UUID tokenId, Instant now) {
		return revokeByIdIfActive(tokenId, now) == 1;
	}

	@Override
	default int revokeAllOf(UserId userId, Instant now) {
		return revokeAllByUserId(userId.value(), now);
	}

}
