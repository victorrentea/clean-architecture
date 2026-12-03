package victor.training.clean.domain.service;

import victor.training.clean.domain.model.Email;

/** Port: implemented by an adapter in infra (Dependency Inversion Principle) */
public interface EmailSender {
  void sendEmail(Email email);
}
