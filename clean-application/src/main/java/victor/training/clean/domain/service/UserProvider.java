package victor.training.clean.domain.service;

import victor.training.clean.domain.model.User;

/**
 * Port of the domain: lets the core logic fetch {@link User}s
 * without knowing where they come from (Dependency Inversion Principle).
 */
public interface UserProvider {
  /** @throws IllegalArgumentException unless exactly one user matches */
  User findByUsername(String usernamePart);
}
