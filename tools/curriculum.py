"""Study curriculum: the single source of truth for package numbering.

Each module lists its packages in dependency order, grouped into stages. A package's number is its position
(1-based) in the module, and its directory/package name is ``pNN_<name>`` (module18 keeps the Effective Java
chapter prefix ``chNN``, which already is an ordered prefix).

Per package: (name, title, introduces, concept_prereqs)
  * name            - the package name without the pNN_ prefix (nested packages such as solid.dip.good live
                      under their top-level package and are not numbered separately)
  * introduces      - what the package teaches / adds
  * concept_prereqs - earlier packages (by name, same module) needed to understand it even though the code does not
                      import them. Code imports are detected automatically by tools/package_order.py and are hard
                      prerequisites; both kinds must point to a LOWER number, so the order is a DAG.

Module ``requires``: earlier modules whose concepts are assumed (cross-module prerequisites).
"""

MODULES = {
    "module01": {
        "root": "module01", "title": "OOP and SOLID with fintech examples", "requires": [],
        "stages": [
            ("Stage 1 - Object basics", "You can explain why `BankAccount` hides its balance, why `Money` is immutable, and the difference between an abstract class and an interface.", [
                ("encapsulation", "Encapsulation and invariants", "private state guarded by methods; balance can never go negative; `exercise` sub-package compares locking and lock-free accounts", []),
                ("immutability", "Immutable value types", "`Money` and `Transfer` as final, validated, thread-safe values", []),
                ("abstraction", "Abstract classes", "template method in `PaymentProcessor`; card vs bank transfer processors", ["encapsulation"]),
                ("interfaces", "Interfaces as contracts", "`FxRateProvider` port with an in-memory adapter", ["abstraction"]),
            ]),
            ("Stage 2 - Behaviour and reuse", "You can replace a type switch with polymorphism and explain composition over inheritance using `FraudEngine`.", [
                ("polymorphism", "Polymorphism", "fee calculation dispatched on `PaymentMethod` subtypes", ["abstraction", "interfaces"]),
                ("composition", "Composition over inheritance", "`FraudEngine` composed of pluggable `FraudCheck`s", ["interfaces", "polymorphism"]),
            ]),
            ("Stage 3 - Design principles", "For each SOLID letter you can show the BAD version, say what breaks, and show the GOOD fix.", [
                ("solid", "SOLID principles (srp, ocp, lsp, isp, dip)", "BAD/GOOD pairs for each principle in payments code", ["interfaces", "polymorphism", "composition"]),
            ]),
            ("Stage 4 - Architecture", "You can draw a hexagonal transfer service, name its ports and adapters, and explain an aggregate invariant.", [
                ("ddd", "Domain-driven design", "aggregate `PaymentInstruction`, domain events, separation-of-duties policy", ["encapsulation", "solid"]),
                ("hexagonal", "Hexagonal architecture", "`TransferMoneyService` behind an `AccountRepository` port", ["interfaces", "solid", "ddd"]),
            ]),
            ("Stage 5 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("exercise1", "Exercise: wallet", "encapsulated `Wallet` with a typed id", ["encapsulation", "immutability"]),
                ("exercise2", "Exercise: fee strategies", "strategy pattern for tiered/flat/percentage fees", ["polymorphism", "solid"]),
                ("practice", "Practice exercises", "loyalty points and notification routing (module doc, Practice exercises)", ["solid", "composition"]),
            ]),
            ("Stage 6 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six OOP/SOLID misconceptions", "setters vs invariants, leaky getters, fragile base class, behavioural LSP, overridable calls in constructors, hidden dependencies (Clock); each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["solid", "composition"]),
            ]),
        ],
    },
    "module02": {
        "root": "module02", "title": "equals/hashCode and immutability", "requires": ["module01"],
        "stages": [
            ("Stage 1 - Equality contracts", "You can state the equals/hashCode contract and show what a mutable key does to a HashMap.", [
                ("equalshashcode", "equals and hashCode", "broken vs correct `Account`, asymmetric equals", []),
                ("mutablekey", "Mutable map keys", "a key mutated after insertion becomes unreachable", ["equalshashcode"]),
            ]),
            ("Stage 2 - Values and immutability", "You can write an immutable value class by hand and as a record, including defensive copies.", [
                ("valueobjects", "Value objects", "`Money`, `Email`, `CustomerId` validated at construction", ["equalshashcode"]),
                ("immutability", "Immutable vs mutable (bad/good)", "`MutableFxQuote` vs `FxQuote`", ["valueobjects"]),
                ("records", "Records", "records as values; a record that leaks a mutable list", ["immutability"]),
            ]),
            ("Stage 3 - Applied value design", "You can explain array components in records, PCI masking, and penny-exact allocation.", [
                ("defensive", "Defensive copying in records", "list and array components cloned in and out", ["records"]),
                ("sensitive", "Sensitive values", "`CardNumber` with masked `toString`", ["valueobjects"]),
                ("allocation", "Money allocation", "splitting amounts without losing a minor unit", ["valueobjects"]),
            ]),
            ("Stage 4 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("exercise1", "Exercise: payment ledger keys", "equals without hashCode breaks lookups; `HashMapStress` measures it", ["equalshashcode"]),
                ("exercise2", "Exercise: immutable config", "aliasing bug, `ImmutableConfig`, validating builder", ["immutability", "defensive"]),
                ("exercises", "Exercise: IBAN value object", "self-validating value type (your own work in `e1`)", ["valueobjects"]),
                ("practice", "Practice exercises", "BIC value object and immutable standing order", ["valueobjects", "defensive"]),
            ]),
            ("Stage 5 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six equality/immutability misconceptions", "equals without hashCode, subclass symmetry, BigDecimal scale, final is not immutable, shallow records, array components; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["equalshashcode", "records", "defensive"]),
            ]),
        ],
    },
    "module03": {
        "root": "module03", "title": "Collections", "requires": ["module02"],
        "stages": [
            ("Stage 1 - Core collections", "You can pick List/Map/Queue implementations by complexity and explain HashMap buckets, treeification and resize.", [
                ("lists", "Lists", "ArrayList vs LinkedList, removal while iterating", []),
                ("hashmapinternals", "HashMap internals", "hashing, colliding keys, treeified bins", ["lists"]),
                ("maps", "Sorted maps", "TreeMap / NavigableMap range queries", ["hashmapinternals"]),
                ("queues", "Queues and deques", "ArrayDeque, PriorityQueue ordering", ["lists"]),
                ("usecases", "Collection use cases", "two everyday and two advanced use cases (binary search, monotonic deque, BFS, K-way merge, running median, two-sum, order book, interval overlap, expiry, set algebra, streaks, leaderboard) for each collection in 'Choosing a collection'", ["lists", "hashmapinternals", "maps", "queues"]),
            ]),
            ("Stage 2 - Applied collections", "You can build a ledger, point-in-time balance history and a reconciliation diff with the right collections.", [
                ("ledgers", "Transaction ledger", "ordered, append-only ledger with lookups", ["lists", "maps"]),
                ("history", "Balance history", "`floorEntry` for as-of balances", ["maps"]),
                ("reconciliation", "Statement reconciliation", "matching bank statement vs ledger with maps", ["maps", "ledgers"]),
            ]),
            ("Stage 3 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("exercise1", "Exercise: FX pair map", "composite keys in a map", ["hashmapinternals"]),
                ("exercise2", "Exercise: event frequency", "counting with merge/TreeMap", ["maps"]),
                ("exercise3", "Exercise: account cache", "LRU / bounded cache variants", ["maps", "queues"]),
                ("practice", "Practice exercises", "tiered fee schedule and top merchants", ["maps", "queues"]),
            ]),
            ("Stage 4 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six collections misconceptions", "remove while iterating, fixed-size lists, remove(int) vs remove(Object), HashMap order, comparator defines equality, PriorityQueue iteration; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["lists", "maps", "queues"]),
            ]),
        ],
    },
    "module04": {
        "root": "module04", "title": "Concurrent collections", "requires": ["module03", "module09"],
        "stages": [
            ("Stage 1 - Simple examples, then why plain collections fail", "You can say which concurrent collection fits a need, reproduce a lost update, and explain why CHM compound operations must be atomic.", [
                ("basics", "Simple examples (start here)", "one short example per collection: ConcurrentHashMap, CopyOnWriteArrayList, BlockingQueue, ConcurrentLinkedQueue, ConcurrentSkipListMap, concurrent Set, atomic counters, PriorityBlockingQueue, synchronized wrappers", []),
                ("races", "Lost updates", "check-then-act races on a plain map", ["basics"]),
                ("chm", "ConcurrentHashMap", "`compute`/`merge` vs broken get-then-put balance store", ["races"]),
                ("cow", "CopyOnWriteArrayList", "read-mostly fraud rule registry", ["races"]),
                ("queues", "Blocking queues", "payment event pipeline with backpressure", ["races"]),
            ]),
            ("Stage 2 - Fintech building blocks", "You can build an idempotency cache, a single-flight FX cache, a rate limiter and a retry scheduler.", [
                ("idempotency", "Idempotency cache", "`putIfAbsent` deduplication of payment requests", ["chm"]),
                ("cache", "Single-flight cache", "`computeIfAbsent` FX rate cache with expiry", ["chm"]),
                ("ratelimiter", "Sliding-window rate limiter", "per-key deque inside CHM", ["chm", "queues"]),
                ("delay", "Delayed retries", "DelayQueue-based payment retry scheduler", ["queues"]),
                ("ledger", "Double-entry ledger", "concurrent double-entry postings that always balance", ["chm"]),
            ]),
            ("Stage 3 - Misconceptions and production pitfalls", "For each of the 10 misconceptions you can state the wrong assumption, the failure under load, and the fix, without notes.", [
                ("misconceptions", "Ten concurrent-collection misconceptions", "check-then-act on CHM, re-entrant computeIfAbsent, size() as a limit, weakly consistent iteration, null semantics, COW misuse, unbounded queues, take() is not processed, mutable values, LongAdder limits; each with a deterministic BAD/GOOD proof", ["chm", "cow", "queues", "idempotency", "cache", "ledger"]),
            ]),
            ("Stage 4 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "daily spend tracker and payment work queue", ["chm", "queues"]),
            ]),
            ("Stage 5 - Comparators, beginner to advanced", "You can write any ordering with Comparator factories, explain the comparator contract and consistency with equals, and use comparators safely in sorted maps and priority queues (docs/comparators.md).", [
                ("comparators", "Comparators: beginner to advanced", "Comparable vs Comparator, key extractors, thenComparing and reversed(), nulls, text and locale order, custom ranks, the contract, consistency with equals, sorted maps and priority queues (FIFO ties, mutable keys), stable sorts and top-N, a comparator built from a sort spec", ["basics"]),
            ]),
        ],
    },
    "module05": {
        "root": "module05", "title": "Generics", "requires": ["module03"],
        "stages": [
            ("Stage 1 - Generic types and methods", "You can write generic classes and methods with bounds, apply PECS, and explain erasure.", [
                ("classes", "Generic classes", "`Pair`, phantom-typed `TypedId<T>`", []),
                ("methods", "Generic methods", "type inference in collection utilities", ["classes"]),
                ("bounds", "Bounded types", "`<T extends Summable<T>>` sums over money and fees", ["methods"]),
                ("wildcards", "Wildcards and PECS", "`? extends` producers, `? super` consumers", ["bounds"]),
                ("erasure", "Type erasure", "what survives at runtime; heap pollution", ["wildcards"]),
            ]),
            ("Stage 2 - Generic designs", "You can design a typed repository, a Result type, currency-safe amounts and a typed event bus.", [
                ("repository", "Generic repository", "`Repository<T, ID>` with an in-memory implementation", ["bounds"]),
                ("result", "Result type", "success/failure without exceptions", ["classes"]),
                ("currency", "Currency-typed amounts", "compile-time currency safety", ["bounds", "erasure"]),
                ("events", "Typed event bus", "`Class<T>` tokens to dispatch events by type", ["wildcards", "erasure"]),
            ]),
            ("Stage 3 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "composable validator and generic page", ["wildcards", "result"]),
            ]),
            ("Stage 4 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six generics misconceptions", "raw types and heap pollution, covariant arrays, unchecked casts, generic varargs, PECS, erased type arguments; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["wildcards", "erasure"]),
            ]),
        ],
    },
    "module06": {
        "root": "module06", "title": "Streams", "requires": ["module03", "module05"],
        "stages": [
            ("Stage 1 - Stream mechanics", "You can write grouping/partitioning collectors, explain laziness and name the stream pitfalls.", [
                ("basics", "Stream basics", "filter/map/reduce over `Transaction`s", []),
                ("collectors", "Collectors", "groupingBy, partitioningBy, teeing, toMap merge", ["basics"]),
                ("lazy", "Lazy evaluation", "short-circuiting and operation order", ["basics"]),
                ("pitfalls", "Stream pitfalls", "side effects, reuse, BigDecimal reductions", ["collectors", "lazy"]),
                ("parallel", "Parallel streams", "when they help and when they hurt", ["pitfalls"]),
            ]),
            ("Stage 2 - Fintech pipelines", "You can net settlements and detect structuring with collectors.", [
                ("settlement", "Settlement netting", "multilateral netting with collectors", ["collectors"]),
                ("aml", "AML structuring detector", "windowed aggregation to flag split deposits", ["collectors"]),
            ]),
            ("Stage 3 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("exercise1", "Exercise: risk report", "aggregations over transactions", ["collectors"]),
                ("exercise2", "Exercise: account summary", "summary statistics per account", ["collectors"]),
                ("exercise3", "Exercise: FX conversion", "mapping with BigDecimal results", ["basics"]),
                ("practice", "Practice exercises", "monthly cashflow and duplicate detector", ["collectors"]),
            ]),
            ("Stage 4 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six stream misconceptions", "peek skipped by count, toMap duplicates, stream reuse, unmodifiable toList, eager orElse, laziness; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["collectors", "lazy", "pitfalls"]),
            ]),
            ("Stage 5 - Maps with streams", "You can turn a List into any Map shape (toMap with merge/factory, groupingBy, partitioningBy), turn a Map back into a List, and transform, invert, merge and sort maps.", [
                ("maps", "List <-> Map transformations", "List->Map (toMap, merge, map factories, groupingBy, partitioningBy, flatMap to entries), Map->List (keySet/values/entrySet, sort by value, flatten), Map->Map (filter, transform, invert, merge, sort, in-place)", ["collectors"]),
            ]),
        ],
    },
    "module07": {
        "root": "module07", "title": "Modern Java (17 and 21)", "requires": ["module02", "module06"],
        "stages": [
            ("Stage 1 - Language features", "You can rewrite Java 8 code with records, text blocks, switch expressions, patterns and sealed types.", [
                ("java8vs17", "Java 8 vs 17", "side-by-side before/after", []),
                ("records", "Records", "compact constructors, validation", ["java8vs17"]),
                ("textblocks", "Text blocks", "JSON/SQL templates", ["java8vs17"]),
                ("switches", "Switch expressions", "arrow form, yield, exhaustiveness", ["java8vs17"]),
                ("patterns", "Pattern matching", "instanceof and record patterns (21)", ["records", "switches"]),
                ("sealed", "Sealed types", "closed `PaymentResult` hierarchy with exhaustive switches", ["records", "patterns"]),
            ]),
            ("Stage 2 - Modelling with modern Java", "You can model a state machine and a message with sealed types and records.", [
                ("messages", "Credit transfer message", "record-based ISO-style message with validation", ["records", "textblocks"]),
                ("lifecycle", "Transaction lifecycle", "sealed states and commands with pattern switches", ["sealed", "patterns"]),
            ]),
            ("Stage 3 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "card event parser and KYC decision", ["sealed", "patterns"]),
            ]),
            ("Stage 4 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six modern-Java misconceptions", "unvalidated records, default on sealed switches, switch on null, var with diamond, text-block newline, fall-through; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["records", "sealed", "switches", "textblocks"]),
            ]),
        ],
    },
    "module08": {
        "root": "module08", "title": "Exceptions and error handling", "requires": ["module01"],
        "stages": [
            ("Stage 1 - Exception fundamentals", "You can design a checked/unchecked hierarchy, use try-with-resources and wrap without losing the cause.", [
                ("hierarchy", "Exception hierarchy", "payment exceptions; checked vs unchecked vs Error", []),
                ("resources", "try-with-resources", "suppressed exceptions, close order", ["hierarchy"]),
                ("wrapping", "Exception wrapping", "translating across layers, keeping causes", ["hierarchy"]),
                ("validation", "Validation", "collecting all validation errors", ["hierarchy"]),
            ]),
            ("Stage 2 - Resilience and production concerns", "You can explain a circuit breaker, map errors to API responses, redact logs and handle ambiguous outcomes.", [
                ("circuitbreaker", "Circuit breaker and retry policy", "retry only retryable failures; open/half-open/closed", ["hierarchy", "wrapping"]),
                ("response", "Error responses", "mapping exceptions to client-safe responses", ["hierarchy", "circuitbreaker"]),
                ("redaction", "Log redaction", "masking PANs and secrets in messages", ["wrapping"]),
                ("ambiguity", "Ambiguous outcomes", "timeouts after send: query status, never blind retry", ["circuitbreaker"]),
            ]),
            ("Stage 3 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "error classifier and compensating transfer", ["circuitbreaker", "response"]),
            ]),
            ("Stage 4 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six exception-handling misconceptions", "catch-and-log, return in finally, lost causes, close masking failures, retry everything, leaky messages; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["hierarchy", "resources", "wrapping", "redaction"]),
            ]),
        ],
    },
    "module09": {
        "root": "module09", "title": "Concurrency fundamentals", "requires": ["module01"],
        "stages": [
            ("Stage 1 - Threads and shared state", "You can explain visibility vs atomicity and fix a racy counter three ways.", [
                ("threads", "Threads", "lifecycle, interruption, join", []),
                ("sync", "Synchronisation", "synchronized, volatile flags, atomic counters", ["threads"]),
            ]),
            ("Stage 2 - Coordination", "You can write a correct wait/notify queue and choose a latch, barrier or semaphore.", [
                ("producerconsumer", "Producer/consumer", "broken vs correct wait/notify, blocking queue pipeline", ["sync"]),
                ("coordination", "Synchronizers", "CountDownLatch, CyclicBarrier, Semaphore", ["sync"]),
            ]),
            ("Stage 3 - Executors", "You can size and shut down a pool, schedule safely, and propagate context across threads.", [
                ("executors", "Executors", "pools, futures, shutdown", ["threads", "coordination"]),
                ("scheduling", "Resilient scheduling", "a failing periodic task must not kill the schedule", ["executors"]),
                ("context", "Context propagation", "correlation ids across executor threads", ["executors"]),
            ]),
            ("Stage 4 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "concurrency-limited client and end-of-day settlement", ["coordination", "executors"]),
            ]),
            ("Stage 5 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six concurrency-fundamentals misconceptions", "volatile is not atomic, swallowed interrupts, run vs start, submit hides exceptions, shutdown does not wait, ThreadLocal leaks in pools; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["threads", "sync", "executors", "context"]),
            ]),
        ],
    },
    "module10": {
        "root": "module10", "title": "Java Memory Model and lock-free programming", "requires": ["module09"],
        "stages": [
            ("Stage 1 - Memory model", "You can state the happens-before rules and explain why double-checked locking needs volatile.", [
                ("memory", "Heap vs stack", "where objects and locals live", []),
                ("happensbefore", "Happens-before", "the edges that guarantee visibility", ["memory"]),
                ("jmm", "Safe publication", "unsafe vs safe publication, double-checked locking", ["happensbefore"]),
            ]),
            ("Stage 2 - Atomics and CAS", "You can write a CAS loop, explain ABA, and build a lock-free reserver.", [
                ("atomics", "Atomics", "AtomicLong, LongAdder, accumulateAndGet", ["happensbefore"]),
                ("cas", "CAS loops and ABA", "hand-written CAS counter, ABA with stamped references", ["atomics"]),
                ("snapshot", "Consistent snapshots", "torn reads vs immutable snapshot swap", ["jmm", "atomics"]),
                ("lockfree", "Lock-free credit limit", "CAS-based reservation without overdraw", ["cas"]),
            ]),
            ("Stage 3 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "versioned config and striped counter", ["snapshot", "cas"]),
            ]),
            ("Stage 4 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Five memory-model and lock-free misconceptions (+1 explained)", "CAS compares references, get-then-set, two atomics, side effects in updateAndGet, ABA; unsafe publication explained; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["atomics", "cas", "snapshot", "lockfree"]),
            ]),
        ],
    },
    "module11": {
        "root": "module11", "title": "Locks, deadlocks and thread pools", "requires": ["module09", "module10"],
        "stages": [
            ("Stage 1 - Explicit locks", "You can choose between ReentrantLock, ReadWriteLock and StampedLock and use Conditions correctly.", [
                ("locks", "Explicit locks", "ReentrantLock, ReadWriteLock, StampedLock", []),
                ("conditions", "Conditions", "await/signal for funding waits", ["locks"]),
            ]),
            ("Stage 2 - Liveness failures", "You can reproduce, detect and fix a deadlock, and explain livelock.", [
                ("deadlock", "Deadlock", "lock ordering, tryLock with timeout", ["locks"]),
                ("livelock", "Livelock", "polite threads that never progress; randomised backoff", ["deadlock"]),
                ("diagnostics", "Deadlock detection", "ThreadMXBean-based detector", ["deadlock"]),
            ]),
            ("Stage 3 - Thread pools", "You can configure ThreadPoolExecutor queues and rejection policies for a payment service.", [
                ("pools", "Thread pool tuning", "bounded queues, rejection policies", ["locks"]),
            ]),
            ("Stage 4 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "rate table with RW lock and bounded payment executor", ["locks", "pools"]),
            ]),
            ("Stage 5 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Five lock and pool misconceptions (+1 explained)", "unlock without finally, read-to-write upgrade, lock ordering, nested-submit starvation, pool growth with unbounded queues; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["locks", "deadlock", "pools"]),
            ]),
        ],
    },
    "module12": {
        "root": "module12", "title": "CompletableFuture", "requires": ["module09", "module08"],
        "stages": [
            ("Stage 1 - CompletableFuture mechanics", "You can compose, combine, handle errors and add timeouts without blocking.", [
                ("executors", "Async executors", "default pool vs dedicated executor", []),
                ("composition", "Composition", "thenApply/thenCompose/thenCombine/allOf", ["executors"]),
                ("errors", "Error handling", "exceptionally, handle, whenComplete", ["composition"]),
                ("timeouts", "Timeouts", "orTimeout, completeOnTimeout", ["composition", "errors"]),
            ]),
            ("Stage 2 - Resilience patterns", "You can implement async retry with jitter and a bulkhead.", [
                ("retry", "Async retry", "backoff with jitter, non-retryable short-circuit", ["errors", "timeouts"]),
                ("bulkhead", "Async bulkhead", "limit in-flight calls per dependency", ["composition"]),
            ]),
            ("Stage 3 - End-to-end workflows", "You can build a fan-out price service and a payment workflow with fallbacks.", [
                ("priceservice", "Price aggregation", "fan-out to providers, best quote", ["composition", "timeouts"]),
                ("paymentworkflow", "Payment workflow", "validate, fraud check, debit, notify", ["composition", "errors"]),
                ("orderfulfilment", "Order fulfilment", "parallel steps with compensation", ["paymentworkflow"]),
            ]),
            ("Stage 4 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "quote aggregator and hedged request", ["timeouts", "priceservice"]),
            ]),
            ("Stage 5 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six CompletableFuture misconceptions", "thenApply thread, wrapped exceptions, cancel does not interrupt, allOf waits for all, common pool, thenApply vs thenCompose; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["composition", "errors", "timeouts"]),
            ]),
        ],
    },
    "module13": {
        "root": "module13", "title": "Virtual threads and structured concurrency (Java 21)", "requires": ["module12"],
        "stages": [
            ("Stage 1 - Virtual threads", "You can explain mounting/unmounting, pinning, and why you throttle with a Semaphore instead of a pool.", [
                ("virtualthreads", "Virtual threads", "thread-per-task executor, scale", []),
                ("pinning", "Pinning", "synchronized + blocking pins the carrier (JDK 21-23)", ["virtualthreads"]),
                ("throttling", "Bounded fan-out", "Semaphore limits downstream concurrency", ["virtualthreads"]),
            ]),
            ("Stage 2 - Structured concurrency (preview)", "You can use StructuredTaskScope and ScopedValue and say what is preview in 21.", [
                ("structured", "StructuredTaskScope", "fail-fast parallel payment checks", ["virtualthreads"]),
                ("scopedvalues", "ScopedValue", "request context without ThreadLocal", ["structured"]),
            ]),
            ("Stage 3 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "deadline fan-out and sanctions quorum", ["structured", "throttling"]),
            ]),
            ("Stage 4 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Four virtual-thread misconceptions (+2 explained)", "no natural concurrency limit, ThreadLocal caches, daemon threads, ScopedValue lifetime; pinning and CPU-bound work explained; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["virtualthreads", "throttling", "scopedvalues"]),
            ]),
        ],
    },
    "module14": {
        "root": "module14", "title": "JVM performance", "requires": ["module10"],
        "stages": [
            ("Stage 1 - Measuring and the JVM", "You can explain why naive benchmarks lie and what JIT, GC and class loading do.", [
                ("benchmark", "Benchmarking", "warm-up, dead-code elimination, JMH ideas", []),
                ("jit", "JIT compilation", "tiered compilation, inlining", ["benchmark"]),
                ("gc", "Garbage collection", "allocation pressure and GC behaviour", ["benchmark"]),
                ("classloading", "Class loading", "lazy loading and initialisation order", []),
            ]),
            ("Stage 2 - Allocation and data representation", "You can reduce allocation (boxing, strings) and justify minor units over BigDecimal on hot paths.", [
                ("allocation", "Allocation probing", "measuring bytes allocated per operation", ["gc"]),
                ("boxing", "Boxing costs", "Long vs long in hot loops and maps", ["allocation"]),
                ("strings", "Strings", "pool, interning, concatenation", ["allocation"]),
                ("money", "Minor-unit money", "long cents vs BigDecimal trade-offs", ["boxing"]),
            ]),
            ("Stage 3 - Concurrency performance", "You can diagnose lock contention and false sharing.", [
                ("contention", "Lock contention", "contended vs striped/atomic counters", ["benchmark"]),
                ("falsesharing", "False sharing", "cache-line padding", ["contention"]),
            ]),
            ("Stage 4 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "columnar entry store and lazy logger", ["boxing", "allocation"]),
            ]),
            ("Stage 5 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six numeric/JVM misconceptions (+3 explained)", "boxed ==, double for money, mixed boxed keys, Math.abs(MIN_VALUE), silent overflow, string concat in loops; benchmarking, GC and heap myths explained; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["boxing", "strings", "money", "benchmark"]),
            ]),
        ],
    },
    "module15": {
        "root": "module15", "title": "Concurrency interview problems", "requires": ["module04", "module11", "module12"],
        "stages": [
            ("Stage 1 - Shared state", "You can make counters, balances and transfers correct under contention without deadlock.", [
                ("counter", "Thread-safe counter", "atomic vs synchronized vs LongAdder", []),
                ("balance", "Account balance", "atomic debit/credit with invariant", ["counter"]),
                ("transfer", "Money transfer", "lock ordering between two accounts", ["balance"]),
                ("statemachine", "Payment state machine", "atomic state transitions", ["counter"]),
            ]),
            ("Stage 2 - Exactly-once and throttling", "You can deduplicate, make payments idempotent and rate limit.", [
                ("idempotency", "Idempotent payments", "same key, same payload, same result", ["statemachine"]),
                ("dedup", "Event deduplication", "bounded seen-set", ["idempotency"]),
                ("ratelimiter", "Rate limiter", "token bucket under concurrency", ["counter"]),
                ("lru", "Thread-safe LRU cache", "LinkedHashMap + lock", []),
            ]),
            ("Stage 3 - Pipelines and scheduling", "You can build producer/consumer, aggregation, batching, retry and scheduling.", [
                ("producerconsumer", "Producer/consumer", "bounded queue with poison pill", []),
                ("aggregator", "Parallel aggregator", "fan-out/fan-in with CompletableFuture", ["producerconsumer"]),
                ("batch", "Batch processor", "size/time-triggered batching", ["producerconsumer"]),
                ("retry", "Retry with backoff", "bounded retries, jitter", ["idempotency"]),
                ("scheduler", "Scheduler", "delayed and periodic jobs", ["producerconsumer"]),
            ]),
            ("Stage 4 - Advanced", "You can explain sliding windows, history, the outbox pattern and per-key ordering.", [
                ("slidingwindow", "Sliding window", "time-window aggregation", ["ratelimiter"]),
                ("history", "Transaction history", "concurrent append and range reads", ["balance"]),
                ("outbox", "Transactional outbox", "write + event atomically, relay at-least-once", ["idempotency", "producerconsumer"]),
                ("ordering", "Per-key ordering", "parallel across keys, serial per key", ["producerconsumer"]),
            ]),
            ("Stage 5 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "module doc, Practice exercises", ["transfer", "idempotency"]),
            ]),
            ("Stage 6 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six interview-problem misconceptions", "idempotency payload mismatch, LRU access order, fixed-window bursts, dual write vs outbox, retry jitter, per-key ordering; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["idempotency", "lru", "ratelimiter", "outbox", "ordering", "retry"]),
            ]),
        ],
    },
    "module16": {
        "root": "com.revolut.interview", "title": "Live-coding interview katas", "requires": ["module02", "module04", "module08"],
        "stages": [
            ("Stage 1 - Core domain", "You can write a thread-safe bank with value types and tests in 30 minutes.", [
                ("bank", "Bank account kata", "`Money`, `AccountId`, `Account`, `Bank`", []),
            ]),
            ("Stage 2 - Services on top", "You can add deadlock-free transfers and an idempotent payment service.", [
                ("bankTransfer", "Bank transfer kata", "ordered locking transfer service", ["bank"]),
                ("payment", "Payment service kata", "idempotent payments with fraud check", ["bank"]),
            ]),
            ("Stage 3 - Standalone kata", "You can implement three rate-limiter algorithms behind one interface.", [
                ("ratelimiter", "Rate limiter kata", "fixed window, sliding log, token bucket", []),
            ]),
            ("Stage 4 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "overdraft account and statement pager", ["bank"]),
            ]),
            ("Stage 5 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Five live-coding kata traps", "BigDecimal divide, self-transfer, negative amounts, silent overwrite on open, null for not-found; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["bank", "bankTransfer"]),
            ]),
        ],
    },
    "module17": {
        "root": "com.revolut.buildit", "title": "Build-it problems", "requires": ["module15", "module16"],
        "stages": [
            ("Stage 1 - Money core", "You can build a double-entry ledger and a money transfer system with exact amounts.", [
                ("ledger", "Ledger", "double-entry postings and reversals", []),
                ("moneytransfer", "Money transfer system", "accounts, daily limits, placeholders", ["ledger"]),
                ("currencyexchange", "Currency exchange", "quotes, spreads, rounding", ["moneytransfer"]),
            ]),
            ("Stage 2 - Product features", "You can build a shopping cart with discounts and a subscription billing engine.", [
                ("shoppingcart", "Shopping cart", "money, discounts, totals", ["ledger"]),
                ("subscription", "Subscription billing", "billing runs, cancellation races", ["shoppingcart"]),
            ]),
            ("Stage 3 - Infrastructure", "You can build a rate limiter, load balancer and URL shortener and discuss scaling.", [
                ("ratelimiter", "Tiered rate limiter", "per-tier limits", []),
                ("loadbalancer", "Load balancer", "pluggable strategies", []),
                ("urlshortener", "URL shortener", "id generation and collisions", []),
            ]),
            ("Stage 4 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "weighted round robin and quote book", ["loadbalancer", "currencyexchange"]),
            ]),
            ("Stage 5 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six build-it design traps", "hash codes as short codes, round-robin overflow, rounding each step, billing-date drift, unbalanced postings, token-bucket remainder; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["urlshortener", "loadbalancer", "currencyexchange", "subscription", "ledger", "ratelimiter"]),
            ]),
        ],
    },
    "module18": {
        "root": "module18", "title": "Effective Java (3rd edition), all 90 items", "requires": ["module07", "module11"],
        "prefix": False,  # chNN already is an ordered prefix that matches the book
        "stages": [
            ("Stage 1 - Objects and classes (ch 2-4)", "You can explain items 1-25 with an example each.", [
                ("ch02", "Creating and destroying objects (items 1-9)", "factories, builders, singletons, try-with-resources", []),
                ("ch03", "Methods common to all objects (items 10-14)", "equals, hashCode, toString, clone, Comparable", ["ch02"]),
                ("ch04", "Classes and interfaces (items 15-25)", "immutability, composition, sealed types", ["ch03"]),
            ]),
            ("Stage 2 - Type system (ch 5-7)", "You can explain items 26-48.", [
                ("ch05", "Generics (items 26-33)", "PECS, erasure, typesafe containers", ["ch04"]),
                ("ch06", "Enums and annotations (items 34-41)", "EnumMap, strategy enums", ["ch05"]),
                ("ch07", "Lambdas and streams (items 42-48)", "functional interfaces, stream discipline", ["ch05"]),
            ]),
            ("Stage 3 - Everyday code (ch 8-10)", "You can explain items 49-77.", [
                ("ch08", "Methods (items 49-56)", "validation, defensive copies, Optional", ["ch04"]),
                ("ch09", "General programming (items 57-68)", "BigDecimal for money, interfaces over classes", ["ch08"]),
                ("ch10", "Exceptions (items 69-77)", "checked vs unchecked, failure atomicity", ["ch08"]),
            ]),
            ("Stage 4 - Concurrency and serialization (ch 11-12)", "You can explain items 78-90.", [
                ("ch11", "Concurrency (items 78-84)", "synchronisation, executors, virtual threads", ["ch10"]),
                ("ch12", "Serialization (items 85-90)", "filters, records, serialization proxy", ["ch04", "ch10"]),
            ]),
            ("Stage 5 - Practice", "All exercise tests pass without looking at the solutions.", [
                ("practice", "Practice exercises", "module doc, Practice exercises", ["ch04", "ch11"]),
            ]),
            ("Stage 6 - Misconceptions and pitfalls", "For each misconception you can state the wrong intuition, show the failing BAD test, and explain the GOOD fix and its design rule.", [
                ("misconceptions", "Six Effective Java misconceptions", "shallow clone, copy before validate, nested iterators, broken comparators, ordinal persistence, Optional misuse; each a BAD/GOOD pair with a test (docs/misconceptions.md)", ["ch03", "ch06", "ch08", "ch09"]),
            ]),
        ],
    },
    "explanations": {
        "root": "explanations", "title": "Explanations (sealed outcomes)", "requires": ["module07"],
        "stages": [
            ("Stage 1 - Sealed outcomes", "You can model payment outcomes as a sealed interface with records and exhaustive switches.", [
                ("sealed", "Sealed payment outcomes", "`PaymentOutcome` with Success/Failure/Pending and practice exercises", []),
            ]),
        ],
    },
}

