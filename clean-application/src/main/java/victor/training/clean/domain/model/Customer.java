package victor.training.clean.domain.model;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;

import java.time.LocalDate;
import java.util.Optional;

import static java.util.Objects.requireNonNull;

//region Reasons to avoid @Data on Domain Model
// Avoid @Data on Domain Model because:
// 1) hashCode uses @Id⚠️
// 2) toString might trigger lazy-loading⚠️
// 3) all setters/getters = no encapsulation⚠️
//endregion

@Entity // ORM (2)
@Data // = @Getter + @Setter + @ToString + @EqualsAndHashCode (1)
// 💙 Domain Model Entity - backbone of your core complexity
public class Customer {
  @Id
  @GeneratedValue
  private Long id;
  private String name;
  private String email;

  @Embedded // columns: shipping_address_city/street/zip, as before (see the implicit naming strategy in application.properties)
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

  public boolean isNaturalPerson() { // business term: a person, not a company (no legal entity code)
    return legalEntityCode == null;
  }

  public boolean canReturnOrders() {
    return goldMember || isNaturalPerson();
  }

  public enum Status {
    DRAFT, VALIDATED, ACTIVE, DELETED
  }
  @Setter(AccessLevel.NONE) // changed only via validate() / activate() / delete()
  private Status status = Status.DRAFT;
  @Setter(AccessLevel.NONE)
  private String validatedBy; // ⚠ Always not-null when status = VALIDATED or later

  public void validate(String validatedBy) {
    if (status != Status.DRAFT) throw new IllegalStateException("Only a DRAFT customer can be validated, not a " + status + " one");
    this.validatedBy = requireNonNull(validatedBy); // the rule ⚠ above can no longer be forgotten
    this.status = Status.VALIDATED;
  }

  public void activate() {
    if (status != Status.VALIDATED) throw new IllegalStateException("Only a VALIDATED customer can be activated, not a " + status + " one");
    this.status = Status.ACTIVE;
  }

  public void delete() { // soft delete: the row stays, marked DELETED
    if (status == Status.DELETED) throw new IllegalStateException("Customer already deleted");
    this.status = Status.DELETED;
  }
}

//region Code in the project might [not] follow the rule
class SomeCode {
  public void correct(Customer draftCustomer) {
    draftCustomer.validate("currentUser"); // from token/session..
  }
  public void incorrect(Customer draftCustomer) {
//    draftCustomer.setStatus(Customer.Status.VALIDATED); // ❌ does not compile anymore: no setter
  }
  public void activate(Customer draftCustomer) {
    draftCustomer.activate();
  }
}
//endregion