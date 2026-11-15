package com.tasknexus.identity.application;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.identity.UserDirectory;
import com.tasknexus.identity.UserId;
import com.tasknexus.identity.UserSummary;
import com.tasknexus.identity.domain.User;
import com.tasknexus.identity.domain.UserRepository;

/** Implementación de {@link UserDirectory}, la API pública de identity para otros contextos. */
@Service
@Transactional(readOnly = true)
class UserDirectoryService implements UserDirectory {

	static final int SEARCH_MAX_RESULTS = 20;

	private final UserRepository users;

	UserDirectoryService(UserRepository users) {
		this.users = users;
	}

	@Override
	public Optional<UserSummary> findActive(UserId id) {
		return users.findById(id).filter(User::isEnabled).map(UserDirectoryService::summary);
	}

	@Override
	public Map<UserId, UserSummary> findAll(Collection<UserId> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		return users.findAllById(ids)
			.stream()
			.map(UserDirectoryService::summary)
			.collect(Collectors.toMap(UserSummary::id, Function.identity()));
	}

	@Override
	public List<UserSummary> search(String text, int limit) {
		String term = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
		if (term.length() < SEARCH_MIN_LENGTH) {
			return List.of();
		}
		int max = Math.clamp(limit, 1, SEARCH_MAX_RESULTS);
		return users.searchActive(term, max).stream().map(UserDirectoryService::summary).toList();
	}

	private static UserSummary summary(User user) {
		return new UserSummary(user.id(), user.name(), user.email().value(), user.avatarUrl().orElse(null));
	}

}
