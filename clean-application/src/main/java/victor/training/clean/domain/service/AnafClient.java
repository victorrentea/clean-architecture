package victor.training.clean.domain.service;

import victor.training.clean.domain.model.AnafResult;

/** Port: implemented by an adapter in infra (Dependency Inversion Principle) */
public interface AnafClient {
  AnafResult query(String legalEntityCode);
}
