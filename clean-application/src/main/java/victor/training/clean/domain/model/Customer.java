package victor.training.clean.domain.model;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static java.util.Objects.requireNonNull;

//region Reasons to avoid @Data on Domain Model
// Avoid @Data on Domain Model because:
// 1) hashCode uses @Id⚠️
// 2) toString might trigger lazy-loading⚠️
// 3) all setters/getters = no encapsulation⚠️
//endregion

@Entity // ORM (2)
//@Data // = @Getter + @Setter + @ToString(lazy loading child lists⚠️) + @EqualsAndHashCode(includes @Id⚠️) (1)
// 💙 Domain Model Entity - backbone of your core complexity
@Getter @Setter
public class Customer {
  @Id
  @GeneratedValue
  private Long id;
  private String name;
  private String email;

  @Embedded
  private ShippingAddress shippingAddress;

  @ManyToOne
  private Country country;

  private LocalDate createdDate;
  private String createdByUsername;

  private boolean goldMember;
  private String goldMemberRemovalReason;

  private String legalEntityCode;
  private boolean discountedVat;

  public Optional<String> getLegalEntityCode() {
    return Optional.ofNullable(legalEntityCode);
  }

  public boolean isNaturalPerson() {
    return legalEntityCode == null;
  }

  public boolean canReturnOrders() {
    return goldMember || isNaturalPerson();
  }

  public enum Status {
    DRAFT, VALIDATED, ACTIVE, DELETED
  }
  @Setter(AccessLevel.NONE)
  private Status status = Status.DRAFT;
  @Setter(AccessLevel.NONE)
  private String validatedBy; // ⚠ Always not-null when status = VALIDATED or later

  public void validate(String validatedBy) {
    requireStatus(Status.DRAFT);
    this.validatedBy = requireNonNull(validatedBy);
    status = Status.VALIDATED;
  }

  public void activate() {
    requireStatus(Status.VALIDATED);
    status = Status.ACTIVE;
  }

  public void delete() {
    requireStatus(Status.VALIDATED, Status.ACTIVE);
    status = Status.DELETED;
  }

  private void requireStatus(Status... allowed) {
    if (!List.of(allowed).contains(status)) {
      throw new IllegalStateException("Customer " + id + " is " + status + ", expected " + List.of(allowed));
    }
  }
}

//region Code in the project might [not] follow the rule
class SomeCode {
  public void validate(Customer draftCustomer) {
    draftCustomer.validate("currentUser"); //✅ from token/session..
  }
  public void activate(Customer validatedCustomer) {
    validatedCustomer.activate();
  }
}
//endregion