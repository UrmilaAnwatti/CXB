# CXB Shop: Traditional Layered Architecture

## Learning Notes and Revision Guide (Module 0)

**Project stack:** Java 21, Spring Boot, Gradle (Groovy DSL), Spring Data JPA, Hibernate, file-based H2.  
**Base package:** `com.uka.shop`  
**Purpose:** Capture the concepts learned while implementing the initial CXB Shop application, before refactoring toward Hexagonal Architecture.

## 1\. Requirements analysis

Before creating classes, translate user needs into observable behaviors, data requirements, business rules, and failure scenarios.

|Requirement|Behavior|
|-|-|
|FR-01|Create a product|
|FR-02|Retrieve products|
|FR-03|Place an order|
|FR-04|Validate stock availability|
|FR-05|Calculate order total on the server|
|FR-06|Reserve product stock|
|FR-07|Retrieve one or all orders|
|FR-08|Cancel an order|
|FR-09|Restore stock after cancellation|

Ask: Who initiates the operation? What input is needed? What must be stored? Which rules must always hold? What can fail? How will we test it?

**Key takeaway:** Requirements determine responsibilities. Classes follow from the behavior and data, not the other way around.

## 2\. Entity design

Entities have identity, persisted state, and often behavior that protects business invariants. We created `Product` and `ShopOrder`.

```java
@Entity
@Table(name = "products")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private BigDecimal price;
    private int stock;
    @Version
    private Long version;

    public void reserve(int quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("Quantity must be positive");
        if (stock < quantity) throw new InsufficientStockException("Insufficient stock");
        stock -= quantity;
    }
}
```

|Annotation|Role|
|-|-|
|`@Entity`|Marks a JPA persistent entity|
|`@Table`|Maps to a table|
|`@Id`|Identifies the primary key|
|`@GeneratedValue`|Configures generated IDs|
|`@Column`|Configures column mapping/constraints|
|`@Enumerated(EnumType.STRING)`|Stores enum names, not positions|
|`@Version`|Enables optimistic locking|

`ShopOrder` owns its status transitions, such as `cancel()`. `Product` owns stock rules such as `reserve()` and `restoreStock()`. The application service coordinates across them.

**Key takeaway:** Keep entity-specific rules with the entity; keep multi-entity workflows in services.

## 3\. DTOs and Java records

A DTO defines data crossing an API boundary. A Java `record` is a concise data carrier with generated constructor, accessors, `equals`, `hashCode`, and `toString`. Record fields are final, but immutability is shallow.

```java
public record PlaceOrderRequest(
    @NotNull @Positive Long customerId,
    @NotNull @Positive Long productId,
    @NotNull @Positive Integer quantity
) {}
```

Read a component with `request.quantity()`, not `getQuantity()`.

**Why no `totalAmount` in the request?** The server calculates `product.price × quantity` using trusted database values. The client must not set the total, order ID, status, or creation timestamp.

**Key takeaway:** DTOs control the API contract; entities represent persisted business state. Response DTOs are a useful future improvement over returning JPA entities directly.

## 4\. Dependency injection

Dependency Injection (DI) supplies a component with its collaborators instead of letting it instantiate them. Spring creates a Spring Data repository implementation and injects it into the service.

```java
@Service
public class ProductService {
    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }
}
```

DI makes dependencies explicit, replaceable in tests, and easier to reason about.

## 5\. Constructor injection vs `@Autowired`

`@Autowired` is an injection annotation; constructor injection is an injection mechanism. A Spring bean with exactly one constructor does not need `@Autowired` on that constructor.

```java
// Field injection works but is less test-friendly:
@Autowired private ProductRepository productRepository;

// Preferred: constructor injection into a final field:
private final ProductRepository productRepository;
public ProductService(ProductRepository repository) {
    this.productRepository = repository;
}
```

`final` prevents reassignment of the reference; it does **not** freeze the referenced object. For example, a `final List` still allows `add()` but not assignment to a new list.

**Key takeaway:** Prefer constructor injection for required dependencies. `@Autowired` can explicitly select a constructor when a bean has multiple constructors.

## 6\. JPA, Hibernate and Spring Data JPA