# Recommended module study order (milestones). tools/package_order.py check verifies it respects every "requires".
MODULE_ORDER = [
    # M1 Core Java
    "module01", "module02", "module03", "module05", "module06", "module07", "module08",
    # M2 Concurrency and the JVM
    "module09", "module04", "module10", "module11", "module12", "module13", "module14",
    # M3 Interview practice
    "explanations", "module15", "module16", "module17",
    # M4 Mastery
    "module18",
]
MILESTONES = [
    ("M1 Core Java", 7, "Write immutable values, pick collections, use generics, streams and modern Java, design exceptions."),
    ("M2 Concurrency and the JVM", 7, "Explain the JMM, fix races and deadlocks, compose async code, use virtual threads, reason about JVM performance."),
    ("M3 Interview practice", 4, "Solve a concurrency kata and a build-it problem in 45 minutes, with tests."),
    ("M4 Mastery", 1, "Explain any Effective Java item with a fintech example."),
]


def packages(module):
    """[(number, current_name, stage_index, entry)] in study order."""
    cfg = MODULES[module]
    out, n = [], 0
    for si, (_, _, entries) in enumerate(cfg["stages"]):
        for e in entries:
            n += 1
            current = e[0] if cfg.get("prefix", True) is False else f"p{n:02d}_{e[0]}"
            out.append((n, current, si, e))
    return out
