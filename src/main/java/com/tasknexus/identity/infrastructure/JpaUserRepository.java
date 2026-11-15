package com.tasknexus.identity.infrastructure;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.tasknexus.identity.UserId;
import com.tasknexus.identity.domain.User;
import com.tasknexus.identity.domain.UserRepository;

/**
 * Adaptador JPA del puerto {@link UserRepository}. Spring Data implementa los métodos del puerto
 * ({@code save}, {@code findByEmail}…); los métodos {@code default} traducen los IDs tipados.
 */
interface JpaUserRepository extends Repository<User, UUID>, UserRepository {

	Optional<User> findById(UUID id);

	List<User> findByIdIn(Collection<UUID> ids);

	@Query(nativeQuery = true, value = """
			SELECT * FROM users
			WHERE enabled
			  AND (lower(name) LIKE '%' || :term || '%' ESCAPE '\\'
			       OR lower(email) LIKE :term || '%' ESCAPE '\\')
			ORDER BY lower(name), id
			LIMIT :limit
			""")
	List<User> searchByEscapedTerm(@Param("term") String escapedTerm, @Param("limit") int limit);

	@Override
	default Optional<User> findById(UserId id) {
		return findById(id.value());
	}

	@Override
	default List<User> findAllById(Collection<UserId> ids) {
		return findByIdIn(ids.stream().map(UserId::value).toList());
	}

	@Override
	default List<User> searchActive(String term, int limit) {
		return searchByEscapedTerm(escapeLike(term), limit);
	}

	/** El usuario no puede usar {@code %} ni {@code _} como comodines. */
	private static String escapeLike(String term) {
		return term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