* **JPA / Jakarta Persistence:** specification for mapping and managing persistent Java objects.
* **Hibernate:** ORM provider implementing JPA, tracking entities, generating SQL, and using JDBC.
* **Spring Data JPA:** provides repository abstractions and implementations.
* **H2:** relational database storing CXB Shop data.

```java
public interface ProductRepository extends JpaRepository<Product, Long> {}
```

`JpaRepository` supplies `save`, `findById`, `findAll`, `deleteById`, etc. A repository operation flows through Spring Data JPA, `EntityManager`, Hibernate, JDBC, and H2.

**Key takeaway:** JPA specifies persistence behavior; Hibernate implements it; Spring Data JPA reduces repository boilerplate.

## 7\. Persistence context

A persistence context is the unit in which JPA manages entity instances and their identity/lifecycle.

|State|Meaning|
|-|-|
|Transient|Newly created object, not managed|
|Managed|Tracked by a persistence context|
|Detached|No longer tracked by that context|
|Removed|Scheduled for deletion|

When `findById()` loads a `Product` within an active service transaction, the returned entity is managed. Changes to it can be detected at flush. Without a surrounding service transaction, the repository's own transaction may end before the service modifies the entity, so dirty checking will not necessarily persist that later change.

## 8\. Dirty checking

Hibernate detects changes to managed entities and generates the corresponding UPDATE during flush.

```java
@Transactional
public void reserveStock(Long productId, int quantity) {
    Product product = productRepository.findById(productId).orElseThrow();
    product.reserve(quantity); // No explicit save required for this managed entity
}
```

**CXB Shop debugging lesson:** Orders were saved but product stock did not decrease until we added `@Transactional` to `OrderService.placeOrder()`. This ensured the product remained managed across the full workflow.

**Key takeaway:** Dirty checking works for managed entities; it is not automatic persistence of every Java field assignment.

## 9\. Flush vs commit

|Operation|Meaning|Permanent?|
|-|-|-|
|Dirty checking|Detects managed-entity changes|No|
|Flush|Executes SQL to synchronize persistence context and database|No|
|Commit|Successfully completes the database transaction|Yes|
|Rollback|Undoes uncommitted transaction changes|No|

```java
@Transactional
public void demo(Long id) {
    Product product = productRepository.findById(id).orElseThrow();
    product.reserve(2);
    productRepository.flush(); // SQL UPDATE can execute here
    throw new RuntimeException("Simulated failure"); // rollback
}
```

Even after a flush, the database update can be rolled back. Hibernate may also flush automatically before commit or certain queries.

**Key takeaway: Flush is not commit.**

## 10\. Transaction rollback

`@Transactional` places the whole order workflow inside one transaction:

1. Load product.
2. Validate and reserve stock.
3. Calculate total.
4. Create and persist `ShopOrder`.
5. Commit both stock and order changes, or roll back on qualifying failure.

Spring's usual defaults roll back on `RuntimeException` and `Error`, not checked exceptions. For checked exceptions, use `@Transactional(rollbackFor = Exception.class)` when appropriate. Catching and swallowing an exception may allow commit unless the transaction was already marked rollback-only.

Use `org.springframework.transaction.annotation.Transactional` for `readOnly = true`; `jakarta.transaction.Transactional` does not expose that attribute. `readOnly` is an optimization hint, not a guarantee that writes are forbidden.

**Key takeaway:** Transaction boundaries protect consistency across related database changes. They do not automatically undo external payment calls or operations in other services.

## 11\. REST API design

Our learning project used these routes:

|Method|Route|Purpose|
|-|-|-|
|POST|`/v1/api/products/create`|Create product|
|GET|`/v1/api/products`|List products|
|POST|`/v1/api/orders/create`|Place order|
|GET|`/v1/api/orders/{orderId}`|Retrieve order|
|GET|`/v1/api/orders`|List orders|
|PATCH|`/v1/api/orders/{orderId}/cancel`|Cancel order|

`@RestController` exposes HTTP endpoints; `@RequestMapping` sets a base path; `@PostMapping`, `@GetMapping`, and `@PatchMapping` select methods and paths. `@RequestBody` deserializes JSON, `@PathVariable` reads URL variables, and `ResponseEntity` controls HTTP status and response body.

