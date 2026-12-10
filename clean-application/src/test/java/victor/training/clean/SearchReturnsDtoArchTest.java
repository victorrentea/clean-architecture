package victor.training.clean;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.*;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import victor.training.clean.application.dto.CustomerSearchCriteria;
import victor.training.clean.application.dto.CustomerSearchResult;
import victor.training.clean.domain.model.Customer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.tngtech.archunit.core.importer.ImportOption.Predefined.DO_NOT_INCLUDE_TESTS;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static org.assertj.core.api.Assertions.assertThat;

// ADR-007: every search use-case selects DTOs directly, never @Entities
class SearchReturnsDtoArchTest {
  private static final String DTO_PACKAGE = "..dto..";

  /** Wrappers allowed around DTOs: List<Dto>, Optional<Dto>, Page<Dto>, Dto[] ... */
  private static final Set<String> ALLOWED_CONTAINERS = Set.of(
      "java.util.List", "java.util.Collection", "java.util.Set", "java.lang.Iterable",
      "java.util.Optional", "java.util.stream.Stream",
      "org.springframework.data.domain.Page", "org.springframework.data.domain.Slice");

  private static final DescribedPredicate<JavaClass> ARE_IN_A_REPOSITORY = DescribedPredicate.describe("are repositories",
      c -> c.isAnnotatedWith(Repository.class)
           || c.isAssignableTo(org.springframework.data.repository.Repository.class)
           || c.getSimpleName().endsWith("Repo")
           || c.getSimpleName().endsWith("Repository"));

  static final ArchRule SEARCH_RETURNS_ONLY_DTOS = methods()
      .that().areDeclaredInClassesThat(ARE_IN_A_REPOSITORY)
      .and().haveNameMatching("(?i).*search.*")
      .should(returnOnlyClassesIn(DTO_PACKAGE))
      .because("ADR-007: search use-cases select DTOs directly, never @Entities");

  @Test
  void searchMethodsInRepositories_returnOnlyDtos() {
    JavaClasses productionClasses = new ClassFileImporter()
        .withImportOption(DO_NOT_INCLUDE_TESTS)
        .importPackages("victor.training.clean");

    SEARCH_RETURNS_ONLY_DTOS.check(productionClasses);
  }

  // ---- the rule must catch the ❌BAD example in ADR-007, and accept the ✅ ones ----

  interface BadRepo extends org.springframework.data.repository.Repository<Customer, Long> {
    @Query("SELECT c FROM Customer c WHERE ...")
    List<Customer> search(CustomerSearchCriteria criteria); // ❌ entity in a List

    Customer searchOne(String name); // ❌ raw entity

    Optional<List<Customer>> searchNested(String name); // ❌ entity nested deep

    Customer[] searchArray(String name); // ❌ array of entities

    List<? extends Customer> searchWildcard(String name); // ❌ wildcard bound to entity

    List<Long> searchIds(String name); // ❌ not a DTO

    @SuppressWarnings("rawtypes")
    List searchRaw(String name); // ❌ raw List: can't prove it holds DTOs
  }

  interface GoodRepo extends org.springframework.data.repository.Repository<Customer, Long> {
    @Query("SELECT new victor.training.clean.application.dto.CustomerSearchResult(c.id, c.name) FROM Customer c")
    List<CustomerSearchResult> search(CustomerSearchCriteria criteria);

    Page<CustomerSearchResult> searchPage(String name);

    Optional<CustomerSearchResult> searchOne(String name);

    CustomerSearchResult[] searchArray(String name);

    List<Customer> findAll(); // not a search method: ignored
  }

  @Test
  void rejectsEveryEntityLeakInBadRepo() {
    var result = SEARCH_RETURNS_ONLY_DTOS.evaluate(new ClassFileImporter().importClasses(BadRepo.class));

    assertThat(result.getFailureReport().getDetails())
        .hasSize(7)
        .anySatisfy(line -> assertThat(line).contains("BadRepo.search(").contains(Customer.class.getName()));
  }

  @Test
  void acceptsDtosInGoodRepo() {
    SEARCH_RETURNS_ONLY_DTOS.check(new ClassFileImporter().importClasses(GoodRepo.class));
  }

  // ---- condition ----

  private static ArchCondition<JavaMethod> returnOnlyClassesIn(String packageIdentifier) {
    return new ArchCondition<>("return only classes in " + packageIdentifier + " (optionally in " + ALLOWED_CONTAINERS + ")") {
      @Override
      public void check(JavaMethod method, ConditionEvents events) {
        List<String> problems = new ArrayList<>();
        collectProblems(method.getReturnType(), packageIdentifier, problems);
        String message = method.getFullName() + " returns " + method.getReturnType().getName()
                         + (problems.isEmpty() ? "" : ": " + String.join("; ", problems));
        events.add(new SimpleConditionEvent(method, problems.isEmpty(), message));
      }
    };
  }

  /** Walks the generic return type down to its leaves; every leaf must be a DTO, every wrapper an allowed container. */
  private static void collectProblems(JavaType type, String packageIdentifier, List<String> problems) {
    if (type instanceof JavaParameterizedType parameterized) {
      String raw = parameterized.toErasure().getName();
      if (!ALLOWED_CONTAINERS.contains(raw)) {
        problems.add(raw + " is not an allowed container");
      }
      parameterized.getActualTypeArguments().forEach(arg -> collectProblems(arg, packageIdentifier, problems));
    } else if (type instanceof JavaWildcardType wildcard) {
      if (wildcard.getUpperBounds().isEmpty()) {
        problems.add("unbounded wildcard " + wildcard.getName());
      }
      wildcard.getUpperBounds().forEach(bound -> collectProblems(bound, packageIdentifier, problems));
    } else if (type instanceof JavaGenericArrayType array) {
      collectProblems(array.getComponentType(), packageIdentifier, problems);
    } else if (type instanceof JavaTypeVariable<?> variable) {
      problems.add("type variable " + variable.getName() + " can't be proven a DTO");
    } else if (type instanceof JavaClass clazz) {
      if (clazz.isArray()) {
        collectProblems(clazz.getComponentType(), packageIdentifier, problems);
      } else if (ALLOWED_CONTAINERS.contains(clazz.getName())) {
        problems.add("raw " + clazz.getName() + " without a DTO type argument");
      } else if (!JavaClass.Predicates.resideInAPackage(packageIdentifier).test(clazz)) {
        problems.add(clazz.getName() + " is not in " + packageIdentifier);
      }
    } else {
      problems.add("unsupported type " + type.getName());
    }
  }
}