**Bug we fixed:** `@PostMapping(name = "/create")` names the mapping, but does not map the URL. Use `@PostMapping("/create")` or `@PostMapping(path = "/create")`.

**Future refinement:** Resource-oriented REST convention typically uses `POST /v1/api/products` and `POST /v1/api/orders`, without `/create`.

## 12\. Business validation

**Input validation** checks incoming request constraints:

```java
public record CreateProductRequest(
    @NotBlank String name,
    @NotNull @DecimalMin("0.01") BigDecimal price,
    @Min(0) int stock
) {}
```

`@Valid @RequestBody` triggers Bean Validation before the controller invokes the service. Invalid requests result in `MethodArgumentNotValidException`.

**Business validation** checks whether an operation is allowed given current business state. `Product.reserve()` rejects quantities above available stock; `ShopOrder.cancel()` rejects duplicate cancellation.

**Key takeaway:** Structurally valid input can still violate a business rule.

## 13\. Exception handling

We created custom unchecked exceptions such as:

* `ProductNotFoundException`
* `OrderNotFoundException`
* `InsufficientStockException`
* `OrderAlreadyCancelledException`

`@RestControllerAdvice` centralizes HTTP error translation, and `@ExceptionHandler` selects the handler for a particular exception.

|Situation|HTTP status|
|-|-|
|Created successfully|201 Created|
|Retrieved successfully|200 OK|
|Invalid DTO|400 Bad Request|
|Missing product or order|404 Not Found|
|Insufficient stock or already cancelled|409 Conflict|
|Unexpected server failure|500 Internal Server Error|

An exception handler changes the **HTTP response**, not the transaction rollback rule. Domain/business code should not need to know HTTP status codes.

## 14\. Bonus: Optimistic locking with `@Version`

Concurrent orders can both read the same stock and overwrite each other's updates. `@Version` lets Hibernate check that the row's version is unchanged at UPDATE time.

```sql
UPDATE products
SET stock = 8, version = 2
WHERE id = 1 AND version = 1;
```

If another transaction already changed the version, zero rows match and Hibernate reports an optimistic locking conflict. Spring may translate it to `OptimisticLockingFailureException`. The losing transaction rolls back; retries, if appropriate, need a **new transaction** and must re-check stock.

**Backlog:** Concurrency integration test with two transactions. H2 is useful for learning but differs from PostgreSQL in some concurrency behavior.

## 15\. End-to-end Place Order flow

Request:

```http
POST /v1/api/orders/create
Content-Type: application/json
```

```json
{"customerId":101,"productId":1,"quantity":2}
```

1. Controller receives JSON and Spring constructs `PlaceOrderRequest`.
2. `@Valid` checks input constraints.
3. `OrderService.placeOrder()` starts a transaction.
4. `ProductRepository.findById()` loads a managed product.
5. `Product.reserve()` validates and reduces stock.
6. Service calculates `totalAmount = price × quantity`.
7. `ShopOrder` is constructed with status `CREATED`.
8. `OrderRepository.save()` persists the order.
9. Hibernate flushes pending changes, including product stock.
10. Transaction commits; controller returns HTTP 201.
11. On a qualifying failure, the transaction rolls back; `GlobalExceptionHandler` formats the HTTP error.

## 16\. Checkpoint and next steps

**Baseline completed:** Product creation/listing; order placement/retrieval/listing/cancellation; stock reservation/restoration; DTO validation; custom exception handling; H2 persistence; service-level transactions.

**Deferred:** Explicit rollback integration test, optimistic-locking concurrency test, pagination, response DTOs, production-grade schema migrations, and database-specific concurrency tests.

**Next module:** Hexagonal Architecture. Compare `Controller → Service → JpaRepository → H2` with an application core using input/output ports and infrastructure adapters. Refactor incrementally without changing business behavior.

### Five revision principles

1. Requirements determine responsibilities.
2. Entities enforce their invariants; services coordinate workflows.
3. Controllers handle HTTP; repositories handle persistence.
4. Persistence contexts track entities; transactions control consistency.
5. Business exceptions describe failures; REST advice translates them to HTTP.

